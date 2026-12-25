package xy177.farmersfuturedelight.common.worldgen;

import com.google.common.base.Optional;
import it.unimi.dsi.fastutil.chars.CharArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import xy177.farmersfuturedelight.common.FFDCompat;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.FFDMapIterators;
import xy177.farmersfuturedelight.common.block.BlockAmethystCluster;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.world.noise.FFDLegacyNormalNoise;

import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;

public final class WorldGenAmethystGeodes {
    private static final int SCAN_RADIUS = 16;
    private static final int INVALID_BLOCK_THRESHOLD = 1;
    private static final double FILLING = 1.7D;
    private static final double INNER_LAYER = 2.2D;
    private static final double MIDDLE_LAYER = 3.2D;
    private static final double OUTER_LAYER = 4.2D;
    private static final double BASE_CRACK_SIZE = 2.0D;
    private static final int CRACK_POINT_OFFSET = 2;
    private static final double NOISE_MULTIPLIER = 0.05D;
    private static final long FEATURE_SALT = 0x4F9939F508L;
    private static final int SHAPE_CACHE_SIZE = 16;
    private static final int CAVITY = 0, CRACK = 1, AMETHYST = 2, CALCITE = 3, BASALT = 4;

    private final long worldSeed;
    private final long xSeed;
    private final long zSeed;
    private final FFDLegacyNormalNoise shapeNoise;
    private final IBlockState amethystBlock;
    private final IBlockState buddingAmethyst;
    private final IBlockState calcite;
    private final IBlockState smoothBasalt;
    private final IBlockState[] crystals;
    private final Long2ObjectLinkedOpenHashMap<GeodeShape> shapes =
        new Long2ObjectLinkedOpenHashMap<>(SHAPE_CACHE_SIZE);

    public WorldGenAmethystGeodes(long worldSeed) {
        this.worldSeed = worldSeed;
        Random seedRandom = new Random(worldSeed);
        xSeed = odd(seedRandom.nextLong());
        zSeed = odd(seedRandom.nextLong());
        shapeNoise = new FFDLegacyNormalNoise(worldSeed);
        amethystBlock = resolve(FFDBlocks.AMETHYST_BLOCK, "amethyst_block");
        buddingAmethyst = resolve(FFDBlocks.BUDDING_AMETHYST, "budding_amethyst");
        calcite = resolve(FFDBlocks.CALCITE, "calcite");
        smoothBasalt = resolve(FFDBlocks.SMOOTH_BASALT, "smooth_basalt");
        crystals = new IBlockState[] {
                resolve(FFDBlocks.SMALL_AMETHYST_BUD, "small_amethyst_bud"),
                resolve(FFDBlocks.MEDIUM_AMETHYST_BUD, "medium_amethyst_bud"),
                resolve(FFDBlocks.LARGE_AMETHYST_BUD, "large_amethyst_bud"),
                resolve(FFDBlocks.AMETHYST_CLUSTER, "amethyst_cluster")
        };
    }

    public void generateChunk(int targetChunkX, int targetChunkZ, Access access) {
        generateChunk(targetChunkX, targetChunkZ, access, FFDConfig.amethystGeodeMinY,
                FFDConfig.amethystGeodeMaxY, true);
    }

    public void generateChunk(int targetChunkX, int targetChunkZ, Access access,
                              int minimumY, int maximumY, boolean validatePoints) {
        if (!hasRequiredBlocks()) {
            return;
        }
        for (int sourceChunkX = targetChunkX - 1; sourceChunkX <= targetChunkX + 1; sourceChunkX++) {
            for (int sourceChunkZ = targetChunkZ - 1; sourceChunkZ <= targetChunkZ + 1; sourceChunkZ++) {
                Random random = randomForChunk(sourceChunkX, sourceChunkZ);
                if (random.nextInt(FFDConfig.amethystGeodeRarity) != 0) {
                    continue;
                }
                int originX = (sourceChunkX << 4) + random.nextInt(16);
                int originZ = (sourceChunkZ << 4) + random.nextInt(16);
                int originY = between(random, minimumY, maximumY);
                BlockPos origin = new BlockPos(originX, originY, originZ);
                long sourceKey = ((long) sourceChunkX << 32) | (sourceChunkZ & 0xFFFFFFFFL);
                place(origin, random, access, validatePoints, sourceKey);
            }
        }
    }

