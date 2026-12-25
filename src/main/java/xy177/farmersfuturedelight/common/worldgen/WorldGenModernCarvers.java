package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.MathHelper;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeRegistry;

import javax.annotation.Nullable;
import java.util.BitSet;
import java.util.Random;

public final class WorldGenModernCarvers {
    private static final int SOURCE_RANGE = 8;
    private static final int CARVER_RANGE = 4;
    private static final int MAX_DISTANCE = (CARVER_RANGE * 2 - 1) * 16;
    private static final int MIN_Y = -63;
    private static final int MAX_Y = 312;
    private static final int HEIGHT = MAX_Y - MIN_Y + 1;
    private static final int SURFACE_PROTECTION_DEPTH = 4;

    private static final float CAVE_PROBABILITY = 0.15F;
    private static final float EXTRA_CAVE_PROBABILITY = 0.07F;
    private static final float CANYON_PROBABILITY = 0.01F;

    // A 16-chunk flight revisits each mask from four neighboring cave walls.
    // 512 entries keep their bit arrays under 6 MiB, including the center masks.
    static final int MASK_CAPACITY = 512;
    private final SourceSeed caves;
    private final SourceSeed extraCaves;
    private final SourceSeed canyons;
    private final Long2ObjectLinkedOpenHashMap<CarvingMask> carvingMasks =
            new Long2ObjectLinkedOpenHashMap<>(MASK_CAPACITY);

    public WorldGenModernCarvers(long worldSeed) {
        caves = new SourceSeed(worldSeed);
        extraCaves = new SourceSeed(worldSeed + 1L);
        canyons = new SourceSeed(worldSeed + 2L);
    }

    public BitSet generate(int chunkX, int chunkZ, Access access) {
        return applyMask(maskForChunk(chunkX, chunkZ).bits, access);
    }

    private static void carveCaves(BitSet mask, int chunkX, int chunkZ, int sourceX, int sourceZ,
                                   Random random, Random tunnelRandom,
                                   float probability, int minY, int maxY) {
        if (random.nextFloat() > probability) {
            return;
        }
        int caveCount = veryBiasedToBottom(random, 0, 14);
        for (int cave = 0; cave < caveCount; cave++) {
            double x = sourceX * 16 + random.nextInt(16);
            double y = betweenInclusive(random, minY, maxY);
            double z = sourceZ * 16 + random.nextInt(16);
            double horizontalMultiplier = uniform(random, 0.7F, 1.4F);
            double verticalMultiplier = uniform(random, 0.8F, 1.3F);
            double floorLevel = uniform(random, -1.0F, -0.4F);

            int tunnelCount = 1;
            if (random.nextInt(4) == 0) {
                double roomVerticalMultiplier = uniform(random, 0.1F, 0.9F);
                float roomThickness = 1.0F + random.nextFloat() * 6.0F;
                double horizontalRadius = 1.5D + MathHelper.sin(1.5707964F) * roomThickness;
                carveShape(mask, chunkX, chunkZ, x + 1.0D, y, z,
                        horizontalRadius, horizontalRadius * roomVerticalMultiplier,
                    floorLevel, null);
                tunnelCount += random.nextInt(4);
            }

            for (int tunnel = 0; tunnel < tunnelCount; tunnel++) {
                float horizontalRotation = random.nextFloat() * ((float) Math.PI * 2.0F);
                float verticalRotation = (random.nextFloat() - 0.5F) / 4.0F;
                float thickness = caveThickness(random);
                int distance = MAX_DISTANCE - random.nextInt(MAX_DISTANCE / 4);
                carveTunnel(mask, chunkX, chunkZ, tunnelRandom, random.nextLong(), x, y, z,
                        horizontalMultiplier, verticalMultiplier, thickness,
                        horizontalRotation, verticalRotation, 0, distance, 1.0D,
                    floorLevel);
            }
        }
    }

