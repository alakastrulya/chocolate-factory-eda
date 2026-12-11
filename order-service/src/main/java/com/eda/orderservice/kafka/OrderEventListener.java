package com.eda.orderservice.kafka;

import com.eda.orderservice.event.Events;
import com.eda.orderservice.event.Events.FactoryEvent;
import com.eda.orderservice.messaging.KafkaRecords;
import com.eda.orderservice.model.OrderStatus;
import com.eda.orderservice.service.OrderService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Слушатели получают ConsumerRecord целиком (а не только JSON-строку),
 * чтобы достать заголовок eventId и имя топика.
 */
@Component
public class OrderEventListener {

    private final OrderService orderService;
    private final ObjectMapper objectMapper;

    public OrderEventListener(OrderService orderService, ObjectMapper objectMapper) {
        this.orderService = orderService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = Events.INGREDIENTS_RESERVED)
    public void onIngredientsReserved(ConsumerRecord<String, String> record) throws JsonProcessingException {
        FactoryEvent e = read(record);
        apply(record, e, OrderStatus.IN_PRODUCTION, "Ingredients reserved, production started");
    }

    @KafkaListener(topics = Events.INGREDIENTS_SHORTAGE)
    public void onIngredientsShortage(ConsumerRecord<String, String> record) throws JsonProcessingException {
        FactoryEvent e = read(record);
        apply(record, e, OrderStatus.REJECTED, e.reason());
    }

    @KafkaListener(topics = Events.PRODUCTION_COMPLETED)
    public void onProductionCompleted(ConsumerRecord<String, String> record) throws JsonProcessingException {
        FactoryEvent e = read(record);
        apply(record, e, OrderStatus.COMPLETED, "Produced on " + e.lineName() + ", batch #" + e.batchId());
    }

    @KafkaListener(topics = Events.PRODUCTION_FAILED)
    public void onProductionFailed(ConsumerRecord<String, String> record) throws JsonProcessingException {
        FactoryEvent e = read(record);
        apply(record, e, OrderStatus.FAILED, e.reason());
    }

    private FactoryEvent read(ConsumerRecord<String, String> record) throws JsonProcessingException {
        return objectMapper.readValue(record.value(), FactoryEvent.class);
    }

    private void apply(ConsumerRecord<String, String> record, FactoryEvent e, OrderStatus status, String reason) {
        orderService.applyEvent(KafkaRecords.eventId(record), record.topic(), e.orderId(), status, reason);
    }
}
