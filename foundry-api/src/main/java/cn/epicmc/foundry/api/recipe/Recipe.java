package cn.epicmc.foundry.api.recipe;

import cn.epicmc.foundry.api.fluid.FluidStack;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import java.util.Map;
import java.util.Objects;

/** One batch. Machine is the target block definition key. */
public record Recipe(NamespacedKey id, NamespacedKey machine, Map<Material, Integer> inputs,
                     FluidStack fluidInput, Map<Material, Integer> outputs, FluidStack fluidOutput,
                     long energyPerStep, int steps) {
    public Recipe {
        Objects.requireNonNull(id);
        Objects.requireNonNull(machine);
        Objects.requireNonNull(fluidInput);
        Objects.requireNonNull(fluidOutput);
        inputs = checked(inputs);
        outputs = checked(outputs);
        if (inputs.isEmpty() && fluidInput.isEmpty()) throw new IllegalArgumentException("Missing inputs");
        if (outputs.isEmpty() && fluidOutput.isEmpty()) throw new IllegalArgumentException("Missing outputs");
        if (energyPerStep < 0 || steps <= 0) throw new IllegalArgumentException("Invalid processing cost");
    }

    private static Map<Material, Integer> checked(Map<Material, Integer> items) {
        items = Map.copyOf(items);
        items.forEach((type, count) -> {
            if (type == Material.AIR || count <= 0) throw new IllegalArgumentException("Invalid ingredient");
        });
        return items;
    }
}
