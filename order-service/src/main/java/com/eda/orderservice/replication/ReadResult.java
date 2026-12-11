package com.eda.orderservice.replication;

import java.util.List;
import java.util.Map;

/**
 * Результат чтения: сами строки + откуда они прочитаны и почему.
 * source = "replica" | "primary"; note объясняет, почему не реплика.
 */
public record ReadResult(String source, String note, List<Map<String, Object>> rows) { }
