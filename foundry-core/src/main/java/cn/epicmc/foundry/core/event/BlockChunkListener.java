package cn.epicmc.foundry.core.event;

import cn.epicmc.foundry.api.block.BlockDefinition;
import cn.epicmc.foundry.api.machine.MachineDefinition;
import cn.epicmc.foundry.machine.ProcessingMachine;
import cn.epicmc.foundry.api.block.BlockState;
import cn.epicmc.foundry.api.registry.Registry;
import cn.epicmc.foundry.common.block.SimpleBlockInstance;
import cn.epicmc.foundry.core.block.BlockManager;
import cn.epicmc.foundry.storage.DatabaseManager;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.plugin.Plugin;

import java.util.logging.Level;
import java.util.logging.Logger;

/** Restore only on the owning region. Never load terrain just to read a snapshot. */
public final class BlockChunkListener implements Listener {
    private final DatabaseManager store;
    private final BlockManager blocks;
    private final Registry<BlockDefinition> definitions;
    private final Logger logger;

    public BlockChunkListener(DatabaseManager store, BlockManager blocks,
                              Registry<BlockDefinition> definitions, Logger logger) {
        this.store = store;
        this.blocks = blocks;
        this.definitions = definitions;
        this.logger = logger;
    }

    public void restoreLoaded(Plugin plugin) {
        var server = plugin.getServer();
        for (var key : store.chunks()) {
            World world = server.getWorld(key.world());
            if (world == null || !world.isChunkLoaded(key.x(), key.z())) continue;
            server.getRegionScheduler().execute(plugin, world, key.x(), key.z(), () -> {
                if (world.isChunkLoaded(key.x(), key.z())) restore(world, key.x(), key.z());
            });
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(ChunkLoadEvent event) {
        restore(event.getWorld(), event.getChunk().getX(), event.getChunk().getZ());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUnload(ChunkUnloadEvent event) {
        blocks.unload(event.getWorld().getUID(), event.getChunk().getX(), event.getChunk().getZ());
    }

    public void restore(World world, int x, int z) {
        for (var row : store.rows(world.getUID(), x, z)) {
            var p = row.position();
            try {
                var key = NamespacedKey.fromString(row.definition());
                var definition = definitions.get(key).orElse(null);
                if (definition == null) continue; // Keep data for temporarily missing addons.
                Location at = new Location(world, p.x(), p.y(), p.z());
                if (blocks.hasBlock(at)) continue;
                if (world.getBlockAt(at).getType() != definition.getBaseMaterial()) {
                    store.delete(p);
                    continue;
                }
                var saved = new SimpleBlockInstance(row.id(), key, at, BlockState.valueOf(row.state()));
                cn.epicmc.foundry.api.block.BlockInstance restored;
                if (definition instanceof MachineDefinition machine) {
                    var processor = machine.createMachine(row.id(), at.clone(),
                        () -> new ProcessingMachine(row.id(), key, at, machine.machineSpec()));
                    if (!row.payload().isEmpty()) processor.loadSnapshot(row.payload());
                    else processor.setState(saved.getState());
                    restored = processor;
                } else {
                    if (!row.payload().isEmpty()) throw new IllegalStateException("Machine definition required");
                    var factory = definition.getFactory();
                    restored = factory == null ? saved : factory.restore(definition, saved);
                }
                if (!row.id().equals(restored.getUniqueId()) || !key.equals(restored.getDefinitionId())
                        || !p.equals(BlockManager.position(restored.getLocation()))) {
                    throw new IllegalArgumentException("Restored block identity changed");
                }
                blocks.registerBlock(restored);
            } catch (RuntimeException e) {
                logger.log(Level.WARNING, "Cannot restore block at " + p, e);
            }
        }
    }
}
