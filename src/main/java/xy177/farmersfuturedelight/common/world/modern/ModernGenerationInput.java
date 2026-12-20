package xy177.farmersfuturedelight.common.world.modern;

import java.util.Arrays;
import net.minecraft.world.biome.Biome;
import xy177.farmersfuturedelight.common.worldgen.FFDStructureBeard;

public final class ModernGenerationInput {
    public final int chunkX;
    public final int chunkZ;
    private final Biome[] biomes;
    private final int radius;
    private final int width;
    private final Biome uniformBiome;
    final FFDStructureBeard structureTerrain;
    final boolean mapFeaturesEnabled;

    ModernGenerationInput(int chunkX, int chunkZ, Biome biome, FFDStructureBeard structureTerrain) {
        this(chunkX, chunkZ, biome, structureTerrain, true);
    }

    ModernGenerationInput(int chunkX, int chunkZ, Biome biome, FFDStructureBeard structureTerrain,
                          boolean mapFeaturesEnabled) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.uniformBiome = java.util.Objects.requireNonNull(biome);
        this.structureTerrain = structureTerrain;
        this.mapFeaturesEnabled = mapFeaturesEnabled;
        biomes = null;
        radius = 0;
        width = 16;
    }

    public ModernGenerationInput(int chunkX, int chunkZ, Biome[] biomes) {
        this(chunkX, chunkZ, 0, biomes);
    }

    public ModernGenerationInput(int chunkX, int chunkZ, int radius, Biome[] biomes) {
        this(chunkX, chunkZ, radius, biomes, true);
    }

    public ModernGenerationInput(int chunkX, int chunkZ, int radius, Biome[] biomes, boolean mapFeaturesEnabled) {
        if (radius < 0 || radius > 8) throw new IllegalArgumentException("Modern biome radius must be in 0..8");
        this.radius = radius;
        width = (radius * 2 + 1) * 16;
        if (biomes.length != width * width) throw new IllegalArgumentException("Modern biome snapshot size mismatch");
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.biomes = biomes.clone();
        uniformBiome = null;
        structureTerrain = FFDStructureBeard.EMPTY;
        this.mapFeaturesEnabled = mapFeaturesEnabled;
    }

    public Biome[] biomes() {
        Biome[] result = new Biome[256];
        if (uniformBiome != null) {
            Arrays.fill(result, uniformBiome);
            return result;
        }
        for (int localZ = 0; localZ < 16; localZ++) {
            System.arraycopy(biomes, (localZ + radius * 16) * width + radius * 16, result, localZ * 16, 16);
        }
        return result;
    }

    boolean matchesPreview(ModernGenerationInput other) {
        return chunkX == other.chunkX && chunkZ == other.chunkZ && mapFeaturesEnabled == other.mapFeaturesEnabled
                && structureTerrain == other.structureTerrain && radius == other.radius
                && uniformBiome == other.uniformBiome && Arrays.equals(biomes, other.biomes);
    }

    public Biome biomeAt(int blockX, int blockZ) {
        if (uniformBiome != null) return uniformBiome;
        int localX = blockX - ((chunkX - radius) << 4);
        int localZ = blockZ - ((chunkZ - radius) << 4);
        if (localX < 0 || localX >= width || localZ < 0 || localZ >= width) {
            throw new IllegalArgumentException("Biome query outside modern input snapshot: " + blockX + "," + blockZ);
        }
        return biomes[localZ * width + localX];
    }
}
