package com.eda.warehouseservice.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Каталог конфет: атрибуты хранятся как JSON-документ (колонка JSONB).
 * Поиск по содержимому документа — оператор @> («левый JSON содержит правый»),
 * его ускоряет GIN-индекс candy_catalog_attributes_gin.
 */
@Repository
public class CatalogRepository {

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public CatalogRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    /** filterJson = null -> весь каталог; иначе, например, {"tags":["premium"]} */
    public List<Map<String, Object>> find(String filterJson) {
        String sql = """
                SELECT candy_type, display_name, attributes::text AS attributes
                  FROM candy_catalog
                """;
        if (filterJson == null || filterJson.isBlank()) {
            return jdbc.query(sql + " ORDER BY candy_type", (rs, i) -> row(
                    rs.getString("candy_type"), rs.getString("display_name"), rs.getString("attributes")));
        }
        return jdbc.query(sql + " WHERE attributes @> CAST(? AS jsonb) ORDER BY candy_type",
                (rs, i) -> row(rs.getString("candy_type"), rs.getString("display_name"), rs.getString("attributes")),
                filterJson);
    }

    /** JSON-текст из базы превращаем в JsonNode, чтобы в ответе API был объект, а не строка. */
    private Map<String, Object> row(String candyType, String displayName, String attributesJson) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("candyType", candyType);
        row.put("displayName", displayName);
        try {
            JsonNode attributes = objectMapper.readTree(attributesJson);
            row.put("attributes", attributes);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Broken JSON in candy_catalog for " + candyType, e);
        }
        return row;
    }
}
