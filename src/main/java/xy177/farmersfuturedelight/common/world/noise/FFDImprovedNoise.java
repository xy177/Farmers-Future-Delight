package xy177.farmersfuturedelight.common.world.noise;

import java.util.Random;

public final class FFDImprovedNoise {
    private static final double[] GRADIENT_X = {
            1, -1, 1, -1, 1, -1, 1, -1, 0, 0, 0, 0, 1, 0, -1, 0
    };
    private static final double[] GRADIENT_Y = {
            1, 1, -1, -1, 0, 0, 0, 0, 1, -1, 1, -1, 1, -1, 1, -1
    };
    private static final double[] GRADIENT_Z = {
            0, 0, 0, 0, 1, 1, -1, -1, 1, 1, -1, -1, 0, 1, 0, -1
    };

    private static final double[] GRADIENTS = new double[16 * 4];
    private static final float[] FLOAT_GRADIENTS = new float[16 * 4];
    private final double offsetX;
    private final double offsetY;
    private final double offsetZ;

    static {
        for (int i = 0; i < 16; i++) {
            GRADIENTS[i * 4] = GRADIENT_X[i];
            GRADIENTS[i * 4 + 1] = GRADIENT_Y[i];
            GRADIENTS[i * 4 + 2] = GRADIENT_Z[i];
            FLOAT_GRADIENTS[i * 4] = (float) GRADIENT_X[i];
            FLOAT_GRADIENTS[i * 4 + 1] = (float) GRADIENT_Y[i];
            FLOAT_GRADIENTS[i * 4 + 2] = (float) GRADIENT_Z[i];
        }
    }

    // Each entry contains the permutation at i and i+1 (with wraparound).
    private final int[] permutations = new int[256];

    FFDImprovedNoise(FFDXoroshiroRandom random) {
        offsetX = random.nextDouble() * 256.0D;
        offsetY = random.nextDouble() * 256.0D;
        offsetZ = random.nextDouble() * 256.0D;
        for (int i = 0; i < 256; i++) {
            permutations[i] = i;
        }
        for (int i = 0; i < 256; i++) {
            int offset = random.nextInt(256 - i);
            int value = permutations[i];
            permutations[i] = permutations[i + offset];
            permutations[i + offset] = value;
        }
        packAdjacentPermutations();
    }

    public double sample(double x, double y, double z) {
        return sample(x, y, z, 0.0D, 0.0D);
    }

    public strictfp float sampleFloat(double inputX, double inputY, double inputZ) {
        return sampleFloat(inputX, inputY, inputZ, 0.0D);
    }

    public FFDImprovedNoise(Random random) {
        offsetX = random.nextDouble() * 256.0D;
        offsetY = random.nextDouble() * 256.0D;
        offsetZ = random.nextDouble() * 256.0D;
        for (int i = 0; i < 256; i++) {
            permutations[i] = i;
        }
        for (int i = 0; i < 256; i++) {
            int offset = random.nextInt(256 - i);
            int value = permutations[i];
            permutations[i] = permutations[i + offset];
            permutations[i + offset] = value;
        }
        packAdjacentPermutations();
    }

    public static double wrap(double value) {
        return value - Math.floor(value / 33554432.0D + 0.5D) * 33554432.0D;
    }

    public static float gradientFloat(int hash, float x, float y, float z) {
        int index = (hash & 15) << 2;
        return FLOAT_GRADIENTS[index] * x + FLOAT_GRADIENTS[index + 1] * y + FLOAT_GRADIENTS[index + 2] * z;
    }

    public static float smoothstepFloat(float value) {
        return value * value * value * (value * (value * 6.0F - 15.0F) + 10.0F);
    }

    public static float lerpFloat(float amount, float first, float second) {
        return first + amount * (second - first);
    }

