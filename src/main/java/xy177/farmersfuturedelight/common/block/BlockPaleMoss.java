package xy177.farmersfuturedelight.common.block;

import xy177.farmersfuturedelight.common.FFDConfig;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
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
import xy177.farmersfuturedelight.common.worldgen.FFDFeature;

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
        spread((IBlockAccess) world, random, origin, minRadius, maxRadius, vegetationChance, flags,
                FFDConfig.isContentEnabled("pale_moss_carpet"));
    }

    public void spread(FFDFeature.Editor area, Random random, BlockPos origin, int minRadius, int maxRadius,
                       float vegetationChance, int flags, boolean carpet) {
        spread((IBlockAccess) area, random, origin, minRadius, maxRadius, vegetationChance, flags, carpet);
    }

    private void spread(IBlockAccess area, Random random, BlockPos origin, int minRadius, int maxRadius,
                        float vegetationChance, int flags, boolean carpet) {
        int width = 1 + minRadius + random.nextInt(maxRadius - minRadius + 1);
        int depth = 1 + minRadius + random.nextInt(maxRadius - minRadius + 1);
        World world = area instanceof World ? (World) area : null;
        ObjectArrayList<BlockPos> surfaces = new ObjectArrayList<>();
        for (int x = -width; x <= width; x++) {
            for (int z = -depth; z <= depth; z++) {
                boolean xEdge = Math.abs(x) == width;
                boolean zEdge = Math.abs(z) == depth;
                BlockPos column = origin.add(x, 0, z);
                if (xEdge && zEdge || (xEdge || zEdge) && random.nextFloat() > 0.75F
                        || world != null && !world.isBlockLoaded(column)) {
                    continue;
                }
                BlockPos air = findSurface(area, column);
                if (air == null) {
                    continue;
                }
                BlockPos ground = air.down();
                IBlockState soil = area.getBlockState(ground);
                if (!soil.isSideSolid(area, ground, EnumFacing.UP) || !isPaleMossReplaceable(soil)) {
                    continue;
                }
                if (soil.getBlock() != this) {
                    set(area, ground, getDefaultState(), flags);
                }
                surfaces.add(air);
            }
        }
        Object[] positions = surfaces.elements();
        for (int i = 0, count = surfaces.size(); i < count; i++) {
            BlockPos air = (BlockPos) positions[i];
            if (random.nextFloat() >= vegetationChance || !area.isAirBlock(air)) {
                continue;
            }
            int choice = random.nextInt(60);
            if (choice < 25) {
                if (carpet) {
                    if (world != null) FFDBlocks.PALE_MOSS_CARPET.place(world, air, random, flags);
                    else FFDBlocks.PALE_MOSS_CARPET.place((FFDFeature.Editor) area, air, random, flags);
                }
            } else if (choice < 50) {
                set(area, air, Blocks.TALLGRASS.getDefaultState()
                        .withProperty(BlockTallGrass.TYPE, BlockTallGrass.EnumType.GRASS), flags);
            } else if (area.isAirBlock(air.up())) {
                if (world != null) {
                    Blocks.DOUBLE_PLANT.placeAt(world, air, BlockDoublePlant.EnumPlantType.GRASS, flags);
                } else {
                    IBlockState plant = Blocks.DOUBLE_PLANT.getDefaultState();
                    set(area, air, plant.withProperty(BlockDoublePlant.HALF, BlockDoublePlant.EnumBlockHalf.LOWER)
                            .withProperty(BlockDoublePlant.VARIANT, BlockDoublePlant.EnumPlantType.GRASS), flags);
                    set(area, air.up(), plant.withProperty(BlockDoublePlant.HALF, BlockDoublePlant.EnumBlockHalf.UPPER), flags);
                }
            }
        }
    }

    static void set(IBlockAccess area, BlockPos pos, IBlockState state, int flags) {
        if (area instanceof World) {
            ((World) area).setBlockState(pos, state, flags);
        } else {
            FFDFeature.Editor editor = (FFDFeature.Editor) area;
            if (pos.getY() >= editor.minY() && pos.getY() < editor.maxYExclusive()
                    && editor.getBlockState(pos) != state) editor.set(pos, state);
        }
    }
}
