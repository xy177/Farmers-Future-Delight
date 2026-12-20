package xy177.farmersfuturedelight.common.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.client.SpringEnvironmentEffects;
import xy177.farmersfuturedelight.client.particle.ParticleCherryLeaf;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;

public final class BlockPoplarLeaves extends BlockModernLeaves {
    private final MapColor mapColor;
    private final String color;

    public BlockPoplarLeaves(String color, MapColor mapColor) {
        super(color + "_poplar_leaves", SoundType.PLANT, () -> FFDBlocks.POPLAR_SAPLING);
        this.color = color;
        this.mapColor = mapColor;
    }

    @Override
    public MapColor getMapColor(IBlockState state, IBlockAccess world, BlockPos pos) {
        return mapColor;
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

    @SideOnly(Side.CLIENT)
    @Override
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random random) {
        if (SpringEnvironmentEffects.shouldSpawnLeaf(world, pos, random, 0.01F)) {
            ParticleCherryLeaf.spawnPoplar(world, pos.getX() + random.nextDouble(), pos.getY() - 0.05D,
                    pos.getZ() + random.nextDouble(), random, color);
        }
    }
}
