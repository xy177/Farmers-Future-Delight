package xy177.farmersfuturedelight.common.worldgen;

import xy177.farmersfuturedelight.common.world.noise.FFDXoroshiroRandom;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Random;

public final class ModernOreTraceTest {
    public static void main(String[] args) throws Exception {
        verifyGeometry();
        verifyRowBounds();
        verifyCoverage();
        verifyVeinEdges();
    }

    private static void verifyVeinEdges() {
        for (int distance = -1; distance <= 51; ++distance) {
            double edge = WorldGenModernOreVeins.clampedMap(distance, 0.0D, 20.0D, -0.2D, 0.0D);
            double boundary = (double) 0.4F - edge;
            for (double value : new double[]{0.0D, 0.4D, 0.4F, Math.nextDown(boundary), boundary,
                    Math.nextUp(boundary), 1.0D}) {
                boolean expected = distance >= 0 && value + edge >= 0.4F;
                if (WorldGenModernOreVeins.passesEdge(value, distance) != expected
                    || WorldGenModernOreVeins.passesEdge(-value, distance) != expected) {
                    throw new AssertionError("Vein edge mismatch at " + distance + " and " + value);
                }
            }
        }
    }

    private static void verifyGeometry() throws Exception {
        Method geometry = WorldGenModernOres.class.getDeclaredMethod("geometry", int.class, int.class, int.class,
                int.class, FFDXoroshiroRandom.class, double[].class, WorldGenModernOres.Access.class,
                int.class, int.class);
        geometry.setAccessible(true);
        int[] sizes = {1, 3, 4, 9, 17, 33, 64, 128, 256};
        int[] origins = {-30000000, -17, -1, 0, 15, 31, 30000000};
        for (int size : sizes) {
            for (int origin : origins) {
                for (long seed = 0; seed < 64; seed++) {
                    FFDXoroshiroRandom actual = new FFDXoroshiroRandom(seed);
                    FFDXoroshiroRandom reference = new FFDXoroshiroRandom(seed);
                    double[] expected = legacyGeometry(origin, 4, -origin, size, reference);
                    double[] found = (double[]) geometry.invoke(null, origin, 4, -origin, size, actual,
                            null, null, -64, 319);
                    if (!Arrays.equals(expected, found) || actual.nextLong() != reference.nextLong()) {
                        throw new AssertionError("Ore geometry/RNG differs: " + size + ", " + origin + ", " + seed);
                    }
                }
            }
        }
    }

    private static double[] legacyGeometry(int x, int y, int z, int size, FFDXoroshiroRandom random) {
        float angle = random.nextFloat() * (float) Math.PI;
        float horizontalRadius = size / 8.0F;
        double dx = Math.sin(angle) * horizontalRadius;
        double dz = Math.cos(angle) * horizontalRadius;
        double startX = x + dx, endX = x - dx;
        double startY = y + random.nextInt(3) - 2, endY = y + random.nextInt(3) - 2;
        double startZ = z + dz, endZ = z - dz;
        double[] spheres = new double[size * 4];
        for (int i = 0; i < size; i++) {
            float progress = i / (float) size;
            int offset = i * 4;
            spheres[offset] = startX + progress * (endX - startX);
            spheres[offset + 1] = startY + progress * (endY - startY);
            spheres[offset + 2] = startZ + progress * (endZ - startZ);
            double randomScale = random.nextDouble() * size / 16.0D;
            spheres[offset + 3] = ((Math.sin(Math.PI * progress) + 1.0D) * randomScale + 1.0D) / 2.0D;
        }
        double maximumRadius = size / 16.0D + 0.5D;
        for (int first = 0; first < (size - 1) * 4; first += 4) {
            double radius = spheres[first + 3];
            if (radius <= 0.0D) continue;
            double limit = Math.max(radius - 0.5D, maximumRadius - radius);
            double limitSquared = limit * limit;
            for (int second = first + 4; second < spheres.length; second += 4) {
                double other = spheres[second + 3];
                if (other <= 0.0D) continue;
                double deltaX = spheres[first] - spheres[second];
                double deltaY = spheres[first + 1] - spheres[second + 1];
                double deltaZ = spheres[first + 2] - spheres[second + 2];
                double distance = deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ;
                if (distance >= limitSquared) break;
                double delta = radius - other;
                if (delta * delta <= distance) continue;
                if (delta > 0.0D) spheres[second + 3] = -1.0D;
                else {
                    spheres[first + 3] = -1.0D;
                    break;
                }
            }
        }
        return spheres;
    }

    private static void verifyRowBounds() throws Exception {
        Method first = WorldGenModernOres.class.getDeclaredMethod("firstInside", double[].class,
                int.class, int.class, double.class);
        Method last = WorldGenModernOres.class.getDeclaredMethod("lastInside", double[].class,
                int.class, int.class, int.class, double.class);
        first.setAccessible(true);
        last.setAccessible(true);
        Random random = new Random(6221L);
        double[] squares = new double[16];
        int[] columns = {-29999984, -16, 0, 16, 29999984};
        for (int column : columns) {
            for (int sample = 0; sample < 4096; sample++) {
                double center = column - 8.0D + random.nextDouble() * 32.0D;
                double radius = 0.5D + random.nextDouble() * 16.0D;
                double xy = random.nextDouble();
                for (int z = 0; z < 16; z++) {
                    double normalized = (column + z + 0.5D - center) / radius;
                    squares[z] = normalized * normalized;
                }
                int start = (Integer) first.invoke(null, squares, column, column + 15, xy);
                int end = (Integer) last.invoke(null, squares, column, start, column + 15, xy);
                for (int z = 0; z < 16; z++) {
                    if ((xy + squares[z] < 1.0D) != (column + z >= start && column + z <= end)) {
                        throw new AssertionError("Ore row membership differs");
                    }
                }
            }
        }
    }

    private static void verifyCoverage() throws Exception {
        Class<?> type = Class.forName(WorldGenModernOres.class.getName() + "$Coverage");
        Constructor<?> create = type.getDeclaredConstructor();
        Method next = type.getDeclaredMethod("next");
        Method unseen = type.getDeclaredMethod("unseen", int.class, int.class, int.class, int.class, int.class, int.class);
        create.setAccessible(true);
        next.setAccessible(true);
        unseen.setAccessible(true);
        Object coverage = create.newInstance();
        for (int attempt = 0; attempt < 65538; attempt++) {
            int pass = (Integer) next.invoke(coverage);
            // Leave another row marked only in the first vein to expose stale stamps at rollover.
            if (attempt == 0 || attempt == 65535) {
                if ((Integer) unseen.invoke(coverage, pass, 15, 319, -16, -16, -1) != 0xFFFF) {
                    throw new AssertionError("Stale ore visit generation");
                }
            }
            if ((Integer) unseen.invoke(coverage, pass, -16, -64, -16, -12, -8) != 0x01F0
                    || (Integer) unseen.invoke(coverage, pass, -16, -64, -16, -16, -1) != 0xFE0F
                    || (Integer) unseen.invoke(coverage, pass, -16, -64, -16, -16, -1) != 0) {
                throw new AssertionError("Ore row visit mask differs");
            }
        }
    }
}
