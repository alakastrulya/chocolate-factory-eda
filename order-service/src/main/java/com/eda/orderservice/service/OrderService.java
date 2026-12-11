package com.eda.orderservice.service;

import com.eda.orderservice.event.Events;
import com.eda.orderservice.messaging.IdempotencyGuard;
import com.eda.orderservice.messaging.OutboxWriter;
import com.eda.orderservice.model.CandyOrder;
import com.eda.orderservice.model.OrderStatus;
import com.eda.orderservice.repository.CandyOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final CandyOrderRepository repository;
    private final OutboxWriter outbox;
    private final IdempotencyGuard idempotency;

    public OrderService(CandyOrderRepository repository, OutboxWriter outbox, IdempotencyGuard idempotency) {
        this.repository = repository;
        this.outbox = outbox;
        this.idempotency = idempotency;
    }

    /**
     * Одна транзакция = две вставки: заказ в candy_orders и событие в outbox_events.
     * Либо сохраняются обе, либо ни одной. В Kafka событие отправит OutboxPublisher.
     */
    @Transactional
    public CandyOrder placeOrder(String customerName, String candyType, Integer quantity, String priority) {
        String safePriority = "EXPRESS".equalsIgnoreCase(priority) ? "EXPRESS" : "NORMAL";
        CandyOrder order = repository.save(new CandyOrder(customerName, candyType, quantity, safePriority));
        outbox.add(Events.ORDER_PLACED, order.getId(),
                new Events.OrderPlaced(order.getId(), customerName, candyType, quantity, safePriority),
                Events.ORDER_PLACED_SCHEMA_VERSION);
        log.info("Order #{} PENDING -> {} written to outbox", order.getId(), Events.ORDER_PLACED);
        return order;
    }

    /** Реакция на событие другого сервиса: сменить статус заказа. */
    @Transactional
    public void applyEvent(String eventId, String topic, Long orderId, OrderStatus newStatus, String reason) {
        if (!idempotency.firstTime(eventId, topic)) {
            return;
        }
        repository.findById(orderId).ifPresent(order -> {
            // Менять можно только «живой» заказ. Если событие пришло позже, чем
            // финальное (например, IN_PRODUCTION после COMPLETED), оно игнорируется.
            if (order.getStatus() == OrderStatus.PENDING || order.getStatus() == OrderStatus.IN_PRODUCTION) {
                order.changeStatus(newStatus, reason);
                log.info("Order #{} -> {} ({})", orderId, newStatus, reason);
            }
        });
    }
}
