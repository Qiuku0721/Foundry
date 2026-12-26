package cn.epicmc;

import cn.epicmc.foundry.api.block.BlockState;
import cn.epicmc.foundry.api.capability.Direction;
import cn.epicmc.foundry.api.capability.FoundryCapabilities;
import cn.epicmc.foundry.api.fluid.FluidStack;
import cn.epicmc.foundry.api.machine.MachineSpec;
import cn.epicmc.foundry.api.recipe.Recipe;
import cn.epicmc.foundry.energy.SimpleEnergyStorage;
import cn.epicmc.foundry.fluid.SimpleTank;
import cn.epicmc.foundry.machine.ProcessingMachine;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.bukkit.Material.*;
import static org.junit.jupiter.api.Assertions.*;

class MachineTest {
    private final NamespacedKey press = new NamespacedKey("test", "press");
    private final NamespacedKey id = new NamespacedKey("test", "wash");
    private final MachineSpec spec = new MachineSpec(100, 1000, 4, 2);
    private final Recipe wash = new Recipe(id, press, Map.of(RAW_IRON, 2), FluidStack.of(WATER, 250),
        Map.of(IRON_INGOT, 3), FluidStack.of(LAVA, 100), 5, 2);

    private ProcessingMachine machine() {
        return new ProcessingMachine(UUID.randomUUID(), press, new Location(null, 1, 2, 3), spec);
    }

    @Test void energyIsBoundedAndSimulationIsPure() {
        var energy = new SimpleEnergyStorage(Long.MAX_VALUE);
        assertEquals(9, energy.insert(9, true));
        assertEquals(0, energy.getStored());
        energy.insert(Long.MAX_VALUE - 2, false);
        assertEquals(2, energy.insert(20, false));
        assertEquals(3, energy.extract(3, true));
        assertEquals(Long.MAX_VALUE, energy.extract(Long.MAX_VALUE, false));
        assertThrows(IllegalArgumentException.class, () -> energy.extract(-1, false));
    }

    @Test void incompatibleFluidsNeverMix() {
        var tank = new SimpleTank(500);
        assertEquals(500, tank.fill(FluidStack.of(WATER, 900), false));
        assertEquals(0, tank.fill(FluidStack.of(LAVA, 200), false));
        assertTrue(tank.drain(FluidStack.of(LAVA, 10), false).isEmpty());
        assertEquals(500, tank.drain(600, true).getAmount());
        assertEquals(500, tank.drain(600, false).getAmount());
        assertEquals(1, tank.fill(FluidStack.of(LAVA, 1), false));
    }

    @Test void resumesAfterShortageAndRestartWithoutDoubleCharging() {
        var first = machine();
        first.getCapability(FoundryCapabilities.ENERGY, Direction.UP).orElseThrow().insert(5, false);
        first.fluids().fill(FluidStack.of(WATER, 500), false);
        first.insert(RAW_IRON, 4, false);
        first.tick(List.of(wash));
        first.tick(List.of(wash));
        assertEquals(BlockState.PAUSED, first.getState());
        assertEquals(1, first.progress());
        var next = machine();
        next.loadSnapshot(first.snapshot());
        next.energy().insert(20, false);
        next.tick(List.of(wash));
        assertEquals(15, next.energy().getStored());
        assertEquals(2, next.inputs().get(RAW_IRON));
        assertEquals(250, next.fluids().getFluidInTank(0).getAmount());
        assertEquals(3, next.outputs().get(IRON_INGOT));
        assertEquals(FluidStack.of(LAVA, 100), next.fluids().drain(200, false));
        next.tick(List.of(wash));
        assertEquals(BlockState.PAUSED, next.getState());
        assertEquals(15, next.energy().getStored());
        assertEquals(3, next.extract(IRON_INGOT, 4, false));
        next.setEnabled(false);
        next.tick(List.of(wash));
        assertEquals(BlockState.DISABLED, next.getState());
        assertEquals(15, next.energy().getStored());
    }

    @Test void rejectsFreeRecipesAndInvalidCounts() {
        assertThrows(IllegalArgumentException.class, () -> new Recipe(id, press, Map.of(), FluidStack.EMPTY,
            Map.of(IRON_INGOT, 1), FluidStack.EMPTY, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new Recipe(id, press, Map.of(RAW_IRON, -1),
            FluidStack.EMPTY, Map.of(IRON_INGOT, 1), FluidStack.EMPTY, 0, 1));
    }

    @Test void recipeSelectionIsStableAndCannotSwitchMidBatch() {
        var machine = machine();
        var other = new Recipe(new NamespacedKey("test", "zzz"), press, Map.of(RAW_IRON, 1),
            FluidStack.EMPTY, Map.of(IRON_NUGGET, 1), FluidStack.EMPTY, 1, 1);
        machine.insert(RAW_IRON, 2, false);
        machine.fluids().fill(FluidStack.of(WATER, 250), false);
        machine.energy().insert(10, false);
        machine.tick(List.of(other, wash));
        assertEquals(id, machine.currentRecipe().orElseThrow());
        machine.tick(List.of(other));
        assertEquals(5, machine.energy().getStored());
        assertTrue(machine.outputs().isEmpty());
        machine.tick(List.of(wash, other));
        assertEquals(Map.of(IRON_INGOT, 3), machine.outputs());
        assertTrue(machine.inputs().isEmpty());
    }

    @Test void rejectedFeedCanBeRecoveredBeforeStarting() {
        var machine = machine();
        machine.insert(COAL, 1, false);
        machine.fluids().fill(FluidStack.of(LAVA, 100), false);
        assertEquals(1, machine.withdrawInput(COAL, 1, true));
        assertEquals(1, machine.withdrawInput(COAL, 1, false));
        assertEquals(100, machine.drainInput(100, false).getAmount());
        assertTrue(machine.inputs().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> machine.loadSnapshot("not-a-snapshot"));
    }
}
