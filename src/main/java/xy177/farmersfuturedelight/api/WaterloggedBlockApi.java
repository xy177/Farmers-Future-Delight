package xy177.farmersfuturedelight.api;

import com.google.common.collect.ImmutableMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.Reference2ByteOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ReferenceOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBarrier;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockEnderChest;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockPane;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.BlockSign;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockWall;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.property.ExtendedBlockState;
import net.minecraftforge.common.property.IUnlistedProperty;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.registries.IForgeRegistry;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.FFDMapIterators;
import xy177.farmersfuturedelight.common.block.BlockCopperGolemStatue;
import xy177.farmersfuturedelight.common.block.BlockLight;
import xy177.farmersfuturedelight.common.block.BlockPointedDripstone;
import xy177.farmersfuturedelight.common.block.BlockWaterloggedStateCarrier;
import xy177.farmersfuturedelight.common.block.ModernChestPlacement;
import xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid;
import xy177.farmersfuturedelight.common.fluid.FFDFluidloggedData;
import xy177.farmersfuturedelight.common.fluid.FFDStoredFluidStates;

import java.util.Arrays;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class WaterloggedBlockApi {
    public static final PropertyBool UNIVERSAL_WATERLOGGED =
            new UniversalWaterloggedProperty();
    private static final Set<Block> RENDERED_BLOCKS = new ReferenceOpenHashSet<>();
    private static final Set<Block> WATER_COLOR_BLOCKS = new ReferenceOpenHashSet<>();
    private static final Set<ResourceLocation> RENDERED_MODELS =
        new ObjectLinkedOpenHashSet<>();
    private static final Map<Block, Block> STATE_CARRIERS = new Reference2ReferenceOpenHashMap<>();
    private static final ThreadLocal<Reference2ByteOpenHashMap<IBlockState>> UNIVERSAL_PROPERTIES =
            ThreadLocal.withInitial(Reference2ByteOpenHashMap::new);
    private static final Reference2IntOpenHashMap<IBlockState> STATE_ALIAS_IDS =
        new Reference2IntOpenHashMap<>();
    private static final Int2ObjectLinkedOpenHashMap<IBlockState> STATES_BY_ALIAS_ID =
        new Int2ObjectLinkedOpenHashMap<>();

    private WaterloggedBlockApi() {
    }

    public interface Adapter {
        boolean matches(IBlockState state);

        boolean isWaterlogged(IBlockState state);

        IBlockState withWaterlogged(IBlockState state, boolean waterlogged);
    }

    public interface FluidMixRule {
        boolean matches(Fluid source, Fluid target);

        IBlockState getResult(World world, BlockPos targetPos, BlockPos sourcePos,
                               EnumFacing side, IBlockState sourceState, IBlockState targetState);
    }

    public static void registerAdapter(Adapter adapter) {
        WaterloggedPlantFluid.registerAdapter(adapter);
    }

    public static void unregisterAdapter(Adapter adapter) {
        WaterloggedPlantFluid.unregisterAdapter(adapter);
    }

    public static void registerFluidMixRule(FluidMixRule rule) {
        WaterloggedPlantFluid.registerFluidMixRule(rule);
    }

    public static void unregisterFluidMixRule(FluidMixRule rule) {
        WaterloggedPlantFluid.unregisterFluidMixRule(rule);
    }

    public static synchronized void registerRenderedBlock(Block block) {
        if (block != null && (block instanceof IWaterloggableBlock
                || FFDConfig.isWaterloggingEnabled())) {
            RENDERED_BLOCKS.add(block);
        }
    }

    public static synchronized void unregisterRenderedBlock(Block block) {
        RENDERED_BLOCKS.remove(block);
    }

    public static synchronized void registerWaterColorBlock(Block block) {
        if (block != null && (block instanceof IWaterloggableBlock
                || FFDConfig.isWaterloggingEnabled())) {
            WATER_COLOR_BLOCKS.add(block);
        }
    }

    public static synchronized void unregisterWaterColorBlock(Block block) {
        WATER_COLOR_BLOCKS.remove(block);
    }

    public static synchronized void registerRenderedModel(ResourceLocation model) {
        if (model != null) {
            RENDERED_MODELS.add(model);
        }
    }

    public static synchronized void unregisterRenderedModel(ResourceLocation model) {
        RENDERED_MODELS.remove(model);
    }

    public static synchronized List<Block> renderedBlocks() {
        return new ObjectArrayList<>(RENDERED_BLOCKS);
    }

    public static synchronized List<Block> waterColorBlocks() {
        return new ObjectArrayList<>(WATER_COLOR_BLOCKS);
    }

    public static synchronized Set<ResourceLocation> renderedModelNames() {
        Set<ResourceLocation> names = new ObjectOpenHashSet<>(RENDERED_MODELS);
        for (Block block : RENDERED_BLOCKS) {
            ResourceLocation name = block.getRegistryName();
            if (name != null) {
                names.add(new ResourceLocation(name.getResourceDomain(), name.getResourcePath()));
            }
        }
        return names;
    }

    public static synchronized boolean isRenderedModel(ResourceLocation model) {
        if (model == null) {
            return false;
        }
        if (RENDERED_MODELS.contains(new ResourceLocation(
                model.getResourceDomain(), model.getResourcePath()))) {
            return true;
        }
        for (Block block : RENDERED_BLOCKS) {
            ResourceLocation registryName = block.getRegistryName();
            if (registryName != null
                    && registryName.getResourceDomain().equals(model.getResourceDomain())
                    && registryName.getResourcePath().equals(model.getResourcePath())) {
                return true;
            }
        }
        return false;
    }

    public static boolean isWaterlogged(IBlockState state) {
        return WaterloggedPlantFluid.isWaterloggedBlock(state);
    }

    public static boolean hasUniversalWaterloggedProperty(IBlockState state) {
        if (state == null) return false;
        if (state.getClass() != BlockStateContainer.StateImplementation.class) return containsUniversalProperty(state);
        Reference2ByteOpenHashMap<IBlockState> properties = UNIVERSAL_PROPERTIES.get();
        byte cached = properties.getByte(state);
        if (cached != 0) return cached > 0;
        boolean present = containsUniversalProperty(state);
        if (properties.size() >= 4096) properties.clear();
        properties.put(state, (byte) (present ? 1 : -1));
        return present;
    }

    private static boolean containsUniversalProperty(IBlockState state) {
        ImmutableMap<IProperty<?>, Comparable<?>> properties = state.getProperties();
        if (usesStandardListedProperties(state)) {
            return containsUniversalWaterloggedProperty(properties);
        }
        if (!properties.containsKey(UNIVERSAL_WATERLOGGED)) {
            return false;
        }
        for (IProperty<?> property : state.getPropertyKeys()) {
            if (property == UNIVERSAL_WATERLOGGED) {
                return true;
            }
        }
        return false;
    }

    public static boolean usesZeroDefaultMetadata(IBlockState state) {
        if (usesStandardListedProperties(state)) {
            ImmutableMap<IProperty<?>, Comparable<?>> properties = state.getProperties();
            int size = properties.size();
            // Block's default encoder already returns zero for an empty listed property map.
            return size == 0 || size == 1 && properties.keySet().asList().get(0) == UNIVERSAL_WATERLOGGED;
        }
        // Keep the original getPropertyKeys calls for wrappers whose views may differ.
        return state.getPropertyKeys().size() == 1 && hasUniversalWaterloggedProperty(state);
    }

    public static boolean hasListedProperty(IBlockState state, IProperty<?> property) {
        return usesStandardListedProperties(state) ? state.getProperties().containsKey(property)
            : state.getPropertyKeys().contains(property);
    }

    private static boolean usesStandardListedProperties(IBlockState state) {
        // StateImplementation provides both views from the same immutable map. Custom states may override either view.
        Class<?> type = state.getClass();
        return type == BlockStateContainer.StateImplementation.class
            || type == ExtendedBlockState.ExtendedStateImplementation.class;
    }

    private static boolean containsUniversalWaterloggedProperty(
        ImmutableMap<IProperty<?>, Comparable<?>> properties) {
        if (!properties.containsKey(UNIVERSAL_WATERLOGGED)) {
            return false;
        }
        // Equal PropertyBool keys are not necessarily the universal property instance.
        List<IProperty<?>> keys = properties.keySet().asList();
        for (int i = 0; i < keys.size(); i++) {
            if (keys.get(i) == UNIVERSAL_WATERLOGGED) {
                return true;
            }
        }
        return false;
    }

    public static IProperty<?>[] appendUniversalWaterloggedProperty(
            Block block, IProperty<?>[] properties) {
        if (!FFDConfig.isWaterloggingEnabled()
                || !supportsUniversalWaterlogging(block) || properties == null) {
            return properties;
        }
        for (IProperty<?> property : properties) {
            if ("waterlogged".equals(property.getName())) {
                return properties;
            }
        }
        IProperty<?>[] expanded = Arrays.copyOf(properties, properties.length + 1);
        expanded[properties.length] = UNIVERSAL_WATERLOGGED;
        return expanded;
    }

    public static synchronized void prepareUniversalStateCarriers(
            IForgeRegistry<Block> registry) {
        ObjectArrayList<Block> sources = new ObjectArrayList<>();
        boolean waterlogging = FFDConfig.isWaterloggingEnabled();
        for (Block block : registry.getValuesCollection()) {
            if (ModernChestPlacement.manages(block) || waterlogging
                    && hasUniversalWaterloggedProperty(block.getDefaultState()) && requiresStateCarrier(block)) {
                sources.add(block);
            }
        }
        Object[] sourceArray = sources.elements();
        int sourceCount = sources.size();
        for (int sourceIndex = 0; sourceIndex < sourceCount; sourceIndex++) {
            Block source = (Block) sourceArray[sourceIndex];
            if (STATE_CARRIERS.containsKey(source) || source.getRegistryName() == null) {
                continue;
            }
            ResourceLocation sourceName = source.getRegistryName();
            Block carrier = new BlockWaterloggedStateCarrier();
            carrier.setRegistryName(FarmerFutureDelight.MODID,
                    "waterlogged_state/" + sourceName.getResourceDomain() + "/"
                            + sourceName.getResourcePath());
            registry.register(carrier);
            STATE_CARRIERS.put(source, carrier);
        }
    }

    public static synchronized void initializeUniversalStateMappings() {
        STATE_ALIAS_IDS.clear();
        STATES_BY_ALIAS_ID.clear();
        boolean waterlogging = FFDConfig.isWaterloggingEnabled();
        for (Block source : ForgeRegistries.BLOCKS) {
            if (ModernChestPlacement.manages(source)) {
                ModernChestPlacement.registerStateAliases(source, STATE_CARRIERS.get(source),
                        (state, blockId, meta) -> registerStateAlias(state, blockId, meta));
                continue;
            }
            if (!waterlogging || !hasUniversalWaterloggedProperty(source.getDefaultState())) {
                continue;
            }
            ObjectArrayList<IBlockState> dryStates = persistedDryStates(source);
            IntArrayList freeMetas = freeMetadataValues(source, dryStates);
            int stateCount = dryStates.size();
            Block aliasBlock = freeMetas.size() >= stateCount
                    ? source : STATE_CARRIERS.get(source);
            if (aliasBlock == null) {
                continue;
            }
            int aliasBlockId = Block.getIdFromBlock(aliasBlock);
            Object[] states = dryStates.elements();
            int[] metadata = freeMetas.elements();
            for (int index = 0; index < stateCount; index++) {
                IBlockState dryState = (IBlockState) states[index];
                IBlockState wetState = dryState.withProperty(UNIVERSAL_WATERLOGGED, true);
                int aliasMeta = aliasBlock == source ? metadata[index] : index;
                int paletteId = aliasBlockId << 4 | aliasMeta;
                int stateId = getAliasStateId(aliasBlockId, aliasMeta);
                int sourceMeta = source.getMetaFromState(dryState) & 15;
                registerStateAlias(wetState, aliasBlockId, aliasMeta);
                for (IBlockState variant : source.getBlockState().getValidStates()) {
                    if (variant.getValue(UNIVERSAL_WATERLOGGED)
                            && (source.getMetaFromState(variant) & 15) == sourceMeta) {
                        Block.BLOCK_STATE_IDS.put(variant, paletteId);
                        STATE_ALIAS_IDS.put(variant, stateId);
                    }
                }
                Block.BLOCK_STATE_IDS.put(wetState, paletteId);
            }
        }
    }

    public static void registerStateAlias(IBlockState state, int stateId) {
        if ((stateId & 0xFFFF0000) == 0) {
            registerStateAlias(state, stateId & 4095, stateId >>> 12);
        } else {
            registerStateAlias(state, stateId >>> 4, stateId & 15);
        }
    }

    public static int getAliasStateId(int blockId, int meta) {
        return blockId < 4096 ? blockId | meta << 12 : blockId << 4 | meta;
    }

    public static synchronized void registerStateAlias(IBlockState state, int blockId, int meta) {
        int paletteId = blockId << 4 | meta;
        IBlockState previous = Block.BLOCK_STATE_IDS.getByValue(paletteId);
        if (previous != null && previous.getBlock() != state.getBlock()
                && Block.getIdFromBlock(previous.getBlock()) != blockId) {
            throw new IllegalStateException("Block state alias " + paletteId + " for " + state
                    + " would replace " + previous);
        }
        int stateId = getAliasStateId(blockId, meta);
        Block.BLOCK_STATE_IDS.put(state, paletteId);
        STATE_ALIAS_IDS.put(state, stateId);
        STATES_BY_ALIAS_ID.put(stateId, state);
    }

    public static synchronized int encodeUniversalStateId(int stateId, IBlockState state) {
        int encoded = STATE_ALIAS_IDS.getInt(state);
        return encoded != 0 || STATE_ALIAS_IDS.containsKey(state) ? encoded : stateId;
    }

    public static synchronized IBlockState decodeUniversalStateId(
            IBlockState state, int stateId) {
        IBlockState decoded = STATES_BY_ALIAS_ID.get(stateId);
        return decoded == null ? state : decoded;
    }

    public static Map<IProperty<?>, Comparable<?>> withoutUniversalWaterloggedProperty(
            Map<IProperty<?>, Comparable<?>> properties) {
        if (properties == null) {
            return properties;
        }
        boolean found = false;
        for (IProperty<?> property : properties.keySet()) {
            if (property == UNIVERSAL_WATERLOGGED) {
                found = true;
                break;
            }
        }
        if (!found) {
            return properties;
        }
        Map<IProperty<?>, Comparable<?>> filtered = new Object2ObjectLinkedOpenHashMap<>();
        Iterator<? extends Map.Entry<IProperty<?>, Comparable<?>>> entries = FFDMapIterators.fastIterator(properties);
        while (entries.hasNext()) {
            Map.Entry<IProperty<?>, Comparable<?>> entry = entries.next();
            if (entry.getKey() != UNIVERSAL_WATERLOGGED) {
                filtered.put(entry.getKey(), entry.getValue());
            }
        }
        return filtered;
    }

    public static boolean supportsUniversalWaterlogging(Block block) {
        if (block instanceof BlockStairs || block instanceof BlockFence
                || block instanceof BlockWall || block instanceof BlockPane
                || block instanceof BlockTrapDoor || block instanceof BlockLadder
                || block instanceof BlockSign || block instanceof BlockChest
                || block instanceof BlockLeaves
                || block instanceof BlockRailBase
                || block instanceof BlockEnderChest
                || block instanceof BlockBarrier
                || block instanceof BlockLight
                || block instanceof BlockCopperGolemStatue
                || block instanceof BlockPointedDripstone) {
            return true;
        }
        return block instanceof BlockSlab && !((BlockSlab) block).isDouble();
    }

    public static boolean requiresStateCarrier(Block block) {
        ObjectArrayList<IBlockState> dryStates = persistedDryStates(block);
        return freeMetadataValues(block, dryStates).size() < dryStates.size();
    }

    public static ObjectArrayList<IBlockState> persistedDryStates(Block block) {
        ObjectArrayList<IBlockState> states = new ObjectArrayList<>();
        for (int meta = 0; meta < 16; meta++) {
            IBlockState state;
            try {
                state = block.getStateFromMeta(meta);
            } catch (RuntimeException ignored) {
                continue;
            }
            if (hasUniversalWaterloggedProperty(state)) {
                state = state.withProperty(UNIVERSAL_WATERLOGGED, false);
            }
            if (!states.contains(state)) {
                states.add(state);
            }
        }
        return states;
    }

    public static IntArrayList freeMetadataValues(Block block, List<IBlockState> dryStates) {
        boolean[] occupied = new boolean[16];
        Object[] stateArray = dryStates instanceof ObjectArrayList ? ((ObjectArrayList<?>) dryStates).elements() : null;
        int stateCount = dryStates.size();
        for (int stateIndex = 0; stateIndex < stateCount; stateIndex++) {
            IBlockState state = stateArray == null ? dryStates.get(stateIndex) : (IBlockState) stateArray[stateIndex];
            occupied[block.getMetaFromState(state) & 15] = true;
        }
        IntArrayList values = new IntArrayList(16);
        for (int meta = 0; meta < occupied.length; meta++) {
            if (!occupied[meta]) {
                values.add(meta);
            }
        }
        return values;
    }

    public static boolean canBeWaterlogged(IBlockState state) {
        return WaterloggedPlantFluid.withWaterlogged(state, true) != null;
    }

    public static boolean isWaterlogged(IBlockAccess world, BlockPos pos) {
        return isWaterlogged(world, pos, null);
    }

    public static boolean isWaterlogged(IBlockAccess world, BlockPos pos, IBlockState state) {
        if (state == null) state = world.getBlockState(pos);
        return isWaterlogged(state) || FFDStoredFluidStates.has(world, pos, state);
    }

    public static boolean containsWater(IBlockState state) {
        return WaterloggedPlantFluid.containsWater(state);
    }

    public static boolean containsWater(IBlockAccess world, BlockPos pos) {
        return getContainedFluid(world, pos) == FluidRegistry.WATER;
    }

    public static boolean isWaterSource(IBlockState state) {
        return WaterloggedPlantFluid.isSourceWater(state);
    }

    public static boolean isWaterSource(IBlockAccess world, BlockPos pos) {
        return getSourceFluid(world, pos) == FluidRegistry.WATER;
    }

    public static IBlockState withWaterlogged(IBlockState state, boolean waterlogged) {
        return WaterloggedPlantFluid.withWaterlogged(state, waterlogged);
    }

    public static boolean setContainedFluid(World world, BlockPos pos, IBlockState state,
                                            Fluid fluid, int flags) {
        if (!FFDConfig.isFluidAllowed(world, fluid) || isWaterlogged(world, pos)) {
            return false;
        }
        IBlockState wetState = withWaterlogged(state, true);
        if (wetState == null && FFDConfig.isAdditionalWaterloggingBlock(world, state.getBlock())) {
            FFDStoredFluidStates.set(world, pos, sourceState(fluid));
            world.notifyNeighborsOfStateChange(pos, state.getBlock(), false);
            FFDStoredFluidStates.schedule(world, pos, state.getBlock(), fluidTickRate(world, fluid));
            return true;
        }
        if (wetState == null) {
            return false;
        }
        if (!world.setBlockState(pos, wetState, flags)) {
            return false;
        }
        recordContainedFluid(world, pos, fluid);
        FFDStoredFluidStates.schedule(world, pos, wetState.getBlock(), fluidTickRate(world, fluid));
        return true;
    }

    public static void recordContainedFluid(World world, BlockPos pos, Fluid fluid) {
        FFDStoredFluidStates.remove(world, pos);
        FFDFluidloggedData.set(world, pos, fluid);
    }

    public static Fluid getContainedFluid(IBlockAccess world, BlockPos pos) {
        return getContainedFluid(world, pos, null);
    }

    public static Fluid getContainedFluid(IBlockAccess world, BlockPos pos, IBlockState state) {
        IBlockState storedState = FFDStoredFluidStates.get(world, pos, state);
        if (storedState != null) {
            return getFluidForBlock(storedState.getBlock());
        }
        if (state == null) state = world.getBlockState(pos);
        return isWaterlogged(state) ? loggedFluid(world, pos) : getFluidForBlock(state.getBlock());
    }

    private static Fluid loggedFluid(IBlockAccess world, BlockPos pos) {
        Fluid stored = FFDFluidloggedData.get(world, pos);
        return stored == null ? FluidRegistry.WATER : stored;
    }

    private static boolean hasWaterloggingCallback(IBlockState state) {
        return WaterloggedPlantFluid.hasRegisteredAdapters() || state.getBlock() instanceof IWaterloggableBlock;
    }

    public static boolean containsFluid(IBlockAccess world, BlockPos pos, Fluid fluid) {
        return fluid != null && getContainedFluid(world, pos) == fluid;
    }

    public static boolean isFluidSource(IBlockAccess world, BlockPos pos) {
        return getSourceFluid(world, pos) != null;
    }

    public static Fluid getSourceFluid(IBlockAccess world, BlockPos pos) {
        IBlockState stored = FFDStoredFluidStates.get(world, pos);
        if (stored != null) {
            return WaterloggedPlantFluid.isSourceFluid(stored)
                    ? getFluidForBlock(stored.getBlock()) : null;
        }
        IBlockState state = world.getBlockState(pos);
        boolean recheck = hasWaterloggingCallback(state);
        if (isWaterlogged(state)) {
            return recheck ? getContainedFluid(world, pos) : loggedFluid(world, pos);
        }
        Fluid fluid = getFluidForBlock(state.getBlock());
        return fluid != null && WaterloggedPlantFluid.isSourceFluid(state) ? fluid : null;
    }

    public static IBlockState getFluidState(IBlockState state) {
        return WaterloggedPlantFluid.getFluidState(state);
    }

    public static IBlockState getFluidState(IBlockAccess world, BlockPos pos) {
        return getFluidState(world, pos, null);
    }

    private static IBlockState getFluidState(IBlockAccess world, BlockPos pos, IBlockState state) {
        IBlockState stored = FFDStoredFluidStates.get(world, pos, state);
        if (stored != null) {
            return stored;
        }
        if (state == null) state = world.getBlockState(pos);
        boolean recheck = hasWaterloggingCallback(state);
        if (isWaterlogged(state)) {
            return sourceState(recheck ? getContainedFluid(world, pos) : loggedFluid(world, pos));
        }
        if (getFluidForBlock(state.getBlock()) != null) return state;
        return getFluidState(state);
    }

    public static IBlockState getReplacementState(IBlockState state) {
        return isWaterlogged(state) ? Blocks.WATER.getDefaultState()
                : Blocks.AIR.getDefaultState();
    }

    public static IBlockState getReplacementState(IBlockAccess world, BlockPos pos,
                                                  IBlockState state) {
        IBlockState current = world.getBlockState(pos);
        boolean recheck = hasWaterloggingCallback(current);
        return isWaterlogged(world, pos, current) ? getFluidState(world, pos, recheck ? null : current)
                : Blocks.AIR.getDefaultState();
    }

    public static IBlockState restoredFluidState(IBlockState replacement) {
        Block block = replacement.getBlock();
        if (block == Blocks.WATER || block == Blocks.LAVA) {
            return BlockLiquid.getFlowingBlock(replacement.getMaterial()).getDefaultState()
                    .withProperty(BlockLiquid.LEVEL, replacement.getValue(BlockLiquid.LEVEL));
        }
        return replacement;
    }

    public static boolean restoreFluid(World world, BlockPos pos, IBlockState state, int flags) {
        IBlockState replacement = restoredFluidState(getReplacementState(world, pos, state));
        boolean changed = world.setBlockState(pos, replacement, flags);
        if (changed) {
            FFDFluidloggedData.set(world, pos, null);
        }
        return changed;
    }

    public static Vec3d modifyAcceleration(World world, BlockPos pos, Entity entity, Vec3d motion) {
        IBlockState state = world.getBlockState(pos);
        boolean recheck = hasWaterloggingCallback(state);
        if (!isWaterlogged(world, pos, state)) {
            return containsWater(state)
                    ? Blocks.WATER.modifyAcceleration(world, pos, entity, motion) : motion;
        }
        int currentDepth = getRenderedWaterDepth(getFluidState(world, pos, recheck ? null : state));
        Vec3d flow = Vec3d.ZERO;
        for (EnumFacing direction : EnumFacing.Plane.HORIZONTAL) {
            BlockPos target = pos.offset(direction);
            IBlockState targetState = world.getBlockState(target);
            int targetDepth = getRenderedWaterDepth(getFluidState(world, target, targetState));
            if (targetDepth >= 0) {
                flow = addFlow(flow, direction, targetDepth - currentDepth);
            } else if (!targetState.getMaterial().blocksMovement()) {
                int lowerDepth = getRenderedWaterDepth(getFluidState(world, target.down()));
                if (lowerDepth >= 0) {
                    flow = addFlow(flow, direction, lowerDepth - (currentDepth - 8));
                }
            }
        }
        return motion.add(flow.normalize());
    }

    public static int getRenderedWaterDepth(IBlockState state) {
        if (isWaterlogged(state)) {
            return 0;
        }
        if (state == null || state.getMaterial() != Material.WATER
            || !hasListedProperty(state, BlockLiquid.LEVEL)) {
            return -1;
        }
        int depth = state.getValue(BlockLiquid.LEVEL);
        return depth >= 8 ? 0 : depth;
    }

    public static Vec3d addFlow(Vec3d flow, EnumFacing direction, int depthDifference) {
        return flow.addVector(direction.getFrontOffsetX() * depthDifference,
                direction.getFrontOffsetY() * depthDifference,
                direction.getFrontOffsetZ() * depthDifference);
    }

    public static IUnlistedProperty<?>[] extendedProperties() {
        return WaterloggedPlantFluid.extendedProperties();
    }

    public static IBlockState getExtendedState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return WaterloggedPlantFluid.getExtendedState(state, world, pos);
    }

    public static void onBlockAdded(World world, BlockPos pos, Block block) {
        WaterloggedPlantFluid.onBlockAdded(world, pos, block);
    }

    public static void onNeighborChanged(World world, BlockPos pos, Block block) {
        WaterloggedPlantFluid.onNeighborChanged(world, pos, block);
    }

    public static void updateTick(World world, BlockPos pos, IBlockState state) {
        WaterloggedPlantFluid.updateTick(world, pos, state);
    }

    public static IBlockState sourceState(Fluid fluid) {
        if (fluid == null || fluid.getBlock() == null) {
            return Blocks.AIR.getDefaultState();
        }
        try {
            return fluid.getBlock().getStateFromMeta(0);
        } catch (RuntimeException ignored) {
            return fluid.getBlock().getDefaultState();
        }
    }

    public static Fluid getFluidForBlock(Block block) {
        if (block == Blocks.WATER || block == Blocks.FLOWING_WATER) {
            return FluidRegistry.WATER;
        }
        if (block == Blocks.LAVA || block == Blocks.FLOWING_LAVA) {
            return FluidRegistry.LAVA;
        }
        return FluidRegistry.lookupFluidForBlock(block);
    }

    public static int fluidTickRate(World world, Fluid fluid) {
        if (fluid == null || fluid.getBlock() == null) {
            return 5;
        }
        return Math.max(1, fluid.getBlock().tickRate(world));
    }

    private static final class UniversalWaterloggedProperty extends PropertyBool {
        private UniversalWaterloggedProperty() {
            super("waterlogged");
        }

        @Override
        public Collection<Boolean> getAllowedValues() {
            return Arrays.asList(Boolean.FALSE, Boolean.TRUE);
        }
    }
}
