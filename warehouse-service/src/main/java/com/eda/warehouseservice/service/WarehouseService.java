package com.eda.warehouseservice.service;

import com.eda.warehouseservice.event.Events;
import com.eda.warehouseservice.exception.OptimisticConflictException;
import com.eda.warehouseservice.model.*;
import com.eda.warehouseservice.repository.IngredientRepository;
import com.eda.warehouseservice.repository.RecipeItemRepository;
import com.eda.warehouseservice.repository.ReservationRepository;
import com.eda.warehouseservice.repository.StockMovementRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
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
    private final KafkaTemplate<String, Object> kafka;

    private final LockingMode mode;
    private final long thinkTimeMs;

    // Две «заготовки» транзакции с разным уровнем изоляции.
    private final TransactionTemplate readCommittedTx;
    private final TransactionTemplate serializableTx;

    public WarehouseService(IngredientRepository ingredients, RecipeItemRepository recipes,
                            ReservationRepository reservations, StockMovementRepository movements,
                            KafkaTemplate<String, Object> kafka,
                            PlatformTransactionManager txManager,
                            @Value("${warehouse.locking-mode:PESSIMISTIC}") LockingMode mode,
                            @Value("${warehouse.demo.think-time-ms:0}") long thinkTimeMs) {
        this.ingredients = ingredients;
        this.recipes = recipes;
        this.reservations = reservations;
        this.movements = movements;
        this.kafka = kafka;
        this.mode = mode;
        this.thinkTimeMs = thinkTimeMs;

        this.readCommittedTx = new TransactionTemplate(txManager);
        this.readCommittedTx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);

        this.serializableTx = new TransactionTemplate(txManager);
        this.serializableTx.setIsolationLevel(TransactionDefinition.ISOLATION_SERIALIZABLE);

        log.info("Warehouse locking mode: {}, think time: {} ms", mode, thinkTimeMs);
    }

    public LockingMode getMode() { return mode; }

    /** Что отправить в Kafka после успешного коммита. */
    private record Outgoing(String topic, Object payload) { }

    /**
     * Точка входа: вызывается слушателем Kafka на каждое событие OrderPlaced.
     *
     * 1) Всё, что меняет базу, делаем внутри одной транзакции.
     * 2) Событие отправляем в Kafka только ПОСЛЕ коммита: иначе при откате
     *    (конфликт, сбой) другие сервисы получили бы событие о том,
     *    чего в базе на самом деле нет.
     */
    public void reserve(Events.OrderPlaced order) {
        TransactionTemplate tx = (mode == LockingMode.SERIALIZABLE) ? serializableTx : readCommittedTx;

        Outgoing outgoing = tx.execute(status -> reserveInTransaction(order));

        if (outgoing != null) {
            kafka.send(outgoing.topic(), order.orderId().toString(), outgoing.payload());
        }
    }

    private Outgoing reserveInTransaction(Events.OrderPlaced order) {
        Long orderId = order.orderId();

        // Идемпотентность: это событие уже обработано (Kafka доставила повторно).
        if (reservations.existsByOrderId(orderId)) {
            log.info("Order #{}: already reserved, duplicate event skipped", orderId);
            return null;
        }

        List<RecipeItem> recipe = recipes.findByCandyType(order.candyType());
        if (recipe.isEmpty()) {
            return shortage(order, "Unknown candy type " + order.candyType());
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
            return shortage(order, "Not enough ingredients: " + String.join(", ", missing));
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
        log.info("Order #{} [{}] -> {} ({})", orderId, mode, Events.INGREDIENTS_RESERVED, details);

        return new Outgoing(Events.INGREDIENTS_RESERVED,
                new Events.IngredientsReserved(orderId, order.candyType(), order.quantity(), details));
    }

    private Outgoing shortage(Events.OrderPlaced order, String reason) {
        log.info("Order #{} [{}] -> {} ({})", order.orderId(), mode, Events.INGREDIENTS_SHORTAGE, reason);
        return new Outgoing(Events.INGREDIENTS_SHORTAGE,
                new Events.IngredientsShortage(order.orderId(), order.candyType(), order.quantity(), reason));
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
    public void markUsed(Long orderId) {
        reservations.findByOrderId(orderId).ifPresent(r -> {
            if (r.getStatus() == ReservationStatus.RESERVED) {
                r.setStatus(ReservationStatus.CONSUMED);
                log.info("Order #{}: ingredients CONSUMED", orderId);
            }
        });
    }

    /** Компенсация саги: производство не удалось — возвращаем ингредиенты на склад. */
    @Transactional
    public void returnToStock(Long orderId) {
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
