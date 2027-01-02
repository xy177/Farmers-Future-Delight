package xy177.farmersfuturedelight.common.world.biome;

import net.minecraft.entity.passive.EntityRabbit;
import net.minecraft.init.Biomes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.biome.EndBiomes;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.common.world.deep.DeepCaves;
import xy177.farmersfuturedelight.common.world.terrain.FFDEndBiomeProvider;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class FFDBiomeCompatibility {
    private FFDBiomeCompatibility() {
    }

    public static FFDVerticalBiome getEffectiveVerticalBiome(World world, BlockPos pos, Biome surface) {
        FFDVerticalBiome biome = FFDVerticalBiomeManager.getBiome(world, pos);
        return FFDVerticalBiome.adaptSurface(biome, surface, pos);
    }

    public static Biome getBiomeForSurfaceVariant(World world, BlockPos pos, Biome surface) {
        FFDVerticalBiome vertical = getEffectiveVerticalBiome(world, pos, surface);
        if (vertical == FFDVerticalBiome.NONE) return surface;
        Biome mountain = FFDBiomes.forVerticalBiome(vertical);
        return mountain == null ? Biomes.PLAINS : mountain;
    }

    public static boolean isSnowyFoxOrRabbitBiome(Biome biome) {
        return biome == Biomes.ICE_PLAINS || biome == Biomes.ICE_MOUNTAINS || biome == Biomes.MUTATED_ICE_FLATS
                || biome == Biomes.COLD_TAIGA || biome == Biomes.COLD_TAIGA_HILLS || biome == Biomes.MUTATED_TAIGA_COLD
                || biome == Biomes.FROZEN_OCEAN || biome == Biomes.FROZEN_RIVER || biome == Biomes.COLD_BEACH
                || biome == FFDBiomes.FROZEN_OCEAN || biome == FFDBiomes.GROVE || biome == FFDBiomes.SNOWY_SLOPES
                || biome == FFDBiomes.JAGGED_PEAKS || biome == FFDBiomes.FROZEN_PEAKS;
    }

    public static Object rabbitVariantBiome(Object biome, Object rabbit) {
        if (rabbit.getClass() != EntityRabbit.class) return biome;
        EntityRabbit entity = (EntityRabbit) rabbit;
        return getBiomeForSurfaceVariant(entity.world, new BlockPos(entity), (Biome) biome);
    }

    public static boolean isSnowyRabbitBiome(Object biome, Object rabbit) {
        Biome rabbitBiome = (Biome) biome;
        ResourceLocation id = rabbitBiome.getRegistryName();
        if (rabbit.getClass() == EntityRabbit.class && id != null
                && ("minecraft".equals(id.getResourceDomain())
                || FarmerFutureDelight.MODID.equals(id.getResourceDomain()))) {
            return isSnowyFoxOrRabbitBiome(rabbitBiome);
        }
        return rabbitBiome.isSnowyBiome();
    }

    public static boolean isKnown(ResourceLocation biomeId) {
        return ForgeRegistries.BIOMES.containsKey(biomeId)
                || EndBiomes.getBiome(biomeId) != null
                || FFDVerticalBiome.byRegistryName(biomeId) != FFDVerticalBiome.NONE
                || "minecraft".equals(biomeId.getResourceDomain())
                && (verticalBiome(biomeId.getResourcePath()) != FFDVerticalBiome.NONE
                        || "cherry_grove".equals(biomeId.getResourcePath())
                        || "mangrove_swamp".equals(biomeId.getResourcePath())
                        || "pale_garden".equals(biomeId.getResourcePath())
                        || "dappled_forest".equals(biomeId.getResourcePath()));
    }

    public static boolean matches(World world, BlockPos position, ResourceLocation biomeId) {
        ResourceLocation override = FFDVerticalBiomeManager.getOverride(world, position);
        if (override != null) {
            if (biomeId.equals(Biomes.SKY.getRegistryName())) {
                return EndBiomes.asLegacyBiome(ForgeRegistries.BIOMES.getValue(override)) == Biomes.SKY;
            }
            Biome end = EndBiomes.getBiome(biomeId);
            return biomeId.equals(override) || end != null && override.equals(end.getRegistryName());
        }
        boolean hasVerticalCaves = FFDHeightHooks.isExtended(world) || DeepCaves.isDeepCaves(world);
        if (hasVerticalCaves
                && FFDVerticalBiome.byRegistryName(biomeId) != FFDVerticalBiome.NONE) {
            FFDVerticalBiome vertical = FFDVerticalBiomeManager.getBiome(world, position);
            if (biomeId.equals(vertical.registryName())) {
                return true;
            }
        }
        Biome actual = world.getBiome(position);
        if (actual == Biomes.SKY && !biomeId.equals(Biomes.SKY.getRegistryName())) {
            actual = FFDEndBiomeProvider.resolve(world, position, actual);
        }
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

    public static boolean matchesLegacyBiome(ResourceLocation expected, Biome actual) {
        if (!"minecraft".equals(expected.getResourceDomain())) {
            return false;
        }
        switch (expected.getResourcePath()) {
            case "sky":
                return EndBiomes.asLegacyBiome(actual) == Biomes.SKY;
            case "jungle":
                return actual == Biomes.JUNGLE || actual == Biomes.MUTATED_JUNGLE;
            case "sparse_jungle":
                return actual == Biomes.JUNGLE_EDGE || actual == Biomes.MUTATED_JUNGLE_EDGE;
            case "bamboo_jungle":
                return actual == FFDBiomes.BAMBOO_JUNGLE;
            case "cherry_grove":
                return actual == FFDBiomes.CHERRY_GROVE;
            case "pale_garden":
                return FFDBiomes.isPaleGarden(actual);
            case "dappled_forest":
                return actual == FFDBiomes.DAPPLED_FOREST;
            case "mangrove_swamp":
                return actual == FFDBiomes.MANGROVE_SWAMP;
            default:
                return actual == EndBiomes.getBiome(expected);
        }
    }

    public static FFDVerticalBiome verticalBiome(String path) {
        return FFDVerticalBiome.byRegistryName(
                new ResourceLocation("farmers_future_delight", path));
    }
}