    public double sample(double inputX, double inputY, double inputZ, double yScale, double yFudge) {
        double x = inputX + offsetX;
        double y = inputY + offsetY;
        double z = inputZ + offsetZ;
        int floorX = floor(x);
        int floorY = floor(y);
        int floorZ = floor(z);
        double localX = x - floorX;
        double localY = y - floorY;
        double localZ = z - floorZ;
        double adjustedY = 0.0D;
        if (yScale != 0.0D) {
            double limit = yFudge >= 0.0D && yFudge < localY ? yFudge : localY;
            adjustedY = Math.floor(limit / yScale + 1.0E-7D) * yScale;
        }
        return sampleAndLerp(floorX, floorY, floorZ, localX, localY - adjustedY, localZ, localY);
    }

    public static double gradient(int hash, double x, double y, double z) {
        int index = (hash & 15) << 2;
        return GRADIENTS[index] * x + GRADIENTS[index + 1] * y + GRADIENTS[index + 2] * z;
    }

    private void packAdjacentPermutations() {
        int first = permutations[0];
        for (int i = 0; i < 255; i++) permutations[i] |= permutations[i + 1] << 8;
        permutations[255] |= first << 8;
    }

    public strictfp float sampleFloat(double inputX, double inputY, double inputZ, double smearY) {
        double x = wrap(inputX) + offsetX;
        double y = wrap(inputY) + offsetY;
        double z = wrap(inputZ) + offsetZ;
        int floorX = floor(x);
        int floorY = floor(y);
        int floorZ = floor(z);
        float localX = (float) (x - floorX);
        float localY = (float) (y - floorY);
        float originalY = localY;
        if (smearY != 0.0D) {
            double relativeY = y - floorY;
            double limit = inputY >= 0.0D && inputY < relativeY ? inputY : relativeY;
            localY = (float) (relativeY - Math.floor(limit / smearY + (double) 1.0E-7F) * smearY);
        }
        float localZ = (float) (z - floorZ);
        int xPair = permutations[floorX & 255];
        int xy0 = permutations[((xPair & 255) + floorY) & 255];
        int xy1 = permutations[((xPair >>> 8) + floorY) & 255];
        int xyz00 = permutations[((xy0 & 255) + floorZ) & 255];
        int xyz10 = permutations[((xy1 & 255) + floorZ) & 255];
        int xyz01 = permutations[((xy0 >>> 8) + floorZ) & 255];
        int xyz11 = permutations[((xy1 >>> 8) + floorZ) & 255];
        float x1 = localX - 1.0F;
        float y1 = localY - 1.0F;
        float z1 = localZ - 1.0F;
        float d000 = gradientFloat(xyz00, localX, localY, localZ);
        float d100 = gradientFloat(xyz10, x1, localY, localZ);
        float d010 = gradientFloat(xyz01, localX, y1, localZ);
        float d110 = gradientFloat(xyz11, x1, y1, localZ);
        float d001 = gradientFloat(xyz00 >>> 8, localX, localY, z1);
        float d101 = gradientFloat(xyz10 >>> 8, x1, localY, z1);
        float d011 = gradientFloat(xyz01 >>> 8, localX, y1, z1);
        float d111 = gradientFloat(xyz11 >>> 8, x1, y1, z1);
        float alphaX = smoothstepFloat(localX);
        float alphaY = smoothstepFloat(originalY);
        float alphaZ = smoothstepFloat(localZ);
        return lerpFloat(alphaZ,
                lerpFloat(alphaY, lerpFloat(alphaX, d000, d100), lerpFloat(alphaX, d010, d110)),
                lerpFloat(alphaY, lerpFloat(alphaX, d001, d101), lerpFloat(alphaX, d011, d111)));
    }

    public double sampleAndLerp(int x, int y, int z, double localX, double localY, double localZ,
                                 double originalY) {
        return sampleAndLerpWithFade(x, y, z, localX, localY, localZ, smoothstep(originalY));
    }

