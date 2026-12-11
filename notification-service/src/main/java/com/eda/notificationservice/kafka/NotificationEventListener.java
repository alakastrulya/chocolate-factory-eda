package com.eda.notificationservice.kafka;

import com.eda.notificationservice.messaging.KafkaRecords;
import com.eda.notificationservice.service.NotificationService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationEventListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventListener.class);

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
        int version = KafkaRecords.schemaVersion(record);

        // Backward compatibility: новый читатель понимает СТАРЫЕ данные.
        // У OrderPlaced v1 поля priority нет — тогда считаем NORMAL.
        String priority = event.hasNonNull("priority") ? event.get("priority").asText() : "NORMAL";

        String text = switch (topic) {
            case "order.placed"         -> "EXPRESS".equals(priority)
                                           ? "EXPRESS order received, we will hurry"
                                           : "Order received";
            case "ingredients.reserved" -> "Ingredients reserved, production started";
            case "ingredients.shortage" -> "Order rejected: " + event.get("reason").asText();
            case "production.completed" -> "Candies are ready!";
            case "production.failed"    -> "Production failed: " + event.get("reason").asText();
            default                     -> topic;
        };

        log.info("Received {} (schema v{}) for order #{}", topic, version, orderId);
        notificationService.save(KafkaRecords.eventId(record), topic, orderId, text);
    }
}
