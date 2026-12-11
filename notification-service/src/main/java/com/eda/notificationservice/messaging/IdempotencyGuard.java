package com.eda.notificationservice.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * «Охранник» на входе в обработчик события.
 * Вызывается в той же транзакции, что и бизнес-логика:
 * если бизнес-логика откатится, откатится и отметка «обработано».
 */
@Component
public class IdempotencyGuard {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyGuard.class);

    private final ProcessedEventRepository processed;

    public IdempotencyGuard(ProcessedEventRepository processed) {
        this.processed = processed;
    }

    /** true — событие пришло впервые, его надо обработать; false — дубль, пропустить. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean firstTime(String eventId, String topic) {
        if (eventId == null) {
            // Сообщение без заголовка eventId (например, отправлено руками из консоли):
            // проверить нечем, обрабатываем как есть.
            return true;
        }
        boolean first = processed.markProcessed(eventId, topic) == 1;
        if (!first) {
            log.info("Duplicate event {} from {} skipped", eventId, topic);
        }
        return first;
    }
}
