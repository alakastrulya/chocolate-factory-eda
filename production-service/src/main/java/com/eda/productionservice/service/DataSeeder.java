package com.eda.productionservice.service;

import com.eda.productionservice.model.ProductionLine;
import com.eda.productionservice.repository.ProductionLineRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;


@Component
public class DataSeeder implements CommandLineRunner {

    private final ProductionLineRepository lines;

    public DataSeeder(ProductionLineRepository lines) {
        this.lines = lines;
    }

    @Override
    public void run(String... args) {
        if (lines.count() == 0) {
            lines.saveAll(List.of(
                    new ProductionLine(1L, "Line A (truffles)", "TRUFFLE", 500),
                    new ProductionLine(2L, "Line B (caramel)",  "CARAMEL", 200),
                    new ProductionLine(3L, "Line C (praline)",  "PRALINE", 100)));
        }
    }
}
