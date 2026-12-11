package com.eda.notificationservice.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaErrorConfig {

    /**
     * Обработчик ошибок для всех @KafkaListener сервиса.
     * 1) Временная ошибка (конфликт версий, база на секунду недоступна):
     *    ждём 200 мс и повторяем, до 10 раз.
     * 2) Не получилось 10 раз, или ошибка заведомо постоянная (битый JSON):
     *    перекладываем сообщение в топик <исходный>.DLT («dead letter topic»)
     *    и идём дальше. Партиция не застревает, сообщение не теряется.
     */
    @Bean
    public DefaultErrorHandler errorHandler(KafkaTemplate<String, String> kafka) {
        DeadLetterPublishingRecoverer toDeadLetter = new DeadLetterPublishingRecoverer(kafka,
                (record, exception) -> new TopicPartition(record.topic() + ".DLT", record.partition()));

        DefaultErrorHandler handler = new DefaultErrorHandler(toDeadLetter, new FixedBackOff(200L, 10L));
        // Битый JSON не починится от повторов — сразу в DLT.
        handler.addNotRetryableExceptions(JsonProcessingException.class);
        return handler;
    }
}
