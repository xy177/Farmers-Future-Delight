package xy177.farmersfuturedelight.common.world.biome;

import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.gen.layer.IntCache;
import net.minecraft.world.storage.MapData;
import net.minecraft.world.storage.WorldInfo;
import xy177.farmersfuturedelight.api.IntIntFunction;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationScheduler;
import xy177.farmersfuturedelight.common.world.modern.ModernMapPreview;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationSettings;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Random;

public final class FFDModernBiomeProvider extends BiomeProvider {
    private static final int MAX_CHUNK_CACHE = 1024;

    private final BiomeProvider legacyProvider;
    private final FFDBiomeCandidateSelector candidateSelector;
    private final FFDModernWorldgenData worldgenData;
    private final FFDModernBiomeResolver resolver;
    private final TileCache chunkCache = new TileCache();
    private final ModernMapPreview mapPreview = new ModernMapPreview();

    public FFDModernBiomeProvider(World world) {
        this(new WorldInfo(world.getWorldInfo()), world.getSeed());
    }

    private FFDModernBiomeProvider(WorldInfo info, long seed) {
        this(new BiomeProvider(info), seed, info.getGeneratorOptions());
    }

    private FFDModernBiomeProvider(BiomeProvider columns, long seed, String options) {
        legacyProvider = columns;
        worldgenData = new FFDModernWorldgenData(seed);
        resolver = new FFDModernBiomeResolver(worldgenData, seed, ModernGenerationSettings.read(options) != null);
        candidateSelector = new FFDBiomeCandidateSelector(seed);
    }

    public static FFDModernBiomeProvider snapshot(World world) {
        return new FFDModernBiomeProvider(new WorldInfo(world.getWorldInfo()), world.getSeed());
    }

    public static FFDModernBiomeProvider snapshot(long seed, String options, BiomeProvider columns) {
        return new FFDModernBiomeProvider(columns, seed, options);
    }

    public FFDModernWorldgenData worldgenData() {
        return worldgenData;
    }

    public FFDModernBiomeResolver resolver() {
        return resolver;
    }

    public IntIntFunction<Biome> frozenSurface() {
        long seed = worldgenData.worldSeed();
        FFDModernBiomeResolver climate = new FFDModernBiomeResolver(
                new FFDModernWorldgenData(seed), seed, resolver.hasStableTies());
        Biome fixed = legacyProvider.isFixedBiome() ? legacyProvider.getFixedBiome() : null;
        FFDBiomeCandidateSelector candidates = candidateSelector;
        return (x, z) -> {
            FFDModernBiomeResolver.Sample sample = climate.sampleFuzzy(x, z);
            return climate.resolveLegacy(sample, candidate(sample, fixed, candidates));
        };
    }

    public BiomeProvider legacyProvider() {
        return legacyProvider;
    }

    @Override
    public List<Biome> getBiomesToSpawnIn() {
        return candidateSelector.spawnBiomes();
    }

    @Override
    public Biome getBiome(BlockPos pos) {
        return resolve(pos.getX(), pos.getZ());
    }

    @Override
    public Biome getBiome(BlockPos pos, Biome defaultBiome) {
        Biome biome = resolve(pos.getX(), pos.getZ());
        return biome == null ? defaultBiome : biome;
    }

    @Override
    public float getTemperatureAtHeight(float temperature, int height) {
        return temperature;
    }

    @Override
    public Biome[] getBiomesForGeneration(@Nullable Biome[] oldBiomeList,
                                          int x, int z, int width, int height) {
        IntCache.resetIntCache();
        Biome[] result = oldBiomeList == null || oldBiomeList.length < width * height
                ? new Biome[width * height] : oldBiomeList;
        for (int index = 0; index < width * height; index++) {
            int localX = index % width;
            int localZ = index / width;
            int blockX = (x + localX) << 2;
            int blockZ = (z + localZ) << 2;
            FFDModernBiomeResolver.Sample sample = resolver.sample(blockX, blockZ);
            Biome candidate = fixedCandidate(sample, blockX, blockZ);
            result[index] = resolver.resolveLegacy(sample, candidate);
        }
        return result;
    }

