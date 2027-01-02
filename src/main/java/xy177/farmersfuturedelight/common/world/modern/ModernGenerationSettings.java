package xy177.farmersfuturedelight.common.world.modern;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldType;
import xy177.farmersfuturedelight.common.world.WorldTypeExtended;

public final class ModernGenerationSettings {
    public static final String ENGINE = "modern_v1";
    private static final String ENGINE_KEY = "ffdGenerator";
    public final int workers;
    public final int lookahead;
    public final int capacity;

    private ModernGenerationSettings(int workers, int lookahead, int capacity) {
        this.workers = workers;
        this.lookahead = lookahead;
        this.capacity = capacity;
    }

    static ModernGenerationSettings deepCavesDefaults() {
        int workers = Math.max(1, Math.min(2, Runtime.getRuntime().availableProcessors() - 2));
        return new ModernGenerationSettings(workers, workers, 8);
    }

    public static String newWorldOptions(String options, WorldType type, MinecraftServer server) {
        return type instanceof WorldTypeExtended && server.isDedicatedServer() ? withDefaultEngine(options) : options;
    }

    public static String withDefaultEngine(String options) {
        JsonObject json = options == null || options.trim().isEmpty() ? new JsonObject() : parseOptions(options);
        if (json == null || json.has(ENGINE_KEY)) return options;
        json.addProperty(ENGINE_KEY, ENGINE);
        return json.toString();
    }

    public static ModernGenerationSettings read(String options) {
        JsonObject json = parseOptions(options);
        if (json == null || !json.has(ENGINE_KEY)) return null;
        String engine = json.get(ENGINE_KEY).getAsString();
        if ("legacy".equals(engine)) return null;
        if (!ENGINE.equals(engine)) {
            throw new IllegalArgumentException("Unsupported FFD world generator: " + engine);
        }
        int available = Runtime.getRuntime().availableProcessors();
        int workers = integer(json, "ffdGenerationWorkers", Math.max(1, Math.min(4, available - 2)), 0, 8);
        int lookahead = integer(json, "ffdGenerationLookahead", Math.max(1, workers), 0, 32);
        int capacity = integer(json, "ffdGenerationCapacity", Math.max(16, lookahead * 2), 2, 64);
        if (capacity <= workers) {
            throw new IllegalArgumentException("ffdGenerationCapacity must be greater than ffdGenerationWorkers");
        }
        if (lookahead >= capacity) {
            throw new IllegalArgumentException("ffdGenerationLookahead must be smaller than ffdGenerationCapacity");
        }
        return new ModernGenerationSettings(workers, lookahead, capacity);
    }

    public static JsonObject parseOptions(String options) {
        if (options == null || options.trim().isEmpty()) return null;
        try {
            JsonElement parsed = new JsonParser().parse(options);
            return parsed.isJsonObject() ? parsed.getAsJsonObject() : null;
        } catch (com.google.gson.JsonParseException exception) {
            if (options.contains(ENGINE_KEY)) throw new IllegalArgumentException("Invalid FFD world generator settings", exception);
            return null;
        }
    }

    public static int integer(JsonObject json, String key, int fallback, int minimum, int maximum) {
        if (!json.has(key)) return fallback;
        JsonElement element = json.get(key);
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException(key + " must be an integer");
        }
        double supplied = element.getAsDouble();
        if (!Double.isFinite(supplied) || supplied != Math.rint(supplied)
                || supplied < minimum || supplied > maximum) {
            throw new IllegalArgumentException(key + " must be in " + minimum + ".." + maximum);
        }
        return (int) supplied;
    }
}
