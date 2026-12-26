package cn.epicmc.foundry.api.energy;

import cn.epicmc.foundry.api.capability.Capability;

/** Amounts in EU. Operations return the accepted amount, simulation never mutates. */
public interface EnergyHandler extends Capability {
    long getStored();
    long getCapacity();
    long insert(long amount, boolean simulate);
    long extract(long amount, boolean simulate);
    default boolean canInsert() { return getStored() < getCapacity(); }
    default boolean canExtract() { return getStored() > 0; }
}