    /** Reuses the fade of the unsmeared vertical coordinate in a frozen density lattice. */
    public double sampleAndLerpWithFade(int x, int y, int z, double localX, double localY, double localZ,
                                        double fadeY) {
        int xPair = permutations[x & 255];
        int xy0 = permutations[((xPair & 255) + y) & 255];
        int xy1 = permutations[((xPair >>> 8) + y) & 255];
        int xyz00 = permutations[((xy0 & 255) + z) & 255];
        int xyz10 = permutations[((xy1 & 255) + z) & 255];
        int xyz01 = permutations[((xy0 >>> 8) + z) & 255];
        int xyz11 = permutations[((xy1 >>> 8) + z) & 255];
        double x1 = localX - 1.0D;
        double y1 = localY - 1.0D;
        double z1 = localZ - 1.0D;
        double d000 = gradient(xyz00, localX, localY, localZ);
        double d100 = gradient(xyz10, x1, localY, localZ);
        double d010 = gradient(xyz01, localX, y1, localZ);
        double d110 = gradient(xyz11, x1, y1, localZ);
        double d001 = gradient(xyz00 >>> 8, localX, localY, z1);
        double d101 = gradient(xyz10 >>> 8, x1, localY, z1);
        double d011 = gradient(xyz01 >>> 8, localX, y1, z1);
        double d111 = gradient(xyz11 >>> 8, x1, y1, z1);
        return lerp3(smoothstep(localX), fadeY, smoothstep(localZ),
                d000, d100, d010, d110, d001, d101, d011, d111);
    }

    public Column column() {
        return new Column();
    }

    public final class Column {
        private int x0;
        private int x1;
        private int floorZ;
        private double localX;
        private double localZ;
        private double localXMinusOne;
        private double localZMinusOne;
        private double alphaX;
        private double alphaZ;
        private boolean validY;
        private int lastY;
        // Every gradient has exactly two nonzero axes. Projecting the X/Z terms
        // first keeps the one nontrivial addition intact for finite samples.
        private double xz000, xz100, xz010, xz110, xz001, xz101, xz011, xz111;
        private double gy000, gy100, gy010, gy110, gy001, gy101, gy011, gy111;

        public void moveTo(double inputX, double inputZ) {
            double x = inputX + offsetX;
            double z = inputZ + offsetZ;
            int floorX = floor(x);
            floorZ = floor(z);
            localX = x - floorX;
            localZ = z - floorZ;
            localXMinusOne = localX - 1.0D;
            localZMinusOne = localZ - 1.0D;
            alphaX = smoothstep(localX);
            alphaZ = smoothstep(localZ);
            int pair = permutations[floorX & 255];
            x0 = pair & 255;
            x1 = pair >>> 8;
            validY = false;
        }

        double sample(double inputY, double yScale, double yFudge) {
            double y = inputY + offsetY;
            int floorY = floor(y);
            double originalY = y - floorY;
            double adjustedY = 0.0D;
            if (yScale != 0.0D) {
                double limit = yFudge >= 0.0D && yFudge < originalY ? yFudge : originalY;
                adjustedY = Math.floor(limit / yScale + 1.0E-7D) * yScale;
            }
            return sampleCell(floorY, originalY - adjustedY, smoothstep(originalY));
        }

        /**
         * The fade is evaluated before applying the vertical smear to localY.
         */
        public double sampleCell(int floorY, double localY, double fadeY) {
            if (!validY || lastY != floorY) {
                prepareGradients(floorY);
            }
            double localYMinusOne = localY - 1.0D;
            double d000 = xz000 + gy000 * localY;
            double d100 = xz100 + gy100 * localY;
            double d010 = xz010 + gy010 * localYMinusOne;
            double d110 = xz110 + gy110 * localYMinusOne;
            double d001 = xz001 + gy001 * localY;
            double d101 = xz101 + gy101 * localY;
            double d011 = xz011 + gy011 * localYMinusOne;
            double d111 = xz111 + gy111 * localYMinusOne;
            return lerp3(alphaX, fadeY, alphaZ,
                d000, d100, d010, d110, d001, d101, d011, d111);
        }

