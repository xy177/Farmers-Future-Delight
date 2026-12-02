package xy177.farmersfuturedelight.common.block;

import java.util.Random;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;

public final class BlockTorchflowerCrop extends BlockCrops {
    private static final PropertyInteger STAGE = PropertyInteger.create("age", 0, 1);
    private static final AxisAlignedBB[] SHAPES = {
            new AxisAlignedBB(5 / 16.0D, 0, 5 / 16.0D, 11 / 16.0D, 6 / 16.0D, 11 / 16.0D),
            new AxisAlignedBB(5 / 16.0D, 0, 5 / 16.0D, 11 / 16.0D, 10 / 16.0D, 11 / 16.0D)
    };

    public BlockTorchflowerCrop() {
        setRegistryName(FarmerFutureDelight.MODID, "torchflower_crop");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".torchflower");
    }

    @Override
    protected PropertyInteger getAgeProperty() {
        return STAGE;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, STAGE);
    }

    @Override
    public int getMaxAge() {
        return 2;
    }

    @Override
    public IBlockState withAge(int age) {
        return age >= getMaxAge() ? FFDBlocks.TORCHFLOWER.getDefaultState() : super.withAge(age);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(STAGE, Math.min(meta, 1));
    }

    @Override
    protected Item getSeed() {
        return FFDItems.TORCHFLOWER_SEEDS;
    }

    @Override
    protected Item getCrop() {
        return FFDItems.TORCHFLOWER;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return SHAPES[getAge(state)];
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (random.nextInt(3) != 0) super.updateTick(world, pos, state, random);
    }

    @Override
    protected int getBonemealAgeIncrease(World world) {
        return 1;
    }
}
