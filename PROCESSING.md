# Extending machines

Use the API on the owning region. Keep the eight-argument Recipe constructor for plain materials. Material-only operations intentionally cannot consume or extract custom variants.

## Exact items and dynamic recipes

Capture the item once with ItemKey.capture(stack) and pass the quantity separately to Machine.insertItem. Respect the returned accepted count. The key contains the carrier, optional Foundry ID and a serialized one-item copy. Select inputs by customId when cosmetic changes are irrelevant, but reserve the exact key from the input map. To return captured items, call restore on the key and set the extracted count. For an ID-only output key, resolve its definition through ITEMS and call createItemStack instead.

```java
var ore = new NamespacedKey("demo", "ore");
var metal = new NamespacedKey("demo", "molten_metal");
var recipe = Recipe.dynamic(new NamespacedKey("demo", "smelt"), furnaceId, 5, 20,
    (items, feed) -> items.keySet().stream()
        .filter(k -> ore.equals(k.customId()))
        .min(Comparator.comparing(ItemKey::data))
        .map(k -> new Batch(Map.of(k, 1), FluidStack.EMPTY,
            Map.of(), FluidStack.custom(metal, Material.LAVA, 200))));
FoundryAPI.getRegistryManager().getMutableRegistry(FoundryRegistries.RECIPES)
    .register(recipe.id(), recipe);
```

Resolvers receive immutable inputs. Return Optional.empty() for a mismatch. A batch can produce a random amount, bonus items or no drops. Never mutate inventories inside a resolver. A feasible dynamic result is pinned even if output is blocked or energy is low. Withdrawing an unpaid input releases that selection. Paid batches reserve inputs until completion. Keep recipe IDs stable and version IDs when changing duration or cost.

## Fluids and machine extensions

SimpleTank still rejects mixing. A custom fluid matches only the same ID and carrier. Use a stable carrier for each ID. MixtureTank in foundry-fluid is an opt-in vessel for custom runtimes. Use contents() to inspect component amounts and restore(savedComponents) to validate and replace the whole mixture. Use a single unit per vessel. Alloys, temperature and mixing rules belong to the addon.

Override MachineDefinition.createMachine for both placement and reload. Return the supplied standard processor or a MachineRuntime with the requested UUID, definition and position. Use a stable positive interval. The scheduler invokes tick on the owning region. Keep snapshot pure, fast and independent of Bukkit world access, including at shutdown. Version custom payloads and implement loadSnapshot, including any mixture components. The standard processor saves its own input and output tanks, not arbitrary addon vessels.

## Migration

The standard processor reads version 1 snapshots and writes version 2, including exact keys and reserved batches. Back up blocks.db before deploying. Old builds cannot read version 2. Retain the old recipe registration until outstanding version 1 batches finish. Test item metadata round trips and chunk unload on a real Paper/Folia server before deployment.
