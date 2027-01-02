package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenerator;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.block.BlockModernLeaves;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;

import javax.annotation.Nonnull;
import java.util.Random;

public final class WorldGenCherryTree extends WorldGenerator {
    public static final WorldGenCherryTree INSTANCE = new WorldGenCherryTree();
    private static final int WORLDGEN_FLAGS = 2 | 16;
    private static final EnumFacing[] HORIZONTAL = EnumFacing.Plane.HORIZONTAL.facings();
    private static final float WIDE_BOTTOM_LAYER_HOLE_CHANCE = 0.25F;
    private static final float CORNER_HOLE_CHANCE = 0.25F;
    private static final float HANGING_LEAVES_CHANCE = 1.0F / 6.0F;
    private static final float HANGING_LEAVES_EXTENSION_CHANCE = 1.0F / 3.0F;

    private WorldGenCherryTree() {
        super(false);
    }

    // Resolve support once, from logs that actually reached the generation region. Only
    // this tree's leaves may be consumed; disconnected leaves keep their decay check.
    static void finishGeneratedLeaves(FFDFeature.Editor area, LongSet logs, LongSet leaves) {
        if (leaves.isEmpty()) return;
        long[] queue = new long[logs.size() + leaves.size()];
        int head = 0, tail = 0;
        for (LongIterator it = logs.iterator(); it.hasNext(); ) {
            long key = it.nextLong();
            BlockPos pos = BlockPos.fromLong(key);
            if (area.getBlockState(pos).getBlock() == FFDBlocks.CHERRY_LOG) queue[tail++] = key;
        }
        BlockPos.MutableBlockPos adjacent = new BlockPos.MutableBlockPos();
        for (int distance = 1; distance <= BlockModernLeaves.MAX_DISTANCE && head < tail; ++distance) {
            int end = tail;
            while (head < end) {
                BlockPos pos = BlockPos.fromLong(queue[head++]);
                for (EnumFacing face : EnumFacing.VALUES) {
                    adjacent.setPos(pos).move(face);
                    long key = adjacent.toLong();
                    if (!leaves.remove(key)) continue;
                    IBlockState state = area.getBlockState(adjacent);
                    if (state.getBlock() != FFDBlocks.CHERRY_LEAVES) continue;
                    if (state.getValue(BlockLeaves.DECAYABLE) && state.getValue(BlockLeaves.CHECK_DECAY)) {
                        area.set(adjacent, state.withProperty(BlockLeaves.CHECK_DECAY, false));
                    }
                    if (leaves.isEmpty()) return;
                    if (distance < BlockModernLeaves.MAX_DISTANCE) queue[tail++] = key;
                }
            }
        }
    }

    @Override
    public boolean generate(@Nonnull World world, @Nonnull Random random, @Nonnull BlockPos origin) {
        return generate((IBlockAccess) world, random, origin);
    }

    boolean generate(IBlockAccess world, Random random, BlockPos origin) {
        if (!FFDCanopyFeatures.contentEnabled(world, "cherry_log") || !FFDCanopyFeatures.contentEnabled(world, "cherry_leaves")) return false;
        int height = 7 + random.nextInt(2) + random.nextInt(1);
        if (origin.getY() <= FFDFeatureAccess.minY(world)
                || origin.getY() + height + 2 >= FFDFeatureAccess.maxY(world)) {
            return false;
        }
        IBlockState root = world.getBlockState(origin);
        if (!isTreeReplaceable(world, origin) && root.getBlock() != FFDBlocks.CHERRY_SAPLING
                || !FFDBlocks.CHERRY_SAPLING.canBlockStay(world, origin, root)) {
            return false;
        }

        if (getMaxFreeTreeHeight(world, origin, height) < height) {
            return false;
        }
        int firstBranchStart = Math.max(0, height - 1 - 4 + random.nextInt(2));
        int secondBranchStart = Math.max(0, height - 1 - 4 + random.nextInt(1));
        if (secondBranchStart >= firstBranchStart) {
            secondBranchStart++;
        }
        int branchCount = 1 + random.nextInt(3);
        boolean hasTopCrown = branchCount == 3;
        boolean hasSecondBranch = branchCount >= 2;
        int trunkHeight = hasTopCrown ? height
                : hasSecondBranch ? Math.max(firstBranchStart, secondBranchStart) + 1
                : firstBranchStart + 1;
        Long2ObjectLinkedOpenHashMap<EnumFacing.Axis> logs = new Long2ObjectLinkedOpenHashMap<>(24);
        for (int y = 0; y < trunkHeight; y++) {
            logs.put(origin.up(y).toLong(), EnumFacing.Axis.Y);
        }

        BlockPos[] crowns = new BlockPos[branchCount];
        int next = 0;
        if (hasTopCrown) crowns[next++] = origin.up(trunkHeight);
        EnumFacing direction = EnumFacing.getHorizontal(random.nextInt(4));
        crowns[next++] = buildBranch(random, origin, logs, direction, height, firstBranchStart,
                firstBranchStart < trunkHeight - 1);
        if (hasSecondBranch) {
            crowns[next] = buildBranch(random, origin, logs, direction.getOpposite(), height,
                    secondBranchStart, secondBranchStart < trunkHeight - 1);
        }

        for (ObjectIterator<Long2ObjectMap.Entry<EnumFacing.Axis>> it = logs.long2ObjectEntrySet().fastIterator();
             it.hasNext(); ) {
            Long2ObjectMap.Entry<EnumFacing.Axis> entry = it.next();
            placeLog(world, origin, BlockPos.fromLong(entry.getLongKey()), entry.getValue());
        }
        LongSet leaves = new LongOpenHashSet(96 * branchCount);
        for (BlockPos crown : crowns) {
            placeCrown(world, random, crown, leaves);
        }
        if (world instanceof FFDFeature.Editor) {
            finishGeneratedLeaves((FFDFeature.Editor) world, logs.keySet(), leaves);
        }
        return true;
    }

