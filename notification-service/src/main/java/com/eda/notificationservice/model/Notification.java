package com.eda.notificationservice.model;

import jakarta.persistence.*;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long orderId;
    private String topic;
    @Column(length = 1000)
    private String message;

    protected Notification() { }

    public Notification(Long orderId, String topic, String message) {
        this.orderId = orderId;
        this.topic = topic;
        this.message = message;
    }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public String getTopic() { return topic; }
    public String getMessage() { return message; }
}
