package com.eda.warehouseservice.repository;

import com.eda.warehouseservice.model.RecipeItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RecipeItemRepository extends JpaRepository<RecipeItem, Long> {
    List<RecipeItem> findByCandyType(String candyType);
}
