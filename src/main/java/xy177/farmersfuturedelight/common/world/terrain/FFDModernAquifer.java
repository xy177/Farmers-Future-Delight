package xy177.farmersfuturedelight.common.world.terrain;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import xy177.farmersfuturedelight.common.world.noise.FFDXoroshiroRandom;

import javax.annotation.Nullable;
import java.util.function.IntBinaryOperator;

public final class FFDModernAquifer {
    private static final int WAY_BELOW_MIN_Y = -4064;
    private static final int LAVA_LEVEL = -54;
    private static final int LOCATION_PRESENT = 1 << 21;
    private static final int ANCHOR_PRESENT = 1 << 22;
    private static final int STATUS_SHIFT = 23;
    private static final int CENTER_GRID_WIDTH = 3;
    private static final int CENTER_GRID_PLANE = CENTER_GRID_WIDTH * CENTER_GRID_WIDTH;
    // The 16-block horizontal spacing gives three center cells along each chunk axis.
    // Keep the original X/Y/Z visit order for equal nearest-center distances.
    private static final int[] CENTER_OFFSETS = {0, 3, 9, 12, 18, 21, 1, 4, 10, 13, 19, 22};
    private static final long GLOBAL_WATER = fluidStatus(FFDModernWorldgenData.SEA_LEVEL, false);
    private static final long GLOBAL_LAVA = fluidStatus(LAVA_LEVEL, true);
    private static final int POSITIVE_SIMILARITY_LIMIT = 25;
    private static final int FLOWING_UPDATE_DISTANCE = 144 - 100;
    private static final double[] POSITIVE_SIMILARITIES = new double[POSITIVE_SIMILARITY_LIMIT];
    private static final int[][] SURFACE_OFFSETS = {
            {0, 0}, {-2, -1}, {-1, -1}, {0, -1}, {1, -1}, {-3, 0}, {-2, 0}, {-1, 0}, {1, 0},
            {-2, 1}, {-1, 1}, {0, 1}, {1, 1}
    };

    private static final int SURFACE_MIN_X, SURFACE_MAX_X, SURFACE_MIN_Z, SURFACE_MAX_Z;

    static {
        int minCenterY = gridY(FFDModernWorldgenData.MIN_Y + 1) - 1;
        int maxCenterY = gridY(FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT + 1) + 1;
        if ((maxCenterY - minCenterY) * 12 + 8 > 511) {
            throw new IllegalStateException("Modern aquifer height exceeds the packed center range");
        }
        for (int i = 0; i < POSITIVE_SIMILARITIES.length; ++i) {
            POSITIVE_SIMILARITIES[i] = similarity(0, i);
        }
        int minX = 0, maxX = 0, minZ = 0, maxZ = 0;
        for (int[] offset : SURFACE_OFFSETS) {
            minX = Math.min(minX, offset[0]);
            maxX = Math.max(maxX, offset[0]);
            minZ = Math.min(minZ, offset[1]);
            maxZ = Math.max(maxZ, offset[1]);
        }
        SURFACE_MIN_X = minX * 4;
        SURFACE_MAX_X = maxX * 4;
        SURFACE_MIN_Z = minZ * 4;
        SURFACE_MAX_Z = maxZ * 4;
    }

    private final IntBinaryOperator surfaceSampler;
    private final FFDNoiseRouter router;
    private final FFDXoroshiroRandom.PositionalFactory randomFactory;

    private final int centerCount;
    private final int centerOriginX, centerOriginY, centerOriginZ;
    // The horizontal part of each distance key (including its reverse ordinal)
    // is stored above the nine-bit local Y of the center.
    private final int[] distanceCenters = new int[CENTER_OFFSETS.length];
    private final int surfaceX, surfaceZ, surfaceWidth, surfaceDepth;
    private final int[] preliminarySurfaceCache;
    private final long[] surfaceKnown;
    private final double[] barrierNoise = new double[1];
    // Local X:6, Z:6, Y:9, two validity bits, then a full signed level and fluid type.
    private long[] centers;
    private int distanceBase = -1;
    private int distanceX, distanceZ;
    private int distanceAnchorStartY;
    private final int minGridX;
    private final int minGridY;
    private final int minGridZ;
    private final int skipSamplingAboveY;
    private boolean shouldScheduleFluidUpdate;

