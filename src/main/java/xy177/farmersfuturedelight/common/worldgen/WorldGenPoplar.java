package xy177.farmersfuturedelight.common.worldgen;

import xy177.farmersfuturedelight.common.FFDConfig;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenTaiga2;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.TerrainGen;
import xy177.farmersfuturedelight.common.block.BlockLeafLitter;
import xy177.farmersfuturedelight.common.block.BlockShelfMushroom;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.world.biome.FFDChunkBiomes;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class WorldGenPoplar {
    private static final int FLAGS = 2 | 16;

    private WorldGenPoplar() {
    }

    public static void growSapling(World world, Random random, BlockPos pos) {
        generateTree(world, pos, random, leaves(random.nextInt(3)), false);
    }

    static boolean generateForStructure(World world, Random random, BlockPos pos, int color) {
        generateTree(world, pos, random, leaves(color), true);
        return world.getBlockState(pos).getBlock() == FFDBlocks.POPLAR_LOG;
    }

    public static void decorate(World world, int chunkX, int chunkZ) {
        if (!FFDConfig.isContentEnabled("dappled_forest")
                || !FFDChunkBiomes.containsNearby(world, chunkX, chunkZ, FFDBiomes.DAPPLED_FOREST)) {
            return;
        }
        BlockPos origin = new BlockPos(chunkX << 4, 0, chunkZ << 4);
        Random random = new Random(world.getSeed() ^ 0x4D4F50A91F4BL
                ^ chunkX * 341873128712L ^ chunkZ * 132897987541L);
        if (TerrainGen.decorate(world, random, origin, DecorateBiomeEvent.Decorate.EventType.TREE)) {
            for (int i = 0; i < 6; i++) {
                BlockPos root = surface(world, origin, random);
                if (world.getBiome(root) != FFDBiomes.DAPPLED_FOREST || !validSoil(world, root)) {
                    continue;
                }
                int variant = random.nextInt(677);
                if (variant < 530) {
                    generateTree(world, root, random, leaves(variant < 200 ? 0 : variant < 440 ? 1 : 2), true);
                } else if (variant < 557) {
                    new WorldGenTaiga2(false).generate(world, random, root);
                } else {
                    generateFallen(world, root, random);
                }
            }
        }
        if (FFDConfig.isContentEnabled("red_shrub")
                && TerrainGen.decorate(world, random, origin, DecorateBiomeEvent.Decorate.EventType.FLOWERS)) {
            BlockPos center = surface(world, origin, random);
            for (int i = 0; i < 8; i++) {
                BlockPos shrub = center.add(random.nextInt(8) - random.nextInt(8),
                        random.nextInt(4) - random.nextInt(4), random.nextInt(8) - random.nextInt(8));
                if (world.isBlockLoaded(shrub) && world.getBiome(shrub) == FFDBiomes.DAPPLED_FOREST
                        && world.isAirBlock(shrub) && FFDBlocks.RED_SHRUB.canPlaceBlockAt(world, shrub)) {
                    world.setBlockState(shrub, FFDBlocks.RED_SHRUB.getDefaultState(), FLAGS);
                }
            }
        }
    }

    public static BlockPos surface(World world, BlockPos origin, Random random) {
        int x = origin.getX() + 8 + random.nextInt(16);
        int z = origin.getZ() + 8 + random.nextInt(16);
        BlockPos pos = new BlockPos(x, world.getHeight(x, z), z);
        while (pos.getY() > FFDHeightHooks.minY(world)) {
            BlockPos below = pos.down();
            IBlockState state = world.getBlockState(below);
            if (!state.getBlock().isLeaves(state, world, below) && !state.getMaterial().isReplaceable()) {
                break;
            }
            pos = below;
        }
        return pos;
    }

    public static IBlockState leaves(int index) {
        return (index == 0 ? FFDBlocks.RED_POPLAR_LEAVES
                : index == 1 ? FFDBlocks.ORANGE_POPLAR_LEAVES : FFDBlocks.YELLOW_POPLAR_LEAVES).getDefaultState();
    }

    public static void generateTree(World world, BlockPos root, Random random, IBlockState leaves, boolean natural) {
        if (!FFDConfig.isContentEnabled("poplar_log") || !FFDItems.isConfiguredContent(leaves.getBlock())) return;
        int height = 7 + random.nextInt(5);
        if (root.getY() + height + 2 >= FFDHeightHooks.maxYExclusive(world) || !validSoil(world, root)) {
            return;
        }
        for (int y = 0; y < height; y++) {
            BlockPos pos = root.up(y);
            if (!canReplace(world, pos) && (y != 0 || world.getBlockState(pos).getBlock() != FFDBlocks.POPLAR_SAPLING)) {
                return;
            }
        }
        IBlockState log = FFDBlocks.POPLAR_LOG.getDefaultState();
        for (int y = 0; y < height; y++) {
            world.setBlockState(root.up(y), log, FLAGS);
        }
        BlockPos crown = root.up(height - 4);
        List<EnumFacing> branches = new ArrayList<>();
        for (EnumFacing facing : EnumFacing.Plane.HORIZONTAL) branches.add(facing);
        Collections.shuffle(branches, random);
        int branchCount = 1 + random.nextInt(4);
        for (EnumFacing side : branches.subList(0, branchCount)) {
            place(world, crown.down().offset(side), log.withProperty(BlockRotatedPillar.AXIS, side.getAxis()));
        }
        int canopyHeight = 5 + random.nextInt(2);
        int roll = random.nextInt(12);
        int radius = roll < 5 ? 4 : roll < 10 ? 5 : roll == 10 ? 6 : 7;
        boolean diagonal = random.nextBoolean();
        for (int y = canopyHeight - 1; y >= -1; y--) {
            int rowRadius = y == -1 ? Math.min(2, radius - 2)
                    : y == canopyHeight - 1 ? radius - 2
                    : y >= canopyHeight - 3 || y == 0 ? radius - 1 : radius;
            foliageRow(world, crown.up(y), leaves, random, rowRadius, y >= canopyHeight - 2, diagonal);
        }
        BlockPos branchRow = crown.up(canopyHeight - 4);
        for (EnumFacing side : EnumFacing.Plane.HORIZONTAL) {
            for (int length = 1; length <= radius - 4; length++) {
                BlockPos pos = branchRow.offset(side, length);
                if (world.isBlockLoaded(pos) && world.getBlockState(pos).getBlock().isLeaves(
                        world.getBlockState(pos), world, pos)) {
                    world.setBlockState(pos, log.withProperty(BlockRotatedPillar.AXIS, side.getAxis()), FLAGS);
                }
            }
        }
        if (natural) {
            placeLitter(world, root, random, 4, 96, 3);
            placeLitter(world, root, random, 1, 150, 4);
        }
        if (random.nextFloat() < 0.4F) {
            Collections.shuffle(branches, random);
            for (EnumFacing side : branches.subList(0, 2)) {
                for (int y = 1; y <= 3; y++) {
                    if (random.nextBoolean() && placeMushroom(world, root.up(y), side, random)) break;
                }
            }
        }
    }

    public static void foliageRow(World world, BlockPos center, IBlockState leaves, Random random,
                                   int radius, boolean partial, boolean diagonal) {
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                int dx = Math.abs(x);
                int dz = Math.abs(z);
                if (partial && (dx == radius || dz == radius)) continue;
                boolean nearDiagonal = x != 0 && z != 0 && ((x > 0) == (z > 0)) == diagonal;
                int cut = radius + (nearDiagonal ? -1 : partial ? 1 : 0);
                if (dx + dz <= 2 * radius - cut - (random.nextFloat() <= 0.15F ? 1 : 0)) {
                    BlockPos pos = center.add(x, 0, z);
                    if (world.isBlockLoaded(pos) && world.getBlockState(pos).getMaterial().isReplaceable()) {
                        world.setBlockState(pos, leaves, FLAGS);
                    }
                }
            }
        }
    }

    public static void placeLitter(World world, BlockPos root, Random random, int radius, int attempts, int maxAmount) {
        for (int i = 0; i < attempts; i++) {
            BlockPos pos = root.add(random.nextInt(2 * radius + 1) - radius, random.nextInt(5) - 2,
                    random.nextInt(2 * radius + 1) - radius);
            if (world.isBlockLoaded(pos) && world.isAirBlock(pos)
                    && FFDConfig.isContentEnabled("leaf_litter")
                    && FFDBlocks.LEAF_LITTER.canPlaceBlockAt(world, pos)) {
                IBlockState litter = FFDBlocks.LEAF_LITTER.getDefaultState()
                        .withProperty(BlockHorizontal.FACING, EnumFacing.getHorizontal(random.nextInt(4)))
                        .withProperty(BlockLeafLitter.AMOUNT, 1 + random.nextInt(maxAmount));
                world.setBlockState(pos, litter, FLAGS);
            }
        }
    }

    public static void generateFallen(World world, BlockPos root, Random random) {
        if (!FFDConfig.isContentEnabled("poplar_log")) return;
        IBlockState log = FFDBlocks.POPLAR_LOG.getDefaultState();
        if (!place(world, root, log)) return;
        EnumFacing along = EnumFacing.getHorizontal(random.nextInt(4));
        int length = 2 + random.nextInt(4);
        BlockPos start = root.offset(along, 2 + random.nextInt(2)).up();
        int drops = 0;
        while (drops < 5 && (!canReplace(world, start) || !isSolidBelow(world, start))) {
            start = start.down();
            drops++;
        }
        if (!isSolidBelow(world, start)) return;
        int gap = 0;
        for (int i = 0; i < length; i++) {
            BlockPos pos = start.offset(along, i);
            if (!canReplace(world, pos)) return;
            gap = isSolidBelow(world, pos) ? 0 : gap + 1;
            if (gap > 2) return;
        }
        IBlockState sideways = log.withProperty(BlockRotatedPillar.AXIS, along.getAxis());
        boolean shelf = random.nextFloat() < 0.8F;
        for (int i = 0; i < length; i++) {
            BlockPos pos = start.offset(along, i);
            world.setBlockState(pos, sideways, FLAGS);
            if (random.nextFloat() < 0.1F && world.isAirBlock(pos.up())) {
                world.setBlockState(pos.up(), Blocks.BROWN_MUSHROOM.getDefaultState(), FLAGS);
            }
            if (shelf) {
                for (EnumFacing face : new EnumFacing[]{along.rotateY(), along.rotateYCCW()}) {
                    if (random.nextFloat() < 0.25F) placeMushroom(world, pos, face, random);
                }
            }
        }
    }

    public static boolean placeMushroom(World world, BlockPos anchor, EnumFacing face, Random random) {
        if (!FFDConfig.isContentEnabled("shelf_mushroom")) return false;
        BlockPos pos = anchor.offset(face);
        return world.isBlockLoaded(pos) && world.isAirBlock(pos) && FFDBlocks.SHELF_MUSHROOM.hasSupport(world, pos, face)
                && world.setBlockState(pos, FFDBlocks.SHELF_MUSHROOM.getDefaultState()
                        .withProperty(BlockHorizontal.FACING, face).withProperty(BlockShelfMushroom.AGE, random.nextInt(2)), FLAGS);
    }

    public static boolean place(World world, BlockPos pos, IBlockState state) {
        return canReplace(world, pos) && world.setBlockState(pos, state, FLAGS);
    }

    public static boolean canReplace(World world, BlockPos pos) {
        if (!world.isBlockLoaded(pos)) return false;
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        return world.isAirBlock(pos) || block.isLeaves(state, world, pos) || block == Blocks.VINE
                || block == FFDBlocks.LEAF_LITTER || block instanceof BlockBush && state.getMaterial().isReplaceable();
    }

    public static boolean validSoil(World world, BlockPos pos) {
        return world.isBlockLoaded(pos) && FFDBlocks.POPLAR_SAPLING.canBlockStay(
                world, pos, FFDBlocks.POPLAR_SAPLING.getDefaultState());
    }

    public static boolean isSolidBelow(World world, BlockPos pos) {
        BlockPos below = pos.down();
        return world.isBlockLoaded(below) && world.getBlockState(below).isSideSolid(world, below, EnumFacing.UP);
    }
}