    private static void carveTunnel(BitSet mask, int chunkX, int chunkZ, Random random,
                                    long tunnelSeed, double x, double y, double z,
                                    double horizontalMultiplier, double verticalMultiplier,
                                    float thickness, float horizontalRotation,
                                    float verticalRotation, int step, int distance,
                                    double yScale, double floorLevel) {
        random.setSeed(tunnelSeed);
        int splitPoint = random.nextInt(distance / 2) + distance / 4;
        boolean steep = random.nextInt(6) == 0;
        float verticalDelta = 0.0F;
        float horizontalDelta = 0.0F;

        for (int currentStep = step; currentStep < distance; currentStep++) {
            double horizontalRadius = 1.5D + MathHelper.sin(
                    (float) Math.PI * currentStep / distance) * thickness;
            double verticalRadius = horizontalRadius * yScale;
            float verticalCos = MathHelper.cos(verticalRotation);
            x += MathHelper.cos(horizontalRotation) * verticalCos;
            y += MathHelper.sin(verticalRotation);
            z += MathHelper.sin(horizontalRotation) * verticalCos;
            verticalRotation *= steep ? 0.92F : 0.7F;
            verticalRotation += horizontalDelta * 0.1F;
            horizontalRotation += verticalDelta * 0.1F;
            horizontalDelta *= 0.9F;
            verticalDelta *= 0.75F;
            horizontalDelta += (random.nextFloat() - random.nextFloat())
                    * random.nextFloat() * 2.0F;
            verticalDelta += (random.nextFloat() - random.nextFloat())
                    * random.nextFloat() * 4.0F;

            if (currentStep == splitPoint && thickness > 1.0F) {
                // The parent ends at the split. Draw both independent child inputs
                // before reusing its random stream, so neither branch can affect the other.
                long firstSeed = random.nextLong();
                float firstThickness = random.nextFloat() * 0.5F + 0.5F;
                long secondSeed = random.nextLong();
                float secondThickness = random.nextFloat() * 0.5F + 0.5F;
                carveTunnel(mask, chunkX, chunkZ, random, firstSeed, x, y, z,
                        horizontalMultiplier, verticalMultiplier,
                    firstThickness,
                        horizontalRotation - 1.5707964F, verticalRotation / 3.0F,
                        currentStep, distance, 1.0D, floorLevel);
                carveTunnel(mask, chunkX, chunkZ, random, secondSeed, x, y, z,
                        horizontalMultiplier, verticalMultiplier,
                    secondThickness,
                        horizontalRotation + 1.5707964F, verticalRotation / 3.0F,
                        currentStep, distance, 1.0D, floorLevel);
                return;
            }
            if (random.nextInt(4) == 0) {
                continue;
            }
            if (!canReach(chunkX, chunkZ, x, z, currentStep, distance, thickness)) {
                return;
            }
            carveShape(mask, chunkX, chunkZ, x, y, z,
                horizontalRadius * horizontalMultiplier,
                verticalRadius * verticalMultiplier, floorLevel, null);
        }
    }

    public static float caveThickness(Random random) {
        float thickness = trapezoid(random, 0.0F, 3.0F, 1.0F);
        if (random.nextInt(10) == 0) {
            thickness *= random.nextFloat() * random.nextFloat() * 3.0F + 1.0F;
        }
        return thickness;
    }

    private static void carveCanyon(BitSet mask, int chunkX, int chunkZ, int sourceX, int sourceZ,
                                    Random random, Random tunnelRandom, float[] widthFactors) {
        if (random.nextFloat() > CANYON_PROBABILITY) {
            return;
        }
        double x = sourceX * 16 + random.nextInt(16);
        double y = betweenInclusive(random, 10, 67);
        double z = sourceZ * 16 + random.nextInt(16);
        float horizontalRotation = random.nextFloat() * ((float) Math.PI * 2.0F);
        float verticalRotation = uniform(random, -0.125F, 0.125F);
        float thickness = trapezoid(random, 0.0F, 6.0F, 2.0F);
        int distance = (int) (MAX_DISTANCE * uniform(random, 0.75F, 1.0F));
        carveCanyonTunnel(mask, chunkX, chunkZ, tunnelRandom, widthFactors, random.nextLong(),
            x, y, z, thickness, horizontalRotation, verticalRotation, distance);
    }