        private void prepareGradients(int floorY) {
            int xy0 = permutations[(x0 + floorY) & 255];
            int xy1 = permutations[(x1 + floorY) & 255];
            // On adjacent Y cells the four horizontal projections of the shared
            // lattice face are identical. The Y contribution is still evaluated anew.
            boolean ascending = validY && floorY == lastY + 1;
            boolean descending = validY && floorY == lastY - 1;
            if (ascending) {
                xz000 = xz010;
                gy000 = gy010;
                xz100 = xz110;
                gy100 = gy110;
                xz001 = xz011;
                gy001 = gy011;
                xz101 = xz111;
                gy101 = gy111;
            } else {
                if (descending) {
                    xz010 = xz000;
                    gy010 = gy000;
                    xz110 = xz100;
                    gy110 = gy100;
                    xz011 = xz001;
                    gy011 = gy001;
                    xz111 = xz101;
                    gy111 = gy101;
                }
                prepareLower(permutations[((xy0 & 255) + floorZ) & 255],
                    permutations[((xy1 & 255) + floorZ) & 255]);
            }
            if (!descending) {
                prepareUpper(permutations[((xy0 >>> 8) + floorZ) & 255],
                    permutations[((xy1 >>> 8) + floorZ) & 255]);
            }
            lastY = floorY;
            validY = true;
        }

        private void prepareLower(int west, int east) {
            int offset = (west & 15) << 2;
            xz000 = GRADIENTS[offset] * localX + GRADIENTS[offset + 2] * localZ;
            gy000 = GRADIENTS[offset + 1];
            offset = (east & 15) << 2;
            xz100 = GRADIENTS[offset] * localXMinusOne + GRADIENTS[offset + 2] * localZ;
            gy100 = GRADIENTS[offset + 1];
            offset = ((west >>> 8) & 15) << 2;
            xz001 = GRADIENTS[offset] * localX + GRADIENTS[offset + 2] * localZMinusOne;
            gy001 = GRADIENTS[offset + 1];
            offset = ((east >>> 8) & 15) << 2;
            xz101 = GRADIENTS[offset] * localXMinusOne + GRADIENTS[offset + 2] * localZMinusOne;
            gy101 = GRADIENTS[offset + 1];
        }

        private void prepareUpper(int west, int east) {
            int offset = (west & 15) << 2;
            xz010 = GRADIENTS[offset] * localX + GRADIENTS[offset + 2] * localZ;
            gy010 = GRADIENTS[offset + 1];
            offset = (east & 15) << 2;
            xz110 = GRADIENTS[offset] * localXMinusOne + GRADIENTS[offset + 2] * localZ;
            gy110 = GRADIENTS[offset + 1];
            offset = ((west >>> 8) & 15) << 2;
            xz011 = GRADIENTS[offset] * localX + GRADIENTS[offset + 2] * localZMinusOne;
            gy011 = GRADIENTS[offset + 1];
            offset = ((east >>> 8) & 15) << 2;
            xz111 = GRADIENTS[offset] * localXMinusOne + GRADIENTS[offset + 2] * localZMinusOne;
            gy111 = GRADIENTS[offset + 1];
        }
    }

    public static int floor(double value) {
        return (int) Math.floor(value);
    }

    public static double smoothstep(double value) {
        return value * value * value * (value * (value * 6.0D - 15.0D) + 10.0D);
    }

    public static double lerp(double amount, double first, double second) {
        return first + amount * (second - first);
    }

    public static double lerp2(double x, double y, double x0y0, double x1y0, double x0y1, double x1y1) {
        return lerp(y, lerp(x, x0y0, x1y0), lerp(x, x0y1, x1y1));
    }

    public static double lerp3(double x, double y, double z, double d000, double d100, double d010, double d110,
                                double d001, double d101, double d011, double d111) {
        return lerp(z, lerp2(x, y, d000, d100, d010, d110), lerp2(x, y, d001, d101, d011, d111));
    }
}
