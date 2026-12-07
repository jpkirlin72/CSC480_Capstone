package io.github.jpkirlin72.csc480.deli.service;

import io.github.jpkirlin72.csc480.deli.exception.ApiFault;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
class RecipePresets {
    // Item IDs refer to the starter catalog in StartingData. Amounts use each item's base unit.
    private static final String MEAT_PER_SERVING_LB = "0.375"; // Six ounces per sandwich.
    private static final Ingredient ROLL = ingredient("108", "1");
    private static final Ingredient LETTUCE = ingredient("110", "0.050");
    private static final Ingredient TOMATOES = ingredient("111", "0.075");
    private static final List<Ingredient> TURKEY_SANDWICH = List.of(
            ROLL, ingredient("101", MEAT_PER_SERVING_LB), ingredient("102", "0.125"), LETTUCE, TOMATOES);
    private static final List<Preset> DEMO = List.of(
            new Preset("turkey-meal", "Turkey sandwich meal", Stream.concat(TURKEY_SANDWICH.stream(),
                    Stream.of(ingredient("116", "1"), ingredient("115", "1"))).toList()),
            new Preset("turkey-sandwich", "Turkey sandwich", TURKEY_SANDWICH),
            new Preset("ham-swiss", "Ham and Swiss sandwich", List.of(
                    ROLL, ingredient("104", MEAT_PER_SERVING_LB), ingredient("106", "0.125"), LETTUCE, TOMATOES)));

    private final List<Preset> presets;

    RecipePresets(Environment environment) {
        presets = environment.matchesProfiles("demo") ? DEMO : List.of();
    }

    List<Preset> all() { return presets; }

    Preset find(String id) {
        return presets.stream().filter(preset -> preset.id().equals(id)).findFirst()
                .orElseThrow(() -> ApiFault.missing("Recipe preset not found."));
    }

    private static Ingredient ingredient(String itemSuffix, String perServing) {
        return new Ingredient(UUID.fromString("00000000-0000-0000-0000-000000000" + itemSuffix),
                new BigDecimal(perServing));
    }

    record Ingredient(UUID itemId, BigDecimal perServing) {}

    record Preset(String id, String name, List<Ingredient> ingredients) {}
}
