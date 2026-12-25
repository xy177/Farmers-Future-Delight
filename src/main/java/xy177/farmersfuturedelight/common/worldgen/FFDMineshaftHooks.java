package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntArrays;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntBinaryOperator;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockNewLog;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.MapGenMineshaft;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureMineshaftPieces;
import net.minecraft.world.gen.structure.StructureMineshaftStart;
import net.minecraft.world.gen.structure.StructureStart;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.world.ChunkGeneratorExtended;
import xy177.farmersfuturedelight.common.world.FFDWorldgenTerrain;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class FFDMineshaftHooks {
    private static final ResourceLocation FUTURE_MC_CHAIN = new ResourceLocation("futuremc", "chain");
    private static final String YUNG_START_CLASS =
            "com.yungnickyoung.minecraft.bettermineshafts.world.MapGenBetterMineshaft$Start";
    private static final String YUNG_BIG_TUNNEL_CLASS =
            "com.yungnickyoung.minecraft.bettermineshafts.world.generator.pieces.BigTunnel";
    private static final String YUNG_SMALL_TUNNEL_CLASS =
            "com.yungnickyoung.minecraft.bettermineshafts.world.generator.pieces.SmallTunnel";
    private static final int YUNG_MAX_DOWN = 48;
    private static final int YUNG_MAX_UP = 64;
    private static final ClassValue<ConcurrentHashMap<String, Optional<MethodHandle>>> YUNG_SUPPORT_GETTERS =
            new ClassValue<ConcurrentHashMap<String, Optional<MethodHandle>>>() {
                @Override
                protected ConcurrentHashMap<String, Optional<MethodHandle>> computeValue(Class<?> type) {
                    return new ConcurrentHashMap<>();
                }
            };

    private FFDMineshaftHooks() {
    }

    public static void adjustModernMineshaftHeight(StructureMineshaftStart start, World world,
                                                   java.util.Random random,
                                                   net.minecraft.world.gen.structure.MapGenMineshaft.Type type,
                                                   ChunkGeneratorExtended extendedGenerator) {
        adjustModernMineshaftHeight(start, world, random, type, (FFDWorldgenTerrain) extendedGenerator);
    }

    public static void adjustModernMineshaftHeight(StructureMineshaftStart start, World world,
                                                   java.util.Random random,
                                                   net.minecraft.world.gen.structure.MapGenMineshaft.Type type,
                                                   FFDWorldgenTerrain extendedGenerator) {
        if (start == null || world == null || random == null || !FFDHeightHooks.isExtended(world)) {
            return;
        }
        StructureBoundingBox bounds = start.getBoundingBox();
        if (bounds == null) {
            return;
        }

        int offset = heightOffset(bounds, random, type, FFDHeightHooks.minY(world), world.getSeaLevel(),
                extendedGenerator == null ? null : extendedGenerator::estimateModernSurfaceHeight);
        bounds.offset(0, offset, 0);
        for (StructureComponent component : start.getComponents()) component.offset(0, offset, 0);
    }

    public static int heightOffset(StructureBoundingBox bounds, Random random, MapGenMineshaft.Type type,
                                   int minimumY, int seaLevel, IntBinaryOperator surfaceHeights) {
        if (type == MapGenMineshaft.Type.MESA) {
            int centerX = (bounds.minX + bounds.maxX) >> 1;
            int centerZ = (bounds.minZ + bounds.maxZ) >> 1;
            int surface = surfaceHeights == null ? seaLevel : surfaceHeights.applyAsInt(centerX, centerZ);
            int target = surface <= seaLevel
                    ? seaLevel : seaLevel + random.nextInt(surface - seaLevel + 1);
            int centerY = (bounds.minY + bounds.maxY) >> 1;
            return target - centerY;
        }
        int targetMaxY = minimumY + bounds.getYSize() + 1;
        if (targetMaxY < seaLevel - 10) targetMaxY += random.nextInt(seaLevel - 10 - targetMaxY);
        return targetMaxY - bounds.maxY;
    }

    public static Supports captureSupports(WorldServer world, StructureStart start) {
        if (!world.isCallingFromMinecraftThread()) throw new IllegalStateException("Mineshaft capture requires the world thread");
        Supports supports = new Supports(getChainState());
        if (!FFDHeightHooks.isExtended(world)) return supports;
        if (start instanceof StructureMineshaftStart) {
            for (StructureComponent component : start.getComponents()) {
                if (component instanceof StructureMineshaftPieces.Corridor) {
                    corridorAnchors(component, supports::add);
                }
            }
        } else if (YUNG_START_CLASS.equals(start.getClass().getName())) {
            yungAnchors(start, supports::add);
        }
        return supports;
    }

    @FunctionalInterface
    private interface AnchorConsumer {
        void add(BlockPos floor, int roofHeight);
    }

    public static final class Supports {
        private final LongArrayList positions = new LongArrayList();
        private final IntArrayList roofs = new IntArrayList();
        private final IBlockState chain;

        private Supports(IBlockState chain) {
            this.chain = chain;
        }

        private void add(BlockPos floor, int roof) {
            positions.add(floor.toLong());
            roofs.add(roof);
        }

        public int size() { return positions.size(); }
        public BlockPos anchor(int index) { return BlockPos.fromLong(positions.getLong(index)); }

        public void place(FFDFeature.Editor area, StructureBoundingBox target) {
            long[] coordinates = positions.elements();
            int[] heights = roofs.elements();
            for (int i = 0, count = positions.size(); i < count; i++) {
                BlockPos anchor = BlockPos.fromLong(coordinates[i]);
                if (!isInsideChunkXZ(target, anchor)) continue;
                if (heights[i] == 0) placeCorridorSupport(area, anchor, chain);
                else placeYungSupport(area, anchor, heights[i], chain);
            }
        }
    }

    public static void addModernMineshaftSupports(StructureStart start, World world,
                                                   StructureBoundingBox chunkBounds) {
        if (!FFDHeightHooks.isExtended(world) || start == null || chunkBounds == null) {
            return;
        }
        if (start instanceof StructureMineshaftStart) {
            for (StructureComponent component : start.getComponents()) {
                if (component instanceof StructureMineshaftPieces.Corridor) {
                    addModernCorridorSupports(component, world, chunkBounds);
                }
            }
            return;
        }
        if (YUNG_START_CLASS.equals(start.getClass().getName())) {
            addYungMineshaftSupports(start, world, chunkBounds);
        }
    }

    public static void addYungMineshaftSupports(StructureStart start, World world,
                                                   StructureBoundingBox chunkBounds) {
        yungAnchors(start, (floor, roof) -> {
            if (isInsideChunkXZ(chunkBounds, floor)) placeYungSupport(world, floor, roof, getChainState());
        });
    }

    private static void yungAnchors(StructureStart start, AnchorConsumer out) {
        for (StructureComponent component : start.getComponents()) {
            String className = component.getClass().getName();
            if (YUNG_BIG_TUNNEL_CLASS.equals(className)) {
                for (int support : readYungSupports(component, "bigSupports")) {
                    out.add(toWorldPos(component, 1, 0, support + 1), 4);
                    out.add(toWorldPos(component, 7, 0, support + 1), 4);
                }
                for (int support : readYungSupports(component, "smallSupports")) {
                    out.add(toWorldPos(component, 2, 0, support), 3);
                    out.add(toWorldPos(component, 6, 0, support), 3);
                }
            } else if (YUNG_SMALL_TUNNEL_CLASS.equals(className)) {
                for (int support : readYungSupports(component, "supports")) {
                    out.add(toWorldPos(component, 1, 0, support), 3);
                    out.add(toWorldPos(component, 3, 0, support), 3);
                }
            }
        }
    }

    public static void addYungSupport(StructureComponent component, World world,
                                       StructureBoundingBox chunkBounds, int localX, int localZ,
                                       int roofLocalY) {
        BlockPos floorAnchor = toWorldPos(component, localX, 0, localZ);
        if (!isInsideChunkXZ(chunkBounds, floorAnchor)) {
            return;
        }
        placeYungSupport(world, floorAnchor, roofLocalY, getChainState());
    }

    private static void placeYungSupport(IBlockAccess world, BlockPos floorAnchor, int roofLocalY, IBlockState chain) {
        IBlockState anchorState = world.getBlockState(floorAnchor);
        if (isStructureReplaceable(world, floorAnchor, anchorState)) {
            return;
        }
        IBlockState verticalState = world.getBlockState(floorAnchor.up());
        SupportMaterial material = SupportMaterial.forStructure(anchorState, verticalState);
        fillYungPillarDownOrChainUp(world, floorAnchor, floorAnchor.up(roofLocalY), material, chain);
    }

    private static void fillYungPillarDownOrChainUp(IBlockAccess world, BlockPos floorAnchor,
                                                     BlockPos roofAnchor,
                                                     SupportMaterial material,
                                                     IBlockState chainState) {
        boolean checkBelow = true;
        boolean checkAbove = chainState != null;
        for (int distance = 1; checkBelow || checkAbove; distance++) {
            if (checkBelow) {
                BlockPos belowPos = floorAnchor.down(distance);
                IBlockState belowState = world.getBlockState(belowPos);
                boolean emptyBelow = isStructureReplaceable(world, belowPos, belowState)
                        && belowState.getBlock() != Blocks.LAVA
                        && belowState.getBlock() != Blocks.FLOWING_LAVA;
                if (!emptyBelow && belowState.isSideSolid(world, belowPos, EnumFacing.UP)) {
                    fillColumn(world, floorAnchor.getX(), floorAnchor.getZ(),
                            floorAnchor.getY() - distance + 1, floorAnchor.getY(),
                            material.logState);
                    return;
                }
                checkBelow = distance <= YUNG_MAX_DOWN && emptyBelow
                        && belowPos.getY() > FFDFeatureAccess.minY(world);
            }

            if (checkAbove) {
                BlockPos abovePos = roofAnchor.up(distance);
                IBlockState aboveState = world.getBlockState(abovePos);
                boolean emptyAbove = isStructureReplaceable(world, abovePos, aboveState);
                if (!emptyAbove && !(aboveState.getBlock() instanceof BlockFalling)
                        && aboveState.isSideSolid(world, abovePos, EnumFacing.DOWN)) {
                    fillColumn(world, roofAnchor.getX(), roofAnchor.getZ(),
                            roofAnchor.getY() + 1, roofAnchor.getY() + distance, chainState);
                    return;
                }
                checkAbove = distance <= YUNG_MAX_UP && emptyAbove
                        && abovePos.getY() < FFDFeatureAccess.maxY(world);
            }
        }
    }

    public static int[] readYungSupports(StructureComponent component, String fieldName) {
        try {
            Class<?> type = component.getClass();
            ConcurrentHashMap<String, Optional<MethodHandle>> handles = YUNG_SUPPORT_GETTERS.get(type);
            Optional<MethodHandle> resolved = handles.get(fieldName);
            if (resolved == null) {
                resolved = handles.computeIfAbsent(fieldName, name -> findYungSupportGetter(type, name));
            }
            if (!resolved.isPresent()) return IntArrays.EMPTY_ARRAY;
            Object value = (Object) resolved.get().invokeExact(component);
            if (value instanceof IntList) return ((IntList) value).toIntArray();
            if (value instanceof List<?>) {
                List<?> entries = (List<?>) value;
                int count = entries.size();
                int[] result = new int[count];
                int used = 0;
                if (entries instanceof ObjectArrayList<?>) {
                    Object[] values = ((ObjectArrayList<?>) entries).elements();
                    for (int i = 0; i < count; i++) {
                        if (values[i] instanceof Number) result[used++] = ((Number) values[i]).intValue();
                    }
                } else {
                    for (Object entry : entries) if (entry instanceof Number) result[used++] = ((Number) entry).intValue();
                }
                return used == count ? result : java.util.Arrays.copyOf(result, used);
            }
        } catch (Error error) {
            throw error;
        } catch (Throwable unavailable) {
        }
        return IntArrays.EMPTY_ARRAY;
    }

    private static Optional<MethodHandle> findYungSupportGetter(Class<?> type, String fieldName) {
        try {
            Field field = type.getDeclaredField(fieldName);
            field.setAccessible(true);
            MethodHandle getter = MethodHandles.lookup().unreflectGetter(field);
            if (Modifier.isStatic(field.getModifiers())) {
                getter = MethodHandles.dropArguments(getter, 0, StructureComponent.class);
            }
            return Optional.of(getter.asType(MethodType.methodType(Object.class, StructureComponent.class)));
        } catch (ReflectiveOperationException | RuntimeException unavailable) {
            return Optional.empty();
        }
    }

    public static String fieldKey(Class<?> type, String fieldName) {
        return type.getName() + '#' + fieldName;
    }

    public static void addModernCorridorSupports(StructureComponent corridor, World world,
                                                  StructureBoundingBox chunkBounds) {
        if (!FFDHeightHooks.isExtended(world) || corridor == null || chunkBounds == null
                || corridor.getBoundingBox() == null || corridor.getCoordBaseMode() == null) {
            return;
        }

        corridorAnchors(corridor, (anchor, roof) -> {
            if (isInsideChunkXZ(chunkBounds, anchor)) placeCorridorSupport(world, anchor, getChainState());
        });
    }

    private static void corridorAnchors(StructureComponent corridor, AnchorConsumer out) {
        if (corridor.getBoundingBox() == null || corridor.getCoordBaseMode() == null) return;
        StructureBoundingBox corridorBounds = corridor.getBoundingBox();
        int length = (corridor.getCoordBaseMode().getAxis() == EnumFacing.Axis.Z
                ? corridorBounds.getZSize() : corridorBounds.getXSize()) - 1;
        out.add(toWorldPos(corridor, 0, -1, 2), 0);
        out.add(toWorldPos(corridor, 2, -1, 2), 0);
        if (length > 4) {
            out.add(toWorldPos(corridor, 0, -1, length - 2), 0);
            out.add(toWorldPos(corridor, 2, -1, length - 2), 0);
        }
    }

    public static void addDoubleSupport(StructureComponent corridor, World world,
                                         StructureBoundingBox chunkBounds, int localZ) {
        addSupport(corridor, world, chunkBounds, 0, localZ);
        addSupport(corridor, world, chunkBounds, 2, localZ);
    }

    public static void addSupport(StructureComponent corridor, World world,
                                   StructureBoundingBox chunkBounds, int localX, int localZ) {
        BlockPos anchor = toWorldPos(corridor, localX, -1, localZ);
        if (!isInsideChunkXZ(chunkBounds, anchor)) {
            return;
        }

        placeCorridorSupport(world, anchor, getChainState());
    }

    private static void placeCorridorSupport(IBlockAccess world, BlockPos anchor, IBlockState chain) {
        IBlockState anchorState = world.getBlockState(anchor);
        SupportMaterial material = SupportMaterial.forPlanks(anchorState);
        if (material == null) {
            return;
        }
        fillPillarDownOrChainUp(world, anchor, material, chain, 20, 50);
    }

    private static void fillPillarDownOrChainUp(IBlockAccess world, BlockPos anchor,
                                                 SupportMaterial material,
                                                 IBlockState chainState,
                                                 int maxDown, int maxUp) {
        int anchorY = anchor.getY();
        int distance = 1;
        boolean checkBelow = true;
        boolean checkAbove = chainState != null;

        while (checkBelow || checkAbove) {
            if (checkBelow) {
                BlockPos belowPos = new BlockPos(anchor.getX(), anchorY - distance, anchor.getZ());
                IBlockState belowState = world.getBlockState(belowPos);
                boolean emptyBelow = isStructureReplaceable(world, belowPos, belowState)
                        && belowState.getBlock() != Blocks.LAVA
                        && belowState.getBlock() != Blocks.FLOWING_LAVA;
                if (!emptyBelow && belowState.isSideSolid(world, belowPos, EnumFacing.UP)) {
                    fillColumn(world, anchor.getX(), anchor.getZ(), anchorY - distance + 1,
                            anchorY, material.logState);
                    return;
                }
                checkBelow = distance <= maxDown && emptyBelow
                        && belowPos.getY() > FFDFeatureAccess.minY(world);
            }

            if (checkAbove) {
                BlockPos abovePos = new BlockPos(anchor.getX(), anchorY + distance, anchor.getZ());
                IBlockState aboveState = world.getBlockState(abovePos);
                boolean emptyAbove = isStructureReplaceable(world, abovePos, aboveState);
                if (!emptyAbove && !(aboveState.getBlock() instanceof BlockFalling)
                        && aboveState.isSideSolid(world, abovePos, EnumFacing.DOWN)) {
                    FFDFeatureAccess.set(world, anchor.up(), material.fenceState, 2);
                    fillColumn(world, anchor.getX(), anchor.getZ(), anchorY + 2,
                            anchorY + distance, chainState);
                    return;
                }
                checkAbove = distance <= maxUp && emptyAbove
                        && abovePos.getY() < FFDFeatureAccess.maxY(world);
            }
            distance++;
        }
    }

    public static void fillColumn(IBlockAccess world, int x, int z, int bottomInclusive,
                                   int topExclusive, IBlockState state) {
        for (int y = bottomInclusive; y < topExclusive; y++) {
            FFDFeatureAccess.set(world, new BlockPos(x, y, z), state, 2);
        }
    }

    public static boolean isInsideChunkXZ(StructureBoundingBox chunkBounds, BlockPos pos) {
        return pos.getX() >= chunkBounds.minX && pos.getX() <= chunkBounds.maxX
                && pos.getZ() >= chunkBounds.minZ && pos.getZ() <= chunkBounds.maxZ;
    }

    public static boolean isStructureReplaceable(IBlockAccess world, BlockPos pos, IBlockState state) {
        Material material = state.getMaterial();
        return material == Material.AIR || material.isLiquid()
                || state.getBlock().isReplaceable(world, pos);
    }

    public static IBlockState getChainState() {
        if (FFDItems.isIronChainEnabled()) {
            return FFDBlocks.IRON_CHAIN.getDefaultState();
        }
        Block externalChain = ForgeRegistries.BLOCKS.getValue(FUTURE_MC_CHAIN);
        return externalChain == null || externalChain == Blocks.AIR
                ? null : externalChain.getDefaultState();
    }

    public static BlockPos toWorldPos(StructureComponent component, int x, int y, int z) {
        StructureBoundingBox bounds = component.getBoundingBox();
        EnumFacing facing = component.getCoordBaseMode();
        int worldX;
        int worldZ;
        switch (facing) {
            case NORTH:
                worldX = bounds.minX + x;
                worldZ = bounds.maxZ - z;
                break;
            case SOUTH:
                worldX = bounds.minX + x;
                worldZ = bounds.minZ + z;
                break;
            case WEST:
                worldX = bounds.maxX - z;
                worldZ = bounds.minZ + x;
                break;
            case EAST:
                worldX = bounds.minX + z;
                worldZ = bounds.minZ + x;
                break;
            default:
                worldX = x;
                worldZ = z;
                break;
        }
        return new BlockPos(worldX, bounds.minY + y, worldZ);
    }

    private static final class SupportMaterial {
        private final IBlockState logState;
        private final IBlockState fenceState;

        private SupportMaterial(IBlockState logState, IBlockState fenceState) {
            this.logState = logState;
            this.fenceState = fenceState;
        }

        public static SupportMaterial forPlanks(IBlockState state) {
            return state.getBlock() == Blocks.PLANKS
                    ? forStructure(state, Blocks.AIR.getDefaultState()) : null;
        }

        public static SupportMaterial forStructure(IBlockState anchorState,
                                                     IBlockState verticalState) {
            if (anchorState.getBlock() == Blocks.PLANKS) {
                BlockPlanks.EnumType type = anchorState.getValue(BlockPlanks.VARIANT);
                Block log = type.ordinal() >= BlockPlanks.EnumType.ACACIA.ordinal()
                        ? Blocks.LOG2 : Blocks.LOG;
                Block fence;
                switch (type) {
                    case SPRUCE: fence = Blocks.SPRUCE_FENCE; break;
                    case BIRCH: fence = Blocks.BIRCH_FENCE; break;
                    case JUNGLE: fence = Blocks.JUNGLE_FENCE; break;
                    case ACACIA: fence = Blocks.ACACIA_FENCE; break;
                    case DARK_OAK: fence = Blocks.DARK_OAK_FENCE; break;
                    default: fence = Blocks.OAK_FENCE;
                }
                if (log == Blocks.LOG2) {
                    return new SupportMaterial(
                            log.getDefaultState()
                                    .withProperty(BlockNewLog.VARIANT, type)
                                    .withProperty(BlockLog.LOG_AXIS, BlockLog.EnumAxis.Y),
                            fence.getDefaultState());
                }
                return new SupportMaterial(
                        log.getDefaultState()
                                .withProperty(BlockOldLog.VARIANT, type)
                                .withProperty(BlockLog.LOG_AXIS, BlockLog.EnumAxis.Y),
                        fence.getDefaultState());
            }
            IBlockState supportState = verticalState.getMaterial() == Material.AIR
                    || verticalState.getMaterial().isLiquid() ? anchorState : verticalState;
            return new SupportMaterial(anchorState, supportState);
        }
    }
}
