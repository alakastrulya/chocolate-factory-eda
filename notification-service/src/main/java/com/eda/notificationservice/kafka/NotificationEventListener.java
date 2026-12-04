package com.eda.notificationservice.kafka;

import com.eda.notificationservice.model.Notification;
import com.eda.notificationservice.repository.NotificationRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Component
public class NotificationEventListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventListener.class);

    private final NotificationRepository repository;
    private final ObjectMapper objectMapper;

    public NotificationEventListener(NotificationRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = {"order.placed", "ingredients.reserved", "ingredients.shortage",
                             "production.completed", "production.failed"})
    public void onEvent(String json, @Header(KafkaHeaders.RECEIVED_TOPIC) String topic) throws Exception {
        JsonNode event = objectMapper.readTree(json);
        long orderId = event.get("orderId").asLong();

        String text = switch (topic) {
            case "order.placed"         -> "Order received";
            case "ingredients.reserved" -> "Ingredients reserved, production started";
            case "ingredients.shortage" -> "Order rejected: " + event.get("reason").asText();
            case "production.completed" -> "Candies are ready!";
            case "production.failed"    -> "Production failed: " + event.get("reason").asText();
            default                     -> topic;
        };

        repository.save(new Notification(orderId, topic, "Order #" + orderId + ": " + text));
        log.info("NOTIFY order #{}: {}", orderId, text);
    }
}
