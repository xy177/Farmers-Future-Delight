package xy177.farmersfuturedelight.common.world.biome;

import com.google.common.hash.Hashing;

public final class FFDVerticalBiomeZoomer {
    private static final long MULTIPLIER = 6364136223846793005L;
    private static final long INCREMENT = 1442695040888963407L;

    private FFDVerticalBiomeZoomer() {
    }

    public static long obfuscateSeed(long seed) {
        return Hashing.sha256().hashLong(seed).asLong();
    }

    public static FFDVerticalBiome getBiome(long zoomSeed, int blockX, int blockY, int blockZ,
                                             Source source) {
        return sampleCorner(nearestCorner(zoomSeed, blockX, blockY, blockZ), blockX, blockY, blockZ, source);
    }

    static FFDVerticalBiome sampleCorner(int corner, int blockX, int blockY, int blockZ, Source source) {
        int quartX = (blockX - 2 >> 2) + ((corner & 4) == 0 ? 0 : 1);
        int quartY = (blockY - 2 >> 2) + ((corner & 2) == 0 ? 0 : 1);
        int quartZ = (blockZ - 2 >> 2) + ((corner & 1) == 0 ? 0 : 1);
        return source.getNoiseBiome(quartX, quartY, quartZ);
    }

    public static long nearestQuartXZ(long zoomSeed, int blockX, int blockY, int blockZ) {
        int corner = nearestCorner(zoomSeed, blockX, blockY, blockZ);
        int offsetX = blockX - 2;
        int offsetZ = blockZ - 2;
        int parentX = offsetX >> 2;
        int parentZ = offsetZ >> 2;
        int quartX = (corner & 4) == 0 ? parentX : parentX + 1;
        int quartZ = (corner & 1) == 0 ? parentZ : parentZ + 1;
        return (long) quartX << 32 | quartZ & 0xFFFFFFFFL;
    }

    public static int nearestCorner(long zoomSeed, int blockX, int blockY, int blockZ) {
        return nearestCorner(zoomSeed, blockX, blockY, blockZ, null);
    }

    private static int nearestCorner(long zoomSeed, int blockX, int blockY, int blockZ, CornerCache cache) {
        int offsetX = blockX - 2;
        int offsetY = blockY - 2;
        int offsetZ = blockZ - 2;
        int parentX = offsetX >> 2;
        int parentY = offsetY >> 2;
        int parentZ = offsetZ >> 2;
        double fractionX = (offsetX & 3) / 4.0D;
        double fractionY = (offsetY & 3) / 4.0D;
        double fractionZ = (offsetZ & 3) / 4.0D;
        int nearestCorner = 0;
        double nearestDistance = Double.POSITIVE_INFINITY;

        // next adds the coordinate last, so adjacent corners differ by one at each shared prefix.
        // Keep X/Y/Z nesting and the strict comparison for the vanilla tie order.
        long firstX = next(zoomSeed, parentX);
        for (int dx = 0; dx < 2; ++dx) {
            long firstY = next(firstX + dx, parentY);
            for (int dy = 0; dy < 2; ++dy) {
                long firstZ = next(firstY + dy, parentZ);
                for (int dz = 0; dz < 2; ++dz) {
                    double distance;
                    if (cache == null) {
                        long random = mixCoordinates(firstZ + dz, parentX + dx, parentY + dy, parentZ + dz);
                        distance = distanceFromRandom(zoomSeed, random,
                                fractionX - dx, fractionY - dy, fractionZ - dz);
                    } else {
                        distance = cache.distance(firstZ + dz, parentX + dx, parentY + dy, parentZ + dz,
                                fractionX - dx, fractionY - dy, fractionZ - dz);
                    }
                    if (nearestDistance > distance) {
                        nearestCorner = dx << 2 | dy << 1 | dz;
                        nearestDistance = distance;
                    }
                }
            }
        }

        return nearestCorner;
    }

    public static double fiddledDistance(long seed, int x, int y, int z,
                                            double distanceX, double distanceY, double distanceZ) {
        return distanceFromRandom(seed, cornerRandom(seed, x, y, z), distanceX, distanceY, distanceZ);
    }

    private static double distanceFromRandom(long seed, long random, double distanceX, double distanceY, double distanceZ) {
        double fiddleX = fiddle(random);
        random = next(random, seed);
        double fiddleY = fiddle(random);
        random = next(random, seed);
        double fiddleZ = fiddle(random);
        return square(distanceZ + fiddleZ)
                + square(distanceY + fiddleY)
                + square(distanceX + fiddleX);
    }

    public static long cornerRandom(long seed, int x, int y, int z) {
        return mixCoordinates(mixCoordinates(seed, x, y, z), x, y, z);
    }

    private static long mixCoordinates(long seed, int x, int y, int z) {
        long random = next(seed, x);
        random = next(random, y);
        return next(random, z);
    }

    public static long next(long value, long salt) {
        value *= value * MULTIPLIER + INCREMENT;
        return value + salt;
    }

