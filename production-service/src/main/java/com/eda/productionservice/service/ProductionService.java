package com.eda.productionservice.service;

import com.eda.productionservice.event.Events;
import com.eda.productionservice.messaging.IdempotencyGuard;
import com.eda.productionservice.messaging.OutboxWriter;
import com.eda.productionservice.model.Batch;
import com.eda.productionservice.model.BatchStatus;
import com.eda.productionservice.model.ProductionLine;
import com.eda.productionservice.repository.BatchRepository;
import com.eda.productionservice.repository.ProductionLineRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductionService {

    private static final Logger log = LoggerFactory.getLogger(ProductionService.class);

    private final ProductionLineRepository lines;
    private final BatchRepository batches;
    private final OutboxWriter outbox;
    private final IdempotencyGuard idempotency;

    public ProductionService(ProductionLineRepository lines, BatchRepository batches,
                             OutboxWriter outbox, IdempotencyGuard idempotency) {
        this.lines = lines;
        this.batches = batches;
        this.outbox = outbox;
        this.idempotency = idempotency;
    }

    @Transactional
    public void produce(String eventId, String topic, Events.IngredientsReserved e) {
        if (!idempotency.firstTime(eventId, topic)) {
            return;
        }
        if (batches.existsByOrderId(e.orderId())) {   // бизнес-ключ: партия под заказ уже есть
            log.info("Order #{}: batch already exists, skipped", e.orderId());
            return;
        }

        ProductionLine line = lines.findFirstByCandyType(e.candyType()).orElse(null);
        if (line == null) {
            fail(e, null, "No production line for " + e.candyType());
            return;
        }

        // Проверка и списание мощности — одним атомарным UPDATE.
        int updated = lines.takeCapacity(e.candyType(), e.quantity());
        if (updated == 0) {
            fail(e, line.getName(), line.getName() + " capacity exceeded (requested " + e.quantity() + ")");
            return;
        }

        Batch batch = batches.save(new Batch(e.orderId(), line.getName(), e.candyType(),
                e.quantity(), BatchStatus.COMPLETED, null));
        outbox.add(Events.PRODUCTION_COMPLETED, e.orderId(),
                new Events.ProductionCompleted(e.orderId(), e.candyType(), e.quantity(), line.getName(), batch.getId()));
        log.info("Order #{} -> {} (batch #{} on {})", e.orderId(), Events.PRODUCTION_COMPLETED,
                batch.getId(), line.getName());
    }

    private void fail(Events.IngredientsReserved e, String lineName, String reason) {
        batches.save(new Batch(e.orderId(), lineName, e.candyType(), e.quantity(), BatchStatus.FAILED, reason));
        outbox.add(Events.PRODUCTION_FAILED, e.orderId(),
                new Events.ProductionFailed(e.orderId(), e.candyType(), e.quantity(), reason));
        log.info("Order #{} -> {} ({})", e.orderId(), Events.PRODUCTION_FAILED, reason);
    }
}
