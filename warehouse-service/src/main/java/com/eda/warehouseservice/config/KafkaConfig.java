package com.eda.warehouseservice.config;

import com.eda.warehouseservice.event.Events;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaConfig {

    /**
     * Что делать, если обработчик события бросил исключение
     * (конфликт версий, ошибка сериализации в SERIALIZABLE, база недоступна):
     * подождать 200 мс и обработать то же событие заново, до 10 раз.
     * Offset не сдвигается, пока событие не обработано, — оно не потеряется.
     */
    @Bean
    public DefaultErrorHandler errorHandler() {
        return new DefaultErrorHandler(new FixedBackOff(200L, 10L));
    }

    // Все 5 топиков — по 3 партиции. Ключ сообщения = orderId,
    // поэтому события одного заказа всегда попадают в одну партицию (порядок сохраняется),
    // а разные заказы распределяются по 3 партициям и обрабатываются параллельно.
    @Bean NewTopic orderPlaced()          { return topic(Events.ORDER_PLACED); }
    @Bean NewTopic ingredientsReserved()  { return topic(Events.INGREDIENTS_RESERVED); }
    @Bean NewTopic ingredientsShortage()  { return topic(Events.INGREDIENTS_SHORTAGE); }
    @Bean NewTopic productionCompleted()  { return topic(Events.PRODUCTION_COMPLETED); }
    @Bean NewTopic productionFailed()     { return topic(Events.PRODUCTION_FAILED); }

    private static NewTopic topic(String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }
}
