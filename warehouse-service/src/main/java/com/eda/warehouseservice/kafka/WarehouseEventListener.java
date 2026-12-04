package com.eda.warehouseservice.kafka;

import com.eda.warehouseservice.event.Events;
import com.eda.warehouseservice.service.WarehouseService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class WarehouseEventListener {

    private final WarehouseService warehouseService;
    private final ObjectMapper objectMapper;

    public WarehouseEventListener(WarehouseService warehouseService, ObjectMapper objectMapper) {
        this.warehouseService = warehouseService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = Events.ORDER_PLACED)
    public void onOrderPlaced(String json) throws Exception {
        warehouseService.reserve(objectMapper.readValue(json, Events.OrderPlaced.class));
    }

    @KafkaListener(topics = Events.PRODUCTION_COMPLETED)
    public void onProductionCompleted(String json) throws Exception {
        warehouseService.markUsed(objectMapper.readValue(json, Events.ProductionResult.class).orderId());
    }

    @KafkaListener(topics = Events.PRODUCTION_FAILED)
    public void onProductionFailed(String json) throws Exception {
        warehouseService.returnToStock(objectMapper.readValue(json, Events.ProductionResult.class).orderId());
    }
}
