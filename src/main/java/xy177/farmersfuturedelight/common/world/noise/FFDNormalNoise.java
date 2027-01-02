package xy177.farmersfuturedelight.common.world.noise;

public final class FFDNormalNoise {
    private static final double SECOND_INPUT_FACTOR = 1.0181268882175227D;

    private final FFDPerlinNoise first;
    private final FFDPerlinNoise second;
    private final double valueFactor;
    private final double maxValue;

    public FFDNormalNoise(FFDXoroshiroRandom random, int firstOctave, double[] amplitudes) {
        first = FFDPerlinNoise.create(random, firstOctave, amplitudes);
        second = FFDPerlinNoise.create(random, firstOctave, amplitudes);
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int i = 0; i < amplitudes.length; i++) {
            if (amplitudes[i] != 0.0D) {
                min = Math.min(min, i);
                max = Math.max(max, i);
            }
        }
        if (min == Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Normal noise needs at least one non-zero amplitude");
        }
        valueFactor = 1.0D / 6.0D / expectedDeviation(max - min);
        maxValue = (first.maxValue() + second.maxValue()) * valueFactor;
    }

    public double sample(double x, double y, double z) {
        return (first.sample(x, y, z) + second.sample(x * SECOND_INPUT_FACTOR, y * SECOND_INPUT_FACTOR,
                z * SECOND_INPUT_FACTOR)) * valueFactor;
    }

    /**
     * A cursor for one exclusively owned density evaluation graph.
     */
    public final class Column {
        private final FFDPerlinNoise.Column primary = first.new Column();
        private final FFDPerlinNoise.Column secondary = second.new Column();
        private final double xzScale;
        private final double yScale;
        private int lastX;
        private int lastZ;
        private boolean sampled;
        private boolean positioned;

        public Column(double xzScale, double yScale) {
            this.xzScale = xzScale;
            this.yScale = yScale;
        }

        public double sample(int x, int y, int z) {
            if (!sampled || x != lastX || z != lastZ) {
                // Aquifer and other sparse point queries may never revisit this column.
                lastX = x;
                lastZ = z;
                sampled = true;
                positioned = false;
                return FFDNormalNoise.this.sample(x * xzScale, y * yScale, z * xzScale);
            }
            if (!positioned) {
                double scaledX = x * xzScale;
                double scaledZ = z * xzScale;
                primary.moveTo(scaledX, scaledZ);
                secondary.moveTo(scaledX * SECOND_INPUT_FACTOR, scaledZ * SECOND_INPUT_FACTOR);
                positioned = true;
            }
            double scaledY = y * yScale;
            return (primary.sample(scaledY) + secondary.sample(scaledY * SECOND_INPUT_FACTOR)) * valueFactor;
        }
    }

    public double maxValue() {
        return maxValue;
    }

    public static double expectedDeviation(int octaveSpan) {
        return 0.1D * (1.0D + 1.0D / (octaveSpan + 1.0D));
    }
}
