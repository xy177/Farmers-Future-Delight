package xy177.farmersfuturedelight.common.world.nether;

import xy177.farmersfuturedelight.common.world.noise.FFDXoroshiroRandom;

import java.util.Random;

final class NetherFeatureRandom extends Random {
    private FFDXoroshiroRandom source;

    NetherFeatureRandom(long seed) { super(seed); }

    @Override
    public synchronized void setSeed(long seed) {
        super.setSeed(seed);
        source = new FFDXoroshiroRandom(seed);
    }
    @Override protected int next(int bits) { return (int) (source.nextLong() >>> 64 - bits); }

    long decorationSeed(long worldSeed, int blockX, int blockZ) {
        setSeed(worldSeed);
        long first = nextLong() | 1L;
        long second = nextLong() | 1L;
        long result = (blockX * first + blockZ * second) ^ worldSeed;
        setSeed(result);
        return result;
    }
}
