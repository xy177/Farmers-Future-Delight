package xy177.farmersfuturedelight.common.world.terrain;

import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeResolver;

public final class FFDBiomeTerrainBridge {
    private final FFDModernBiomeResolver resolver;

    public FFDBiomeTerrainBridge(FFDModernBiomeResolver resolver) {
        this.resolver = resolver;
    }

    public boolean matchesModernBiome(int blockX, int blockZ, String target) {
        return matchesModernBiome(sample(blockX, blockZ), target);
    }

    public FFDModernBiomeResolver.Sample sample(int blockX, int blockZ) {
        return resolver.sampleFuzzy(blockX, blockZ);
    }

    public boolean matchesModernBiome(FFDModernBiomeResolver.Sample sample, String target) {
        return resolver.matches(sample, target);
    }

    public boolean isFrozenOcean(int blockX, int blockZ) {
        FFDModernBiomeResolver.ModernBiome biome = sample(blockX, blockZ).biome;
        return biome == FFDModernBiomeResolver.ModernBiome.FROZEN_OCEAN
            || biome == FFDModernBiomeResolver.ModernBiome.DEEP_FROZEN_OCEAN;
    }
}
