package xy177.farmersfuturedelight.common.world.noise;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public final class FFDXoroshiroRandom {
    private static final long ZERO_SEED_LOW = -7046029254386353131L;
    private static final long ZERO_SEED_HIGH = 7640891576956012809L;
    private long seedLow;
    private long seedHigh;

    public FFDXoroshiroRandom(long seed) {
        this(FFDSeed128.upgrade(seed));
    }

    FFDXoroshiroRandom(FFDSeed128 seed) {
        this(seed.low, seed.high);
    }

    FFDXoroshiroRandom(long seedLow, long seedHigh) {
        this.seedLow = seedLow;
        this.seedHigh = seedHigh;
        if ((seedLow | seedHigh) == 0L) {
            this.seedLow = ZERO_SEED_LOW;
            this.seedHigh = ZERO_SEED_HIGH;
        }
    }

    private static long output(long low, long high) {
        return Long.rotateLeft(low + high, 17) + low;
    }

    private static float floatValue(long bits) {
        return (bits >>> 40) * 0x1.0p-24F;
    }

    public int nextInt() {
        return (int) nextLong();
    }

    public int nextInt(int bound) {
        if (bound <= 0) {
            throw new IllegalArgumentException("Bound must be positive");
        }
        long randomBits = Integer.toUnsignedLong(nextInt());
        long multiplied = randomBits * bound;
        long fractional = multiplied & 0xFFFFFFFFL;
        if (fractional < bound) {
            int unbiasedStart = Integer.remainderUnsigned(~bound + 1, bound);
            while (fractional < Integer.toUnsignedLong(unbiasedStart)) {
                randomBits = Integer.toUnsignedLong(nextInt());
                multiplied = randomBits * bound;
                fractional = multiplied & 0xFFFFFFFFL;
            }
        }
        return (int) (multiplied >>> 32);
    }

    public double nextDouble() {
        return (nextLong() >>> 11) * 0x1.0p-53;
    }

    public long nextLong() {
        long low = seedLow;
        long high = seedHigh;
        long result = output(low, high);
        high ^= low;
        seedLow = Long.rotateLeft(low, 49) ^ high ^ high << 21;
        seedHigh = Long.rotateLeft(high, 28);
        return result;
    }

    public float nextFloat() {
        return floatValue(nextLong());
    }

    public boolean nextBoolean() {
        return (nextLong() & 1L) != 0L;
    }

    public void consume(int count) {
        for (int i = 0; i < count; i++) {
            nextLong();
        }
    }

    public FFDXoroshiroRandom fork() {
        return new FFDXoroshiroRandom(nextLong(), nextLong());
    }

    public PositionalFactory forkPositional() {
        return new PositionalFactory(nextLong(), nextLong());
    }

    public static final class PositionalFactory {
        private final long seedLow;
        private final long seedHigh;

        private PositionalFactory(long seedLow, long seedHigh) {
            this.seedLow = seedLow;
            this.seedHigh = seedHigh;
        }

        public FFDXoroshiroRandom fromHashOf(String name) {
            FFDSeed128 hash = hash(name);
            return new FFDXoroshiroRandom(hash.xor(seedLow, seedHigh));
        }

        public FFDXoroshiroRandom fromSeed(long seed) {
            return new FFDXoroshiroRandom(seed ^ seedLow, seed ^ seedHigh);
        }

        public FFDXoroshiroRandom at(int x, int y, int z) {
            return new FFDXoroshiroRandom(lowAt(x, y, z), seedHigh);
        }

        /**
         * Exactly at(x, y, z).nextFloat() when the caller never needs the second draw.
         */
        public float firstFloatAt(int x, int y, int z) {
            long low = lowAt(x, y, z);
            return floatValue((low | seedHigh) == 0L
                ? output(ZERO_SEED_LOW, ZERO_SEED_HIGH) : output(low, seedHigh));
        }

        private long lowAt(int x, int y, int z) {
            long positionalSeed = (x * 3129871L) ^ (long) z * 116129781L ^ y;
            positionalSeed = positionalSeed * positionalSeed * 42317861L + positionalSeed * 11L;
            return (positionalSeed >> 16) ^ seedLow;
        }

        public static FFDSeed128 hash(String name) {
            try {
                byte[] bytes = MessageDigest.getInstance("MD5").digest(name.getBytes(StandardCharsets.UTF_8));
                ByteBuffer buffer = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN);
                return new FFDSeed128(buffer.getLong(), buffer.getLong());
            } catch (NoSuchAlgorithmException exception) {
                throw new IllegalStateException("MD5 is unavailable", exception);
            }
        }
    }
}
