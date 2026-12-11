package com.eda.warehouseservice.web;

import com.eda.warehouseservice.model.Ingredient;
import com.eda.warehouseservice.model.RecipeItem;
import com.eda.warehouseservice.model.Reservation;
import com.eda.warehouseservice.model.StockMovement;
import com.eda.warehouseservice.repository.AuditRepository;
import com.eda.warehouseservice.repository.IngredientRepository;
import com.eda.warehouseservice.repository.RecipeItemRepository;
import com.eda.warehouseservice.repository.ReservationRepository;
import com.eda.warehouseservice.repository.StockMovementRepository;
import com.eda.warehouseservice.service.WarehouseService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class WarehouseController {

    private final IngredientRepository ingredients;
    private final RecipeItemRepository recipes;
    private final ReservationRepository reservations;
    private final StockMovementRepository movements;
    private final AuditRepository auditRepository;
    private final WarehouseService warehouseService;

    public WarehouseController(IngredientRepository ingredients, RecipeItemRepository recipes,
                               ReservationRepository reservations, StockMovementRepository movements,
                               AuditRepository auditRepository, WarehouseService warehouseService) {
        this.ingredients = ingredients;
        this.recipes = recipes;
        this.reservations = reservations;
        this.movements = movements;
        this.auditRepository = auditRepository;
        this.warehouseService = warehouseService;
    }

    @GetMapping("/ingredients")
    public List<Ingredient> ingredients() { return ingredients.findAll(); }

    @GetMapping("/recipes")
    public List<RecipeItem> recipes() { return recipes.findAll(); }

    @GetMapping("/reservations")
    public List<Reservation> reservations() { return reservations.findAll(); }

    @GetMapping("/movements")
    public List<StockMovement> movements() { return movements.findAll(); }

    /** Главная проверка на демо: совпадает ли остаток с журналом. */
    @GetMapping("/audit")
    public Map<String, Object> audit() {
        return Map.of(
                "lockingMode", warehouseService.getMode(),
                "ingredients", auditRepository.audit());
    }
}
