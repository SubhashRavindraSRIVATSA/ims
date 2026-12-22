package com.subhash.ims.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.subhash.ims.dto.RecipeDtos.Recipe;
import com.subhash.ims.dto.RecipeDtos.Suggestions;
import com.subhash.ims.entity.Category;
import com.subhash.ims.entity.Product;
import com.subhash.ims.entity.Units;
import com.subhash.ims.repository.ProductRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class RecipeServiceTest {

    private final RecipeService service = new RecipeService(mock(ProductRepository.class), new ObjectMapper());

    private static Product product(String name, String category, int quantity) {
        Category c = new Category(1L, category, null, null);
        return Product.builder().name(name).category(c).quantity(BigDecimal.valueOf(quantity)).unit(Units.UNITS).build();
    }

    private static Recipe find(Suggestions s, String name) {
        return s.recipes().stream().filter(r -> r.name().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void recognisesFrenchAndEnglishGroceriesAndIgnoresNonFood() {
        Suggestions s = service.suggest(List.of(
                product("Riz basmati", "Grains & Pulses", 1),
                product("Tomate ronde grappe", "Vegetables", 1),
                product("4 burgers briochés", "Bakery", 1),
                product("Savon au lait", "Household", 1),     // not food
                product("Oeufs frais", "Dairy", 0)));          // none left

        assertEquals(List.of("Rice", "Tomato", "Bread / buns"),
                s.inStock().stream().map(i -> i.ingredient()).toList());
        assertTrue(find(s, "Tomato rice").missing().isEmpty());
        assertEquals(List.of("Eggs"), find(s, "Masala French toast").missing());
        assertTrue(find(s, "Masala French toast").egg());
        assertTrue(s.recipes().get(0).missing().isEmpty());
    }

    @Test
    void everyRecipeOnlyUsesDefinedIngredients() {
        // suggest() looks up the label of every ingredient of every recipe and fails on an unknown one
        assertFalse(service.suggest(List.of()).recipes().isEmpty());
    }
}
