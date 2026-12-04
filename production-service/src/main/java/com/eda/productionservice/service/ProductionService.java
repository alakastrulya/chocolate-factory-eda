package com.eda.productionservice.service;

import com.eda.productionservice.event.Events;
import com.eda.productionservice.model.Batch;
import com.eda.productionservice.model.BatchStatus;
import com.eda.productionservice.model.ProductionLine;
import com.eda.productionservice.repository.BatchRepository;
import com.eda.productionservice.repository.ProductionLineRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductionService {

    private static final Logger log = LoggerFactory.getLogger(ProductionService.class);

    private final ProductionLineRepository lines;
    private final BatchRepository batches;
    private final KafkaTemplate<String, Object> kafka;

    public ProductionService(ProductionLineRepository lines, BatchRepository batches,
                             KafkaTemplate<String, Object> kafka) {
        this.lines = lines;
        this.batches = batches;
        this.kafka = kafka;
    }

    @Transactional
    public void produce(Events.IngredientsReserved e) {
        String key = e.orderId().toString();
        ProductionLine line = lines.findFirstByCandyType(e.candyType()).orElse(null);

        if (line == null || line.getRemainingCapacity() < e.quantity()) {
            String reason = line == null
                    ? "No production line for " + e.candyType()
                    : line.getName() + " capacity exceeded (requested " + e.quantity()
                      + ", remaining today " + line.getRemainingCapacity() + ")";
            batches.save(new Batch(e.orderId(), line == null ? null : line.getName(), e.candyType(),
                    e.quantity(), BatchStatus.FAILED, reason));
            kafka.send(Events.PRODUCTION_FAILED, key,
                    new Events.ProductionFailed(e.orderId(), e.candyType(), e.quantity(), reason));
            log.info("Order #{} -> {} ({})", e.orderId(), Events.PRODUCTION_FAILED, reason);
            return;
        }

        line.produce(e.quantity());
        Batch batch = batches.save(new Batch(e.orderId(), line.getName(), e.candyType(),
                e.quantity(), BatchStatus.COMPLETED, null));
        kafka.send(Events.PRODUCTION_COMPLETED, key,
                new Events.ProductionCompleted(e.orderId(), e.candyType(), e.quantity(), line.getName(), batch.getId()));
        log.info("Order #{} -> {} (batch #{} on {})", e.orderId(), Events.PRODUCTION_COMPLETED, batch.getId(), line.getName());
    }
}