    private static void carveCanyonTunnel(BitSet mask, int chunkX, int chunkZ, Random random,
                                          float[] widthFactors, long tunnelSeed, double x,
                                          double y, double z, float thickness,
                                          float horizontalRotation, float verticalRotation,
                                          int distance) {
        random.setSeed(tunnelSeed);
        fillCanyonWidthFactors(random, widthFactors);
        float verticalDelta = 0.0F;
        float horizontalDelta = 0.0F;

        for (int currentStep = 0; currentStep < distance; currentStep++) {
            double horizontalRadius = 1.5D + MathHelper.sin(
                    (float) Math.PI * currentStep / distance) * thickness;
            double verticalRadius = horizontalRadius * 3.0D;
            horizontalRadius *= uniform(random, 0.75F, 1.0F);
            verticalRadius *= uniform(random, 0.75F, 1.0F);
            float verticalCos = MathHelper.cos(verticalRotation);
            x += MathHelper.cos(horizontalRotation) * verticalCos;
            y += MathHelper.sin(verticalRotation);
            z += MathHelper.sin(horizontalRotation) * verticalCos;
            verticalRotation *= 0.7F;
            verticalRotation += horizontalDelta * 0.05F;
            horizontalRotation += verticalDelta * 0.05F;
            horizontalDelta *= 0.8F;
            verticalDelta *= 0.5F;
            horizontalDelta += (random.nextFloat() - random.nextFloat())
                    * random.nextFloat() * 2.0F;
            verticalDelta += (random.nextFloat() - random.nextFloat())
                    * random.nextFloat() * 4.0F;

            if (random.nextInt(4) == 0) {
                continue;
            }
            if (!canReach(chunkX, chunkZ, x, z, currentStep, distance, thickness)) {
                return;
            }
            carveShape(mask, chunkX, chunkZ, x, y, z, horizontalRadius, verticalRadius,
                0.0D, widthFactors);
        }
    }

    private static void fillCanyonWidthFactors(Random random, float[] factors) {
        float factor = 1.0F;
        for (int index = 0; index < factors.length; index++) {
            if (index == 0 || random.nextInt(3) == 0) {
                factor = 1.0F + random.nextFloat() * random.nextFloat();
            }
            factors[index] = factor * factor;
        }
    }

    private static void carveShape(BitSet mask, int chunkX, int chunkZ,
                                   double x, double y, double z, double horizontalRadius,
                                   double verticalRadius, double floorLevel,
                                   @Nullable float[] widthFactors) {
        double centerX = chunkX * 16 + 8.0D;
        double centerZ = chunkZ * 16 + 8.0D;
        double maxDelta = 16.0D + horizontalRadius * 2.0D;
        if (Math.abs(x - centerX) > maxDelta || Math.abs(z - centerZ) > maxDelta) {
            return;
        }

        int chunkMinX = chunkX * 16;
        int chunkMinZ = chunkZ * 16;
        int minX = Math.max(MathHelper.floor(x - horizontalRadius) - chunkMinX - 1, 0);
        int maxX = Math.min(MathHelper.floor(x + horizontalRadius) - chunkMinX, 15);
        int minY = Math.max(MathHelper.floor(y - verticalRadius) - 1, MIN_Y);
        int maxY = Math.min(MathHelper.floor(y + verticalRadius) + 1, MAX_Y);
        int minZ = Math.max(MathHelper.floor(z - horizontalRadius) - chunkMinZ - 1, 0);
        int maxZ = Math.min(MathHelper.floor(z + horizontalRadius) - chunkMinZ, 15);

        for (int localX = minX; localX <= maxX; localX++) {
            int worldX = chunkMinX + localX;
            double normalizedX = (worldX + 0.5D - x) / horizontalRadius;
            for (int localZ = minZ; localZ <= maxZ; localZ++) {
                int worldZ = chunkMinZ + localZ;
                double normalizedZ = (worldZ + 0.5D - z) / horizontalRadius;
                if (normalizedX * normalizedX + normalizedZ * normalizedZ >= 1.0D) {
                    continue;
                }
                for (int worldY = maxY; worldY > minY; worldY--) {
                    double normalizedY = (worldY - 0.5D - y) / verticalRadius;
                    if (!shouldSkip(normalizedX, normalizedY, normalizedZ, worldY,
                        floorLevel, widthFactors)) {
                        mask.set(maskIndex(localX, worldY, localZ));
                    }
                }
            }
        }
    }

