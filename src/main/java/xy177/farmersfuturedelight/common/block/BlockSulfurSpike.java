package xy177.farmersfuturedelight.common.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.registry.FFDSulfurContent;

public final class BlockSulfurSpike extends BlockPointedDripstone {
    public BlockSulfurSpike() {
        super("sulfur_spike", FFDSounds.SULFUR_SPIKE);
        setHarvestLevel(null, -1);
    }

    @Override
    public MapColor getMapColor(IBlockState state, IBlockAccess world, BlockPos pos) {
        return MapColor.YELLOW;
    }

    @Override
    protected SoundEvent getLandingSound() {
        return FFDSounds.SULFUR_SPIKE_LAND;
    }

    @Override
    protected boolean isGrowthBase(IBlockState state) {
        return state.getBlock() == FFDSulfurContent.SULFUR;
    }

    @Override
    protected int getMaxGrowthLength() {
        return 2;
    }
}
