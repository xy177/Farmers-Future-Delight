package xy177.farmersfuturedelight.common.worldgen;

/**
 * Fixed identifiers for the private generation effects.
 */
public final class FFDEffectIds {
    public static final byte TILE = 1;
    public static final byte NOTIFY = 2;
    public static final byte ENTITY = 3;
    public static final byte FLUID = 4;
    public static final byte TICK = 5;
    public static final byte BLOCK_TICK = 6;
    public static final byte BEES = 7;
    public static final byte TREASURE = 8;
    public static final byte OCEAN_NOTIFY = 9;
    public static final byte OCEAN_ADDED = 10;
    public static final byte CHEST_LOOT = 11;
    public static final byte DROWNED = 12;
    public static final byte FOSSIL_NOTIFY = 13;
    public static final byte PUMPKIN_PLACED = 14;
    public static final byte PORTAL_NOTIFY = 15;
    public static final byte ACTIVATE_LAVA = 16;
    public static final byte PLANT_GROW = 17;

    private FFDEffectIds() {
    }

    public static byte code(String type) {
        if (type == null) return 0;
        switch (type) {
            case FFDFeature.TILE:
                return TILE;
            case FFDFeature.NOTIFY:
                return NOTIFY;
            case FFDFeature.ENTITY:
                return ENTITY;
            case FFDFeature.FLUID:
                return FLUID;
            case FFDFeature.TICK:
                return TICK;
            case FFDFeature.BLOCK_TICK:
                return BLOCK_TICK;
            case FFDFeature.BEES:
                return BEES;
            case FFDFeature.TREASURE:
                return TREASURE;
            case FFDOceanPlans.NOTIFY:
                return OCEAN_NOTIFY;
            case FFDOceanPlans.BLOCK_ADDED:
                return OCEAN_ADDED;
            case FFDOceanPlans.CHEST_LOOT:
                return CHEST_LOOT;
            case FFDOceanPlans.DROWNED:
                return DROWNED;
            case FFDTerrainFeatures.FOSSIL_NOTIFY:
                return FOSSIL_NOTIFY;
            case FFDTerrainFeatures.PUMPKIN_PLACED:
                return PUMPKIN_PLACED;
            case MapGenFFDRuinedPortal.NOTIFY:
                return PORTAL_NOTIFY;
            case MapGenFFDRuinedPortal.ACTIVATE_LAVA:
                return ACTIVATE_LAVA;
            case FFDCanopyFeatures.PLANT_GROW:
                return PLANT_GROW;
            default:
                return 0;
        }
    }

    public static String name(byte type) {
        switch (type) {
            case TILE:
                return FFDFeature.TILE;
            case NOTIFY:
                return FFDFeature.NOTIFY;
            case ENTITY:
                return FFDFeature.ENTITY;
            case FLUID:
                return FFDFeature.FLUID;
            case TICK:
                return FFDFeature.TICK;
            case BLOCK_TICK:
                return FFDFeature.BLOCK_TICK;
            case BEES:
                return FFDFeature.BEES;
            case TREASURE:
                return FFDFeature.TREASURE;
            case OCEAN_NOTIFY:
                return FFDOceanPlans.NOTIFY;
            case OCEAN_ADDED:
                return FFDOceanPlans.BLOCK_ADDED;
            case CHEST_LOOT:
                return FFDOceanPlans.CHEST_LOOT;
            case DROWNED:
                return FFDOceanPlans.DROWNED;
            case FOSSIL_NOTIFY:
                return FFDTerrainFeatures.FOSSIL_NOTIFY;
            case PUMPKIN_PLACED:
                return FFDTerrainFeatures.PUMPKIN_PLACED;
            case PORTAL_NOTIFY:
                return MapGenFFDRuinedPortal.NOTIFY;
            case ACTIVATE_LAVA:
                return MapGenFFDRuinedPortal.ACTIVATE_LAVA;
            case PLANT_GROW:
                return FFDCanopyFeatures.PLANT_GROW;
            default:
                throw new IllegalArgumentException("Unknown FFD effect " + type);
        }
    }
}
