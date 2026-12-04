package com.eda.productionservice.kafka;

import com.eda.productionservice.event.Events;
import com.eda.productionservice.service.ProductionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;


@Component
public class ProductionEventListener {

    private final ProductionService productionService;
    private final ObjectMapper objectMapper;

    public ProductionEventListener(ProductionService productionService, ObjectMapper objectMapper) {
        this.productionService = productionService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = Events.INGREDIENTS_RESERVED)
    public void onIngredientsReserved(String json) throws Exception {
        Events.IngredientsReserved e = objectMapper.readValue(json, Events.IngredientsReserved.class);
        Thread.sleep(3000);
        productionService.produce(e);
    }
}
