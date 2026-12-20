package xy177.farmersfuturedelight.common.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public class BlockAzaleaLeaves extends BlockModernLeaves {
    public BlockAzaleaLeaves(boolean flowering) {
        super(flowering ? "flowering_azalea_leaves" : "azalea_leaves", FFDSounds.AZALEA_LEAVES,
                () -> flowering ? FFDBlocks.FLOWERING_AZALEA : FFDBlocks.AZALEA);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos fromPos) {
        super.neighborChanged(state, world, pos, block, fromPos);
        checkDecayAfterNeighborChange(world, pos);
    }

    @Override
    protected void tickDecay(World world, BlockPos pos, IBlockState state, Random random) {
        tickDecayWithModernDistance(world, pos, state);
    }
}
