package cn.epicmc.foundry.recipe;

import cn.epicmc.foundry.api.fluid.FluidStack;
import cn.epicmc.foundry.api.recipe.Recipe;
import cn.epicmc.foundry.api.item.ItemKey;
import cn.epicmc.foundry.api.recipe.Batch;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import java.util.*;

public final class RecipeMatcher {
    private RecipeMatcher() {}

    public record Match(Recipe recipe, Batch batch) {}

    public static Optional<Match> resolve(Collection<Recipe> recipes, NamespacedKey machine,
                                          Map<ItemKey, Integer> items, FluidStack fluid) {
        var view = Map.copyOf(items);
        return recipes.stream().filter(r -> r.machine().equals(machine))
            .sorted(Comparator.comparing(r -> r.id().toString()))
            .map(r -> {
                var result = r.resolver() == null
                    ? Optional.of(new Batch(Batch.vanilla(r.inputs()), r.fluidInput(),
                        Batch.vanilla(r.outputs()), r.fluidOutput()))
                    : r.resolver().resolve(view, fluid);
                return result.filter(b -> b.available(view, fluid)).map(b -> new Match(r, b));
            }).flatMap(Optional::stream).findFirst();
    }

    /** Legacy material-only lookup excludes dynamic recipes. */
    public static boolean matches(Recipe recipe, NamespacedKey machine, Map<Material, Integer> items,
                                  FluidStack fluid) {
        if (recipe.resolver() != null || !recipe.machine().equals(machine)) return false;
        var need = recipe.fluidInput();
        if (!need.isEmpty() && (!need.sameFluid(fluid) || need.getAmount() > fluid.getAmount()))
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
