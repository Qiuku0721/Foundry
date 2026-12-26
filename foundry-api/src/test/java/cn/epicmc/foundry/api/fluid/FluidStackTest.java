package cn.epicmc.foundry.api.fluid;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FluidStackTest {

    @Test
    void emptyIsEmpty() {
        assertTrue(FluidStack.EMPTY.isEmpty());
        assertEquals(0L, FluidStack.EMPTY.getAmount());
        assertEquals(Material.AIR, FluidStack.EMPTY.getType());
    }

    @Test
    void ofCreatesStack() {
        FluidStack stack = FluidStack.of(Material.WATER, 1000L);
        assertEquals(Material.WATER, stack.getType());
        assertEquals(1000L, stack.getAmount());
        assertFalse(stack.isEmpty());
    }

    @Test
    void withAmountCreatesNewStack() {
        FluidStack stack = FluidStack.of(Material.WATER, 1000L);
        assertEquals(500L, stack.withAmount(500L).getAmount());
        assertEquals(1000L, stack.getAmount());
    }

    @Test
    void zeroOrAirAmountsBecomeEmpty() {
        assertSame(FluidStack.EMPTY, FluidStack.of(Material.WATER, 0L));
        assertSame(FluidStack.EMPTY, FluidStack.of(Material.AIR, 100L));
    }

    @Test
    void rejectsNegativeAmount() {
        assertThrows(IllegalArgumentException.class,
            () -> FluidStack.of(Material.WATER, -1L));
    }

    @Test
    void rejectsNullType() {
        assertThrows(NullPointerException.class,
            () -> FluidStack.of(null, 1000L));
    }

    @Test
    void equalityUsesTypeAndAmount() {
        assertEquals(FluidStack.of(Material.WATER, 1000L),
                     FluidStack.of(Material.WATER, 1000L));
        assertNotEquals(FluidStack.of(Material.WATER, 1000L),
                        FluidStack.of(Material.WATER, 999L));
    }
}
