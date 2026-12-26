package cn.epicmc;

import cn.epicmc.foundry.api.block.BlockFactory;
import cn.epicmc.foundry.api.fluid.FluidStack;
import cn.epicmc.foundry.api.machine.*;
import cn.epicmc.foundry.api.recipe.Recipe;
import cn.epicmc.foundry.core.block.BlockManager;
import cn.epicmc.foundry.core.event.BlockChunkListener;
import cn.epicmc.foundry.core.registry.SimpleRegistryManager;
import cn.epicmc.foundry.machine.ProcessingMachine;
import cn.epicmc.foundry.storage.DatabaseManager;
import io.papermc.paper.threadedregions.scheduler.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;
import java.util.logging.Logger;

import static cn.epicmc.foundry.api.registry.FoundryRegistries.*;
import static org.bukkit.Material.*;
import static org.junit.jupiter.api.Assertions.*;

class MachineRuntimeTest {
    private static class Press extends RegistrationTest.Block implements MachineDefinition {
        public MachineSpec machineSpec() { return new MachineSpec(20, 500, 16, 2); }
        public BlockFactory getFactory() { return null; }
    }

    private interface Response { Object handle(String method, Object[] args); }
    private static <T> T stub(Class<T> type, Response response) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
            (p, m, args) -> response.handle(m.getName(), args)));
    }

    @Test
    void rejectsRecipeRegisteredUnderAnAlias() {
        var registries = new SimpleRegistryManager(stub(Plugin.class, (m, a) -> Logger.getAnonymousLogger()));
        Foundry.createCoreRegistries(registries);
        var recipe = new Recipe(new NamespacedKey("test", "plate"), new Press().getId(),
            Map.of(IRON_INGOT, 1), FluidStack.EMPTY, Map.of(IRON_NUGGET, 9), FluidStack.EMPTY, 3, 2);
        assertThrows(IllegalArgumentException.class, () -> registries.getMutableRegistry(RECIPES)
            .register(new NamespacedKey("test", "alias"), recipe));
    }

    @Test @SuppressWarnings("unchecked")
    void sharedRegionTaskRestoresPartiallyPaidRecipe(@TempDir Path dir) throws Exception {
        var log = Logger.getAnonymousLogger();
        UUID uid = UUID.randomUUID();
        var block = stub(Block.class, (m, a) -> STONE);
        var world = stub(World.class, (m, a) -> switch (m) {
            case "getUID" -> uid;
            case "getBlockAt" -> block;
            case "isChunkLoaded" -> true;
            default -> throw new UnsupportedOperationException(m);
        });
        var tasks = new ArrayList<Runnable>();
        var region = stub(RegionScheduler.class, (m, a) -> {
            assertEquals("runAtFixedRate", m);
            Consumer<ScheduledTask> callback = (Consumer<ScheduledTask>) a[a.length - 3];
            Runnable task = () -> callback.accept(null);
            tasks.add(task);
            return stub(ScheduledTask.class, (name, args) -> { tasks.remove(task); return null; });
        });
        var server = stub(Server.class, (m, a) -> region);
        var plugin = stub(Plugin.class, (m, a) -> m.equals("getLogger") ? log : server);
        var registry = new SimpleRegistryManager(plugin);
        Foundry.createCoreRegistries(registry);
        class RestoredPress extends ProcessingMachine {
            RestoredPress(UUID id, Location location, Press def) {
                super(id, def.getId(), location, def.machineSpec());
            }
        }
        var press = new Press() {
            @Override public MachineRuntime createMachine(UUID id, Location location,
                                                         java.util.function.Supplier<MachineRuntime> standard) {
                return new RestoredPress(id, location, this);
            }
        };
        registry.getMutableRegistry(BLOCKS).register(press.getId(), press);
        var recipe = new Recipe(new NamespacedKey("test", "plate"), press.getId(),
            Map.of(IRON_INGOT, 1), FluidStack.EMPTY, Map.of(IRON_NUGGET, 9), FluidStack.EMPTY, 3, 2);
        registry.getMutableRegistry(RECIPES).register(recipe.id(), recipe);
        Path path = dir.resolve("machines.db");
        var at = new Location(world, 1, 60, 1);
        try (var db = new DatabaseManager(path, log)) {
            var blocks = new BlockManager(db, plugin, registry.getRegistry(RECIPES), registry.getRegistry(BLOCKS));
            var machine = new ProcessingMachine(UUID.randomUUID(), press.getId(), at, press.machineSpec());
            machine.energy().insert(10, false);
            machine.insert(IRON_INGOT, 1, false);
            blocks.registerBlock(machine);
            blocks.registerBlock(new ProcessingMachine(UUID.randomUUID(), press.getId(),
                new Location(world, 3, 60, 1), press.machineSpec()));
            assertEquals(1, tasks.size());
            tasks.getFirst().run();
            assertEquals(1, machine.progress());
            // Replace without changing the count. Both machines share the same scheduler index.
            var replacement = new Recipe(recipe.id(), press.getId(), Map.of(IRON_INGOT, 1),
                FluidStack.EMPTY, Map.of(GOLD_NUGGET, 2), FluidStack.EMPTY, 1, 1);
            registry.reload("test", update -> update.set(RECIPES, Map.of(recipe.id(), replacement)));
            var second = (Machine) blocks.getBlock(new Location(world, 3, 60, 1)).orElseThrow();
            second.energy().insert(1, false);
            second.insert(IRON_INGOT, 1, false);
            machine.setEnabled(false);
            tasks.getFirst().run();
            assertEquals(2, second.extract(GOLD_NUGGET, 2, false));
            machine.setEnabled(true);
            registry.reload("test", update -> {
                update.set(RECIPES, Map.of());
                update.set(BLOCKS, Map.of());
            });
            tasks.getFirst().run();
            assertEquals(1, machine.progress());
            assertEquals(7, machine.energy().getStored());
            registry.reload("test", update -> {
                update.set(BLOCKS, Map.of(press.getId(), press));
                update.set(RECIPES, Map.of(recipe.id(), replacement));
            });
            blocks.unload(uid, 0, 0);
            assertTrue(tasks.isEmpty());
        }
        try (var db = new DatabaseManager(path, log)) {
            var blocks = new BlockManager(db, plugin, registry.getRegistry(RECIPES), registry.getRegistry(BLOCKS));
            new BlockChunkListener(db, blocks, registry.getRegistry(BLOCKS), log).restore(world, 0, 0);
            Machine machine = (Machine) blocks.getBlock(at).orElseThrow();
            assertInstanceOf(RestoredPress.class, machine);
            assertEquals(1, machine.progress());
            tasks.getFirst().run();
            assertEquals(4, machine.energy().getStored());
            assertEquals(9, machine.extract(IRON_NUGGET, 9, false));
            blocks.clear();
            assertTrue(tasks.isEmpty());
        }
    }
}
