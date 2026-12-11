package com.eda.orderservice.web;

import com.eda.orderservice.replication.ReplicaReader;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Для демо репликации: состояние, пауза и продолжение применения WAL на реплике. */
@RestController
@RequestMapping("/api/replication")
public class ReplicationController {

    private final ReplicaReader reader;

    public ReplicationController(ReplicaReader reader) {
        this.reader = reader;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return reader.status();
    }

    @PostMapping("/pause")
    public Map<String, Object> pause() {
        reader.pauseReplay();
        return reader.status();
    }

    @PostMapping("/resume")
    public Map<String, Object> resume() {
        reader.resumeReplay();
        return reader.status();
    }
}
