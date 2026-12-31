package xy177.farmersfuturedelight.api.biome;

import javax.annotation.Nullable;

import com.google.common.collect.ImmutableBiMap;
import net.minecraft.init.Biomes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.common.world.terrain.FFDEndBiomeProvider;

public final class EndBiomes {
    public static final ResourceLocation THE_END = new ResourceLocation("minecraft:the_end");
    public static final ResourceLocation END_HIGHLANDS = new ResourceLocation("minecraft:end_highlands");
    public static final ResourceLocation END_MIDLANDS = new ResourceLocation("minecraft:end_midlands");
    public static final ResourceLocation SMALL_END_ISLANDS = new ResourceLocation("minecraft:small_end_islands");
    public static final ResourceLocation END_BARRENS = new ResourceLocation("minecraft:end_barrens");

    private EndBiomes() {
    }

    private static final class Entries {
        static final ImmutableBiMap<ResourceLocation, Biome> BIOMES = ImmutableBiMap.of(
                THE_END, Biomes.SKY, END_HIGHLANDS, FFDBiomes.END_HIGHLANDS,
                END_MIDLANDS, FFDBiomes.END_MIDLANDS, SMALL_END_ISLANDS, FFDBiomes.SMALL_END_ISLANDS,
                END_BARRENS, FFDBiomes.END_BARRENS);
    }

    public static ResourceLocation getBiomeId(World world, BlockPos pos) {
        Biome biome = FFDEndBiomeProvider.resolve(world, pos, world.getBiome(pos));
        return Entries.BIOMES.inverse().getOrDefault(biome, biome.getRegistryName());
    }

    public static Biome asLegacyBiome(Biome biome) {
        return Entries.BIOMES.containsValue(biome) ? Biomes.SKY : biome;
    }

    @Nullable
    public static Biome getBiome(ResourceLocation id) {
        return Entries.BIOMES.get(id);
    }
}