    public FFDModernAquifer(FFDModernWorldgenData data, int chunkX, int chunkZ) {
        this(data, chunkX, chunkZ, data::preliminarySurfaceLevel);
    }

    public FFDModernAquifer(FFDModernWorldgenData data, int chunkX, int chunkZ,
                            IntBinaryOperator surfaceSampler) {
        this.surfaceSampler = surfaceSampler;
        router = data.router();
        randomFactory = data.aquiferFactory();
        int minBlockX = chunkX << 4;
        int minBlockZ = chunkZ << 4;
        int maxBlockX = minBlockX + 15;
        int maxBlockZ = minBlockZ + 15;
        minGridX = gridX(minBlockX - 5);
        int maxGridX = gridX(maxBlockX - 5) + 1;
        minGridY = gridY(FFDModernWorldgenData.MIN_Y + 1) - 1;
        int maxGridY = gridY(FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT + 1) + 1;
        minGridZ = gridZ(minBlockZ - 5);
        int maxGridZ = gridZ(maxBlockZ - 5) + 1;
        centerOriginX = fromGridX(minGridX, 0);
        centerOriginY = fromGridY(minGridY, 0);
        centerOriginZ = fromGridZ(minGridZ, 0);

        int maxSurface = Integer.MIN_VALUE;
        int minSampleX = centerOriginX;
        int minSampleZ = centerOriginZ;
        int maxSampleX = fromGridX(maxGridX, 9);
        int maxSampleZ = fromGridZ(maxGridZ, 9);
        // Every center lies in this rectangle. The surface probes displace it by whole
        // chunks, or four samples at the aquifer's quarter resolution.
        surfaceX = (minSampleX >> 2) + SURFACE_MIN_X;
        surfaceZ = (minSampleZ >> 2) + SURFACE_MIN_Z;
        surfaceWidth = (maxSampleX >> 2) + SURFACE_MAX_X - surfaceX + 1;
        surfaceDepth = (maxSampleZ >> 2) + SURFACE_MAX_Z - surfaceZ + 1;
        preliminarySurfaceCache = new int[surfaceWidth * surfaceDepth];
        surfaceKnown = new long[(preliminarySurfaceCache.length + 63) >>> 6];
        for (int z = minSampleZ; z <= maxSampleZ; z += 4) {
            for (int x = minSampleX; x <= maxSampleX; x += 4) {
                maxSurface = Math.max(maxSurface, preliminarySurfaceLevel(x, z));
            }
        }
        int skipGridY = gridY(maxSurface + 8 + 12) + 1;
        skipSamplingAboveY = fromGridY(skipGridY, 11) - 1;
        // A query above the skip height does not visit any centers. Include the last query's upper neighbor.
        int highestCenterY = Math.min(maxGridY, gridY(Math.min(skipSamplingAboveY,
            FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT - 1) + 1) + 1);
        centerCount = skipSamplingAboveY < LAVA_LEVEL ? 0
            : CENTER_GRID_PLANE * (highestCenterY - minGridY + 1);
    }

    private static int localCenterX(int location) {
        return location & 63;
    }

    private static int localCenterY(int location) {
        return (location >>> 12) & 511;
    }

    private static int localCenterZ(int location) {
        return (location >>> 6) & 63; }

    public static long globalFluid(int y) {
        return y < LAVA_LEVEL ? GLOBAL_LAVA : GLOBAL_WATER;
    }

    public boolean shouldScheduleFluidUpdate() {
        return shouldScheduleFluidUpdate;
    }

    static long fluidStatus(int level, boolean lava) {
        // Zero is reserved for an unsampled status, including when the actual fluid level is zero.
        return ((long) level & 0xffffffffL) << 2 | 2L | (lava ? 1L : 0L);
    }

    static int fluidLevel(long fluid) {
        return (int) (fluid >>> 2);
    }

    static boolean isLava(long fluid) {
        return (fluid & 1L) != 0;
    }

    static IBlockState fluidAt(long fluid, int y) {
        return y < fluidLevel(fluid) ? (isLava(fluid) ? FluidStates.LAVA : FluidStates.WATER) : FluidStates.AIR;
    }

