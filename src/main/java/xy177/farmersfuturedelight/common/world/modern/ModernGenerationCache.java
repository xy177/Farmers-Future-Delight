package xy177.farmersfuturedelight.common.world.modern;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeSampler;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.worldgen.WorldGenAmethystGeodes;
import xy177.farmersfuturedelight.common.worldgen.WorldGenModernCarvers;

import javax.annotation.Nullable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicReferenceArray;

final class ModernGenerationCache {
    private static final int STATE_WAYS = 4;
    private static final int STATE_SETS = 256 / STATE_WAYS;
    final ModernNodeCache nodes = new ModernNodeCache();
    // A live prototype owns its complete immutable lattice. An unrelated stream of
    // other coordinates must not evict that lattice while a neighbor still needs it.
    private final Cache<Long, ModernNoiseChunk> noise = CacheBuilder.newBuilder().weakValues().build();
    private volatile FFDVerticalBiomeSampler.Cache verticalBiomes;
    private final ModernHeightCache heights = new ModernHeightCache();
    private final AtomicReferenceArray<ModernNeighborStates[]> states = new AtomicReferenceArray<>(STATE_SETS);
    private WorldGenAmethystGeodes geodes;
    private WorldGenModernCarvers carvers;

    private static long key(int x, int z) {
        return HashCommon.mix((x & 0xFFFFFFFFL) | (long) z << 32);
    }

    @Nullable
    ModernNoiseChunk completeNoise(int chunkX, int chunkZ) {
        return noise.getIfPresent(key(chunkX, chunkZ));
    }

    ModernNoiseChunk neighborNoise(ModernNoiseContext context, int chunkX, int chunkZ) {
        ModernNoiseChunk complete = completeNoise(chunkX, chunkZ);
        return complete != null ? complete : new ModernNoiseChunk(context, chunkX, chunkZ, true);
    }

    ModernNoiseChunk noise(ModernNoiseContext context, int chunkX, int chunkZ) {
        try {
            return noise.get(key(chunkX, chunkZ), () -> new ModernNoiseChunk(context, chunkX, chunkZ));
        } catch (ExecutionException exception) {
            throw new IllegalStateException("Cannot sample modern noise at " + chunkX + "," + chunkZ,
                    exception.getCause());
        }
    }

    int preliminaryHeight(ModernNoiseContext context, int blockX, int blockZ) {
        long key = key(blockX, blockZ);
        int code = heights.find(key);
        if (code != ModernHeightCache.MISS) return ModernHeightCache.decode(code);
        int height = context.data.preliminarySurfaceLevel(blockX, blockZ);
        heights.put(key, height);
        return height;
    }

    ModernNeighborStates states(int chunkX, int chunkZ) {
        long key = key(chunkX, chunkZ);
        int slot = (int) key & (STATE_SETS - 1);
        ModernNeighborStates created = null;
        for (; ; ) {
            ModernNeighborStates[] current = states.get(slot);
            if (current != null) {
                for (ModernNeighborStates entry : current) {
                    if (entry.column == key) return entry;
                }
            }
            // Publish each set in one CAS so two first readers agree on the same mutable page.
            // Eviction only drops our reference. Active terrain samples retain their own page.
            if (created == null) created = new ModernNeighborStates(key);
            int retained = current == null ? 0 : Math.min(current.length, STATE_WAYS - 1);
            ModernNeighborStates[] next = new ModernNeighborStates[retained + 1];
            next[0] = created;
            if (retained != 0) System.arraycopy(current, 0, next, 1, retained);
            if (states.compareAndSet(slot, current, next)) return created;
        }
    }

    // Geometry only depends on this world's seed. Surface protection and fluid application remain per target.
    synchronized WorldGenModernCarvers carvers(long seed) {
        if (carvers == null) carvers = new WorldGenModernCarvers(seed);
        return carvers;
    }

    synchronized WorldGenAmethystGeodes geodes(long seed) {
        if (geodes == null) geodes = new WorldGenAmethystGeodes(seed);
        return geodes;
    }

    synchronized FFDVerticalBiomeSampler verticalBiomeSampler(FFDModernWorldgenData data) {
        if (verticalBiomes == null) verticalBiomes = new FFDVerticalBiomeSampler.Cache(data.worldSeed());
        return verticalBiomes.sampler(data);
    }

    FFDVerticalBiome cachedVerticalBiome(int quartX, int quartY, int quartZ) {
        FFDVerticalBiomeSampler.Cache cache = verticalBiomes;
        return cache == null ? null : cache.cachedBiome(quartX, quartY, quartZ);
    }

    void clear() {
        verticalBiomes = null;
        geodes = null;
        carvers = null;
        noise.invalidateAll();
        nodes.clear();
        heights.clear();
        for (int slot = 0; slot < STATE_SETS; slot++) states.set(slot, null);
    }

    void statistics(Object2LongMap<String> result) {
        result.put("cachedNoise", noise.size());
        result.put("cachedNodes", (long) nodes.size() * ModernNoiseChunk.GRID_HEIGHT);
        result.put("cachedHeights", heights.size());
        long stateCount = 0L;
        long sectionCount = 0L;
        int stateChunks = 0;
        for (int slot = 0; slot < STATE_SETS; slot++) {
            ModernNeighborStates[] set = states.get(slot);
            if (set == null) continue;
            stateChunks += set.length;
            for (ModernNeighborStates cached : set) {
                stateCount += cached.populatedStates();
                sectionCount += cached.allocatedSections();
            }
        }
        result.put("cachedStates", stateCount);
        result.put("cachedStateChunks", stateChunks);
        result.put("cachedStateSections", sectionCount);
    }
}
