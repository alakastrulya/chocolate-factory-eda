package com.eda.orderservice.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "candy_orders")
public class CandyOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String customerName;
    private String candyType;
    private Integer quantity;
    private String priority;     // NORMAL | EXPRESS (появилось в V3)

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    private String statusReason;
    private Instant updatedAt;

    protected CandyOrder() { }

    public CandyOrder(String customerName, String candyType, Integer quantity, String priority) {
        this.customerName = customerName;
        this.candyType = candyType;
        this.quantity = quantity;
        this.priority = priority;
        changeStatus(OrderStatus.PENDING, "Waiting for ingredients");
    }

    public void changeStatus(OrderStatus status, String reason) {
        this.status = status;
        this.statusReason = reason;
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getCustomerName() { return customerName; }
    public String getCandyType() { return candyType; }
    public Integer getQuantity() { return quantity; }
    public String getPriority() { return priority; }
    public OrderStatus getStatus() { return status; }
    public String getStatusReason() { return statusReason; }
    public Instant getUpdatedAt() { return updatedAt; }
}
