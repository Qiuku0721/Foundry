package cn.epicmc.foundry.api.machine;

import cn.epicmc.foundry.api.block.BlockDefinition;

/** Opt into the standard recipe processor instead of a custom block factory. */
public interface MachineDefinition extends BlockDefinition {
    MachineSpec machineSpec();
    @Override default boolean isMachine() { return true; }
}
