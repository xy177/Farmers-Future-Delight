package xy177.farmersfuturedelight.api;

import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.common.item.ItemFishBucket;

public final class FishBuckets {
    private FishBuckets() { }

    public static ItemFishBucket create(ResourceLocation entityId) {
        return new ItemFishBucket(entityId);
    }
}
