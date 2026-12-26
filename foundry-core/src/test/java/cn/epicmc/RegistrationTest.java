package cn.epicmc;

import cn.epicmc.foundry.api.annotations.FoundryBlock;
import cn.epicmc.foundry.api.annotations.FoundryItem;
import cn.epicmc.foundry.api.block.BlockDefinition;
import cn.epicmc.foundry.api.block.BlockFactory;
import cn.epicmc.foundry.api.item.ItemDefinition;
import cn.epicmc.foundry.core.annotation.AnnotationProcessor;
import cn.epicmc.foundry.core.annotation.AnnotationScanner;
import cn.epicmc.foundry.core.registry.SimpleRegistryManager;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

import static cn.epicmc.foundry.api.registry.FoundryRegistries.*;
import static cn.epicmc.foundry.api.registry.RegistrationPhase.*;
import static org.junit.jupiter.api.Assertions.*;

class RegistrationTest {
    private final Logger log = Logger.getAnonymousLogger();
    private final Plugin host = plugin();
    private final SimpleRegistryManager manager = new SimpleRegistryManager(host);

    private Plugin plugin() {
        return (Plugin) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[]{Plugin.class}, (proxy, method, args) -> switch (method.getName()) {
                case "getLogger" -> log;
                case "getName" -> "test";
                default -> throw new UnsupportedOperationException(method.getName());
            });
    }

    @Test
    void registersBothDefinitions() {
        manager.createRegistry(BLOCKS, true);
        manager.createRegistry(ITEMS, true);
        new AnnotationProcessor(manager, log).processClasses(Set.of(Block.class, Item.class));
        assertInstanceOf(Block.class, manager.getRegistry(BLOCKS).get(new NamespacedKey("test", "block")).orElseThrow());
        assertInstanceOf(Item.class, manager.getRegistry(ITEMS).get(new NamespacedKey("test", "item")).orElseThrow());
    }

    @cn.epicmc.foundry.api.annotations.Foundry(namespace = "test", id = "block")
    @FoundryBlock(material = Material.STONE)
    static class Block implements BlockDefinition {
        public NamespacedKey getId() { return new NamespacedKey("test", "block"); }
        public Material getBaseMaterial() { return Material.STONE; }
        public String getDisplayName() { return "Block"; }
        public boolean isMachine() { return false; }
        public float getHardness() { return 1; }
        public float getBlastResistance() { return 1; }
        public BlockFactory getFactory() { throw new UnsupportedOperationException(); }
    }

    @cn.epicmc.foundry.api.annotations.Foundry(namespace = "test", id = "item")
    @FoundryItem(material = Material.STICK)
    static class Item implements ItemDefinition {
        public NamespacedKey getId() { return new NamespacedKey("test", "item"); }
        public Material getBaseMaterial() { return Material.STICK; }
        public String getDisplayName() { return "Item"; }
        public ItemStack createItemStack(int amount) { throw new UnsupportedOperationException(); }
    }

    @Test
    void scansHostAndAddonDuringRegistration() {
        Foundry.createCoreRegistries(manager);
        Plugin addon = plugin();
        Foundry.registerContent(manager, host, List.of(addon), new AnnotationScanner(log) {
            @Override
            public Set<Class<?>> scanPlugin(Plugin plugin) {
                assertEquals(REGISTRY, manager.getCurrentPhase());
                if (plugin == host) return Set.of(Block.class);
                assertSame(addon, plugin);
                return Set.of(Item.class);
            }
        });
        assertEquals(1, manager.getRegistry(BLOCKS).size());
        assertEquals(1, manager.getRegistry(ITEMS).size());
        assertEquals(RUNTIME, manager.getCurrentPhase());
    }

    @Test
    void freezesUnitsEvenWithoutAddons() {
        Foundry.createCoreRegistries(manager);
        Foundry.registerContent(manager, host, List.of(), new AnnotationScanner(log) {
            @Override
            public Set<Class<?>> scanPlugin(Plugin plugin) { return Set.of(); }
        });
        assertEquals(RUNTIME, manager.getCurrentPhase());
        assertTrue(manager.getRegistry(ENERGY_UNITS).size() > 0);
        assertThrows(IllegalStateException.class, () -> manager.getMutableRegistry(ENERGY_UNITS));
        assertTrue(manager.getMutableRegistry(BLOCKS).isOpen());
        manager.transitionTo(SHUTDOWN);
        assertThrows(IllegalStateException.class, () -> manager.getMutableRegistry(BLOCKS));
    }
}
