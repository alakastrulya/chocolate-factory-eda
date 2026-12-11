package com.eda.warehouseservice.model;

import jakarta.persistence.*;

/**
 * Строка таблицы ingredients.
 *
 * Важно: у класса НЕТ методов, которые меняют остаток (раньше были take/putBack).
 * Все изменения остатка идут явными SQL-запросами из IngredientRepository —
 * так видно, какой именно запрос уходит в базу в каждом режиме блокировки.
 * Hibernate этот объект только читает.
 */
@Entity
@Table(name = "ingredients")
public class Ingredient {

    @Id
    private String code;
    private String name;
    private Integer stockGrams;
    private Long version;

    protected Ingredient() { }

    public String getCode() { return code; }
    public String getName() { return name; }
    public Integer getStockGrams() { return stockGrams; }
    public Long getVersion() { return version; }
}
