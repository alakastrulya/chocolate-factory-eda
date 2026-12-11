package com.eda.notificationservice.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Каждый сервис объявляет все 5 топиков с 3 партициями.
 * Кто бы ни запустился первым, топики будут созданы правильно
 * (а не автоматически брокером с 1 партицией по умолчанию).
 * Если топик уже есть — KafkaAdmin ничего не ломает.
 */
@Configuration
public class KafkaTopicsConfig {

    @Bean NewTopic orderPlaced()         { return topic("order.placed"); }
    @Bean NewTopic ingredientsReserved() { return topic("ingredients.reserved"); }
    @Bean NewTopic ingredientsShortage() { return topic("ingredients.shortage"); }
    @Bean NewTopic productionCompleted() { return topic("production.completed"); }
    @Bean NewTopic productionFailed()    { return topic("production.failed"); }

    private static NewTopic topic(String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }
}
