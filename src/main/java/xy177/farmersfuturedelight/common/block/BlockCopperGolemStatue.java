package xy177.farmersfuturedelight.common.block;

import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.Mirror;
import net.minecraft.util.NonNullList;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDCompat;
import xy177.farmersfuturedelight.common.block.CopperWeathering.WeatherState;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.tile.TileEntityCopperGolemStatue;

public final class BlockCopperGolemStatue extends BlockWeatheringCopper {
    public static final PropertyEnum<Pose> POSE = PropertyEnum.create("copper_golem_pose", Pose.class);
    private static final AxisAlignedBB SHAPE = new AxisAlignedBB(3.0D / 16.0D, 0, 3.0D / 16.0D,
            13.0D / 16.0D, 14.0D / 16.0D, 13.0D / 16.0D);
    public static final PropertyEnum<EnumFacing> FACING = BlockHorizontal.FACING;

    public BlockCopperGolemStatue(String name, WeatherState age, boolean waxed) {
        super(name, age, waxed);
        setResistance(10.0F);
        setHarvestLevel("pickaxe", 0);
        setSoundType(FFDSounds.COPPER_GOLEM_STATUE);
        setLightOpacity(0);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
                .withProperty(POSE, Pose.STANDING));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, POSE);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
                .withProperty(POSE, Pose.fromId(meta >> 2 & 3));
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex() | state.getValue(POSE).ordinal() << 2;
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float hitX, float hitY,
                                            float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
        return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite())
                .withProperty(POSE, getItemPose(placer.getHeldItem(hand)));
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rotation) {
        return state.withProperty(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirror) {
        return withRotation(state, mirror.toRotation(state.getValue(FACING)));
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return SHAPE;
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        return EnumBlockRenderType.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileEntityCopperGolemStatue();
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if (!(world.getBlockState(pos).getBlock() instanceof BlockCopperGolemStatue)) {
            super.breakBlock(world, pos, state);
            world.updateComparatorOutputLevel(pos, this);
        }
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        return state.getValue(POSE).ordinal() + 1;
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
                                    EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
        ItemStack stack = player.getHeldItem(hand);
        if (stack.getItem() instanceof ItemAxe || (!isWaxed() && FFDCompat.isCompatibleHoneycomb(stack))) {
            return false;
        }
        if (!world.isRemote) {
            world.setBlockState(pos, state.withProperty(POSE, Pose.fromId((state.getValue(POSE).ordinal() + 1) & 3)), 3);
            world.updateComparatorOutputLevel(pos, this);
            world.playSound(null, pos, FFDSounds.COPPER_GOLEM_BECOME_STATUE, SoundCategory.BLOCKS, 1.0F, 1.0F);
        }
        return true;
    }

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        if (stack.hasDisplayName()) {
            TileEntity tile = world.getTileEntity(pos);
            if (tile instanceof TileEntityCopperGolemStatue) {
                ((TileEntityCopperGolemStatue) tile).setCustomName(stack.getDisplayName());
            }
        }
    }

    @Override
    public ItemStack getPickBlock(IBlockState state, RayTraceResult target, World world, BlockPos pos,
                                  EntityPlayer player) {
        return createStack(state, world.getTileEntity(pos));
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        drops.add(createStack(state, world.getTileEntity(pos)));
    }

    @Override
    protected boolean canSilkHarvest() {
        return false;
    }

    @Override
    public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state,
                             @Nullable TileEntity tile, ItemStack tool) {
        super.harvestBlock(world, player, pos, state, tile, tool);
        if (world.getBlockState(pos).getBlock() == this) WaterloggedBlockApi.restoreFluid(world, pos, state, 3);
    }

    @Override
    public boolean removedByPlayer(IBlockState state, World world, BlockPos pos, EntityPlayer player,
                                   boolean willHarvest) {
        onBlockHarvested(world, pos, state, player);
        return willHarvest || WaterloggedBlockApi.restoreFluid(world, pos, state, world.isRemote ? 11 : 3);
    }

    @Override
    public void onBlockExploded(World world, BlockPos pos, Explosion explosion) {
        WaterloggedBlockApi.restoreFluid(world, pos, world.getBlockState(pos), 3);
        onBlockDestroyedByExplosion(world, pos, explosion);
    }

    public static Pose getItemPose(ItemStack stack) {
        NBTTagCompound tag = stack.getSubCompound("BlockStateTag");
        if (tag != null) {
            return POSE.parseValue(tag.getString(POSE.getName())).or(Pose.STANDING);
        }
        return Pose.STANDING;
    }

    public ItemStack createStack(IBlockState state, TileEntity tile) {
        ItemStack stack = new ItemStack(this);
        stack.getOrCreateSubCompound("BlockStateTag").setString(POSE.getName(), state.getValue(POSE).getName());
        if (tile instanceof TileEntityCopperGolemStatue) {
            String name = ((TileEntityCopperGolemStatue) tile).getCustomName();
            if (name != null) stack.setStackDisplayName(name);
        }
        return stack;
    }

    public enum Pose implements IStringSerializable {
        STANDING, SITTING, RUNNING, STAR;

        private static final Pose[] BY_ID = values();
        public static final int COUNT = BY_ID.length;
        private final String name = name().toLowerCase(Locale.ROOT);

        public static Pose fromId(int id) {
            return BY_ID[id];
        }

        @Override
        public String getName() {
            return name;
        }
    }
}
