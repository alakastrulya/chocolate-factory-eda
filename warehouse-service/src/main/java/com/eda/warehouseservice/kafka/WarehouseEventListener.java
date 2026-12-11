package com.eda.warehouseservice.kafka;

import com.eda.warehouseservice.event.Events;
import com.eda.warehouseservice.messaging.KafkaRecords;
import com.eda.warehouseservice.service.WarehouseService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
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
    public void onOrderPlaced(ConsumerRecord<String, String> record) throws JsonProcessingException {
        Events.OrderPlaced order = objectMapper.readValue(record.value(), Events.OrderPlaced.class);
        warehouseService.reserve(KafkaRecords.eventId(record), record.topic(), order);
    }

    @KafkaListener(topics = Events.PRODUCTION_COMPLETED)
    public void onProductionCompleted(ConsumerRecord<String, String> record) throws JsonProcessingException {
        Long orderId = objectMapper.readValue(record.value(), Events.ProductionResult.class).orderId();
        warehouseService.markUsed(KafkaRecords.eventId(record), record.topic(), orderId);
    }

    @KafkaListener(topics = Events.PRODUCTION_FAILED)
    public void onProductionFailed(ConsumerRecord<String, String> record) throws JsonProcessingException {
        Long orderId = objectMapper.readValue(record.value(), Events.ProductionResult.class).orderId();
        warehouseService.returnToStock(KafkaRecords.eventId(record), record.topic(), orderId);
    }
}
