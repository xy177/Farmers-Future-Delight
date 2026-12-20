package xy177.farmersfuturedelight.common.registry;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.entity.item.EntityPainting;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.EnumHelper;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public final class FFDPaintings {
    private static final String DEFINITIONS = "/assets/" + FarmerFutureDelight.MODID + "/painting_variants/";
    private static final ResourceLocation ATLAS = new ResourceLocation(FarmerFutureDelight.MODID,
            "textures/painting/tricky_trials_atlas.png");
    private static final Set<EntityPainting.EnumArt> TRIALS = new HashSet<>();

    private FFDPaintings() {
    }

    public static void register() {
        for (JsonElement entry : read("tricky_trials_atlas").getAsJsonArray()) {
            JsonObject slot = entry.getAsJsonObject();
            String name = slot.get("variant").getAsString();
            JsonObject variant = read(name).getAsJsonObject();
            TRIALS.add(EnumHelper.addArt("FFD_" + name.toUpperCase(Locale.ROOT), name,
                    variant.get("width").getAsInt() * 16, variant.get("height").getAsInt() * 16,
                    slot.get("x").getAsInt(), slot.get("y").getAsInt()));
        }
    }

    public static JsonElement read(String name) {
        try (InputStream stream = FFDPaintings.class.getResourceAsStream(DEFINITIONS + name + ".json")) {
            if (stream == null) throw new IOException("Missing painting definition " + name);
            return new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot load painting definition " + name, exception);
        }
    }

    public static ResourceLocation texture(ResourceLocation original, EntityPainting painting) {
        return TRIALS.contains(painting.art) ? ATLAS : original;
    }
}
