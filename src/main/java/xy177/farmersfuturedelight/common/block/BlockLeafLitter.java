package xy177.farmersfuturedelight.common.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class BlockLeafLitter extends BlockSegmentedPlant {
    public static final PropertyInteger AMOUNT = PropertyInteger.create("segment_amount", 1, 4);

    public BlockLeafLitter() {
        super("leaf_litter", FFDSounds.LEAF_LITTER, 1.0D / 16.0D);
    }

    @Override
    public PropertyInteger getAmountProperty() {
        return AMOUNT;
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return canBlockStay(world, pos, getDefaultState());
    }

    @Override
    public boolean canBlockStay(World world, BlockPos pos, IBlockState state) {
        return canPlaceForGeneration(world, pos);
    }

    public boolean canPlaceForGeneration(IBlockAccess area, BlockPos pos) {
        BlockPos ground = pos.down();
        return area.getBlockState(ground).isSideSolid(area, ground, EnumFacing.UP);
    }

    @Override
    public boolean isReplaceable(IBlockAccess world, BlockPos pos) {
        return true;
    }

    @Override
    public MapColor getMapColor(IBlockState state, IBlockAccess world, BlockPos pos) {
        return MapColor.BROWN;
    }
}
