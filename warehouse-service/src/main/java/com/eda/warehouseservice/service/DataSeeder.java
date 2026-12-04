package com.eda.warehouseservice.service;

import com.eda.warehouseservice.model.Ingredient;
import com.eda.warehouseservice.model.RecipeItem;
import com.eda.warehouseservice.repository.IngredientRepository;
import com.eda.warehouseservice.repository.RecipeItemRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class DataSeeder implements CommandLineRunner {

    private final IngredientRepository ingredients;
    private final RecipeItemRepository recipes;

    public DataSeeder(IngredientRepository ingredients, RecipeItemRepository recipes) {
        this.ingredients = ingredients;
        this.recipes = recipes;
    }

    @Override
    public void run(String... args) {
        if (ingredients.count() == 0) {
            ingredients.saveAll(List.of(
                    new Ingredient("COCOA",    "Cocoa mass", 5000),
                    new Ingredient("SUGAR",    "Sugar",      5000),
                    new Ingredient("MILK",     "Milk powder", 5000),
                    new Ingredient("HAZELNUT", "Hazelnut",    500)));
        }
        if (recipes.count() == 0) {
            recipes.saveAll(List.of(

                    new RecipeItem("TRUFFLE", "COCOA", 10),
                    new RecipeItem("TRUFFLE", "SUGAR", 5),
                    new RecipeItem("TRUFFLE", "MILK", 5),
                    new RecipeItem("CARAMEL", "SUGAR", 12),
                    new RecipeItem("CARAMEL", "MILK", 8),
                    new RecipeItem("PRALINE", "COCOA", 6),
                    new RecipeItem("PRALINE", "SUGAR", 4),
                    new RecipeItem("PRALINE", "HAZELNUT", 10)));
        }
    }
}
