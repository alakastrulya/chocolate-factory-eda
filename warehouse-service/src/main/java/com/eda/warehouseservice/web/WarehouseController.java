package com.eda.warehouseservice.web;

import com.eda.warehouseservice.model.Ingredient;
import com.eda.warehouseservice.model.RecipeItem;
import com.eda.warehouseservice.model.Reservation;
import com.eda.warehouseservice.repository.IngredientRepository;
import com.eda.warehouseservice.repository.RecipeItemRepository;
import com.eda.warehouseservice.repository.ReservationRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class WarehouseController {

    private final IngredientRepository ingredients;
    private final RecipeItemRepository recipes;
    private final ReservationRepository reservations;

    public WarehouseController(IngredientRepository ingredients, RecipeItemRepository recipes,
                               ReservationRepository reservations) {
        this.ingredients = ingredients;
        this.recipes = recipes;
        this.reservations = reservations;
    }

    @GetMapping("/ingredients")
    public List<Ingredient> ingredients() { return ingredients.findAll(); }

    @GetMapping("/recipes")
    public List<RecipeItem> recipes() { return recipes.findAll(); }

    @GetMapping("/reservations")
    public List<Reservation> reservations() { return reservations.findAll(); }
}
