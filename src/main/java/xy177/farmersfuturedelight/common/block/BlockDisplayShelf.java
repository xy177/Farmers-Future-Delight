package xy177.farmersfuturedelight.common.block;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.ChunkCache;
import net.minecraft.world.Explosion;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.property.ExtendedBlockState;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.IWaterloggableBlock;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.tile.TileEntityDisplayShelf;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;

public final class BlockDisplayShelf extends Block implements IWaterloggableBlock {
    public static final PropertyDirection FACING = BlockHorizontal.FACING;
    public static final PropertyBool POWERED = PropertyBool.create("powered");
    public static final PropertyBool WATERLOGGED = PropertyBool.create("waterlogged");
    private static final int MAX_CHAIN_LENGTH = 3;
    private static final Map<EnumFacing, AxisAlignedBB[]> SHAPES = new EnumMap<>(EnumFacing.class);
    private static final Map<EnumFacing, AxisAlignedBB> BOUNDS = new EnumMap<>(EnumFacing.class);

    static {
        for (EnumFacing facing : EnumFacing.HORIZONTALS) {
            AxisAlignedBB[] shape = {
                    box(facing, 12, 11, 16, 13),
                    box(facing, 0, 13, 16, 16),
                    box(facing, 0, 11, 4, 13)
            };
            SHAPES.put(facing, shape);
            BOUNDS.put(facing, box(facing, 0, 11, 16, 16));
        }
    }

