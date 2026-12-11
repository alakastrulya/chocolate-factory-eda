package com.eda.productionservice.model;

import jakarta.persistence.*;

@Entity
@Table(name = "production_lines")
public class ProductionLine {

    @Id
    private Long id;
    private String name;
    private String candyType;
    private Integer dailyCapacity;
    private Integer remainingCapacity;

    protected ProductionLine() { }

    public ProductionLine(Long id, String name, String candyType, Integer dailyCapacity) {
        this.id = id;
        this.name = name;
        this.candyType = candyType;
        this.dailyCapacity = dailyCapacity;
        this.remainingCapacity = dailyCapacity;
    }

    // Метода produce() больше нет: мощность списывает атомарный SQL
    // ProductionLineRepository.takeCapacity(), а не Java-код.

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getCandyType() { return candyType; }
    public Integer getDailyCapacity() { return dailyCapacity; }
    public Integer getRemainingCapacity() { return remainingCapacity; }
}
