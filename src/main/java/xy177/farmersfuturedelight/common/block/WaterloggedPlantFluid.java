package xy177.farmersfuturedelight.common.block;

import it.unimi.dsi.fastutil.doubles.DoubleAVLTreeSet;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockSign;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.property.ExtendedBlockState;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.common.property.IUnlistedProperty;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.fluids.BlockFluidBase;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import xy177.farmersfuturedelight.api.IWaterloggableBlock;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.fluid.FFDStoredFluidStates;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class WaterloggedPlantFluid {
    private static final int WATER_TICK_RATE = 5;
    private static final List<WaterloggedBlockApi.Adapter> ADAPTERS = new ObjectArrayList<>();
    private static volatile WaterloggedBlockApi.Adapter[] adapterSnapshot =
            new WaterloggedBlockApi.Adapter[0];
    private static final List<WaterloggedBlockApi.FluidMixRule> FLUID_MIX_RULES = new ObjectArrayList<>();
    private static final Map<Block, ExtendedBlockState> RENDER_STATES = new Object2ObjectLinkedOpenHashMap<>();
    private static final ThreadLocal<AdapterCallbackGuard> ADAPTER_CALLBACK =
            ThreadLocal.withInitial(AdapterCallbackGuard::new);
    private static final ThreadLocal<WorldgenDepth> WORLDGEN_DEPTH = ThreadLocal.withInitial(WorldgenDepth::new);
    private static volatile WaterloggedBlockApi.FluidMixRule[] fluidMixSnapshot =
        new WaterloggedBlockApi.FluidMixRule[0];
    public static final IUnlistedProperty<Boolean> WATER_ABOVE = new BooleanProperty("water_above");
    public static final IUnlistedProperty<Boolean> WATER_NORTH_VISIBLE =
            new BooleanProperty("water_north_visible");
    public static final IUnlistedProperty<Boolean> WATER_SOUTH_VISIBLE =
            new BooleanProperty("water_south_visible");
    public static final IUnlistedProperty<Boolean> WATER_WEST_VISIBLE =
            new BooleanProperty("water_west_visible");
    public static final IUnlistedProperty<Boolean> WATER_EAST_VISIBLE =
            new BooleanProperty("water_east_visible");
    public static final IUnlistedProperty<Boolean> WATER_DOWN_VISIBLE =
            new BooleanProperty("water_down_visible");
    public static final IUnlistedProperty<Float> WATER_NORTH_WEST =
            new FloatProperty("water_north_west");
    public static final IUnlistedProperty<Float> WATER_SOUTH_WEST =
            new FloatProperty("water_south_west");
    public static final IUnlistedProperty<Float> WATER_SOUTH_EAST =
            new FloatProperty("water_south_east");
    public static final IUnlistedProperty<Float> WATER_NORTH_EAST =
            new FloatProperty("water_north_east");
    public static final IUnlistedProperty<Float> WATER_MODEL_OFFSET_X =
            new FloatProperty("water_model_offset_x", -1.0F, 1.0F);
    public static final IUnlistedProperty<Float> WATER_MODEL_OFFSET_Y =
            new FloatProperty("water_model_offset_y", -1.0F, 1.0F);
    public static final IUnlistedProperty<Float> WATER_MODEL_OFFSET_Z =
            new FloatProperty("water_model_offset_z", -1.0F, 1.0F);
    public static final IUnlistedProperty<String> CONTAINED_FLUID =
            new StringProperty("contained_fluid");

    private WaterloggedPlantFluid() {
    }

    public static synchronized void registerAdapter(WaterloggedBlockApi.Adapter adapter) {
        if (adapter != null && !ADAPTERS.contains(adapter)) {
            ADAPTERS.add(adapter);
            adapterSnapshot = ADAPTERS.toArray(new WaterloggedBlockApi.Adapter[0]);
        }
    }

    public static boolean hasRegisteredAdapters() {
        return adapterSnapshot.length != 0;
    }

    public static synchronized void unregisterAdapter(WaterloggedBlockApi.Adapter adapter) {
        if (ADAPTERS.remove(adapter)) {
            adapterSnapshot = ADAPTERS.toArray(new WaterloggedBlockApi.Adapter[0]);
        }
    }

    public static synchronized void registerFluidMixRule(WaterloggedBlockApi.FluidMixRule rule) {
        if (rule != null && !FLUID_MIX_RULES.contains(rule)) {
            FLUID_MIX_RULES.add(rule);
            fluidMixSnapshot = FLUID_MIX_RULES.toArray(new WaterloggedBlockApi.FluidMixRule[0]);
        }
    }

    public static synchronized void unregisterFluidMixRule(WaterloggedBlockApi.FluidMixRule rule) {
        if (FLUID_MIX_RULES.remove(rule)) {
            fluidMixSnapshot = FLUID_MIX_RULES.toArray(new WaterloggedBlockApi.FluidMixRule[0]);
        }
    }

    public static WorldgenScope enterWorldgen() {
        WORLDGEN_DEPTH.get().value++;
        return new WorldgenScope();
    }

    public static boolean isWorldgen() {
        return WORLDGEN_DEPTH.get().value > 0;
    }

    public static boolean isSourceWater(IBlockAccess world, BlockPos pos) {
        return WaterloggedBlockApi.getSourceFluid(world, pos) == FluidRegistry.WATER;
    }

    public static boolean containsWater(IBlockAccess world, BlockPos pos) {
        return WaterloggedBlockApi.getContainedFluid(world, pos) == FluidRegistry.WATER;
    }

    public static boolean containsWater(IBlockState state) {
        if (state == null) {
            return false;
        }
        if (isWaterloggedBlock(state)) {
            return true;
        }
        Block block = state.getBlock();
        return block == Blocks.WATER || block == Blocks.FLOWING_WATER;
    }

    public static boolean isSourceWater(IBlockState state) {
        if (state == null) {
            return false;
        }
        if (isWaterloggedBlock(state)) {
            return true;
        }
        if (state.getMaterial() != Material.WATER
                || !state.getPropertyKeys().contains(BlockLiquid.LEVEL)
                || state.getValue(BlockLiquid.LEVEL) != 0) {
            return false;
        }
        Block block = state.getBlock();
        return block == Blocks.WATER || block == Blocks.FLOWING_WATER;
    }

    public static boolean isWaterloggedBlock(IBlockState state) {
        if (state == null) {
            return false;
        }
        if (state instanceof IExtendedBlockState
                && ((IExtendedBlockState) state).getUnlistedNames().contains(CONTAINED_FLUID)
                && ((IExtendedBlockState) state).getValue(CONTAINED_FLUID) != null) {
            return !((IExtendedBlockState) state).getValue(CONTAINED_FLUID).isEmpty();
        }
        Block block = state.getBlock();
        if (block instanceof IWaterloggableBlock) {
            return ((IWaterloggableBlock) block).isWaterloggedState(state);
        }
        boolean universal = WaterloggedBlockApi.hasUniversalWaterloggedProperty(state);
        if ((!universal && adapterSnapshot.length == 0) || !FFDConfig.isWaterloggingEnabled()) {
            return false;
        }
        if (universal) {
            return state.getValue(WaterloggedBlockApi.UNIVERSAL_WATERLOGGED);
        }
        return adapterIsWaterlogged(state);
    }

    public static boolean isWaterlogged(IBlockState state) {
        return isWaterloggedBlock(state);
    }

    public static boolean hasWaterAbove(IBlockAccess world, BlockPos pos) {
        return WaterloggedBlockApi.containsWater(world, pos.up());
    }

    public static IUnlistedProperty<?>[] extendedProperties() {
        return new IUnlistedProperty<?>[] {
                WATER_ABOVE, WATER_NORTH_VISIBLE, WATER_SOUTH_VISIBLE,
                WATER_WEST_VISIBLE, WATER_EAST_VISIBLE, WATER_DOWN_VISIBLE,
                WATER_NORTH_WEST, WATER_SOUTH_WEST,
                WATER_SOUTH_EAST, WATER_NORTH_EAST,
                WATER_MODEL_OFFSET_X, WATER_MODEL_OFFSET_Y, WATER_MODEL_OFFSET_Z,
                CONTAINED_FLUID};
    }

    public static IBlockState getExtendedState(IBlockState state, IBlockAccess world, BlockPos pos) {
        IBlockState host = world.getBlockState(pos);
        if (!WaterloggedBlockApi.isWaterlogged(world, pos, host)) {
            return state;
        }
        if (!(state instanceof IExtendedBlockState)
                || !((IExtendedBlockState) state).getUnlistedNames().contains(WATER_ABOVE)) {
            IBlockState original = state;
            ExtendedBlockState container;
            synchronized (RENDER_STATES) {
                container = RENDER_STATES.get(state.getBlock());
                if (container == null) {
                    List<IUnlistedProperty<?>> unlisted = new ObjectArrayList<>();
                    if (state instanceof IExtendedBlockState) {
                        unlisted.addAll(((IExtendedBlockState) state).getUnlistedNames());
                    }
                    for (IUnlistedProperty<?> property : extendedProperties()) {
                        if (!unlisted.contains(property)) {
                            unlisted.add(property);
                        }
                    }
                    container = new ExtendedBlockState(state.getBlock(),
                            state.getPropertyKeys().toArray(new IProperty<?>[0]),
                            unlisted.toArray(new IUnlistedProperty<?>[0]));
                    RENDER_STATES.put(state.getBlock(), container);
                }
            }
            state = container.getBaseState();
            for (IProperty<?> property : original.getPropertyKeys()) {
                state = copyListedProperty(state, original, property);
            }
            if (original instanceof IExtendedBlockState) {
                for (IUnlistedProperty<?> property
                        : ((IExtendedBlockState) original).getUnlistedNames()) {
                    state = copyUnlistedProperty((IExtendedBlockState) state,
                            (IExtendedBlockState) original, property);
                }
            }
        }
        IExtendedBlockState extended = (IExtendedBlockState) state;
        Fluid fluid = WaterloggedBlockApi.getContainedFluid(world, pos, host);
        if (fluid == null) {
            return extended.withProperty(CONTAINED_FLUID, "");
        }
        // All four corner stencils include this column. Matching fluid above
        // therefore fixes every height regardless of the bordering levels.
        boolean above = hasFluidAbove(world, pos, fluid);
        float northWest = 1.0F;
        float southWest = 1.0F;
        float southEast = 1.0F;
        float northEast = 1.0F;
        if (!above) {
            northWest = getFluidHeight(world, pos, fluid);
            southWest = getFluidHeight(world, pos.south(), fluid);
            BlockPos east = pos.east();
            southEast = getFluidHeight(world, east.south(), fluid);
            northEast = getFluidHeight(world, east, fluid);
        }
        Vec3d offset = state.getOffset(world, pos);
        BlockPos.MutableBlockPos adjacent = new BlockPos.MutableBlockPos();
        return WaterloggedRenderState.render(extended, above,
            isFluidFaceVisible(state, world, pos, EnumFacing.NORTH, fluid, adjacent),
            isFluidFaceVisible(state, world, pos, EnumFacing.SOUTH, fluid, adjacent),
            isFluidFaceVisible(state, world, pos, EnumFacing.WEST, fluid, adjacent),
            isFluidFaceVisible(state, world, pos, EnumFacing.EAST, fluid, adjacent),
            isFluidFaceVisible(state, world, pos, EnumFacing.DOWN, fluid, adjacent),
            northWest, southWest, southEast, northEast,
            (float) offset.x, (float) offset.y, (float) offset.z, fluid.getName());
    }

    public static <T extends Comparable<T>> IBlockState copyListedProperty(
            IBlockState target, IBlockState source, IProperty<T> property) {
        return target.withProperty(property, source.getValue(property));
    }

    public static <T> IBlockState copyUnlistedProperty(IExtendedBlockState target,
            IExtendedBlockState source, IUnlistedProperty<T> property) {
        return target.withProperty(property, source.getValue(property));
    }

    public static boolean isFluidFaceVisible(IBlockState state, IBlockAccess world,
            BlockPos pos, EnumFacing face) {
        Fluid fluid = WaterloggedBlockApi.getContainedFluid(world, pos);
        return isFluidFaceVisible(state, world, pos, face, fluid, null);
    }

    private static boolean isFluidFaceVisible(IBlockState state, IBlockAccess world,
                                              BlockPos pos, EnumFacing face, Fluid fluid, @Nullable BlockPos.MutableBlockPos cursor) {
        // Neighbor coordinates are only used for reads. The host-side Forge hook gets the caller's position.
        BlockPos adjacent = cursor == null ? pos.offset(face) : cursor.setPos(pos).move(face);
        IBlockState neighbor = world.getBlockState(adjacent);
        return (fluid == null || WaterloggedBlockApi.getContainedFluid(world, adjacent, neighbor) != fluid)
                && (state.getBlock() instanceof BlockLeaves
                        || !state.isSideSolid(world, pos, face))
                && !neighbor.isOpaqueCube();
    }

    public static IBlockState getFluidState(IBlockState state) {
        if (state == null) {
            return Blocks.AIR.getDefaultState();
        }
        if (isSourceWater(state)) {
            return Blocks.WATER.getDefaultState();
        }
        if (state.getMaterial() == Material.WATER
                && state.getPropertyKeys().contains(BlockLiquid.LEVEL)) {
            return Blocks.FLOWING_WATER.getDefaultState()
                    .withProperty(BlockLiquid.LEVEL, state.getValue(BlockLiquid.LEVEL));
        }
        return Blocks.AIR.getDefaultState();
    }

    private static boolean hasFluidAbove(IBlockAccess world, BlockPos pos, Fluid fluid) {
        BlockPos above = pos.up();
        return fluid != null && WaterloggedBlockApi.getContainedFluid(world, above, world.getBlockState(above)) == fluid;
    }

    public static float getFluidHeight(IBlockAccess world, BlockPos pos, Fluid fluid) {
        int count = 0;
        float total = 0.0F;
        for (int index = 0; index < 4; index++) {
            BlockPos sample = pos.add(-(index & 1), 0, -((index >> 1) & 1));
            if (hasFluidAbove(world, sample, fluid)) {
                return 1.0F;
            }
            IBlockState state = world.getBlockState(sample);
            Material material = state.getMaterial();
            Fluid sampleFluid = WaterloggedBlockApi.getContainedFluid(world, sample, state);
            if (fluid == null || sampleFluid != fluid) {
                if (sampleFluid != null) {
                    continue;
                }
                if (!material.isSolid()) {
                    count++;
                }
                continue;
            }
            IBlockState stored = FFDStoredFluidStates.get(world, sample, state);
            int level = fluidLevel(stored == null ? state : stored);
            float height = fluidHeight(world, sample, stored == null ? state : stored, level);
            if (height >= 0.999F || level == 0) {
                total += height * 10.0F;
                count += 10;
            }
            total += height;
            count++;
        }
        return count == 0 ? 0.0F : total / count;
    }

    public static boolean isWaterState(IBlockState state) {
        return state != null
                && (state.getMaterial() == Material.WATER || isSourceWater(state));
    }

    public static boolean isSourceFluid(IBlockState state) {
        if (state == null || WaterloggedBlockApi.getFluidForBlock(state.getBlock()) == null) {
            return false;
        }
        return fluidLevel(state) == 0;
    }

    public static boolean containsFluid(IBlockAccess world, BlockPos pos, Fluid fluid) {
        return fluid != null && WaterloggedBlockApi.getContainedFluid(world, pos) == fluid;
    }

    public static int fluidLevel(IBlockState state) {
        if (state == null || isWaterloggedBlock(state)) {
            return 0;
        }
        if (state.getPropertyKeys().contains(BlockLiquid.LEVEL)) {
            return state.getValue(BlockLiquid.LEVEL);
        }
        if (state.getPropertyKeys().contains(BlockFluidBase.LEVEL)) {
            return state.getValue(BlockFluidBase.LEVEL);
        }
        return state.getBlock().getMetaFromState(state) & 15;
    }

    public static float fluidHeight(IBlockAccess world, BlockPos pos, IBlockState state,
                                     int level) {
        if (isWaterloggedBlock(state)) {
            return 1.0F - BlockLiquid.getLiquidHeightPercent(0);
        }
        if (state.getBlock() instanceof BlockFluidBase) {
            return Math.max(0.0F, Math.min(1.0F,
                    ((BlockFluidBase) state.getBlock()).getFluidHeightForRender(
                            world, pos, world.getBlockState(pos.up()))));
        }
        return 1.0F - BlockLiquid.getLiquidHeightPercent(level);
    }

    public static void onBlockAdded(World world, BlockPos pos, Block block) {
        if (world.isRemote || isWorldgen()) {
            return;
        }
        if (!world.isAreaLoaded(pos, 1, false)) {
            IBlockState state = world.getBlockState(pos);
            if (isWaterloggedBlock(state)) {
                FFDStoredFluidStates.schedule(world, pos, state.getBlock(), WATER_TICK_RATE);
            }
            return;
        }
        IBlockState state = world.getBlockState(pos);
        if (isWaterloggedBlock(state)) {
            Block currentBlock = state.getBlock();
            Fluid fluid = WaterloggedBlockApi.getContainedFluid(world, pos, state);
            FFDStoredFluidStates.schedule(world, pos, currentBlock,
                    WaterloggedBlockApi.fluidTickRate(world, fluid));
            world.notifyNeighborsOfStateChange(pos, currentBlock, false);
        }
    }

    public static void onNeighborChanged(World world, BlockPos pos, Block block) {
        if (world.isRemote) {
            return;
        }
        IBlockState state = world.getBlockState(pos);
        Fluid fluid;
        if (WaterloggedBlockApi.isWaterlogged(world, pos, state)) {
            fluid = WaterloggedBlockApi.getContainedFluid(world, pos, state);
        } else {
            if (waterSourceAtDryHost(world, pos, state) == null) return;
            IBlockState current = world.getBlockState(pos);
            fluid = WaterloggedBlockApi.isWaterlogged(world, pos, current)
                ? WaterloggedBlockApi.getContainedFluid(world, pos, current) : FluidRegistry.WATER;
        }
        FFDStoredFluidStates.schedule(world, pos, state.getBlock(), WaterloggedBlockApi.fluidTickRate(world, fluid));
    }

    public static void updateTick(World world, BlockPos pos, IBlockState state) {
        if (world.isRemote || !world.isAreaLoaded(pos, 4)) {
            return;
        }
        if (!WaterloggedBlockApi.isWaterlogged(world, pos)) {
            if (!tryFormWaterSourceAtDryHost(world, pos, state)) {
                return;
            }
            state = world.getBlockState(pos);
        }

        Fluid contained = WaterloggedBlockApi.getContainedFluid(world, pos);
        if (!updateImportedFlow(world, pos, state, contained)) return;
        tryMixContainedFluidNeighbors(world, pos, state, contained);
        flowContainedFluid(world, pos, contained);
    }

    public static boolean updateImportedFlow(World world, BlockPos pos, IBlockState host, Fluid fluid) {
        IBlockState stored = FFDStoredFluidStates.get(world, pos);
        if (stored == null || fluid == null || fluidLevel(stored) == 0) return true;
        int current = fluidLevel(stored);
        boolean forge = stored.getBlock() instanceof BlockFluidBase;
        int quanta = forge ? fluidQuanta(fluid) : 8;
        int minimum = Integer.MAX_VALUE;
        int sources = 0;
        for (EnumFacing side : EnumFacing.Plane.HORIZONTAL) {
            BlockPos neighbor = pos.offset(side);
            if (!containsFluid(world, neighbor, fluid)
                    || !canPassThrough(world, neighbor, pos, side.getOpposite())) continue;
            int level = fluidLevel(WaterloggedBlockApi.getFluidState(world, neighbor));
            if (level == 0) sources++;
            if (!forge && level >= 8) level = 0;
            minimum = Math.min(minimum, level);
        }
        int next = minimum == Integer.MAX_VALUE ? -1 : minimum + horizontalFlowLevel(world, fluid);
        if (next >= quanta) next = -1;
        EnumFacing vertical = fluid.isLighterThanAir() ? EnumFacing.UP : EnumFacing.DOWN;
        BlockPos feeder = pos.offset(vertical.getOpposite());
        if (containsFluid(world, feeder, fluid)
                && canPassThrough(world, feeder, pos, vertical)) {
            int level = fluidLevel(WaterloggedBlockApi.getFluidState(world, feeder));
            next = forge ? 1 : level >= 8 ? level : level + 8;
        }
        BlockPos floor = pos.offset(vertical);
        if (sources >= 2 && (world.getBlockState(floor).getMaterial().isSolid()
                || WaterloggedBlockApi.getSourceFluid(world, floor) == fluid)
                && ForgeEventFactory.canCreateFluidSource(world, pos, stored, fluid == FluidRegistry.WATER))
            next = 0;
        if (next == current) return true;
        if (next < 0) {
            WaterloggedBlockApi.recordContainedFluid(world, pos, null);
            IBlockState dry = withWaterlogged(host, false);
            if (dry != null && dry != host) world.setBlockState(pos, dry, 3);
            world.notifyNeighborsOfStateChange(pos, host.getBlock(), false);
            return false;
        }
        FFDStoredFluidStates.set(world, pos, flowState(fluid, next));
        int delay = WaterloggedBlockApi.fluidTickRate(world, fluid);
        if (fluid == FluidRegistry.LAVA && next < 8
            && next > current && world.rand.nextInt(4) != 0) delay *= 4;
        FFDStoredFluidStates.schedule(world, pos, host.getBlock(), delay);
        world.notifyNeighborsOfStateChange(pos, host.getBlock(), false);
        return true;
    }

    public static boolean tryMixContainedFluidNeighbors(World world, BlockPos sourcePos,
            IBlockState sourceState, Fluid source) {
        if (source == null || !WaterloggedBlockApi.isWaterlogged(world, sourcePos)) {
            return false;
        }
        return tryMixFluidNeighbors(world, sourcePos, sourceState, source);
    }

    public static boolean tryMixFluidNeighbors(World world, BlockPos sourcePos,
            IBlockState sourceState) {
        if (world == null || sourcePos == null || sourceState == null || world.isRemote) {
            return false;
        }
        Fluid source = WaterloggedBlockApi.getFluidForBlock(sourceState.getBlock());
        if (source == null) {
            return false;
        }
        return tryMixFluidNeighbors(world, sourcePos, sourceState, source);
    }

    public static boolean tryMixFluidNeighbors(World world, BlockPos sourcePos,
            IBlockState sourceState, Fluid source) {
        boolean mixed = false;
        for (EnumFacing side : EnumFacing.VALUES) {
            BlockPos targetPos = sourcePos.offset(side);
            if (!world.isBlockLoaded(targetPos)) {
                continue;
            }
            IBlockState targetState = world.getBlockState(targetPos);
            Fluid target = WaterloggedBlockApi.getContainedFluid(world, targetPos, targetState);
            boolean waterloggedVanillaMix = isVanillaMix(source, target)
                    && (WaterloggedBlockApi.isWaterlogged(world, sourcePos)
                || WaterloggedBlockApi.isWaterlogged(world, targetPos, targetState));
            if (target == null || target == source
                    || isFreeLavaOverWater(side, source, target)
                    || !waterloggedVanillaMix && !canFluidsMeet(world, sourcePos, sourceState,
                            targetPos, targetState, side)) {
                continue;
            }
            mixed |= mixFluids(world, sourcePos, targetPos, side, sourceState,
                    targetState, source, target);
        }
        return mixed;
    }

    public static boolean isFreeLavaOverWater(EnumFacing side, Fluid source, Fluid target) {
        return (side == EnumFacing.DOWN && source == FluidRegistry.LAVA
                && target == FluidRegistry.WATER)
                || (side == EnumFacing.UP && source == FluidRegistry.WATER
                        && target == FluidRegistry.LAVA);
    }

    public static void flowContainedFluid(World world, BlockPos pos, Fluid fluid) {
        if (fluid == null || fluid.getBlock() == null) {
            return;
        }
        EnumFacing vertical = fluid.isLighterThanAir() ? EnumFacing.UP : EnumFacing.DOWN;
        BlockPos verticalPos = pos.offset(vertical);
        int current = fluidLevel(WaterloggedBlockApi.getFluidState(world, pos));
        boolean forge = fluid.getBlock() instanceof BlockFluidBase;
        int verticalLevel = forge ? 1 : current >= 8 ? current : current + 8;
        if (canFlowInto(world, verticalPos, fluid)
                && canPassThrough(world, pos, verticalPos, vertical)) {
            if (placeFlow(world, pos, verticalPos, vertical, verticalLevel, fluid)) {
                return;
            }
        }
        int horizontalLevel = (forge || current < 8 ? current : 0) + horizontalFlowLevel(world, fluid);
        if (horizontalLevel >= (forge ? fluidQuanta(fluid) : 8)) return;
        int slopeDistance = slopeDistance(world, fluid);
        for (EnumFacing direction : getPossibleFlowDirections(world, pos, vertical, fluid,
                slopeDistance)) {
            placeFlow(world, pos, pos.offset(direction), direction, horizontalLevel, fluid);
        }
    }

    public static IBlockState withWaterlogged(IBlockState state, boolean waterlogged) {
        if (state == null) {
            return null;
        }
        Block block = state.getBlock();
        if (block instanceof IWaterloggableBlock) {
            return ((IWaterloggableBlock) block).setWaterloggedState(state, waterlogged);
        }
        if (!FFDConfig.isWaterloggingEnabled()) {
            return null;
        }
        if (WaterloggedBlockApi.hasUniversalWaterloggedProperty(state)) {
            return state.withProperty(WaterloggedBlockApi.UNIVERSAL_WATERLOGGED, waterlogged);
        }
        WaterloggedBlockApi.Adapter[] adapters = adapterSnapshot;
        if (adapters.length == 0) {
            return null;
        }
        AdapterCallbackGuard guard = ADAPTER_CALLBACK.get();
        if (guard.active) {
            return null;
        }
        guard.active = true;
        try {
            for (WaterloggedBlockApi.Adapter adapter : adapters) {
                if (adapter.matches(state)) {
                    return adapter.withWaterlogged(state, waterlogged);
                }
            }
        } finally {
            guard.active = false;
        }
        return null;
    }

    public static boolean adapterIsWaterlogged(IBlockState state) {
        WaterloggedBlockApi.Adapter[] adapters = adapterSnapshot;
        if (adapters.length == 0) {
            return false;
        }
        AdapterCallbackGuard guard = ADAPTER_CALLBACK.get();
        if (guard.active) {
            return false;
        }
        guard.active = true;
        try {
            for (WaterloggedBlockApi.Adapter adapter : adapters) {
                if (adapter.matches(state)) {
                    return adapter.isWaterlogged(state);
                }
            }
        } finally {
            guard.active = false;
        }
        return false;
    }

    public static Set<EnumFacing> getPossibleFlowDirections(World world, BlockPos pos,
            EnumFacing vertical, Fluid fluid, int maximumDistance) {
        int shortestSlope = Integer.MAX_VALUE;
        Set<EnumFacing> directions = EnumSet.noneOf(EnumFacing.class);
        for (EnumFacing direction : EnumFacing.Plane.HORIZONTAL) {
            BlockPos target = pos.offset(direction);
            if (!canUseSlopeCell(world, target, fluid, false)
                    || !canPassThrough(world, pos, target, direction)) {
                continue;
            }
            BlockPos verticalTarget = target.offset(vertical);
            int slope = !canUseSlopeCell(world, verticalTarget, fluid, true)
                    || !canPassThrough(world, target, verticalTarget, vertical)
                    ? getSlopeDistance(world, target, 1, direction.getOpposite(), vertical,
                            fluid, maximumDistance) : 0;
            if (slope < shortestSlope) {
                directions.clear();
                shortestSlope = slope;
            }
            if (slope == shortestSlope) {
                directions.add(direction);
            }
        }
        return directions;
    }

    public static int getSlopeDistance(World world, BlockPos pos, int distance,
            EnumFacing excludedDirection, EnumFacing vertical, Fluid fluid,
            int maximumDistance) {
        int shortest = 1000;
        for (EnumFacing direction : EnumFacing.Plane.HORIZONTAL) {
            if (direction == excludedDirection) {
                continue;
            }
            BlockPos target = pos.offset(direction);
            if (!canUseSlopeCell(world, target, fluid, false)
                    || !canPassThrough(world, pos, target, direction)) {
                continue;
            }
            BlockPos verticalTarget = target.offset(vertical);
            if (canUseSlopeCell(world, verticalTarget, fluid, true)
                    && canPassThrough(world, target, verticalTarget, vertical)) {
                return distance;
            }
            if (distance < maximumDistance) {
                shortest = Math.min(shortest,
                        getSlopeDistance(world, target, distance + 1,
                                direction.getOpposite(), vertical, fluid, maximumDistance));
            }
        }
        return shortest;
    }

    private static boolean canUseSlopeCell(World world, BlockPos pos, Fluid fluid,
            boolean verticalExit) {
        IBlockState state = world.getBlockState(pos);
        if (fluid != null && WaterloggedBlockApi.getFluidForBlock(state.getBlock()) == fluid
            && !WaterloggedBlockApi.isWaterlogged(world, pos, state)) {
            return verticalExit || fluidLevel(state) != 0;
        }
        return canFlowInto(world, pos, fluid, state);
    }

    public static boolean canFlowInto(World world, BlockPos pos, Fluid fluid) {
        return canFlowInto(world, pos, fluid, world.getBlockState(pos));
    }

    private static boolean canFlowInto(World world, BlockPos pos, Fluid fluid, IBlockState state) {
        Fluid contained = WaterloggedBlockApi.getContainedFluid(world, pos, state);
        if (contained == fluid) {
            return false;
        }
        if (isVanillaMix(fluid, contained)) {
            return true;
        }
        IBlockState wetState = withWaterlogged(state, true);
        if (wetState != null || FFDConfig.isAdditionalWaterloggingBlock(world, state.getBlock())
            || WaterloggedBlockApi.isWaterlogged(world, pos, state)) {
            return false;
        }
        Block fluidBlock = fluid == null ? null : fluid.getBlock();
        if (fluidBlock instanceof BlockFluidBase) {
            return ((BlockFluidBase) fluidBlock).canDisplace(world, pos);
        }
        Material material = state.getMaterial();
        Material sourceMaterial = WaterloggedBlockApi.sourceState(fluid).getMaterial();
        return material != sourceMaterial && material != Material.LAVA
                && !isFlowBlocked(world, pos);
    }

    public static boolean isFlowBlocked(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        Material material = state.getMaterial();
        if (block instanceof BlockDoor || block instanceof BlockSign
                || block == Blocks.LADDER || block == Blocks.REEDS) {
            return true;
        }
        return material == Material.PORTAL || material == Material.STRUCTURE_VOID
                || material.blocksMovement();
    }

    public static boolean placeFlow(World world, BlockPos sourcePos, BlockPos pos,
            EnumFacing direction, int level, Fluid fluid) {
        IBlockState oldState = world.getBlockState(pos);
        if (fluid == FluidRegistry.WATER && !WaterloggedBlockApi.isWaterlogged(world, pos, oldState)
                && tryFormWaterSourceAtDryHost(world, pos, oldState)) {
            return true;
        }
        Fluid existingFluid = WaterloggedBlockApi.getContainedFluid(world, pos);
        if (existingFluid == fluid) {
            return false;
        }
        if (mixFluids(world, sourcePos, pos, direction, flowState(fluid, level),
                oldState, fluid, existingFluid)) {
            return true;
        }
        if (WaterloggedBlockApi.isWaterlogged(world, pos)) {
            return false;
        }
        if (!canFlowInto(world, pos, fluid)) {
            return false;
        }
        Block fluidBlock = fluid.getBlock();
        if (fluidBlock instanceof BlockFluidBase
                && !((BlockFluidBase) fluidBlock).displaceIfPossible(world, pos)) {
            return false;
        }
        if (!(fluidBlock instanceof BlockFluidBase)
                && oldState.getMaterial() != Material.AIR
                && oldState.getBlock() != Blocks.SNOW_LAYER) {
            oldState.getBlock().dropBlockAsItem(world, pos, oldState, 0);
        }
        IBlockState flowState = flowState(fluid, level);
        if (flowState.getBlock() != Blocks.AIR) {
            IBlockState placedState = ForgeEventFactory.fireFluidPlaceBlockEvent(world, pos,
                    sourcePos, flowState);
            if (isWaterloggedBlock(oldState)) {
                WaterloggedBlockApi.recordContainedFluid(world, pos, null);
            }
            if (world.setBlockState(pos, placedState, 3)) {
                Fluid placedFluid = WaterloggedBlockApi.getFluidForBlock(placedState.getBlock());
                if (placedFluid != null) {
                    FFDStoredFluidStates.schedule(world, pos, placedState.getBlock(),
                            WaterloggedBlockApi.fluidTickRate(world, placedFluid));
                }
                return true;
            }
        }
        return false;
    }

    public static boolean canFluidsMeet(World world, BlockPos sourcePos,
            IBlockState sourceState, BlockPos targetPos, IBlockState targetState,
            EnumFacing direction) {
        return canPassThrough(world, sourcePos, targetPos, direction)
                || sourceState.getBlock() instanceof BlockLeaves && isWaterloggedBlock(sourceState)
                || targetState.getBlock() instanceof BlockLeaves && isWaterloggedBlock(targetState);
    }

    public static boolean mixFluids(World world, BlockPos sourcePos, BlockPos pos,
            EnumFacing direction, IBlockState sourceState, IBlockState targetState,
            Fluid source, Fluid target) {
        if (source == null || target == null || source == target) {
            return false;
        }
        IBlockState result = getMixResult(world, pos, sourcePos, direction,
                sourceState, targetState, source, target);
        if (result == null) {
            return false;
        }
        BlockPos resultPos = WaterloggedBlockApi.isWaterlogged(world, pos) ? sourcePos : pos;
        if (WaterloggedBlockApi.isWaterlogged(world, resultPos)) {
            return false;
        }
        BlockPos otherPos = resultPos.equals(pos) ? sourcePos : pos;
        result = ForgeEventFactory.fireFluidPlaceBlockEvent(world, resultPos, otherPos, result);
        if (!world.setBlockState(resultPos, result, 3)) {
            return false;
        }
        WaterloggedBlockApi.recordContainedFluid(world, resultPos, null);
        if (isVanillaMix(source, target)) {
            playMixEffects(world, resultPos);
        }
        return true;
    }

    public static IBlockState getMixResult(World world, BlockPos targetPos, BlockPos sourcePos,
            EnumFacing side, IBlockState sourceState, IBlockState targetState,
            Fluid source, Fluid target) {
        IBlockState result = vanillaMixResult(world, targetPos, sourcePos, side,
                sourceState, targetState, source, target);
        if (result != null) {
            return result;
        }
        for (WaterloggedBlockApi.FluidMixRule rule : fluidMixSnapshot) {
            if (rule.matches(source, target)) {
                result = rule.getResult(world, targetPos, sourcePos, side,
                        sourceState, targetState);
                if (result != null) {
                    return result;
                }
            }
        }
        return null;
    }

    public static IBlockState vanillaMixResult(World world, BlockPos targetPos,
            BlockPos sourcePos, EnumFacing side, IBlockState sourceState,
            IBlockState targetState, Fluid source, Fluid target) {
        if (!isVanillaMix(source, target)) {
            return null;
        }
        if (isFlowingFluidState(sourceState) && isFlowingFluidState(targetState)) {
            return Blocks.STONE.getDefaultState();
        }
        Material sourceMaterial = WaterloggedBlockApi.sourceState(source).getMaterial();
        if (sourceMaterial == Material.LAVA) {
            int sourceLevel = fluidLevel(sourceState);
            if (isWaterloggedBlock(targetState)) {
                return sourceLevel == 0 ? Blocks.OBSIDIAN.getDefaultState()
                        : Blocks.STONE.getDefaultState();
            }
            return side == EnumFacing.DOWN ? Blocks.STONE.getDefaultState()
                    : sourceLevel == 0 ? Blocks.OBSIDIAN.getDefaultState()
                            : Blocks.COBBLESTONE.getDefaultState();
        }
        int targetLevel = fluidLevel(targetState);
        if (targetLevel > 4) {
            return null;
        }
        return targetLevel == 0 ? Blocks.OBSIDIAN.getDefaultState()
                : Blocks.COBBLESTONE.getDefaultState();
    }

    public static boolean isFlowingFluidState(IBlockState state) {
        return isWaterloggedBlock(state) || fluidLevel(state) > 0;
    }

    public static boolean isVanillaMix(Fluid first, Fluid second) {
        if (first == null || second == null || first == second) {
            return false;
        }
        Material firstMaterial = WaterloggedBlockApi.sourceState(first).getMaterial();
        Material secondMaterial = WaterloggedBlockApi.sourceState(second).getMaterial();
        return firstMaterial == Material.WATER && secondMaterial == Material.LAVA
                || firstMaterial == Material.LAVA && secondMaterial == Material.WATER;
    }

    public static void playMixEffects(World world, BlockPos pos) {
        world.playSound(null, pos, SoundEvents.BLOCK_LAVA_EXTINGUISH, SoundCategory.BLOCKS,
                0.5F, 2.6F + (world.rand.nextFloat() - world.rand.nextFloat()) * 0.8F);
        for (int index = 0; index < 8; index++) {
            world.spawnParticle(EnumParticleTypes.SMOKE_LARGE,
                    pos.getX() + world.rand.nextDouble(), pos.getY() + 1.2D,
                    pos.getZ() + world.rand.nextDouble(), 0.0D, 0.0D, 0.0D);
        }
    }

    public static int horizontalFlowLevel(World world, Fluid fluid) {
        if (fluid.getBlock() instanceof BlockFluidBase) {
            return 1;
        }
        Material material = WaterloggedBlockApi.sourceState(fluid).getMaterial();
        return material == Material.LAVA && !world.provider.doesWaterVaporize() ? 2 : 1;
    }

    public static int slopeDistance(World world, Fluid fluid) {
        Material material = WaterloggedBlockApi.sourceState(fluid).getMaterial();
        if (!(fluid.getBlock() instanceof BlockFluidBase)) {
            return material == Material.LAVA && !world.provider.doesWaterVaporize() ? 2 : 4;
        }
        return Math.max(1, fluidQuanta(fluid) / 2);
    }

    public static int fluidQuanta(Fluid fluid) {
        Block block = fluid == null ? null : fluid.getBlock();
        return block instanceof BlockFluidBase ? Math.max(1, ((BlockFluidBase) block).quantaPerBlock) : 8;
    }

    public static IBlockState flowState(Fluid fluid, int level) {
        if (fluid == null || fluid.getBlock() == null) {
            return Blocks.AIR.getDefaultState();
        }
        IBlockState state;
        if (fluid == FluidRegistry.WATER) {
            state = Blocks.FLOWING_WATER.getDefaultState();
        } else if (fluid == FluidRegistry.LAVA) {
            state = Blocks.FLOWING_LAVA.getDefaultState();
        } else {
            state = fluid.getBlock().getDefaultState();
        }
        if (state.getPropertyKeys().contains(BlockLiquid.LEVEL)) {
            return state.withProperty(BlockLiquid.LEVEL, Math.max(0, Math.min(15, level)));
        }
        if (state.getPropertyKeys().contains(BlockFluidBase.LEVEL)) {
            return state.withProperty(BlockFluidBase.LEVEL, Math.max(0, Math.min(15, level)));
        }
        return state;
    }

    public static boolean tryFormWaterSource(World world, BlockPos pos, IBlockState state) {
        return !WaterloggedBlockApi.isWaterlogged(world, pos) && tryFormWaterSourceAtDryHost(world, pos, state);
    }

    public static boolean tryFormWaterSourceAtDryHost(World world, BlockPos pos, IBlockState state) {
        IBlockState wet = waterSourceAtDryHost(world, pos, state);
        if (wet != null && world.setBlockState(pos, wet, 3)) {
            FFDStoredFluidStates.schedule(world, pos, wet.getBlock(), WATER_TICK_RATE);
            return true;
        }
        return false;
    }

    public static boolean canFormWaterSource(World world, BlockPos pos, IBlockState state) {
        return !WaterloggedBlockApi.isWaterlogged(world, pos) && waterSourceAtDryHost(world, pos, state) != null;
    }

    @Nullable
    private static IBlockState waterSourceAtDryHost(World world, BlockPos pos, IBlockState state) {
        IBlockState wet = withWaterlogged(state, true);
        if (wet == null || !world.isAreaLoaded(pos, 1, false)) {
            return null;
        }
        IBlockState below = world.getBlockState(pos.down());
        if (!below.getMaterial().isSolid() && !isSourceWater(below)) {
            return null;
        }
        int sources = 0;
        for (EnumFacing side : EnumFacing.Plane.HORIZONTAL) {
            BlockPos neighbor = pos.offset(side);
            if (isSourceWater(world, neighbor) && canPassThrough(world, pos, neighbor, side)
                    && ++sources >= 2) {
                return ForgeEventFactory.canCreateFluidSource(world, pos, state, true) ? wet : null;
            }
        }
        return null;
    }

    public static boolean canPassThrough(World world, BlockPos source, BlockPos target,
            EnumFacing direction) {
        ObjectArrayList<double[]> rectangles = new ObjectArrayList<>();
        collectFaceRectangles(world, source, direction, rectangles);
        collectFaceRectangles(world, target, direction.getOpposite(), rectangles);
        if (rectangles.isEmpty()) {
            return true;
        }
        DoubleAVLTreeSet x = new DoubleAVLTreeSet();
        DoubleAVLTreeSet y = new DoubleAVLTreeSet();
        x.add(0.0D);
        x.add(1.0D);
        y.add(0.0D);
        y.add(1.0D);
        Object[] faces = rectangles.elements();
        int faceCount = rectangles.size();
        for (int face = 0; face < faceCount; face++) {
            double[] rectangle = (double[]) faces[face];
            x.add(rectangle[0]);
            x.add(rectangle[2]);
            y.add(rectangle[1]);
            y.add(rectangle[3]);
        }
        double[] xs = x.toDoubleArray();
        double[] ys = y.toDoubleArray();
        for (int i = 1; i < xs.length; i++) {
            for (int j = 1; j < ys.length; j++) {
                double cx = (xs[i - 1] + xs[i]) * 0.5D;
                double cy = (ys[j - 1] + ys[j]) * 0.5D;
                boolean covered = false;
                for (int face = 0; face < faceCount; face++) {
                    double[] rectangle = (double[]) faces[face];
                    if (cx > rectangle[0] && cx < rectangle[2]
                            && cy > rectangle[1] && cy < rectangle[3]) {
                        covered = true;
                        break;
                    }
                }
                if (!covered) {
                    return true;
                }
            }
        }
        return false;
    }

    public static void collectFaceRectangles(World world, BlockPos pos, EnumFacing side,
            List<double[]> rectangles) {
        IBlockState state = world.getBlockState(pos);
        ObjectArrayList<AxisAlignedBB> boxes = new ObjectArrayList<>();
        state.addCollisionBoxToList(world, pos, new AxisAlignedBB(pos).grow(0.001D),
                boxes, null, false);
        Object[] boxArray = boxes.elements();
        int boxCount = boxes.size();
        for (int boxIndex = 0; boxIndex < boxCount; boxIndex++) {
            AxisAlignedBB box = (AxisAlignedBB) boxArray[boxIndex];
            double[] min = {box.minX - pos.getX(), box.minY - pos.getY(), box.minZ - pos.getZ()};
            double[] max = {box.maxX - pos.getX(), box.maxY - pos.getY(), box.maxZ - pos.getZ()};
            int axis = side.getAxis() == EnumFacing.Axis.X ? 0
                    : side.getAxis() == EnumFacing.Axis.Y ? 1 : 2;
            boolean touches = side.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE
                    ? max[axis] >= 1.0D && min[axis] < 1.0D
                    : min[axis] <= 0.0D && max[axis] > 0.0D;
            if (!touches) {
                continue;
            }
            int a = axis == 0 ? 1 : 0;
            int b = axis == 2 ? 1 : 2;
            double x0 = Math.max(0.0D, min[a]);
            double y0 = Math.max(0.0D, min[b]);
            double x1 = Math.min(1.0D, max[a]);
            double y1 = Math.min(1.0D, max[b]);
            if (x0 < x1 && y0 < y1) {
                rectangles.add(new double[] {x0, y0, x1, y1});
            }
        }
    }

    private static final class BooleanProperty implements IUnlistedProperty<Boolean> {
        private final String name;

        private BooleanProperty(String name) {
            this.name = name;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public boolean isValid(Boolean value) {
            return value != null;
        }

        @Override
        public Class<Boolean> getType() {
            return Boolean.class;
        }

        @Override
        public String valueToString(Boolean value) {
            return String.valueOf(value);
        }
    }

    private static final class FloatProperty implements IUnlistedProperty<Float> {
        private final String name;
        private final float minimum;
        private final float maximum;

        private FloatProperty(String name) {
            this(name, 0.0F, 1.0F);
        }

        private FloatProperty(String name, float minimum, float maximum) {
            this.name = name;
            this.minimum = minimum;
            this.maximum = maximum;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public boolean isValid(Float value) {
            return value != null && !value.isNaN() && !value.isInfinite()
                    && value >= minimum && value <= maximum;
        }

        @Override
        public Class<Float> getType() {
            return Float.class;
        }

        @Override
        public String valueToString(Float value) {
            return String.valueOf(value);
        }
    }

    private static final class StringProperty implements IUnlistedProperty<String> {
        private final String name;

        private StringProperty(String name) {
            this.name = name;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public boolean isValid(String value) {
            return value != null;
        }

        @Override
        public Class<String> getType() {
            return String.class;
        }

        @Override
        public String valueToString(String value) {
            return value;
        }
    }

    private static final class AdapterCallbackGuard {
        boolean active;
    }

    private static final class WorldgenDepth {
        int value;
    }

    public static final class WorldgenScope implements AutoCloseable {
        private boolean closed;

        private WorldgenScope() {
        }

        @Override
        public void close() {
            if (closed) {
                return;
            }
            closed = true;
            WorldgenDepth depth = WORLDGEN_DEPTH.get();
            if (depth.value > 0) depth.value--;
        }
    }
}
