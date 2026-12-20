package xy177.farmersfuturedelight.common.world.biome;

import java.util.Random;

import net.minecraft.init.Biomes;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.NoiseGeneratorPerlin;
import net.minecraft.world.gen.layer.GenLayer;
import net.minecraft.world.gen.layer.IntCache;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;

public final class GenLayerDappledForest extends GenLayer {
    private final NoiseGeneratorPerlin patchNoise;
    private final int blockScale;

    public GenLayerDappledForest(long seed, GenLayer parent, int blockScale) {
        super(4117L);
        this.parent = parent;
        this.blockScale = blockScale;
        patchNoise = new NoiseGeneratorPerlin(new Random(seed ^ 0xDC3EB42436D8221FL), 1);
    }

    @Override
    public int[] getInts(int x, int z, int width, int height) {
        int[] original = parent.getInts(x, z, width, height);
        int[] result = IntCache.getIntCache(width * height);
        int forest = Biome.getIdForBiome(FFDBiomes.DAPPLED_FOREST);
        int birch = Biome.getIdForBiome(Biomes.BIRCH_FOREST);
        int birchHills = Biome.getIdForBiome(Biomes.BIRCH_FOREST_HILLS);
        int taiga = Biome.getIdForBiome(Biomes.TAIGA);
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                int index = column + row * width;
                int current = original[index];
                boolean candidate = current == birch || current == birchHills || current == taiga;
                result[index] = forest >= 0 && candidate && patchNoise.getValue(
                        (x + column) * blockScale / 125.0D, (z + row) * blockScale / 125.0D) > 0.62D
                        ? forest : current;
            }
        }
        return result;
    }
}
