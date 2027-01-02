package xy177.farmersfuturedelight.common.block;

import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.NonNullList;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Explosion;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.property.ExtendedBlockState;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.worldgen.FFDFeature;

public final class BlockSculkVein extends Block {
    private static final EnumFacing[] FACES = EnumFacing.VALUES;
    private static final PropertyBool[] ATTACHED = Arrays.stream(FACES).map(face -> PropertyBool.create(face.getName()))
            .toArray(PropertyBool[]::new);
    private static final PropertyBool WET = WaterloggedBlockApi.UNIVERSAL_WATERLOGGED;
    private static final AxisAlignedBB[] SHAPES = {
            new AxisAlignedBB(0, 0, 0, 1, 0.0625, 1), new AxisAlignedBB(0, 0.9375, 0, 1, 1, 1),
            new AxisAlignedBB(0, 0, 0, 1, 1, 0.0625), new AxisAlignedBB(0, 0, 0.9375, 1, 1, 1),
            new AxisAlignedBB(0, 0, 0, 0.0625, 1, 1), new AxisAlignedBB(0.9375, 0, 0, 1, 1, 1)
    };
    private final int highBits;
    private final IBlockState[] dry = new IBlockState[16];
    private final Reference2IntOpenHashMap<IBlockState> masks = new Reference2IntOpenHashMap<>(32);

    public BlockSculkVein(int variant) {
        super(Material.VINE, MapColor.BLACK);
        highBits = variant << 4;
        setDefaultState(faces(blockState.getBaseState(), 0).withProperty(WET, false));
        masks.defaultReturnValue(-1);
        for (int meta = 0; meta < dry.length; ++meta) {
            IBlockState state = faces(getDefaultState(), meta);
            dry[meta] = state;
            masks.put(state, highBits | meta);
            masks.put(state.withProperty(WET, true), highBits | meta);
        }
        setRegistryName(FarmerFutureDelight.MODID, variant == 0 ? "sculk_vein" : "sculk_vein_" + variant);
        setUnlocalizedName(FarmerFutureDelight.MODID + ".sculk_vein");
        if (variant == 0) setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(0.2F);
        setResistance(0.2F * 5.0F / 3.0F);
        setSoundType(FFDSounds.SCULK_VEIN);
        setHarvestLevel("hoe", 0);
        setLightOpacity(0);
        useNeighborBrightness = true;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        PropertyBool[] properties = {ATTACHED[0], ATTACHED[1], ATTACHED[2], ATTACHED[3], WET};
        return new ExtendedBlockState(this, properties, WaterloggedBlockApi.extendedProperties());
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return dry[meta & 15];
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return mask(state) & 15;
    }

    public static IBlockState faces(IBlockState state, int mask) {
        for (int index = 0; index < 4; ++index) {
            state = state.withProperty(ATTACHED[index], (mask & 1 << index) != 0);
        }
        return state;
    }

    public static int bit(EnumFacing face) {
        return 1 << face.getIndex();
    }

    public static int mask(IBlockState state) {
        if (!(state.getBlock() instanceof BlockSculkVein)) return 0;
        BlockSculkVein vein = (BlockSculkVein) state.getBlock();
        int mask = vein.masks.getInt(state);
        if (mask >= 0) return mask;
        // Extended states with unlisted properties are not canonical block states.
        mask = vein.highBits;
        for (int index = 0; index < 4; ++index) {
            if (state.getValue(ATTACHED[index])) mask |= 1 << index;
        }
        return mask;
    }

    public static IBlockState stateFor(int mask, boolean wet) {
        IBlockState state = FFDBlocks.SCULK_VEINS[(mask & 63) >>> 4].getStateFromMeta(mask);
        IBlockState waterlogged = wet ? WaterloggedBlockApi.withWaterlogged(state, true) : null;
        return waterlogged == null ? state : waterlogged;
    }

