package xy177.farmersfuturedelight.common.block;

import java.util.ArrayDeque;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.BlockSign;
import net.minecraft.block.BlockStandingSign;
import net.minecraft.block.SoundType;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.SPacketBlockChange;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDSignText;
import xy177.farmersfuturedelight.common.item.ItemHangingSign;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.tile.TileEntityHangingSign;
import xy177.farmersfuturedelight.core.FFDGameplayHooks;

public class BlockHangingSign extends BlockSign implements IBlockWoodSign {
    public static final PropertyBool ATTACHED = PropertyBool.create("attached");
    public static final PropertyDirection FACING = BlockHorizontal.FACING;
    private static final ThreadLocal<ArrayDeque<Runnable>> PENDING_DETACHMENTS = new ThreadLocal<>();
    private static final AxisAlignedBB BOARD = new AxisAlignedBB(1 / 16.0, 0, 7 / 16.0, 15 / 16.0, 10 / 16.0, 9 / 16.0);
    private static final AxisAlignedBB BEAM = new AxisAlignedBB(0, 14 / 16.0, 6 / 16.0, 1, 1, 10 / 16.0);
    private static final AxisAlignedBB DIAGONAL = new AxisAlignedBB(3 / 16.0, 0, 3 / 16.0, 13 / 16.0, 1, 13 / 16.0);
    private final ResourceLocation wood;
    private final boolean wall;

    public BlockHangingSign(String woodName, SoundType sound) {
        this(new ResourceLocation(FarmerFutureDelight.MODID, woodName), sound);
    }

    public BlockHangingSign(ResourceLocation wood, SoundType sound) {
        this(wood, false, sound);
    }

    private BlockHangingSign(ResourceLocation wood, boolean wall, SoundType sound) {
        this.wood = wood;
        this.wall = wall;
        String name = wood.getResourcePath() + (wall ? "_wall_hanging_sign" : "_hanging_sign");
        setRegistryName(wood.getResourceDomain(), name);
        setUnlocalizedName(wood.getResourceDomain() + "." + wood.getResourcePath() + "_hanging_sign");
        setHardness(1.0F);
        setSoundType(sound);
        IBlockState state = blockState.getBaseState();
        setDefaultState(wall ? state.withProperty(FACING, EnumFacing.NORTH)
                : state.withProperty(BlockStandingSign.ROTATION, 8).withProperty(ATTACHED, false));
    }

    @Override
    public String getWoodName() {
        return wood.getResourcePath();
    }

    @Override
    public String getWoodNamespace() {
        return wood.getResourceDomain();
    }

