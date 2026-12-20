package xy177.farmersfuturedelight.api;

import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.common.registry.FFDPotterySherds;

public final class PotterySherds {
    private PotterySherds() { }

    public static void register(Item item, ResourceLocation patternTexture) {
        FFDPotterySherds.register(item, patternTexture);
    }
}
