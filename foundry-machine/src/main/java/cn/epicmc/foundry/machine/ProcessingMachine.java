package cn.epicmc.foundry.machine;

import cn.epicmc.foundry.api.block.BlockState;
import cn.epicmc.foundry.api.capability.*;
import cn.epicmc.foundry.api.energy.EnergyHandler;
import cn.epicmc.foundry.api.fluid.*;
import cn.epicmc.foundry.api.machine.*;
import cn.epicmc.foundry.api.recipe.Recipe;
import cn.epicmc.foundry.common.block.SimpleBlockInstance;
import cn.epicmc.foundry.energy.SimpleEnergyStorage;
import cn.epicmc.foundry.fluid.SimpleTank;
import cn.epicmc.foundry.recipe.RecipeMatcher;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;

import java.util.*;
import static cn.epicmc.foundry.api.capability.FoundryCapabilities.*;

/** Region-confined processor. Inputs stay reserved in the input buffer until completion. */
public final class ProcessingMachine extends SimpleBlockInstance implements Machine {
    private final MachineSpec spec;
    private final SimpleEnergyStorage energy;
    private final SimpleTank feed;
    private final SimpleTank product;
    private final Map<Material, Integer> inputs = new EnumMap<>(Material.class);
    private final Map<Material, Integer> outputs = new EnumMap<>(Material.class);
    private NamespacedKey current;
    private int progress;
    private MachineSnapshot previous;
    private String encoded;

    public ProcessingMachine(UUID id, NamespacedKey definition, Location at, MachineSpec spec) {
        super(id, definition, at, BlockState.IDLE);
        this.spec = spec;
        energy = new SimpleEnergyStorage(spec.energyCapacity());
        feed = new SimpleTank(spec.tankCapacity());
        product = new SimpleTank(spec.tankCapacity());
    }

    // External clients may only fill the input and drain the output.
    private final FluidHandler fluids = new FluidHandler() {
        public int getTanks() { return 2; }
        public FluidStack getFluidInTank(int tank) {
            return (Objects.checkIndex(tank, 2) == 0 ? feed : product).getFluidInTank(0);
        }
        public long getTankCapacity(int tank) {
            Objects.checkIndex(tank, 2);
            return spec.tankCapacity();
        }
        public long fill(FluidStack fluid, boolean simulate) { return feed.fill(fluid, simulate); }
        public FluidStack drain(long amount, boolean simulate) { return product.drain(amount, simulate); }
        public FluidStack drain(FluidStack fluid, boolean simulate) { return product.drain(fluid, simulate); }
    };

    public EnergyHandler energy() { return energy; }
    public FluidHandler fluids() { return fluids; }
    public int interval() { return spec.interval(); }
    public int progress() { return progress; }
    public Optional<NamespacedKey> currentRecipe() { return Optional.ofNullable(current); }
    public Map<Material, Integer> inputs() { return Map.copyOf(inputs); }
    public Map<Material, Integer> outputs() { return Map.copyOf(outputs); }
    public Set<CapabilityKey<?>> getCapabilities() { return Set.of(ENERGY, FLUID, MACHINE); }

    public <T extends Capability> Optional<T> getCapability(CapabilityKey<T> key, Direction side) {
        if (key.equals(ENERGY)) return Optional.of(key.getType().cast(energy));
        if (key.equals(FLUID)) return Optional.of(key.getType().cast(fluids));
        if (key.equals(MACHINE)) return Optional.of(key.getType().cast(this));
        return Optional.empty();
    }

    private static long count(Map<Material, Integer> items) {
        return items.values().stream().mapToLong(Integer::longValue).sum();
    }

    public int insert(Material type, int amount, boolean simulate) {
        Objects.requireNonNull(type);
        if (amount < 0 || type == Material.AIR) throw new IllegalArgumentException("Invalid item");
        int accepted = (int) Math.min(amount, spec.itemCapacity() - count(inputs));
        if (!simulate && accepted > 0) inputs.merge(type, accepted, Integer::sum);
        return accepted;
    }

    public int extract(Material type, int amount, boolean simulate) {
        if (amount < 0) throw new IllegalArgumentException("Negative quantity");
        int taken = Math.min(amount, outputs.getOrDefault(Objects.requireNonNull(type), 0));
        if (!simulate && taken > 0) remove(outputs, type, taken);
        return taken;
    }

