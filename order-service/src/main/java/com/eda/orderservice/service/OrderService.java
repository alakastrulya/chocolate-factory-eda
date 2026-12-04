package com.eda.orderservice.service;

import com.eda.orderservice.event.Events;
import com.eda.orderservice.model.CandyOrder;
import com.eda.orderservice.model.OrderStatus;
import com.eda.orderservice.repository.CandyOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final CandyOrderRepository repository;
    private final KafkaTemplate<String, Object> kafka;

    public OrderService(CandyOrderRepository repository, KafkaTemplate<String, Object> kafka) {
        this.repository = repository;
        this.kafka = kafka;
    }

    @Transactional
    public CandyOrder placeOrder(String customerName, String candyType, Integer quantity) {
        CandyOrder order = repository.save(new CandyOrder(customerName, candyType, quantity));
        kafka.send(Events.ORDER_PLACED, order.getId().toString(),
                new Events.OrderPlaced(order.getId(), customerName, candyType, quantity));
        log.info("Order #{} PENDING -> published {}", order.getId(), Events.ORDER_PLACED);
        return order;
    }

    @Transactional
    public void updateStatus(Long orderId, OrderStatus newStatus, String reason) {
        repository.findById(orderId).ifPresent(order -> {

            if (order.getStatus() == OrderStatus.PENDING || order.getStatus() == OrderStatus.IN_PRODUCTION) {
                order.changeStatus(newStatus, reason);
                log.info("Order #{} -> {} ({})", orderId, newStatus, reason);
            }
        });
    }
}
