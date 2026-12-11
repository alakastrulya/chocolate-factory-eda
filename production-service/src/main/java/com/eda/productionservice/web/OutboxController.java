package com.eda.productionservice.web;

import com.eda.productionservice.messaging.OutboxEvent;
import com.eda.productionservice.messaging.OutboxRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Для демо: что лежит в исходящем ящике и сколько ещё не отправлено. */
@RestController
@RequestMapping("/api/outbox")
public class OutboxController {

    private final OutboxRepository outbox;

    public OutboxController(OutboxRepository outbox) {
        this.outbox = outbox;
    }

    @GetMapping
    public Map<String, Object> outbox() {
        List<OutboxEvent> latest = outbox.findTop50ByOrderByIdDesc();
        return Map.of(
                "pending", outbox.countByPublishedAtIsNull(),
                "latest", latest);
    }
}
