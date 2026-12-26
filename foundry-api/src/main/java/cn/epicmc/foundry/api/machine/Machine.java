package cn.epicmc.foundry.api.machine;

import cn.epicmc.foundry.api.block.BlockInstance;
import cn.epicmc.foundry.api.capability.Capability;
import cn.epicmc.foundry.api.capability.CapabilityProvider;
import cn.epicmc.foundry.api.energy.EnergyHandler;
import cn.epicmc.foundry.api.fluid.FluidHandler;
import cn.epicmc.foundry.api.fluid.FluidStack;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import java.util.Map;
import java.util.Optional;

/** Use only on the owning region. Item operations return the actual quantity moved. */
public interface Machine extends BlockInstance, CapabilityProvider, Capability {
    EnergyHandler energy();
    FluidHandler fluids();
    Map<Material, Integer> inputs();
    Map<Material, Integer> outputs();
    int insert(Material type, int amount, boolean simulate);
    int extract(Material type, int amount, boolean simulate);
    /** Feed can be recovered before a batch starts. Paid batches reserve their inputs. */
    int withdrawInput(Material type, int amount, boolean simulate);
    FluidStack drainInput(long amount, boolean simulate);
    int progress();
    Optional<NamespacedKey> currentRecipe();
    void setEnabled(boolean enabled);
}
