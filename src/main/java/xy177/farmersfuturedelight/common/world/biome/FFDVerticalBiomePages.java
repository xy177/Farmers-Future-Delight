package xy177.farmersfuturedelight.common.world.biome;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import javax.annotation.Nullable;

/**
 * Surface zoom touches at most the surrounding nine pages. Cave planning can reach beyond them.
 */
public final class FFDVerticalBiomePages {
    private final int centerX, centerZ;
    private final FFDVerticalBiomeData[] nearby = new FFDVerticalBiomeData[9];
    private final FFDVerticalBiomeSampler sampler;
    private final Progress progress;
    private Long2ObjectOpenHashMap<FFDVerticalBiomeData> distant;
    public FFDVerticalBiomePages(int centerX, int centerZ, FFDVerticalBiomeData center,
                                 FFDVerticalBiomeSampler sampler, @Nullable Progress progress) {
        this.centerX = centerX;
        this.centerZ = centerZ;
        this.sampler = sampler;
        this.progress = progress;
        nearby[4] = center;
    }

    private int slot(int x, int z) {
        int dx = x - centerX + 1;
        int dz = z - centerZ + 1;
        return (dx | dz) >= 0 && dx < 3 && dz < 3 ? dz * 3 + dx : -1;
    }

    @Nullable
    public FFDVerticalBiomeData loaded(int x, int z) {
        int index = slot(x, z);
        if (index >= 0) return nearby[index];
        return distant == null ? null : distant.get((x & 0xffffffffL) | ((long) z << 32));
    }

    public boolean mayContainZoomed(int minX, int minZ, int maxX, int maxZ, FFDVerticalBiome biome) {
        // Either quart on each axis can win. Probe only existing pages, including
        // the caller's own center, without generating or promoting cache entries.
        int lastX = (maxX + 2) >> 4, lastZ = (maxZ + 2) >> 4;
        for (int z = (minZ - 2) >> 4; z <= lastZ; z++) {
            for (int x = (minX - 2) >> 4; x <= lastX; x++) {
                FFDVerticalBiomeData page = loaded(x, z);
                if (page == null) page = sampler.cachedPage(x, z);
                if (page == null || page.contains(biome)) return true;
            }
        }
        return false;
    }

    public FFDVerticalBiomeData get(int x, int z) {
        int index = slot(x, z);
        if (index < 0) return distantPage(x, z);
        FFDVerticalBiomeData page = nearby[index];
        if (page == null) nearby[index] = page = sample(x, z);
        return page;
    }

    /**
     * A restored center can differ from the sampler that supplies every other page.
     */
    public boolean canShareNaturalFeatures() {
        return progress == null && nearby[4] != null && nearby[4].sameNoiseCells(sampler.cachedPage(centerX, centerZ));
    }

    private FFDVerticalBiomeData distantPage(int x, int z) {
        if (distant == null) distant = new Long2ObjectOpenHashMap<>();
        long key = (x & 0xffffffffL) | ((long) z << 32);
        FFDVerticalBiomeData page = distant.get(key);
        if (page == null) {
            page = sample(x, z);
            distant.put(key, page);
        }
        return page;
    }

    private FFDVerticalBiomeData sample(int x, int z) {
        FFDVerticalBiomeData page = sampler.sampleChunk(x, z);
        if (progress != null) progress.record(x, z);
        return page;
    }

    @FunctionalInterface
    public interface Progress {
        void record(int chunkX, int chunkZ);
    }
}
