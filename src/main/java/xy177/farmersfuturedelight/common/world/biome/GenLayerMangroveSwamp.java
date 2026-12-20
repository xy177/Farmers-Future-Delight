package xy177.farmersfuturedelight.common.world.biome;

import java.util.Random;

import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.NoiseGeneratorPerlin;
import net.minecraft.world.gen.layer.GenLayer;
import net.minecraft.world.gen.layer.IntCache;
import net.minecraft.init.Biomes;
import net.minecraftforge.common.BiomeDictionary;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;

public final class GenLayerMangroveSwamp extends GenLayer {
    private final NoiseGeneratorPerlin patchNoise;
    private final int blockScale;
    private final GenLayer landBeforeRivers;

    public GenLayerMangroveSwamp(long seed, GenLayer parent, int blockScale, GenLayer landBeforeRivers) {
        super(4094L);
        this.parent = parent;
        this.blockScale = blockScale;
        this.landBeforeRivers = landBeforeRivers;
        patchNoise = new NoiseGeneratorPerlin(new Random(seed ^ 0x226DBDAC3D625ABDL), 1);
    }

    @Override
    public int[] getInts(int x, int z, int width, int height) {
        int[] original = parent.getInts(x, z, width, height);
        int mangroveId = Biome.getIdForBiome(FFDBiomes.MANGROVE_SWAMP);
        if (mangroveId < 0) {
            return original;
        }
        int[] result = IntCache.getIntCache(width * height);
        int riverId = Biome.getIdForBiome(Biomes.RIVER);
        int[] land = null;
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                int index = row * width + column;
                int id = original[index];
                Biome biome;
                if (id == riverId && landBeforeRivers != null) {
                    if (land == null) {
                        land = landBeforeRivers.getInts(x, z, width, height);
                    }
                    biome = Biome.getBiome(land[index]);
                } else {
                    biome = Biome.getBiome(id);
                }
                result[index] = biome != null && biome.getDefaultTemperature() >= 0.8F
                        && BiomeDictionary.hasType(biome, BiomeDictionary.Type.SWAMP)
                        && patchNoise.getValue((x + column) * blockScale / 120.0D,
                                (z + row) * blockScale / 120.0D) > 0.2D ? mangroveId : id;
            }
        }
        return result;
    }
}
