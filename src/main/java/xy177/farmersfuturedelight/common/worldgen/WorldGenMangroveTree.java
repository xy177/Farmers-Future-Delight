package xy177.farmersfuturedelight.common.worldgen;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.block.BlockVine;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenerator;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.block.BlockMangroveRoots;
import xy177.farmersfuturedelight.common.block.BlockModernLeaves;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;

public final class WorldGenMangroveTree extends WorldGenerator {
    private static final WorldGenMangroveTree SHORT_TREE = new WorldGenMangroveTree(false);
    private static final WorldGenMangroveTree TALL_TREE = new WorldGenMangroveTree(true);
    private static final int FLAGS = 2 | 16;
    private static final int MAX_ROOT_WIDTH = 8;
    private static final int MAX_ROOT_LENGTH = 15;
    private final boolean tall;

    private WorldGenMangroveTree(boolean tall) {
        this.tall = tall;
    }

    public static boolean generate(World world, Random random, BlockPos base, boolean tall) {
        return BeeNestTreeGeneration.generate(tall ? TALL_TREE : SHORT_TREE, world, random, base, 0.01F);
    }

    @Override
    public boolean generate(World world, Random random, BlockPos base) {
        return generate((IBlockAccess) world, random, base);
    }

    static boolean generatePrivate(FFDFeature.Editor area, Random random, BlockPos base, boolean tall) {
        WorldGenMangroveTree tree = tall ? TALL_TREE : SHORT_TREE;
        return BeeNestTreeGeneration.generatePrivate(tree::generate, area, random, base, 0.01F);
    }

    boolean generate(IBlockAccess world, Random random, BlockPos base) {
        if (!FFDCanopyFeatures.contentEnabled(world, "mangrove_log") || !FFDCanopyFeatures.contentEnabled(world, "mangrove_leaves")
                || !FFDCanopyFeatures.contentEnabled(world, "mangrove_roots")) return false;
        if (!FFDBlocks.MANGROVE_PROPAGULE.canBlockStay(world, base, FFDBlocks.MANGROVE_PROPAGULE.getDefaultState())) {
            return false;
        }
        BlockPos trunk = base.up(tall ? 3 + random.nextInt(5) : 1 + random.nextInt(3));
        int height = (tall ? 4 : 2) + random.nextInt(2) + random.nextInt(tall ? 10 : 5);
        if (!hasTrunkClearance(world, trunk, height, tall ? 3 : 2)) {
            return false;
        }
        Set<BlockPos> roots = new LinkedHashSet<>();
        for (BlockPos middle = base; middle.getY() < trunk.getY(); middle = middle.up()) {
            if (!canGrow(world, middle, true)) {
                return false;
            }
        }
        roots.add(trunk.down());
        for (EnumFacing direction : EnumFacing.Plane.HORIZONTAL) {
            BlockPos start = trunk.offset(direction);
            Set<BlockPos> branch = new LinkedHashSet<>();
            if (!traceRoot(world, random, start, trunk, direction, branch, 0)) {
                return false;
            }
            roots.addAll(branch);
        }

        IBlockState baseState = world.getBlockState(base);
        if (baseState.getBlock() == FFDBlocks.MANGROVE_PROPAGULE && !roots.contains(base)) {
            if (world instanceof World) {
                WaterloggedBlockApi.restoreFluid((World) world, base, baseState, FLAGS);
            } else {
                FFDCanopyFeatures.restoreFluid((FFDFeature.Editor) world, base, baseState);
            }
        }
        for (BlockPos root : roots) {
            placeRoot(world, random, root);
        }
        IBlockState log = FFDBlocks.MANGROVE_LOG.getDefaultState();
        List<BlockPos> foliage = new ArrayList<>();
        for (int layer = 0; layer < height; layer++) {
            BlockPos current = trunk.up(layer);
            FFDFeatureAccess.set(world, current, log, FLAGS);
            BeeNestTreeGeneration.recordPlacement(world, current, log);
            if (layer < height - 1 && random.nextFloat() < 0.5F) {
                EnumFacing facing = EnumFacing.getHorizontal(random.nextInt(4));
                placeBranch(world, random, current, facing, height, tall, log, foliage);
            }
        }
        foliage.add(trunk.up(height));
        Set<BlockPos> leaves = placeLeaves(world, random, foliage);
        decorate(world, random, leaves);
        return true;
    }

    public static boolean hasTrunkClearance(World world, BlockPos trunk, int height, int flareHeight) {
        return hasTrunkClearance((IBlockAccess) world, trunk, height, flareHeight);
    }

