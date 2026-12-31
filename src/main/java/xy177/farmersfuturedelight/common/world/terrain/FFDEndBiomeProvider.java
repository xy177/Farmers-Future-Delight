package xy177.farmersfuturedelight.common.world.terrain;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import javax.annotation.Nullable;

import net.minecraft.init.Biomes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderEnd;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.biome.BiomeProviderSingle;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;

public final class FFDEndBiomeProvider extends BiomeProvider {
    private final FFDEndIslandDensity islands;

    public FFDEndBiomeProvider(long seed) {
        islands = new FFDEndIslandDensity(seed);
    }

    public static boolean isVanillaEnd(World world) {
        if (world.provider.getClass() != WorldProviderEnd.class) return false;
        BiomeProvider provider = world.getBiomeProvider();
        return provider.getClass() == BiomeProviderSingle.class && provider.getFixedBiome() == Biomes.SKY;
    }

    public static Biome resolve(World world, BlockPos pos, Biome surface) {
        if (surface != Biomes.SKY || !isVanillaEnd(world)) return surface;
        ResourceLocation override = FFDVerticalBiomeManager.getOverride(world, pos);
        if (override != null && ForgeRegistries.BIOMES.containsKey(override)) {
            return ForgeRegistries.BIOMES.getValue(override);
        }
        return FFDVerticalBiomeManager.naturalEndBiome(world, pos.getX() >> 4, pos.getZ() >> 4);
    }

    public Biome atChunk(int x, int z) {
        if ((long) x * x + (long) z * z <= 4096L) return Biomes.SKY;
        double erosion = islands.sample((x << 4) + 8, 0, (z << 4) + 8);
        if (erosion > 0.25D) return FFDBiomes.END_HIGHLANDS;
        if (erosion >= -0.0625D) return FFDBiomes.END_MIDLANDS;
        if (erosion < -0.21875D) return FFDBiomes.SMALL_END_ISLANDS;
        return FFDBiomes.END_BARRENS;
    }

    @Override
    public List<Biome> getBiomesToSpawnIn() {
        return Collections.singletonList(Biomes.SKY);
    }

    @Override
    public Biome[] getBiomesForGeneration(@Nullable Biome[] result, int x, int z, int width, int depth) {
        return fill(result, x, z, width, depth, 2);
    }

    @Override
    public Biome[] getBiomes(@Nullable Biome[] result, int x, int z, int width, int depth, boolean cache) {
        return fill(result, x, z, width, depth, 4);
    }

    private Biome[] fill(@Nullable Biome[] result, int x, int z, int width, int depth, int shift) {
        if (result == null || result.length < width * depth) result = new Biome[width * depth];
        int size = 1 << shift;
        for (int dz = 0; dz < depth; ) {
            int endZ = Math.min(depth, dz + size - ((z + dz) & (size - 1)));
            for (int dx = 0; dx < width; ) {
                int endX = Math.min(width, dx + size - ((x + dx) & (size - 1)));
                Biome biome = atChunk((x + dx) >> shift, (z + dz) >> shift);
                for (int row = dz; row < endZ; row++) {
                    Arrays.fill(result, row * width + dx, row * width + endX, biome);
                }
                dx = endX;
            }
            dz = endZ;
        }
        return result;
    }

    @Override
    public boolean areBiomesViable(int x, int z, int radius, List<Biome> allowed) {
        for (int cz = (z - radius) >> 4; cz <= (z + radius) >> 4; cz++) {
            for (int cx = (x - radius) >> 4; cx <= (x + radius) >> 4; cx++) {
                if (!allowed.contains(atChunk(cx, cz))) return false;
            }
        }
        return true;
    }

    @Nullable
    @Override
    public BlockPos findBiomePosition(int x, int z, int range, List<Biome> allowed, Random random) {
        int minX = (x - range) >> 2;
        int minZ = (z - range) >> 2;
        int width = ((x + range) >> 2) - minX + 1;
        int depth = ((z + range) >> 2) - minZ + 1;
        Biome[] samples = getBiomesForGeneration(null, minX, minZ, width, depth);
        BlockPos found = null;
        int count = 0;
        for (int i = 0; i < samples.length; i++) {
            if (allowed.contains(samples[i]) && random.nextInt(++count) == 0) {
                found = new BlockPos((minX + i % width) << 2, 0, (minZ + i / width) << 2);
            }
        }
        return found;
    }
}
