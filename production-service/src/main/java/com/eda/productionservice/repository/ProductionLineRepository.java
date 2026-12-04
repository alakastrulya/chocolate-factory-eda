package com.eda.productionservice.repository;

import com.eda.productionservice.model.ProductionLine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ProductionLineRepository extends JpaRepository<ProductionLine, Long> {
    Optional<ProductionLine> findFirstByCandyType(String candyType);
}
