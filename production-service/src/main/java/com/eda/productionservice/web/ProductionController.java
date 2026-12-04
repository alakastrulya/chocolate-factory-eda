package com.eda.productionservice.web;

import com.eda.productionservice.model.Batch;
import com.eda.productionservice.model.ProductionLine;
import com.eda.productionservice.repository.BatchRepository;
import com.eda.productionservice.repository.ProductionLineRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ProductionController {

    private final ProductionLineRepository lines;
    private final BatchRepository batches;

    public ProductionController(ProductionLineRepository lines, BatchRepository batches) {
        this.lines = lines;
        this.batches = batches;
    }

    @GetMapping("/lines")
    public List<ProductionLine> lines() { return lines.findAll(); }

    @GetMapping("/batches")
    public List<Batch> batches() { return batches.findAll(); }
}