    /**
     * Nonpositive density always produces unscheduled air from this Y upwards.
     */
    public int dryAirFromY() {
        return Math.max(skipSamplingAboveY + 1, FFDModernWorldgenData.SEA_LEVEL);
    }

    @Nullable
    public IBlockState computeSubstance(int x, int y, int z, double density) {
        if (density > 0.0D) {
            shouldScheduleFluidUpdate = false;
            return null;
        }
        if (y < LAVA_LEVEL) {
            shouldScheduleFluidUpdate = false;
            return FluidStates.LAVA;
        }
        if (y > skipSamplingAboveY) {
            shouldScheduleFluidUpdate = false;
            return fluidAt(GLOBAL_WATER, y);
        }
        return substanceFromCenters(x, y, z, density);
    }

    // Keep the three common exits small enough to inline in the density sweep.
    @Nullable
    private IBlockState substanceFromCenters(int x, int y, int z, double density) {
        if (distanceBase < 0 || x != distanceX || z != distanceZ
            || y < distanceAnchorStartY || y - distanceAnchorStartY >= 12) {
            int anchorY = gridY(y + 1);
            int anchorX = gridX(x - 5);
            int anchorZ = gridZ(z - 5);
            int base = index(anchorX, anchorY - 1, anchorZ);
            long[] records = centerRecords();
            if ((records[base] & ANCHOR_PRESENT) == 0) initializeAnchor(records, base, anchorX, anchorY, anchorZ);
            int localX = x - centerOriginX;
            int localZ = z - centerOriginZ;
            prepareDistances(records, base, x, z, localX, localZ);
            distanceBase = base;
            distanceX = x;
            distanceZ = z;
            distanceAnchorStartY = fromGridY(anchorY, 0) - 1;
        }
        int base = distanceBase;
        // The 12 centers fit in four bits. Reverse the ordinal so a later center
        // wins an equal distance, exactly as in the original <= comparisons.
        int firstKey = Integer.MAX_VALUE;
        int secondKey = Integer.MAX_VALUE;
        int thirdKey = Integer.MAX_VALUE;
        int fourthKey = Integer.MAX_VALUE;
        int localY = y - centerOriginY;
        for (int i = 0; i < CENTER_OFFSETS.length; ++i) {
            int center = distanceCenters[i];
            int dy = (center & 511) - localY;
            int candidate = (center >>> 9) + (dy * dy << 4);
            if (candidate >= fourthKey) continue;
            int next = Math.max(firstKey, candidate);
            firstKey = Math.min(firstKey, candidate);
            candidate = Math.max(secondKey, next);
            secondKey = Math.min(secondKey, next);
            next = Math.max(thirdKey, candidate);
            thirdKey = Math.min(thirdKey, candidate);
            fourthKey = Math.min(fourthKey, next);
        }

        int firstDistance = firstKey >>> 4;
        int secondDistance = secondKey >>> 4;
        int firstIndex = base + CENTER_OFFSETS[15 - (firstKey & 15)];
        int secondIndex = base + CENTER_OFFSETS[15 - (secondKey & 15)];
        long first = status(firstIndex);
        int difference12 = secondDistance - firstDistance;
        IBlockState actualFluid = fluidAt(first, y);
        if (difference12 >= POSITIVE_SIMILARITY_LIMIT) {
            shouldScheduleFluidUpdate = difference12 <= FLOWING_UPDATE_DISTANCE
                && first != status(secondIndex);
            return actualFluid;
        }
        if (y == LAVA_LEVEL && actualFluid == FluidStates.WATER) {
            shouldScheduleFluidUpdate = true;
            return actualFluid;
        }

        double similarity12 = POSITIVE_SIMILARITIES[difference12];
        long second = status(secondIndex);
        barrierNoise[0] = Double.NaN;
        if (first != second && density + similarity12 * pressure(x, y, z, barrierNoise, first, second) > 0.0D) {
            shouldScheduleFluidUpdate = false;
            return null;
        }
        int thirdDistance = thirdKey >>> 4;
        int difference13 = thirdDistance - firstDistance;
        int difference23 = thirdDistance - secondDistance;
        // Both third-center pressure tests are then inactive. If the pair already
        // schedules a tick, or every later center is beyond tick range, its status is immaterial.
        if (difference23 > FLOWING_UPDATE_DISTANCE
            || first != second && difference23 >= POSITIVE_SIMILARITY_LIMIT) {
            shouldScheduleFluidUpdate = first != second;
            return actualFluid;
        }
        int thirdIndex = base + CENTER_OFFSETS[15 - (thirdKey & 15)];
        long third = status(thirdIndex);
        if (first != third && difference13 < POSITIVE_SIMILARITY_LIMIT
            && density + similarity12 * POSITIVE_SIMILARITIES[difference13]
            * pressure(x, y, z, barrierNoise, first, third) > 0.0D) {
            shouldScheduleFluidUpdate = false;
            return null;
        }
        if (second != third && difference23 < POSITIVE_SIMILARITY_LIMIT
            && density + similarity12 * POSITIVE_SIMILARITIES[difference23]
            * pressure(x, y, z, barrierNoise, second, third) > 0.0D) {
            shouldScheduleFluidUpdate = false;
            return null;
        }
        shouldScheduleFluidUpdate = first != second
            || difference23 <= FLOWING_UPDATE_DISTANCE && second != third
            || difference13 <= FLOWING_UPDATE_DISTANCE && first != third
            || difference13 <= FLOWING_UPDATE_DISTANCE
            && (fourthKey >>> 4) - firstDistance <= FLOWING_UPDATE_DISTANCE
            && first != status(base + CENTER_OFFSETS[15 - (fourthKey & 15)]);
        return actualFluid;
    }

