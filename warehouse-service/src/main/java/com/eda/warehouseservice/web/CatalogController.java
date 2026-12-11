package com.eda.warehouseservice.web;

import com.eda.warehouseservice.repository.CatalogRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * GET /api/catalog                                   — весь каталог
 * GET /api/catalog?filter={"tags":["premium"]}       — только premium
 * GET /api/catalog?filter={"allergens":["NUTS"]}     — где есть орехи
 */
@RestController
@RequestMapping("/api/catalog")
public class CatalogController {

    private final CatalogRepository catalog;

    public CatalogController(CatalogRepository catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    public List<Map<String, Object>> find(@RequestParam(required = false) String filter) {
        return catalog.find(filter);
    }
}
