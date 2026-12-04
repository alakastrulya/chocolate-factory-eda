package com.eda.productionservice.event;

public class Events {

    public static final String INGREDIENTS_RESERVED = "ingredients.reserved";
    public static final String PRODUCTION_COMPLETED = "production.completed";
    public static final String PRODUCTION_FAILED    = "production.failed";


    public record IngredientsReserved(Long orderId, String candyType, Integer quantity, String usedIngredients) { }


    public record ProductionCompleted(Long orderId, String candyType, Integer quantity, String lineName, Long batchId) { }


    public record ProductionFailed(Long orderId, String candyType, Integer quantity, String reason) { }
}
