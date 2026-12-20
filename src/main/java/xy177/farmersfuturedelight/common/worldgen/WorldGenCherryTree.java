package xy177.farmersfuturedelight.common.worldgen;

import xy177.farmersfuturedelight.common.FFDConfig;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenerator;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.block.BlockModernLeaves;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class WorldGenCherryTree extends WorldGenerator {
    public static final WorldGenCherryTree INSTANCE = new WorldGenCherryTree();
    private static final int WORLDGEN_FLAGS = 2 | 16;
    private static final float WIDE_BOTTOM_LAYER_HOLE_CHANCE = 0.25F;
    private static final float CORNER_HOLE_CHANCE = 0.25F;
    private static final float HANGING_LEAVES_CHANCE = 1.0F / 6.0F;
    private static final float HANGING_LEAVES_EXTENSION_CHANCE = 1.0F / 3.0F;

    private WorldGenCherryTree() {
        super(false);
    }

    @Override
    public boolean generate(World world, Random random, BlockPos origin) {
        if (!FFDConfig.isContentEnabled("cherry_log") || !FFDConfig.isContentEnabled("cherry_leaves")) return false;
        int height = 7 + random.nextInt(2) + random.nextInt(1);
        if (origin.getY() <= FFDHeightHooks.minY(world)
                || origin.getY() + height + 2 >= FFDHeightHooks.maxYExclusive(world)) {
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
        Map<BlockPos, EnumFacing.Axis> logs = new LinkedHashMap<>();
        for (int y = 0; y < trunkHeight; y++) {
            logs.put(origin.up(y), EnumFacing.Axis.Y);
        }

        List<BlockPos> crowns = new ArrayList<>(branchCount);
        if (hasTopCrown) {
            crowns.add(origin.up(trunkHeight));
        }
        EnumFacing direction = EnumFacing.getHorizontal(random.nextInt(4));
        crowns.add(buildBranch(random, origin, logs, direction, height, firstBranchStart,
                firstBranchStart < trunkHeight - 1));
        if (hasSecondBranch) {
            crowns.add(buildBranch(random, origin, logs, direction.getOpposite(), height,
                    secondBranchStart, secondBranchStart < trunkHeight - 1));
        }

        for (Map.Entry<BlockPos, EnumFacing.Axis> entry : logs.entrySet()) {
            placeLog(world, origin, entry.getKey(), entry.getValue());
        }
        Set<BlockPos> leaves = new HashSet<>();
        for (BlockPos crown : crowns) {
            placeCrown(world, random, crown, leaves);
        }
        return true;
    }

    public static int getMaxFreeTreeHeight(World world, BlockPos origin, int height) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = 0; y <= height + 1; y++) {
            int radius = y < 1 ? 0 : 2;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    cursor.setPos(origin.getX() + dx, origin.getY() + y, origin.getZ() + dz);
                    if (!world.isBlockLoaded(cursor) || !isFreeTrunkPosition(world, cursor)) {
                        return y - 2;
                    }
                }
            }
        }
        return height;
    }

    public static BlockPos buildBranch(Random random, BlockPos origin, Map<BlockPos, EnumFacing.Axis> logs,
                                        EnumFacing direction, int height, int start, boolean doubleBranch) {
        int endY = height - 1 - 1 + random.nextInt(2);
        boolean extended = doubleBranch || endY < start;
        int horizontalLength = 2 + random.nextInt(3) + (extended ? 1 : 0);
        BlockPos end = origin.offset(direction, horizontalLength).up(endY);
        BlockPos cursor = origin.up(start);
        int initialLogs = extended ? 2 : 1;
        for (int index = 0; index < initialLogs; index++) {
            cursor = cursor.offset(direction);
            logs.put(cursor, direction.getAxis());
        }

        EnumFacing verticalDirection = end.getY() > cursor.getY() ? EnumFacing.UP : EnumFacing.DOWN;
        while (!cursor.equals(end)) {
            int distance = manhattanDistance(cursor, end);
            float verticalChance = (float) Math.abs(end.getY() - cursor.getY()) / (float) distance;
            boolean moveVertically = random.nextFloat() < verticalChance;
            cursor = moveVertically ? cursor.offset(verticalDirection) : cursor.offset(direction);
            logs.put(cursor, moveVertically ? EnumFacing.Axis.Y : direction.getAxis());
        }
        return end.up();
    }

    public static void placeCrown(World world, Random random, BlockPos center, Set<BlockPos> leaves) {
        placeLeavesRow(world, random, center, 1, 2, false, leaves);
        placeLeavesRow(world, random, center, 2, 1, false, leaves);
        placeLeavesRow(world, random, center, 3, 0, false, leaves);
        placeLeavesRowWithHangingLeaves(world, random, center, 3, -1, false, leaves);
        placeLeavesRowWithHangingLeaves(world, random, center, 2, -2, false, leaves);
    }

    public static void placeLeavesRow(World world, Random random, BlockPos center, int radius, int localY,
                                       boolean large, Set<BlockPos> leaves) {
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
                                                        int localY, boolean large, Set<BlockPos> leaves) {
        placeLeavesRow(world, random, center, radius, localY, large, leaves);
        int extra = large ? 1 : 0;
        BlockPos anchor = center.down();
        for (EnumFacing side : EnumFacing.Plane.HORIZONTAL) {
            EnumFacing clockwise = side.rotateY();
            int start = clockwise.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE
                    ? radius + extra : radius;
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(
                    center.getX(), center.getY() + localY - 1, center.getZ());
            cursor.move(clockwise, start).move(side, -radius);
            for (int offset = -radius; offset < radius + extra; offset++) {
                cursor.move(EnumFacing.UP);
                boolean hasLeafAbove = leaves.contains(cursor.toImmutable());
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
                                             BlockPos.MutableBlockPos pos, float chance, Set<BlockPos> leaves) {
        if (manhattanDistance(pos, anchor) >= 7 || random.nextFloat() > chance) {
            return false;
        }
        return placeLeaf(world, pos, leaves);
    }

    public static boolean placeLeaf(World world, BlockPos pos, Set<BlockPos> leaves) {
        if (!world.isBlockLoaded(pos) || !isTreeReplaceable(world, pos)) {
            return false;
        }
        IBlockState leaf = FFDBlocks.CHERRY_LEAVES.getDefaultState();
        if (WaterloggedBlockApi.isWaterSource(world, pos)) {
            leaf = leaf.withProperty(BlockModernLeaves.WATERLOGGED, true);
        }
        BlockPos immutable = pos.toImmutable();
        leaves.add(immutable);
        world.setBlockState(immutable, leaf, WORLDGEN_FLAGS);
        BeeNestTreeGeneration.recordPlacement(world, immutable, leaf);
        return true;
    }

    public static void placeLog(World world, BlockPos origin, BlockPos pos, EnumFacing.Axis axis) {
        if (!world.isBlockLoaded(pos)) {
            return;
        }
        IBlockState current = world.getBlockState(pos);
        if (!isTreeReplaceable(world, pos)
                && !(pos.equals(origin) && current.getBlock() == FFDBlocks.CHERRY_SAPLING)) {
            return;
        }
        IBlockState log = FFDBlocks.CHERRY_LOG.getDefaultState().withProperty(BlockRotatedPillar.AXIS, axis);
        world.setBlockState(pos, log, WORLDGEN_FLAGS);
        BeeNestTreeGeneration.recordPlacement(world, pos, log);
    }

    public static boolean isTreeReplaceable(World world, BlockPos pos) {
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

    public static int manhattanDistance(BlockPos first, BlockPos second) {
        return Math.abs(first.getX() - second.getX()) + Math.abs(first.getY() - second.getY())
                + Math.abs(first.getZ() - second.getZ());
    }
}
