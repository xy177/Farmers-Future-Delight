package xy177.farmersfuturedelight.common.world.modern;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeSampler;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;

import java.util.concurrent.ExecutionException;

final class ModernGenerationCache {
    private final Cache<Long, ModernNoiseChunk> noise = CacheBuilder.newBuilder().maximumSize(256).build();
    private final ModernNodeCache nodes = new ModernNodeCache();
    private volatile FFDVerticalBiomeSampler.Cache verticalBiomes;
    private static final int HEIGHT_CAPACITY = 65536;
    private static final int STATE_CAPACITY = 256;
    private final Long2IntLinkedOpenHashMap[] heights = new Long2IntLinkedOpenHashMap[16];
    private final Long2ObjectLinkedOpenHashMap<ModernNeighborStates> states = new Long2ObjectLinkedOpenHashMap<>();

    ModernGenerationCache() {
        for (int i = 0; i < heights.length; i++) {
            heights[i] = new Long2IntLinkedOpenHashMap();
            heights[i].defaultReturnValue(Integer.MIN_VALUE);
        }
    }

    private static long key(int x, int z) {
        return HashCommon.mix((x & 0xFFFFFFFFL) | (long) z << 32);
    }

    ModernNoiseChunk neighborNoise(ModernNoiseContext context, int chunkX, int chunkZ) {
        ModernNoiseChunk complete = noise.getIfPresent(key(chunkX, chunkZ));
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

    double[] node(long key) {
        return nodes.get(key);
    }

    void rememberNode(long key, double[] values) {
        nodes.put(key, values);
    }

    int preliminaryHeight(ModernNoiseContext context, int blockX, int blockZ) {
        long key = key(blockX, blockZ);
        Long2IntLinkedOpenHashMap segment = heights[(int) (key >>> 60)];
        synchronized (segment) {
            int height = segment.getAndMoveToLast(key);
            if (height != Integer.MIN_VALUE || segment.containsKey(key)) return height;
        }
        int height = context.data.preliminarySurfaceLevel(blockX, blockZ);
        synchronized (segment) {
            if (!segment.containsKey(key)) {
                segment.put(key, height);
                if (segment.size() > HEIGHT_CAPACITY / heights.length) segment.removeFirstInt();
            }
        }
        return height;
    }

    ModernNeighborStates states(int chunkX, int chunkZ) {
        long key = key(chunkX, chunkZ);
        synchronized (states) {
            ModernNeighborStates cached = states.getAndMoveToLast(key);
            if (cached == null) {
                cached = new ModernNeighborStates();
                states.put(key, cached);
                if (states.size() > STATE_CAPACITY) states.removeFirst();
            }
            return cached;
        }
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
        noise.invalidateAll();
        nodes.clear();
        for (Long2IntLinkedOpenHashMap segment : heights) {
            synchronized (segment) {
                segment.clear();
            }
        }
        synchronized (states) {
            states.clear();
        }
    }

    void statistics(Object2LongMap<String> result) {
        result.put("cachedNoise", noise.size());
        result.put("cachedNodes", nodes.size());
        int heightCount = 0;
        for (Long2IntLinkedOpenHashMap segment : heights) {
            synchronized (segment) {
                heightCount += segment.size();
            }
        }
        result.put("cachedHeights", heightCount);
        long stateCount = 0L;
        long sectionCount = 0L;
        int stateChunks;
        synchronized (states) {
            stateChunks = states.size();
            for (ModernNeighborStates cached : states.values()) {
                stateCount += cached.populatedStates();
                sectionCount += cached.allocatedSections();
            }
        }
        result.put("cachedStates", stateCount);
        result.put("cachedStateChunks", stateChunks);
        result.put("cachedStateSections", sectionCount);
    }
}