    public boolean isWall() {
        return wall;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, BlockStandingSign.ROTATION, ATTACHED);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return wall ? getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
                : getDefaultState().withProperty(BlockStandingSign.ROTATION, meta & 15);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return wall ? state.getValue(FACING).getHorizontalIndex() : state.getValue(BlockStandingSign.ROTATION);
    }

    public int rotationSegment(IBlockState state) {
        return wall ? getMetaFromState(state) * 4 : getMetaFromState(state);
    }

    public EnumFacing facing(IBlockState state) {
        return EnumFacing.getHorizontal((rotationSegment(state) + 2) / 4 & 3);
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        if (wall) return state;
        TileEntity tile = world.getTileEntity(pos);
        return state.withProperty(ATTACHED, tile instanceof TileEntityHangingSign && ((TileEntityHangingSign) tile).isAttached());
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rotation) {
        return wall ? state.withProperty(FACING, rotation.rotate(state.getValue(FACING)))
                : state.withProperty(BlockStandingSign.ROTATION, rotation.rotate(rotationSegment(state), 16));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirror) {
        return wall ? state.withProperty(FACING, mirror.mirror(state.getValue(FACING)))
                : state.withProperty(BlockStandingSign.ROTATION, mirror.mirrorRotation(rotationSegment(state), 16));
    }

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        return EnumBlockRenderType.MODEL;
    }

    @Override
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    @Override
    public boolean hasCustomBreakingProgress(IBlockState state) {
        return false;
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileEntityHangingSign();
    }

    public boolean canSurvive(IBlockState state, World world, BlockPos pos) {
        if (wall) {
            EnumFacing edge = facing(state).rotateY();
            return wallSupport(state, world, pos, edge) || wallSupport(state, world, pos, edge.getOpposite());
        }
        BlockPos above = pos.up();
        IBlockState support = world.getBlockState(above);
        if (support.getBlock() instanceof BlockHangingSign) return true;
        BlockFaceShape face = support.getBlockFaceShape(world, above, EnumFacing.DOWN);
        if (face == BlockFaceShape.SOLID || face == BlockFaceShape.CENTER || face == BlockFaceShape.CENTER_BIG) return true;
        AxisAlignedBB bounds = support.getCollisionBoundingBox(world, above);
        return bounds != null && bounds.minY <= 0 && bounds.minX <= 7 / 16.0 && bounds.maxX >= 9 / 16.0
                && bounds.minZ <= 7 / 16.0 && bounds.maxZ >= 9 / 16.0;
    }

    public boolean useCenterChain(World world, BlockPos pos, EnumFacing facing, boolean sneaking) {
        if (sneaking) return true;
        BlockPos above = pos.up();
        IBlockState support = world.getBlockState(above);
        if (support.getBlock() instanceof BlockHangingSign) {
            BlockHangingSign other = (BlockHangingSign) support.getBlock();
            return (other.rotationSegment(support) & 3) != 0 || other.facing(support).getAxis() != facing.getAxis();
        }
        return support.getBlockFaceShape(world, above, EnumFacing.DOWN) != BlockFaceShape.SOLID;
    }

    public boolean wallSupport(IBlockState state, World world, BlockPos pos, EnumFacing edge) {
        BlockPos anchor = pos.offset(edge);
        IBlockState support = world.getBlockState(anchor);
        if (support.getBlock() instanceof BlockHangingSign) {
            BlockHangingSign other = (BlockHangingSign) support.getBlock();
            return other.wall && other.facing(support).getAxis() == facing(state).getAxis();
        }
        return support.getBlockFaceShape(world, anchor, edge.getOpposite()) == BlockFaceShape.SOLID;
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block neighbor, BlockPos fromPos) {
        if (!world.isRemote && !canSurvive(state, world, pos)) {
            detachUnsupportedSign(world, pos.toImmutable());
        } else {
            WaterloggedBlockApi.onNeighborChanged(world, pos, this);
        }
    }

    private void detachUnsupportedSign(World world, BlockPos pos) {
        ArrayDeque<Runnable> pending = PENDING_DETACHMENTS.get();
        if (pending != null) {
            pending.addLast(() -> detachIfUnsupported(world, pos));
            return;
        }
        pending = new ArrayDeque<>();
        PENDING_DETACHMENTS.set(pending);
        try {
            detachIfUnsupported(world, pos);
            while (!pending.isEmpty()) pending.removeFirst().run();
        } finally {
            PENDING_DETACHMENTS.remove();
        }
    }

    private void detachIfUnsupported(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() != this) return;
        if (canSurvive(state, world, pos)) {
            WaterloggedBlockApi.onNeighborChanged(world, pos, this);
            return;
        }
        dropBlockAsItem(world, pos, state, 0);
        FFDGameplayHooks.setBlockToAirRestoringFluid(world, pos);
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        AxisAlignedBB board = align(BOARD, state);
        if (wall) return board.union(align(BEAM, state));
        return (rotationSegment(state) & 3) == 0 ? board : DIAGONAL;
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return wall ? align(BEAM, state) : NULL_AABB;
    }

    @Nullable
    @Override
    public RayTraceResult collisionRayTrace(IBlockState state, World world, BlockPos pos, Vec3d start, Vec3d end) {
        if (!wall) return super.collisionRayTrace(state, world, pos, start, end);
        RayTraceResult beam = rayTrace(pos, start, end, align(BEAM, state));
        RayTraceResult board = rayTrace(pos, start, end, align(BOARD, state));
        return beam == null || board != null && board.hitVec.squareDistanceTo(start) < beam.hitVec.squareDistanceTo(start)
                ? board : beam;
    }

    public AxisAlignedBB align(AxisAlignedBB box, IBlockState state) {
        return facing(state).getAxis() == EnumFacing.Axis.Z ? box
                : new AxisAlignedBB(box.minZ, box.minY, box.minX, box.maxZ, box.maxY, box.maxX);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
                                    EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
        if (player.getHeldItem(hand).getItem() instanceof ItemHangingSign
                && (wall ? side.getAxis() != facing(state).getAxis() : side == EnumFacing.DOWN)) return false;
        if (!world.isRemote && world.getTileEntity(pos) instanceof TileEntityHangingSign) {
            TileEntityHangingSign sign = (TileEntityHangingSign) world.getTileEntity(pos);
            if (FFDSignText.isWaxed(sign)) {
                world.playSound(null, pos, FFDSounds.SIGN_WAXED_INTERACT_FAIL, SoundCategory.BLOCKS, 1.0F, 1.0F);
            } else if (player.capabilities.allowEdit && (sign.getPlayer() == null || sign.getPlayer() == player
                    || !sign.getPlayer().isEntityAlive() || sign.getPlayer().getDistanceSq(pos) > 64.0D)) {
                openEditor(player, sign);
            }
        }
        return true;
    }

    public static void openEditor(EntityPlayer player, TileEntityHangingSign sign) {
        if (!(player instanceof EntityPlayerMP) || ((EntityPlayerMP) player).connection == null) return;
        ((EntityPlayerMP) player).connection.sendPacket(new SPacketBlockChange(player.world, sign.getPos()));
        player.openEditSign(sign);
    }

    @Override
    public Item getItemDropped(IBlockState state, Random random, int fortune) {
        return Item.REGISTRY.getObject(new ResourceLocation(wood.getResourceDomain(),
                wood.getResourcePath() + "_hanging_sign"));
    }

    @Override
    public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
        return new ItemStack(getItemDropped(state, world.rand, 0));
    }

    public static final class Wall extends BlockHangingSign {
        public Wall(String woodName, SoundType sound) {
            this(new ResourceLocation(FarmerFutureDelight.MODID, woodName), sound);
        }

        public Wall(ResourceLocation wood, SoundType sound) {
            super(wood, true, sound);
        }

        @Override
        protected BlockStateContainer createBlockState() {
            return new BlockStateContainer(this, FACING);
        }
    }
}
