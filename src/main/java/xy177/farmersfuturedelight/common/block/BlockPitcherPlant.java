package xy177.farmersfuturedelight.common.block;

import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockDoublePlant.EnumBlockHalf;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDItems;

import static xy177.farmersfuturedelight.common.block.BlockPitcherCrop.HALF;

public final class BlockPitcherPlant extends BlockBush {
    private static final AxisAlignedBB LOWER = BlockPitcherCrop.column(10, 0, 16);
    private static final AxisAlignedBB UPPER = BlockPitcherCrop.column(10, 0, 15);

    public BlockPitcherPlant() {
        setRegistryName(FarmerFutureDelight.MODID, "pitcher_plant");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".pitcher_plant");
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setDefaultState(blockState.getBaseState().withProperty(HALF, EnumBlockHalf.LOWER));
        setTickRandomly(false);
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, HALF);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(HALF, (meta & 1) == 0 ? EnumBlockHalf.LOWER : EnumBlockHalf.UPPER);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(HALF) == EnumBlockHalf.UPPER ? 1 : 0;
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return pos.getY() + 1 < world.getHeight() && world.isAirBlock(pos.up()) && super.canPlaceBlockAt(world, pos);
    }

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        if (!world.isRemote) world.setBlockState(pos.up(), state.withProperty(HALF, EnumBlockHalf.UPPER), 3);
    }

    @Override
    public boolean canBlockStay(World world, BlockPos pos, IBlockState state) {
        if (state.getValue(HALF) == EnumBlockHalf.UPPER) {
            return BlockPitcherCrop.isHalf(world.getBlockState(pos.down()), this, EnumBlockHalf.LOWER);
        }
        return super.canBlockStay(world, pos, state)
                && BlockPitcherCrop.isHalf(world.getBlockState(pos.up()), this, EnumBlockHalf.UPPER);
    }

    @Override
    public void onBlockHarvested(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        if (player.capabilities.isCreativeMode && state.getValue(HALF) == EnumBlockHalf.UPPER
                && BlockPitcherCrop.isHalf(world.getBlockState(pos.down()), this, EnumBlockHalf.LOWER)) {
            world.setBlockToAir(pos.down());
        }
        super.onBlockHarvested(world, pos, state, player);
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        if (state.getValue(HALF) == EnumBlockHalf.LOWER) drops.add(new ItemStack(FFDItems.PITCHER_PLANT));
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return state.getValue(HALF) == EnumBlockHalf.UPPER ? UPPER : LOWER;
    }

    @Override
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT;
    }
}