    private void prepareDistances(long[] records, int base, int x, int z, int localX, int localZ) {
        if (distanceBase >= 0 && x == distanceX && z == distanceZ) {
            // The X/Y/Z visitation order groups three two-center Y planes for
            // each X. Adjacent anchors share two planes, with ordinals shifted by two.
            if (base == distanceBase + CENTER_GRID_PLANE) {
                for (int start = 0; start < CENTER_OFFSETS.length; start += 6) {
                    for (int i = start; i < start + 4; ++i) {
                        distanceCenters[i] = distanceCenters[i + 2] + (2 << 9);
                    }
                    rememberDistances(records, base, localX, localZ, start + 4, start + 6);
                }
                return;
            }
            if (base == distanceBase - CENTER_GRID_PLANE) {
                for (int start = 0; start < CENTER_OFFSETS.length; start += 6) {
                    for (int i = start + 5; i >= start + 2; --i) {
                        distanceCenters[i] = distanceCenters[i - 2] - (2 << 9);
                    }
                    rememberDistances(records, base, localX, localZ, start, start + 2);
                }
                return;
            }
        }
        rememberDistances(records, base, localX, localZ, 0, CENTER_OFFSETS.length);
    }

    public static void insertClosest(int index, int distance, int[] closest, int[] distances) {
        for (int i = 0; i < distances.length; i++) {
            if (distances[i] < distance) {
                continue;
            }
            for (int move = distances.length - 1; move > i; move--) {
                distances[move] = distances[move - 1];
                closest[move] = closest[move - 1];
            }
            distances[i] = distance;
            closest[i] = index;
            return;
        }
    }

    private void rememberDistances(long[] records, int base, int localX, int localZ, int from, int to) {
        for (int i = from; i < to; ++i) {
            int location = (int) records[base + CENTER_OFFSETS[i]];
            int dx = localCenterX(location) - localX;
            int dz = localCenterZ(location) - localZ;
            int horizontalKey = ((dx * dx + dz * dz) << 4) | (15 - i);
            distanceCenters[i] = (horizontalKey << 9) | localCenterY(location);
        }
    }

    private void initializeAnchor(long[] records, int base, int anchorX, int anchorY, int anchorZ) {
        int cursor = 0;
        for (int x = anchorX; x <= anchorX + 1; x++) {
            for (int y = anchorY - 1; y <= anchorY + 1; y++) {
                for (int z = anchorZ; z <= anchorZ + 1; z++) {
                    ensureLocation(records, base + CENTER_OFFSETS[cursor++], x, y, z);
                }
            }
        }
        records[base] |= ANCHOR_PRESENT;
    }

    public void ensureLocation(int index, int gridX, int gridY, int gridZ) {
        ensureLocation(centerRecords(), index, gridX, gridY, gridZ);
    }

