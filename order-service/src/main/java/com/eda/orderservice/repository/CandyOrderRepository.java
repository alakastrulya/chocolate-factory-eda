package com.eda.orderservice.repository;

import com.eda.orderservice.model.CandyOrder;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CandyOrderRepository extends JpaRepository<CandyOrder, Long> { }
