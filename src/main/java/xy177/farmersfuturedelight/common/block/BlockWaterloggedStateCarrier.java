package xy177.farmersfuturedelight.common.block;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public final class BlockWaterloggedStateCarrier extends Block {
    public BlockWaterloggedStateCarrier() {
        super(Material.BARRIER);
        setBlockUnbreakable();
        setResistance(6000000.0F);
        disableStats();
    }

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        return EnumBlockRenderType.INVISIBLE;
    }

    @Override
    public SoundType getSoundType(IBlockState state, World world, BlockPos pos, @Nullable Entity entity) {
        Block block = state.getBlock();
        return block instanceof BlockWaterloggedStateCarrier
                ? super.getSoundType(state, world, pos, entity)
                : block.getSoundType(state, world, pos, entity);
    }
}
