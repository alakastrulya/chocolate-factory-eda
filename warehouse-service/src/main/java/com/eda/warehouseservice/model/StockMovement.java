package com.eda.warehouseservice.model;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Строка журнала движений склада (stock_movements).
 * Журнал только пополняется — строки никогда не меняются и не удаляются.
 */
@Entity
@Table(name = "stock_movements")
public class StockMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String ingredientCode;
    private Long orderId;
    private Integer deltaGrams;
    private String reason;
    private Instant createdAt;

    protected StockMovement() { }

    public StockMovement(String ingredientCode, Long orderId, int deltaGrams, String reason) {
        this.ingredientCode = ingredientCode;
        this.orderId = orderId;
        this.deltaGrams = deltaGrams;
        this.reason = reason;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getIngredientCode() { return ingredientCode; }
    public Long getOrderId() { return orderId; }
    public Integer getDeltaGrams() { return deltaGrams; }
    public String getReason() { return reason; }
    public Instant getCreatedAt() { return createdAt; }
}