    private static boolean hasTrunkClearance(IBlockAccess world, BlockPos trunk, int height, int flareHeight) {
        if (FFDCanopyFeatures.outside(world, trunk.up(height + 1))) {
            return false;
        }
        for (int layer = 0; layer <= height + 1; layer++) {
            int radius = layer < flareHeight ? 0 : 2;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (!canGrow(world, trunk.add(dx, layer, dz), false)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    public static boolean traceRoot(World world, Random random, BlockPos current, BlockPos trunk,
                                    EnumFacing facing, Set<BlockPos> branch, int length) {
        return traceRoot((IBlockAccess) world, random, current, trunk, facing, branch, length);
    }

    private static boolean traceRoot(IBlockAccess world, Random random, BlockPos current, BlockPos trunk,
                                     EnumFacing facing, Set<BlockPos> branch, int length) {
        if (!canGrow(world, current, true) || branch.contains(current)) {
            return true;
        }
        if (length >= MAX_ROOT_LENGTH || branch.size() > MAX_ROOT_LENGTH) {
            return false;
        }
        branch.add(current);
        int distance = Math.abs(current.getX() - trunk.getX()) + Math.abs(current.getY() - trunk.getY())
                + Math.abs(current.getZ() - trunk.getZ());
        if (distance > MAX_ROOT_WIDTH) {
            return traceRoot(world, random, current.down(), trunk, facing, branch, length + 1);
        }
        if (distance > MAX_ROOT_WIDTH - 3) {
            boolean fork = random.nextFloat() < 0.2F;
            return traceRoot(world, random, current.down(), trunk, facing, branch, length + 1)
                    && (!fork || traceRoot(world, random, current.offset(facing).down(), trunk,
                            facing, branch, length + 1));
        }
        BlockPos next = random.nextFloat() < 0.2F || !random.nextBoolean()
                ? current.down() : current.offset(facing);
        return traceRoot(world, random, next, trunk, facing, branch, length + 1);
    }

    public static void placeRoot(World world, Random random, BlockPos pos) {
        placeRoot((IBlockAccess) world, random, pos);
    }

    private static void placeRoot(IBlockAccess world, Random random, BlockPos pos) {
        Block current = world.getBlockState(pos).getBlock();
        if (FFDCanopyFeatures.contentEnabled(world, "muddy_mangrove_roots") && (current == FFDBlocks.MUD || current == FFDBlocks.MUDDY_MANGROVE_ROOTS)) {
            FFDFeatureAccess.set(world, pos, FFDBlocks.MUDDY_MANGROVE_ROOTS.getDefaultState(), FLAGS);
        } else {
            FFDFeatureAccess.set(world, pos, FFDBlocks.MANGROVE_ROOTS.getDefaultState()
                    .withProperty(BlockMangroveRoots.WATERLOGGED, FFDCanopyFeatures.isWaterSource(world, pos)), FLAGS);
            BlockPos above = pos.up();
            if (random.nextBoolean() && mossCarpetAvailable(world) && world.isAirBlock(above)
                    && canPlaceMossCarpet(world, above)) {
                FFDFeatureAccess.set(world, above, FFDBlocks.MOSS_CARPET.getDefaultState(), FLAGS);
            }
        }
    }

    public static void placeBranch(World world, Random random, BlockPos base, EnumFacing facing, int height,
                                   boolean tall, IBlockState log, List<BlockPos> foliage) {
        placeBranch((IBlockAccess) world, random, base, facing, height, tall, log, foliage);
    }

    private static void placeBranch(IBlockAccess world, Random random, BlockPos base, EnumFacing facing, int height,
                                    boolean tall, IBlockState log, List<BlockPos> foliage) {
        int steps = Math.min(height - 1, random.nextInt(tall ? 6 : 4));
        BlockPos tip = base;
        boolean placed = false;
        for (int step = 1; step <= steps; step++) {
            tip = base.offset(facing, step).up(step);
            placed = canGrow(world, tip, false);
            if (placed) {
                FFDFeatureAccess.set(world, tip, log, FLAGS);
                BeeNestTreeGeneration.recordPlacement(world, tip, log);
            }
            foliage.add(tip);
        }
        BlockPos crown = placed ? tip.up() : tip;
        if (crown.getY() - base.getY() > 1) {
            foliage.add(crown);
            foliage.add(crown.down(2));
        }
    }

    public static Set<BlockPos> placeLeaves(World world, Random random, List<BlockPos> crowns) {
        return placeLeaves((IBlockAccess) world, random, crowns);
    }

    private static Set<BlockPos> placeLeaves(IBlockAccess world, Random random, List<BlockPos> crowns) {
        Set<BlockPos> leaves = new LinkedHashSet<>();
        IBlockState state = FFDBlocks.MANGROVE_LEAVES.getDefaultState();
        for (BlockPos crown : crowns) {
            for (int attempt = 0; attempt < 70; attempt++) {
                BlockPos pos = crown.add(random.nextInt(3) - random.nextInt(3),
                        random.nextInt(2) - random.nextInt(2), random.nextInt(3) - random.nextInt(3));
                if (available(world, pos) && leaves.add(pos)) {
                    IBlockState leaf = state.withProperty(BlockModernLeaves.WATERLOGGED,
                            FFDCanopyFeatures.isWaterSource(world, pos));
                    FFDFeatureAccess.set(world, pos, leaf, FLAGS);
                    BeeNestTreeGeneration.recordPlacement(world, pos, leaf);
                }
            }
        }
        return leaves;
    }

    public static void decorate(World world, Random random, Set<BlockPos> leaves) {
        decorate((IBlockAccess) world, random, leaves);
    }

    private static void decorate(IBlockAccess world, Random random, Set<BlockPos> leaves) {
        Set<BlockPos> hanging = new LinkedHashSet<>();
        for (BlockPos leaf : leaves) {
            for (EnumFacing side : EnumFacing.Plane.HORIZONTAL) {
                BlockPos cursor = leaf.offset(side);
                if (random.nextFloat() >= 0.125F || !FFDCanopyFeatures.loaded(world, cursor) || !world.isAirBlock(cursor)) {
                    continue;
                }
                IBlockState vine = Blocks.VINE.getDefaultState()
                        .withProperty(BlockVine.getPropertyFor(side.getOpposite()), true);
                for (int length = 0; length < 5 && !FFDCanopyFeatures.outside(world, cursor)
                        && world.isAirBlock(cursor); length++, cursor = cursor.down()) {
                    FFDFeatureAccess.set(world, cursor, vine, FLAGS);
                }
            }
            BlockPos under = leaf.down();
            if (random.nextFloat() < 0.14F && !FFDCanopyFeatures.outside(world, under.down())
                    && world.isAirBlock(under) && world.isAirBlock(under.down()) && spacedPropagule(hanging, under)) {
                int age = random.nextInt(5);
                if (FFDCanopyFeatures.contentEnabled(world, "mangrove_propagule")) {
                    FFDFeatureAccess.set(world, under, FFDBlocks.MANGROVE_PROPAGULE.hanging(age, false), FLAGS);
                }
                hanging.add(under);
            }
        }
    }

    private static boolean canPlaceMossCarpet(IBlockAccess area, BlockPos pos) {
        return area instanceof World ? FFDBlocks.MOSS_CARPET.canPlaceBlockAt((World) area, pos)
                : !area.isAirBlock(pos.down());
    }

    private static boolean mossCarpetAvailable(IBlockAccess area) {
        return area instanceof World ? FFDItems.isBlockRegistered(FFDBlocks.MOSS_CARPET)
                : FFDCanopyFeatures.mossCarpetEnabled(area);
    }

    public static boolean spacedPropagule(Set<BlockPos> hanging, BlockPos pos) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (hanging.contains(pos.add(dx, 0, dz))) return false;
            }
        }
        return true;
    }

