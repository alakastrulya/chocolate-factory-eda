package com.eda.orderservice.kafka;

import com.eda.orderservice.event.Events;
import com.eda.orderservice.event.Events.FactoryEvent;
import com.eda.orderservice.model.OrderStatus;
import com.eda.orderservice.service.OrderService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class OrderEventListener {

    private final OrderService orderService;
    private final ObjectMapper objectMapper;

    public OrderEventListener(OrderService orderService, ObjectMapper objectMapper) {
        this.orderService = orderService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = Events.INGREDIENTS_RESERVED)
    public void onIngredientsReserved(String json) throws Exception {
        FactoryEvent e = objectMapper.readValue(json, FactoryEvent.class);
        orderService.updateStatus(e.orderId(), OrderStatus.IN_PRODUCTION, "Ingredients reserved, production started");
    }

    @KafkaListener(topics = Events.INGREDIENTS_SHORTAGE)
    public void onIngredientsShortage(String json) throws Exception {
        FactoryEvent e = objectMapper.readValue(json, FactoryEvent.class);
        orderService.updateStatus(e.orderId(), OrderStatus.REJECTED, e.reason());
    }

    @KafkaListener(topics = Events.PRODUCTION_COMPLETED)
    public void onProductionCompleted(String json) throws Exception {
        FactoryEvent e = objectMapper.readValue(json, FactoryEvent.class);
        orderService.updateStatus(e.orderId(), OrderStatus.COMPLETED,
                "Produced on " + e.lineName() + ", batch #" + e.batchId());
    }

    @KafkaListener(topics = Events.PRODUCTION_FAILED)
    public void onProductionFailed(String json) throws Exception {
        FactoryEvent e = objectMapper.readValue(json, FactoryEvent.class);
        orderService.updateStatus(e.orderId(), OrderStatus.FAILED, e.reason());
    }
}
