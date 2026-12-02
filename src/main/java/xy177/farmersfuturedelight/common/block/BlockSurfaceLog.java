package xy177.farmersfuturedelight.common.block;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

public final class BlockSurfaceLog extends BlockStrippedLog {
    public BlockSurfaceLog(String name, MapColor mapColor) {
        this(name, mapColor, SoundType.WOOD);
    }

    public BlockSurfaceLog(String name, MapColor mapColor, SoundType sound) {
        super(name, mapColor);
        setSoundType(sound);
    }

    @Override
    public boolean isWood(IBlockAccess world, BlockPos pos) {
        return true;
    }

    @Override
    public boolean canSustainLeaves(IBlockState state, IBlockAccess world, BlockPos pos) {
        return true;
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        super.breakBlock(world, pos, state);
        if (!world.isAreaLoaded(pos.add(-1, 0, -1), pos.add(1, 0, 1))) {
            return;
        }
        for (BlockPos.MutableBlockPos neighbor : BlockPos.getAllInBoxMutable(
                pos.add(-1, -1, -1), pos.add(1, 1, 1))) {
            IBlockState leaves = world.getBlockState(neighbor);
            leaves.getBlock().beginLeavesDecay(leaves, world, neighbor);
        }
    }
}
