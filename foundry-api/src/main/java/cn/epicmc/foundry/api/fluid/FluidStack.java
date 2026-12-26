package cn.epicmc.foundry.api.fluid;

import org.bukkit.Material;

import java.util.Objects;

/** Immutable fluid quantity. AIR and zero amounts share the empty stack. */
public final class FluidStack {
    public static final FluidStack EMPTY = new FluidStack(Material.AIR, 0);

    private final Material type;
    private final long amount;

    private FluidStack(Material type, long amount) {
        this.type = type;
        this.amount = amount;
    }

    public static FluidStack of(Material type, long amount) {
        Objects.requireNonNull(type, "type");
        if (amount < 0) {
            throw new IllegalArgumentException("Fluid amount cannot be negative");
        }
        return amount == 0 || type == Material.AIR ? EMPTY : new FluidStack(type, amount);
    }

    public Material getType() {
        return type;
    }

    public long getAmount() {
        return amount;
    }

    public boolean isEmpty() {
        return amount == 0;
    }

    public FluidStack withAmount(long amount) {
        return of(type, amount);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof FluidStack stack && type == stack.type && amount == stack.amount;
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, amount);
    }
}
