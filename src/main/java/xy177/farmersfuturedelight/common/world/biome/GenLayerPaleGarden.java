package xy177.farmersfuturedelight.common.world.biome;

import java.util.Random;

import net.minecraft.init.Biomes;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.NoiseGeneratorPerlin;
import net.minecraft.world.gen.layer.GenLayer;
import net.minecraft.world.gen.layer.IntCache;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;

public final class GenLayerPaleGarden extends GenLayer {
    private final NoiseGeneratorPerlin patchNoise;
    private final int blockScale;

    public GenLayerPaleGarden(long seed, GenLayer parent, int blockScale) {
        super(4097L);
        this.parent = parent;
        this.blockScale = blockScale;
        patchNoise = new NoiseGeneratorPerlin(new Random(seed ^ 0x520D9C9432B5EF25L), 1);
    }

    @Override
    public int[] getInts(int x, int z, int width, int height) {
        int[] original = parent.getInts(x, z, width, height);
        int[] result = IntCache.getIntCache(width * height);
        int pale = Biome.getIdForBiome(FFDBiomes.PALE_GARDEN);
        int dark = Biome.getIdForBiome(Biomes.ROOFED_FOREST);
        int darkHills = Biome.getIdForBiome(Biomes.MUTATED_ROOFED_FOREST);
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                int index = column + row * width;
                int current = original[index];
                boolean darkForest = current == dark || current == darkHills;
                result[index] = pale >= 0 && darkForest && patchNoise.getValue(
                        (x + column) * blockScale / 105.0D, (z + row) * blockScale / 105.0D) > 0.55D
                        ? pale : current;
            }
        }
        return result;
    }
}
