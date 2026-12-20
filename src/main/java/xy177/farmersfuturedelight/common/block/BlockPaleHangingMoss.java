package xy177.farmersfuturedelight.common.block;

import java.util.Collections;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.IGrowable;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.IShearable;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class BlockPaleHangingMoss extends Block implements IGrowable, IShearable {
    public static final PropertyBool TIP = PropertyBool.create("tip");
    private static final AxisAlignedBB STEM_SHAPE = new AxisAlignedBB(0.0625, 0, 0.0625, 0.9375, 1, 0.9375);
    private static final AxisAlignedBB TIP_SHAPE = new AxisAlignedBB(0.0625, 0.125, 0.0625, 0.9375, 1, 0.9375);

    public BlockPaleHangingMoss() {
        super(Material.PLANTS, MapColor.SILVER);
        setRegistryName(FarmerFutureDelight.MODID, "pale_hanging_moss");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".pale_hanging_moss");
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(0.1F);
        setLightOpacity(0);
        setSoundType(FFDSounds.HANGING_ROOTS);
        setDefaultState(blockState.getBaseState().withProperty(TIP, true));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, TIP);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(TIP, (meta & 1) == 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(TIP) ? 0 : 1;
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return state.withProperty(TIP, world.getBlockState(pos.down()).getBlock() != this);
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return super.canPlaceBlockAt(world, pos) && canStay(world, pos);
    }

    public boolean canStay(IBlockAccess world, BlockPos pos) {
        BlockPos above = pos.up();
        IBlockState support = world.getBlockState(above);
        return support.getBlock() == this || support.getBlock() == FFDBlocks.PALE_OAK_LEAVES
                || support.getBlockFaceShape(world, above, EnumFacing.DOWN) == BlockFaceShape.SOLID;
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        if (!world.isRemote && !canStay(world, pos)) {
            world.scheduleUpdate(pos, this, 1);
        }
        world.markBlockRangeForRenderUpdate(pos, pos);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (!canStay(world, pos)) {
            world.destroyBlock(pos, true);
        }
    }

    public BlockPos growthPosition(World world, BlockPos pos) {
        BlockPos target = pos.down();
        while (world.getBlockState(target).getBlock() == this) {
            target = target.down();
        }
        return target;
    }

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
        BlockPos target = growthPosition(world, pos);
        return target.getY() >= FFDHeightHooks.minY(world) && world.isAirBlock(target);
    }

    @Override
    public boolean canUseBonemeal(World world, Random random, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random random, BlockPos pos, IBlockState state) {
        BlockPos target = growthPosition(world, pos);
        if (target.getY() >= FFDHeightHooks.minY(world) && world.isAirBlock(target)) {
            world.setBlockState(target, getDefaultState(), 3);
        }
    }

    @Override
    public Item getItemDropped(IBlockState state, Random random, int fortune) {
        return Items.AIR;
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        return true;
    }

    @Override
    public boolean isShearable(ItemStack tool, IBlockAccess world, BlockPos pos) {
        return true;
    }

    @Override
    public List<ItemStack> onSheared(ItemStack tool, IBlockAccess world, BlockPos pos, int fortune) {
        return Collections.singletonList(new ItemStack(this));
    }

    @Override
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random random) {
        if (random.nextInt(500) == 0) {
            Block support = world.getBlockState(pos.up()).getBlock();
            if (support == FFDBlocks.PALE_OAK_LOG || support == FFDBlocks.PALE_OAK_WOOD
                    || support == FFDBlocks.STRIPPED_PALE_OAK_LOG || support == FFDBlocks.STRIPPED_PALE_OAK_WOOD
                    || support == FFDBlocks.PALE_OAK_LEAVES) {
                world.playSound(pos.getX(), pos.getY(), pos.getZ(), FFDSounds.PALE_HANGING_MOSS_IDLE,
                        SoundCategory.BLOCKS, 1.0F, 1.0F, false);
            }
        }
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return getActualState(state, world, pos).getValue(TIP) ? TIP_SHAPE : STEM_SHAPE;
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return NULL_AABB;
    }

    @Override
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    public EnumPushReaction getMobilityFlag(IBlockState state) {
        return EnumPushReaction.DESTROY;
    }
}
