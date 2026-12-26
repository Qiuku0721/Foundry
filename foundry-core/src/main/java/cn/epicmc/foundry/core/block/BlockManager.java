package cn.epicmc.foundry.core.block;

import cn.epicmc.foundry.api.block.BlockDefinition;
import cn.epicmc.foundry.api.block.BlockInstance;
import cn.epicmc.foundry.storage.DatabaseManager;
import cn.epicmc.foundry.storage.DatabaseManager.ChunkKey;
import cn.epicmc.foundry.storage.DatabaseManager.Position;
import cn.epicmc.foundry.storage.DatabaseManager.Row;
import org.bukkit.Location;
import org.bukkit.plugin.Plugin;
import cn.epicmc.foundry.api.recipe.Recipe;
import cn.epicmc.foundry.api.registry.Registry;
import cn.epicmc.foundry.api.machine.MachineRuntime;

import java.util.*;

/** Live instances only. Chunk eviction saves state, physical destruction deletes it. */
public class BlockManager {
    private final Map<ChunkKey, Map<Position, BlockInstance>> chunks = new HashMap<>();
    private final Map<UUID, BlockInstance> instances = new HashMap<>();
    private final DatabaseManager store;
    private final MachineScheduler scheduler;

    public BlockManager() {
        this(null);
    }

    public BlockManager(DatabaseManager store) {
        this(store, null, null);
    }

    public BlockManager(DatabaseManager store, Plugin plugin, Registry<Recipe> recipes) {
        this(store, plugin, recipes, null);
    }

    public BlockManager(DatabaseManager store, Plugin plugin, Registry<Recipe> recipes,
                        Registry<BlockDefinition> definitions) {
        this.store = store;
        scheduler = plugin == null ? null : new MachineScheduler(plugin, recipes, definitions, this::checkpoint);
    }

    private synchronized void checkpoint(MachineRuntime machine) {
        if (instances.get(machine.getUniqueId()) == machine) save(position(machine.getLocation()), machine);
    }

    private void detach(Position p, BlockInstance instance) {
        if (scheduler != null && instance instanceof MachineRuntime machine) {
            scheduler.remove(p.chunk(), machine);
        }
        instances.remove(instance.getUniqueId());
    }

    public static Position position(Location at) {
        return new Position(at.getWorld().getUID(), at.getBlockX(), at.getBlockY(), at.getBlockZ());
    }

    public synchronized void registerBlock(BlockInstance instance) {
        Position p = position(instance.getLocation());
        UUID id = Objects.requireNonNull(instance.getUniqueId());
        BlockInstance existing = instances.get(id);
        if (existing != null && existing != instance) {
            throw new IllegalArgumentException("Duplicate block UUID " + id);
        }
        if (instance instanceof MachineRuntime runtime && runtime.interval() < 1)
            throw new IllegalArgumentException("Invalid machine interval");
        save(p, instance);
        BlockInstance previous = chunks.computeIfAbsent(p.chunk(), k -> new HashMap<>()).put(p, instance);
        if (previous != null) detach(p, previous);
        if (scheduler != null && instance instanceof MachineRuntime machine) {
            scheduler.add(p.chunk(), machine);
        }
        instances.put(id, instance);
    }

    private void save(Position p, BlockInstance instance) {
        if (store != null) {
            store.put(new Row(p, instance.getUniqueId(), instance.getDefinitionId().toString(),
                instance.getState().name(), instance instanceof MachineRuntime machine ? machine.snapshot() : ""));
        }
    }

    public synchronized void unregisterBlock(BlockInstance instance) {
        Position p = position(instance.getLocation());
        Map<Position, BlockInstance> chunk = chunks.get(p.chunk());
        if (chunk == null || chunk.get(p) != instance) return;
        chunk.remove(p);
        if (chunk.isEmpty()) chunks.remove(p.chunk());
        detach(p, instance);
        if (store != null) store.delete(p);
    }

    /** A confirmed world change also invalidates snapshots awaiting region restoration. */
    public synchronized void removeAt(Location location) {
        Position p = position(location);
        BlockInstance instance = chunks.getOrDefault(p.chunk(), Map.of()).get(p);
        if (instance != null) unregisterBlock(instance);
        else if (store != null) store.delete(p);
    }

    public synchronized Optional<BlockInstance> getBlock(Location location) {
        Position p = position(location);
        return Optional.ofNullable(chunks.getOrDefault(p.chunk(), Map.of()).get(p));
    }

    public synchronized Optional<BlockInstance> getBlock(UUID uuid) {
        return Optional.ofNullable(instances.get(uuid));
    }

    public synchronized Collection<BlockInstance> getAllBlocks() {
        return List.copyOf(instances.values());
    }

    public boolean hasBlock(Location location) {
        return getBlock(location).isPresent();
    }

    public synchronized void unload(UUID world, int x, int z) {
        Map<Position, BlockInstance> chunk = chunks.remove(new ChunkKey(world, x, z));
        if (chunk == null) return;
        chunk.forEach((p, instance) -> {
            save(p, instance);
            detach(p, instance);
        });
    }

    /** Only inspect blocks owned by the calling region. */
    public int cleanupInvalidBlocks() {
        int removed = 0;
        for (BlockInstance instance : getAllBlocks()) {
            Location at = instance.getLocation();
            if (org.bukkit.Bukkit.isOwnedByCurrentRegion(at) && instance.isLoaded() && !instance.isValid()) {
                unregisterBlock(instance);
                removed++;
            }
        }
        return removed;
    }

    public synchronized int getBlockCount() {
        return instances.size();
    }

    public synchronized void clear() {
        for (var key : List.copyOf(chunks.keySet())) unload(key.world(), key.x(), key.z());
        chunks.clear();
        instances.clear();
    }
}