    public void place(BlockPos origin, Random random, Access access,
                       boolean validatePoints, long sourceKey) {
        int pointCount = between(random, FFDConfig.amethystGeodeDistributionMin,
                FFDConfig.amethystGeodeDistributionMax);
        double layerAdjustment = pointCount / (double) FFDConfig.amethystGeodeOuterWallMax;
        double crackSize = inverseSqrt(BASE_CRACK_SIZE + random.nextDouble() / 2.0D
                + (pointCount > 3 ? layerAdjustment : 0.0D));
        boolean generateCrack = random.nextFloat() < FFDConfig.amethystGeodeCrackChance;

        ObjectArrayList<Point> points = new ObjectArrayList<>(pointCount);
        int invalidPoints = 0;
        for (int i = 0; i < pointCount; i++) {
            BlockPos pointPos = origin.add(
                    between(random, FFDConfig.amethystGeodeOuterWallMin,
                            FFDConfig.amethystGeodeOuterWallMax),
                    between(random, FFDConfig.amethystGeodeOuterWallMin,
                            FFDConfig.amethystGeodeOuterWallMax),
                    between(random, FFDConfig.amethystGeodeOuterWallMin,
                            FFDConfig.amethystGeodeOuterWallMax));
            if (validatePoints && isInvalid(access.getState(pointPos.getX(), pointPos.getY(), pointPos.getZ()))
                    && ++invalidPoints > INVALID_BLOCK_THRESHOLD) {
                return;
            }
            points.add(new Point(pointPos, between(random, FFDConfig.amethystGeodePointOffsetMin,
                    FFDConfig.amethystGeodePointOffsetMax)));
        }

        ObjectArrayList<BlockPos> crackPoints = new ObjectArrayList<>(3);
        if (generateCrack) {
            int crackOffset = pointCount * 2 + 1;
            switch (random.nextInt(4)) {
                case 0:
                    addCrackPoints(crackPoints, origin, crackOffset, 0);
                    break;
                case 1:
                    addCrackPoints(crackPoints, origin, 0, crackOffset);
                    break;
                case 2:
                    addCrackPoints(crackPoints, origin, crackOffset, crackOffset);
                    break;
                default:
                    addCrackPoints(crackPoints, origin, 0, 0);
                    break;
            }
        }

        IntArrayList placements = shape(sourceKey, origin, points, crackPoints, layerAdjustment, crackSize)
            .placements(shapeNoise);
        StagingBuffer buffer = StagingBuffer.acquire();
        try {
            placeStaged(origin, random, access, validatePoints, placements, buffer);
        } finally {
            buffer.release();
        }
    }

    private void placeStaged(BlockPos origin, Random random, Access access, boolean validatePoints,
                             IntArrayList placements, StagingBuffer buffer) {
        StagedGeode staged = new StagedGeode(origin, access, buffer);
        Set<BlockPos> openedCracks = new HashSet<>();
        IntArrayList potentialCrystals = new IntArrayList();
        int[] cells = placements.elements();
        for (int i = 0, count = placements.size(); i < count; ++i) {
            int cell = cells[i];
            int key = StagedGeode.key((cell >>> 12 & 63) - SCAN_RADIUS,
                (cell >>> 6 & 63) - SCAN_RADIUS, (cell & 63) - SCAN_RADIUS);
            switch (cell >>> 18) {
                case CAVITY:
                    staged.stage(key, Blocks.AIR.getDefaultState());
                    break;
                case CRACK:
                    staged.stage(key, Blocks.AIR.getDefaultState());
                    openedCracks.add(new BlockPos(staged.x(key), staged.y(key), staged.z(key)));
                    break;
                case AMETHYST:
                    boolean budding = random.nextFloat() < FFDConfig.amethystGeodeBuddingChance;
                    staged.stage(key, budding ? buddingAmethyst : amethystBlock);
                    if (budding && random.nextFloat() < FFDConfig.amethystGeodeBudPlacementChance) {
                        potentialCrystals.add(key);
                    }
                    break;
                case CALCITE:
                    staged.stage(key, calcite);
                    break;
                case BASALT:
                    staged.stage(key, smoothBasalt);
                    break;
                default:
                    throw new AssertionError(cell);
            }
        }

        int[] supports = potentialCrystals.elements();
        for (int i = 0, count = potentialCrystals.size(); i < count; i++) {
            int supportKey = supports[i];
            if (!validatePoints && (!access.isTargetChunk(staged.x(supportKey), staged.y(supportKey), staged.z(supportKey))
                || staged.stateAt(supportKey).getBlock() != buddingAmethyst.getBlock())) {
                continue;
            }
            IBlockState crystal = crystal(random.nextInt(4));
            if (crystal == null) {
                continue;
            }
            for (EnumFacing direction : EnumFacing.VALUES) {
                int placeKey = supportKey + direction.getFrontOffsetX() * StagedGeode.X_STRIDE
                    + direction.getFrontOffsetY() * StagedGeode.WIDTH + direction.getFrontOffsetZ();
                IBlockState placeState = staged.stateAt(placeKey);
                if (!canClusterGrowAt(placeState)) {
                    continue;
                }
                IBlockState placed = withProperty(crystal, "level", "0");
                placed = withProperty(placed, "facing", direction.getName());
                placed = withProperty(placed, "waterlogged",
                        Boolean.toString(isSourceWater(placeState)));
                buffer.put(placeKey, placed);
                break;
            }
        }

        staged.commit(openedCracks);
    }

