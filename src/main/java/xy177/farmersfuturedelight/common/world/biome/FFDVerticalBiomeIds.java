package xy177.farmersfuturedelight.common.world.biome;

/**
 * Stable persisted identities, independent of process-local biome IDs.
 */
public final class FFDVerticalBiomeIds {
    public static final byte NONE = 0;
    public static final byte LUSH_CAVES = 1;
    public static final byte DRIPSTONE_CAVES = 2;
    public static final byte MEADOW = 3;
    public static final byte GROVE = 4;
    public static final byte SNOWY_SLOPES = 5;
    public static final byte JAGGED_PEAKS = 6;
    public static final byte FROZEN_PEAKS = 7;
    public static final byte STONY_PEAKS = 8;
    public static final byte NETHER_WASTES = 9;
    public static final byte SOUL_SAND_VALLEY = 10;
    public static final byte CRIMSON_FOREST = 11;
    public static final byte WARPED_FOREST = 12;
    public static final byte BASALT_DELTAS = 13;
    public static final byte DEEP_DARK = 14;
    public static final byte SULFUR_CAVES = 15;
    public static final byte ICE_CAVES = 16;
    public static final byte CUSTOM = -1;

    private FFDVerticalBiomeIds() {
    }

    public static byte code(FFDVerticalBiome biome) {
        if (biome == FFDVerticalBiome.NONE) return NONE;
        if (biome == FFDVerticalBiome.LUSH_CAVES) return LUSH_CAVES;
        if (biome == FFDVerticalBiome.DRIPSTONE_CAVES) return DRIPSTONE_CAVES;
        if (biome == FFDVerticalBiome.MEADOW) return MEADOW;
        if (biome == FFDVerticalBiome.GROVE) return GROVE;
        if (biome == FFDVerticalBiome.SNOWY_SLOPES) return SNOWY_SLOPES;
        if (biome == FFDVerticalBiome.JAGGED_PEAKS) return JAGGED_PEAKS;
        if (biome == FFDVerticalBiome.FROZEN_PEAKS) return FROZEN_PEAKS;
        if (biome == FFDVerticalBiome.STONY_PEAKS) return STONY_PEAKS;
        if (biome == FFDVerticalBiome.NETHER_WASTES) return NETHER_WASTES;
        if (biome == FFDVerticalBiome.SOUL_SAND_VALLEY) return SOUL_SAND_VALLEY;
        if (biome == FFDVerticalBiome.CRIMSON_FOREST) return CRIMSON_FOREST;
        if (biome == FFDVerticalBiome.WARPED_FOREST) return WARPED_FOREST;
        if (biome == FFDVerticalBiome.BASALT_DELTAS) return BASALT_DELTAS;
        if (biome == FFDVerticalBiome.DEEP_DARK) return DEEP_DARK;
        if (biome == FFDVerticalBiome.SULFUR_CAVES) return SULFUR_CAVES;
        if (biome == FFDVerticalBiome.ICE_CAVES) return ICE_CAVES;
        return CUSTOM;
    }

    public static FFDVerticalBiome byCode(byte code) {
        switch (code) {
            case NONE:
                return FFDVerticalBiome.NONE;
            case LUSH_CAVES:
                return FFDVerticalBiome.LUSH_CAVES;
            case DRIPSTONE_CAVES:
                return FFDVerticalBiome.DRIPSTONE_CAVES;
            case MEADOW:
                return FFDVerticalBiome.MEADOW;
            case GROVE:
                return FFDVerticalBiome.GROVE;
            case SNOWY_SLOPES:
                return FFDVerticalBiome.SNOWY_SLOPES;
            case JAGGED_PEAKS:
                return FFDVerticalBiome.JAGGED_PEAKS;
            case FROZEN_PEAKS:
                return FFDVerticalBiome.FROZEN_PEAKS;
            case STONY_PEAKS:
                return FFDVerticalBiome.STONY_PEAKS;
            case NETHER_WASTES:
                return FFDVerticalBiome.NETHER_WASTES;
            case SOUL_SAND_VALLEY:
                return FFDVerticalBiome.SOUL_SAND_VALLEY;
            case CRIMSON_FOREST:
                return FFDVerticalBiome.CRIMSON_FOREST;
            case WARPED_FOREST:
                return FFDVerticalBiome.WARPED_FOREST;
            case BASALT_DELTAS:
                return FFDVerticalBiome.BASALT_DELTAS;
            case DEEP_DARK:
                return FFDVerticalBiome.DEEP_DARK;
            case SULFUR_CAVES:
                return FFDVerticalBiome.SULFUR_CAVES;
            case ICE_CAVES:
                return FFDVerticalBiome.ICE_CAVES;
            default:
                throw new IllegalArgumentException("Unknown vertical biome code " + (code & 255));
        }
    }
}
