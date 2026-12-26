package cn.epicmc.foundry.machine;

import cn.epicmc.foundry.api.block.BlockState;
import cn.epicmc.foundry.api.fluid.FluidStack;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import java.io.*;
import java.util.*;

record MachineSnapshot(long energy, FluidStack feed, FluidStack product, Map<Material, Integer> inputs,
                       Map<Material, Integer> outputs, NamespacedKey recipe, int progress, BlockState state) {
    String encode() {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeInt(1);
            out.writeLong(energy);
            for (var fluid : List.of(feed, product)) {
                out.writeUTF(fluid.getType().name());
                out.writeLong(fluid.getAmount());
            }
            for (var items : List.of(inputs, outputs)) {
                out.writeInt(items.size());
                for (var entry : items.entrySet()) {
                    out.writeUTF(entry.getKey().name());
                    out.writeInt(entry.getValue());
                }
            }
            out.writeUTF(recipe == null ? "" : recipe.toString());
            out.writeInt(progress);
            out.writeUTF(state.name());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    static MachineSnapshot decode(String encoded) {
        try (var in = new DataInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(encoded)))) {
            if (in.readInt() != 1) throw new IOException("Unknown machine format");
            long energy = in.readLong();
            var feed = readFluid(in);
            var product = readFluid(in);
            var inputs = readItems(in);
            var outputs = readItems(in);
            String key = in.readUTF();
            var recipe = key.isEmpty() ? null : Objects.requireNonNull(NamespacedKey.fromString(key));
            int progress = in.readInt();
            var state = BlockState.valueOf(in.readUTF());
            if (energy < 0 || progress < 0 || (progress == 0) != (recipe == null) || in.available() != 0)
                throw new IOException("Invalid machine data");
            return new MachineSnapshot(energy, feed, product, inputs, outputs, recipe, progress, state);
        } catch (IOException e) {
            throw new IllegalArgumentException("Invalid machine snapshot", e);
        }
    }

    private static FluidStack readFluid(DataInputStream in) throws IOException {
        return FluidStack.of(Material.valueOf(in.readUTF()), in.readLong());
    }

    private static Map<Material, Integer> readItems(DataInputStream in) throws IOException {
        var items = new EnumMap<Material, Integer>(Material.class);
        int size = in.readInt();
        if (size < 0 || size > Material.values().length) throw new IOException("Invalid buffer size");
        for (int i = 0; i < size; i++) {
            Material type = Material.valueOf(in.readUTF());
            int amount = in.readInt();
            if (type == Material.AIR || amount <= 0 || items.put(type, amount) != null)
                throw new IOException("Invalid item entry");
        }
        return items;
    }
}