    private void ensureLocation(long[] records, int index, int gridX, int gridY, int gridZ) {
        if ((records[index] & LOCATION_PRESENT) != 0) return;
        FFDXoroshiroRandom random = randomFactory.at(gridX, gridY, gridZ);
        records[index] |= packLocation(fromGridX(gridX, random.nextInt(10)),
            fromGridY(gridY, random.nextInt(9)), fromGridZ(gridZ, random.nextInt(10)));
    }

    public int randomizedSurfaceLevel(int x, int y, int z, int lowestSurface) {
        int cellX = Math.floorDiv(x, 16);
        int cellY = Math.floorDiv(y, 40);
        int cellZ = Math.floorDiv(z, 16);
        int middleY = cellY * 40 + 20;
        double spread = router.fluidLevelSpread.sample(cellX, cellY, cellZ) * 10.0D;
        int quantized = (int) Math.floor(spread / 3.0D) * 3;
        return Math.min(lowestSurface, middleY + quantized);
    }

    private long[] centerRecords() {
        if (centers == null) centers = new long[centerCount];
        return centers;
    }

    private int packLocation(int x, int y, int z) {
        return LOCATION_PRESENT | (y - centerOriginY) << 12 | (z - centerOriginZ) << 6 | (x - centerOriginX);
    }

    public long status(int index) {
        long center = centers[index];
        long cached = center >>> STATUS_SHIFT;
        if (cached == 0) {
            int location = (int) center;
            cached = computeFluid(centerOriginX + localCenterX(location), centerOriginY + localCenterY(location),
                centerOriginZ + localCenterZ(location));
            centers[index] = center | cached << STATUS_SHIFT;
        }
        return cached;
    }

    public long computeFluid(int x, int y, int z) {
        long global = globalFluid(y);
        int lowestSurface = Integer.MAX_VALUE;
        int topOfCell = y + 12;
        int bottomOfCell = y - 12;
        boolean centerUnderGlobalFluid = false;
        for (int[] offset : SURFACE_OFFSETS) {
            int sampleX = x + offset[0] * 16;
            int sampleZ = z + offset[1] * 16;
            int preliminarySurface = preliminarySurfaceLevel(sampleX, sampleZ);
            int adjustedSurface = preliminarySurface + 8;
            boolean center = offset[0] == 0 && offset[1] == 0;
            if (center && bottomOfCell > adjustedSurface) {
                return global;
            }
            boolean aboveSurface = topOfCell > adjustedSurface;
            if ((aboveSurface || center) && adjustedSurface < FFDModernWorldgenData.SEA_LEVEL) {
                if (center) {
                    centerUnderGlobalFluid = true;
                }
                if (aboveSurface) {
                    return globalFluid(adjustedSurface);
                }
            }
            lowestSurface = Math.min(lowestSurface, preliminarySurface);
        }
        int level = computeSurfaceLevel(x, y, z, global, lowestSurface, centerUnderGlobalFluid);
        return fluidStatus(level, computeFluidType(x, y, z, global, level));
    }

    public int computeSurfaceLevel(int x, int y, int z, long global, int lowestSurface,
                                    boolean centerUnderGlobalFluid) {
        double partiallyFlooded;
        double fullyFlooded;
        if (router.erosion.sample(x, y, z) < -0.225F && router.depth.sample(x, y, z) > 0.9F) {
            partiallyFlooded = -1.0D;
            fullyFlooded = -1.0D;
        } else {
            int distanceBelowSurface = lowestSurface + 8 - y;
            double factor = centerUnderGlobalFluid ? clampedMap(distanceBelowSurface, 0.0D, 64.0D, 1.0D, 0.0D) : 0.0D;
            double floodedness = clamp(router.fluidLevelFloodedness.sample(x, y, z), -1.0D, 1.0D);
            double fullyThreshold = map(factor, 1.0D, 0.0D, -0.3D, 0.8D);
            double partiallyThreshold = map(factor, 1.0D, 0.0D, -0.8D, 0.4D);
            partiallyFlooded = floodedness - partiallyThreshold;
            fullyFlooded = floodedness - fullyThreshold;
        }
        if (fullyFlooded > 0.0D) {
            return fluidLevel(global);
        }
        return partiallyFlooded > 0.0D ? randomizedSurfaceLevel(x, y, z, lowestSurface) : WAY_BELOW_MIN_Y;
    }

