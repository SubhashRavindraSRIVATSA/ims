package com.subhash.ims.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.subhash.ims.dto.RecipeDtos.*;
import com.subhash.ims.entity.Category;
import com.subhash.ims.entity.Product;
import com.subhash.ims.repository.ProductRepository;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Suggests home-style recipes from what is in stock. Everything it knows is in {@code recipes.json}:
 * the words that identify an ingredient in a product name, the pantry basics assumed to be at home, and the recipes.
 */
@Service
public class RecipeService {

    private record IngredientDef(String label, String match, String exclude) {}
    private record RecipeDef(String name, String cuisine, String meal, int minutes, boolean adventurous,
                             List<String> needs, List<String> optional, List<String> steps) {}
    private record Book(List<String> nonFoodCategories, List<String> pantry,
                        Map<String, IngredientDef> ingredients, List<RecipeDef> recipes) {}
    private record Matcher(Pattern match, Pattern exclude) {
        boolean matches(String name) {
            return match.matcher(name).find() && (exclude == null || !exclude.matcher(name).find());
        }
    }

    private final ProductRepository productRepository;
    private final Book book;
    private final Map<String, Matcher> matchers = new LinkedHashMap<>();

    public RecipeService(ProductRepository productRepository, ObjectMapper mapper) {
        this.productRepository = productRepository;
        try (InputStream in = new ClassPathResource("recipes.json").getInputStream()) {
            this.book = mapper.readValue(in, Book.class);
        } catch (IOException e) {
            throw new UncheckedIOException("recipes.json could not be read", e);
        }
        book.ingredients().forEach((key, def) ->
                matchers.put(key, new Matcher(words(def.match()), def.exclude() == null ? null : words(def.exclude()))));
    }

    private static Pattern words(String alternatives) {
        return Pattern.compile("\\b(?:" + alternatives + ")\\b");
    }

    @Transactional(readOnly = true)
    public Suggestions suggest() {
        return suggest(productRepository.findAll());
    }

    Suggestions suggest(List<Product> products) {
        // ingredient key -> names of the products in stock that provide it
        Map<String, List<String>> stock = new LinkedHashMap<>();
        for (Product p : products) {
            if (p.getQuantity().signum() <= 0 || !isFood(p.getCategory())) continue;
            String name = normalize(p.getName());
            matchers.forEach((key, matcher) -> {
                if (matcher.matches(name)) stock.computeIfAbsent(key, k -> new ArrayList<>()).add(p.getName());
            });
        }

        List<Recipe> recipes = book.recipes().stream()
                .map(r -> new Recipe(r.name(), r.cuisine(), r.meal(), r.minutes(), r.adventurous(),
                        r.needs().contains("egg"),
                        r.needs().stream().filter(stock::containsKey).map(this::label).toList(),
                        r.needs().stream().filter(k -> !stock.containsKey(k)).map(this::label).toList(),
                        r.optional().stream().filter(stock::containsKey).map(this::label).toList(),
                        r.optional().stream().filter(k -> !stock.containsKey(k)).map(this::label).toList(),
                        r.steps()))
                // fewest missing first, then the recipes that use more of what you have
                .sorted(Comparator.<Recipe>comparingInt(r -> r.missing().size())
                        .thenComparingInt(r -> -(r.have().size() + r.extrasInStock().size()))
                        .thenComparing(Recipe::name))
                .toList();

        List<StockedIngredient> found = stock.entrySet().stream()
                .map(e -> new StockedIngredient(label(e.getKey()), e.getValue()))
                .toList();
        return new Suggestions(found, book.pantry(), recipes);
    }

    private String label(String key) {
        IngredientDef def = book.ingredients().get(key);
        if (def == null) throw new IllegalStateException("recipes.json uses an undefined ingredient: " + key);
        return def.label();
    }

    private boolean isFood(Category category) {
        for (Category c = category; c != null; c = c.getParent()) {
            if (book.nonFoodCategories().contains(c.getName().toLowerCase(Locale.ROOT))) return false;
        }
        return true;
    }

    private static String normalize(String name) {
        return Normalizer.normalize(name.toLowerCase(Locale.ROOT).replace("œ", "oe"), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replaceAll("[^a-z0-9]+", " ").strip();
    }
}