    public static boolean isSourceWater(IBlockState state) {
        return (state.getBlock() == Blocks.WATER || state.getBlock() == Blocks.FLOWING_WATER)
                && state.getValue(BlockLiquid.LEVEL) == 0;
    }

    public static boolean hasSupport(IBlockAccess world, BlockPos pos, EnumFacing face) {
        BlockPos support = pos.offset(face);
        IBlockState state = world.getBlockState(support);
        EnumFacing side = face.getOpposite();
        return state.isSideSolid(world, support, side) || state.getBlockFaceShape(world, support, side) == BlockFaceShape.SOLID;
    }

    public static boolean growFace(World world, BlockPos pos, EnumFacing face, boolean replacePlants) {
        if (!world.isBlockLoaded(pos, false) || !world.isBlockLoaded(pos.offset(face), false)) return false;
        IBlockState old = world.getBlockState(pos);
        IBlockState next = grownFace(world, pos, face, replacePlants, old);
        return next != null && world.setBlockState(pos, next, 3);
    }

    @Nullable
    public static IBlockState grownFace(IBlockAccess world, BlockPos pos, EnumFacing face, boolean replacePlants,
                                       IBlockState old) {
        int mask = mask(old);
        if ((mask & bit(face)) != 0 || !hasSupport(world, pos, face)) return null;
        boolean vein = old.getBlock() instanceof BlockSculkVein;
        boolean source = isSourceWater(old);
        if (!vein && !source && old.getMaterial() != Material.AIR
                && (!replacePlants || old.getMaterial().isLiquid() || old.getMaterial() == Material.FIRE
                || wet(world, pos, old) || !old.getBlock().isReplaceable(world, pos))) return null;
        return stateFor(mask | bit(face), source || vein && wet(world, pos, old));
    }

    private static boolean wet(IBlockAccess area, BlockPos pos, IBlockState state) {
        return area instanceof FFDFeature.View
                ? ((FFDFeature.View) area).hasFluid(pos.getX(), pos.getY(), pos.getZ())
                : WaterloggedBlockApi.isWaterlogged(area, pos, state);
    }

    public static int supportedMask(IBlockAccess area, BlockPos pos, int mask) {
        for (EnumFacing face : FACES) {
            int bit = bit(face);
            if ((mask & bit) == 0) continue;
            if (area instanceof World && !((World) area).isBlockLoaded(pos.offset(face))) continue;
            if (!hasSupport(area, pos, face)) mask &= ~bit;
        }
        return mask;
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        if (state.getMaterial().isLiquid() && !isSourceWater(state)) return false;
        if (!state.getBlock().isReplaceable(world, pos) && !isSourceWater(state)) return false;
        int mask = mask(state);
        for (EnumFacing face : FACES) if ((mask & bit(face)) == 0 && hasSupport(world, pos, face)) return true;
        return false;
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float hitX, float hitY,
                                            float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
        IBlockState current = world.getBlockState(pos);
        int mask = mask(current);
        EnumFacing[] ordered = FACES.clone();
        Vec3d look = placer.getLookVec();
        Arrays.sort(ordered, Comparator.comparingDouble(face -> -look.dotProduct(new Vec3d(face.getDirectionVec()))));
        EnumFacing support = side.getOpposite();
        if ((mask & bit(support)) != 0 || !hasSupport(world, pos, support)) {
            support = null;
            for (EnumFacing face : ordered) {
                if ((mask & bit(face)) == 0 && hasSupport(world, pos, face)) {
                    support = face;
                    break;
                }
            }
        }
        return support == null ? current : stateFor(mask | bit(support), isSourceWater(current)
                || current.getBlock() instanceof BlockSculkVein && WaterloggedBlockApi.isWaterlogged(world, pos));
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        WaterloggedBlockApi.onBlockAdded(world, pos, this);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos fromPos) {
        if (world.isRemote) return;
        int mask = mask(state);
        int valid = supportedMask(world, pos, mask);
        if (valid == 0) WaterloggedBlockApi.restoreFluid(world, pos, state, 3);
        else if (valid != mask) world.setBlockState(pos, stateFor(valid, WaterloggedBlockApi.isWaterlogged(world, pos)), 3);
        Block current = world.getBlockState(pos).getBlock();
        if (current instanceof BlockSculkVein) WaterloggedBlockApi.onNeighborChanged(world, pos, current);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (WaterloggedBlockApi.isWaterlogged(world, pos)) WaterloggedBlockApi.updateTick(world, pos, state);
    }

