package com.eda.orderservice.web;

/** Запрос для демо гонки: создать сразу count одинаковых заказов. */
public record BurstOrderRequest(String customerName, String candyType, Integer quantity, Integer count) { }
