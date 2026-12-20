package xy177.farmersfuturedelight.common.registry;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.api.ArmorTrims;

final class FFDArmorTrimConfiguration {
    private static final Logger LOGGER = LogManager.getLogger("FFD Armor Trims");

    private FFDArmorTrimConfiguration() {
    }

    static void load(@Nullable JsonObject config) {
        if (config == null) return;
        loadEntries(config, "patterns", entry -> FFDArmorTrims.registerCustomPattern(
                location(entry, "id"), FFDWorkstationDefaults.ingredient(entry.get("template")),
                entry.get("translationKey").getAsString(), location(entry, "humanoid"),
                location(entry, "leggings")));
        loadEntries(config, "materials", entry -> ArmorTrims.registerMaterial(
                location(entry, "id"), FFDWorkstationDefaults.ingredient(entry.get("ingredient")),
                entry.get("translationKey").getAsString(), color(entry.get("color")),
                location(entry, "palette"), matchingPalette(entry)));
    }

    static void forEachPalette(@Nullable JsonObject config, Consumer<ResourceLocation> action) {
        if (config == null) return;
        loadEntries(config, "materials", entry -> {
            ResourceLocation palette = location(entry, "palette");
            ResourceLocation matching = matchingPalette(entry);
            action.accept(palette);
            if (matching != null) action.accept(matching);
        });
    }

    @Nullable
    public static ResourceLocation matchingPalette(JsonObject entry) {
        return entry.has("matchingArmorPalette") ? location(entry, "matchingArmorPalette") : null;
    }

    public static ResourceLocation location(JsonObject entry, String key) {
        return new ResourceLocation(entry.get(key).getAsString());
    }

    public static int color(JsonElement value) {
        String text = value.getAsString();
        if (!text.startsWith("#")) return value.getAsInt();
        if (!text.matches("#[0-9a-fA-F]{6}")) {
            throw new IllegalArgumentException("Armor trim color must use #RRGGBB");
        }
        return Integer.parseInt(text.substring(1), 16);
    }

    public static void loadEntries(JsonObject config, String key, Consumer<JsonObject> load) {
        JsonElement entries = config.get(key);
        if (entries == null) return;
        if (!entries.isJsonArray()) {
            LOGGER.error("Expected an array for armor trim {}", key);
            return;
        }
        JsonArray array = entries.getAsJsonArray();
        for (JsonElement entry : array) {
            try {
                load.accept(entry.getAsJsonObject());
            } catch (RuntimeException exception) {
                LOGGER.error("Skipping invalid armor trim {} entry {}", key, entry, exception);
            }
        }
    }
}
