package xy177.farmersfuturedelight.common.world.biome;

import java.util.Random;

import net.minecraft.init.Biomes;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.NoiseGeneratorPerlin;
import net.minecraft.world.gen.layer.GenLayer;
import net.minecraft.world.gen.layer.IntCache;
import net.minecraftforge.common.BiomeDictionary;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;

public final class GenLayerCherryGrove extends GenLayer {
    private final NoiseGeneratorPerlin patchNoise;
    private final int blockScale;

    public GenLayerCherryGrove(long seed, GenLayer parent, int blockScale) {
        super(4093L);
        this.parent = parent;
        this.blockScale = blockScale;
        this.patchNoise = new NoiseGeneratorPerlin(new Random(seed ^ 0x73EB1EDD43E62BD5L), 1);
    }

    @Override
    public int[] getInts(int x, int z, int width, int height) {
        int[] original = parent.getInts(x, z, width, height);
        int[] result = IntCache.getIntCache(width * height);
        int cherryId = Biome.getIdForBiome(FFDBiomes.CHERRY_GROVE);
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                int index = column + row * width;
                int id = original[index];
                Biome biome = Biome.getBiome(id);
                if (cherryId >= 0 && isTemperateHighland(biome)
                        && patchNoise.getValue((x + column) * blockScale / 96.0D,
                                (z + row) * blockScale / 96.0D) > 0.59D) {
                    result[index] = cherryId;
                } else {
                    result[index] = id;
                }
            }
        }
        return result;
    }

    private static boolean isTemperateHighland(Biome biome) {
        return biome != null && biome != FFDBiomes.CHERRY_GROVE
                && biome.getDefaultTemperature() >= 0.2F && biome.getDefaultTemperature() <= 0.8F
                && !BiomeDictionary.hasType(biome, BiomeDictionary.Type.SNOWY)
                && (biome == Biomes.FOREST_HILLS || biome == Biomes.BIRCH_FOREST_HILLS
                        || BiomeDictionary.hasType(biome, BiomeDictionary.Type.MOUNTAIN)
                        || BiomeDictionary.hasType(biome, BiomeDictionary.Type.HILLS));
    }
}
