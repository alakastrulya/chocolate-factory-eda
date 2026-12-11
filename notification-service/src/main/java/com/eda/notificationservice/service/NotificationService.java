package com.eda.notificationservice.service;

import com.eda.notificationservice.messaging.IdempotencyGuard;
import com.eda.notificationservice.model.Notification;
import com.eda.notificationservice.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository repository;
    private final IdempotencyGuard idempotency;

    public NotificationService(NotificationRepository repository, IdempotencyGuard idempotency) {
        this.repository = repository;
        this.idempotency = idempotency;
    }

    /**
     * Отметка «обработано» и само уведомление сохраняются в одной транзакции.
     * Без этого повторная доставка события создала бы второе одинаковое уведомление.
     */
    @Transactional
    public void save(String eventId, String topic, long orderId, String text) {
        if (!idempotency.firstTime(eventId, topic)) {
            return;
        }
        repository.save(new Notification(orderId, topic, "Order #" + orderId + ": " + text));
        log.info("NOTIFY order #{}: {}", orderId, text);
    }
}