    private GeodeShape shape(long key, BlockPos origin, ObjectArrayList<Point> points,
                             ObjectArrayList<BlockPos> cracks, double layerAdjustment, double crackSize) {
        synchronized (shapes) {
            GeodeShape shape = shapes.getAndMoveToLast(key);
            if (shape != null && shape.matches(origin, points, cracks, layerAdjustment, crackSize)) return shape;
            shape = new GeodeShape(origin.toImmutable(), points, cracks, layerAdjustment, crackSize);
            shapes.putAndMoveToLast(key, shape);
            if (shapes.size() > SHAPE_CACHE_SIZE) shapes.removeFirst();
            return shape;
        }
    }

    public void visitMaterials(Consumer<IBlockState> output) {
        if (!hasRequiredBlocks()) return;
        output.accept(amethystBlock);
        output.accept(buddingAmethyst);
        output.accept(calcite);
        output.accept(smoothBasalt);
        for (IBlockState crystal : crystals) {
            if (crystal == null) continue;
            for (EnumFacing side : EnumFacing.VALUES) {
                IBlockState oriented = withProperty(withProperty(crystal, "level", "0"), "facing", side.getName());
                output.accept(withProperty(oriented, "waterlogged", "false"));
                output.accept(withProperty(oriented, "waterlogged", "true"));
            }
        }
    }

    public interface Access {
        IBlockState getState(BlockPos pos);

        boolean isTargetChunk(BlockPos pos);

        void setState(BlockPos pos, IBlockState state);

        void markFluidUpdate(BlockPos pos);

        default IBlockState getState(int x, int y, int z) {
            return getState(new BlockPos(x, y, z));
        }

        default boolean isTargetChunk(int x, int y, int z) {
            return isTargetChunk(new BlockPos(x, y, z));
        }

        default void setState(int x, int y, int z, IBlockState state) {
            setState(new BlockPos(x, y, z), state);
        }

        default void markFluidUpdate(int x, int y, int z) {
            markFluidUpdate(new BlockPos(x, y, z));
        }
    }

    public static void commit(Access access, Map<BlockPos, IBlockState> staged,
                               Set<BlockPos> openedCracks) {
        for (Iterator<? extends Map.Entry<BlockPos, IBlockState>> it = FFDMapIterators.fastIterator(staged);
             it.hasNext(); ) {
            Map.Entry<BlockPos, IBlockState> entry = it.next();
            BlockPos pos = entry.getKey();
            if (!access.isTargetChunk(pos)) {
                continue;
            }
            IBlockState state = entry.getValue();
            access.setState(pos, state);
            if (isWaterlogged(state)) {
                access.markFluidUpdate(pos);
            }
        }
        for (BlockPos crack : openedCracks) {
            for (EnumFacing direction : EnumFacing.VALUES) {
                BlockPos adjacent = crack.offset(direction);
                if (!access.isTargetChunk(adjacent)) {
                    continue;
                }
                IBlockState state = stateAt(access, staged, adjacent);
                if (isFluid(state) || isWaterlogged(state)) {
                    access.markFluidUpdate(adjacent);
                }
            }
        }
    }

    public static void stage(Access access, Map<BlockPos, IBlockState> staged,
                              BlockPos pos, IBlockState state) {
        if (canReplace(stateAt(access, staged, pos))) {
            staged.put(pos, state);
        }
    }

    public static IBlockState stateAt(Access access, Map<BlockPos, IBlockState> staged,
                                       BlockPos pos) {
        IBlockState state = staged.get(pos);
        return state == null ? access.getState(pos) : state;
    }

