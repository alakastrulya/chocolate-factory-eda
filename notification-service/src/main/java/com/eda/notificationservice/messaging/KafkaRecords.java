package com.eda.notificationservice.messaging;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;

import java.nio.charset.StandardCharsets;

/** Мелкие помощники для работы с сообщениями Kafka. */
public final class KafkaRecords {

    public static final String EVENT_ID_HEADER = "eventId";

    private KafkaRecords() { }   // утилитный класс: объекты не создаём

    /** Достать eventId из заголовков сообщения (или null, если его нет). */
    public static String eventId(ConsumerRecord<?, ?> record) {
        Header header = record.headers().lastHeader(EVENT_ID_HEADER);
        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }
}
