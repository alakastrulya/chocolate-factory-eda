package com.eda.productionservice.repository;

import com.eda.productionservice.model.Batch;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BatchRepository extends JpaRepository<Batch, Long> {
    boolean existsByOrderId(Long orderId);
}