    public BlockDisplayShelf(String name, MapColor color, boolean burns) {
        super(burns ? Material.WOOD : new Material(color), color);
        setRegistryName(FarmerFutureDelight.MODID, name);
        setUnlocalizedName(FarmerFutureDelight.MODID + "." + name);
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(2.0F);
        setResistance(5.0F);
        setLightOpacity(0);
        setSoundType(FFDSounds.DISPLAY_SHELF);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
                .withProperty(POWERED, false).withProperty(WATERLOGGED, false)
                .withProperty(Part.PROPERTY, Part.UNCONNECTED));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new ExtendedBlockState(this, new IProperty<?>[]{FACING, POWERED, WATERLOGGED, Part.PROPERTY},
                WaterloggedBlockApi.extendedProperties());
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
                .withProperty(POWERED, (meta & 4) != 0).withProperty(WATERLOGGED, (meta & 8) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex() | (state.getValue(POWERED) ? 4 : 0)
                | (state.getValue(WATERLOGGED) ? 8 : 0);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float hitX, float hitY,
                                            float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
        return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite())
                .withProperty(POWERED, world.isBlockPowered(pos))
                .withProperty(WATERLOGGED, WaterloggedBlockApi.isWaterSource(world, pos));
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rotation) {
        return state.withProperty(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirror) {
        return withRotation(state, mirror.toRotation(state.getValue(FACING)))
                .withProperty(Part.PROPERTY, Part.fromEdges(state.getValue(Part.PROPERTY).right,
                        state.getValue(Part.PROPERTY).left));
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileEntityDisplayShelf();
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        TileEntityDisplayShelf shelf = shelfAt(world, pos);
        return shelf == null ? state : state.withProperty(Part.PROPERTY, shelf.getPart());
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        WaterloggedBlockApi.onBlockAdded(world, pos, this);
        if (!world.isRemote && state.getValue(POWERED)) connect(world, pos, state.getValue(FACING));
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block neighbor, BlockPos from) {
        WaterloggedBlockApi.onNeighborChanged(world, pos, this);
        if (world.isRemote) return;
        boolean powered = world.isBlockPowered(pos);
        if (powered == state.getValue(POWERED)) return;
        EnumFacing facing = state.getValue(FACING);
        if (!powered) disconnect(world, pos, facing);
        IBlockState next = state.withProperty(POWERED, powered);
        world.setBlockState(pos, next, 2);
        if (powered) connect(world, pos, facing);
        play(world, pos, powered ? FFDSounds.DISPLAY_SHELF_ACTIVATE : FFDSounds.DISPLAY_SHELF_DEACTIVATE);
        FFDVibrations.emit(world, powered ? FFDVibrations.Event.BLOCK_ACTIVATE
                : FFDVibrations.Event.BLOCK_DEACTIVATE, pos, null, next);
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntityDisplayShelf shelf = shelfAt(world, pos);
        if (!world.isRemote && shelf != null) {
            disconnect(world, pos, state.getValue(FACING));
            for (int slot = 0; slot < TileEntityDisplayShelf.SLOTS; slot++) {
                ItemStack stack = shelf.swapItem(slot, ItemStack.EMPTY);
                if (!stack.isEmpty()) InventoryHelper.spawnItemStack(world, pos.getX(), pos.getY(), pos.getZ(), stack);
            }
            world.updateComparatorOutputLevel(pos, this);
        }
        super.breakBlock(world, pos, state);
        world.removeTileEntity(pos);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
                                    EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
        if (hand != EnumHand.MAIN_HAND || side != state.getValue(FACING)) return false;
        TileEntityDisplayShelf shelf = shelfAt(world, pos);
        if (shelf == null) return false;

        float horizontal;
        switch (side) {
            case NORTH: horizontal = 1.0F - hitX; break;
            case SOUTH: horizontal = hitX; break;
            case WEST: horizontal = hitZ; break;
            case EAST: horizontal = 1.0F - hitZ; break;
            default: return false;
        }
        int slot = MathHelper.clamp(MathHelper.floor(horizontal * TileEntityDisplayShelf.SLOTS),
                0, TileEntityDisplayShelf.SLOTS - 1);
        ItemStack held = player.getHeldItemMainhand();
        if (state.getValue(POWERED)) {
            if (!world.isRemote && swapHotbar(world, pos, side, player)) {
                play(world, pos, FFDSounds.DISPLAY_SHELF_MULTI_SWAP);
            }
            return true;
        }
        if (held.isEmpty() && shelf.getItem(slot).isEmpty()) return false;
        if (!world.isRemote) {
            ItemStack removed = shelf.swapItem(slot, held);
            player.setHeldItem(hand, player.capabilities.isCreativeMode && removed.isEmpty() ? held.copy() : removed);
            player.inventory.markDirty();
            shelf.contentsChanged(FFDVibrations.Event.ITEM_INTERACT_FINISH);
            play(world, pos, removed.isEmpty() ? FFDSounds.DISPLAY_SHELF_PLACE_ITEM
                    : held.isEmpty() ? FFDSounds.DISPLAY_SHELF_TAKE_ITEM : FFDSounds.DISPLAY_SHELF_SINGLE_SWAP);
        }
        return true;
    }

    public static boolean swapHotbar(World world, BlockPos pos, EnumFacing facing, EntityPlayer player) {
        List<BlockPos> chain = chainAt(world, pos, facing);
        int index = 9 - chain.size() * TileEntityDisplayShelf.SLOTS;
        boolean changed = false;
        for (BlockPos member : chain) {
            TileEntityDisplayShelf shelf = shelfAt(world, member);
            for (int slot = 0; slot < TileEntityDisplayShelf.SLOTS; slot++, index++) {
                ItemStack held = player.inventory.getStackInSlot(index);
                ItemStack stored = shelf.swapItem(slot, held);
                if (held.isEmpty() && stored.isEmpty()) continue;
                player.inventory.setInventorySlotContents(index, stored);
                changed = true;
            }
            shelf.contentsChanged(FFDVibrations.Event.ENTITY_INTERACT);
        }
        player.inventory.markDirty();
        return changed;
    }

    public static void connect(World world, BlockPos pos, EnumFacing facing) {
        TileEntityDisplayShelf shelf = shelfAt(world, pos);
        if (shelf == null || shelf.getPart() != Part.UNCONNECTED) return;
        BlockPos left = pos.offset(facing.rotateY());
        BlockPos right = pos.offset(facing.rotateYCCW());
        int leftLength = chainAt(world, left, facing).size();
        int rightLength = chainAt(world, right, facing).size();
        boolean joinLeft = leftLength > 0 && leftLength + 1 <= MAX_CHAIN_LENGTH;
        boolean joinRight = rightLength > 0 && rightLength + 1 + (joinLeft ? leftLength : 0) <= MAX_CHAIN_LENGTH;
        if (joinLeft) changeEdge(shelfAt(world, left), false, true);
        if (joinRight) changeEdge(shelfAt(world, right), true, true);
        shelf.setPart(Part.fromEdges(joinLeft, joinRight));
    }

    public static void disconnect(World world, BlockPos pos, EnumFacing facing) {
        changeEdge(poweredShelf(world, pos.offset(facing.rotateY()), facing), false, false);
        changeEdge(poweredShelf(world, pos.offset(facing.rotateYCCW()), facing), true, false);
        TileEntityDisplayShelf shelf = shelfAt(world, pos);
        if (shelf != null) shelf.setPart(Part.UNCONNECTED);
    }

    public static void changeEdge(@Nullable TileEntityDisplayShelf shelf, boolean left, boolean connected) {
        if (shelf == null) return;
        Part previous = shelf.getPart();
        shelf.setPart(left ? Part.fromEdges(connected, previous.right) : Part.fromEdges(previous.left, connected));
    }

    public static List<BlockPos> chainAt(World world, BlockPos pos, EnumFacing facing) {
        List<BlockPos> chain = new ArrayList<>(MAX_CHAIN_LENGTH);
        if (poweredShelf(world, pos, facing) == null) return chain;
        chain.add(pos);
        followChain(world, pos, facing, true, chain);
        followChain(world, pos, facing, false, chain);
        return chain;
    }

    public static void followChain(World world, BlockPos pos, EnumFacing facing, boolean left, List<BlockPos> chain) {
        EnumFacing direction = left ? facing.rotateY() : facing.rotateYCCW();
        for (int offset = 1; chain.size() < MAX_CHAIN_LENGTH; offset++) {
            BlockPos next = pos.offset(direction, offset);
            TileEntityDisplayShelf shelf = poweredShelf(world, next, facing);
            if (shelf == null) break;
            Part part = shelf.getPart();
            if (!(left ? part.right : part.left)) break;
            chain.add(left ? 0 : chain.size(), next);
            if (!(left ? part.left : part.right)) break;
        }
    }

    @Nullable
    public static TileEntityDisplayShelf poweredShelf(World world, BlockPos pos, EnumFacing facing) {
        if (!world.isBlockLoaded(pos)) return null;
        IBlockState state = world.getBlockState(pos);
        return state.getBlock() instanceof BlockDisplayShelf && state.getValue(FACING) == facing
                && state.getValue(POWERED) ? shelfAt(world, pos) : null;
    }

    @Nullable
    public static TileEntityDisplayShelf shelfAt(IBlockAccess world, BlockPos pos) {
        TileEntity tile = world instanceof ChunkCache
                ? ((ChunkCache) world).getTileEntity(pos, Chunk.EnumCreateEntityType.CHECK) : world.getTileEntity(pos);
        return tile instanceof TileEntityDisplayShelf ? (TileEntityDisplayShelf) tile : null;
    }

    public static void play(World world, BlockPos pos, SoundEvent event) {
        world.playSound(null, pos, event, SoundCategory.BLOCKS, 1.0F, 1.0F);
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        TileEntityDisplayShelf shelf = shelfAt(world, pos);
        return shelf == null || world.isRemote ? 0 : shelf.comparatorPower();
    }

    public static int readComparatorInput(IBlockState state, World world, BlockPos pos, IBlockState comparator) {
        if (state.getBlock() instanceof BlockDisplayShelf
                && comparator.getValue(FACING) != state.getValue(FACING)) return 0;
        return state.getComparatorInputOverride(world, pos);
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing side) {
        return side == state.getValue(FACING).getOpposite() ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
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
    public boolean isPassable(IBlockAccess world, BlockPos pos) {
        return isWaterloggedState(world.getBlockState(pos));
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return BOUNDS.get(state.getValue(FACING));
    }

    @Override
    public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos, AxisAlignedBB mask,
                                      List<AxisAlignedBB> boxes, @Nullable Entity entity, boolean actual) {
        for (AxisAlignedBB box : SHAPES.get(state.getValue(FACING))) addCollisionBoxToList(pos, mask, boxes, box);
    }

    @Nullable
    @Override
    public RayTraceResult collisionRayTrace(IBlockState state, World world, BlockPos pos, Vec3d start, Vec3d end) {
        RayTraceResult closest = null;
        double distance = Double.POSITIVE_INFINITY;
        for (AxisAlignedBB box : SHAPES.get(state.getValue(FACING))) {
            RayTraceResult hit = rayTrace(pos, start, end, box);
            if (hit != null && start.squareDistanceTo(hit.hitVec) < distance) {
                closest = hit;
                distance = start.squareDistanceTo(hit.hitVec);
            }
        }
        return closest;
    }

    public static AxisAlignedBB box(EnumFacing facing, int lowY, int lowZ, int highY, int highZ) {
        double minY = lowY / 16.0D;
        double maxY = highY / 16.0D;
        double minDepth = lowZ / 16.0D;
        double maxDepth = highZ / 16.0D;
        switch (facing) {
            case EAST: return new AxisAlignedBB(1 - maxDepth, minY, 0, 1 - minDepth, maxY, 1);
            case SOUTH: return new AxisAlignedBB(0, minY, 1 - maxDepth, 1, maxY, 1 - minDepth);
            case WEST: return new AxisAlignedBB(minDepth, minY, 0, maxDepth, maxY, 1);
            default: return new AxisAlignedBB(0, minY, minDepth, 1, maxY, maxDepth);
        }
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
    public IBlockState getExtendedState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return WaterloggedBlockApi.getExtendedState(state, world, pos);
    }

    @Override
    public Material getMaterial(IBlockState state) {
        return isWaterloggedState(state) ? Material.WATER : super.getMaterial(state);
    }

    @Override
    public boolean canRenderInLayer(IBlockState state, BlockRenderLayer layer) {
        return layer == getBlockLayer() || isWaterloggedState(state) && layer == BlockRenderLayer.TRANSLUCENT;
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (isWaterloggedState(state)) WaterloggedBlockApi.updateTick(world, pos, state);
    }

    @Override
    public boolean removedByPlayer(IBlockState state, World world, BlockPos pos, EntityPlayer player,
                                   boolean willHarvest) {
        onBlockHarvested(world, pos, state, player);
        return WaterloggedBlockApi.restoreFluid(world, pos, state, world.isRemote ? 11 : 3);
    }

    @Override
    public void onBlockExploded(World world, BlockPos pos, Explosion explosion) {
        WaterloggedBlockApi.restoreFluid(world, pos, world.getBlockState(pos), 3);
        onBlockDestroyedByExplosion(world, pos, explosion);
    }

    public enum Part implements IStringSerializable {
        UNCONNECTED(false, false), RIGHT(true, false), CENTER(true, true), LEFT(false, true);

        public static final PropertyEnum<Part> PROPERTY = PropertyEnum.create("side_chain", Part.class);
        private final String name = name().toLowerCase(Locale.ROOT);
        private final boolean left;
        private final boolean right;

        Part(boolean left, boolean right) {
            this.left = left;
            this.right = right;
        }

        public static Part fromEdges(boolean left, boolean right) {
            if (left) return right ? CENTER : RIGHT;
            return right ? LEFT : UNCONNECTED;
        }

        @Override
        public String getName() {
            return name;
        }
    }
}
