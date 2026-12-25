package xy177.farmersfuturedelight.common.worldgen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.shorts.AbstractShortComparator;
import it.unimi.dsi.fastutil.shorts.ShortArrayFIFOQueue;
import it.unimi.dsi.fastutil.shorts.ShortArrayList;
import it.unimi.dsi.fastutil.shorts.ShortArrays;
import net.minecraft.util.ResourceLocation;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Saved IDs are permanent. Run updateJigsawElementIds to append new bundled definitions. */
final class FFDJigsawElementIds {
    static final short DYNAMIC = 0;
    private static final String INDEX = "/assets/farmers_future_delight/jigsaw_element_ids.json";
    private static final Int2ObjectOpenHashMap<JsonObject> DEFINITIONS = new Int2ObjectOpenHashMap<>();
    private static final Object2ObjectOpenHashMap<ResourceLocation, ShortArrayList> POOLS = new Object2ObjectOpenHashMap<>();
    private static final AbstractShortComparator BY_ID = new AbstractShortComparator() {
        @Override public int compare(short a, short b) {
            return Integer.compare(Short.toUnsignedInt(a), Short.toUnsignedInt(b));
        }
    };

    static {
        try (InputStream input = FFDJigsawElementIds.class.getResourceAsStream(INDEX)) {
            if (input == null) throw new IOException("Missing " + INDEX);
            JsonReader reader = new JsonReader(new InputStreamReader(input, StandardCharsets.UTF_8));
            JsonParser parser = new JsonParser();
            reader.beginObject();
            while (reader.hasNext()) {
                ResourceLocation pool = new ResourceLocation(reader.nextName());
                ShortArrayList ids = new ShortArrayList();
                if (POOLS.put(pool, ids) != null) throw new IOException("Duplicate pool " + pool);
                JsonObject group = parser.parse(reader).getAsJsonObject();
                JsonObject defaults = group.getAsJsonObject("locationDefaults");
                for (Map.Entry<String, JsonElement> entry : group.getAsJsonObject("elements").entrySet()) {
                    int id = Integer.parseInt(entry.getKey());
                    JsonElement value = entry.getValue();
                    JsonObject definition;
                    if (value.isJsonObject()) {
                        definition = value.getAsJsonObject();
                    } else {
                        if (defaults == null || !value.getAsJsonPrimitive().isString())
                            throw new IOException("Invalid location for jigsaw ID " + id + " in " + pool);
                        definition = new JsonObject();
                        for (Map.Entry<String, JsonElement> field : defaults.entrySet())
                            definition.add(field.getKey(), field.getValue());
                        definition.addProperty("location", value.getAsString());
                    }
                    if (id < 1 || id > 65535 || DEFINITIONS.put(id, definition) != null)
                        throw new IOException("Invalid or duplicate jigsaw ID " + id + " in " + pool);
                    ids.add((short) id);
                }
                ShortArrays.quickSort(ids.elements(), 0, ids.size(), BY_ID);
            }
            reader.endObject();
            if (DEFINITIONS.isEmpty()) throw new IOException("Empty " + INDEX);
        } catch (IOException | RuntimeException failure) {
            throw new IllegalStateException("Cannot read " + INDEX, failure);
        }
    }

    private FFDJigsawElementIds() {}

    // Only called for bundled pools. Reordering entries or editing weights never changes their saved meaning.
    static short[] assign(ResourceLocation pool, JsonArray entries) {
        ShortArrayList ids = POOLS.get(pool);
        if (ids == null) return null;
        short[] array = ids.elements();
        int size = ids.size();
        short[] codes = new short[entries.size()];
        int index = 0;
        while (index < size && index < codes.length) {
            if (!definition(array[index]).equals(entries.get(index).getAsJsonObject().get("element"))) break;
            codes[index] = array[index];
            index++;
        }
        if (index == size || index == codes.length) return codes;

        // Multiple entries may have identical definitions. Reuse each historical ID at most once.
        Object2ObjectOpenHashMap<JsonObject, ShortArrayFIFOQueue> remaining = new Object2ObjectOpenHashMap<>();
        for (int i = index; i < size; i++) {
            remaining.computeIfAbsent(definition(array[i]), ignored -> new ShortArrayFIFOQueue(1)).enqueue(array[i]);
        }
        for (int i = index; i < codes.length; i++) {
            ShortArrayFIFOQueue matches = remaining.get(entries.get(i).getAsJsonObject().get("element"));
            if (matches != null && !matches.isEmpty()) codes[i] = matches.dequeueShort();
        }
        return codes;
    }

    static JsonObject definition(short code) {
        int id = Short.toUnsignedInt(code);
        JsonObject definition = DEFINITIONS.get(id);
        if (definition == null) throw new IllegalArgumentException("Unknown bundled jigsaw element ID " + id);
        return definition;
    }
}
