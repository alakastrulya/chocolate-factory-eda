package com.eda.warehouseservice.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * Проверка целостности склада: сравниваем остаток в ingredients
 * с суммой всех движений в журнале stock_movements.
 * difference = 0  -> всё честно.
 * difference != 0 -> часть списаний «потерялась» (lost update).
 */
@Repository
public class AuditRepository {

    private static final String AUDIT_SQL = """
            SELECT i.code,
                   i.stock_grams                                   AS actual_grams,
                   COALESCE(SUM(m.delta_grams), 0)                 AS journal_grams,
                   i.stock_grams - COALESCE(SUM(m.delta_grams), 0) AS difference
              FROM ingredients i
              LEFT JOIN stock_movements m ON m.ingredient_code = i.code
             GROUP BY i.code, i.stock_grams
             ORDER BY i.code
            """;

    private final JdbcTemplate jdbc;

    public AuditRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> audit() {
        return jdbc.queryForList(AUDIT_SQL);
    }
}
