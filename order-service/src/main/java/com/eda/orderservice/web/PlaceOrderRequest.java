package com.eda.orderservice.web;

public record PlaceOrderRequest(String customerName, String candyType, Integer quantity) { }
