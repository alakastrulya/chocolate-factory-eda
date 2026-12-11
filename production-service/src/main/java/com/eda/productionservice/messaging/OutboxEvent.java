package com.eda.productionservice.messaging;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * Строка таблицы outbox_events — «исходящий ящик».
 * Событие сначала кладётся сюда в ТОЙ ЖЕ транзакции, что и бизнес-данные,
 * а в Kafka его потом отправляет OutboxPublisher.
 */
@Entity
@Table(name = "outbox_events")
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private UUID eventId;        // уникальный id события, уйдёт в заголовок Kafka
    private String topic;        // куда отправить
    private String messageKey;   // ключ сообщения = orderId (выбирает партицию)
    private String payload;      // само событие в JSON
    private Instant createdAt;
    private Instant publishedAt; // NULL = ещё не отправлено

    protected OutboxEvent() { }

    public OutboxEvent(String topic, String messageKey, String payload) {
        this.eventId = UUID.randomUUID();
        this.topic = topic;
        this.messageKey = messageKey;
        this.payload = payload;
        this.createdAt = Instant.now();
    }

    public void markPublished() { this.publishedAt = Instant.now(); }

    public Long getId() { return id; }
    public UUID getEventId() { return eventId; }
    public String getTopic() { return topic; }
    public String getMessageKey() { return messageKey; }
    public String getPayload() { return payload; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getPublishedAt() { return publishedAt; }
}
