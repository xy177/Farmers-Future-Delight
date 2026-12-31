package xy177.farmersfuturedelight.api;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.util.ResourceLocation;

public final class EnchantmentAvailability {
    private static volatile Map<ResourceLocation, Boolean> tradeable = Collections.emptyMap();
    private static volatile Map<ResourceLocation, Boolean> discoverable = Collections.emptyMap();

    private EnchantmentAvailability() {
    }

    public static synchronized void setTradeable(ResourceLocation id, boolean enabled) {
        tradeable = withOverride(tradeable, id, enabled);
    }

    public static synchronized void setDiscoverable(ResourceLocation id, boolean enabled) {
        discoverable = withOverride(discoverable, id, enabled);
    }

    public static Map<ResourceLocation, Boolean> tradeableOverrides() {
        return tradeable;
    }

    public static Map<ResourceLocation, Boolean> discoverableOverrides() {
        return discoverable;
    }

    private static Map<ResourceLocation, Boolean> withOverride(Map<ResourceLocation, Boolean> current,
                                                               ResourceLocation id, boolean enabled) {
        Map<ResourceLocation, Boolean> updated = new LinkedHashMap<>(current);
        updated.put(Objects.requireNonNull(id, "id"), enabled);
        return Collections.unmodifiableMap(updated);
    }
}
