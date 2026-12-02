package xy177.farmersfuturedelight.common.world.biome;

import net.minecraft.init.Biomes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.common.world.deep.DeepCaves;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class FFDBiomeCompatibility {
    private FFDBiomeCompatibility() {
    }

    public static boolean isKnown(ResourceLocation biomeId) {
        return ForgeRegistries.BIOMES.containsKey(biomeId)
                || FFDVerticalBiome.byRegistryName(biomeId) != FFDVerticalBiome.NONE
                || "minecraft".equals(biomeId.getResourceDomain())
                && (verticalBiome(biomeId.getResourcePath()) != FFDVerticalBiome.NONE
                        || "cherry_grove".equals(biomeId.getResourcePath())
                        || "mangrove_swamp".equals(biomeId.getResourcePath()));
    }

    public static boolean matches(World world, BlockPos position, ResourceLocation biomeId) {
        boolean hasVerticalCaves = FFDHeightHooks.isExtended(world) || DeepCaves.isDeepCaves(world);
        if (hasVerticalCaves
                && FFDVerticalBiome.byRegistryName(biomeId) != FFDVerticalBiome.NONE) {
            FFDVerticalBiome vertical = FFDVerticalBiomeManager.getBiome(world, position);
            if (biomeId.equals(vertical.registryName())) {
                return true;
            }
        }
        Biome actual = world.getBiome(position);
        ResourceLocation actualId = Biome.REGISTRY.getNameForObject(actual);
        if (biomeId.equals(actualId) || matchesLegacyBiome(biomeId, actual)) {
            return true;
        }
        if (!"minecraft".equals(biomeId.getResourceDomain())
                || !hasVerticalCaves) {
            return false;
        }
        FFDVerticalBiome vertical = FFDVerticalBiomeManager.getBiome(world, position);
        if (vertical.isMountain()) {
            vertical = FFDVerticalBiome.adaptSurface(vertical, actual, position);
        }
        return vertical != FFDVerticalBiome.NONE
                && "farmers_future_delight".equals(vertical.registryName().getResourceDomain())
                && biomeId.getResourcePath().equals(vertical.registryPath());
    }

    private static boolean matchesLegacyBiome(ResourceLocation expected, Biome actual) {
        if (!"minecraft".equals(expected.getResourceDomain())) {
            return false;
        }
        switch (expected.getResourcePath()) {
            case "jungle":
                return actual == Biomes.JUNGLE || actual == Biomes.MUTATED_JUNGLE;
            case "sparse_jungle":
                return actual == Biomes.JUNGLE_EDGE || actual == Biomes.MUTATED_JUNGLE_EDGE;
            case "bamboo_jungle":
                return actual == FFDBiomes.BAMBOO_JUNGLE;
            case "cherry_grove":
                return actual == FFDBiomes.CHERRY_GROVE;
            case "mangrove_swamp":
                return actual == FFDBiomes.MANGROVE_SWAMP;
            default:
                return false;
        }
    }

    private static FFDVerticalBiome verticalBiome(String path) {
        return FFDVerticalBiome.byRegistryName(
                new ResourceLocation("farmers_future_delight", path));
    }
}
