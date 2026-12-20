package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.storage.loot.LootTableList;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public final class FFDAbandonedCampLoot {
    private static final String COMMON_CHEST = "chests/abandoned_camp_common_chest";
    private static final String SECRET_CHEST = "chests/abandoned_camp_secret_chest";
    private static final String BARREL = "barrels/abandoned_camp_barrel";

    private FFDAbandonedCampLoot() {}

    static void register() {
        for (String path : new String[]{COMMON_CHEST, SECRET_CHEST, BARREL}) {
            LootTableList.register(new ResourceLocation(FarmerFutureDelight.MODID, path));
        }
        FFDExplorationMapLoot.register();
    }

    public static boolean matches(ResourceLocation id) {
        if (!FarmerFutureDelight.MODID.equals(id.getResourceDomain())) return false;
        String path = id.getResourcePath();
        return COMMON_CHEST.equals(path) || SECRET_CHEST.equals(path) || BARREL.equals(path);
    }
}
