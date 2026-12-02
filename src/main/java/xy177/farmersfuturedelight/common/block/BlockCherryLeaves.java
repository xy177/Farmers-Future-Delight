package xy177.farmersfuturedelight.common.block;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.client.particle.ParticleCherryLeaf;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class BlockCherryLeaves extends BlockModernLeaves {
    private static final int MAX_DISTANCE = 6;

    public BlockCherryLeaves() {
        super("cherry_leaves", FFDSounds.CHERRY_LEAVES, () -> FFDBlocks.CHERRY_SAPLING);
    }

    @Override
    public MapColor getMapColor(IBlockState state, IBlockAccess world, BlockPos pos) {
        return MapColor.PINK;
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos,
                                Block block, BlockPos fromPos) {
        super.neighborChanged(state, world, pos, block, fromPos);
        IBlockState current = world.getBlockState(pos);
        if (!world.isRemote && current.getBlock() == this && current.getValue(DECAYABLE)
                && !current.getValue(CHECK_DECAY)) {
            world.setBlockState(pos, current.withProperty(CHECK_DECAY, true), 4);
        }
    }

    @Override
    protected void tickDecay(World world, BlockPos pos, IBlockState state, Random random) {
        if (world.isRemote || !state.getValue(DECAYABLE) || !state.getValue(CHECK_DECAY)
                || !world.isAreaLoaded(pos.add(-MAX_DISTANCE, 0, -MAX_DISTANCE),
                        pos.add(MAX_DISTANCE, 0, MAX_DISTANCE))) {
            return;
        }
        if (hasSupport(world, pos)) {
            world.setBlockState(pos, state.withProperty(CHECK_DECAY, false), 4);
        } else {
            dropBlockAsItem(world, pos, state, 0);
            WaterloggedBlockApi.restoreFluid(world, pos, state, 3);
        }
    }

    private static boolean hasSupport(World world, BlockPos origin) {
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        frontier.add(origin);
        visited.add(origin);
        for (int distance = 1; distance <= MAX_DISTANCE && !frontier.isEmpty(); distance++) {
            int layerSize = frontier.size();
            for (int index = 0; index < layerSize; index++) {
                BlockPos pos = frontier.removeFirst();
                for (EnumFacing facing : EnumFacing.values()) {
                    BlockPos adjacent = pos.offset(facing);
                    if (!visited.add(adjacent)) {
                        continue;
                    }
                    IBlockState state = world.getBlockState(adjacent);
                    Block block = state.getBlock();
                    if (block.canSustainLeaves(state, world, adjacent)) {
                        return true;
                    }
                    if (distance < MAX_DISTANCE && block.isLeaves(state, world, adjacent)) {
                        frontier.addLast(adjacent);
                    }
                }
            }
        }
        return false;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random random) {
        if (random.nextInt(10) == 0 && !world.getBlockState(pos.down())
                .isSideSolid(world, pos.down(), EnumFacing.UP)) {
            ParticleCherryLeaf.spawn(world, pos.getX() + random.nextDouble(), pos.getY() - 0.05D,
                    pos.getZ() + random.nextDouble(), random);
        }
    }
}