    public boolean computeFluidType(int x, int y, int z, long global, int level) {
        boolean lavaType = isLava(global);
        if (level <= -10 && level != WAY_BELOW_MIN_Y && !lavaType) {
            double lava = router.lava.sample(Math.floorDiv(x, 64), Math.floorDiv(y, 40), Math.floorDiv(z, 64));
            if (Math.abs(lava) > 0.3D) {
                lavaType = true;
            }
        }
        return lavaType;
    }

    public double pressure(int x, int y, int z, double[] barrierNoise, long first, long second) {
        int firstLevel = fluidLevel(first);
        int secondLevel = fluidLevel(second);
        if (((first ^ second) & 1L) != 0 && y < firstLevel && y < secondLevel) {
            return 2.0D;
        }
        int levelDifference = Math.abs(firstLevel - secondLevel);
        if (levelDifference == 0) {
            return 0.0D;
        }
        double averageLevel = 0.5D * (firstLevel + secondLevel);
        double aboveAverage = y + 0.5D - averageLevel;
        double distanceFromEdge = levelDifference / 2.0D - Math.abs(aboveAverage);
        double center;
        double gradient;
        if (aboveAverage > 0.0D) {
            center = distanceFromEdge;
            gradient = center > 0.0D ? center / 1.5D : center / 2.5D;
        } else {
            center = 3.0D + distanceFromEdge;
            gradient = center > 0.0D ? center / 3.0D : center / 10.0D;
        }
        double noise;
        if (gradient < -2.0D || gradient > 2.0D) {
            noise = 0.0D;
        } else {
            if (Double.isNaN(barrierNoise[0])) {
                barrierNoise[0] = router.barrier.sample(x, y, z);
            }
            noise = barrierNoise[0];
        }
        return 2.0D * (noise + gradient);
    }

    public int preliminarySurfaceLevel(int x, int z) {
        int dx = (x >> 2) - surfaceX;
        int dz = (z >> 2) - surfaceZ;
        if (dx < 0 || dz < 0 || dx >= surfaceWidth || dz >= surfaceDepth)
            return surfaceSampler.applyAsInt(x & ~3, z & ~3);
        int index = dz * surfaceWidth + dx;
        int word = index >>> 6;
        long bit = 1L << index;
        if ((surfaceKnown[word] & bit) == 0) {
            preliminarySurfaceCache[index] = surfaceSampler.applyAsInt(x & ~3, z & ~3);
            surfaceKnown[word] |= bit;
        }
        return preliminarySurfaceCache[index];
    }

    public int index(int gridX, int gridY, int gridZ) {
        int x = gridX - minGridX;
        int y = gridY - minGridY;
        int z = gridZ - minGridZ;
        return y * CENTER_GRID_PLANE + z * CENTER_GRID_WIDTH + x;
    }

    public static double similarity(int firstDistance, int secondDistance) {
        return 1.0D - (secondDistance - firstDistance) / 25.0D;
    }

    public static int gridX(int block) {
        return block >> 4;
    }

    public static int gridY(int block) {
        return Math.floorDiv(block, 12);
    }

    public static int gridZ(int block) {
        return block >> 4;
    }

    public static int fromGridX(int grid, int offset) {
        return (grid << 4) + offset;
    }

    public static int fromGridY(int grid, int offset) {
        return grid * 12 + offset;
    }

    public static int fromGridZ(int grid, int offset) {
        return (grid << 4) + offset;
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public static double clampedMap(double value, double fromMin, double fromMax, double toMin, double toMax) {
        return map(clamp(value, Math.min(fromMin, fromMax), Math.max(fromMin, fromMax)),
                fromMin, fromMax, toMin, toMax);
    }

    public static double map(double value, double fromMin, double fromMax, double toMin, double toMax) {
        return toMin + (value - fromMin) / (fromMax - fromMin) * (toMax - toMin);
    }

    private static final class FluidStates {
        static final IBlockState WATER = Blocks.WATER.getDefaultState();
        static final IBlockState LAVA = Blocks.LAVA.getDefaultState();
        static final IBlockState AIR = Blocks.AIR.getDefaultState();
    }
}