    @Override
    public Biome[] getBiomes(@Nullable Biome[] oldBiomeList, int x, int z,
                             int width, int length) {
        return getBiomes(oldBiomeList, x, z, width, length, true);
    }

    @Override
    public Biome[] getBiomes(@Nullable Biome[] oldBiomeList, int x, int z,
                             int width, int length, boolean cacheFlag) {
        IntCache.resetIntCache();
        Biome[] result = oldBiomeList == null || oldBiomeList.length < width * length
                ? new Biome[width * length] : oldBiomeList;
        boolean tile = cacheFlag && width == 16 && length == 16 && (x & 15) == 0 && (z & 15) == 0;
        long key = FFDModernBiomeResolver.packed(x >> 4, z >> 4);
        if (tile && chunkCache.read(key, result)) return result;

        fill(result, x, z, width, length);
        if (tile) chunkCache.write(key, result);
        return result;
    }

    public void copyChunkBiomes(int chunkX, int chunkZ, Biome[] target, int offset, int stride) {
        IntCache.resetIntCache();
        int x = chunkX << 4;
        int z = chunkZ << 4;
        long key = FFDModernBiomeResolver.packed(x >> 4, z >> 4);
        Biome[] tile = chunkCache.lookup(key);
        if (tile == null) {
            tile = new Biome[256];
            fill(tile, x, z, 16, 16);
            chunkCache.store(key, tile);
        }
        for (int row = 0; row < 16; row++) {
            System.arraycopy(tile, row << 4, target, offset + row * stride, 16);
        }
    }

    private void fill(Biome[] result, int x, int z, int width, int length) {
        FFDModernBiomeResolver.FuzzySampler sampler = width * length >= 64 ? resolver.fuzzySampler() : null;
        for (int index = 0; index < width * length; index++) {
            int localX = index % width;
            int localZ = index / width;
            int blockX = x + localX;
            int blockZ = z + localZ;
            FFDModernBiomeResolver.Sample sample = sampler == null
                ? resolver.sampleFuzzy(blockX, blockZ) : sampler.sampleFuzzy(blockX, blockZ);
            Biome candidate = fixedCandidate(sample, blockX, blockZ);
            result[index] = resolver.resolveLegacy(sample, candidate);
        }
    }

    @Override
    public boolean areBiomesViable(int x, int z, int radius, List<Biome> allowed) {
        int minX = x - radius >> 2;
        int minZ = z - radius >> 2;
        int maxX = x + radius >> 2;
        int maxZ = z + radius >> 2;
        for (int sampleZ = minZ; sampleZ <= maxZ; sampleZ++) {
            for (int sampleX = minX; sampleX <= maxX; sampleX++) {
                Biome biome = resolve(sampleX << 2, sampleZ << 2);
                if (!allowed.contains(biome)) {
                    return false;
                }
            }
        }
        return true;
    }

    @Nullable
    @Override
    public BlockPos findBiomePosition(int x, int z, int range, List<Biome> allowed, Random random) {
        if (allowed == candidateSelector.spawnBiomes()) {
            return findSpawnBiomePosition(x, z, range);
        }
        int minX = x - range >> 2;
        int minZ = z - range >> 2;
        int maxX = x + range >> 2;
        int maxZ = z + range >> 2;
        BlockPos found = null;
        int count = 0;
        for (int sampleZ = minZ; sampleZ <= maxZ; sampleZ++) {
            for (int sampleX = minX; sampleX <= maxX; sampleX++) {
                int blockX = sampleX << 2;
                int blockZ = sampleZ << 2;
                if (allowed.contains(resolve(blockX, blockZ))
                        && (found == null || random.nextInt(count + 1) == 0)) {
                    found = new BlockPos(blockX, 0, blockZ);
                    count++;
                }
            }
        }
        return found;
    }

