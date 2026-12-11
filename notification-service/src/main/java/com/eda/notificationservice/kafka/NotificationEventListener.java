package com.eda.notificationservice.kafka;

import com.eda.notificationservice.messaging.KafkaRecords;
import com.eda.notificationservice.service.NotificationService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationEventListener {

    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    public NotificationEventListener(NotificationService notificationService, ObjectMapper objectMapper) {
        this.notificationService = notificationService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = {"order.placed", "ingredients.reserved", "ingredients.shortage",
                             "production.completed", "production.failed"})
    public void onEvent(ConsumerRecord<String, String> record) throws JsonProcessingException {
        String topic = record.topic();
        JsonNode event = objectMapper.readTree(record.value());   // битый JSON -> исключение -> DLT

        long orderId = event.get("orderId").asLong();
        String text = switch (topic) {
            case "order.placed"         -> "Order received";
            case "ingredients.reserved" -> "Ingredients reserved, production started";
            case "ingredients.shortage" -> "Order rejected: " + event.get("reason").asText();
            case "production.completed" -> "Candies are ready!";
            case "production.failed"    -> "Production failed: " + event.get("reason").asText();
            default                     -> topic;
        };

        notificationService.save(KafkaRecords.eventId(record), topic, orderId, text);
    }
}