    public static int getMaxFreeTreeHeight(World world, BlockPos origin, int height) {
        return getMaxFreeTreeHeight((IBlockAccess) world, origin, height);
    }

    private static int getMaxFreeTreeHeight(IBlockAccess world, BlockPos origin, int height) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = 0; y <= height + 1; y++) {
            int radius = y < 1 ? 0 : 2;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    cursor.setPos(origin.getX() + dx, origin.getY() + y, origin.getZ() + dz);
                    if (!FFDCanopyFeatures.loaded(world, cursor) || !isFreeTrunkPosition(world, cursor)) {
                        return y - 2;
                    }
                }
            }
        }
        return height;
    }

    public static BlockPos buildBranch(Random random, BlockPos origin, Long2ObjectMap<EnumFacing.Axis> logs,
                                        EnumFacing direction, int height, int start, boolean doubleBranch) {
        int endY = height - 1 - 1 + random.nextInt(2);
        boolean extended = doubleBranch || endY < start;
        int horizontalLength = 2 + random.nextInt(3) + (extended ? 1 : 0);
        BlockPos end = origin.offset(direction, horizontalLength).up(endY);
        BlockPos cursor = origin.up(start);
        int initialLogs = extended ? 2 : 1;
        for (int index = 0; index < initialLogs; index++) {
            cursor = cursor.offset(direction);
            logs.put(cursor.toLong(), direction.getAxis());
        }

        EnumFacing verticalDirection = end.getY() > cursor.getY() ? EnumFacing.UP : EnumFacing.DOWN;
        while (!cursor.equals(end)) {
            int distance = manhattanDistance(cursor, end);
            float verticalChance = (float) Math.abs(end.getY() - cursor.getY()) / (float) distance;
            boolean moveVertically = random.nextFloat() < verticalChance;
            cursor = moveVertically ? cursor.offset(verticalDirection) : cursor.offset(direction);
            logs.put(cursor.toLong(), moveVertically ? EnumFacing.Axis.Y : direction.getAxis());
        }
        return end.up();
    }

    public static void placeCrown(World world, Random random, BlockPos center, LongSet leaves) {
        placeCrown((IBlockAccess) world, random, center, leaves);
    }

    private static void placeCrown(IBlockAccess world, Random random, BlockPos center, LongSet leaves) {
        placeLeavesRow(world, random, center, 1, 2, false, leaves);
        placeLeavesRow(world, random, center, 2, 1, false, leaves);
        placeLeavesRow(world, random, center, 3, 0, false, leaves);
        placeLeavesRowWithHangingLeaves(world, random, center, 3, -1, false, leaves);
        placeLeavesRowWithHangingLeaves(world, random, center, 2, -2, false, leaves);
    }

    public static void placeLeavesRow(World world, Random random, BlockPos center, int radius, int localY,
                                      boolean large, LongSet leaves) {
        placeLeavesRow((IBlockAccess) world, random, center, radius, localY, large, leaves);
    }

    private static void placeLeavesRow(IBlockAccess world, Random random, BlockPos center, int radius, int localY,
                                       boolean large, LongSet leaves) {
        int positiveLimit = radius + (large ? 1 : 0);
        for (int x = -radius; x <= positiveLimit; x++) {
            for (int z = -radius; z <= positiveLimit; z++) {
                if (!shouldSkipLocation(random, x, localY, z, radius)) {
                    placeLeaf(world, center.add(x, localY, z), leaves);
                }
            }
        }
    }

    public static boolean shouldSkipLocation(Random random, int x, int y, int z, int radius) {
        int localX = Math.abs(x);
        int localZ = Math.abs(z);
        if (y == -1 && (localX == radius || localZ == radius)
                && random.nextFloat() < WIDE_BOTTOM_LAYER_HOLE_CHANCE) {
            return true;
        }
        boolean corner = localX == radius && localZ == radius;
        if (radius > 2) {
            return corner || localX + localZ > radius * 2 - 2
                    && random.nextFloat() < CORNER_HOLE_CHANCE;
        }
        return corner && random.nextFloat() < CORNER_HOLE_CHANCE;
    }

    public static void placeLeavesRowWithHangingLeaves(World world, Random random, BlockPos center, int radius,
                                                       int localY, boolean large, LongSet leaves) {
        placeLeavesRowWithHangingLeaves((IBlockAccess) world, random, center, radius, localY, large, leaves);
    }

    private static void placeLeavesRowWithHangingLeaves(IBlockAccess world, Random random, BlockPos center, int radius,
                                                        int localY, boolean large, LongSet leaves) {
        placeLeavesRow(world, random, center, radius, localY, large, leaves);
        int extra = large ? 1 : 0;
        BlockPos anchor = center.down();
        for (EnumFacing side : HORIZONTAL) {
            EnumFacing clockwise = side.rotateY();
            int start = clockwise.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE
                    ? radius + extra : radius;
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(
                    center.getX(), center.getY() + localY - 1, center.getZ());
            cursor.move(clockwise, start).move(side, -radius);
            for (int offset = -radius; offset < radius + extra; offset++) {
                cursor.move(EnumFacing.UP);
                boolean hasLeafAbove = leaves.contains(cursor.toLong());
                cursor.move(EnumFacing.DOWN);
                if (hasLeafAbove && tryPlaceExtension(world, random, anchor, cursor,
                        HANGING_LEAVES_CHANCE, leaves)) {
                    cursor.move(EnumFacing.DOWN);
                    tryPlaceExtension(world, random, anchor, cursor,
                            HANGING_LEAVES_EXTENSION_CHANCE, leaves);
                    cursor.move(EnumFacing.UP);
                }
                cursor.move(side);
            }
        }
    }

    public static boolean tryPlaceExtension(World world, Random random, BlockPos anchor,
                                            BlockPos.MutableBlockPos pos, float chance, LongSet leaves) {
        return tryPlaceExtension((IBlockAccess) world, random, anchor, pos, chance, leaves);
    }

    private static boolean tryPlaceExtension(IBlockAccess world, Random random, BlockPos anchor,
                                             BlockPos.MutableBlockPos pos, float chance, LongSet leaves) {
        if (manhattanDistance(pos, anchor) >= 7 || random.nextFloat() > chance) {
            return false;
        }
        return placeLeaf(world, pos, leaves);
    }

    public static boolean placeLeaf(World world, BlockPos pos, LongSet leaves) {
        return placeLeaf((IBlockAccess) world, pos, leaves);
    }

    private static boolean placeLeaf(IBlockAccess world, BlockPos pos, LongSet leaves) {
        if (!FFDCanopyFeatures.loaded(world, pos) || !isTreeReplaceable(world, pos)) {
            return false;
        }
        IBlockState leaf = FFDBlocks.CHERRY_LEAVES.getDefaultState();
        if (FFDCanopyFeatures.isWaterSource(world, pos)) {
            leaf = leaf.withProperty(BlockModernLeaves.WATERLOGGED, true);
        }
        BlockPos immutable = pos.toImmutable();
        leaves.add(immutable.toLong());
        FFDFeatureAccess.set(world, immutable, leaf, WORLDGEN_FLAGS);
        BeeNestTreeGeneration.recordPlacement(world, immutable, leaf);
        return true;
    }

    public static void placeLog(World world, BlockPos origin, BlockPos pos, EnumFacing.Axis axis) {
        placeLog((IBlockAccess) world, origin, pos, axis);
    }

    private static void placeLog(IBlockAccess world, BlockPos origin, BlockPos pos, EnumFacing.Axis axis) {
        if (!FFDCanopyFeatures.loaded(world, pos)) {
            return;
        }
        IBlockState current = world.getBlockState(pos);
        if (!isTreeReplaceable(world, pos)
                && !(pos.equals(origin) && current.getBlock() == FFDBlocks.CHERRY_SAPLING)) {
            return;
        }
        IBlockState log = FFDBlocks.CHERRY_LOG.getDefaultState().withProperty(BlockRotatedPillar.AXIS, axis);
        FFDFeatureAccess.set(world, pos, log, WORLDGEN_FLAGS);
        BeeNestTreeGeneration.recordPlacement(world, pos, log);
    }

    public static boolean isTreeReplaceable(World world, BlockPos pos) {
        return isTreeReplaceable((IBlockAccess) world, pos);
    }

    private static boolean isTreeReplaceable(IBlockAccess world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        return world.isAirBlock(pos) || block.isLeaves(state, world, pos)
                || block.isReplaceable(world, pos)
                || state.getMaterial() == Material.PLANTS
                || state.getMaterial() == Material.VINE
                || state.getMaterial() == Material.WATER
                || block == Blocks.VINE
                || WaterloggedBlockApi.containsWater(state);
    }

    public static boolean isFreeTrunkPosition(World world, BlockPos pos) {
        return isTreeReplaceable(world, pos);
    }

    private static boolean isFreeTrunkPosition(IBlockAccess world, BlockPos pos) {
        return isTreeReplaceable(world, pos);
    }

    public static int manhattanDistance(BlockPos first, BlockPos second) {
        return Math.abs(first.getX() - second.getX()) + Math.abs(first.getY() - second.getY())
                + Math.abs(first.getZ() - second.getZ());
    }
}
