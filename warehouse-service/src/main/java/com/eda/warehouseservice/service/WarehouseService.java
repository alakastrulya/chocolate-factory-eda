package com.eda.warehouseservice.service;

import com.eda.warehouseservice.event.Events;
import com.eda.warehouseservice.model.Ingredient;
import com.eda.warehouseservice.model.RecipeItem;
import com.eda.warehouseservice.model.Reservation;
import com.eda.warehouseservice.model.ReservationStatus;
import com.eda.warehouseservice.repository.IngredientRepository;
import com.eda.warehouseservice.repository.RecipeItemRepository;
import com.eda.warehouseservice.repository.ReservationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class WarehouseService {

    private static final Logger log = LoggerFactory.getLogger(WarehouseService.class);

    private final IngredientRepository ingredients;
    private final RecipeItemRepository recipes;
    private final ReservationRepository reservations;
    private final KafkaTemplate<String, Object> kafka;

    public WarehouseService(IngredientRepository ingredients, RecipeItemRepository recipes,
                            ReservationRepository reservations, KafkaTemplate<String, Object> kafka) {
        this.ingredients = ingredients;
        this.recipes = recipes;
        this.reservations = reservations;
        this.kafka = kafka;
    }

    @Transactional
    public void reserve(Events.OrderPlaced order) {
        String key = order.orderId().toString();
        List<RecipeItem> recipe = recipes.findByCandyType(order.candyType());

        List<String> missing = new ArrayList<>();
        for (RecipeItem item : recipe) {
            int need = item.getGramsPerPiece() * order.quantity();
            int have = ingredients.findById(item.getIngredientCode()).map(Ingredient::getStockGrams).orElse(0);
            if (have < need) {
                missing.add(item.getIngredientCode() + " (need " + need + "g, have " + have + "g)");
            }
        }
        if (recipe.isEmpty() || !missing.isEmpty()) {
            String reason = recipe.isEmpty() ? "Unknown candy type " + order.candyType()
                                             : "Not enough ingredients: " + String.join(", ", missing);
            kafka.send(Events.INGREDIENTS_SHORTAGE, key,
                    new Events.IngredientsShortage(order.orderId(), order.candyType(), order.quantity(), reason));
            log.info("Order #{} -> {} ({})", order.orderId(), Events.INGREDIENTS_SHORTAGE, reason);
            return;
        }

        List<String> used = new ArrayList<>();
        for (RecipeItem item : recipe) {
            int need = item.getGramsPerPiece() * order.quantity();
            ingredients.findById(item.getIngredientCode()).ifPresent(ing -> ing.take(need));
            used.add(item.getIngredientCode() + " " + need + "g");
        }
        String details = String.join(", ", used);
        reservations.save(new Reservation(order.orderId(), order.candyType(), order.quantity(), details));

        kafka.send(Events.INGREDIENTS_RESERVED, key,
                new Events.IngredientsReserved(order.orderId(), order.candyType(), order.quantity(), details));
        log.info("Order #{} -> {} ({})", order.orderId(), Events.INGREDIENTS_RESERVED, details);
    }

    @Transactional
    public void markUsed(Long orderId) {
        reservations.findByOrderId(orderId).ifPresent(r -> r.setStatus(ReservationStatus.CONSUMED));
        log.info("Order #{}: ingredients CONSUMED", orderId);
    }

    @Transactional
    public void returnToStock(Long orderId) {
        reservations.findByOrderId(orderId).ifPresent(r -> {
            for (RecipeItem item : recipes.findByCandyType(r.getCandyType())) {
                int grams = item.getGramsPerPiece() * r.getQuantity();
                ingredients.findById(item.getIngredientCode()).ifPresent(ing -> ing.putBack(grams));
            }
            r.setStatus(ReservationStatus.RELEASED);
            log.info("Order #{}: ingredients RETURNED to stock ({})", orderId, r.getDetails());
        });
    }
}
