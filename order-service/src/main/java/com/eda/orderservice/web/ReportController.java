package com.eda.orderservice.web;

import com.eda.orderservice.replication.ReadResult;
import com.eda.orderservice.replication.ReplicaReader;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Отчёты читаются с РЕПЛИКИ: тяжёлые агрегирующие запросы не нагружают primary,
 * который принимает заказы. Ответ показывает, откуда реально прочитаны данные.
 */
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private static final String BY_CANDY_SQL = """
            SELECT candy_type,
                   count(*)                                                AS orders,
                   sum(quantity)                                           AS pieces,
                   count(*) FILTER (WHERE status = 'COMPLETED')            AS completed,
                   count(*) FILTER (WHERE status IN ('REJECTED','FAILED')) AS not_completed,
                   count(*) FILTER (WHERE status IN ('PENDING','IN_PRODUCTION')) AS in_progress
              FROM candy_orders
             GROUP BY candy_type
             ORDER BY candy_type
            """;

    private static final String BY_STATUS_SQL = """
            SELECT status, count(*) AS orders, max(updated_at) AS last_change
              FROM candy_orders
             GROUP BY status
             ORDER BY orders DESC
            """;

    private final ReplicaReader reader;

    public ReportController(ReplicaReader reader) {
        this.reader = reader;
    }

    /** minLsn — необязательный: значение заголовка X-Commit-LSN из ответа на POST /api/orders. */
    @GetMapping("/orders-by-candy")
    public ReadResult byCandy(@RequestParam(required = false) String minLsn) {
        return reader.query(BY_CANDY_SQL, minLsn);
    }

    @GetMapping("/orders-by-status")
    public ReadResult byStatus(@RequestParam(required = false) String minLsn) {
        return reader.query(BY_STATUS_SQL, minLsn);
    }
}
