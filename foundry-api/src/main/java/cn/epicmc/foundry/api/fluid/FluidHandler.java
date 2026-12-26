package cn.epicmc.foundry.api.fluid;

import cn.epicmc.foundry.api.capability.Capability;

/** Amounts in mB. Simulation reports the possible transfer without applying it. */
public interface FluidHandler extends Capability {
    int getTanks();
    FluidStack getFluidInTank(int tank);
    long getTankCapacity(int tank);
    long fill(FluidStack resource, boolean simulate);
    FluidStack drain(long amount, boolean simulate);
    FluidStack drain(FluidStack resource, boolean simulate);
}
