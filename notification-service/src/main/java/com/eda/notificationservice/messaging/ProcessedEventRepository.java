package com.eda.notificationservice.messaging;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {

    /**
     * Попытка записать «событие обработано».
     * 1 = записали впервые -> обрабатываем.
     * 0 = такая строка уже есть (ON CONFLICT DO NOTHING) -> это дубль.
     */
    @Modifying
    @Query(value = """
            INSERT INTO processed_events (event_id, topic)
            VALUES (CAST(:eventId AS uuid), :topic)
            ON CONFLICT (event_id) DO NOTHING
            """, nativeQuery = true)
    int markProcessed(@Param("eventId") String eventId, @Param("topic") String topic);
}