    public static boolean canReplace(IBlockState state) {
        Block block = state.getBlock();
        return block != Blocks.BEDROCK && block != Blocks.MOB_SPAWNER
                && block != Blocks.CHEST && block != Blocks.END_PORTAL_FRAME;
    }

    public static boolean isInvalid(IBlockState state) {
        Block block = state.getBlock();
        return block == Blocks.AIR || block == Blocks.BEDROCK
                || block == Blocks.WATER || block == Blocks.FLOWING_WATER
                || block == Blocks.LAVA || block == Blocks.FLOWING_LAVA
                || block == Blocks.ICE || block == Blocks.PACKED_ICE;
    }

    public static boolean canClusterGrowAt(IBlockState state) {
        return state.getBlock() == Blocks.AIR || isSourceWater(state);
    }

    public static boolean isSourceWater(IBlockState state) {
        Block block = state.getBlock();
        return (block == Blocks.WATER || block == Blocks.FLOWING_WATER)
                && state.getPropertyKeys().contains(BlockLiquid.LEVEL)
                && state.getValue(BlockLiquid.LEVEL) == 0;
    }

    public static boolean isFluid(IBlockState state) {
        Block block = state.getBlock();
        return block == Blocks.WATER || block == Blocks.FLOWING_WATER
                || block == Blocks.LAVA || block == Blocks.FLOWING_LAVA;
    }

    public static double potential(BlockPos pos, List<Point> points, double noise) {
        return potential(pos.getX(), pos.getY(), pos.getZ(), points, noise);
    }

    private static double potential(int x, int y, int z, List<Point> points, double noise) {
        double sum = 0.0D;
        Object[] array = points instanceof ObjectArrayList ? ((ObjectArrayList<?>) points).elements() : null;
        for (int i = 0, count = points.size(); i < count; i++) {
            Point point = array == null ? points.get(i) : (Point) array[i];
            double dx = x - point.pos.getX();
            double dy = y - point.pos.getY();
            double dz = z - point.pos.getZ();
            sum += inverseSqrt(dx * dx + dy * dy + dz * dz + point.offset) + noise;
        }
        return sum;
    }

    public static double potential(BlockPos pos, List<BlockPos> points, int offset, double noise) {
        return potential(pos.getX(), pos.getY(), pos.getZ(), points, offset, noise);
    }

    private static double potential(int x, int y, int z, List<BlockPos> points, int offset, double noise) {
        double sum = 0.0D;
        Object[] array = points instanceof ObjectArrayList ? ((ObjectArrayList<?>) points).elements() : null;
        for (int i = 0, count = points.size(); i < count; i++) {
            BlockPos point = array == null ? points.get(i) : (BlockPos) array[i];
            double dx = x - point.getX();
            double dy = y - point.getY();
            double dz = z - point.getZ();
            sum += inverseSqrt(dx * dx + dy * dy + dz * dz + offset) + noise;
        }
        return sum;
    }

    public static void addCrackPoints(List<BlockPos> points, BlockPos origin, int x, int z) {
        points.add(origin.add(x, 7, z));
        points.add(origin.add(x, 5, z));
        points.add(origin.add(x, 1, z));
    }

    public IBlockState crystal(int index) {
        return crystals[index];
    }

    public boolean hasRequiredBlocks() {
        return amethystBlock != null && buddingAmethyst != null
                && calcite != null && smoothBasalt != null;
    }

    public interface CoordinateAccess extends Access {
        IBlockState getState(int x, int y, int z);

        boolean isTargetChunk(int x, int y, int z);

        void setState(int x, int y, int z, IBlockState state);

        void markFluidUpdate(int x, int y, int z);

        @Override
        default IBlockState getState(BlockPos pos) {
            return getState(pos.getX(), pos.getY(), pos.getZ());
        }

        @Override
        default boolean isTargetChunk(BlockPos pos) {
            return isTargetChunk(pos.getX(), pos.getY(), pos.getZ());
        }

        @Override
        default void setState(BlockPos pos, IBlockState state) {
            setState(pos.getX(), pos.getY(), pos.getZ(), state);
        }

        @Override
        default void markFluidUpdate(BlockPos pos) {
            markFluidUpdate(pos.getX(), pos.getY(), pos.getZ());
        }
    }

