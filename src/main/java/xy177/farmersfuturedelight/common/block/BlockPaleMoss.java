package xy177.farmersfuturedelight.common.block;

import xy177.farmersfuturedelight.common.FFDConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;

public final class BlockPaleMoss extends BlockMoss {
    public BlockPaleMoss() {
        super("pale_moss_block");
        setHarvestLevel("hoe", 0);
    }

    @Override
    public MapColor getMapColor(IBlockState state, IBlockAccess world, BlockPos pos) {
        return MapColor.SILVER;
    }

    @Override
    public boolean canSustainPlant(IBlockState state, IBlockAccess world, BlockPos pos,
                                   EnumFacing direction, net.minecraftforge.common.IPlantable plantable) {
        if (direction == EnumFacing.UP && plantable.getPlantType(world, pos.up())
                == net.minecraftforge.common.EnumPlantType.Plains) {
            return true;
        }
        return super.canSustainPlant(state, world, pos, direction, plantable);
    }

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
        return world.isAirBlock(pos.up());
    }

    @Override
    public boolean canUseBonemeal(World world, Random random, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random random, BlockPos pos, IBlockState state) {
        if (canGrow(world, pos, state, false)) {
            spread(world, random, pos.up(), 1, 2, 0.6F, 3);
        }
    }

    public static boolean isPaleMossReplaceable(IBlockState state) {
        net.minecraft.block.Block block = state.getBlock();
        return isMossReplaceable(state) || block == FFDBlocks.PALE_MOSS_BLOCK
                || block == FFDBlocks.DEEPSLATE || block == FFDBlocks.TUFF
                || block == FFDBlocks.MUD || block == FFDBlocks.MUDDY_MANGROVE_ROOTS;
    }

    public void spread(World world, Random random, BlockPos origin, int minRadius, int maxRadius,
                       float vegetationChance, int flags) {
        int width = 1 + minRadius + random.nextInt(maxRadius - minRadius + 1);
        int depth = 1 + minRadius + random.nextInt(maxRadius - minRadius + 1);
        List<BlockPos> surfaces = new ArrayList<>();
        for (int x = -width; x <= width; x++) {
            for (int z = -depth; z <= depth; z++) {
                boolean xEdge = Math.abs(x) == width;
                boolean zEdge = Math.abs(z) == depth;
                BlockPos column = origin.add(x, 0, z);
                if (xEdge && zEdge || (xEdge || zEdge) && random.nextFloat() > 0.75F
                        || !world.isBlockLoaded(column)) {
                    continue;
                }
                BlockPos air = findSurface(world, column);
                if (air == null) {
                    continue;
                }
                BlockPos ground = air.down();
                IBlockState soil = world.getBlockState(ground);
                if (!soil.isSideSolid(world, ground, EnumFacing.UP) || !isPaleMossReplaceable(soil)) {
                    continue;
                }
                if (soil.getBlock() != this) {
                    world.setBlockState(ground, getDefaultState(), flags);
                }
                surfaces.add(air);
            }
        }
        for (BlockPos air : surfaces) {
            if (random.nextFloat() >= vegetationChance || !world.isAirBlock(air)) {
                continue;
            }
            int choice = random.nextInt(60);
            if (choice < 25) {
                if (FFDConfig.isContentEnabled("pale_moss_carpet")) {
                    FFDBlocks.PALE_MOSS_CARPET.place(world, air, random, flags);
                }
            } else if (choice < 50) {
                world.setBlockState(air, Blocks.TALLGRASS.getDefaultState()
                        .withProperty(BlockTallGrass.TYPE, BlockTallGrass.EnumType.GRASS), flags);
            } else if (world.isAirBlock(air.up())) {
                Blocks.DOUBLE_PLANT.placeAt(world, air, BlockDoublePlant.EnumPlantType.GRASS, flags);
            }
        }
    }
}
