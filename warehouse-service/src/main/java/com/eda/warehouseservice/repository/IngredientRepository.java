package com.eda.warehouseservice.repository;

import com.eda.warehouseservice.model.Ingredient;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IngredientRepository extends JpaRepository<Ingredient, String> { }