    public static IBlockState resolve(Block local, String path) {
        if (FFDConfig.amethystMode == FFDConfig.FeatureMode.DISABLED) {
            return null;
        }
        if (FFDItems.isBlockRegistered(local)) {
            return local.getDefaultState();
        }
        return FFDCompat.getExternalBlockState(FFDCompat.Feature.AMETHYST, path);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static IBlockState withProperty(IBlockState state, String name, String value) {
        for (IProperty property : state.getPropertyKeys()) {
            if (!name.equals(property.getName())) {
                continue;
            }
            Optional parsed = property.parseValue(value);
            if (parsed.isPresent()) {
                return state.withProperty(property, (Comparable) parsed.get());
            }
        }
        return state;
    }

    public static boolean isWaterlogged(IBlockState state) {
        if (BlockAmethystCluster.isWaterlogged(state)) {
            return true;
        }
        for (IProperty<?> property : state.getPropertyKeys()) {
            if ("waterlogged".equals(property.getName())
                    && Boolean.TRUE.equals(state.getValue(property))) {
                return true;
            }
        }
        return false;
    }

    public Random randomForChunk(int chunkX, int chunkZ) {
        long seed = ((long) chunkX * xSeed + (long) chunkZ * zSeed) ^ worldSeed ^ FEATURE_SALT;
        return new Random(seed);
    }

    public static int between(Random random, int min, int max) {
        return min + random.nextInt(max - min + 1);
    }

    public static long odd(long value) {
        return value / 2L * 2L + 1L;
    }

    public static double inverseSqrt(double value) {
        return 1.0D / Math.sqrt(value);
    }

    private static final class StagedGeode {
        // Shape cells are within ±16 and buds or crack neighbors extend at most one more cell.
        private static final int BIAS = SCAN_RADIUS + 1;
        private static final int WIDTH = BIAS * 2 + 1;
        private static final int X_STRIDE = WIDTH * WIDTH;
        private static final int VOLUME = WIDTH * X_STRIDE;
        private final int originX, originY, originZ;
        private final Access access;
        private final StagingBuffer buffer;

        private StagedGeode(BlockPos origin, Access access, StagingBuffer buffer) {
            originX = origin.getX();
            originY = origin.getY();
            originZ = origin.getZ();
            this.access = access;
            this.buffer = buffer;
        }

        private static int key(int x, int y, int z) {
            return (x + BIAS) * X_STRIDE + (y + BIAS) * WIDTH + z + BIAS;
        }

        private int x(int key) {
            return originX + key / X_STRIDE - BIAS;
        }

        private int y(int key) {
            return originY + key / WIDTH % WIDTH - BIAS;
        }

        private int z(int key) {
            return originZ + key % WIDTH - BIAS;
        }

        private IBlockState stateAt(int key) {
            IBlockState state = buffer.get(key);
            return state == null ? access.getState(x(key), y(key), z(key)) : state;
        }

        private void stage(int key, IBlockState state) {
            if (canReplace(stateAt(key))) buffer.put(key, state);
        }

        private void commit(Set<BlockPos> openedCracks) {
            char[] keys = buffer.keys.elements();
            Object[] states = buffer.states.elements();
            for (int i = 0, count = buffer.keys.size(); i < count; ++i) {
                int key = keys[i];
                int x = x(key), y = y(key), z = z(key);
                if (!access.isTargetChunk(x, y, z)) continue;
                IBlockState state = (IBlockState) states[i];
                access.setState(x, y, z, state);
                if (isWaterlogged(state)) access.markFluidUpdate(x, y, z);
            }
            // Crack marks retain the existing BlockPos hash iteration order after all staged writes.
            for (BlockPos crack : openedCracks) {
                for (EnumFacing direction : EnumFacing.VALUES) {
                    int x = crack.getX() + direction.getFrontOffsetX();
                    int y = crack.getY() + direction.getFrontOffsetY();
                    int z = crack.getZ() + direction.getFrontOffsetZ();
                    if (!access.isTargetChunk(x, y, z)) continue;
                    IBlockState state = stateAt(key(x - originX, y - originY, z - originZ));
                    if (isFluid(state) || isWaterlogged(state)) access.markFluidUpdate(x, y, z);
                }
            }
        }
    }

    private static final class StagingBuffer {
        private static final ThreadLocal<ObjectArrayList<StagingBuffer>> IDLE =
            ThreadLocal.withInitial(() -> new ObjectArrayList<>(1));

        // Both the relative key and the one-based entry index fit in a char (35³ cells).
        private final char[] slots = new char[StagedGeode.VOLUME];
        private final CharArrayList keys = new CharArrayList();
        private final ObjectArrayList<IBlockState> states = new ObjectArrayList<>();

        private static StagingBuffer acquire() {
            // Access callbacks can recursively generate another geode on this thread.
            ObjectArrayList<StagingBuffer> idle = IDLE.get();
            return idle.isEmpty() ? new StagingBuffer() : idle.remove(idle.size() - 1);
        }

        private IBlockState get(int key) {
            int index = slots[key];
            return index == 0 ? null : states.get(index - 1);
        }

        private void put(int key, IBlockState state) {
            int index = slots[key];
            if (index == 0) {
                states.add(state);
                keys.add((char) key);
                slots[key] = (char) keys.size();
            } else {
                states.set(index - 1, state);
            }
        }

        private void release() {
            char[] touched = keys.elements();
            for (int i = 0, count = keys.size(); i < count; ++i) slots[touched[i]] = 0;
            keys.clear();
            states.clear();
            IDLE.get().add(this);
        }
    }

    private static final class Point {
        private final BlockPos pos;
        private final int offset;

        private Point(BlockPos pos, int offset) {
            this.pos = pos;
            this.offset = offset;
        }
    }

    private static final class GeodeShape {
        private final BlockPos origin;
        private final ObjectArrayList<Point> points;
        private final ObjectArrayList<BlockPos> cracks;
        private final double layerAdjustment, crackSize;
        private IntArrayList placements;

        private GeodeShape(BlockPos origin, ObjectArrayList<Point> points, ObjectArrayList<BlockPos> cracks,
                           double layerAdjustment, double crackSize) {
            this.origin = origin;
            this.points = points;
            this.cracks = cracks;
            this.layerAdjustment = layerAdjustment;
            this.crackSize = crackSize;
        }

        private boolean matches(BlockPos candidateOrigin, ObjectArrayList<Point> candidatePoints,
                                ObjectArrayList<BlockPos> candidateCracks, double adjustment, double threshold) {
            int count = points.size();
            if (!origin.equals(candidateOrigin) || layerAdjustment != adjustment || crackSize != threshold
                || count != candidatePoints.size() || !cracks.equals(candidateCracks)) return false;
            Object[] stored = points.elements(), current = candidatePoints.elements();
            for (int i = 0; i < count; i++) {
                Point a = (Point) stored[i], b = (Point) current[i];
                if (!a.pos.equals(b.pos) || a.offset != b.offset) return false;
            }
            return true;
        }

        // Only the immutable geometry is common to target chunks. Keep the X/Y/Z visitation
        // order so the caller consumes budding and crystal rolls in the original sequence.
        private synchronized IntArrayList placements(FFDLegacyNormalNoise shapeNoise) {
            if (placements != null) return placements;
            double innerAir = inverseSqrt(FILLING);
            double amethystLayer = inverseSqrt(INNER_LAYER + layerAdjustment);
            double calciteLayer = inverseSqrt(MIDDLE_LAYER + layerAdjustment);
            double basaltLayer = inverseSqrt(OUTER_LAYER + layerAdjustment);
            IntArrayList result = new IntArrayList();
            int x0 = origin.getX() - SCAN_RADIUS;
            int y0 = origin.getY() - SCAN_RADIUS;
            int z0 = origin.getZ() - SCAN_RADIUS;
            for (int x = x0; x <= origin.getX() + SCAN_RADIUS; x++) {
                for (int y = y0; y <= origin.getY() + SCAN_RADIUS; y++) {
                    for (int z = z0; z <= origin.getZ() + SCAN_RADIUS; z++) {
                        double noise = shapeNoise.sample(x, y, z) * NOISE_MULTIPLIER;
                        double shell = potential(x, y, z, points, noise);
                        if (shell < basaltLayer) continue;
                        int material;
                        if (shell >= innerAir) material = CAVITY;
                        else if (!cracks.isEmpty()
                            && potential(x, y, z, cracks, CRACK_POINT_OFFSET, noise) >= crackSize) material = CRACK;
                        else if (shell >= amethystLayer) material = AMETHYST;
                        else if (shell >= calciteLayer) material = CALCITE;
                        else material = BASALT;
                        // The 33 possible offsets on each axis require six bits each.
                        result.add((material << 18) | ((x - x0) << 12) | ((y - y0) << 6) | (z - z0));
                    }
                }
            }
            placements = result;
            return result;
        }
    }
}
