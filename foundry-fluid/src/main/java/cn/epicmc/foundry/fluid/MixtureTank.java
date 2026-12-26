package cn.epicmc.foundry.fluid;

import cn.epicmc.foundry.api.fluid.FluidStack;
import org.bukkit.NamespacedKey;
import java.util.*;

/** Opt-in, region-confined vessel. Quantities use one caller-defined unit throughout. */
public final class MixtureTank {
    private final long capacity;
    private final Map<NamespacedKey, FluidStack> contents = new HashMap<>();
    private long total;

    public MixtureTank(long capacity) {
        if (capacity < 0) throw new IllegalArgumentException("Negative capacity");
        this.capacity = capacity;
    }

    public long total() { return total; }
    public Map<NamespacedKey, FluidStack> contents() { return Map.copyOf(contents); }

    public long fill(FluidStack fluid, boolean simulate) {
        if (fluid.isEmpty()) return 0;
        var existing = contents.get(fluid.id());
        if (existing != null && !existing.sameFluid(fluid)) return 0;
        long moved = Math.min(capacity - total, fluid.getAmount());
        if (!simulate && moved > 0) {
            contents.put(fluid.id(), fluid.withAmount(moved + (existing == null ? 0 : existing.getAmount())));
            total += moved;
        }
        return moved;
    }

    public FluidStack drain(NamespacedKey id, long amount, boolean simulate) {
        if (amount < 0) throw new IllegalArgumentException("Negative amount");
        var fluid = contents.get(id);
        if (fluid == null) return FluidStack.EMPTY;
        long moved = Math.min(amount, fluid.getAmount());
        if (!simulate) {
            if (moved == fluid.getAmount()) contents.remove(id);
            else contents.put(id, fluid.withAmount(fluid.getAmount() - moved));
            total -= moved;
        }
        return fluid.withAmount(moved);
    }

    /** Validate the entire saved composition before changing a live vessel. */
    public void restore(Collection<FluidStack> saved) {
        var checked = new MixtureTank(capacity);
        for (var part : saved) {
            if (part.isEmpty() || checked.contents.containsKey(part.id())
                    || checked.fill(part, false) != part.getAmount())
                throw new IllegalArgumentException("Invalid composition");
        }
        contents.clear();
        contents.putAll(checked.contents);
        total = checked.total;
    }
}