    public int withdrawInput(Material type, int amount, boolean simulate) {
        if (amount < 0) throw new IllegalArgumentException("Negative quantity");
        if (current != null) return 0;
        int taken = Math.min(amount, inputs.getOrDefault(Objects.requireNonNull(type), 0));
        if (!simulate && taken > 0) remove(inputs, type, taken);
        return taken;
    }

    public FluidStack drainInput(long amount, boolean simulate) {
        if (amount < 0) throw new IllegalArgumentException("Negative quantity");
        return current == null ? feed.drain(amount, simulate) : FluidStack.EMPTY;
    }

    private static void remove(Map<Material, Integer> items, Material type, int amount) {
        int left = items.get(type) - amount;
        if (left == 0) items.remove(type);
        else items.put(type, left);
    }

    public void setEnabled(boolean enabled) {
        setState(enabled ? BlockState.IDLE : BlockState.DISABLED);
    }

    public void tick(Collection<Recipe> recipes) {
        if (getState() == BlockState.DISABLED || getState() == BlockState.ERROR) return;
        var fluid = feed.getFluidInTank(0);
        if (current == null && inputs.isEmpty() && fluid.isEmpty()) {
            setState(BlockState.IDLE);
            return;
        }
        Recipe recipe = current == null
            ? RecipeMatcher.find(recipes, getDefinitionId(), inputs, fluid).orElse(null)
            : recipes.stream().filter(r -> r.id().equals(current)).findFirst().orElse(null);
        if (recipe == null) {
            setState(current == null ? BlockState.IDLE : BlockState.PAUSED);
            return;
        }
        if (!RecipeMatcher.matches(recipe, getDefinitionId(), inputs, fluid)
                || count(outputs) + count(recipe.outputs()) > spec.itemCapacity()
                || product.fill(recipe.fluidOutput(), true) != recipe.fluidOutput().getAmount()
                || energy.getStored() < recipe.energyPerStep()) {
            setState(BlockState.PAUSED);
            return;
        }

        current = recipe.id();
        energy.extract(recipe.energyPerStep(), false);
        setState(BlockState.ACTIVE);
        if (++progress < recipe.steps()) return;

        recipe.inputs().forEach((type, amount) -> remove(inputs, type, amount));
        feed.drain(recipe.fluidInput(), false);
        recipe.outputs().forEach((type, amount) -> outputs.merge(type, amount, Integer::sum));
        product.fill(recipe.fluidOutput(), false);
        progress = 0;
        current = null;
        setState(BlockState.IDLE);
    }

    public String snapshot() {
        if (previous == null || previous.energy() != energy.getStored()
                || !previous.feed().equals(feed.getFluidInTank(0))
                || !previous.product().equals(product.getFluidInTank(0))
                || previous.progress() != progress || previous.state() != getState()
                || !Objects.equals(previous.recipe(), current)
                || !previous.inputs().equals(inputs) || !previous.outputs().equals(outputs)) {
            previous = new MachineSnapshot(energy.getStored(), feed.getFluidInTank(0), product.getFluidInTank(0),
                inputs(), outputs(), current, progress, getState());
            encoded = previous.encode();
        }
        return encoded;
    }

    public void loadSnapshot(String data) {
        MachineSnapshot saved = MachineSnapshot.decode(data);
        if (saved.energy() > spec.energyCapacity() || saved.feed().getAmount() > spec.tankCapacity()
                || saved.product().getAmount() > spec.tankCapacity()
                || count(saved.inputs()) > spec.itemCapacity() || count(saved.outputs()) > spec.itemCapacity()) {
            throw new IllegalArgumentException("Machine capacity smaller than saved contents");
        }
        energy.extract(Long.MAX_VALUE, false);
        energy.insert(saved.energy(), false);
        feed.drain(Long.MAX_VALUE, false);
        feed.fill(saved.feed(), false);
        product.drain(Long.MAX_VALUE, false);
        product.fill(saved.product(), false);
        inputs.clear();
        inputs.putAll(saved.inputs());
        outputs.clear();
        outputs.putAll(saved.outputs());
        current = saved.recipe();
        progress = saved.progress();
        setState(saved.state());
    }
}