    @Nullable
    public BlockPos findSpawnBiomePosition(int centerX, int centerZ, int range) {
        final int step = 16;
        for (int radius = 0; radius <= range; radius += step) {
            if (radius == 0) {
                BlockPos center = spawnPosition(centerX, centerZ);
                if (center != null) {
                    return center;
                }
                continue;
            }
            for (int offset = -radius; offset <= radius; offset += step) {
                BlockPos north = spawnPosition(centerX + offset, centerZ - radius);
                if (north != null) {
                    return north;
                }
                BlockPos south = spawnPosition(centerX + offset, centerZ + radius);
                if (south != null) {
                    return south;
                }
            }
            for (int offset = -radius + step; offset < radius; offset += step) {
                BlockPos west = spawnPosition(centerX - radius, centerZ + offset);
                if (west != null) {
                    return west;
                }
                BlockPos east = spawnPosition(centerX + radius, centerZ + offset);
                if (east != null) {
                    return east;
                }
            }
        }
        return null;
    }

    @Nullable
    public BlockPos spawnPosition(int blockX, int blockZ) {
        FFDModernBiomeResolver.Sample sample = resolver.sampleFuzzy(blockX, blockZ);
        FFDModernBiomeResolver.TerrainRole role = sample.role;
        if (role == FFDModernBiomeResolver.TerrainRole.DEEP_OCEAN
                || role == FFDModernBiomeResolver.TerrainRole.OCEAN
                || role == FFDModernBiomeResolver.TerrainRole.RIVER) {
            return null;
        }
        Biome biome = resolver.resolveLegacy(sample, fixedCandidate(sample, blockX, blockZ));
        return candidateSelector.spawnBiomes().contains(biome)
                ? new BlockPos(blockX, 0, blockZ) : null;
    }

    @Override
    public void cleanupCache() {
        legacyProvider.cleanupCache();
        candidateSelector.clearCache();
        chunkCache.clear();
        mapPreview.clear();
    }

    @Override
    public boolean isFixedBiome() {
        return legacyProvider.isFixedBiome();
    }

    @Override
    public Biome getFixedBiome() {
        return legacyProvider.getFixedBiome();
    }

    public void drawMapPreview(MapData map, @Nullable ModernGenerationScheduler scheduler) {
        mapPreview.draw(map, this, resolver, scheduler);
    }

    public Biome resolve(int x, int z) {
        FFDModernBiomeResolver.Sample sample = mapPreview.preparedSample(x, z);
        if (sample == null) sample = resolver.sampleFuzzy(x, z);
        return resolver.resolveLegacy(sample, fixedCandidate(sample, x, z));
    }

    public Biome fixedCandidate(FFDModernBiomeResolver.Sample sample, int x, int z) {
        return candidate(sample, legacyProvider.isFixedBiome() ? legacyProvider.getFixedBiome() : null, candidateSelector);
    }

    private static Biome candidate(FFDModernBiomeResolver.Sample sample, @Nullable Biome fixed,
                                   FFDBiomeCandidateSelector candidates) {
        return fixed != null && FFDModernBiomeResolver.isCompatible(sample, fixed)
                ? fixed : candidates.select(sample, sample.sampleX, sample.sampleZ);
    }

    public static long chunkKey(int chunkX, int chunkZ) {
        return HashCommon.mix((chunkX & 0xFFFFFFFFL) | (long) chunkZ << 32);
    }

    static final class TileCache {
        private final Long2ObjectLinkedOpenHashMap<Biome[]> tiles =
            new Long2ObjectLinkedOpenHashMap<>(MAX_CHUNK_CACHE);

        private synchronized Biome[] lookup(long key) {
            return tiles.getAndMoveToLast(key);
        }

        boolean read(long key, Biome[] target) {
            Biome[] cached = lookup(key);
            if (cached == null) return false;
            System.arraycopy(cached, 0, target, 0, cached.length);
            return true;
        }

        void write(long key, Biome[] source) {
            Biome[] copy = new Biome[256];
            System.arraycopy(source, 0, copy, 0, copy.length);
            store(key, copy);
        }

        private synchronized void store(long key, Biome[] tile) {
            tiles.putAndMoveToLast(key, tile);
            if (tiles.size() > MAX_CHUNK_CACHE) tiles.removeFirst();
        }

        synchronized void clear() {
            tiles.clear();
        }
    }
}
