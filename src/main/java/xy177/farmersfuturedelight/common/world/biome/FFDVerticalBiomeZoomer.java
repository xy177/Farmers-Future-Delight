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

        for (int corner = 0; corner < 8; corner++) {
            boolean lowX = (corner & 4) == 0;
            boolean lowY = (corner & 2) == 0;
            boolean lowZ = (corner & 1) == 0;
            int quartX = lowX ? parentX : parentX + 1;
            int quartY = lowY ? parentY : parentY + 1;
            int quartZ = lowZ ? parentZ : parentZ + 1;
            double distance = fiddledDistance(zoomSeed, quartX, quartY, quartZ,
                    lowX ? fractionX : fractionX - 1.0D,
                    lowY ? fractionY : fractionY - 1.0D,
                    lowZ ? fractionZ : fractionZ - 1.0D);
            if (nearestDistance > distance) {
                nearestCorner = corner;
                nearestDistance = distance;
            }
        }

        return nearestCorner;
    }

    public static double fiddledDistance(long seed, int x, int y, int z,
                                            double distanceX, double distanceY, double distanceZ) {
        long random = cornerRandom(seed, x, y, z);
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
        long random = next(seed, x);
        random = next(random, y);
        random = next(random, z);
        random = next(random, x);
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
            for (int corner = 0; corner < 4; corner++) {
                int highX = corner >> 1;
                int highZ = corner & 1;
                int index = (layer << 2) | corner;
                cornerBiomes[index] = null;
                long random = cornerRandom(seed, (offsetX >> 2) + highX, quartY, (offsetZ >> 2) + highZ);
                distanceX[index] = square(fractionX - highX + fiddle(random));
                random = next(random, seed);
                fiddleY[index] = fiddle(random);
                random = next(random, seed);
                distanceZ[index] = square(fractionZ - highZ + fiddle(random));
            }
        }
    }

    public interface Source {
        FFDVerticalBiome getNoiseBiome(int quartX, int quartY, int quartZ);
    }
}
