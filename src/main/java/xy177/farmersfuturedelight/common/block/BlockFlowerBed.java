package xy177.farmersfuturedelight.common.block;

import java.util.Random;

import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.IBlockAccess;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.worldgen.FFDLushCaveBlockProvider;

public class BlockFlowerBed extends BlockSegmentedPlant implements IGrowable {
    public static final PropertyInteger AMOUNT = PropertyInteger.create("flower_amount", 1, 4);

    public BlockFlowerBed(String name, SoundType sound) {
        super(name, sound, 3.0D / 16.0D);
    }

    @Override
    public PropertyInteger getAmountProperty() {
        return AMOUNT;
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return canPlaceForGeneration(world, pos);
    }

    @Override
    protected boolean canSustainBush(IBlockState state) {
        return super.canSustainBush(state) || state.getBlock() == Blocks.MYCELIUM
                || state.getBlock() == FFDBlocks.MUD || state.getBlock() == FFDBlocks.MUDDY_MANGROVE_ROOTS
                || FFDLushCaveBlockProvider.get().isMossBlock(state)
                || FFDLushCaveBlockProvider.get().isRootedDirt(state);
    }

    @Override
    public boolean canBlockStay(World world, BlockPos pos, IBlockState state) {
        return canSustainBush(world.getBlockState(pos.down())) || super.canBlockStay(world, pos, state);
    }

    public boolean canPlaceForGeneration(IBlockAccess area, BlockPos pos) {
        if (!area.getBlockState(pos).getBlock().isReplaceable(area, pos)) return false;
        if (area instanceof World) return canBlockStay((World) area, pos, getDefaultState());
        BlockPos below = pos.down();
        IBlockState state = area.getBlockState(below);
        return canSustainBush(state) || state.getBlock().canSustainPlant(state, area, below, EnumFacing.UP, this);
    }

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
        return true;
    }

    @Override
    public boolean canUseBonemeal(World world, Random random, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random random, BlockPos pos, IBlockState state) {
        int amount = state.getValue(AMOUNT);
        if (amount == 4) {
            spawnAsEntity(world, pos, new ItemStack(this));
        } else {
            world.setBlockState(pos, state.withProperty(AMOUNT, amount + 1), 3);
        }
    }
}
