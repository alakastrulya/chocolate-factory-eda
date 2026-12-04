package com.eda.orderservice.event;

public class Events {

    public static final String ORDER_PLACED         = "order.placed";
    public static final String INGREDIENTS_RESERVED = "ingredients.reserved";
    public static final String INGREDIENTS_SHORTAGE = "ingredients.shortage";
    public static final String PRODUCTION_COMPLETED = "production.completed";
    public static final String PRODUCTION_FAILED    = "production.failed";


    public record OrderPlaced(Long orderId, String customerName, String candyType, Integer quantity) { }

    public record FactoryEvent(Long orderId, String reason, String lineName, Long batchId) { }
}
