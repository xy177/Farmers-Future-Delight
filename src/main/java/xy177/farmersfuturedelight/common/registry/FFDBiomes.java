package xy177.farmersfuturedelight.common.registry;

import javax.annotation.Nullable;
import net.minecraft.init.Biomes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeEnd;
import net.minecraft.world.biome.BiomeHell;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;

import xy177.farmersfuturedelight.common.biome.BiomeModernCherryGrove;
import xy177.farmersfuturedelight.common.biome.BiomePaleGarden;
import xy177.farmersfuturedelight.common.biome.BiomeDappledForest;
import xy177.farmersfuturedelight.common.biome.BiomeModernMangroveSwamp;
import xy177.farmersfuturedelight.common.biome.BiomeCrimsonForest;
import xy177.farmersfuturedelight.common.biome.BiomeModernMountain;
import xy177.farmersfuturedelight.common.biome.BiomeModernOcean;
import xy177.farmersfuturedelight.common.biome.BiomeBambooJungle;
import xy177.farmersfuturedelight.common.biome.BiomeWarpedForest;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeResolver;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;

public final class FFDBiomes {
    private static final ResourceLocation PALE_BLOOM_GARDEN = new ResourceLocation("palebloom", "pale_garden");
    public static final Biome BAMBOO_JUNGLE = new BiomeBambooJungle();
    public static final Biome CHERRY_GROVE = new BiomeModernCherryGrove();
    public static final Biome PALE_GARDEN = new BiomePaleGarden();
    public static final Biome DAPPLED_FOREST = new BiomeDappledForest();
    public static final Biome MANGROVE_SWAMP = new BiomeModernMangroveSwamp();
    public static final Biome CRIMSON_FOREST = new BiomeCrimsonForest();
    public static final Biome WARPED_FOREST = new BiomeWarpedForest();
    public static final Biome SOUL_SAND_VALLEY = netherBiome("soul_sand_valley", "Soul Sand Valley");
    public static final Biome BASALT_DELTAS = netherBiome("basalt_deltas", "Basalt Deltas");
    public static final Biome END_HIGHLANDS = endBiome("end_highlands", "End Highlands");
    public static final Biome END_MIDLANDS = endBiome("end_midlands", "End Midlands");
    public static final Biome SMALL_END_ISLANDS = endBiome("small_end_islands", "Small End Islands");
    public static final Biome END_BARRENS = endBiome("end_barrens", "End Barrens");
    public static final Biome MEADOW = new BiomeModernMountain(
            "meadow", "Meadow", 0.5F, 0.8F, 0x7BA4FF, 0x0E4ECF, false,
            BiomeModernMountain.SpawnProfile.MEADOW);
    public static final Biome GROVE = new BiomeModernMountain(
            "grove", "Grove", -0.2F, 0.8F, 0x81A0FF, 0x3F76E4, true,
            BiomeModernMountain.SpawnProfile.GROVE);
    public static final Biome SNOWY_SLOPES = new BiomeModernMountain(
            "snowy_slopes", "Snowy Slopes", -0.3F, 0.9F, 0x829FFF, 0x3F76E4, true,
            BiomeModernMountain.SpawnProfile.SNOWY_SLOPES);
    public static final Biome JAGGED_PEAKS = new BiomeModernMountain(
            "jagged_peaks", "Jagged Peaks", -0.7F, 0.9F, 0x859DFF, 0x3F76E4, true,
            BiomeModernMountain.SpawnProfile.EMPTY);
    public static final Biome FROZEN_PEAKS = new BiomeModernMountain(
            "frozen_peaks", "Frozen Peaks", -0.7F, 0.9F, 0x859DFF, 0x3F76E4, true,
            BiomeModernMountain.SpawnProfile.EMPTY);
    public static final Biome STONY_PEAKS = new BiomeModernMountain(
            "stony_peaks", "Stony Peaks", 1.0F, 0.3F, 0x76A8FF, 0x3F76E4, false,
            BiomeModernMountain.SpawnProfile.EMPTY);
    public static final BiomeModernOcean WARM_OCEAN = new BiomeModernOcean(
            "warm_ocean", "Warm Ocean", BiomeModernOcean.Type.WARM, 0x43D5EE, 0x041F33);
    public static final BiomeModernOcean LUKEWARM_OCEAN = new BiomeModernOcean(
            "lukewarm_ocean", "Lukewarm Ocean", BiomeModernOcean.Type.LUKEWARM,
            0x45ADF2, 0x041633);
    public static final BiomeModernOcean COLD_OCEAN = new BiomeModernOcean(
            "cold_ocean", "Cold Ocean", BiomeModernOcean.Type.COLD, 0x3D57D6, 0x050533);
    public static final BiomeModernOcean FROZEN_OCEAN = new BiomeModernOcean(
            "frozen_ocean", "Frozen Ocean", BiomeModernOcean.Type.FROZEN,
            0x3938C9, 0x050533);
    public static final BiomeModernOcean DEEP_LUKEWARM_OCEAN = new BiomeModernOcean(
            "deep_lukewarm_ocean", "Deep Lukewarm Ocean",
            BiomeModernOcean.Type.DEEP_LUKEWARM, 0x45ADF2, 0x041633);
    public static final BiomeModernOcean DEEP_COLD_OCEAN = new BiomeModernOcean(
            "deep_cold_ocean", "Deep Cold Ocean", BiomeModernOcean.Type.DEEP_COLD,
            0x3D57D6, 0x050533);
    public static final BiomeModernOcean DEEP_FROZEN_OCEAN = new BiomeModernOcean(
            "deep_frozen_ocean", "Deep Frozen Ocean", BiomeModernOcean.Type.DEEP_FROZEN,
            0x3938C9, 0x050533);

