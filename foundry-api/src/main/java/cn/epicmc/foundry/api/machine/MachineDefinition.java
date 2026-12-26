package cn.epicmc.foundry.api.machine;

import cn.epicmc.foundry.api.block.BlockDefinition;
import org.bukkit.Location;
import java.util.UUID;
import java.util.function.Supplier;

/** Use the standard processor or provide a custom runtime for this definition. */
public interface MachineDefinition extends BlockDefinition {
    MachineSpec machineSpec();

    /** Used for both placement and restore. Preserve the supplied identity and position. */
    default MachineRuntime createMachine(UUID id, Location at, Supplier<MachineRuntime> standard) {
        return standard.get();
    }
    @Override default boolean isMachine() { return true; }
}
