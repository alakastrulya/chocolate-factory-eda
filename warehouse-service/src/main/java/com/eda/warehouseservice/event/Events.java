package com.eda.warehouseservice.event;

public class Events {

    public static final String ORDER_PLACED         = "order.placed";
    public static final String INGREDIENTS_RESERVED = "ingredients.reserved";
    public static final String INGREDIENTS_SHORTAGE = "ingredients.shortage";
    public static final String PRODUCTION_COMPLETED = "production.completed";
    public static final String PRODUCTION_FAILED    = "production.failed";


    public record OrderPlaced(Long orderId, String customerName, String candyType, Integer quantity) { }


    public record IngredientsReserved(Long orderId, String candyType, Integer quantity, String usedIngredients) { }


    public record IngredientsShortage(Long orderId, String candyType, Integer quantity, String reason) { }


    public record ProductionResult(Long orderId) { }
}
