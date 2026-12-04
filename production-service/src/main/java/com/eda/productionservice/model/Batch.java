package com.eda.productionservice.model;

import jakarta.persistence.*;


@Entity
@Table(name = "batches")
public class Batch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long orderId;
    private String lineName;
    private String candyType;
    private Integer quantity;

    @Enumerated(EnumType.STRING)
    private BatchStatus status;
    private String reason;

    protected Batch() { }

    public Batch(Long orderId, String lineName, String candyType, Integer quantity,
                 BatchStatus status, String reason) {
        this.orderId = orderId;
        this.lineName = lineName;
        this.candyType = candyType;
        this.quantity = quantity;
        this.status = status;
        this.reason = reason;
    }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public String getLineName() { return lineName; }
    public String getCandyType() { return candyType; }
    public Integer getQuantity() { return quantity; }
    public BatchStatus getStatus() { return status; }
    public String getReason() { return reason; }
}
