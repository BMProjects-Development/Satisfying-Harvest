package org.bmp.satisfying_harvest.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.bmp.satisfying_harvest.Constants;

/** Resolve IDs and validate stages on the client thread, publish one snapshot to mesh workers. */
final class CropRules {
    private static final Set<String> FIELDS = Set.of("id", "property", "mature", "reset", "harvest",
            "animate", "wind", "growTo", "replantTo", "base");
    private static volatile Map<Block, Rule> rules = Map.of();
    record Rule(CropTraits.Adapter adapter, boolean harvest, Block growTo, Block replantTo, Block base) {}
    static Rule get(Block block) { return rules.get(block); }

    static void reload(Path file) {
        try {
            rules = parse(Files.notExists(file) ? "[]" : Files.readString(file));
        } catch (IOException | RuntimeException e) {
            Constants.LOG.warn("Keeping previous crop rules. Cannot read {}: {}", file, e.getMessage());
        }
    }

    static Map<Block, Rule> parse(String json) {
        Map<Block, Rule> result = new HashMap<>();
        var array = JsonParser.parseString(json).getAsJsonArray();
        for (int i = 0; i < array.size(); i++) {
            try {
                JsonObject obj = array.get(i).getAsJsonObject();
                for (String key : obj.keySet()) if (!FIELDS.contains(key)) throw new IllegalArgumentException("Unknown field " + key);
                if (!obj.has("id")) throw new IllegalArgumentException("Missing id");
                Block block = resolve(obj, "id");
                if (block == null) continue;
                if (result.containsKey(block)) throw new IllegalArgumentException("Duplicate id " + obj.get("id"));
                Property<?> property = obj.has("property") ? block.getStateDefinition().getProperty(obj.get("property").getAsString())
                        : CropTraits.growthProperty(block.defaultBlockState());
                if (property == null && (obj.has("property") || obj.has("mature") || obj.has("reset")))
                    throw new IllegalArgumentException("Unknown growth property for " + obj.get("id"));
                int mature = stage(obj, property, "mature", Integer.MAX_VALUE);
                int reset = stage(obj, property, "reset", Integer.MIN_VALUE);
                if (reset >= mature) throw new IllegalArgumentException("reset must be below mature");
                boolean animate = flag(obj, "animate"), wind = flag(obj, "wind");
                var adapter = CropTraits.inferred(block, property, animate, wind, mature, reset);
                Block grow = resolve(obj, "growTo"), replant = resolve(obj, "replantTo");
                if (grow == block || replant == block || grow != null && grow == replant)
                    throw new IllegalArgumentException("Ambiguous block transitions for " + obj.get("id"));
                result.put(block, new Rule(adapter, flag(obj, "harvest"), grow, replant, resolve(obj, "base")));
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("Rule " + (i + 1) + ": " + e.getMessage(), e);
            }
        }
        return Map.copyOf(result);
    }

    private static boolean flag(JsonObject obj, String key) {
        if (!obj.has(key)) return true;
        if (!obj.getAsJsonPrimitive(key).isBoolean()) throw new IllegalArgumentException(key + " must be boolean");
        return obj.get(key).getAsBoolean();
    }

    private static Block resolve(JsonObject obj, String key) {
        if (!obj.has(key)) return null;
        String id = obj.get(key).getAsString();
        ResourceLocation location = ResourceLocation.tryParse(id);
        if (location == null || id.indexOf(':') <= 0 || !location.toString().equals(id))
            throw new IllegalArgumentException("Invalid block ID " + id);
        Block block = BuiltInRegistries.BLOCK.getOptional(location).orElse(null);
        if (block == null) Constants.LOG.info("Skipping unavailable crop {} ({})", id, key);
        else if (block.defaultBlockState().isAir()) throw new IllegalArgumentException("Air cannot be a crop");
        return block;
    }

    private static <T extends Comparable<T>> int stage(JsonObject obj, Property<T> property, String key, int fallback) {
        if (!obj.has(key)) return fallback;
        String value = obj.get(key).getAsString();
        for (T possible : property.getPossibleValues())
            if (property.getName(possible).equals(value)) return CropTraits.rankValue(possible);
        throw new IllegalArgumentException("Invalid " + key + " value " + value + " for " + property.getName());
    }
}
