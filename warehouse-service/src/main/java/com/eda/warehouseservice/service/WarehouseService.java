package com.eda.warehouseservice.service;

import com.eda.warehouseservice.event.Events;
import com.eda.warehouseservice.exception.OptimisticConflictException;
import com.eda.warehouseservice.messaging.IdempotencyGuard;
import com.eda.warehouseservice.messaging.OutboxWriter;
import com.eda.warehouseservice.model.*;
import com.eda.warehouseservice.repository.IngredientRepository;
import com.eda.warehouseservice.repository.RecipeItemRepository;
import com.eda.warehouseservice.repository.ReservationRepository;
import com.eda.warehouseservice.repository.StockMovementRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class WarehouseService {

    private static final Logger log = LoggerFactory.getLogger(WarehouseService.class);

    private final IngredientRepository ingredients;
    private final RecipeItemRepository recipes;
    private final ReservationRepository reservations;
    private final StockMovementRepository movements;
    private final OutboxWriter outbox;
    private final IdempotencyGuard idempotency;

    private final LockingMode mode;
    private final long thinkTimeMs;

    // Две «заготовки» транзакции с разным уровнем изоляции.
    private final TransactionTemplate readCommittedTx;
    private final TransactionTemplate serializableTx;

    public WarehouseService(IngredientRepository ingredients, RecipeItemRepository recipes,
                            ReservationRepository reservations, StockMovementRepository movements,
                            OutboxWriter outbox, IdempotencyGuard idempotency,
                            PlatformTransactionManager txManager,
                            @Value("${warehouse.locking-mode:PESSIMISTIC}") LockingMode mode,
                            @Value("${warehouse.demo.think-time-ms:0}") long thinkTimeMs) {
        this.ingredients = ingredients;
        this.recipes = recipes;
        this.reservations = reservations;
        this.movements = movements;
        this.outbox = outbox;
        this.idempotency = idempotency;
        this.mode = mode;
        this.thinkTimeMs = thinkTimeMs;

        this.readCommittedTx = new TransactionTemplate(txManager);
        this.readCommittedTx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);

        this.serializableTx = new TransactionTemplate(txManager);
        this.serializableTx.setIsolationLevel(TransactionDefinition.ISOLATION_SERIALIZABLE);

        log.info("Warehouse locking mode: {}, think time: {} ms", mode, thinkTimeMs);
    }

    public LockingMode getMode() { return mode; }

    /**
     * Точка входа: вызывается слушателем Kafka на каждое событие OrderPlaced.
     * Всё — проверка дубля, списание, журнал, резерв и исходящее событие —
     * делается в ОДНОЙ транзакции. Исходящее событие пишется в outbox_events,
     * в Kafka его отправит OutboxPublisher после коммита.
     */
    public void reserve(String eventId, String topic, Events.OrderPlaced order) {
        TransactionTemplate tx = (mode == LockingMode.SERIALIZABLE) ? serializableTx : readCommittedTx;
        tx.executeWithoutResult(status -> reserveInTransaction(eventId, topic, order));
    }

    private void reserveInTransaction(String eventId, String topic, Events.OrderPlaced order) {
        Long orderId = order.orderId();

        // Защита 1: это событие (этот eventId) уже обработано.
        if (!idempotency.firstTime(eventId, topic)) {
            return;
        }
        // Защита 2 (бизнес-ключ): резерв под этот заказ уже есть.
        if (reservations.existsByOrderId(orderId)) {
            log.info("Order #{}: already reserved, skipped", orderId);
            return;
        }

        List<RecipeItem> recipe = recipes.findByCandyType(order.candyType());
        if (recipe.isEmpty()) {
            shortage(order, "Unknown candy type " + order.candyType());
            return;
        }

        // Сколько граммов каждого ингредиента нужно. TreeMap = ключи по алфавиту.
        Map<String, Integer> need = new TreeMap<>();
        for (RecipeItem item : recipe) {
            need.put(item.getIngredientCode(), item.getGramsPerPiece() * order.quantity());
        }

        // ШАГ 1. ЧТЕНИЕ. В режиме PESSIMISTIC строки сразу блокируются (FOR UPDATE).
        List<Ingredient> rows = (mode == LockingMode.PESSIMISTIC)
                ? ingredients.readAllForUpdate(need.keySet())
                : ingredients.readAll(need.keySet());
        Map<String, Ingredient> stock = rows.stream()
                .collect(Collectors.toMap(Ingredient::getCode, Function.identity()));

        // ШАГ 2. ПРОВЕРКА в Java.
        List<String> missing = new ArrayList<>();
        need.forEach((code, grams) -> {
            int have = stock.get(code).getStockGrams();
            if (have < grams) {
                missing.add(code + " (need " + grams + "g, have " + have + "g)");
            }
        });
        if (!missing.isEmpty()) {
            shortage(order, "Not enough ingredients: " + String.join(", ", missing));
            return;
        }

        // «Окно гонки»: пауза между чтением и записью, чтобы на демо
        // параллельные заказы гарантированно успели прочитать одно и то же.
        pauseForDemo();

        // ШАГ 3. ЗАПИСЬ.
        List<String> used = new ArrayList<>();
        for (Map.Entry<String, Integer> e : need.entrySet()) {
            String code = e.getKey();
            int grams = e.getValue();
            Ingredient read = stock.get(code);
            int newStock = read.getStockGrams() - grams;   // посчитано по ПРОЧИТАННОМУ значению

            if (mode == LockingMode.OPTIMISTIC) {
                int updated = ingredients.writeStockIfVersion(code, newStock, read.getVersion());
                if (updated == 0) {
                    // Кто-то изменил строку после нашего чтения. Бросаем исключение:
                    // транзакция откатится целиком (атомарность), Kafka повторит событие.
                    throw new OptimisticConflictException("Order #" + orderId + ": " + code
                            + " changed since read (version " + read.getVersion() + "), retrying");
                }
            } else {
                ingredients.writeStock(code, newStock);
            }

            movements.save(new StockMovement(code, orderId, -grams, "RESERVE"));
            used.add(code + " " + grams + "g");
        }

        String details = String.join(", ", used);
        reservations.save(new Reservation(orderId, order.candyType(), order.quantity(), details));
        outbox.add(Events.INGREDIENTS_RESERVED, orderId,
                new Events.IngredientsReserved(orderId, order.candyType(), order.quantity(), details));
        log.info("Order #{} [{}] -> {} ({})", orderId, mode, Events.INGREDIENTS_RESERVED, details);
    }

    private void shortage(Events.OrderPlaced order, String reason) {
        outbox.add(Events.INGREDIENTS_SHORTAGE, order.orderId(),
                new Events.IngredientsShortage(order.orderId(), order.candyType(), order.quantity(), reason));
        log.info("Order #{} [{}] -> {} ({})", order.orderId(), mode, Events.INGREDIENTS_SHORTAGE, reason);
    }

    private void pauseForDemo() {
        if (thinkTimeMs <= 0) {
            return;
        }
        try {
            Thread.sleep(thinkTimeMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Производство успешно: резерв израсходован. */
    @Transactional
    public void markUsed(String eventId, String topic, Long orderId) {
        if (!idempotency.firstTime(eventId, topic)) {
            return;
        }
        reservations.findByOrderId(orderId).ifPresent(r -> {
            if (r.getStatus() == ReservationStatus.RESERVED) {
                r.setStatus(ReservationStatus.CONSUMED);
                log.info("Order #{}: ingredients CONSUMED", orderId);
            }
        });
    }

    /** Компенсация саги: производство не удалось — возвращаем ингредиенты на склад. */
    @Transactional
    public void returnToStock(String eventId, String topic, Long orderId) {
        if (!idempotency.firstTime(eventId, topic)) {
            return;
        }
        reservations.findByOrderId(orderId).ifPresent(r -> {
            // Возвращаем только один раз: повторное событие ProductionFailed ничего не сделает.
            if (r.getStatus() != ReservationStatus.RESERVED) {
                return;
            }
            for (RecipeItem item : recipes.findByCandyType(r.getCandyType())) {
                int grams = item.getGramsPerPiece() * r.getQuantity();
                ingredients.addStock(item.getIngredientCode(), grams);
                movements.save(new StockMovement(item.getIngredientCode(), orderId, grams, "RETURN"));
            }
            r.setStatus(ReservationStatus.RELEASED);
            log.info("Order #{}: ingredients RETURNED to stock ({})", orderId, r.getDetails());
        });
    }
}
