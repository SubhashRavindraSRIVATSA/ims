package com.subhash.ims.controller;

import com.subhash.ims.dto.RecipeDtos.Suggestions;
import com.subhash.ims.service.RecipeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recipes")
@RequiredArgsConstructor
public class RecipeController {

    private final RecipeService recipeService;

    /** All recipes, the ones you can cook now first. */
    @GetMapping
    public Suggestions suggestions() {
        return recipeService.suggest();
    }
}
