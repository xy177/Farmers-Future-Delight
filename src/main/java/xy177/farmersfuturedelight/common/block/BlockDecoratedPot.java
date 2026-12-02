package xy177.farmersfuturedelight.common.block;

import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.Mirror;
import net.minecraft.util.NonNullList;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.property.ExtendedBlockState;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.IWaterloggableBlock;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.tile.TileEntityDecoratedPot;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;
import xy177.farmersfuturedelight.core.FFDGameplayHooks;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class BlockDecoratedPot extends BlockContainer implements IWaterloggableBlock {
    public static final PropertyDirection FACING = PropertyDirection.create("facing", EnumFacing.Plane.HORIZONTAL);
    public static final PropertyBool CRACKED = PropertyBool.create("cracked");
    public static final PropertyBool WATERLOGGED = PropertyBool.create("waterlogged");
    private static final AxisAlignedBB SHAPE = new AxisAlignedBB(1 / 16.0D, 0, 1 / 16.0D, 15 / 16.0D, 1, 15 / 16.0D);

    public BlockDecoratedPot() {
        super(Material.ROCK);
        setRegistryName(FarmerFutureDelight.MODID, "decorated_pot");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".decorated_pot");
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setSoundType(FFDSounds.DECORATED_POT);
        setHardness(0.0F);
        setLightOpacity(0);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
                .withProperty(CRACKED, false).withProperty(WATERLOGGED, false));
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileEntityDecoratedPot();
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
                                    EnumHand hand, EnumFacing face, float hitX, float hitY, float hitZ) {
        TileEntity tile = world.getTileEntity(pos);
        if (!(tile instanceof TileEntityDecoratedPot)) return false;
        if (!world.isRemote) {
            TileEntityDecoratedPot pot = (TileEntityDecoratedPot) tile;
            ItemStack held = player.getHeldItem(hand);
            boolean inserted = pot.insert(held);
            pot.wobble(inserted);
            if (inserted) {
                player.addStat(StatList.getObjectUseStats(held.getItem()));
                if (!player.capabilities.isCreativeMode) held.shrink(1);
                world.playSound(null, pos, FFDSounds.DECORATED_POT_INSERT, SoundCategory.BLOCKS,
                        1.0F, 0.7F + 0.5F * pot.fullness());
                ((WorldServer) world).spawnParticle(EnumParticleTypes.SMOKE_NORMAL, pos.getX() + 0.5D,
                        pos.getY() + 1.2D, pos.getZ() + 0.5D, 7, 0.0D, 0.0D, 0.0D, 0.0D);
            } else {
                world.playSound(null, pos, FFDSounds.DECORATED_POT_INSERT_FAIL, SoundCategory.BLOCKS, 1.0F, 1.0F);
            }
            FFDVibrations.emit(world, FFDVibrations.Event.BLOCK_CHANGE, pos, player, state);
        }
        return true;
    }

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        if (!world.isRemote && stack.getSubCompound("BlockEntityTag") != null) {
            world.notifyBlockUpdate(pos, state, state, 2);
        }
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);
        return tile instanceof TileEntityDecoratedPot ? ((TileEntityDecoratedPot) tile).comparatorPower() : 0;
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        TileEntity tile = world.getTileEntity(pos);
        if (state.getValue(CRACKED)) {
            if (tile instanceof TileEntityDecoratedPot) {
                for (ItemStack side : ((TileEntityDecoratedPot) tile).getDecorations()) {
                    drops.add(side.isEmpty() ? new ItemStack(Items.BRICK) : side.copy());
                }
            } else {
                drops.add(new ItemStack(Items.BRICK, 4));
            }
        } else if (tile instanceof TileEntityDecoratedPot) {
            drops.add(TileEntityDecoratedPot.createStack(((TileEntityDecoratedPot) tile).getDecorations()));
        } else {
            drops.add(new ItemStack(FFDItems.DECORATED_POT));
        }
    }

    @Override
    public ItemStack getPickBlock(IBlockState state, RayTraceResult target, World world, BlockPos pos, EntityPlayer player) {
        TileEntity tile = world.getTileEntity(pos);
        return tile instanceof TileEntityDecoratedPot
                ? TileEntityDecoratedPot.createStack(((TileEntityDecoratedPot) tile).getDecorations())
                : new ItemStack(FFDItems.DECORATED_POT);
    }

    @Override
    public boolean canHarvestBlock(IBlockAccess world, BlockPos pos, EntityPlayer player) {
        return true;
    }

    @Override
    protected boolean canSilkHarvest() {
        return false;
    }

    @Override
    public boolean removedByPlayer(IBlockState state, World world, BlockPos pos, EntityPlayer player, boolean willHarvest) {
        onBlockHarvested(world, pos, state, player);
        return willHarvest || WaterloggedBlockApi.restoreFluid(world, pos, state, world.isRemote ? 11 : 3);
    }

    @Override
    public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state,
                             @Nullable TileEntity tile, ItemStack tool) {
        if (!world.isRemote && shatters(tool)) {
            state = state.withProperty(CRACKED, true);
            world.playSound(null, pos, FFDSounds.DECORATED_POT_SHATTER, SoundCategory.BLOCKS, 1.0F, 1.0F);
        }
        super.harvestBlock(world, player, pos, state, tile, tool);
        if (world.getBlockState(pos).getBlock() == this) WaterloggedBlockApi.restoreFluid(world, pos, state, 3);
    }

    private static boolean shatters(ItemStack tool) {
        Item item = tool.getItem();
        return (item instanceof ItemTool || item instanceof ItemSword || item instanceof ItemHoe || FFDItems.isTridentStack(tool))
                && EnchantmentHelper.getEnchantmentLevel(Enchantments.SILK_TOUCH, tool) == 0;
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity tile = world.getTileEntity(pos);
        if (!world.isRemote && tile instanceof TileEntityDecoratedPot) {
            ItemStack stored = ((TileEntityDecoratedPot) tile).takeContents();
            if (!stored.isEmpty()) InventoryHelper.spawnItemStack(world, pos.getX(), pos.getY(), pos.getZ(), stored);
            world.updateComparatorOutputLevel(pos, this);
        }
        super.breakBlock(world, pos, state);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        Entity projectile = event.getEntity();
        World world = projectile.world;
        RayTraceResult hit = event.getRayTraceResult();
        if (world.isRemote || hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) return;
        BlockPos pos = hit.getBlockPos();
        IBlockState state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof BlockDecoratedPot) || !FFDGameplayHooks.isBlockBreakingProjectile(projectile)) return;
        Entity owner = FFDGameplayHooks.getImpactProjectileOwner(projectile);
        if (owner instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) owner;
            if (!world.isBlockModifiable(player, pos) || !player.canPlayerEdit(pos, hit.sideHit, player.getHeldItemMainhand())) return;
        } else if (owner != null && !ForgeEventFactory.getMobGriefingEvent(world, owner)) {
            return;
        }
        world.playEvent(2001, pos, Block.getStateId(state));
        state.getBlock().dropBlockAsItem(world, pos, state.withProperty(CRACKED, true), 0);
        if (WaterloggedBlockApi.restoreFluid(world, pos, state, 3)) {
            world.playSound(null, pos, FFDSounds.DECORATED_POT_SHATTER, SoundCategory.BLOCKS, 1.0F, 1.0F);
        }
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing face, float hitX, float hitY,
                                            float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
        return getDefaultState().withProperty(FACING, placer.getHorizontalFacing())
                .withProperty(WATERLOGGED, WaterloggedBlockApi.isWaterSource(world, pos));
    }

    @Override
    public IBlockState getExtendedState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return WaterloggedBlockApi.getExtendedState(state, world, pos);
    }

    @Override
    public boolean isWaterloggedState(IBlockState state) {
        return state.getValue(WATERLOGGED);
    }

    @Override
    public IBlockState setWaterloggedState(IBlockState state, boolean waterlogged) {
        return state.withProperty(WATERLOGGED, waterlogged);
    }

    @Override
    public Material getMaterial(IBlockState state) {
        return isWaterloggedState(state) ? Material.WATER : Material.ROCK;
    }

    @Override
    public boolean canRenderInLayer(IBlockState state, BlockRenderLayer layer) {
        return layer == BlockRenderLayer.SOLID || isWaterloggedState(state) && layer == BlockRenderLayer.TRANSLUCENT;
    }

    @Override
    public Vec3d modifyAcceleration(World world, BlockPos pos, Entity entity, Vec3d motion) {
        return WaterloggedBlockApi.modifyAcceleration(world, pos, entity, motion);
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        WaterloggedBlockApi.onBlockAdded(world, pos, this);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos source) {
        WaterloggedBlockApi.onNeighborChanged(world, pos, this);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        WaterloggedBlockApi.updateTick(world, pos, state);
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return SHAPE;
    }

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        return EnumBlockRenderType.MODEL;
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
    public IBlockState withRotation(IBlockState state, Rotation rotation) {
        return state.withProperty(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirror) {
        return withRotation(state, mirror.toRotation(state.getValue(FACING)));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new ExtendedBlockState(this, new IProperty<?>[] {FACING, CRACKED, WATERLOGGED},
                WaterloggedBlockApi.extendedProperties());
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
                .withProperty(CRACKED, (meta & 4) != 0).withProperty(WATERLOGGED, (meta & 8) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex() | (state.getValue(CRACKED) ? 4 : 0)
                | (isWaterloggedState(state) ? 8 : 0);
    }
}
