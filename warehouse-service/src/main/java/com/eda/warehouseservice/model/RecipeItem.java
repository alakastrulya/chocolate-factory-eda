package com.eda.warehouseservice.model;

import jakarta.persistence.*;

@Entity
@Table(name = "recipe_items")
public class RecipeItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String candyType;
    private String ingredientCode;
    private Integer gramsPerPiece;

    protected RecipeItem() { }

    public RecipeItem(String candyType, String ingredientCode, Integer gramsPerPiece) {
        this.candyType = candyType;
        this.ingredientCode = ingredientCode;
        this.gramsPerPiece = gramsPerPiece;
    }

    public Long getId() { return id; }
    public String getCandyType() { return candyType; }
    public String getIngredientCode() { return ingredientCode; }
    public Integer getGramsPerPiece() { return gramsPerPiece; }
}
