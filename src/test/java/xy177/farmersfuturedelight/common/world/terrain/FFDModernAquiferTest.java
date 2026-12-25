package xy177.farmersfuturedelight.common.world.terrain;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import xy177.farmersfuturedelight.common.world.noise.FFDXoroshiroRandom;

import java.util.Arrays;
import java.util.Random;
import java.util.function.IntBinaryOperator;

public final class FFDModernAquiferTest {
    public static void main(String[] args) {
        Bootstrap.register();
        int chunkX = -19, chunkZ = 23;
        FFDModernWorldgenData data = FFDModernWorldgenData.forWorker(99127L, 4096);
        IntBinaryOperator surfaces = (x, z) -> 96 + ((x * 13 ^ z * 27) & 127) - (x & 64);
        FFDModernAquifer actual = new FFDModernAquifer(data, chunkX, chunkZ, surfaces);
        FFDModernAquifer reference = new FFDModernAquifer(data, chunkX, chunkZ, surfaces);
        if (reference.dryAirFromY() <= FFDModernWorldgenData.SEA_LEVEL) {
            throw new AssertionError("Fixture does not expose the sampling cutoff");
        }
        double[] densities = {-0.0D, -0.05D, 0.0D, -0.65D, 0.2D, Double.NaN};
        int minY = FFDModernWorldgenData.MIN_Y;
        int top = minY + FFDModernWorldgenData.HEIGHT - 1;
        for (int localX : new int[] {0, 4, 5, 15}) {
            for (int localZ : new int[] {0, 4, 5, 15}) {
                int x = (chunkX << 4) + localX;
                int z = (chunkZ << 4) + localZ;
                for (int i = 0; i < FFDModernWorldgenData.HEIGHT; ++i) {
                    compare(actual, reference, data, x, minY + i, z, densities[i % densities.length]);
                }
                for (int i = 0; i < FFDModernWorldgenData.HEIGHT; ++i) {
                    compare(actual, reference, data, x, top - i, z, densities[(i + 1) % densities.length]);
                }
            }
        }
        Random random = new Random(991L);
        for (int i = 0; i < 4096; ++i) {
            compare(actual, reference, data, (chunkX << 4) + random.nextInt(16),
                minY + random.nextInt(FFDModernWorldgenData.HEIGHT), (chunkZ << 4) + random.nextInt(16),
                densities[random.nextInt(densities.length)]);
        }
    }

    private static void compare(FFDModernAquifer actual, FFDModernAquifer reference, FFDModernWorldgenData data,
                                int x, int y, int z, double density) {
        Expected expected = scalar(reference, data, x, y, z, density);
        IBlockState found = actual.computeSubstance(x, y, z, density);
        if (expected.state != found || expected.update != actual.shouldScheduleFluidUpdate()) {
            throw new AssertionError("Aquifer decision differs at " + x + "," + y + "," + z + " for " + density);
        }
    }

    private static Expected scalar(FFDModernAquifer aquifer, FFDModernWorldgenData data,
                                   int x, int y, int z, double density) {
        if (density > 0.0D) return new Expected(null, false);
        if (y < -54 || y >= aquifer.dryAirFromY()) {
            return new Expected(FFDModernAquifer.fluidAt(FFDModernAquifer.globalFluid(y), y), false);
        }
        int[] closest = new int[4];
        int[] distances = new int[4];
        Arrays.fill(distances, Integer.MAX_VALUE);
        int anchorX = FFDModernAquifer.gridX(x - 5);
        int anchorY = FFDModernAquifer.gridY(y + 1);
        int anchorZ = FFDModernAquifer.gridZ(z - 5);
        for (int gx = anchorX; gx <= anchorX + 1; ++gx) {
            for (int gy = anchorY - 1; gy <= anchorY + 1; ++gy) {
                for (int gz = anchorZ; gz <= anchorZ + 1; ++gz) {
                    int index = aquifer.index(gx, gy, gz);
                    aquifer.ensureLocation(index, gx, gy, gz);
                    FFDXoroshiroRandom random = data.aquiferFactory().at(gx, gy, gz);
                    int dx = FFDModernAquifer.fromGridX(gx, random.nextInt(10)) - x;
                    int dy = FFDModernAquifer.fromGridY(gy, random.nextInt(9)) - y;
                    int dz = FFDModernAquifer.fromGridZ(gz, random.nextInt(10)) - z;
                    int distance = dx * dx + dy * dy + dz * dz;
                    for (int slot = 0; slot < distances.length; ++slot) {
                        if (distances[slot] < distance) continue;
                        for (int shift = distances.length - 1; shift > slot; --shift) {
                            closest[shift] = closest[shift - 1];
                            distances[shift] = distances[shift - 1];
                        }
                        distances[slot] = distance;
                        closest[slot] = index;
                        break;
                    }
                }
            }
        }
        long first = aquifer.status(closest[0]);
        int difference12 = distances[1] - distances[0];
        IBlockState fluid = FFDModernAquifer.fluidAt(first, y);
        if (difference12 >= 25) {
            return new Expected(fluid, difference12 <= 44 && first != aquifer.status(closest[1]));
        }
        if (y == -54 && fluid == Blocks.WATER.getDefaultState()) return new Expected(fluid, true);
        long second = aquifer.status(closest[1]);
        double[] barrier = {Double.NaN};
        double similarity12 = FFDModernAquifer.similarity(distances[0], distances[1]);
        if (density + similarity12 * aquifer.pressure(x, y, z, barrier, first, second) > 0.0D) {
            return new Expected(null, false);
        }
        long third = aquifer.status(closest[2]);
        int difference13 = distances[2] - distances[0];
        int difference23 = distances[2] - distances[1];
        if (difference13 < 25 && density + similarity12 * FFDModernAquifer.similarity(distances[0], distances[2])
            * aquifer.pressure(x, y, z, barrier, first, third) > 0.0D) return new Expected(null, false);
        if (difference23 < 25 && density + similarity12 * FFDModernAquifer.similarity(distances[1], distances[2])
            * aquifer.pressure(x, y, z, barrier, second, third) > 0.0D) return new Expected(null, false);
        boolean update = first != second || difference23 <= 44 && second != third
            || difference13 <= 44 && first != third || difference13 <= 44 && distances[3] - distances[0] <= 44
            && first != aquifer.status(closest[3]);
        return new Expected(fluid, update);
    }

    private static final class Expected {
        final IBlockState state;
        final boolean update;

        Expected(IBlockState state, boolean update) {
            this.state = state;
            this.update = update;
        }
    }
}
