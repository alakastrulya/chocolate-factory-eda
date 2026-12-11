package com.eda.productionservice.kafka;

import com.eda.productionservice.event.Events;
import com.eda.productionservice.messaging.KafkaRecords;
import com.eda.productionservice.service.ProductionService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class ProductionEventListener {

    private final ProductionService productionService;
    private final ObjectMapper objectMapper;

    public ProductionEventListener(ProductionService productionService, ObjectMapper objectMapper) {
        this.productionService = productionService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = Events.INGREDIENTS_RESERVED)
    public void onIngredientsReserved(ConsumerRecord<String, String> record)
            throws JsonProcessingException, InterruptedException {
        Events.IngredientsReserved e = objectMapper.readValue(record.value(), Events.IngredientsReserved.class);
        Thread.sleep(3000);   // «варим» партию 3 секунды — вне транзакции, чтобы не держать её открытой
        productionService.produce(KafkaRecords.eventId(record), record.topic(), e);
    }
}
