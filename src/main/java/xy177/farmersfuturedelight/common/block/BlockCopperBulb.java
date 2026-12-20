package xy177.farmersfuturedelight.common.block;

import net.minecraft.block.Block;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.block.CopperWeathering.WeatherState;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class BlockCopperBulb extends BlockWeatheringCopper {
    public static final PropertyBool LIT = PropertyBool.create("lit");
    public static final PropertyBool POWERED = PropertyBool.create("powered");
    private static final int[] LIGHT_BY_AGE = {15, 12, 8, 4};

    public BlockCopperBulb(String name, WeatherState age, boolean waxed) {
        super(name, age, waxed);
        setSoundType(FFDSounds.COPPER_BULB);
        setDefaultState(blockState.getBaseState().withProperty(LIT, false).withProperty(POWERED, false));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, LIT, POWERED);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(LIT, (meta & 1) != 0).withProperty(POWERED, (meta & 2) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return (state.getValue(LIT) ? 1 : 0) | (state.getValue(POWERED) ? 2 : 0);
    }

    @Override
    public int getLightValue(IBlockState state) {
        return state.getValue(LIT) ? LIGHT_BY_AGE[getWeatherState().ordinal()] : 0;
    }

    @Override
    public boolean isNormalCube(IBlockState state, IBlockAccess world, BlockPos pos) {
        return false;
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        return state.getValue(LIT) ? 15 : 0;
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        updateSignal(state, world, pos);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos source) {
        updateSignal(state, world, pos);
    }

    public void updateSignal(IBlockState state, World world, BlockPos pos) {
        if (world.isRemote) return;
        boolean powered = world.isBlockPowered(pos);
        if (powered == state.getValue(POWERED)) return;
        if (powered) {
            state = state.cycleProperty(LIT);
            world.playSound(null, pos, state.getValue(LIT) ? FFDSounds.COPPER_BULB_TURN_ON
                    : FFDSounds.COPPER_BULB_TURN_OFF, SoundCategory.BLOCKS, 1.0F, 1.0F);
        }
        world.setBlockState(pos, state.withProperty(POWERED, powered), 3);
    }
}
