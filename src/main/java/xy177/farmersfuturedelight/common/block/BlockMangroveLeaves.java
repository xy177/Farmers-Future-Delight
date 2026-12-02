package xy177.farmersfuturedelight.common.block;

import java.util.Random;

import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;

public final class BlockMangroveLeaves extends BlockModernLeaves implements IGrowable {
    public BlockMangroveLeaves() {
        super("mangrove_leaves", SoundType.PLANT, () -> Blocks.AIR);
    }

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
        return world.isAirBlock(pos.down());
    }

    @Override
    public boolean canUseBonemeal(World world, Random random, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random random, BlockPos pos, IBlockState state) {
        if (world.isAirBlock(pos.down())) {
            world.setBlockState(pos.down(), FFDBlocks.MANGROVE_PROPAGULE.hanging(0, false), 3);
        }
    }
}
