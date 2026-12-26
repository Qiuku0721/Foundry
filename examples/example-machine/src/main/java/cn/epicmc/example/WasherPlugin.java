package cn.epicmc.example;

import cn.epicmc.foundry.api.FoundryAPI;
import cn.epicmc.foundry.api.annotations.*;
import cn.epicmc.foundry.api.block.AbstractBlock;
import cn.epicmc.foundry.api.fluid.FluidStack;
import cn.epicmc.foundry.api.item.AbstractItem;
import cn.epicmc.foundry.api.machine.MachineDefinition;
import cn.epicmc.foundry.api.machine.MachineSpec;
import cn.epicmc.foundry.api.recipe.Recipe;
import cn.epicmc.foundry.api.registry.FoundryRegistries;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.Map;
import static org.bukkit.Material.*;

public final class WasherPlugin extends JavaPlugin implements Listener {
    private static final NamespacedKey WASHER = new NamespacedKey("demo", "washer");

    @Foundry(namespace = "demo", id = "washer")
    @FoundryBlock(material = CRAFTING_TABLE, isMachine = true)
    public static final class Washer extends AbstractBlock implements MachineDefinition {
        public Washer() { super(WASHER, CRAFTING_TABLE, "洗矿机"); }
        public MachineSpec machineSpec() { return new MachineSpec(4000, 4000, 64, 5); }
    }

    @Foundry(namespace = "demo", id = "washer_item")
    @FoundryItem(material = CRAFTING_TABLE, placesBlock = "demo:washer")
    public static final class WasherItem extends AbstractItem {
        public WasherItem() { super(new NamespacedKey("demo", "washer_item"), CRAFTING_TABLE, "洗矿机"); }
    }

    @Override public void onEnable() {
        var wash = new Recipe(new NamespacedKey("demo", "wash_iron"), WASHER,
            Map.of(RAW_IRON, 1), FluidStack.of(WATER, 250),
            Map.of(IRON_NUGGET, 9), FluidStack.EMPTY, 10, 10);
        FoundryAPI.getRegistryManager().getMutableRegistry(FoundryRegistries.RECIPES).register(wash.id(), wash);
        getServer().getPluginManager().registerEvents(this, this);
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (sender instanceof Player player) {
            if (!player.getInventory().addItem(new WasherItem().createItemStack()).isEmpty())
                player.sendMessage("背包已满，请先腾出一个空位。");
        }
        return true;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void interact(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) return;
        var machine = FoundryAPI.getMachine(event.getClickedBlock().getLocation()).orElse(null);
        if (machine == null || !machine.getDefinitionId().equals(WASHER)) return;
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) return;

        var player = event.getPlayer();
        var inventory = player.getInventory();
        ItemStack held = inventory.getItemInMainHand();
        if (held.getType().isAir()) {
            int amount = machine.extract(IRON_NUGGET, 64, false);
            if (amount > 0) inventory.setItemInMainHand(new ItemStack(IRON_NUGGET, amount));
        } else if (!held.hasItemMeta()) {
            switch (held.getType()) {
                case COAL -> {
                    if (machine.energy().insert(400, true) == 400) {
                        machine.energy().insert(400, false);
                        held.setAmount(held.getAmount() - 1);
                        inventory.setItemInMainHand(held);
                    }
                }
                case WATER_BUCKET -> {
                    var water = FluidStack.of(WATER, 1000);
                    if (held.getAmount() == 1 && machine.fluids().fill(water, true) == 1000) {
                        machine.fluids().fill(water, false);
                        inventory.setItemInMainHand(new ItemStack(BUCKET));
                    }
                }
                case RAW_IRON -> {
                    if (machine.insert(RAW_IRON, 1, false) == 1) {
                        held.setAmount(held.getAmount() - 1);
                        inventory.setItemInMainHand(held);
                    }
                }
                default -> player.sendMessage("手持煤炭、水桶或粗铁右键投入，空手右键收取铁粒。");
            }
        }
        player.sendMessage("洗矿机 | " + machine.energy().getStored() + " EU | "
            + machine.fluids().getFluidInTank(0).getAmount() + " mB | 粗铁 "
            + machine.inputs().getOrDefault(RAW_IRON, 0) + " | 进度 " + machine.progress() + "/10");
    }
}
