package com.subhash.ims.dto;

import java.util.List;

/** Response shapes of the recipe suggestions. */
public final class RecipeDtos {
    private RecipeDtos() {}

    public record StockedIngredient(String ingredient, List<String> products) {}

    public record Recipe(
            String name,
            String cuisine,
            String meal,
            int minutes,
            boolean adventurous,
            boolean egg,
            List<String> have,
            List<String> missing,
            List<String> extrasInStock,
            List<String> extrasNotInStock,
            List<String> steps) {}

    public record Suggestions(List<StockedIngredient> inStock, List<String> pantry, List<Recipe> recipes) {}
}
