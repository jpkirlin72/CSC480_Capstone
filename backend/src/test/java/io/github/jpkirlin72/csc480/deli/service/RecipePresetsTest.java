package io.github.jpkirlin72.csc480.deli.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.env.MockEnvironment;

class RecipePresetsTest {
    @ParameterizedTest
    @CsvSource({
            "turkey-meal, 00000000-0000-0000-0000-000000000101",
            "turkey-sandwich, 00000000-0000-0000-0000-000000000101",
            "ham-swiss, 00000000-0000-0000-0000-000000000104"
    })
    void threeServingsUseEighteenOuncesOfMeat(String recipeId, UUID meatId) {
        var environment = new MockEnvironment();
        environment.setActiveProfiles("demo");
        var recipe = new RecipePresets(environment).find(recipeId);
        var meat = recipe.ingredients().stream().filter(line -> line.itemId().equals(meatId)).findFirst().orElseThrow();

        assertEquals(new BigDecimal("1.125"), meat.perServing().multiply(BigDecimal.valueOf(3)));
    }
}
