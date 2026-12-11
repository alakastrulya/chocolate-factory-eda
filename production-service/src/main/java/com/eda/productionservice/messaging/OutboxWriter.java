package com.eda.productionservice.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Единственный способ «отправить событие» из бизнес-кода.
 * Не отправляет в Kafka, а пишет строку в outbox_events.
 */
@Component
public class OutboxWriter {

    private final OutboxRepository outbox;
    private final ObjectMapper objectMapper;

    public OutboxWriter(OutboxRepository outbox, ObjectMapper objectMapper) {
        this.outbox = outbox;
        this.objectMapper = objectMapper;
    }

    /**
     * MANDATORY: метод можно вызвать ТОЛЬКО внутри уже открытой транзакции.
     * Если кто-то вызовет его без транзакции, Spring бросит исключение.
     * Так паттерн Outbox нельзя случайно сломать.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void add(String topic, Long orderId, Object event) {
        add(topic, orderId, event, 1);
    }

    /**
     * То же, но с явной версией схемы события. Версию повышаем, когда меняется
     * формат события (например, OrderPlaced v2 получил поле priority).
     * Тип события = имя Java-класса record'а: OrderPlaced, IngredientsReserved...
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void add(String topic, Long orderId, Object event, int schemaVersion) {
        String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize event for topic " + topic, e);
        }
        outbox.save(new OutboxEvent(topic, orderId.toString(), payload,
                event.getClass().getSimpleName(), schemaVersion));
    }
}
