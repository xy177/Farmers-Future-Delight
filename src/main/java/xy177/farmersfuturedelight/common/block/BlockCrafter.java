package xy177.farmersfuturedelight.common.block;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.network.FFDGuiHandler;
import xy177.farmersfuturedelight.common.tile.TileEntityCrafter;

public final class BlockCrafter extends BlockContainer {
    public static final PropertyEnum<Orientation> ORIENTATION = PropertyEnum.create("orientation", Orientation.class);
    public static final PropertyBool CRAFTING = PropertyBool.create("crafting");
    public static final PropertyBool TRIGGERED = PropertyBool.create("triggered");

    public BlockCrafter() {
        super(Material.ROCK);
        setRegistryName(FarmerFutureDelight.MODID, "crafter");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".crafter");
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(1.5F);
        setResistance(3.5F);
        setSoundType(SoundType.WOOD);
        setDefaultState(blockState.getBaseState().withProperty(ORIENTATION, Orientation.NORTH_UP)
                .withProperty(CRAFTING, false).withProperty(TRIGGERED, false));
    }

    @Override
    public TileEntity createNewTileEntity(World world, int metadata) {
        return new TileEntityCrafter();
    }

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        return EnumBlockRenderType.MODEL;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, ORIENTATION, CRAFTING, TRIGGERED);
    }

    @Override
    public IBlockState getStateFromMeta(int metadata) {
        return getDefaultState().withProperty(ORIENTATION,
                metadata < Orientation.VALUES.length ? Orientation.VALUES[metadata] : Orientation.NORTH_UP);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(ORIENTATION).ordinal();
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        TileEntityCrafter tile = tile(world, pos);
        return tile == null ? state : state.withProperty(TRIGGERED, tile.isTriggered())
                .withProperty(CRAFTING, tile.isCrafting());
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side,
                                            float hitX, float hitY, float hitZ, int meta,
                                            EntityLivingBase placer) {
        Vec3d look = placer.getLook(1.0F);
        EnumFacing horizontal = placer.getHorizontalFacing();
        boolean vertical = Math.abs(look.y) > Math.max(Math.abs(look.x), Math.abs(look.z));
        EnumFacing front = vertical ? (look.y > 0 ? EnumFacing.DOWN : EnumFacing.UP) : horizontal.getOpposite();
        EnumFacing top = vertical ? (front == EnumFacing.DOWN ? horizontal.getOpposite() : horizontal) : EnumFacing.UP;
        return getDefaultState().withProperty(ORIENTATION, Orientation.of(front, top));
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rotation) {
        Orientation orientation = state.getValue(ORIENTATION);
        return state.withProperty(ORIENTATION, Orientation.of(rotation.rotate(orientation.front),
                rotation.rotate(orientation.top)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirror) {
        Orientation orientation = state.getValue(ORIENTATION);
        return state.withProperty(ORIENTATION, Orientation.of(mirror.mirror(orientation.front),
                mirror.mirror(orientation.top)));
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        super.onBlockAdded(world, pos, state);
        updatePower(world, pos);
    }

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state,
                                EntityLivingBase placer, ItemStack stack) {
        TileEntityCrafter tile = tile(world, pos);
        if (tile != null && stack.hasDisplayName()) {
            tile.setCustomName(stack.getDisplayName());
            tile.markDirty();
        }
        updatePower(world, pos);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos fromPos) {
        updatePower(world, pos);
    }

    public void updatePower(World world, BlockPos pos) {
        if (world.isRemote) return;
        TileEntityCrafter tile = tile(world, pos);
        if (tile == null) return;
        boolean powered = world.isBlockPowered(pos);
        if (powered != tile.isTriggered()) {
            tile.setTriggered(powered);
            if (powered) world.scheduleUpdate(pos, this, 4);
        }
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        TileEntityCrafter tile = tile(world, pos);
        if (!world.isRemote && tile != null) tile.craft(state.getValue(ORIENTATION).front);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
                                    EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
        if (!world.isRemote) {
            player.openGui(FarmerFutureDelight.instance, FFDGuiHandler.CRAFTER,
                    world, pos.getX(), pos.getY(), pos.getZ());
        }
        return true;
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        TileEntityCrafter tile = tile(world, pos);
        return tile == null ? 0 : tile.comparatorPower();
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntityCrafter tile = tile(world, pos);
        if (tile != null) InventoryHelper.dropInventoryItems(world, pos, tile);
        super.breakBlock(world, pos, state);
        world.updateComparatorOutputLevel(pos, this);
    }

    @Override
    public boolean eventReceived(IBlockState state, World world, BlockPos pos, int id, int data) {
        if (world.isRemote) FarmerFutureDelight.proxy.crafterEffect(world, pos, id, data);
        return true;
    }

    public static TileEntityCrafter tile(IBlockAccess world, BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);
        return tile instanceof TileEntityCrafter ? (TileEntityCrafter) tile : null;
    }

    public enum Orientation implements IStringSerializable {
        DOWN_EAST(EnumFacing.DOWN, EnumFacing.EAST), DOWN_NORTH(EnumFacing.DOWN, EnumFacing.NORTH),
        DOWN_SOUTH(EnumFacing.DOWN, EnumFacing.SOUTH), DOWN_WEST(EnumFacing.DOWN, EnumFacing.WEST),
        UP_EAST(EnumFacing.UP, EnumFacing.EAST), UP_NORTH(EnumFacing.UP, EnumFacing.NORTH),
        UP_SOUTH(EnumFacing.UP, EnumFacing.SOUTH), UP_WEST(EnumFacing.UP, EnumFacing.WEST),
        NORTH_UP(EnumFacing.NORTH, EnumFacing.UP), SOUTH_UP(EnumFacing.SOUTH, EnumFacing.UP),
        WEST_UP(EnumFacing.WEST, EnumFacing.UP), EAST_UP(EnumFacing.EAST, EnumFacing.UP);

        private static final Orientation[] VALUES = values();

        public final EnumFacing front;
        private final EnumFacing top;
        private final String name;

        Orientation(EnumFacing front, EnumFacing top) {
            this.front = front;
            this.top = top;
            this.name = front.getName() + "_" + top.getName();
        }

        static Orientation of(EnumFacing front, EnumFacing top) {
            for (Orientation orientation : VALUES) {
                if (orientation.front == front && orientation.top == top) return orientation;
            }
            throw new IllegalArgumentException(front + "_" + top);
        }

        @Override
        public String getName() {
            return name;
        }
    }
}
