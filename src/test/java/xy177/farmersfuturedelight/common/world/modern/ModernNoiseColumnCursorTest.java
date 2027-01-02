package xy177.farmersfuturedelight.common.world.modern;

import xy177.farmersfuturedelight.common.world.noise.FFDImprovedNoise;
import xy177.farmersfuturedelight.common.world.noise.FFDPerlinNoise;
import xy177.farmersfuturedelight.common.world.noise.FFDXoroshiroRandom;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;

public final class ModernNoiseColumnCursorTest {
    public static void main(String[] args) {
        compareVisibleOctaves();
        compareSparseAndCompleteColumns();
    }

    private static void compareVisibleOctaves() {
        double[] amplitudes = {1.0D, 0.0D, -0.6D, -0.0D, 0.25D, 1.0D};
        int firstOctave = -5;
        for (boolean legacy : new boolean[] {false, true}) {
            FFDXoroshiroRandom random = new FFDXoroshiroRandom(71284L);
            FFDPerlinNoise noise = legacy ? FFDPerlinNoise.createLegacy(random, firstOctave, amplitudes)
                : FFDPerlinNoise.create(random, firstOctave, amplitudes);
            for (double x : new double[] {-29999983.0D, -1.0D, -0.0D, 0.0D, 1.0D, 29999984.0D}) {
                for (double y : new double[] {-64.0D, -1.5D, -0.0D, 0.0D, 63.0D, 320.0D}) {
                    for (double smear : new double[] {0.0D, 0.25D, 2.0D}) {
                        double z = x * -0.75D + 17.0D;
                        same(scalar(noise, amplitudes, firstOctave, x, y, z, smear, y),
                            noise.sample(x, y, z, smear, y));
                    }
                }
            }
        }
    }

    private static double scalar(FFDPerlinNoise noise, double[] amplitudes, int firstOctave,
                                 double x, double y, double z, double smear, double fudge) {
        double frequency = Math.pow(2.0D, firstOctave);
        double weight = Math.pow(2.0D, amplitudes.length - 1) / (Math.pow(2.0D, amplitudes.length) - 1.0D);
        double value = 0.0D;
        for (int i = 0; i < amplitudes.length; ++i) {
            FFDImprovedNoise octave = noise.octave(amplitudes.length - 1 - i);
            if (octave != null) {
                value += amplitudes[i] * octave.sample(FFDPerlinNoise.wrap(x * frequency),
                    FFDPerlinNoise.wrap(y * frequency), FFDPerlinNoise.wrap(z * frequency),
                    smear * frequency, fudge * frequency) * weight;
            }
            frequency *= 2.0D;
            weight /= 2.0D;
        }
        return value;
    }

    private static void compareSparseAndCompleteColumns() {
        int chunkX = -12, chunkZ = 17;
        ModernNoiseChunk.NodeSource points = (x, y, z) -> new double[] {
            Math.sin(x + y * 0.25D + z * 0.5D), Math.sin(y * 0.125D - z),
            -0.07D + Math.cos(x - y) * 0.025D, Math.cos(y + z), Math.sin(x - z + y)
        };
        ModernNoiseChunk complete = new ModernNoiseChunk(points, chunkX, chunkZ, false);
        ModernNoiseChunk sparse = new ModernNoiseChunk(points, chunkX, chunkZ, true);
        int side = 16 / FFDModernWorldgenData.CELL_WIDTH + 1;
        double[][] frozen = new double[side * side][];
        for (int x = 0; x < side; ++x) {
            for (int z = 0; z < side; ++z) {
                frozen[z * side + x] = points.column((chunkX << 4) + x * FFDModernWorldgenData.CELL_WIDTH,
                    (chunkZ << 4) + z * FFDModernWorldgenData.CELL_WIDTH);
            }
        }
        ModernNoiseChunk.NodeSource cached = new ModernNoiseChunk.NodeSource() {
            @Override
            public double[] node(int blockX, int blockY, int blockZ) {
                throw new AssertionError("Complete neighbor column ignored");
            }

            @Override
            public double[] cachedColumn(int blockX, int blockZ) {
                int x = (blockX - (chunkX << 4)) / FFDModernWorldgenData.CELL_WIDTH;
                int z = (blockZ - (chunkZ << 4)) / FFDModernWorldgenData.CELL_WIDTH;
                return frozen[z * side + x];
            }
        };
        ModernNoiseChunk withCache = new ModernNoiseChunk(cached, chunkX, chunkZ, true);
        ModernNoiseChunk.Column cursor = sparse.column(0, 0);
        for (int x = 0; x < 16; x += 3) {
            for (int z = 0; z < 16; z += 3) {
                cursor.moveTo(x, z);
                int top = FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT - 1;
                int direction = (x + z) % 2 == 0 ? 1 : -1;
                int start = direction > 0 ? FFDModernWorldgenData.MIN_Y : top;
                for (int i = 0; i < FFDModernWorldgenData.HEIGHT; ++i) {
                    int y = start + i * direction;
                    double expected = complete.sample(x, y, z);
                    same(expected, sparse.sample(x, y, z));
                    same(expected, withCache.sample(x, y, z));
                    same(expected, cursor.sample(y));
                }
            }
        }
    }

    private static void same(double expected, double actual) {
        if (Double.doubleToRawLongBits(expected) != Double.doubleToRawLongBits(actual)) {
            throw new AssertionError("Density differs: " + expected + " != " + actual);
        }
    }
}
