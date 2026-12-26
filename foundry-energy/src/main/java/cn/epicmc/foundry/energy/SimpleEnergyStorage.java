package cn.epicmc.foundry.energy;

import cn.epicmc.foundry.api.energy.EnergyHandler;

public final class SimpleEnergyStorage implements EnergyHandler {
    private final long capacity;
    private long stored;

    public SimpleEnergyStorage(long capacity) {
        if (capacity < 0) throw new IllegalArgumentException("Negative energy capacity");
        this.capacity = capacity;
    }

    public long getCapacity() { return capacity; }
    public synchronized long getStored() { return stored; }

    public synchronized long insert(long amount, boolean simulate) {
        if (amount < 0) throw new IllegalArgumentException("Negative energy");
        long accepted = Math.min(amount, capacity - stored);
        if (!simulate) stored += accepted;
        return accepted;
    }

    public synchronized long extract(long amount, boolean simulate) {
        if (amount < 0) throw new IllegalArgumentException("Negative energy");
        long extracted = Math.min(amount, stored);
        if (!simulate) stored -= extracted;
        return extracted;
    }
}
