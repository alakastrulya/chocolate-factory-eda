package com.eda.warehouseservice.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

public class Events {

    public static final String ORDER_PLACED         = "order.placed";
    public static final String INGREDIENTS_RESERVED = "ingredients.reserved";
    public static final String INGREDIENTS_SHORTAGE = "ingredients.shortage";
    public static final String PRODUCTION_COMPLETED = "production.completed";
    public static final String PRODUCTION_FAILED    = "production.failed";


    /**
     * Склад читает OrderPlaced по СТАРОЙ схеме v1 — и это нормально.
     * Order уже отправляет v2 с полем priority, а склад его просто пропускает:
     * ignoreUnknown = true. Это forward compatibility: старый читатель
     * понимает данные, записанные новым писателем.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OrderPlaced(Long orderId, String customerName, String candyType, Integer quantity) { }


    public record IngredientsReserved(Long orderId, String candyType, Integer quantity, String usedIngredients) { }


    public record IngredientsShortage(Long orderId, String candyType, Integer quantity, String reason) { }


    public record ProductionResult(Long orderId) { }
}
