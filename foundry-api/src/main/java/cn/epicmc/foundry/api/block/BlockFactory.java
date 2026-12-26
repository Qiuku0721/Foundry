package cn.epicmc.foundry.api.block;

import org.bukkit.Location;

/**
 * Factory for creating block instances.
 * <p>
 * Each block definition has an associated factory that creates new instances
 * when the block is placed in the world.
 * <p>
 * The factory is responsible for:
 * <ul>
 *   <li>Creating new block/machine instances</li>
 *   <li>Initializing default state</li>
 *   <li>Setting up capabilities</li>
 *   <li>Applying placement context (direction, player data, etc)</li>
 * </ul>
 */
@FunctionalInterface
public interface BlockFactory {

    /**
     * Create a new block instance at the given location.
     * <p>
     * This is called when:
     * <ul>
     *   <li>A player places the block</li>
     *   <li>The block is placed programmatically</li>
     * </ul>
     * <p>
     * The created instance should be initialized with default values.
     * Database restoration uses {@link #restore} instead.
     *
     * @param definition The block definition
     * @param location The world location where the block is placed
     * @param context Additional context about the placement
     * @return A new block instance
     */
    BlockInstance create(
        BlockDefinition definition,
        Location location,
        PlacementContext context
    );

    /**
     * Rebuild a custom instance from its persisted base state. Implementations
     * must preserve the UUID, location and definition. No placement event fires.
     */
    default BlockInstance restore(BlockDefinition definition, BlockInstance saved) {
        return saved;
    }
}