    public static final Biome[] MOUNTAIN_BIOMES = {
            MEADOW, GROVE, SNOWY_SLOPES, JAGGED_PEAKS, FROZEN_PEAKS, STONY_PEAKS
    };
    public static final Biome[] OCEAN_BIOMES = {
            WARM_OCEAN, LUKEWARM_OCEAN, COLD_OCEAN, FROZEN_OCEAN,
            DEEP_LUKEWARM_OCEAN, DEEP_COLD_OCEAN, DEEP_FROZEN_OCEAN
    };
    public static final Biome[] MODERN_WATER_BIOMES = {
            CHERRY_GROVE, MANGROVE_SWAMP, PALE_GARDEN, DAPPLED_FOREST,
            MEADOW, GROVE, SNOWY_SLOPES, JAGGED_PEAKS, FROZEN_PEAKS, STONY_PEAKS,
            WARM_OCEAN, LUKEWARM_OCEAN, COLD_OCEAN, FROZEN_OCEAN,
            DEEP_LUKEWARM_OCEAN, DEEP_COLD_OCEAN, DEEP_FROZEN_OCEAN
    };

    public static Biome netherBiome(String path, String name) {
        Biome biome = new BiomeHell(new Biome.BiomeProperties(name).setTemperature(2.0F)
                .setRainfall(0.0F).setRainDisabled());
        return biome.setRegistryName(FarmerFutureDelight.MODID, path);
    }

    private static Biome endBiome(String path, String name) {
        return new BiomeEnd(new Biome.BiomeProperties(name).setRainDisabled())
                .setRegistryName(FarmerFutureDelight.MODID, path);
    }

    @Nullable
    public static Biome paleGardenForGeneration() {
        if (FFDConfig.paleGardenGenerationMode == FFDConfig.FeatureMode.DISABLED) return null;
        if (FFDConfig.paleGardenGenerationMode == FFDConfig.FeatureMode.AUTO) {
            Biome external = ForgeRegistries.BIOMES.getValue(PALE_BLOOM_GARDEN);
            if (external != null && PALE_BLOOM_GARDEN.equals(external.getRegistryName())) return external;
        }
        return PALE_GARDEN;
    }

    public static boolean isPaleGarden(Biome biome) {
        return biome != null && (biome == PALE_GARDEN || PALE_BLOOM_GARDEN.equals(biome.getRegistryName()));
    }

    public static Biome forModernBiome(FFDModernBiomeResolver.ModernBiome biome) {
        switch (biome) {
            case BAMBOO_JUNGLE:
                return FFDConfig.isCategoryEnabled("village_and_pillage.generation") ? BAMBOO_JUNGLE : Biomes.JUNGLE;
            case CHERRY_GROVE:
                return FFDConfig.isCategoryEnabled("trails_and_tales.generation") ? CHERRY_GROVE : Biomes.FOREST;
            case PALE_GARDEN: {
                Biome paleGarden = paleGardenForGeneration();
                return paleGarden == null ? Biomes.ROOFED_FOREST : paleGarden;
            }
            case DAPPLED_FOREST:
                return FFDConfig.isContentEnabled("dappled_forest") ? DAPPLED_FOREST : Biomes.FOREST;
            case MANGROVE_SWAMP:
                return FFDConfig.isCategoryEnabled("wild_update.generation") ? MANGROVE_SWAMP : Biomes.SWAMPLAND;
            case WARM_OCEAN:
                return WARM_OCEAN;
            case LUKEWARM_OCEAN:
                return LUKEWARM_OCEAN;
            case COLD_OCEAN:
                return COLD_OCEAN;
            case FROZEN_OCEAN:
                return FROZEN_OCEAN;
            case DEEP_LUKEWARM_OCEAN:
                return DEEP_LUKEWARM_OCEAN;
            case DEEP_COLD_OCEAN:
                return DEEP_COLD_OCEAN;
            case DEEP_FROZEN_OCEAN:
                return DEEP_FROZEN_OCEAN;
            case MEADOW:
                return MEADOW;
            case GROVE:
                return GROVE;
            case SNOWY_SLOPES:
                return SNOWY_SLOPES;
            case JAGGED_PEAKS:
                return JAGGED_PEAKS;
            case FROZEN_PEAKS:
                return FROZEN_PEAKS;
            case STONY_PEAKS:
                return STONY_PEAKS;
            default:
                return null;
        }
    }

    public static Biome forModernMountainBiome(FFDModernBiomeResolver.ModernBiome biome) {
        Biome resolved = forModernBiome(biome);
        return resolved instanceof BiomeModernMountain ? resolved : null;
    }

    public static Biome forVerticalBiome(FFDVerticalBiome biome) {
        if (biome == FFDVerticalBiome.MEADOW) {
            return MEADOW;
        }
        if (biome == FFDVerticalBiome.GROVE) {
            return GROVE;
        }
        if (biome == FFDVerticalBiome.SNOWY_SLOPES) {
            return SNOWY_SLOPES;
        }
        if (biome == FFDVerticalBiome.JAGGED_PEAKS) {
            return JAGGED_PEAKS;
        }
        if (biome == FFDVerticalBiome.FROZEN_PEAKS) {
            return FROZEN_PEAKS;
        }
        return biome == FFDVerticalBiome.STONY_PEAKS ? STONY_PEAKS : null;
    }

    private FFDBiomes() {
    }
}
