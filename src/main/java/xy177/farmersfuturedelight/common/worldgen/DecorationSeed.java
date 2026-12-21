package xy177.farmersfuturedelight.common.worldgen;

import java.util.Random;

final class DecorationSeed {
    private final long worldSeed;
    private final long xSeed;
    private final long zSeed;

    DecorationSeed(long worldSeed) {
        this.worldSeed = worldSeed;
        Random random = new Random(worldSeed);
        xSeed = random.nextLong() / 2L * 2L + 1L;
        zSeed = random.nextLong() / 2L * 2L + 1L;
    }

    Random random(int chunkX, int chunkZ, long salt) {
        return new Random((chunkX * xSeed + chunkZ * zSeed) ^ worldSeed ^ salt);
    }
}
