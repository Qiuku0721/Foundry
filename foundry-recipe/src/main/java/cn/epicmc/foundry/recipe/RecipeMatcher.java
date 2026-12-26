package cn.epicmc.foundry.recipe;

import cn.epicmc.foundry.api.fluid.FluidStack;
import cn.epicmc.foundry.api.recipe.Recipe;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import java.util.*;

public final class RecipeMatcher {
    private RecipeMatcher() {}

    public static boolean matches(Recipe recipe, NamespacedKey machine, Map<Material, Integer> items,
                                  FluidStack fluid) {
        if (!recipe.machine().equals(machine)) return false;
        var need = recipe.fluidInput();
        if (!need.isEmpty() && (need.getType() != fluid.getType() || need.getAmount() > fluid.getAmount()))
            return false;
        for (var entry : recipe.inputs().entrySet()) {
            if (items.getOrDefault(entry.getKey(), 0) < entry.getValue()) return false;
        }
        return true;
    }

    /** Registry iteration order must not affect recipe selection. */
    public static Optional<Recipe> find(Collection<Recipe> recipes, NamespacedKey machine,
                                        Map<Material, Integer> items, FluidStack fluid) {
        return recipes.stream().filter(r -> matches(r, machine, items, fluid))
            .min(Comparator.comparing(r -> r.id().toString()));
    }
}
