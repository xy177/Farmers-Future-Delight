package xy177.farmersfuturedelight.common.block;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.NonNullList;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Explosion;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldServerMulti;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraftforge.common.property.ExtendedBlockState;
import net.minecraftforge.fluids.FluidRegistry;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.IWaterloggableBlock;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.fluid.FFDStoredFluidStates;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.core.FFDHeightHooks;
import xy177.farmersfuturedelight.core.FFDProjectileFire;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Collections;
import java.util.Random;

public class BlockGlowLichen extends Block implements IGrowable, IWaterloggableBlock {
    public static final PropertyBool DOWN = PropertyBool.create("down");
    public static final PropertyBool UP = PropertyBool.create("up");
    public static final PropertyBool NORTH = PropertyBool.create("north");
    public static final PropertyBool SOUTH = PropertyBool.create("south");

    private static final int FACE_MASK = 0x3F;
    private static final int WATER_BIT = 0x40;
    private static final AxisAlignedBB DOWN_AABB =
            new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.0625D, 1.0D);
    private static final AxisAlignedBB UP_AABB =
            new AxisAlignedBB(0.0D, 0.9375D, 0.0D, 1.0D, 1.0D, 1.0D);
    private static final AxisAlignedBB NORTH_AABB =
            new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 0.0625D);
    private static final AxisAlignedBB SOUTH_AABB =
            new AxisAlignedBB(0.0D, 0.0D, 0.9375D, 1.0D, 1.0D, 1.0D);
    private static final AxisAlignedBB WEST_AABB =
            new AxisAlignedBB(0.0D, 0.0D, 0.0D, 0.0625D, 1.0D, 1.0D);
    private static final AxisAlignedBB EAST_AABB =
            new AxisAlignedBB(0.9375D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D);

    private final int variantIndex;
    private final boolean resin;

    public BlockGlowLichen(String registryName, int variantIndex) {
        this(registryName, variantIndex, false);
    }

    public BlockGlowLichen(String registryName, int variantIndex, boolean resin) {
        super(Material.VINE, resin ? MapColor.ADOBE : MapColor.SILVER);
        this.variantIndex = variantIndex;
        this.resin = resin;
        setRegistryName(FarmerFutureDelight.MODID, registryName);
        setUnlocalizedName(FarmerFutureDelight.MODID + (resin ? ".resin_clump" : ".glow_lichen"));
        setHardness(resin ? 0.0F : 0.2F);
        setSoundType(resin ? FFDSounds.RESIN : SoundType.PLANT);
        setLightOpacity(0);
        setLightLevel(resin ? 0.0F : 7.0F / 15.0F);
        setTickRandomly(true);
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setDefaultState(blockState.getBaseState()
                .withProperty(BlockLiquid.LEVEL, 0)
                .withProperty(DOWN, false)
                .withProperty(UP, false)
                .withProperty(NORTH, false)
                .withProperty(SOUTH, false));
    }

    private static void refreshSupport(World world, BlockPos pos, int facesToCheck, boolean generating,
                                       @Nullable Chunk chunk) {
        boolean inChunk = local(chunk, pos);
        if (world.isRemote || !inChunk && !world.isBlockLoaded(pos)) return;
        IBlockState state = inChunk && !FFDHeightHooks.isOutsideBuildHeight(world, pos)
                ? chunk.getBlockState(pos) : world.getBlockState(pos);
        if (!(state.getBlock() instanceof BlockGlowLichen)) {
            return;
        }
        int oldMask = getFaceMask(state);
        int validMask = oldMask;
        for (EnumFacing face : EnumFacing.VALUES) {
            if ((validMask & facesToCheck & faceBit(face)) == 0) {
                continue;
            }
            BlockPos supportPos = pos.offset(face);
            boolean sameChunk = local(chunk, supportPos);
            if (FFDHeightHooks.isOutsideBuildHeight(world, supportPos)
                || (sameChunk || world.isBlockLoaded(supportPos)) && !isSupport(world, supportPos, face.getOpposite(),
                        sameChunk ? chunk.getBlockState(supportPos) : world.getBlockState(supportPos))) {
                validMask &= ~faceBit(face);
            }
        }
        int flags = generating ? 2 | 16 : 2;
        if (validMask == 0) {
            if (generating && WaterloggedBlockApi.isWaterlogged(world, pos)
                    && WaterloggedBlockApi.getContainedFluid(world, pos) != FluidRegistry.WATER
                    && !world.isAreaLoaded(pos.add(-1, 0, -1), pos.add(1, 0, 1))) {
                scheduleGeneratedUpdate(world, pos, state.getBlock(), 1);
                return;
            }
            WaterloggedBlockApi.restoreFluid(world, pos, state, flags);
        } else if (validMask != oldMask) {
            IBlockState fluid = FFDStoredFluidStates.get(world, pos);
            IBlockState updated = multifaceState(validMask, isWaterlogged(state), isResin(state));
            boolean changed;
            if (generating) {
                try (WaterloggedPlantFluid.WorldgenScope ignored = WaterloggedPlantFluid.enterWorldgen()) {
                    changed = world.setBlockState(pos, updated, flags);
                }
            } else {
                changed = world.setBlockState(pos, updated, flags);
            }
            if (changed && fluid != null) {
                FFDStoredFluidStates.set(world, pos, fluid);
            }
            if (generating && changed && updated.getBlock() != state.getBlock()
                    && WaterloggedBlockApi.isWaterlogged(world, pos)) {
                scheduleGeneratedUpdate(world, pos, updated.getBlock(), WaterloggedBlockApi.fluidTickRate(world,
                    WaterloggedBlockApi.getContainedFluid(world, pos)));
            }
        }
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new ExtendedBlockState(this,
                new IProperty<?>[] {
                        BlockLiquid.LEVEL, DOWN, UP, NORTH, SOUTH},
                WaterloggedBlockApi.extendedProperties());
    }

    private static void scheduleGeneratedUpdate(World world, BlockPos pos, Block block, int delay) {
        if (world instanceof FFDStoredFluidStates.Page) FFDStoredFluidStates.schedule(world, pos, block, delay);
        else world.scheduleBlockUpdate(pos, block, delay, 0);
    }

    @Override
    public MapColor getMapColor(@Nonnull IBlockState state, @Nonnull IBlockAccess world, @Nonnull BlockPos pos) {
        return isWaterlogged(state) ? MapColor.WATER : super.getMapColor(state, world, pos);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        int meta = 0;
        if (state.getValue(DOWN)) {
            meta |= faceBit(EnumFacing.DOWN);
        }
        if (state.getValue(UP)) {
            meta |= faceBit(EnumFacing.UP);
        }
        if (state.getValue(NORTH)) {
            meta |= faceBit(EnumFacing.NORTH);
        }
        if (state.getValue(SOUTH)) {
            meta |= faceBit(EnumFacing.SOUTH);
        }
        return meta;
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState()
                .withProperty(BlockLiquid.LEVEL, 0)
                .withProperty(DOWN, (meta & faceBit(EnumFacing.DOWN)) != 0)
                .withProperty(UP, (meta & faceBit(EnumFacing.UP)) != 0)
                .withProperty(NORTH, (meta & faceBit(EnumFacing.NORTH)) != 0)
                .withProperty(SOUTH, (meta & faceBit(EnumFacing.SOUTH)) != 0);
    }

    public static boolean isGlowLichen(IBlockState state) {
        return state.getBlock() instanceof BlockGlowLichen && !((BlockGlowLichen) state.getBlock()).resin;
    }

    public static boolean isResin(IBlockState state) {
        return state.getBlock() instanceof BlockGlowLichen && ((BlockGlowLichen) state.getBlock()).resin;
    }

    public static boolean isWaterlogged(IBlockState state) {
        return state.getBlock() instanceof BlockGlowLichen && (((BlockGlowLichen) state.getBlock()).variantIndex & 4) != 0;
    }

    @Override
    public boolean isWaterloggedState(IBlockState state) {
        return isWaterlogged(state);
    }

    @Override
    public IBlockState setWaterloggedState(IBlockState state, boolean waterlogged) {
        return multifaceState(getFaceMask(state), waterlogged, resin);
    }

    public static int getFaceMask(IBlockState state) {
        if (!(state.getBlock() instanceof BlockGlowLichen)) {
            return 0;
        }
        BlockGlowLichen block = (BlockGlowLichen) state.getBlock();
        int mask = (block.variantIndex & 3) << 4;
        if (state.getValue(DOWN)) {
            mask |= faceBit(EnumFacing.DOWN);
        }
        if (state.getValue(UP)) {
            mask |= faceBit(EnumFacing.UP);
        }
        if (state.getValue(NORTH)) {
            mask |= faceBit(EnumFacing.NORTH);
        }
        if (state.getValue(SOUTH)) {
            mask |= faceBit(EnumFacing.SOUTH);
        }
        return mask;
    }

    public static boolean hasFace(IBlockState state, EnumFacing face) {
        return (getFaceMask(state) & faceBit(face)) != 0;
    }

    public static int faceBit(EnumFacing face) {
        return 1 << face.getIndex();
    }

    public static IBlockState stateFor(int faceMask, boolean waterlogged) {
        return multifaceState(faceMask, waterlogged, false);
    }

    public static IBlockState resinStateFor(int faceMask, boolean waterlogged) {
        return multifaceState(faceMask, waterlogged, true);
    }

    public static IBlockState multifaceState(int faceMask, boolean waterlogged, boolean resin) {
        int normalizedMask = faceMask & FACE_MASK;
        if (normalizedMask == 0) {
            return waterlogged ? Blocks.WATER.getDefaultState() : Blocks.AIR.getDefaultState();
        }
        int packed = normalizedMask | (waterlogged ? WATER_BIT : 0);
        BlockGlowLichen block = (resin ? FFDBlocks.RESIN_CLUMP_VARIANTS : FFDBlocks.GLOW_LICHEN_VARIANTS)[packed >>> 4];
        return block.getDefaultState()
                .withProperty(BlockLiquid.LEVEL, 0)
                .withProperty(DOWN, (normalizedMask & faceBit(EnumFacing.DOWN)) != 0)
                .withProperty(UP, (normalizedMask & faceBit(EnumFacing.UP)) != 0)
                .withProperty(NORTH, (normalizedMask & faceBit(EnumFacing.NORTH)) != 0)
                .withProperty(SOUTH, (normalizedMask & faceBit(EnumFacing.SOUTH)) != 0);
    }

    @Override
    public IBlockState getExtendedState(@Nonnull IBlockState state, @Nonnull IBlockAccess world, @Nonnull BlockPos pos) {
        return WaterloggedBlockApi.getExtendedState(state, world, pos);
    }

    @Override
    public Material getMaterial(@Nonnull IBlockState state) {
        return isWaterlogged(state) ? Material.WATER : Material.VINE;
    }

    @Override
    public boolean canPlaceBlockAt(@Nonnull World world, @Nonnull BlockPos pos) {
        if ((!resin && !FFDItems.isGlowLichenEnabled()) || !canOccupy(world, pos, resin)) {
            return false;
        }
        return findPlacementFace(world, pos, null) != null;
    }

    public static boolean canOccupy(IBlockAccess world, BlockPos pos, boolean resin) {
        IBlockState state = world.getBlockState(pos);
        if (resin) {
            return isResin(state) || state.getMaterial() == Material.AIR || isSourceWater(state);
        }
        return !isResin(state) && (state.getMaterial() == Material.AIR || isGlowLichen(state)
                || WaterloggedBlockApi.containsWater(state));
    }

    public static boolean isSourceWater(IBlockState state) {
        Block block = state.getBlock();
        return (block == Blocks.WATER || block == Blocks.FLOWING_WATER) && state.getValue(BlockLiquid.LEVEL) == 0;
    }

    @Nullable
    public static EnumFacing findPlacementFace(IBlockAccess world, BlockPos pos,
                                                 @Nullable EnumFacing preferred) {
        IBlockState state = world.getBlockState(pos);
        int mask = getFaceMask(state);
        if (preferred != null && (mask & faceBit(preferred)) == 0
                && canAttachTo(world, pos, preferred)) {
            return preferred;
        }
        for (EnumFacing face : EnumFacing.VALUES) {
            if (face != preferred && (mask & faceBit(face)) == 0 && canAttachTo(world, pos, face)) {
                return face;
            }
        }
        return null;
    }

    public static boolean canAttachTo(IBlockAccess world, BlockPos pos, EnumFacing face) {
        return isSupport(world, pos.offset(face), face.getOpposite());
    }

    private static boolean isSupport(IBlockAccess world, BlockPos supportPos, EnumFacing supportFace) {
        return isSupport(world, supportPos, supportFace, world.getBlockState(supportPos));
    }

    private static boolean isSupport(IBlockAccess world, BlockPos supportPos, EnumFacing supportFace,
                                     IBlockState support) {
        return support.isSideSolid(world, supportPos, supportFace)
                || support.getBlockFaceShape(world, supportPos, supportFace) == BlockFaceShape.SOLID;
    }

    @Override
    public boolean canPlaceBlockOnSide(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull EnumFacing side) {
        return (resin || FFDItems.isGlowLichenEnabled()) && canOccupy(world, pos, resin)
                && findPlacementFace(world, pos, side.getOpposite()) != null;
    }

    @Override
    public IBlockState getStateForPlacement(World world, @Nonnull BlockPos pos, EnumFacing facing,
                                            float hitX, float hitY, float hitZ, int meta,
                                            @Nonnull EntityLivingBase placer, @Nonnull EnumHand hand) {
        IBlockState oldState = world.getBlockState(pos);
        EnumFacing face = findPlacementFace(world, pos, facing.getOpposite());
        if (face == null) {
            return oldState;
        }
        int mask = getFaceMask(oldState) | faceBit(face);
        boolean waterlogged = WaterloggedBlockApi.containsWater(oldState);
        return multifaceState(mask, waterlogged, resin);
    }

    public static void refreshSupport(World world, BlockPos pos) {
        refreshSupport(world, pos, FACE_MASK);
    }

    public static void refreshSupport(World world, BlockPos pos, int facesToCheck) {
        refreshSupport(world, pos, facesToCheck, false, null);
    }

    public static void refreshGeneratedSupport(World world, BlockPos pos, int facesToCheck) {
        refreshSupport(world, pos, facesToCheck, true, null);
    }

    public static void refreshGeneratedSupport(World world, BlockPos pos, int facesToCheck, Chunk chunk) {
        boolean standard = (world.getClass() == WorldServer.class || world.getClass() == WorldServerMulti.class)
            && world.getChunkProvider().getClass() == ChunkProviderServer.class
            && chunk.getClass() == Chunk.class && chunk.getWorld() == world;
        refreshSupport(world, pos, facesToCheck, true, standard ? chunk : null);
    }

    private static boolean local(@Nullable Chunk chunk, BlockPos pos) {
        return chunk != null && chunk.x == pos.getX() >> 4 && chunk.z == pos.getZ() >> 4 && chunk.isLoaded();
    }

    @Override
    public void onBlockAdded(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull IBlockState state) {
        super.onBlockAdded(world, pos, state);
        WaterloggedBlockApi.onBlockAdded(world, pos, this);
    }

    @Override
    public void neighborChanged(@Nonnull IBlockState state, World world, @Nonnull BlockPos pos,
                                @Nonnull Block blockIn, @Nonnull BlockPos fromPos) {
        if (world.isRemote) {
            return;
        }
        refreshSupport(world, pos);
        IBlockState current = world.getBlockState(pos);
        WaterloggedBlockApi.onNeighborChanged(world, pos, current.getBlock());
    }

    @Override
    public void randomTick(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull IBlockState state, @Nonnull Random random) {
        refreshSupport(world, pos);
    }

    public static ObjectArrayList<EnumFacing> presentFaces(IBlockState state) {
        ObjectArrayList<EnumFacing> faces = new ObjectArrayList<>(EnumFacing.VALUES.length);
        int mask = getFaceMask(state);
        for (EnumFacing face : EnumFacing.VALUES) {
            if ((mask & faceBit(face)) != 0) {
                faces.add(face);
            }
        }
        return faces;
    }

    @Override
    public boolean removedByPlayer(@Nonnull IBlockState state, @Nonnull World world, @Nonnull BlockPos pos,
                                   @Nonnull EntityPlayer player, boolean willHarvest) {
        onBlockHarvested(world, pos, state, player);
        return WaterloggedBlockApi.restoreFluid(world, pos, state, world.isRemote ? 11 : 3);
    }

    @Override
    public void onBlockExploded(World world, @Nonnull BlockPos pos, @Nonnull Explosion explosion) {
        IBlockState state = world.getBlockState(pos);
        WaterloggedBlockApi.restoreFluid(world, pos, state, 3);
        onBlockDestroyedByExplosion(world, pos, explosion);
    }

    @Override
    public Item getItemDropped(@Nonnull IBlockState state, @Nonnull Random random, int fortune) {
        return resin ? FFDItems.RESIN_CLUMP : Item.getItemFromBlock(Blocks.AIR);
    }

    @Override
    public void getDrops(@Nonnull NonNullList<ItemStack> drops, @Nonnull IBlockAccess world, @Nonnull BlockPos pos,
                         @Nonnull IBlockState state, int fortune) {
        if (resin) {
            drops.add(new ItemStack(FFDItems.RESIN_CLUMP, Math.max(1, Integer.bitCount(getFaceMask(state)))));
        }
    }

    @Override
    public void harvestBlock(@Nonnull World world, @Nonnull EntityPlayer player, @Nonnull BlockPos pos, @Nonnull IBlockState state,
                             @Nullable TileEntity tile, @Nonnull ItemStack tool) {
        if (resin) {
            super.harvestBlock(world, player, pos, state, tile, tool);
            return;
        }
        player.addStat(StatList.getBlockStats(this));
        player.addExhaustion(0.005F);
        if (!world.isRemote && FFDItems.isGlowLichenEnabled() && tool.getItem() == Items.SHEARS) {
            spawnAsEntity(world, pos,
                    new ItemStack(FFDItems.GLOW_LICHEN, Integer.bitCount(getFaceMask(state))));
        }
    }

    @Override
    public ItemStack getItem(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull IBlockState state) {
        return new ItemStack(resin ? FFDItems.RESIN_CLUMP : FFDItems.GLOW_LICHEN);
    }

    @Override
    public boolean canGrow(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull IBlockState state, boolean isClient) {
        return !resin && canSpreadFromAnyFace(world, pos, state);
    }

    @Override
    public boolean canUseBonemeal(@Nonnull World world, @Nonnull Random random, @Nonnull BlockPos pos, @Nonnull IBlockState state) {
        return !resin;
    }

    @Override
    public void grow(@Nonnull World world, @Nonnull Random random, @Nonnull BlockPos pos, @Nonnull IBlockState state) {
        if (!resin) {
            spreadFromRandomFace(world, pos, state, random);
        }
    }

    public static boolean spreadFromRandomFace(World world, BlockPos pos, IBlockState state, Random random) {
        ObjectArrayList<EnumFacing> sourceFaces = presentFaces(state);
        Collections.shuffle(sourceFaces, random);
        Object[] sourceFaceArray = sourceFaces.elements();
        int sourceFaceCount = sourceFaces.size();
        for (int sourceFaceIndex = 0; sourceFaceIndex < sourceFaceCount; sourceFaceIndex++) {
            EnumFacing sourceFace = (EnumFacing) sourceFaceArray[sourceFaceIndex];
            ObjectArrayList<EnumFacing> directions = allFaces();
            Collections.shuffle(directions, random);
            Object[] directionArray = directions.elements();
            int directionCount = directions.size();
            for (int directionIndex = 0; directionIndex < directionCount; directionIndex++) {
                EnumFacing direction = (EnumFacing) directionArray[directionIndex];
                if (direction.getAxis() == sourceFace.getAxis()) {
                    continue;
                }
                if (trySpread(world, pos, sourceFace, direction, true)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean canSpreadFromAnyFace(IBlockAccess world, BlockPos pos, IBlockState state) {
        ObjectArrayList<EnumFacing> sourceFaces = presentFaces(state);
        Object[] sourceFaceArray = sourceFaces.elements();
        int sourceFaceCount = sourceFaces.size();
        for (int sourceFaceIndex = 0; sourceFaceIndex < sourceFaceCount; sourceFaceIndex++) {
            EnumFacing sourceFace = (EnumFacing) sourceFaceArray[sourceFaceIndex];
            for (EnumFacing direction : EnumFacing.VALUES) {
                if (direction.getAxis() != sourceFace.getAxis()
                        && trySpread(world, pos, sourceFace, direction, false)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean trySpread(IBlockAccess world, BlockPos pos, EnumFacing sourceFace,
                                     EnumFacing direction, boolean place) {
        IBlockState sourceState = world.getBlockState(pos);
        if (direction.getAxis() == sourceFace.getAxis() || hasFace(sourceState, direction)) {
            return false;
        }
        if (tryPlaceFace(world, pos, direction, place)) {
            return true;
        }
        if (tryPlaceFace(world, pos.offset(direction), sourceFace, place)) {
            return true;
        }
        return tryPlaceFace(world, pos.offset(direction).offset(sourceFace),
                direction.getOpposite(), place);
    }

    public static boolean tryPlaceFace(IBlockAccess world, BlockPos pos, EnumFacing face,
                                        boolean place) {
        IBlockState oldState = world.getBlockState(pos);
        if (!canOccupy(world, pos, false) || hasFace(oldState, face) || !canAttachTo(world, pos, face)) {
            return false;
        }
        if (place && world instanceof World) {
            boolean waterlogged = isGlowLichen(oldState)
                    ? isWaterlogged(oldState) : WaterloggedBlockApi.containsWater(oldState);
            ((World) world).setBlockState(pos,
                    stateFor(getFaceMask(oldState) | faceBit(face), waterlogged), 2);
        }
        return true;
    }

    public static ObjectArrayList<EnumFacing> allFaces() {
        ObjectArrayList<EnumFacing> faces = new ObjectArrayList<>(EnumFacing.VALUES.length);
        Collections.addAll(faces, EnumFacing.VALUES);
        return faces;
    }

    @Override
    public void updateTick(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull IBlockState state, @Nonnull Random random) {
        refreshSupport(world, pos);
        if (!world.isRemote) {
            IBlockState current = world.getBlockState(pos);
            if (isWaterlogged(current)) WaterloggedBlockApi.updateTick(world, pos, current);
        }
    }

    @Override
    public IBlockState withRotation(@Nonnull IBlockState state, @Nonnull Rotation rotation) {
        int rotatedMask = 0;
        for (EnumFacing face : EnumFacing.VALUES) {
            if (hasFace(state, face)) {
                rotatedMask |= faceBit(rotate(face, rotation));
            }
        }
        return multifaceState(rotatedMask, isWaterlogged(state), resin);
    }

    @Override
    public IBlockState withMirror(@Nonnull IBlockState state, @Nonnull Mirror mirror) {
        int mirroredMask = 0;
        for (EnumFacing face : EnumFacing.VALUES) {
            if (hasFace(state, face)) {
                mirroredMask |= faceBit(mirror(face, mirror));
            }
        }
        return multifaceState(mirroredMask, isWaterlogged(state), resin);
    }

    public static EnumFacing rotate(EnumFacing face, Rotation rotation) {
        if (!face.getAxis().isHorizontal()) {
            return face;
        }
        switch (rotation) {
            case CLOCKWISE_90:
                return face.rotateY();
            case CLOCKWISE_180:
                return face.getOpposite();
            case COUNTERCLOCKWISE_90:
                return face.rotateYCCW();
            default:
                return face;
        }
    }

    public static EnumFacing mirror(EnumFacing face, Mirror mirror) {
        if (mirror == Mirror.LEFT_RIGHT && face.getAxis() == EnumFacing.Axis.Z
                || mirror == Mirror.FRONT_BACK && face.getAxis() == EnumFacing.Axis.X) {
            return face.getOpposite();
        }
        return face;
    }

    @Override
    public Vec3d modifyAcceleration(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull Entity entity, @Nonnull Vec3d motion) {
        return WaterloggedBlockApi.modifyAcceleration(world, pos, entity, motion);
    }

    @Override
    public AxisAlignedBB getBoundingBox(@Nonnull IBlockState state, @Nonnull IBlockAccess source, @Nonnull BlockPos pos) {
        AxisAlignedBB result = null;
        for (EnumFacing face : EnumFacing.VALUES) {
            if (hasFace(state, face)) {
                AxisAlignedBB faceBox = boxFor(face);
                result = result == null ? faceBox : result.union(faceBox);
            }
        }
        return result == null ? FULL_BLOCK_AABB : result;
    }

    public static AxisAlignedBB boxFor(EnumFacing face) {
        switch (face) {
            case DOWN:
                return DOWN_AABB;
            case UP:
                return UP_AABB;
            case NORTH:
                return NORTH_AABB;
            case SOUTH:
                return SOUTH_AABB;
            case WEST:
                return WEST_AABB;
            case EAST:
            default:
                return EAST_AABB;
        }
    }

    @Override
    public boolean canCollideCheck(@Nonnull IBlockState state, boolean hitIfLiquid) {
        return (resin || !FFDProjectileFire.isTracingThrowable())
                && super.canCollideCheck(state, hitIfLiquid);
    }

    @Override
    @Nullable
    public AxisAlignedBB getCollisionBoundingBox(@Nonnull IBlockState state, @Nonnull IBlockAccess world, @Nonnull BlockPos pos) {
        return NULL_AABB;
    }

    @Override
    public boolean isReplaceable(@Nonnull IBlockAccess world, @Nonnull BlockPos pos) {
        return true;
    }

    @Override
    public boolean isOpaqueCube(@Nonnull IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(@Nonnull IBlockState state) {
        return false;
    }

    @Override
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    @Override
    public boolean canRenderInLayer(@Nonnull IBlockState state, @Nonnull BlockRenderLayer layer) {
        return layer == BlockRenderLayer.CUTOUT
                || isWaterlogged(state) && layer == BlockRenderLayer.TRANSLUCENT;
    }

    @Override
    public boolean shouldSideBeRendered(@Nonnull IBlockState state, @Nonnull IBlockAccess world, @Nonnull BlockPos pos,
                                        @Nonnull EnumFacing side) {
        if (isWaterlogged(state)
                && world.getBlockState(pos.offset(side)).getMaterial() == Material.WATER) {
            return false;
        }
        return super.shouldSideBeRendered(state, world, pos, side);
    }

    @Override
    public int getFlammability(@Nonnull IBlockAccess world, @Nonnull BlockPos pos, @Nonnull EnumFacing face) {
        return resin ? 0 : 100;
    }

    @Override
    public int getFireSpreadSpeed(@Nonnull IBlockAccess world, @Nonnull BlockPos pos, @Nonnull EnumFacing face) {
        return resin ? 0 : 15;
    }

    @Override
    public boolean canCreatureSpawn(@Nonnull IBlockState state, @Nonnull IBlockAccess world, @Nonnull BlockPos pos,
                                    @Nonnull EntityLiving.SpawnPlacementType type) {
        return false;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(@Nonnull IBlockAccess world, @Nonnull IBlockState state,
                                            @Nonnull BlockPos pos, @Nonnull EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    public EnumPushReaction getMobilityFlag(@Nonnull IBlockState state) {
        return EnumPushReaction.DESTROY;
    }
}
