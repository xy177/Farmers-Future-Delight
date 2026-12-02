package xy177.farmersfuturedelight.common.block;

import java.util.Random;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.tile.TileEntitySculkCatalyst;

public final class BlockSculkCatalyst extends BlockSculk {
    public static final PropertyBool BLOOM = PropertyBool.create("bloom");
    public static final int BLOOM_TICKS = 8;

    public BlockSculkCatalyst() {
        super("sculk_catalyst", MapColor.BLACK, 3.0F, FFDSounds.SCULK_CATALYST, 5);
        setDefaultState(blockState.getBaseState().withProperty(BLOOM, false));
        setLightLevel(6.0F / 15.0F);
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, BLOOM);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(BLOOM, (meta & 1) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(BLOOM) ? 1 : 0;
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileEntitySculkCatalyst();
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (!world.isRemote && state.getValue(BLOOM)) world.setBlockState(pos, state.withProperty(BLOOM, false), 3);
    }
}
