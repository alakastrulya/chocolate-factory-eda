package com.eda.orderservice.event;

public class Events {

    public static final String ORDER_PLACED         = "order.placed";
    public static final String INGREDIENTS_RESERVED = "ingredients.reserved";
    public static final String INGREDIENTS_SHORTAGE = "ingredients.shortage";
    public static final String PRODUCTION_COMPLETED = "production.completed";
    public static final String PRODUCTION_FAILED    = "production.failed";


    /**
     * OrderPlaced, версия схемы 2.
     * v1: orderId, customerName, candyType, quantity
     * v2: + priority ("NORMAL" | "EXPRESS") — новое НЕОБЯЗАТЕЛЬНОЕ поле.
     * Старые потребители (Warehouse) про priority не знают и просто его игнорируют.
     */
    public static final int ORDER_PLACED_SCHEMA_VERSION = 2;

    public record OrderPlaced(Long orderId, String customerName, String candyType, Integer quantity,
                              String priority) { }

    public record FactoryEvent(Long orderId, String reason, String lineName, Long batchId) { }
}