    @Override
    public boolean removedByPlayer(IBlockState state, World world, BlockPos pos, EntityPlayer player, boolean willHarvest) {
        onBlockHarvested(world, pos, state, player);
        return WaterloggedBlockApi.restoreFluid(world, pos, state, world.isRemote ? 11 : 3);
    }

    @Override
    public void onBlockExploded(World world, BlockPos pos, Explosion explosion) {
        WaterloggedBlockApi.restoreFluid(world, pos, world.getBlockState(pos), 3);
        onBlockDestroyedByExplosion(world, pos, explosion);
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        return true;
    }

    @Override
    protected ItemStack getSilkTouchDrop(IBlockState state) {
        return new ItemStack(FFDItems.SCULK_VEIN, Integer.bitCount(mask(state)));
    }

    @Override
    public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
        return new ItemStack(FFDItems.SCULK_VEIN);
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rotation) {
        int result = 0;
        int mask = mask(state);
        for (EnumFacing face : FACES) if ((mask & bit(face)) != 0) result |= bit(rotation.rotate(face));
        return stateFor(result, state.getValue(WET));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirror) {
        int result = 0;
        int mask = mask(state);
        for (EnumFacing face : FACES) if ((mask & bit(face)) != 0) result |= bit(mirror.mirror(face));
        return stateFor(result, state.getValue(WET));
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        int mask = mask(state);
        AxisAlignedBB bounds = null;
        for (int face = 0; face < SHAPES.length; ++face) {
            if ((mask & 1 << face) != 0) bounds = bounds == null ? SHAPES[face] : bounds.union(SHAPES[face]);
        }
        return bounds == null ? FULL_BLOCK_AABB : bounds;
    }

    @Nullable
    @Override
    public RayTraceResult collisionRayTrace(IBlockState state, World world, BlockPos pos, Vec3d start, Vec3d end) {
        int mask = mask(state);
        if (mask == 0) return rayTrace(pos, start, end, FULL_BLOCK_AABB);
        RayTraceResult closest = null;
        double distance = Double.POSITIVE_INFINITY;
        for (int face = 0; face < SHAPES.length; ++face) {
            if ((mask & 1 << face) == 0) continue;
            RayTraceResult hit = rayTrace(pos, start, end, SHAPES[face]);
            if (hit != null && hit.hitVec.squareDistanceTo(start) < distance) {
                closest = hit;
                distance = hit.hitVec.squareDistanceTo(start);
            }
        }
        return closest;
    }

    @Override
    public IBlockState getExtendedState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return WaterloggedBlockApi.getExtendedState(state, world, pos);
    }

    @Nullable
    @Override
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return NULL_AABB; }

    @Override
    public boolean isOpaqueCube(IBlockState state) { return false; }

    @Override
    public boolean isFullCube(IBlockState state) { return false; }

    @Override
    public boolean isPassable(IBlockAccess world, BlockPos pos) { return true; }

    @Override
    public boolean isReplaceable(IBlockAccess world, BlockPos pos) { return true; }

    @Override
    public EnumPushReaction getMobilityFlag(IBlockState state) { return EnumPushReaction.DESTROY; }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }

    @Override
    public boolean canRenderInLayer(IBlockState state, BlockRenderLayer layer) {
        return layer == BlockRenderLayer.CUTOUT || layer == BlockRenderLayer.TRANSLUCENT && WaterloggedBlockApi.isWaterlogged(state);
    }
}