    public static double fiddle(long value) {
        double uniform = ((value >> 24) & 1023L) / 1024.0D;
        return (uniform - 0.5D) * 0.9D;
    }

    public static double square(double value) {
        return value * value;
    }

    /** Exclusive to one terrain pipeline. Nearby cave placements share quart corners across columns. */
    public static final class CornerCache {
        private static final int SLOTS = 8 * 8 * 32;
        private final long seed;
        private final int[] coordinates = new int[SLOTS * 3];
        private final double[] offsets = new double[SLOTS * 3];

        public CornerCache(long seed) {
            this.seed = seed;
            // A quart coordinate derived from a block coordinate cannot be Integer.MIN_VALUE.
            java.util.Arrays.fill(coordinates, Integer.MIN_VALUE);
        }

        public FFDVerticalBiome getBiome(int x, int y, int z, Source source) {
            // The winning corner may refer to a restored or modified biome page.
            return sampleCorner(nearestCorner(seed, x, y, z, this), x, y, z, source);
        }

        private double distance(long prefix, int x, int y, int z, double dx, double dy, double dz) {
            int slot = ((y & 31) << 6) | ((x & 7) << 3) | (z & 7);
            int i = slot * 3;
            if (coordinates[i] != x || coordinates[i + 1] != y || coordinates[i + 2] != z) {
                long random = mixCoordinates(prefix, x, y, z);
                offsets[i] = fiddle(random);
                random = next(random, seed);
                offsets[i + 1] = fiddle(random);
                offsets[i + 2] = fiddle(next(random, seed));
                coordinates[i] = x;
                coordinates[i + 1] = y;
                coordinates[i + 2] = z;
            }
            return square(dz + offsets[i + 2]) + square(dy + offsets[i + 1]) + square(dx + offsets[i]);
        }
    }

    public static final class Column {
        private final long seed;
        private final Source source;
        private final int[] layerY = {Integer.MIN_VALUE, Integer.MIN_VALUE};
        private final double[] distanceX = new double[8];
        private final double[] distanceZ = new double[8];
        private final double[] fiddleY = new double[8];
        private final FFDVerticalBiome[] cornerBiomes = new FFDVerticalBiome[8];
        private int offsetX;
        private int offsetZ;

        public Column(long seed, Source source) {
            this.seed = seed;
            this.source = source;
        }

        public void setXZ(int blockX, int blockZ) {
            offsetX = blockX - 2;
            offsetZ = blockZ - 2;
            layerY[0] = layerY[1] = Integer.MIN_VALUE;
        }

        public FFDVerticalBiome getBiome(int blockY) {
            int offsetY = blockY - 2;
            int quartY = offsetY >> 2;
            double fractionY = (offsetY & 3) / 4.0D;
            prepareLayer(quartY);
            prepareLayer(quartY + 1);

            int nearest = 0;
            double nearestDistance = Double.POSITIVE_INFINITY;
            for (int corner = 0; corner < 8; corner++) {
                int upper = (corner & 2) >> 1;
                int index = (((quartY + upper) & 1) << 2) | ((corner & 4) >> 1) | (corner & 1);
                double distance = distanceZ[index] + square(fractionY - upper + fiddleY[index]) + distanceX[index];
                if (nearestDistance > distance) {
                    nearest = corner;
                    nearestDistance = distance;
                }
            }
            int nearestY = quartY + ((nearest & 2) >> 1);
            int index = ((nearestY & 1) << 2) | ((nearest & 4) >> 1) | (nearest & 1);
            FFDVerticalBiome biome = cornerBiomes[index];
            if (biome == null) {
                biome = source.getNoiseBiome((offsetX >> 2) + (nearest >> 2),
                        nearestY, (offsetZ >> 2) + (nearest & 1));
                cornerBiomes[index] = biome;
            }
            return biome;
        }

        public void prepareLayer(int quartY) {
            int layer = quartY & 1;
            if (layerY[layer] == quartY) return;
            layerY[layer] = quartY;
            double fractionX = (offsetX & 3) / 4.0D;
            double fractionZ = (offsetZ & 3) / 4.0D;
            int parentX = offsetX >> 2, parentZ = offsetZ >> 2;
            long firstX = next(seed, parentX);
            for (int dx = 0; dx < 2; ++dx) {
                long firstZ = next(next(firstX + dx, quartY), parentZ);
                for (int dz = 0; dz < 2; ++dz) {
                    int index = layer << 2 | dx << 1 | dz;
                    cornerBiomes[index] = null;
                    long random = mixCoordinates(firstZ + dz, parentX + dx, quartY, parentZ + dz);
                    distanceX[index] = square(fractionX - dx + fiddle(random));
                    random = next(random, seed);
                    fiddleY[index] = fiddle(random);
                    random = next(random, seed);
                    distanceZ[index] = square(fractionZ - dz + fiddle(random));
                }
            }
        }
    }

    public interface Source {
        FFDVerticalBiome getNoiseBiome(int quartX, int quartY, int quartZ);
    }
}
