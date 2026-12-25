package xy177.farmersfuturedelight.common.world.modern;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeProvider;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeResolver;
import xy177.farmersfuturedelight.common.world.terrain.FFDBiomeTerrainBridge;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernSurfaceRules;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.worldgen.FFDStructureBeard;
import xy177.farmersfuturedelight.common.worldgen.WorldGenModernOres;

import java.util.Arrays;
import java.util.Objects;

public final class ModernGenerationInput {
    public final int chunkX;
    public final int chunkZ;
    private final Biome[] biomes;
    private final int radius;
    private final int width;
    private final Biome uniformBiome;
    final FFDModernSurfaceRules.SurfaceInput surface;
    final WorldGenModernOres.SurfacePlan surfaceOres;
    final int seaLevel;
    final FFDStructureBeard structureTerrain;
    final boolean mapFeaturesEnabled;

    ModernGenerationInput(int chunkX, int chunkZ, Biome biome, FFDStructureBeard structureTerrain) {
        this(chunkX, chunkZ, biome, structureTerrain, true);
    }

    ModernGenerationInput(int chunkX, int chunkZ, Biome biome, FFDStructureBeard structureTerrain,
                          boolean mapFeaturesEnabled) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.uniformBiome = Objects.requireNonNull(biome);
        this.structureTerrain = structureTerrain;
        this.mapFeaturesEnabled = mapFeaturesEnabled;
        biomes = null;
        surface = null;
        surfaceOres = null;
        seaLevel = FFDModernWorldgenData.SEA_LEVEL;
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
        this(chunkX, chunkZ, radius, mapFeaturesEnabled, biomes.clone(), null, null, FFDModernWorldgenData.SEA_LEVEL);
    }

    public static ModernGenerationInput capture(int chunkX, int chunkZ, int radius, BiomeProvider provider,
                                                boolean mapFeaturesEnabled) {
        return capture(chunkX, chunkZ, radius, provider, mapFeaturesEnabled, FFDModernWorldgenData.SEA_LEVEL);
    }

    static ModernGenerationInput capture(int chunkX, int chunkZ, int radius, BiomeProvider provider,
                                         boolean mapFeaturesEnabled, int seaLevel) {
        return capture(chunkX, chunkZ, radius, provider, mapFeaturesEnabled, seaLevel, null);
    }

    static ModernGenerationInput capture(int chunkX, int chunkZ, int radius, BiomeProvider provider,
                                         boolean mapFeaturesEnabled, int seaLevel, ModernGenerationInput center) {
        if (radius < 0 || radius > 8) throw new IllegalArgumentException("Modern biome radius must be in 0..8");
        if (center != null) {
            if (center.chunkX != chunkX || center.chunkZ != chunkZ || center.surface != null
                    || center.uniformBiome != null || center.seaLevel != seaLevel
                    || center.mapFeaturesEnabled != mapFeaturesEnabled) {
                throw new IllegalArgumentException("Foreign climate tile");
            }
            if (center.radius == radius) return center;
            if (center.radius != 0) throw new IllegalArgumentException("Unexpected climate extent");
        }
        int width = (radius * 2 + 1) * 16;
        Biome[] snapshot = new Biome[width * width];
        for (int offsetZ = -radius; offsetZ <= radius; offsetZ++) {
            for (int offsetX = -radius; offsetX <= radius; offsetX++) {
                int x = chunkX + offsetX;
                int z = chunkZ + offsetZ;
                int offset = ((offsetZ + radius) * width + offsetX + radius) * 16;
                if (center != null && offsetZ == 0 && offsetX == 0) {
                    for (int row = 0; row < 16; row++) {
                        System.arraycopy(center.biomes, row * 16, snapshot, offset + row * width, 16);
                    }
                } else copyTile(provider, x, z, snapshot, offset, width);
            }
        }
        return new ModernGenerationInput(chunkX, chunkZ, radius, mapFeaturesEnabled, snapshot, null, null, seaLevel);
    }

    static ModernGenerationInput captureExtended(int chunkX, int chunkZ, BiomeProvider provider, boolean mapFeatures,
                                                  FFDBiomeTerrainBridge climate, int seaLevel,
                                                  FFDModernSurfaceRules rules, WorldGenModernOres ores) {
        Biome[] tile = new Biome[256];
        copyTile(provider, chunkX, chunkZ, tile, 0, 16);
        FFDModernSurfaceRules.SurfaceInput surface = rules.captureSurface(climate, chunkX, chunkZ);
        WorldGenModernOres.SurfacePlan plan = ores.captureSurface(chunkX, chunkZ,
                (x, z) -> provider.getBiome(new BlockPos(x, 0, z)));
        return new ModernGenerationInput(chunkX, chunkZ, 0, mapFeatures, tile, surface, plan, seaLevel);
    }

    private static void copyTile(BiomeProvider provider, int x, int z, Biome[] snapshot, int offset, int width) {
        if (provider instanceof FFDModernBiomeProvider) {
            ((FFDModernBiomeProvider) provider).copyChunkBiomes(x, z, snapshot, offset, width);
        } else {
            Biome[] tile = provider.getBiomes(null, x << 4, z << 4, 16, 16);
            for (int localZ = 0; localZ < 16; localZ++) {
                System.arraycopy(tile, localZ * 16, snapshot, offset + localZ * width, 16);
            }
        }
    }

    ModernGenerationInput(int chunkX, int chunkZ, int radius, boolean mapFeaturesEnabled, Biome[] biomes,
                          FFDModernSurfaceRules.SurfaceInput surface, WorldGenModernOres.SurfacePlan surfaceOres,
                          int seaLevel) {
        if (radius < 0 || radius > 8) throw new IllegalArgumentException("Modern biome radius must be in 0..8");
        this.radius = radius;
        width = (radius * 2 + 1) * 16;
        if (biomes.length != width * width) throw new IllegalArgumentException("Modern biome snapshot size mismatch");
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.biomes = biomes;
        this.surface = surface;
        this.surfaceOres = surfaceOres;
        this.seaLevel = seaLevel;
        uniformBiome = null;
        structureTerrain = FFDStructureBeard.EMPTY;
        this.mapFeaturesEnabled = mapFeaturesEnabled;
    }

    int capturedRadius() { return radius; }

    FFDModernBiomeResolver.Sample surfaceSample(FFDBiomeTerrainBridge fallback, int x, int z) {
        if (surface == null) return fallback.sample(x, z);
        if ((x >> 4) != chunkX || (z >> 4) != chunkZ) throw new IndexOutOfBoundsException("Outside captured surface");
        return surface.sample(x & 15, z & 15);
    }

    public Biome[] biomes() {
        Biome[] result = new Biome[256];
        copyBiomes(result);
        return result;
    }

    void copyBiomes(Biome[] result) {
        if (uniformBiome != null) {
            Arrays.fill(result, uniformBiome);
            return;
        }
        for (int localZ = 0; localZ < 16; localZ++) {
            System.arraycopy(biomes, (localZ + radius * 16) * width + radius * 16, result, localZ * 16, 16);
        }
    }

    boolean matchesPreview(ModernGenerationInput other) {
        return chunkX == other.chunkX && chunkZ == other.chunkZ && mapFeaturesEnabled == other.mapFeaturesEnabled
                && structureTerrain == other.structureTerrain && radius == other.radius
                && uniformBiome == other.uniformBiome && seaLevel == other.seaLevel
                && surfaceOres == other.surfaceOres && surface == other.surface && Arrays.equals(biomes, other.biomes);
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
