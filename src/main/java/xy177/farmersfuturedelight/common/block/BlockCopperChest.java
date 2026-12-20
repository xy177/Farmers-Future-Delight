package xy177.farmersfuturedelight.common.block;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityOcelot;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryLargeChest;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.ILockableContainer;
import net.minecraft.world.World;
import net.minecraftforge.common.property.ExtendedBlockState;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.IWaterloggableBlock;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.registry.FFDCopperDecor;
import xy177.farmersfuturedelight.common.tile.TileEntityCopperChest;

public final class BlockCopperChest extends BlockChest implements IWeatheringCopper, IWaterloggableBlock {
    public static final PropertyBool WATERLOGGED = PropertyBool.create("waterlogged");
    private final CopperWeathering.WeatherState age;
    private final boolean waxed;

    public BlockCopperChest(String name, CopperWeathering.WeatherState age, boolean waxed) {
        super(Type.BASIC);
        this.age = age;
        this.waxed = waxed;
        setRegistryName(FarmerFutureDelight.MODID, name);
        setUnlocalizedName(FarmerFutureDelight.MODID + "." + name);
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setSoundType(FFDSounds.COPPER);
        setHardness(2.5F);
        setResistance(2.5F / 3.0F);
        setHarvestLevel("pickaxe", 0);
        setLightOpacity(0);
        setTickRandomly(!waxed && age != CopperWeathering.WeatherState.OXIDIZED);
        setDefaultState(getDefaultState().withProperty(WATERLOGGED, false));
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileEntityCopperChest();
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new ExtendedBlockState(this, new IProperty<?>[]{FACING, WATERLOGGED, ModernChestPlacement.TYPE},
                WaterloggedBlockApi.extendedProperties());
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        EnumFacing facing = EnumFacing.getFront(meta & 7);
        IBlockState base = getDefaultState().withProperty(FACING, facing.getAxis().isHorizontal() ? facing : EnumFacing.NORTH)
                .withProperty(WATERLOGGED, (meta & 8) != 0);
        return ModernChestPlacement.decodeCopper(base, meta);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return ModernChestPlacement.encodeCopper(state, isWaterloggedState(state) ? 8 : 0);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing,
            float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
        return ModernChestPlacement.place(getDefaultState(), world, pos, facing, placer)
                .withProperty(WATERLOGGED, WaterloggedBlockApi.isWaterSource(world, pos));
    }

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        if (!ModernChestPlacement.onPlaced(world, pos, state, stack)) {
            super.onBlockPlacedBy(world, pos, state, placer, stack);
        }
        if (world.isRemote) return;
        IBlockState placed = world.getBlockState(pos);
        BlockPos other = partner(world, pos, placed);
        if (other == null) return;
        IBlockState neighbor = world.getBlockState(other);
        BlockCopperChest second = (BlockCopperChest) neighbor.getBlock();
        int younger = Math.min(age.ordinal(), second.age.ordinal());
        BlockCopperChest joined = waxed && second.waxed ? FFDCopperDecor.WAXED_CHESTS[younger]
                : FFDCopperDecor.CHESTS[younger];
        world.setBlockState(other, joined.copyState(neighbor), 3);
        world.setBlockState(pos, joined.copyState(placed), 3);
    }

    public static BlockPos partner(World world, BlockPos pos, IBlockState state) {
        EnumFacing side = ModernChestPlacement.connection(world, pos, state);
        return side == null ? null : pos.offset(side);
    }

    public IBlockState copyState(IBlockState state) {
        return getDefaultState().withProperty(FACING, state.getValue(FACING))
                .withProperty(WATERLOGGED, state.getValue(WATERLOGGED))
                .withProperty(ModernChestPlacement.TYPE, state.getValue(ModernChestPlacement.TYPE));
    }

    static void changeWeathering(World world, BlockPos pos, IBlockState state, IBlockState next, int flags) {
        BlockPos other = partner(world, pos, state);
        if (other != null) {
            BlockCopperChest replacement = (BlockCopperChest) next.getBlock();
            world.setBlockState(other, replacement.copyState(world.getBlockState(other)), flags);
        }
        world.setBlockState(pos, ((BlockCopperChest) next.getBlock()).copyState(state), flags);
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        if (!ModernChestPlacement.onAdded(world, pos, state)) {
            checkForSurroundingChests(world, pos, state);
            for (EnumFacing side : EnumFacing.Plane.HORIZONTAL) {
                BlockPos neighborPos = pos.offset(side);
                IBlockState neighbor = world.getBlockState(neighborPos);
                if (neighbor.getBlock() == this) checkForSurroundingChests(world, neighborPos, neighbor);
            }
        }
        WaterloggedBlockApi.onBlockAdded(world, pos, this);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block neighbor, BlockPos from) {
        ModernChestPlacement.neighborChanged(state, world, pos, from);
        onNeighborChange(world, pos, from);
        WaterloggedBlockApi.onNeighborChanged(world, pos, this);
    }

    @Override
    public void onNeighborChange(IBlockAccess world, BlockPos pos, BlockPos from) {
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TileEntityCopperChest) tile.updateContainingBlockInfo();
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return ModernChestPlacement.bounds(state, world, pos);
    }

    @Override
    public ILockableContainer getContainer(World world, BlockPos pos, boolean allowBlocked) {
        TileEntity local = world.getTileEntity(pos);
        if (!(local instanceof TileEntityChest) || !allowBlocked && isCopperChestBlocked(world, pos)) return null;
        EnumFacing side = ModernChestPlacement.connection(world, pos, world.getBlockState(pos));
        if (side == null) return (TileEntityChest) local;
        BlockPos other = pos.offset(side);
        if (!allowBlocked && isCopperChestBlocked(world, other)) return null;
        TileEntity remote = world.getTileEntity(other);
        if (!(remote instanceof TileEntityChest)) return (TileEntityChest) local;
        boolean otherFirst = side == EnumFacing.NORTH || side == EnumFacing.WEST;
        return new InventoryLargeChest("container.chestDouble",
                (TileEntityChest) (otherFirst ? remote : local), (TileEntityChest) (otherFirst ? local : remote));
    }

    private static boolean isCopperChestBlocked(World world, BlockPos pos) {
        BlockPos above = pos.up();
        return world.getBlockState(above).doesSideBlockChestOpening(world, above, EnumFacing.DOWN)
                || !world.getEntitiesWithinAABB(EntityOcelot.class, new AxisAlignedBB(above), EntityOcelot::isSitting).isEmpty();
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if (!(world.getBlockState(pos).getBlock() instanceof BlockCopperChest)) super.breakBlock(world, pos, state);
    }

    @Override
    public boolean removedByPlayer(IBlockState state, World world, BlockPos pos, EntityPlayer player, boolean harvest) {
        onBlockHarvested(world, pos, state, player);
        return WaterloggedBlockApi.restoreFluid(world, pos, state, world.isRemote ? 11 : 3);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (isWaterloggedState(state)) WaterloggedBlockApi.updateTick(world, pos, state);
    }

    @Override
    public void randomTick(World world, BlockPos pos, IBlockState state, Random random) {
        CopperWeathering.tryWeather(world, pos, state, random);
    }

    @Override
    public Material getMaterial(IBlockState state) {
        return isWaterloggedState(state) ? Material.WATER : Material.IRON;
    }

    @Override
    public boolean canRenderInLayer(IBlockState state, BlockRenderLayer layer) {
        return layer == BlockRenderLayer.SOLID || isWaterloggedState(state) && layer == BlockRenderLayer.TRANSLUCENT;
    }

    @Override
    public IBlockState getExtendedState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return WaterloggedBlockApi.getExtendedState(state, world, pos);
    }

    @Override
    public Vec3d modifyAcceleration(World world, BlockPos pos, Entity entity, Vec3d motion) {
        return WaterloggedBlockApi.modifyAcceleration(world, pos, entity, motion);
    }

    @Override
    public boolean isWaterloggedState(IBlockState state) {
        return state.getBlock() == this && state.getValue(WATERLOGGED);
    }

    @Override
    public IBlockState setWaterloggedState(IBlockState state, boolean waterlogged) {
        return state.withProperty(WATERLOGGED, waterlogged);
    }

    @Override
    public CopperWeathering.WeatherState getWeatherState() {
        return age;
    }

    @Override
    public boolean isWaxed() {
        return waxed;
    }
}