    private static boolean shouldSkip(double normalizedX, double normalizedY,
                                      double normalizedZ, int worldY,
                                      double floorLevel, @Nullable float[] widthFactors) {
        if (widthFactors == null) {
            return normalizedY <= floorLevel
                || normalizedX * normalizedX + normalizedY * normalizedY
                + normalizedZ * normalizedZ >= 1.0D;
        }
        int index = worldY - MIN_Y;
        return index < 0 || index >= widthFactors.length
            || (normalizedX * normalizedX + normalizedZ * normalizedZ)
            * widthFactors[index] + normalizedY * normalizedY / 6.0D >= 1.0D;
    }

    public static BitSet applyMask(BitSet mask, Access access) {
        BitSet carvedPositions = new BitSet(mask.length());
        int first = mask.nextSetBit(0);
        if (first < 0) return carvedPositions;
        int bottom = blockYAt(first);
        int top = Math.min(MAX_Y, blockYAt(mask.length() - 1));
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                for (int y = top; y >= bottom; y--) {
                    if (!mask.get(maskIndex(localX, y, localZ))) {
                        continue;
                    }
                    if (y > access.surfaceY(localX, localZ) - SURFACE_PROTECTION_DEPTH) {
                        continue;
                    }
                    IBlockState previous = access.getState(localX, y, localZ);
                    if (VerticalBiomeRegistry.isCarverProtected(previous.getBlock())) {
                        continue;
                    }
                    IBlockState carved = access.carveState(localX, y, localZ);
                    if (carved == null) {
                        continue;
                    }
                    access.setState(localX, y, localZ, carved);
                    carvedPositions.set(maskIndex(localX, y, localZ));
                    if (access.shouldScheduleFluidUpdate()) {
                        access.scheduleFluidUpdate(localX, y, localZ);
                    }
                    if ((previous.getBlock() == Blocks.GRASS
                            || previous.getBlock() == Blocks.MYCELIUM) && y > MIN_Y) {
                        IBlockState below = access.getState(localX, y - 1, localZ);
                        if (below.getBlock() == Blocks.DIRT && !VerticalBiomeRegistry.isCarverProtected(Blocks.DIRT)) {
                            access.setState(localX, y - 1, localZ, previous);
                        }
                    }
                }
            }
        }
        return carvedPositions;
    }

    public CarvingMask maskForChunk(int chunkX, int chunkZ) {
        long key = ((long) chunkX & 0xFFFFFFFFL) | (long) chunkZ << 32;
        synchronized (carvingMasks) {
            CarvingMask cached = carvingMasks.getAndMoveToLast(key);
            if (cached != null) {
                return cached;
            }
        }
        BitSet mask = new BitSet(16 * 16 * HEIGHT);
        CarverRandom sourceRandom = new CarverRandom();
        CarverRandom tunnelRandom = new CarverRandom();
        float[] canyonWidths = new float[384];
        for (int sourceX = chunkX - SOURCE_RANGE; sourceX <= chunkX + SOURCE_RANGE; sourceX++) {
            for (int sourceZ = chunkZ - SOURCE_RANGE; sourceZ <= chunkZ + SOURCE_RANGE; sourceZ++) {
                sourceRandom.setSeed(caves.at(sourceX, sourceZ));
                carveCaves(mask, chunkX, chunkZ, sourceX, sourceZ,
                    sourceRandom, tunnelRandom, CAVE_PROBABILITY, -56, 180);
                sourceRandom.setSeed(extraCaves.at(sourceX, sourceZ));
                carveCaves(mask, chunkX, chunkZ, sourceX, sourceZ,
                    sourceRandom, tunnelRandom, EXTRA_CAVE_PROBABILITY, -56, 47);
                sourceRandom.setSeed(canyons.at(sourceX, sourceZ));
                carveCanyon(mask, chunkX, chunkZ, sourceX, sourceZ,
                    sourceRandom, tunnelRandom, canyonWidths);
            }
        }
        CarvingMask created = new CarvingMask(mask);
        synchronized (carvingMasks) {
            CarvingMask cached = carvingMasks.getAndMoveToLast(key);
            if (cached != null) {
                return cached;
            }
            carvingMasks.put(key, created);
            if (carvingMasks.size() > MASK_CAPACITY) carvingMasks.removeFirst();
            return created;
        }
    }

    public static boolean canReach(int chunkX, int chunkZ, double x, double z,
                                    int currentStep, int totalSteps, float thickness) {
        double offsetX = x - (chunkX * 16 + 8.0D);
        double offsetZ = z - (chunkZ * 16 + 8.0D);
        double remaining = totalSteps - currentStep;
        double radius = thickness + 18.0F;
        return offsetX * offsetX + offsetZ * offsetZ - remaining * remaining
                <= radius * radius;
    }

    public static int veryBiasedToBottom(Random random, int min, int max) {
        return min + random.nextInt(random.nextInt(random.nextInt(max - min + 1) + 1) + 1);
    }

    public static int betweenInclusive(Random random, int min, int max) {
        return min + random.nextInt(max - min + 1);
    }

    public static float uniform(Random random, float min, float max) {
        return min + random.nextFloat() * (max - min);
    }

    public static float trapezoid(Random random, float min, float max, float plateau) {
        float range = max - min;
        float firstSlope = (range - plateau) / 2.0F;
        float secondSlope = range - firstSlope;
        return min + random.nextFloat() * secondSlope + random.nextFloat() * firstSlope;
    }

    // setLargeFeatureSeed draws the same two scales for every source of a given carver.
    private static final class SourceSeed {
        private final long base, xScale, zScale;

        private SourceSeed(long base) {
            this.base = base;
            Random random = new Random(base);
            xScale = random.nextLong();
            zScale = random.nextLong();
        }

        private long at(int x, int z) {
            return x * xScale ^ z * zScale ^ base;
        }
    }

    // The mask invocation owns both streams, including every recursive branch.
    // Keep Random's bounded draws and signed nextLong composition. Carvers never use Gaussian draws.
    private static final class CarverRandom extends Random {
        private static final long serialVersionUID = 1L;
        private static final long MULTIPLIER = 0x5DEECE66DL;
        private static final long MASK = (1L << 48) - 1;
        private long state;

        private CarverRandom() {
            super(0L);
        }

        @Override
        public void setSeed(long seed) {
            state = (seed ^ MULTIPLIER) & MASK;
        }

        @Override
        protected int next(int bits) {
            state = (state * MULTIPLIER + 0xBL) & MASK;
            return (int) (state >>> (48 - bits));
        }
    }

    public static int maskIndex(int localX, int y, int localZ) {
        return ((y - MIN_Y) * 16 + localZ) * 16 + localX;
    }

    public static int localXAt(int maskIndex) {
        return maskIndex & 15;
    }

    public static int localZAt(int maskIndex) {
        return maskIndex >> 4 & 15;
    }

    public static int blockYAt(int maskIndex) {
        return (maskIndex >> 8) + MIN_Y;
    }

    public static final class CarvingMask {
        private final BitSet bits;
        private int[][] edgeEntries;

        private CarvingMask(BitSet bits) {
            this.bits = bits;
        }

        public boolean contains(int localX, int y, int localZ) {
            return y >= MIN_Y && y <= MAX_Y
                    && bits.get(maskIndex(localX & 15, y, localZ & 15));
        }

        public synchronized int[] edgeEntries(int edge, boolean xAxis) {
            if (edgeEntries == null) {
                edgeEntries = new int[4][];
            }
            int cacheIndex = (xAxis ? 0 : 1) * 2 + (edge & 1);
            if (edgeEntries[cacheIndex] == null) {
                IntArrayList values = new IntArrayList();
                int fixed = edge & 15;
                int first = bits.nextSetBit(0);
                int bottom = first < 0 ? MAX_Y + 1 : blockYAt(first);
                int top = blockYAt(bits.length() - 1);
                for (int offset = 0; offset < 16; offset++) {
                    for (int y = bottom; y <= top; y++) {
                        int localX = xAxis ? fixed : offset;
                        int localZ = xAxis ? offset : fixed;
                        if (bits.get(maskIndex(localX, y, localZ))) {
                            values.add((offset << 9) | (y - MIN_Y));
                        }
                    }
                }
                edgeEntries[cacheIndex] = values.toIntArray();
            }
            return edgeEntries[cacheIndex];
        }
    }

    public interface Access {
        IBlockState getState(int localX, int y, int localZ);

        void setState(int localX, int y, int localZ, IBlockState state);

        @Nullable
        IBlockState carveState(int localX, int y, int localZ);

        boolean shouldScheduleFluidUpdate();

        void scheduleFluidUpdate(int localX, int y, int localZ);

        int surfaceY(int localX, int localZ);
    }
}
