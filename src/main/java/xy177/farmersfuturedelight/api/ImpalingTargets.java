package xy177.farmersfuturedelight.api;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.util.ResourceLocation;

public final class ImpalingTargets {
    private static final Set<ResourceLocation> TARGETS = ConcurrentHashMap.newKeySet();

    private ImpalingTargets() {
    }

    public static void register(ResourceLocation entityId) {
        TARGETS.add(entityId);
    }

    public static boolean isRegistered(ResourceLocation entityId) {
        return entityId != null && TARGETS.contains(entityId);
    }
}
