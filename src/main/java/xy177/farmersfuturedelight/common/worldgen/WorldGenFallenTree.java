package xy177.farmersfuturedelight.common.worldgen;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockVine;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;

final class WorldGenFallenTree {
    private static final int FLAGS = 2 | 16;

    private WorldGenFallenTree() {
    }

    static boolean generate(World world, BlockPos stump, Biome biome) {
        ResourceLocation id = biome.getRegistryName();
        if (id == null) {
            return false;
        }
        Random random = new Random(world.getSeed() ^ stump.toLong() ^ 0x64EF412E5L);
        Tree tree = choose(id.getResourcePath(), random.nextFloat());
        if (tree == null || !world.isBlockLoaded(stump)
                || !canReplace(world, stump) || !stableGround(world, stump)) {
            return false;
        }

        IBlockState log = Blocks.LOG.getDefaultState().withProperty(BlockOldLog.VARIANT, tree.wood);
        world.setBlockState(stump, log, FLAGS);
        if (tree == Tree.OAK || tree == Tree.JUNGLE) {
            for (EnumFacing side : EnumFacing.Plane.HORIZONTAL) {
                BlockPos vine = stump.offset(side);
                if (random.nextInt(3) != 0 && world.isBlockLoaded(vine) && world.isAirBlock(vine)) {
                    world.setBlockState(vine, Blocks.VINE.getDefaultState()
                            .withProperty(BlockVine.getPropertyFor(side.getOpposite()), true), FLAGS);
                }
            }
        }

        EnumFacing direction = EnumFacing.getHorizontal(random.nextInt(4));
        int length = tree.minLength - 2 + random.nextInt(tree.maxLength - tree.minLength + 1);
        BlockPos start = findTrunkStart(world, stump.offset(direction, 2 + random.nextInt(2)).up());
        if (start == null) {
            return true;
        }
        int gap = 0;
        for (int segment = 0; segment < length; segment++) {
            BlockPos pos = start.offset(direction, segment);
            if (!world.isBlockLoaded(pos) || !canReplace(world, pos)) {
                return true;
            }
            gap = stableGround(world, pos) ? 0 : gap + 1;
            if (gap > 2) {
                return true;
            }
        }

        BlockLog.EnumAxis axis = BlockLog.EnumAxis.fromFacingAxis(direction.getAxis());
        IBlockState fallen = log.withProperty(BlockLog.LOG_AXIS, axis);
        for (int segment = 0; segment < length; segment++) {
            BlockPos pos = start.offset(direction, segment);
            world.setBlockState(pos, fallen, FLAGS);
            if (random.nextFloat() < 0.1F && world.isAirBlock(pos.up())) {
                world.setBlockState(pos.up(), (random.nextInt(3) < 2 ? Blocks.RED_MUSHROOM
                        : Blocks.BROWN_MUSHROOM).getDefaultState(), FLAGS);
            }
        }
        return true;
    }

    public static BlockPos findTrunkStart(World world, BlockPos pos) {
        for (int drop = 0; drop <= 5; drop++, pos = pos.down()) {
            if (!world.isBlockLoaded(pos)) {
                return null;
            }
            if (canReplace(world, pos) && stableGround(world, pos)) {
                return pos;
            }
        }
        return null;
    }

    public static boolean canReplace(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        return world.isAirBlock(pos) || state.getMaterial() == Material.WATER
                || block.isLeaves(state, world, pos) || block == Blocks.VINE
                || block == FFDBlocks.GLOW_LICHEN || block == FFDBlocks.LEAF_LITTER
                || block == FFDBlocks.WILDFLOWERS || block instanceof BlockBush && state.getMaterial().isReplaceable();
    }

    public static boolean stableGround(World world, BlockPos pos) {
        BlockPos ground = pos.down();
        return world.getBlockState(ground).isSideSolid(world, ground, EnumFacing.UP);
    }

    public static Tree choose(String biome, float roll) {
        if (biome.contains("birch_forest")) {
            if (biome.startsWith("mutated_") || biome.startsWith("old_growth_")) {
                if (roll < 0.00625F) {
                    return Tree.TALL_BIRCH;
                }
                return roll < 0.012460938F ? Tree.BIRCH : null;
            }
            return roll < 0.0125F ? Tree.BIRCH : null;
        }
        if (biome.contains("forest") && !biome.contains("windswept") || biome.equals("mesa_rock")
                || biome.equals("wooded_badlands")) {
            if (biome.equals("mutated_forest") || biome.equals("flower_forest")) {
                return roll < 0.0025F ? Tree.BIRCH : null;
            }
            if (biome.contains("roofed_forest") || biome.equals("dark_forest")) {
                if (roll < 0.000771875F) return Tree.BIRCH;
                return roll < 0.003851656F ? Tree.OAK : null;
            }
            if (biome.equals("forest") || biome.equals("forest_hills")) {
                if (roll < 0.0025F) return Tree.BIRCH;
                return roll < 0.0114775F ? Tree.OAK : null;
            }
            return roll < 0.0125F ? Tree.OAK : null;
        }
        if (biome.contains("jungle")) {
            float chance = biome.contains("edge") || biome.equals("sparse_jungle") ? 0.005625F : 0.00375F;
            return roll < chance ? Tree.JUNGLE : null;
        }
        if (biome.contains("taiga") || biome.equals("ice_flats") || biome.equals("mutated_ice_flats")) {
            return roll < (biome.contains("taiga") ? 0.008333333F : 0.0125F) ? Tree.SPRUCE : null;
        }
        if (biome.startsWith("extreme_hills") || biome.startsWith("windswept_") && !biome.endsWith("savanna")) {
            if (roll < 0.008325F) return Tree.SPRUCE;
            return roll < 0.012051222F ? Tree.OAK : null;
        }
        if (biome.endsWith("plains") || biome.startsWith("savanna") || biome.startsWith("mutated_savanna")
                || biome.equals("windswept_savanna")) {
            return roll < (biome.endsWith("plains") ? 0.008333333F : 0.0025F) ? Tree.OAK : null;
        }
        return null;
    }

    private enum Tree {
        OAK(BlockPlanks.EnumType.OAK, 4, 7),
        BIRCH(BlockPlanks.EnumType.BIRCH, 5, 8),
        TALL_BIRCH(BlockPlanks.EnumType.BIRCH, 5, 15),
        SPRUCE(BlockPlanks.EnumType.SPRUCE, 6, 10),
        JUNGLE(BlockPlanks.EnumType.JUNGLE, 4, 11);

        private final BlockPlanks.EnumType wood;
        private final int minLength;
        private final int maxLength;

        Tree(BlockPlanks.EnumType wood, int minLength, int maxLength) {
            this.wood = wood;
            this.minLength = minLength;
            this.maxLength = maxLength;
        }
    }
}
