package com.eda.productionservice.messaging;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface OutboxRepository extends JpaRepository<OutboxEvent, Long> {

    /**
     * Взять следующую пачку неотправленных событий и заблокировать их.
     * ORDER BY id      — отправляем в том порядке, в каком события возникли.
     * FOR UPDATE       — пока мы отправляем, эти строки никто другой не трогает.
     * SKIP LOCKED      — если запущено два экземпляра сервиса, второй не ждёт
     *                    и не берёт те же строки, а пропускает их и берёт следующие.
     */
    @Query(value = """
            SELECT * FROM outbox_events
             WHERE published_at IS NULL
             ORDER BY id
             LIMIT :limit
             FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<OutboxEvent> lockNextBatch(@Param("limit") int limit);

    long countByPublishedAtIsNull();

    List<OutboxEvent> findTop50ByOrderByIdDesc();

    /** Уборка: отправленные события старше заданного момента больше не нужны. */
    @Modifying
    @Query(value = "DELETE FROM outbox_events WHERE published_at < :before", nativeQuery = true)
    int deletePublishedBefore(@Param("before") Instant before);
}
