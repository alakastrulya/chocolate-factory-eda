package com.eda.orderservice.web;

/** priority необязателен: старые клиенты его не присылают, тогда будет NORMAL. */
public record PlaceOrderRequest(String customerName, String candyType, Integer quantity, String priority) { }
