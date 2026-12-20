package xy177.farmersfuturedelight.common.registry;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;

public final class FFDPotterySherds {
    private static final Map<Item, ResourceLocation> PATTERNS = new LinkedHashMap<>();

    private FFDPotterySherds() { }

    public static void register(Item item, ResourceLocation patternTexture) {
        PATTERNS.put(Objects.requireNonNull(item, "item"), Objects.requireNonNull(patternTexture, "patternTexture"));
    }

    @Nullable
    public static ResourceLocation getPatternTexture(Item item) {
        return PATTERNS.get(item);
    }

    static Iterable<Item> registeredItems() {
        return Collections.unmodifiableSet(PATTERNS.keySet());
    }
}
