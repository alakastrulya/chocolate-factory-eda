package com.eda.warehouseservice.model;

import jakarta.persistence.*;

@Entity
@Table(name = "reservations")
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long orderId;
    private String candyType;
    private Integer quantity;
    private String details;

    @Enumerated(EnumType.STRING)
    private ReservationStatus status;

    protected Reservation() { }

    public Reservation(Long orderId, String candyType, Integer quantity, String details) {
        this.orderId = orderId;
        this.candyType = candyType;
        this.quantity = quantity;
        this.details = details;
        this.status = ReservationStatus.RESERVED;
    }

    public void setStatus(ReservationStatus status) { this.status = status; }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public String getCandyType() { return candyType; }
    public Integer getQuantity() { return quantity; }
    public String getDetails() { return details; }
    public ReservationStatus getStatus() { return status; }
}
