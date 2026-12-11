package com.eda.productionservice.messaging;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Фоновый «почтальон»: раз в полсекунды забирает неотправленные события
 * из outbox_events и отправляет их в Kafka.
 */
@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final int BATCH_SIZE = 100;

    private final OutboxRepository outbox;
    private final KafkaTemplate<String, String> kafka;

    public OutboxPublisher(OutboxRepository outbox, KafkaTemplate<String, String> kafka) {
        this.outbox = outbox;
        this.kafka = kafka;
    }

    @Scheduled(fixedDelayString = "${outbox.poll-interval-ms:500}")
    @Transactional
    public void publishPending() {
        List<OutboxEvent> batch = outbox.lockNextBatch(BATCH_SIZE);

        for (OutboxEvent event : batch) {
            ProducerRecord<String, String> record =
                    new ProducerRecord<>(event.getTopic(), event.getMessageKey(), event.getPayload());
            // eventId едет в заголовке сообщения: это метаданные, а не бизнес-данные.
            record.headers().add(KafkaRecords.EVENT_ID_HEADER,
                    event.getEventId().toString().getBytes(StandardCharsets.UTF_8));
            // Тип и версия формата — тоже метаданные: по ним потребитель понимает,
            // как читать тело, не заглядывая в него.
            record.headers().add(KafkaRecords.EVENT_TYPE_HEADER,
                    event.getEventType().getBytes(StandardCharsets.UTF_8));
            record.headers().add(KafkaRecords.SCHEMA_VERSION_HEADER,
                    String.valueOf(event.getSchemaVersion()).getBytes(StandardCharsets.UTF_8));
            try {
                // .get() = ждём подтверждения от брокера, что сообщение записано.
                kafka.send(record).get(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                // Kafka недоступна. Это событие и все следующие остаются в outbox
                // (published_at = NULL), следующий запуск через 500 мс попробует снова.
                // Уже отправленные в этой пачке будут помечены при коммите.
                log.warn("Kafka unavailable, outbox event #{} ({}) stays pending: {}",
                        event.getId(), event.getTopic(), e.getMessage());
                return;
            }
            event.markPublished();   // Hibernate сам сделает UPDATE при коммите
            log.info("Outbox #{} -> {} ({} v{}, key {}, eventId {})", event.getId(), event.getTopic(),
                    event.getEventType(), event.getSchemaVersion(), event.getMessageKey(), event.getEventId());
        }
    }

    /** Раз в час удаляем события, отправленные больше 7 дней назад. */
    @Scheduled(fixedDelay = 3_600_000)
    @Transactional
    public void cleanUp() {
        int deleted = outbox.deletePublishedBefore(Instant.now().minus(Duration.ofDays(7)));
        if (deleted > 0) {
            log.info("Outbox cleanup: {} old events deleted", deleted);
        }
    }
}