    public static boolean canGrow(World world, BlockPos pos, boolean root) {
        return canGrow((IBlockAccess) world, pos, root);
    }

    private static boolean canGrow(IBlockAccess world, BlockPos pos, boolean root) {
        if (!FFDCanopyFeatures.loaded(world, pos) || FFDCanopyFeatures.outside(world, pos)) {
            return false;
        }
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        return world.isAirBlock(pos) || block == Blocks.WATER || block == Blocks.FLOWING_WATER
                || block == Blocks.VINE || block == Blocks.TALLGRASS || block == FFDBlocks.MOSS_CARPET
                || block == FFDBlocks.MANGROVE_PROPAGULE || block == FFDBlocks.MANGROVE_ROOTS
                || block == FFDBlocks.MUD || block == FFDBlocks.MUDDY_MANGROVE_ROOTS
                || (root ? block == Blocks.SNOW_LAYER : block.isLeaves(state, world, pos)
                        || block == FFDBlocks.MANGROVE_LOG);
    }

    public static boolean available(World world, BlockPos pos) {
        return available((IBlockAccess) world, pos);
    }

    private static boolean available(IBlockAccess world, BlockPos pos) {
        if (!FFDCanopyFeatures.loaded(world, pos) || FFDCanopyFeatures.outside(world, pos)) {
            return false;
        }
        Block block = world.getBlockState(pos).getBlock();
        return world.isAirBlock(pos) || block == Blocks.VINE || block == Blocks.WATER || block == Blocks.FLOWING_WATER;
    }
}
