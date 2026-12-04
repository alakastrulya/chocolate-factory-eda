package com.eda.warehouseservice.model;

import jakarta.persistence.*;

@Entity
@Table(name = "ingredients")
public class Ingredient {

    @Id
    private String code;
    private String name;
    private Integer stockGrams;

    protected Ingredient() { }

    public Ingredient(String code, String name, Integer stockGrams) {
        this.code = code;
        this.name = name;
        this.stockGrams = stockGrams;
    }

    public void take(int grams) { this.stockGrams -= grams; }
    public void putBack(int grams) { this.stockGrams += grams; }

    public String getCode() { return code; }
    public String getName() { return name; }
    public Integer getStockGrams() { return stockGrams; }
}
