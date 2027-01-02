package xy177.farmersfuturedelight.common.worldgen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectHeapPriorityQueue;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.shorts.Short2ObjectOpenHashMap;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockCarpet;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagInt;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureVillagePieces;
import net.minecraft.world.gen.structure.StructureVillagePieces.PieceWeight;
import net.minecraft.world.gen.structure.template.ITemplateProcessor;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraft.world.gen.structure.template.TemplateManager;
import net.minecraftforge.common.IPlantable;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDEnumValues;
import xy177.farmersfuturedelight.common.block.BlockJigsaw;
import xy177.farmersfuturedelight.common.tile.TileEntityJigsaw;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.IntBinaryOperator;
import java.util.zip.GZIPInputStream;

public final class FFDJigsawPlacement {
    private static final ResourceLocation EMPTY = new ResourceLocation("minecraft:empty");
    private static final int MAX_PIECES = 512;
    private static final int MAX_ATTEMPTS = 32768;
    private static final int MAX_DISTANCE = 128;
    private static final int MAX_EXTERNAL_POOL_WEIGHT = 8192;
    private static final Logger LOGGER = LogManager.getLogger("FFD Village Generation");
    private static final Set<String> LOGGED_EXTERNAL_POOL_LIMITS =
        Collections.synchronizedSet(new ObjectOpenHashSet<>());
    private static final Map<ResourceLocation, Pool> BUNDLED_POOLS = new Object2ObjectOpenHashMap<>();
    private static final Short2ObjectOpenHashMap<Element> SAVED_ELEMENTS = new Short2ObjectOpenHashMap<>();
    private static final Map<TemplateManager, Map<ResourceLocation, Template>> MATERIAL_TEMPLATES = new WeakHashMap<>();
    private static final Map<WorldServer, Map<ResourceLocation, Template>> WORLD_TEMPLATES = new WeakHashMap<>();

    private FFDJigsawPlacement() {
    }

    static Plan plan(WorldServer world, ResourceLocation pool, ResourceLocation target, int levels,
                     BlockPos position, Random random, IntBinaryOperator heights, boolean projectStart,
                     FFDVillageExtensions extensions, int maxDistance, boolean expandPieces,
                     Map<ResourceLocation, ResourceLocation> aliases, int minY, int maxY) {
        if (levels < 0 || levels > 20) throw new IllegalArgumentException("levels: 0..20");
        return planPieces(world, pool, target, levels, position, random, heights, projectStart, extensions,
                maxDistance, expandPieces, aliases, minY, maxY);
    }

    private static Plan planPieces(WorldServer world, ResourceLocation pool, ResourceLocation target, int levels,
                                   BlockPos position, Random random, IntBinaryOperator heights, boolean projectStart,
                                   FFDVillageExtensions extensions, int maxDistance, boolean expandPieces,
                                   Map<ResourceLocation, ResourceLocation> aliases, int minY, int maxY) {
        Context context = new Context(world, heights);
        context.aliases = aliases;
        context.expandPieces = expandPieces;
        Pool starting = context.pool(pool);
        Rotation rotation = FFDEnumValues.rotation(random.nextInt(4));
        Element rootElement = starting.random(random);
        if (rootElement == null || rootElement.isEmpty()) return new Plan(context.pieces, context.externalPieces);
        Template rootTemplate = context.template(rootElement);
        Piece root = new Piece(rootElement, rootTemplate, rotation, position);
        Connector anchor = null;
        if (target != null) {
            for (Connector candidate : root.connectors(random)) {
                if (target.equals(candidate.name)) {
                    anchor = candidate;
                    break;
                }
            }
        }
        if (target != null && anchor == null) throw new IllegalArgumentException("Missing start connector " + target + " in " + rootElement.location);
        if (anchor != null) {
            root = new Piece(rootElement, rootTemplate, rotation, position.subtract(anchor.position.subtract(position)));
        }
        if (projectStart) {
            int centerX = (root.bounds.minX + root.bounds.maxX) / 2;
            int centerZ = (root.bounds.minZ + root.bounds.maxZ) / 2;
            int offset = heights.applyAsInt(centerX, centerZ) - root.bounds.minY - 1;
            root = new Piece(rootElement, rootTemplate, rotation, root.origin.add(0, offset, 0));
        }
        if (root.bounds.minY < minY || root.bounds.maxY >= maxY) {
            return new Plan(context.pieces, context.externalPieces);
        }
        root.space = context.space;
        context.setVillageBounds(root.bounds, maxDistance, minY, maxY);
        context.space.occupied.add(root.bounds);
        context.pieces.add(root);
        ObjectHeapPriorityQueue<Expansion> queue = new ObjectHeapPriorityQueue<>(Comparator
                .comparingInt((Expansion expansion) -> expansion.priority).reversed()
                .thenComparingLong(expansion -> expansion.order));
        long sequence = 0;
        if (levels > 0) queue.enqueue(new Expansion(root, 0, 0, sequence++));
        PieceWeight toroQuestKeep = extensions == null ? null : extensions.toroQuestKeep();
        Rotation[] rotations = new Rotation[FFDEnumValues.ROTATION_COUNT];
        ObjectArrayList<Element> elements = new ObjectArrayList<>();
        while (!queue.isEmpty()) {
            Expansion expansion = queue.dequeue();
            Piece parent = expansion.parent;
            int depth = expansion.depth + 1;
            for (Connector source : parent.connectors(random)) {
                if (EMPTY.equals(source.pool)) continue;
                BlockPos entrance = source.position.offset(source.front);
                Pool choices = context.pool(source.pool);
                elements.clear();
                if (expansion.depth != levels) choices.appendShuffled(elements, random);
                if (extensions != null && expansion.depth < levels
                    && source.pool.getResourcePath().endsWith("/houses")) {
                    appendExternalCandidates(elements, extensions.available(), source.pool, random);
                    Collections.shuffle(elements, random);
                }
                if (toroQuestKeep != null && parent.space == context.space
                    && source.front.getAxis() != EnumFacing.Axis.Y
                    && source.pool.getResourcePath().endsWith("/streets")
                    && !parent.bounds.isVecInside(entrance)) {
                    elements.add(Element.external(toroQuestKeep));
                }
                context.pool(choices.fallback).appendShuffled(elements, random);
                Object[] elementArray = elements.elements();
                int elementCount = elements.size();
                for (int elementIndex = 0; elementIndex < elementCount; elementIndex++) {
                    Element element = (Element) elementArray[elementIndex];
                    if (element.external != null) {
                        if (!context.placeExternal(extensions, element.external, toroQuestKeep,
                            parent, source, entrance, depth, random)) continue;
                        if (element.external == toroQuestKeep) toroQuestKeep = null;
                        break;
                    }
                    if (element.isEmpty()) break;
                    Piece placed = context.placeNative(element, parent, source, entrance, rotations, random);
                    if (placed == null) continue;
                    if (depth <= levels) {
                        queue.enqueue(new Expansion(placed, depth, source.placementPriority, sequence++));
                    }
                    break;
                }
            }
        }
        return new Plan(context.pieces, context.externalPieces);
    }

    /**
     * Enumerates the actual root pool, every native rotation and each selectable named
     * anchor. Child template boxes fit in the same center-distance envelope used by
     * Context; configured feature and attachment reads are included outside that box.
     */
    static int referenceRadius(WorldServer world, ResourceLocation pool, @Nullable ResourceLocation anchor, int maxDistance) {
        Context context = new Context(world, (x, z) -> 0);
        int reach = 0;
        int padding = Math.max(12, FFDJigsawFeatures.maximumReadRadius());
        for (Element element : context.pool(pool).elements) {
            if (element.isEmpty()) continue;
            Template template = context.template(element);
            for (int rotationIndex = 0; rotationIndex < FFDEnumValues.ROTATION_COUNT; rotationIndex++) {
                Rotation rotation = FFDEnumValues.rotation(rotationIndex);
                Piece root = new Piece(element, template, rotation, BlockPos.ORIGIN);
                if (anchor == null) {
                    reach = Math.max(reach, rootReach(root.bounds, maxDistance, padding));
                    continue;
                }
                boolean found = false;
                for (Connector connector : root.connectors(new Random(0L))) {
                    if (!anchor.equals(connector.name)) continue;
                    found = true;
                    Piece shifted = new Piece(element, template, rotation, BlockPos.ORIGIN.subtract(connector.position));
                    reach = Math.max(reach, rootReach(shifted.bounds, maxDistance, padding));
                }
                if (!found)
                    throw new IllegalArgumentException("Missing start connector " + anchor + " in " + element.location);
            }
        }
        return (reach + 15) >> 4;
    }

    private static int rootReach(StructureBoundingBox bounds, int maxDistance, int padding) {
        // Addition before Java integer division in the native world-coordinate
        // center computation can round either way across zero.
        int sumX = bounds.minX + bounds.maxX, sumZ = bounds.minZ + bounds.maxZ;
        int centerAbsX = (Math.abs(sumX) + 1) / 2, centerAbsZ = (Math.abs(sumZ) + 1) / 2;
        int centerReach = Math.max(centerAbsX, centerAbsZ) + maxDistance;
        int rootReach = Math.max(Math.max(Math.abs(bounds.minX), Math.abs(bounds.maxX)),
            Math.max(Math.abs(bounds.minZ), Math.abs(bounds.maxZ)));
        return Math.max(centerReach, rootReach) + padding;
    }
    public static int generate(WorldServer world, TileEntityJigsaw source, int levels, boolean keepJigsaws) {
        NBTTagCompound data = source.getDefinition();
        IBlockState state = world.getBlockState(source.getPos());
        if (!(state.getBlock() instanceof BlockJigsaw)) throw new IllegalArgumentException("jigsaw");
        BlockPos start = source.getPos().offset(state.getValue(BlockJigsaw.ORIENTATION).front);
        Plan plan = plan(world, new ResourceLocation(data.getString("pool")),
            new ResourceLocation(data.getString("target")), levels, start, world.rand);
        plan.place(world, keepJigsaws);
        return plan.pieces.size();
    }

    public static Plan plan(WorldServer world, ResourceLocation pool, ResourceLocation target, int levels,
                            BlockPos position, Random random) {
        return plan(world, pool, target, levels, position, random, (blockX, blockZ) -> {
            BlockPos column = new BlockPos(blockX, 0, blockZ);
            if (!world.isBlockLoaded(column))
                throw new IllegalArgumentException("Jigsaw terrain requires loaded chunks");
            return world.getHeight(blockX, blockZ);
        }, false);
    }

    public static Plan plan(WorldServer world, ResourceLocation pool, ResourceLocation target, int levels,
                            BlockPos position, Random random, IntBinaryOperator heights, boolean projectStart) {
        return plan(world, pool, target, levels, position, random, heights, projectStart, null);
    }

    public static Plan plan(WorldServer world, ResourceLocation pool, @Nullable ResourceLocation target, int levels,
                            BlockPos position, Random random, IntBinaryOperator heights, boolean projectStart,
                            int maxDistance) {
        if (levels < 0 || levels > 30) throw new IllegalArgumentException("levels: 0..30");
        if (maxDistance < 1 || maxDistance > 1024) throw new IllegalArgumentException("maxDistance: 1..1024");
        return planPieces(world, pool, target, levels, position, random, heights, projectStart, null,
                maxDistance, projectStart, Collections.emptyMap(), FFDHeightHooks.minY(world),
                FFDHeightHooks.maxYExclusive(world));
    }

    static Plan plan(WorldServer world, ResourceLocation pool, ResourceLocation target, int levels,
                     BlockPos position, Random random, IntBinaryOperator heights, boolean projectStart,
                     FFDVillageExtensions extensions) {
        return plan(world, pool, target, levels, position, random, heights, projectStart,
            extensions, projectStart ? 80 : MAX_DISTANCE);
    }

    static Plan plan(WorldServer world, ResourceLocation pool, ResourceLocation target, int levels,
                     BlockPos position, Random random, IntBinaryOperator heights, boolean projectStart,
                     FFDVillageExtensions extensions, int maxDistance) {
        return plan(world, pool, target, levels, position, random, heights, projectStart, extensions,
            maxDistance, projectStart);
    }

    static Plan plan(WorldServer world, ResourceLocation pool, ResourceLocation target, int levels,
                     BlockPos position, Random random, IntBinaryOperator heights, boolean projectStart,
                     FFDVillageExtensions extensions, int maxDistance, boolean expandPieces) {
        return plan(world, pool, target, levels, position, random, heights, projectStart, extensions, maxDistance,
            expandPieces, Collections.emptyMap(), FFDHeightHooks.minY(world), FFDHeightHooks.maxYExclusive(world));
    }

    public static void appendExternalCandidates(List<Element> elements,
                                                List<StructureVillagePieces.PieceWeight> weights,
                                                 ResourceLocation pool, Random random) {
        int weightCount = weights.size();
        if (weightCount == 0) return;
        int elementCount = elements.size();
        int capacity = MAX_EXTERNAL_POOL_WEIGHT - elementCount;
        if (capacity <= 0) {
            warnExternalPool(pool + ":capacity",
                    "Skipping external village buildings for pool {} because its native candidate weight already uses {} of the {}-entry safety budget",
                    pool, elementCount, MAX_EXTERNAL_POOL_WEIGHT);
            return;
        }
        if (weightCount > capacity) {
            StructureVillagePieces.PieceWeight[] selected = weights.toArray(new StructureVillagePieces.PieceWeight[0]);
            Collections.shuffle(ObjectArrayList.wrap(selected), random);
            warnExternalPool(pool + ":types",
                    "External village pool {} exposes {} building types but only {} candidate slots remain; selecting a bounded subset without aborting world generation",
                    pool, weightCount, capacity);
            for (int index = 0; index < capacity; index++) {
                elements.add(Element.external(selected[index]));
            }
            return;
        }

        Object[] weightArray = weights instanceof ObjectArrayList ? ((ObjectArrayList<?>) weights).elements() : null;
        long totalWeight = 0L;
        for (int weightIndex = 0; weightIndex < weightCount; weightIndex++) {
            PieceWeight weight = weightArray == null ? weights.get(weightIndex) : (PieceWeight) weightArray[weightIndex];
            totalWeight += weight.villagePieceWeight;
        }
        if (totalWeight <= capacity) {
            for (int weightIndex = 0; weightIndex < weightCount; weightIndex++) {
                PieceWeight weight = weightArray == null ? weights.get(weightIndex) : (PieceWeight) weightArray[weightIndex];
                for (int index = 0; index < weight.villagePieceWeight; index++) {
                    elements.add(Element.external(weight));
                }
            }
            return;
        }

        warnExternalPool(pool + ":weight",
                "External village pool {} has total building weight {} but only {} candidate slots remain; normalizing external weights",
                pool, totalWeight, capacity);
        ObjectArrayList<ExternalCandidate> candidates = new ObjectArrayList<>(weightCount);
        int extraCapacity = capacity - weightCount;
        int assignedExtra = 0;
        for (int weightIndex = 0; weightIndex < weightCount; weightIndex++) {
            PieceWeight weight = weightArray == null ? weights.get(weightIndex) : (PieceWeight) weightArray[weightIndex];
            long share = (long) weight.villagePieceWeight * extraCapacity;
            int copies = 1 + (int) (share / totalWeight);
            assignedExtra += copies - 1;
            candidates.add(new ExternalCandidate(weight, copies, share % totalWeight));
        }
        int remaining = extraCapacity - assignedExtra;
        candidates.sort((left, right) -> {
            int result = Long.compare(right.remainder, left.remainder);
            if (result != 0) return result;
            return left.weight.villagePieceClass.getName().compareTo(right.weight.villagePieceClass.getName());
        });
        Object[] candidateArray = candidates.elements();
        int candidateCount = candidates.size();
        for (int index = 0; index < remaining; index++) ((ExternalCandidate) candidateArray[index]).copies++;
        for (int candidateIndex = 0; candidateIndex < candidateCount; candidateIndex++) {
            ExternalCandidate candidate = (ExternalCandidate) candidateArray[candidateIndex];
            for (int index = 0; index < candidate.copies; index++) {
                elements.add(Element.external(candidate.weight));
            }
        }
    }

    public static boolean placeBeds(WorldServer world, Map<BlockPos, Template.BlockInfo> beds) {
        if (beds.isEmpty()) return false;
        boolean changed = false;
        ObjectArrayList<Template.BlockInfo> deferred = new ObjectArrayList<>(beds.values());
        deferred.sort(Comparator.comparingInt(block -> block.pos.getY()));
        Object[] bedArray = deferred.elements();
        int bedCount = deferred.size();
        for (int bedIndex = 0; bedIndex < bedCount; bedIndex++) {
            Template.BlockInfo bed = (Template.BlockInfo) bedArray[bedIndex];
            if (isAttachment(bed.blockState)) {
                BlockPos support = attachmentSupport(bed.pos, bed.blockState);
                if (!world.isBlockLoaded(bed.pos) || !world.isBlockLoaded(support)) continue;
                if (canPlaceAttachment(world, bed.pos, bed.blockState)) {
                    world.setBlockState(bed.pos, bed.blockState, 2);
                } else if (!world.getChunkFromBlockCoords(support).isTerrainPopulated()) {
                    continue;
                }
                beds.remove(bed.pos);
                changed = true;
                continue;
            }
            if (!beds.containsKey(bed.pos) || !hasBedPartner(bed, beds)
                || !world.isBlockLoaded(bed.pos) || !world.isBlockLoaded(bedPartner(bed))) continue;
            Template.BlockInfo partner = beds.remove(bedPartner(bed));
            beds.remove(bed.pos);
            for (Template.BlockInfo half : new Template.BlockInfo[]{bed, partner}) {
                world.setBlockState(half.pos, half.blockState, 2);
                TileEntity tile = world.getTileEntity(half.pos);
                if (tile != null && half.tileentityData != null) {
                    NBTTagCompound data = half.tileentityData.copy();
                    data.setInteger("x", half.pos.getX());
                    data.setInteger("y", half.pos.getY());
                    data.setInteger("z", half.pos.getZ());
                    tile.readFromNBT(data);
                    tile.markDirty();
                    world.notifyBlockUpdate(half.pos, half.blockState, half.blockState, 2);
                }
            }
            world.notifyNeighborsRespectDebug(bed.pos, bed.blockState.getBlock(), false);
            world.notifyNeighborsRespectDebug(partner.pos, partner.blockState.getBlock(), false);
            changed = true;
        }
        return changed;
    }

    public static void warnExternalPool(String key, String message, Object... arguments) {
        if (LOGGED_EXTERNAL_POOL_LIMITS.add(key)) LOGGER.warn(message, arguments);
    }

    public static IBlockState parseFinalState(String value) {
        int opening = value.indexOf('[');
        String name = opening < 0 ? value : value.substring(0, opening);
        if (name.startsWith("minecraft:potted_")) {
            finalStateData(value);
            return Blocks.FLOWER_POT.getDefaultState();
        }
        return FFDStructureBlockStates.parse(value);
    }

    public static NBTTagCompound finalStateData(String value) {
        String prefix = "minecraft:potted_";
        if (!value.startsWith(prefix)) return null;
        String plant = value.substring(prefix.length());
        String item;
        int metadata = 0;
        String[] woods = {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak"};
        String[] flowers = {"poppy", "blue_orchid", "allium", "azure_bluet", "red_tulip",
                "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy"};
        if (plant.endsWith("_sapling")) {
            metadata = Arrays.asList(woods).indexOf(plant.substring(0, plant.length() - 8));
            if (metadata < 0) throw new IllegalArgumentException("Unknown potted plant " + value);
            item = "sapling";
        } else if (Arrays.asList(flowers).contains(plant)) {
            metadata = Arrays.asList(flowers).indexOf(plant);
            item = "red_flower";
        } else if ("dandelion".equals(plant)) {
            item = "yellow_flower";
        } else if ("dead_bush".equals(plant)) {
            item = "deadbush";
        } else if ("fern".equals(plant)) {
            item = "tallgrass";
            metadata = 2;
        } else if ("cactus".equals(plant) || "red_mushroom".equals(plant) || "brown_mushroom".equals(plant)) {
            item = plant;
        } else {
            throw new IllegalArgumentException("Unknown potted plant " + value);
        }
        NBTTagCompound data = new NBTTagCompound();
        data.setString("id", "minecraft:flower_pot");
        data.setString("Item", "minecraft:" + item);
        data.setInteger("Data", metadata);
        return data;
    }

    static Pool readPool(WorldServer world, ResourceLocation id) {
        File file = poolFile(world, id);
        if (file.isFile()) return loadPool(file, id);
        return bundledPool(id);
    }

    private static Pool bundledPool(ResourceLocation id) {
        synchronized (BUNDLED_POOLS) {
            return BUNDLED_POOLS.computeIfAbsent(id, key -> loadPool(null, key));
        }
    }

    private static Pool loadPool(@Nullable File file, ResourceLocation id) {
        try (InputStream input = file != null ? Files.newInputStream(file.toPath())
            : FFDJigsawPlacement.class.getResourceAsStream(poolResource(id))) {
            if (input == null) throw new IllegalArgumentException("Unknown template pool " + id);
            JsonObject json = FFDStructureResources.readJson(input, "Oversized template pool " + id);
            ResourceLocation fallback = json.has("fallback") ? new ResourceLocation(json.get("fallback").getAsString()) : EMPTY;
            JsonArray entries = json.getAsJsonArray("elements");
            int count = entries == null ? -1 : entries.size();
            if (count < 0 || count > 1024)
                throw new IllegalArgumentException("Invalid pool elements " + id);
            short[] codes = file == null ? FFDJigsawElementIds.assign(id, entries) : null;
            Element[] elements = new Element[count];
            int totalWeight = 0;
            for (int i = 0; i < count; i++) {
                JsonObject weighted = entries.get(i).getAsJsonObject();
                int weight = weighted.get("weight").getAsInt();
                if (weight < 1 || weight > 150 || (totalWeight += weight) > 8192)
                    throw new IllegalArgumentException("Invalid pool weight " + id);
                short code = codes == null ? FFDJigsawElementIds.DYNAMIC : codes[i];
                JsonObject definition = code == FFDJigsawElementIds.DYNAMIC
                        ? weighted.getAsJsonObject("element") : FFDJigsawElementIds.definition(code);
                elements[i] = readElement(definition, weight, 0, code);
                if (code != FFDJigsawElementIds.DYNAMIC) SAVED_ELEMENTS.putIfAbsent(code, elements[i]);
            }
            return new Pool(fallback, elements, totalWeight);
        } catch (IOException | RuntimeException exception) {
            throw new IllegalArgumentException("Cannot load template pool " + id + ": " + exception.getMessage(), exception);
        }
    }

    public static boolean placePiece(WorldServer world, Piece piece, StructureBoundingBox bounds,
                                      boolean keepJigsaws, long seed) {
        return placePiece(world, piece, bounds, keepJigsaws, seed, new HashMap<>());
    }

    public static boolean placePiece(WorldServer world, Piece piece, StructureBoundingBox bounds,
                                      boolean keepJigsaws, long seed, Map<BlockPos, Template.BlockInfo> beds) {
        if (piece.template instanceof FeatureTemplate && !((FeatureTemplate) piece.template).isAreaLoaded(world, piece.origin)) return false;
        PlacementSettings settings = new BedPlacement(beds, seed).setRotation(piece.rotation)
                .setIgnoreEntities(false).setBoundingBox(bounds).setSeed(seed);
        piece.template.addBlocksToWorld(world, piece.origin, (level, position, block) -> {
            if (block.blockState.getBlock() == Blocks.STRUCTURE_VOID || block.blockState.getBlock() == Blocks.STRUCTURE_BLOCK
                    && piece.element.location != null && piece.element.location.getResourcePath().startsWith("trial_chambers/")) return null;
            if (!(block.blockState.getBlock() instanceof BlockJigsaw) || keepJigsaws) {
                return block.tileentityData == null ? block
                        : new Template.BlockInfo(block.pos, block.blockState, block.tileentityData.copy());
            }
            NBTTagCompound data = block.tileentityData;
            String finalState = data == null || !data.hasKey("final_state", 8)
                    ? "minecraft:air" : data.getString("final_state");
            IBlockState resolved = parseFinalState(finalState);
            return resolved.getBlock() == Blocks.STRUCTURE_VOID ? null
                    : new Template.BlockInfo(block.pos, resolved, finalStateData(finalState));
        }, settings, 2);
        applyFluids(world, piece.template, piece.origin, settings);
        placeBeds(world, beds);
        return true;
    }

    public static Template.BlockInfo deferBed(BlockPos position, Template.BlockInfo block, PlacementSettings settings) {
        if (!(settings instanceof BedPlacement)) return block;
        Map<BlockPos, Template.BlockInfo> beds = ((BedPlacement) settings).beds;
        if (!(block.blockState.getBlock() instanceof BlockBed) && !isAttachment(block.blockState)) {
            beds.remove(position);
            return block;
        }
        beds.put(position, new Template.BlockInfo(position, block.blockState,
                block.tileentityData == null ? null : block.tileentityData.copy()));
        return null;
    }

    public static boolean isAttachment(IBlockState state) {
        return state.getBlock() instanceof BlockBush
                || state.getBlock() instanceof BlockTorch
                || state.getBlock() instanceof BlockCarpet;
    }

    public static BlockPos attachmentSupport(BlockPos position, IBlockState state) {
        return state.getBlock() instanceof BlockTorch
                ? position.offset(state.getValue(BlockTorch.FACING).getOpposite()) : position.down();
    }

    public static boolean canPlaceAttachment(World world, BlockPos position, IBlockState state) {
        if (state.getBlock() instanceof BlockTorch) {
            return state.getBlock().canPlaceBlockOnSide(world, position,
                    state.getValue(BlockTorch.FACING));
        }
        if (state.getBlock() instanceof BlockBush) {
            return ((BlockBush) state.getBlock()).canBlockStay(world, position, state);
        }
        return state.getBlock().canPlaceBlockAt(world, position);
    }

    public static void prepareSupport(World world, BlockPos position, IBlockState replacement) {
        if (world.getBlockState(position).equals(replacement)) return;
        for (EnumFacing direction : EnumFacing.VALUES) {
            BlockPos adjacent = position.offset(direction);
            if (!world.isBlockLoaded(adjacent)) continue;
            IBlockState attachment = world.getBlockState(adjacent);
            if (!isAttachment(attachment) || !attachmentSupport(adjacent, attachment).equals(position)) continue;
            boolean supported;
            if (attachment.getBlock() instanceof IPlantable) {
                supported = replacement.getBlock().canSustainPlant(replacement, world, position, EnumFacing.UP,
                        (IPlantable) attachment.getBlock());
            } else if (attachment.getBlock() instanceof BlockTorch) {
                supported = direction == EnumFacing.UP ? replacement.getBlock().canPlaceTorchOnTop(replacement, world, position)
                        : replacement.isSideSolid(world, position, direction);
            } else {
                supported = !replacement.getBlock().isAir(replacement, world, position);
            }
            if (supported) continue;
            if (attachment.getBlock() instanceof BlockDoublePlant
                    && world.getBlockState(adjacent.up()).getBlock() == attachment.getBlock()) {
                world.setBlockState(adjacent.up(), Blocks.AIR.getDefaultState(), 2);
            }
            world.setBlockState(adjacent, Blocks.AIR.getDefaultState(), 2);
        }
    }

    public static BlockPos bedPartner(Template.BlockInfo bed) {
        EnumFacing facing = bed.blockState.getValue(BlockBed.FACING);
        return bed.pos.offset(bed.blockState.getValue(BlockBed.PART) == BlockBed.EnumPartType.FOOT
                ? facing : facing.getOpposite());
    }

    public static boolean hasBedPartner(Template.BlockInfo bed, Map<BlockPos, Template.BlockInfo> beds) {
        Template.BlockInfo partner = beds.get(bedPartner(bed));
        return partner != null && partner.blockState.getBlock() == bed.blockState.getBlock()
                && partner.blockState.getValue(BlockBed.PART) != bed.blockState.getValue(BlockBed.PART)
                && partner.blockState.getValue(BlockBed.FACING) == bed.blockState.getValue(BlockBed.FACING);
    }

    public static Element readElement(JsonObject definition, int weight, int depth) {
        return readElement(definition, weight, depth, FFDJigsawElementIds.DYNAMIC);
    }

    private static Element readElement(JsonObject definition, int weight, int depth, short code) {
        if (depth > 8) throw new IllegalArgumentException("Nested structure template group limit exceeded");
        String type = definition.get("element_type").getAsString();
        String projection = definition.has("projection") ? definition.get("projection").getAsString() : "rigid";
        if (!"rigid".equals(projection) && !"terrain_matching".equals(projection)) {
            throw new IllegalArgumentException("Unsupported pool projection " + projection);
        }
        Element[] children = Element.NO_CHILDREN;
        ResourceLocation location = null;
        ResourceLocation feature = null;
        if ("minecraft:list_pool_element".equals(type)) {
            JsonArray elements = definition.getAsJsonArray("elements");
            int count = elements == null ? 0 : elements.size();
            if (count == 0 || count > 64)
                throw new IllegalArgumentException("Invalid template group");
            children = new Element[count];
            for (int i = 0; i < count; i++) {
                JsonObject child = new JsonObject();
                for (Map.Entry<String, JsonElement> property : elements.get(i).getAsJsonObject().entrySet()) {
                    child.add(property.getKey(), property.getValue());
                }
                child.addProperty("projection", projection);
                children[i] = readElement(child, 1, depth + 1);
            }
        } else if ("minecraft:single_pool_element".equals(type) || "minecraft:legacy_single_pool_element".equals(type)) {
            location = new ResourceLocation(definition.get("location").getAsString());
        } else if ("minecraft:feature_pool_element".equals(type)) {
            feature = new ResourceLocation(definition.get("feature").getAsString());
            FFDJigsawFeatures.requireSupported(feature);
        } else if (!"minecraft:empty_pool_element".equals(type))
            throw new IllegalArgumentException("Unsupported pool element " + type);
        return new Element(location, weight, definition.get("processors"),
            "minecraft:legacy_single_pool_element".equals(type), children,
            "terrain_matching".equals(projection), feature, definition, code);
    }

    private static Element bundledElement(short code) {
        synchronized (BUNDLED_POOLS) {
            Element element = SAVED_ELEMENTS.get(code);
            if (element == null) {
                // Saved pieces have already been selected, so their original pool weight is irrelevant.
                element = readElement(FFDJigsawElementIds.definition(code), 1, 0, code);
                SAVED_ELEMENTS.put(code, element);
            }
            return element;
        }
    }

    private static Rotation readRotation(NBTTagCompound tag) {
        if (tag.hasKey("Rotation", 8)) return Rotation.valueOf(tag.getString("Rotation"));
        if (!tag.hasKey("Rotation", 1)) throw new IllegalArgumentException("Missing jigsaw rotation");
        return FFDTransformIds.rotation(tag.getByte("Rotation"));
    }

    private static final class BedPlacement extends PlacementSettings {
        private final Map<BlockPos, Template.BlockInfo> beds;
        private final long featureSeed;

        private BedPlacement(Map<BlockPos, Template.BlockInfo> beds, long featureSeed) {
            this.beds = beds;
            this.featureSeed = featureSeed;
        }
    }

    static List<Template.BlockInfo> blocks(Template template) {
        return primary(template).blocks;
    }

    public static long columnKey(int blockX, int blockZ) {
        return (long) blockX << 32 ^ blockZ & 0xffffffffL;
    }

    public static void applyFluids(World world, Template template, BlockPos origin, PlacementSettings settings) {
        if (template instanceof LayeredTemplate) {
            ObjectArrayList<Template> layers = ((LayeredTemplate) template).layers;
            Object[] values = layers.elements();
            for (int i = 0, count = layers.size(); i < count; i++) {
                applyFluids(world, (Template) values[i], origin, settings);
            }
            return;
        }
        Template source = primary(template);
        if (!(source instanceof LoadedTemplate)) return;
        NBTTagList fluids = ((LoadedTemplate) source).fluids;
        for (int index = 0; index < fluids.tagCount(); index++) {
            NBTTagCompound fluid = fluids.getCompoundTagAt(index);
            NBTTagList coordinates = fluid.getTagList("pos", 3);
            BlockPos position = origin.add(Template.transformedBlockPos(settings,
                new BlockPos(coordinates.getIntAt(0), coordinates.getIntAt(1), coordinates.getIntAt(2))));
            StructureBoundingBox bounds = settings.getBoundingBox();
            if (bounds != null && (position.getX() < bounds.minX || position.getX() > bounds.maxX
                || position.getZ() < bounds.minZ || position.getZ() > bounds.maxZ)) continue;
            if (template instanceof ProcessedTemplate && ((ProcessedTemplate) template).terrainMatching) {
                int surface = ((ProcessedTemplate) template).projectedHeights.projected(position);
                position = new BlockPos(position.getX(), surface - 1 + coordinates.getIntAt(1), position.getZ());
            }
            if (bounds != null && !bounds.isVecInside(position)) continue;
            Fluid contained = FluidRegistry.getFluid(
                new ResourceLocation(fluid.getString("fluid")).getResourcePath());
            if (contained != null) WaterloggedBlockApi.setContainedFluid(
                world, position, world.getBlockState(position), contained, 2);
        }
    }

    public static Template readWorldTemplate(WorldServer world, @Nullable File directory, ResourceLocation id) {
        return readWorldTemplate(world, directory, id, null);
    }

    private static Template readWorldTemplate(WorldServer world, @Nullable File directory, ResourceLocation id,
                                              @Nullable Map<String, IBlockState> materials) {
        File file = directory == null ? null : templateFile(world, directory, id);
        if (file != null) return loadTemplate(world, file, id);
        synchronized (WORLD_TEMPLATES) {
            Map<ResourceLocation, Template> templates = WORLD_TEMPLATES.computeIfAbsent(world, ignored -> new Object2ObjectOpenHashMap<>());
            return templates.computeIfAbsent(id, key -> loadTemplate(world, null, key, materials));
        }
    }

    public static File poolFile(WorldServer world, ResourceLocation id) {
        File root = new File(world.getSaveHandler().getWorldDirectory(), "data/ffd_template_pools");
        return new File(root, id.getResourceDomain() + "/" + safePath(id) + ".json");
    }

    public static String poolResource(ResourceLocation id) {
        return "/assets/" + id.getResourceDomain() + "/template_pools/" + safePath(id) + ".json";
    }

    static boolean hasPool(WorldServer world, ResourceLocation id) {
        return poolFile(world, id).isFile() || FFDJigsawPlacement.class.getResource(poolResource(id)) != null;
    }

    static Template readTemplate(TemplateManager manager, ResourceLocation id) {
        synchronized (MATERIAL_TEMPLATES) {
            Map<ResourceLocation, Template> templates = MATERIAL_TEMPLATES.computeIfAbsent(manager, ignored -> new Object2ObjectOpenHashMap<>());
            return templates.computeIfAbsent(id,
                key -> loadTemplate(null, templateFile(null, new File(manager.baseFolder), key), key));
        }
    }

    public static List<Connector> readConnectors(Template template, Rotation rotation) {
        List<Connector> result = new ObjectArrayList<>();
        PlacementSettings settings = new PlacementSettings().setRotation(rotation).setMirror(Mirror.NONE);
        for (Template.BlockInfo block : blocks(template)) {
            if (!(block.blockState.getBlock() instanceof BlockJigsaw)) continue;
            NBTTagCompound data = block.tileentityData == null ? new NBTTagCompound() : block.tileentityData;
            BlockJigsaw.Orientation orientation = block.blockState.withRotation(rotation).getValue(BlockJigsaw.ORIENTATION);
            result.add(new Connector(Template.transformedBlockPos(settings, block.pos), orientation, data));
        }
        return result;
    }

    public static Template primary(Template template) {
        if (template instanceof ProcessedTemplate) return primary(((ProcessedTemplate) template).source);
        if (template instanceof LayeredTemplate) return primary(((LayeredTemplate) template).layers.get(0));
        return template;
    }

    public static Connector[] connectors(Template template, Rotation rotation, BlockPos origin, Random random) {
        if (template instanceof FeatureTemplate) {
            return new Connector[]{new Connector(origin, BlockJigsaw.Orientation.DOWN_SOUTH,
                new NBTTagCompound(), true)};
        }
        Template source = primary(template);
        LocalConnectors local = source instanceof LoadedTemplate ? ((LoadedTemplate) source).connectors(rotation)
            : new LocalConnectors(readConnectors(source, rotation));
        return local.shuffled(origin, random);
    }

    public static Rotation inverse(Rotation rotation) {
        return rotation == Rotation.CLOCKWISE_90 ? Rotation.COUNTERCLOCKWISE_90
            : rotation == Rotation.COUNTERCLOCKWISE_90 ? Rotation.CLOCKWISE_90 : rotation;
    }

    public static String safePath(ResourceLocation id) {
        String path = id.getResourcePath();
        if (path.startsWith("/") || path.contains("..") || path.contains("\\")
            || ".".equals(id.getResourceDomain()) || "..".equals(id.getResourceDomain())) {
            throw new IllegalArgumentException("Invalid structure resource " + id);
        }
        return path;
    }

    @Nullable
    public static File templateFile(WorldServer world, File directory, ResourceLocation id) {
        String path = safePath(id);
        File file = new File(directory, id.getResourceDomain() + "/" + path + ".nbt");
        if (file.isFile()) return file;
        if (world == null || "minecraft".equals(id.getResourceDomain())) {
            file = new File(directory, path + ".nbt");
            if (file.isFile()) return file;
        }
        return null;
    }

    static Template readBundledTemplate(ResourceLocation id) {
        return loadTemplate(null, null, id);
    }

    public static Template loadTemplate(WorldServer world, @Nullable File file, ResourceLocation id) {
        return loadTemplate(world, file, id, null);
    }

    private static Template loadTemplate(WorldServer world, @Nullable File file, ResourceLocation id,
                                         @Nullable Map<String, IBlockState> materials) {
        String path = safePath(id);
        String resource = "/assets/" + id.getResourceDomain() + "/structures/" + path + ".nbt";
        try (InputStream input = file != null ? Files.newInputStream(file.toPath())
            : FFDJigsawPlacement.class.getResourceAsStream(resource)) {
            if (input == null) throw new IllegalArgumentException("Unknown structure template " + id);
            try (DataInputStream compressed = new DataInputStream(new BufferedInputStream(new GZIPInputStream(input)))) {
                NBTTagCompound data = CompressedStreamTools.read(compressed, new NBTSizeTracker(16777216L));
                NBTTagList palette = data.getTagList("palette", 10);
                int paletteSize = palette.tagCount();
                IBlockState[] states = new IBlockState[paletteSize];
                NBTTagCompound[] originalPalette = new NBTTagCompound[paletteSize];
                boolean[] replaced = new boolean[paletteSize];
                boolean[] needsTileData = new boolean[paletteSize];
                for (int index = 0; index < paletteSize; index++) {
                    NBTTagCompound entry = palette.getCompoundTagAt(index);
                    originalPalette[index] = entry;
                    String encoded = stateString(entry);
                    states[index] = materials == null ? parseFinalState(encoded)
                            : materials.computeIfAbsent(encoded, FFDJigsawPlacement::parseFinalState);
                    needsTileData[index] = states[index].getBlock() == Blocks.NOTEBLOCK || states[index].getBlock() == Blocks.BED;
                    replaced[index] = !FFDStructureBlockStates.paletteName(entry)
                            .equals(states[index].getBlock().getRegistryName().toString());
                    palette.set(index, NBTUtil.writeBlockState(new NBTTagCompound(), states[index]));
                }
                NBTTagList blocks = data.getTagList("blocks", 10);
                for (int index = 0, count = blocks.tagCount(); index < count; index++) {
                    NBTTagCompound block = blocks.getCompoundTagAt(index);
                    int state = block.getInteger("state");
                    if (state < 0 || state >= states.length)
                        throw new IllegalArgumentException("Invalid template palette index " + state);
                    boolean hasData = block.hasKey("nbt", 10);
                    if (!hasData && !needsTileData[state]) continue;
                    NBTTagCompound tile = FFDStructureBlockStates.templateTileData(world, states[state], originalPalette[state],
                        hasData ? block.getCompoundTag("nbt") : null, replaced[state]);
                    if (tile == null) block.removeTag("nbt");
                    else block.setTag("nbt", tile);
                }
                LoadedTemplate template = new LoadedTemplate(data.getTagList("ffd_contained_fluids", 10),
                        file == null && "minecraft".equals(id.getResourceDomain()) && path.startsWith("trial_chambers/"));
                template.read(data);
                return template;
            }
        } catch (IOException | RuntimeException exception) {
            throw new IllegalArgumentException("Cannot load template " + id + ": " + exception.getMessage(), exception);
        }
    }

    static String stateString(NBTTagCompound entry) {
        StringBuilder state = new StringBuilder(FFDStructureBlockStates.paletteName(entry));
        NBTTagCompound properties = FFDStructureBlockStates.paletteProperties(entry);
        if (!properties.hasNoTags()) {
            state.append('[');
            boolean first = true;
            for (String property : properties.getKeySet()) {
                if (!first) state.append(',');
                state.append(property).append('=').append(properties.getString(property));
                first = false;
            }
            state.append(']');
        }
        return state.toString();
    }

    public static final class Plan {
        private final ObjectArrayList<Piece> pieces;
        private final List<StructureComponent> externalPieces;

        private Plan(ObjectArrayList<Piece> pieces, List<StructureComponent> externalPieces) {
            this.pieces = pieces;
            this.externalPieces = externalPieces;
        }

        public int size() {
            return pieces.size() + externalPieces.size();
        }

        public List<StructureComponent> components(Random random) {
            List<StructureComponent> result = new ObjectArrayList<>();
            Object[] pieceArray = pieces.elements();
            int pieceCount = pieces.size();
            for (int pieceIndex = 0; pieceIndex < pieceCount; pieceIndex++) {
                Piece piece = (Piece) pieceArray[pieceIndex];
                result.add(new SavedPiece(piece, random.nextLong()));
            }
            result.addAll(externalPieces);
            return result;
        }

        public void place(WorldServer world, boolean keepJigsaws) {
            Object[] pieceArray = pieces.elements();
            int pieceCount = pieces.size();
            for (int pieceIndex = 0; pieceIndex < pieceCount; pieceIndex++) {
                Piece piece = (Piece) pieceArray[pieceIndex];
                StructureBoundingBox bounds = piece.bounds;
                if (piece.template instanceof FeatureTemplate) {
                    if (!((FeatureTemplate) piece.template).isAreaLoaded(world, piece.origin)) {
                        throw new IllegalArgumentException("Jigsaw feature requires loaded neighboring chunks");
                    }
                }
                if (bounds.minY < FFDHeightHooks.minY(world) || bounds.maxY >= FFDHeightHooks.maxYExclusive(world)
                    || !world.isAreaLoaded(new BlockPos(bounds.minX - 1, bounds.minY, bounds.minZ - 1),
                    new BlockPos(bounds.maxX + 1, bounds.maxY, bounds.maxZ + 1))) {
                    throw new IllegalArgumentException("Jigsaw generation requires loaded chunks within build height");
                }
                for (Connector connector : piece.connectors(new Random(0L))) parseFinalState(connector.finalState);
            }
            Map<BlockPos, Template.BlockInfo> deferred = new HashMap<>();
            for (int pieceIndex = 0; pieceIndex < pieceCount; pieceIndex++) {
                Piece piece = (Piece) pieceArray[pieceIndex];
                placePiece(world, piece, null, keepJigsaws, world.rand.nextLong(), deferred);
            }
            placeBeds(world, deferred);
        }
    }

    private static final class FeatureTemplate extends Template {
        private final ResourceLocation feature;

        private FeatureTemplate(ResourceLocation feature) {
            this.feature = feature;
        }

        public boolean isAreaLoaded(World world, BlockPos origin) {
            return FFDJigsawFeatures.isAreaLoaded(world, feature, origin);
        }

        @Override
        public BlockPos getSize() {
            return new BlockPos(1, 1, 1);
        }

        @Override
        public void addBlocksToWorld(@Nonnull World world, @Nonnull BlockPos position, ITemplateProcessor processor, PlacementSettings settings, int flags) {
            StructureBoundingBox bounds = settings.getBoundingBox();
            if (bounds == null || bounds.isVecInside(position)) {
                Random random = settings instanceof BedPlacement
                        ? new Random(((BedPlacement) settings).featureSeed) : settings.getRandom(position);
                FFDJigsawFeatures.place(world, feature, position, random);
            }
        }
    }

    private static final class LayeredTemplate extends Template {
        private final ObjectArrayList<Template> layers;

        private LayeredTemplate(ObjectArrayList<Template> layers) {
            this.layers = layers;
        }

        @Override
        public BlockPos getSize() {
            int width = 0;
            int height = 0;
            int depth = 0;
            Object[] layerArray = layers.elements();
            int layerCount = layers.size();
            for (int layerIndex = 0; layerIndex < layerCount; layerIndex++) {
                Template layer = (Template) layerArray[layerIndex];
                BlockPos size = layer.getSize();
                width = Math.max(width, size.getX());
                height = Math.max(height, size.getY());
                depth = Math.max(depth, size.getZ());
            }
            return new BlockPos(width, height, depth);
        }

        @Override
        public void addBlocksToWorld(@Nonnull World world, @Nonnull BlockPos position, ITemplateProcessor processor, @Nonnull PlacementSettings settings, int flags) {
            Object[] layerArray = layers.elements();
            int layerCount = layers.size();
            for (int layerIndex = 0; layerIndex < layerCount; layerIndex++) {
                Template layer = (Template) layerArray[layerIndex];
                layer.addBlocksToWorld(world, position, processor, settings, flags);
            }
        }
    }

    static final class Freezer {
        private final Reference2ObjectOpenHashMap<Template, FrozenLayer[]> layers = new Reference2ObjectOpenHashMap<>();
        private Context context;

        FrozenPiece freeze(StructureComponent component) {
            StructureBoundingBox bounds = component.getBoundingBox();
            if (!(component instanceof SavedPiece)) {
                return new FrozenPiece(bounds, component.createStructureBaseNBT());
            }
            SavedPiece saved = (SavedPiece) component;
            return new FrozenPiece(bounds, saved, freezeLayers(saved.piece.template), saved.piece.element);
        }

        FrozenPiece restore(WorldServer world, NBTTagCompound tag) {
            int[] coordinates = tag.getIntArray("BB");
            if (coordinates.length != 6 || coordinates[0] > coordinates[3] || coordinates[1] > coordinates[4]
                    || coordinates[2] > coordinates[5]) throw new IllegalArgumentException("Invalid structure bounds");
            StructureBoundingBox bounds = new StructureBoundingBox(coordinates);
            if (tag.hasKey("External", 10)) return new FrozenPiece(bounds, tag.getCompoundTag("External").copy());
            if (!tag.hasKey("Origin", 4) || !tag.hasKey("Seed", 4) || !tag.hasKey("Junctions", 9)
                    || !tag.hasKey("GroundDelta", 3) || !tag.hasKey("Rigid", 1)) {
                throw new IllegalArgumentException("Incomplete jigsaw component");
            }
            SavedPiece saved = new SavedPiece();
            saved.readStructureFromNBT(tag, null);
            if (context == null) context = new Context(world, (x, z) -> {
                throw new IllegalStateException("A saved component cannot request terrain");
            });
            Element element = saved.element();
            Template template = context.template(element);
            return new FrozenPiece(bounds, saved, freezeLayers(template), element);
        }

        private FrozenLayer[] freezeLayers(Template template) {
            FrozenLayer[] result = layers.get(template);
            if (result != null) return result;
            if (template instanceof LayeredTemplate) {
                ObjectArrayList<Template> children = ((LayeredTemplate) template).layers;
                ObjectArrayList<FrozenLayer> collected = new ObjectArrayList<>();
                Object[] values = children.elements();
                for (int i = 0, count = children.size(); i < count; i++) {
                    Collections.addAll(collected, freezeLayers((Template) values[i]));
                }
                result = collected.toArray(new FrozenLayer[0]);
            } else {
                result = new FrozenLayer[]{new FrozenLayer(template)};
            }
            layers.put(template, result);
            return result;
        }
    }

    static final class FrozenLayer {
        private static final FrozenFluid[] NO_FLUIDS = new FrozenFluid[0];
        private static final Template.EntityInfo[] NO_ENTITIES = new Template.EntityInfo[0];
        final ResourceLocation feature;
        final Template.BlockInfo[] blocks, originals;
        final Template.EntityInfo[] entities;
        final FFDStructureProcessors.Processor[] processors;
        final boolean capped, ignoreAir, projected, trialNotifications;
        final FrozenFluid[] fluids;

        FrozenLayer(Template template) {
            if (template instanceof FeatureTemplate) {
                feature = ((FeatureTemplate) template).feature;
                originals = blocks = null;
                // Clipping also checks entities outside a piece's nominal box.
                entities = NO_ENTITIES;
                processors = null;
                fluids = NO_FLUIDS;
                projected = ignoreAir = capped = trialNotifications = false;
                return;
            }
            feature = null;
            ProcessedTemplate processed = (ProcessedTemplate) template;
            Template source = processed.source;
            List<Template.BlockInfo> raw = blocks(source);
            originals = raw.toArray(new Template.BlockInfo[0]);
            Template.BlockInfo[] resolved = originals;
            for (int i = 0; i < originals.length; i++) {
                Template.BlockInfo block = originals[i];
                if (!(block.blockState.getBlock() instanceof BlockJigsaw)) continue;
                if (resolved == originals) resolved = originals.clone();
                NBTTagCompound nbt = block.tileentityData;
                String value = nbt != null && nbt.hasKey("final_state", 8) ? nbt.getString("final_state") : "minecraft:air";
                resolved[i] = new Template.BlockInfo(block.pos, parseFinalState(value), finalStateData(value));
            }
            blocks = resolved;
            List<Template.EntityInfo> spawns = source.entities;
            entities = spawns.isEmpty() ? NO_ENTITIES : spawns.toArray(new Template.EntityInfo[0]);
            processors = processed.processors;
            capped = processed.capped;
            ignoreAir = processed.ignoreAir;
            projected = processed.terrainMatching;
            trialNotifications = !projected && source instanceof LoadedTemplate && ((LoadedTemplate) source).trial;
            NBTTagList contained = source instanceof LoadedTemplate ? ((LoadedTemplate) source).fluids : null;
            int count = contained == null ? 0 : contained.tagCount();
            fluids = count == 0 ? NO_FLUIDS : new FrozenFluid[count];
            for (int i = 0; i < count; i++) fluids[i] = new FrozenFluid(contained.getCompoundTagAt(i));
        }
    }

    static final class FrozenFluid {
        final BlockPos local;
        final Fluid fluid;

        FrozenFluid(NBTTagCompound entry) {
            NBTTagList pos = entry.getTagList("pos", 3);
            local = new BlockPos(pos.getIntAt(0), pos.getIntAt(1), pos.getIntAt(2));
            fluid = FluidRegistry.getFluid(new ResourceLocation(entry.getString("fluid")).getResourcePath());
        }
    }

    static final class FrozenPiece {
        final StructureBoundingBox bounds;
        final BlockPos origin;
        final Rotation rotation;
        final long seed;
        final FrozenLayer[] layers;
        final boolean trial;
        final NBTTagCompound external;
        private final Element element;
        private final int groundDelta;
        private final boolean rigid;
        private final BlockPos[] junctions;

        FrozenPiece(StructureBoundingBox box, SavedPiece saved, FrozenLayer[] layers, Element element) {
            bounds = new StructureBoundingBox(box);
            origin = saved.origin;
            rotation = saved.rotation;
            seed = saved.seed;
            this.element = element;
            groundDelta = saved.groundDelta;
            rigid = saved.rigid;
            junctions = saved.junctions.toArray(new BlockPos[0]);
            this.layers = layers;
            trial = element.location != null && element.location.getResourcePath().startsWith("trial_chambers/");
            external = null;
        }

        FrozenPiece(StructureBoundingBox box, NBTTagCompound data) {
            bounds = new StructureBoundingBox(box);
            origin = new BlockPos(box.minX, box.minY, box.minZ);
            rotation = Rotation.NONE;
            seed = 0;
            element = null;
            groundDelta = 0;
            rigid = true;
            junctions = new BlockPos[0];
            layers = null;
            trial = false;
            external = data;
        }

        void addTerrain(FFDStructureBeard.Builder builder, FFDStructureBeard.Adjustment adjustment) {
            if (rigid) builder.piece(bounds, groundDelta, adjustment);
            for (BlockPos junction : junctions) builder.junction(junction);
        }

        void addTerrainReference(StructureBoundingBox reference, FFDStructureBeard.Adjustment adjustment) {
            int reach = adjustment == FFDStructureBeard.Adjustment.BURY ? 6 : 12;
            if (rigid) reference.expandTo(new StructureBoundingBox(bounds.minX - reach, bounds.minZ - reach,
                bounds.maxX + reach, bounds.maxZ + reach));
            for (BlockPos junction : junctions)
                reference.expandTo(new StructureBoundingBox(
                    junction.getX() - 12, junction.getZ() - 12, junction.getX() + 12, junction.getZ() + 12));
        }

        NBTTagCompound save() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setTag("BB", bounds.toNBTTagIntArray());
            if (external != null) {
                tag.setTag("External", external.copy());
                return tag;
            }
            element.write(tag);
            tag.setLong("Origin", origin.toLong());
            tag.setByte("Rotation", FFDTransformIds.rotation(rotation));
            tag.setLong("Seed", seed);
            tag.setInteger("GroundDelta", groundDelta);
            tag.setBoolean("Rigid", rigid);
            NBTTagList connections = new NBTTagList();
            for (BlockPos junction : junctions) connections.appendTag(new NBTTagLong(junction.toLong()));
            tag.setTag("Junctions", connections);
            return tag;
        }
    }

    public static final class SavedPiece extends StructureComponent {
        private Element element;
        private short pendingCode;
        private String pendingDefinition;
        private BlockPos origin;
        private Rotation rotation;
        private long seed;
        private int groundDelta = 1;
        private boolean rigid;
        private final ObjectArrayList<BlockPos> junctions = new ObjectArrayList<>();
        private transient Piece piece;
        private final LongLinkedOpenHashSet placed = new LongLinkedOpenHashSet(4);
        private final ObjectArrayList<StructureBoundingBox> pending = new ObjectArrayList<>();
        private final Map<BlockPos, Template.BlockInfo> beds = new HashMap<>();

        public SavedPiece() {
        }

        private SavedPiece(Piece piece, long seed) {
            super(0);
            this.piece = piece;
            this.element = piece.element;
            this.origin = piece.origin;
            this.rotation = piece.rotation;
            this.seed = seed;
            this.boundingBox = piece.bounds;
            this.groundDelta = piece.groundDelta;
            this.rigid = !piece.element.terrainMatching;
            this.junctions.addAll(piece.junctions);
        }

        @Override
        protected void writeStructureToNBT(@Nonnull NBTTagCompound tag) {
            if (element != null) element.write(tag);
            else if (pendingCode != FFDJigsawElementIds.DYNAMIC) tag.setShort("Element", pendingCode);
            else tag.setString("Element", pendingDefinition);
            tag.setLong("Origin", origin.toLong());
            tag.setByte("Rotation", FFDTransformIds.rotation(rotation));
            tag.setLong("Seed", seed);
            tag.setInteger("GroundDelta", groundDelta);
            tag.setBoolean("Rigid", rigid);
            NBTTagList connections = new NBTTagList();
            Object[] junctionArray = junctions.elements();
            int junctionCount = junctions.size();
            for (int junctionIndex = 0; junctionIndex < junctionCount; junctionIndex++) {
                BlockPos junction = (BlockPos) junctionArray[junctionIndex];
                connections.appendTag(new NBTTagLong(junction.toLong()));
            }
            tag.setTag("Junctions", connections);
            tag.setTag("Placed", FFDJigsawStructureStart.savedCoordinates(placed));
            NBTTagList queue = new NBTTagList();
            Object[] boundsArray = pending.elements();
            int boundsCount = pending.size();
            for (int boundsIndex = 0; boundsIndex < boundsCount; boundsIndex++) {
                StructureBoundingBox bounds = (StructureBoundingBox) boundsArray[boundsIndex];
                queue.appendTag(bounds.toNBTTagIntArray());
            }
            tag.setTag("Pending", queue);
            NBTTagList deferredBeds = new NBTTagList();
            for (Template.BlockInfo bed : beds.values()) {
                NBTTagCompound entry = new NBTTagCompound();
                entry.setLong("Pos", bed.pos.toLong());
                entry.setTag("State", NBTUtil.writeBlockState(new NBTTagCompound(), bed.blockState));
                if (bed.tileentityData != null) entry.setTag("Data", bed.tileentityData.copy());
                deferredBeds.appendTag(entry);
            }
            tag.setTag("Beds", deferredBeds);
        }

        @Override
        protected void readStructureFromNBT(NBTTagCompound tag, @Nonnull TemplateManager manager) {
            element = null;
            if (tag.hasKey("Element", 2)) {
                pendingCode = tag.getShort("Element");
                FFDJigsawElementIds.definition(pendingCode);
                pendingDefinition = null;
            } else if (tag.hasKey("Element", 8)) {
                pendingCode = FFDJigsawElementIds.DYNAMIC;
                pendingDefinition = tag.getString("Element");
                if (pendingDefinition.length() > 1048576)
                    throw new IllegalArgumentException("Oversized saved jigsaw element");
            } else throw new IllegalArgumentException("Missing saved jigsaw element");
            origin = BlockPos.fromLong(tag.getLong("Origin"));
            rotation = readRotation(tag);
            seed = tag.getLong("Seed");
            groundDelta = tag.hasKey("GroundDelta", 99) ? tag.getInteger("GroundDelta") : 1;
            rigid = tag.getBoolean("Rigid");
            junctions.clear();
            NBTTagList connections = tag.getTagList("Junctions", 4);
            for (int index = 0; index < connections.tagCount(); index++) {
                junctions.add(BlockPos.fromLong(((NBTTagLong) connections.get(index)).getLong()));
            }
            placed.clear();
            NBTTagList completed = tag.getTagList("Placed", 4);
            for (int index = 0; index < completed.tagCount(); index++) {
                placed.add(((NBTTagLong) completed.get(index)).getLong());
            }
            pending.clear();
            NBTTagList queue = tag.getTagList("Pending", 11);
            for (int index = 0; index < queue.tagCount(); index++) {
                int[] coordinates = ((NBTTagIntArray) queue.get(index)).getIntArray();
                if (coordinates.length != 6) throw new IllegalArgumentException("Invalid saved jigsaw bounds");
                pending.add(new StructureBoundingBox(coordinates));
            }
            piece = null;
            beds.clear();
            NBTTagList deferredBeds = tag.getTagList("Beds", 10);
            for (int index = 0; index < deferredBeds.tagCount(); index++) {
                NBTTagCompound entry = deferredBeds.getCompoundTagAt(index);
                IBlockState state = NBTUtil.readBlockState(entry.getCompoundTag("State"));
                if (!(state.getBlock() instanceof BlockBed) && !isAttachment(state)) continue;
                BlockPos position = BlockPos.fromLong(entry.getLong("Pos"));
                beds.put(position, new Template.BlockInfo(position, state,
                        entry.hasKey("Data", 10) ? entry.getCompoundTag("Data").copy() : null));
            }
        }

        @Override
        public boolean addComponentParts(@Nonnull World world, @Nonnull Random random, @Nonnull StructureBoundingBox bounds) {
            if (!(world instanceof WorldServer)) return false;
            long key = columnKey(bounds.minX, bounds.minZ);
            if (placed.contains(key)) return true;
            if (tryPlace((WorldServer) world, bounds)) placed.add(key);
            else {
                Object[] queue = pending.elements();
                for (int i = 0, count = pending.size(); i < count; i++) {
                    StructureBoundingBox entry = (StructureBoundingBox) queue[i];
                    if (entry.minX == bounds.minX && entry.minZ == bounds.minZ) return true;
                }
                pending.add(new StructureBoundingBox(bounds.toNBTTagIntArray().getIntArray()));
            }
            return true;
        }

        boolean resume(WorldServer world) {
            boolean changed = false;
            Object[] queue = pending.elements();
            int count = pending.size();
            for (int i = 0; i < count; ) {
                StructureBoundingBox bounds = (StructureBoundingBox) queue[i];
                if (!tryPlace(world, bounds)) {
                    i++;
                    continue;
                }
                placed.add(columnKey(bounds.minX, bounds.minZ));
                pending.remove(i);
                count--;
                changed = true;
            }
            return placeBeds(world, beds) || changed;
        }

        boolean hasPending() {
            return !pending.isEmpty() || beds.values().stream().anyMatch(bed -> isAttachment(bed.blockState) || hasBedPartner(bed, beds));
        }

        boolean hasUnplacedSlice(int minX, int minZ, int maxX, int maxZ) {
            if (!boundingBox.intersectsWith(minX, minZ, maxX, maxZ)) return false;
            int firstX = (Math.max(minX, boundingBox.minX) - 8) >> 4;
            int firstZ = (Math.max(minZ, boundingBox.minZ) - 8) >> 4;
            int lastX = (Math.min(maxX, boundingBox.maxX) - 8) >> 4;
            int lastZ = (Math.min(maxZ, boundingBox.maxZ) - 8) >> 4;
            for (int z = firstZ; z <= lastZ; z++) {
                for (int x = firstX; x <= lastX; x++) {
                    if (!placed.contains(columnKey((x << 4) + 8, (z << 4) + 8))) return true;
                }
            }
            for (BlockPos pos : beds.keySet()) {
                if (pos.getX() >= minX && pos.getX() <= maxX && pos.getZ() >= minZ && pos.getZ() <= maxZ) return true;
            }
            return false;
        }

        void addTerrain(FFDStructureBeard.Builder builder, FFDStructureBeard.Adjustment adjustment) {
            if (rigid) builder.piece(boundingBox, groundDelta, adjustment);
            Object[] junctionArray = junctions.elements();
            int junctionCount = junctions.size();
            for (int junctionIndex = 0; junctionIndex < junctionCount; junctionIndex++) {
                BlockPos junction = (BlockPos) junctionArray[junctionIndex];
                builder.junction(junction);
            }
        }

        public boolean tryPlace(WorldServer world, StructureBoundingBox bounds) {
            if (piece == null) {
                Element element = element();
                Context context = new Context(world, world::getHeight);
                piece = new Piece(element, context.template(element), rotation, origin);
            }
            if (piece.template instanceof FeatureTemplate && !bounds.isVecInside(origin)) return true;
            return placePiece(world, piece, bounds, false, seed, beds);
        }

        private Element element() {
            if (element == null) {
                if (pendingCode == FFDJigsawElementIds.DYNAMIC) {
                    element = readElement(new JsonParser().parse(pendingDefinition).getAsJsonObject(), 1, 0);
                    element.definitionText = pendingDefinition;
                    pendingDefinition = null;
                } else element = bundledElement(pendingCode);
            }
            return element;
        }
    }

    static final class ColumnHeights {
        private final IntBinaryOperator source;
        private Long2IntOpenHashMap cache;

        ColumnHeights(IntBinaryOperator source) {
            this.source = source;
        }

        int height(BlockPos position) {
            if (cache == null) cache = new Long2IntOpenHashMap();
            long key = columnKey(position.getX(), position.getZ());
            int height = cache.get(key);
            if (height == 0 && !cache.containsKey(key)) {
                height = source.applyAsInt(position.getX(), position.getZ());
                cache.put(key, height);
            }
            return height;
        }

        int projected(BlockPos position) {
            long key = columnKey(position.getX(), position.getZ());
            if (cache == null || !cache.containsKey(key))
                throw new IllegalArgumentException("Missing projected fluid column");
            return cache.get(key);
        }

        void clear() {
            if (cache != null) cache.clear();
        }
    }

    private static final class Context {
        private final WorldServer world;
        private final File templateDirectory;
        private final ColumnHeights heights;
        private final IntBinaryOperator projectedTerrain;
        private final CollisionSpace space;
        private final Map<ResourceLocation, Pool> pools = new Object2ObjectOpenHashMap<>();
        private final Map<ResourceLocation, Template> templates = new Object2ObjectOpenHashMap<>();
        private final Map<String, Template> preparedTemplates = new Object2ObjectOpenHashMap<>();
        private final Map<String, IBlockState> materials = new Object2ObjectOpenHashMap<>();
        private final Map<ResourceLocation, FFDStructureProcessors.Processor[]> bundledProcessors =
            new Object2ObjectOpenHashMap<>(4);
        private final Object2IntOpenHashMap<ResourceLocation> poolHeights = new Object2IntOpenHashMap<>();
        private Reference2ObjectOpenHashMap<Element, StructureBoundingBox[]> relativeBounds;
        private StructureBoundingBox trialBounds;
        private final ObjectArrayList<Piece> pieces = new ObjectArrayList<>();
        private final List<StructureComponent> externalPieces = new ObjectArrayList<>();
        private Map<ResourceLocation, ResourceLocation> aliases = Collections.emptyMap();
        private int villageMinX;
        private int villageMaxX;
        private int villageMinY;
        private int villageMaxYExclusive;
        private int villageMinZ;
        private int villageMaxZ;
        private boolean expandPieces;
        private int attempts;

        private Context(WorldServer world, IntBinaryOperator heights) {
            this.world = world;
            File directory = new File(world.getSaveHandler().getWorldDirectory(), "structures");
            templateDirectory = directory.isDirectory() ? directory : null;
            this.heights = new ColumnHeights(heights);
            poolHeights.defaultReturnValue(-1);
            IntBinaryOperator terrain = FFDStructureTerrain.projectedHeights(world);
            this.projectedTerrain = terrain == null ? world::getHeight : terrain;
            this.space = new CollisionSpace(null);
        }

        public int height(BlockPos position) {
            return heights.height(position);
        }

        private void expand(Template template, Rotation rotation, StructureBoundingBox bounds) {
            if (bounds.getYSize() > 16) return;
            int expansion = 0;
            for (Connector connector : connectors(template, rotation, BlockPos.ORIGIN, new Random(0L))) {
                if (!bounds.isVecInside(connector.position.offset(connector.front))) continue;
                expansion = Math.max(expansion, poolHeight(connector.pool));
                expansion = Math.max(expansion, poolHeight(pool(connector.pool).fallback));
            }
            if (expansion > 0) bounds.maxY = bounds.minY
                + Math.max(expansion + 1, bounds.getYSize() - 1);
        }

        private StructureBoundingBox relativeBounds(Element element, Template template, Rotation rotation) {
            if (relativeBounds == null) {
                relativeBounds = new Reference2ObjectOpenHashMap<>();
                trialBounds = new StructureBoundingBox(0, 0, 0, 0, 0, 0);
            }
            StructureBoundingBox[] rotated = relativeBounds.computeIfAbsent(element, k -> new StructureBoundingBox[FFDEnumValues.ROTATION_COUNT]);
            int index = rotation.ordinal();
            StructureBoundingBox bounds = rotated[index];
            if (bounds == null) {
                // Expansion examines the unshifted template's internal connectors, not the surrounding terrain.
                bounds = Piece.templateBounds(template, rotation, BlockPos.ORIGIN);
                if (expandPieces) expand(template, rotation, bounds);
                rotated[index] = bounds;
            }
            return bounds;
        }

        private boolean placeExternal(FFDVillageExtensions extensions, PieceWeight weight, PieceWeight toroQuestKeep,
                                      Piece parent, Connector source, BlockPos entrance, int depth, Random random) {
            if (weight == toroQuestKeep) {
                BlockPos projected = new BlockPos(entrance.getX(), height(entrance), entrance.getZ());
                StructureComponent keep = extensions.buildToroQuestKeep(projected, source.front, depth, random);
                if (keep == null || !fitsToroQuestKeep(keep.getBoundingBox())) return false;
                externalPieces.add(keep);
                space.occupied.add(keep.getBoundingBox());
                return true;
            }
            CollisionSpace childSpace = parent.childSpace(entrance);
            return extensions.build(weight, entrance, source.front, depth,
                childSpace.occupied, childSpace.enclosing, random, externalPieces);
        }

        @Nullable
        private Piece placeNative(Element element, Piece parent, Connector source, BlockPos entrance,
                                  Rotation[] rotations, Random random) {
            Template template = template(element);
            FFDEnumValues.shuffleRotations(rotations, random);
            boolean project = parent.element.terrainMatching || element.terrainMatching;
            boolean sampledHeight = false;
            int projectedHeight = 0;
            CollisionSpace childSpace = null;
            for (Rotation rotation : rotations) {
                StructureBoundingBox relative = null;
                for (Connector candidate : connectors(template, rotation, BlockPos.ORIGIN, random)) {
                    if (!source.canAttach(candidate)) continue;
                    if (++attempts > MAX_ATTEMPTS) throw new IllegalArgumentException("Jigsaw planning limit exceeded");
                    int targetLocalY = candidate.position.getY();
                    int originX = entrance.getX() - candidate.position.getX();
                    int originY = entrance.getY() - targetLocalY;
                    int originZ = entrance.getZ() - candidate.position.getZ();
                    if (project) {
                        if (!sampledHeight) {
                            projectedHeight = height(source.position);
                            sampledHeight = true;
                        }
                        originY = projectedHeight - targetLocalY;
                    }
                    if (relative == null) relative = relativeBounds(element, template, rotation);
                    trialBounds.minX = originX + relative.minX;
                    trialBounds.minY = originY + relative.minY;
                    trialBounds.minZ = originZ + relative.minZ;
                    trialBounds.maxX = originX + relative.maxX;
                    trialBounds.maxY = originY + relative.maxY;
                    trialBounds.maxZ = originZ + relative.maxZ;
                    if (childSpace == null) childSpace = parent.childSpace(entrance);
                    if (!fits(trialBounds, childSpace)) continue;

                    Piece placed = new Piece(element, template, rotation, new BlockPos(originX, originY, originZ),
                        new StructureBoundingBox(trialBounds));
                    acceptNative(placed, childSpace, parent, source, entrance, targetLocalY, projectedHeight);
                    return placed;
                }
            }
            return null;
        }

        private void acceptNative(Piece placed, CollisionSpace childSpace, Piece parent, Connector source,
                                  BlockPos entrance, int targetLocalY, int projectedHeight) {
            placed.space = childSpace;
            childSpace.occupied.add(placed.bounds);
            if (pieces.size() >= MAX_PIECES) throw new IllegalArgumentException("Jigsaw piece limit exceeded");
            pieces.add(placed);
            int sourceLocalY = source.position.getY() - parent.bounds.minY;
            int deltaY = sourceLocalY - targetLocalY + source.front.getFrontOffsetY();
            placed.groundDelta = placed.element.terrainMatching ? 1 : parent.groundDelta - deltaY;
            int junctionY = !parent.element.terrainMatching ? source.position.getY()
                : !placed.element.terrainMatching ? placed.bounds.minY + targetLocalY
                : projectedHeight + deltaY / 2;
            parent.junctions.add(new BlockPos(entrance.getX(),
                junctionY - sourceLocalY + parent.groundDelta, entrance.getZ()));
            placed.junctions.add(new BlockPos(source.position.getX(),
                junctionY - targetLocalY + placed.groundDelta, source.position.getZ()));
        }

        public int poolHeight(ResourceLocation id) {
            int height = poolHeights.getInt(id);
            if (height >= 0) return height;
            height = 0;
            for (Element element : pool(id).elements) {
                if (!element.isEmpty()) height = Math.max(height, template(element).getSize().getY());
            }
            poolHeights.put(id, height);
            return height;
        }

        public Pool pool(ResourceLocation id) {
            if (EMPTY.equals(id)) return Pool.EMPTY_POOL;
            return pools.computeIfAbsent(aliases.getOrDefault(id, id), key -> readPool(world, key));
        }

        public Template template(ResourceLocation id) {
            return templates.computeIfAbsent(id, key -> {
                Template template = readWorldTemplate(world, templateDirectory, key, materials);
                BlockPos size = template.getSize();
                if (size.getX() <= 0 || size.getY() <= 0 || size.getZ() <= 0
                        || size.getX() > 128 || size.getY() > 128 || size.getZ() > 128) {
                    throw new IllegalArgumentException("Missing or oversized jigsaw template " + key);
                }
                return template;
            });
        }

        public Template template(Element element) {
            if (element.feature != null) return new FeatureTemplate(element.feature);
            if (element.children.length != 0) {
                ObjectArrayList<Template> layers = new ObjectArrayList<>();
                for (Element child : element.children) {
                    if (!child.isEmpty()) layers.add(template(child));
                }
                if (layers.isEmpty()) throw new IllegalArgumentException("Empty structure template group");
                return new LayeredTemplate(layers);
            }
            Template prepared = preparedTemplates.get(element.templateKey);
            if (prepared == null) {
                prepared = new ProcessedTemplate(template(element.location),
                    FFDStructureProcessors.read(world, element.processors, bundledProcessors),
                    element.ignoreAir, element.terrainMatching, projectedTerrain);
                preparedTemplates.put(element.templateKey, prepared);
            }
            return prepared;
        }

        private void setVillageBounds(StructureBoundingBox root, int distance, int minY, int maxY) {
            int centerX = (root.minX + root.maxX) / 2;
            int centerY = root.minY + 1;
            int centerZ = (root.minZ + root.maxZ) / 2;
            villageMinX = centerX - distance;
            villageMaxX = centerX + distance;
            villageMinY = Math.max(minY, centerY - distance);
            villageMaxYExclusive = Math.min(maxY, centerY + distance + 1);
            villageMinZ = centerZ - distance;
            villageMaxZ = centerZ + distance;
        }

        public boolean withinVillageBounds(StructureBoundingBox bounds) {
            return bounds.minX >= villageMinX && bounds.maxX <= villageMaxX
                && bounds.minZ >= villageMinZ && bounds.maxZ <= villageMaxZ
                && bounds.minY >= villageMinY && bounds.maxY < villageMaxYExclusive;
        }

        public boolean fitsToroQuestKeep(StructureBoundingBox bounds) {
            if (!withinVillageBounds(bounds)) return false;
            Object[] otherArray = space.occupied.elements();
            int otherCount = space.occupied.size();
            for (int otherIndex = 0; otherIndex < otherCount; otherIndex++) {
                StructureBoundingBox other = (StructureBoundingBox) otherArray[otherIndex];
                if (bounds.intersectsWith(other.minX, other.minZ, other.maxX, other.maxZ)) return false;
            }
            return true;
        }

        public boolean fits(StructureBoundingBox bounds, CollisionSpace space) {
            if (!withinVillageBounds(bounds)) return false;
            if (space.enclosing != null && (bounds.minX < space.enclosing.minX || bounds.maxX > space.enclosing.maxX
                    || bounds.minY < space.enclosing.minY || bounds.maxY > space.enclosing.maxY
                    || bounds.minZ < space.enclosing.minZ || bounds.maxZ > space.enclosing.maxZ)) return false;
            // For integral boxes, a quarter-block inset of the candidate intersects the occupied volume
            // exactly when the two inclusive block bounds overlap.
            Object[] otherArray = space.occupied.elements();
            int otherCount = space.occupied.size();
            for (int otherIndex = 0; otherIndex < otherCount; otherIndex++) {
                StructureBoundingBox other = (StructureBoundingBox) otherArray[otherIndex];
                if (bounds.intersectsWith(other)) return false;
            }
            return true;
        }
    }

    private static final class ProcessedTemplate extends Template {
        private final Template source;
        private final FFDStructureProcessors.Processor[] processors;
        private final boolean capped;
        private final boolean ignoreAir;
        private final boolean terrainMatching;
        private final ColumnHeights projectedHeights;

        private ProcessedTemplate(Template source, FFDStructureProcessors.Processor[] processors,
                                  boolean ignoreAir, boolean terrainMatching, IntBinaryOperator terrain) {
            this.source = source;
            this.processors = processors;
            this.capped = FFDStructureProcessors.hasCapped(processors);
            this.ignoreAir = ignoreAir;
            this.terrainMatching = terrainMatching;
            this.projectedHeights = new ColumnHeights(terrain);
        }

        @Override
        public BlockPos getSize() {
            return source.getSize();
        }

        @Override
        public void addBlocksToWorld(@Nonnull World world, @Nonnull BlockPos position, ITemplateProcessor processor, @Nonnull PlacementSettings settings, int flags) {
            ITemplateProcessor prepared = prepareProcessor(world, position, processor, settings);
            if (terrainMatching) {
                placeProjected(world, position, prepared, settings, flags);
                return;
            }
            StructureBoundingBox bounds = settings.getBoundingBox();
            boolean checkSection = source instanceof LoadedTemplate && ((LoadedTemplate) source).trial
                    && TrialTemplatePlacement.standardWorld(world);
            source.addBlocksToWorld(world, position, (level, target, block) -> {
                if (bounds != null && !bounds.isVecInside(target)) return null;
                Template.BlockInfo result = prepared.processBlock(level, target, block);
                if (result != null && ignoreAir && result.blockState.getBlock() == Blocks.AIR) return null;
                if (result != null && result.blockState.getBlock() != Blocks.STRUCTURE_VOID) {
                    result = deferBed(target, result, settings);
                    if (result != null && (!checkSection
                            || TrialTemplatePlacement.needsSupportCheck(level, target, result.blockState))) {
                        prepareSupport(level, target, result.blockState);
                    }
                }
                if (result == null || result.blockState.getBlock() == Blocks.STRUCTURE_VOID) return null;
                IBlockState local = result.blockState.withRotation(inverse(settings.getRotation())).withMirror(settings.getMirror());
                return local == result.blockState ? result : new Template.BlockInfo(result.pos, local, result.tileentityData);
            }, settings.copy().setIgnoreEntities(true), flags);
            FFDJigsawEntities.place(world, source, position, settings);
        }

        public ITemplateProcessor prepareProcessor(World world, BlockPos origin, ITemplateProcessor processor,
                                                    PlacementSettings settings) {
            ITemplateProcessor regular = (level, target, block) -> {
                Template.BlockInfo result = processor == null ? block : processor.processBlock(level, target, block);
                if (result == null) return null;
                IBlockState transformed = result.blockState.withMirror(settings.getMirror()).withRotation(settings.getRotation());
                if (transformed != result.blockState) result = new Template.BlockInfo(result.pos, transformed, result.tileentityData);
                for (FFDStructureProcessors.Processor step : processors) {
                    result = step.apply(level, target, result);
                    if (result == null) break;
                }
                return result;
            };
            if (!capped) return regular;
            List<Template.BlockInfo> original = blocks(source);
            Template.BlockInfo[] processed = new Template.BlockInfo[original.size()];
            for (int i = 0; i < processed.length; i++) {
                Template.BlockInfo block = original.get(i);
                BlockPos target = origin.add(Template.transformedBlockPos(settings, block.pos));
                processed[i] = regular.processBlock(world, target, block);
            }
            FFDStructureProcessors.finalizeBlocks(processors, world, world.getSeed(), origin, settings, processed);
            Map<BlockPos, Template.BlockInfo> selected = new Object2ObjectOpenHashMap<>(processed.length);
            for (int index = 0; index < processed.length; index++) {
                Template.BlockInfo block = processed[index];
                if (block != null) selected.put(original.get(index).pos, block);
            }
            return (level, target, block) -> selected.get(block.pos);
        }

        public void placeProjected(World world, BlockPos origin, ITemplateProcessor processor,
                                    PlacementSettings settings, int flags) {
            projectedHeights.clear();
            Template projected = new Template();
            NBTTagCompound metadata = new NBTTagCompound();
            NBTTagList size = new NBTTagList();
            BlockPos dimensions = source.getSize();
            size.appendTag(new NBTTagInt(dimensions.getX()));
            size.appendTag(new NBTTagInt(dimensions.getY()));
            size.appendTag(new NBTTagInt(dimensions.getZ()));
            metadata.setTag("size", size);
            projected.read(metadata);
            List<Template.BlockInfo> selected = blocks(projected);
            StructureBoundingBox bounds = settings.getBoundingBox();
            for (Template.BlockInfo block : blocks(source)) {
                BlockPos target = origin.add(Template.transformedBlockPos(settings, block.pos));
                if (bounds != null && (target.getX() < bounds.minX || target.getX() > bounds.maxX
                        || target.getZ() < bounds.minZ || target.getZ() > bounds.maxZ)) continue;
                int height = projectedHeights.height(target);
                Template.BlockInfo result = processor.processBlock(world, target, block);
                if (result == null || result.blockState.getBlock() == Blocks.STRUCTURE_VOID
                        || ignoreAir && result.blockState.getBlock() == Blocks.AIR) continue;
                int projectedY = height - 1 + block.pos.getY();
                if (projectedY < FFDHeightHooks.minY(world) || projectedY >= FFDHeightHooks.maxYExclusive(world)) continue;
                BlockPos projectedPosition = new BlockPos(target.getX(), projectedY, target.getZ());
                if (bounds != null && !bounds.isVecInside(projectedPosition)) continue;
                result = deferBed(projectedPosition, result, settings);
                if (result == null) continue;
                prepareSupport(world, projectedPosition, result.blockState);
                selected.add(new Template.BlockInfo(new BlockPos(block.pos.getX(), projectedY - origin.getY(), block.pos.getZ()),
                        result.blockState.withRotation(inverse(settings.getRotation())).withMirror(settings.getMirror()),
                        result.tileentityData));
            }
            projected.addBlocksToWorld(world, origin, null, settings.copy().setIgnoreEntities(true), flags);
            FFDJigsawEntities.place(world, source, origin, settings);
        }
    }

    private static final class ExternalCandidate {
        private final StructureVillagePieces.PieceWeight weight;
        private final long remainder;
        private int copies;

        private ExternalCandidate(StructureVillagePieces.PieceWeight weight,
                                  int copies, long remainder) {
            this.weight = weight;
            this.copies = copies;
            this.remainder = remainder;
        }
    }

    private static final class LoadedTemplate extends Template {
        private final NBTTagList fluids;
        private final Map<Rotation, LocalConnectors> connectors = new EnumMap<>(Rotation.class);
        private final boolean trial;

        private LoadedTemplate(NBTTagList fluids, boolean trial) {
            this.fluids = fluids;
            this.trial = trial;
        }

        @Override
        public void addBlocksToWorld(@Nonnull World world, @Nonnull BlockPos origin, ITemplateProcessor processor,
                                     @Nonnull PlacementSettings settings, int flags) {
            if (trial && processor != null && settings.getIgnoreEntities() && flags == 2
                    && getSize().getX() > 0 && getSize().getY() > 0 && getSize().getZ() > 0) {
                TrialTemplatePlacement.place(world, blocks(this), origin, processor, settings, flags);
            } else {
                super.addBlocksToWorld(world, origin, processor, settings, flags);
            }
        }

        synchronized LocalConnectors connectors(Rotation rotation) {
            LocalConnectors cached = connectors.get(rotation);
            if (cached != null) return cached;
            LocalConnectors local = connectors.get(Rotation.NONE);
            if (local == null) {
                local = new LocalConnectors(readConnectors(this, Rotation.NONE));
                connectors.put(Rotation.NONE, local);
            }
            if (rotation == Rotation.NONE) return local;
            LocalConnectors rotated = local.local.length == 0 ? local : new LocalConnectors(local, rotation);
            connectors.put(rotation, rotated);
            return rotated;
        }
    }

    private static final class Pool {
        private static final Pool EMPTY_POOL = new Pool(EMPTY, Element.NO_CHILDREN, 0);
        private final ResourceLocation fallback;
        private final Element[] elements;
        private final int totalWeight;

        private Pool(ResourceLocation fallback, Element[] elements, int totalWeight) {
            this.fallback = fallback;
            this.elements = elements;
            this.totalWeight = totalWeight;
        }

        public void appendShuffled(ObjectArrayList<Element> choices, Random random) {
            int start = choices.size();
            choices.ensureCapacity(start + totalWeight);
            for (Element element : elements) {
                for (int index = 0; index < element.weight; index++) choices.add(element);
            }
            Object[] array = choices.elements();
            // Shuffle only this pool's appended suffix, in the same order as Collections.shuffle.
            for (int remaining = choices.size() - start; remaining > 1; remaining--) {
                int last = start + remaining - 1;
                int selected = start + random.nextInt(remaining);
                Object element = array[last];
                array[last] = array[selected];
                array[selected] = element;
            }
        }

        public Element random(Random random) {
            if (totalWeight == 0) return null;
            int selected = random.nextInt(totalWeight);
            for (Element element : elements) {
                selected -= element.weight;
                if (selected < 0) return element;
            }
            throw new IllegalStateException("Invalid jigsaw pool weight");
        }
    }

    private static final class Element {
        private static final Element[] NO_CHILDREN = new Element[0];
        private final String templateKey;
        private final ResourceLocation location;
        private final int weight;
        private final JsonElement processors;
        private final boolean ignoreAir;
        private final Element[] children;
        private final boolean terrainMatching;
        private final ResourceLocation feature;
        private final JsonObject definition;
        private final short code;
        private volatile String definitionText;
        private StructureVillagePieces.PieceWeight external;

        private Element(ResourceLocation location, int weight, JsonElement processors, boolean ignoreAir,
                        Element[] children, boolean terrainMatching, ResourceLocation feature, JsonObject definition,
                        short code) {
            this.location = location;
            this.templateKey = location == null ? null : location + "/" + ignoreAir + "/" + processors + "/" + terrainMatching;
            this.weight = weight;
            this.processors = processors;
            this.ignoreAir = ignoreAir;
            this.children = children;
            this.terrainMatching = terrainMatching;
            this.feature = feature;
            this.definition = definition;
            this.code = code;
        }

        public static Element external(StructureVillagePieces.PieceWeight weight) {
            Element result = new Element(null, 1, null, false, NO_CHILDREN, false, null, new JsonObject(),
                FFDJigsawElementIds.DYNAMIC);
            result.external = weight;
            return result;
        }

        public boolean isEmpty() {
            return location == null && feature == null && external == null && children.length == 0;
        }

        private void write(NBTTagCompound tag) {
            if (code != FFDJigsawElementIds.DYNAMIC) {
                tag.setShort("Element", code);
            } else {
                String serialized = definitionText;
                if (serialized == null) {
                    serialized = definition.toString();
                    definitionText = serialized;
                }
                tag.setString("Element", serialized);
            }
        }
    }

    private static final class CollisionSpace {
        private final StructureBoundingBox enclosing;
        private final ObjectArrayList<StructureBoundingBox> occupied = new ObjectArrayList<>();

        private CollisionSpace(StructureBoundingBox enclosing) {
            this.enclosing = enclosing;
        }
    }

    static final class LocalConnectors {
        private static final Comparator<Connector> PRIORITY =
            (left, right) -> Integer.compare(right.selectionPriority, left.selectionPriority);
        private final Connector[] local;
        private final boolean uniform;

        LocalConnectors(List<Connector> connectors) {
            local = connectors.toArray(new Connector[0]);
            int index = 1;
            while (index < local.length && local[index].selectionPriority == local[0].selectionPriority) index++;
            uniform = index >= local.length;
        }

        private LocalConnectors(LocalConnectors source, Rotation rotation) {
            local = new Connector[source.local.length];
            uniform = source.uniform;
            PlacementSettings settings = new PlacementSettings().setRotation(rotation);
            for (int i = 0; i < local.length; i++) {
                Connector original = source.local[i];
                local[i] = new Connector(Template.transformedBlockPos(settings, original.position), original, rotation);
            }
        }

        private static void order(Connector[] shuffled) {
            int moves = 0;
            for (int index = 1; index < shuffled.length; index++) {
                Connector next = shuffled[index];
                if (shuffled[index - 1].selectionPriority >= next.selectionPriority) continue;
                if (shuffled.length > 64 || ++moves > 4) {
                    Arrays.sort(shuffled, PRIORITY);
                    return;
                }
                int at = index - 1;
                while (at > 0 && shuffled[at - 1].selectionPriority < next.selectionPriority) at--;
                System.arraycopy(shuffled, at, shuffled, at + 1, index - at);
                shuffled[at] = next;
            }
        }

        Connector[] shuffled(BlockPos origin, Random random) {
            Connector[] result = local.clone();
            for (int i = result.length; i > 1; i--) {
                int j = random.nextInt(i);
                Connector last = result[i - 1];
                result[i - 1] = result[j];
                result[j] = last;
            }
            if (!uniform) order(result);
            if (!BlockPos.ORIGIN.equals(origin)) {
                for (int index = 0; index < result.length; index++) {
                    Connector connector = result[index];
                    result[index] = new Connector(origin.add(connector.position), connector, Rotation.NONE);
                }
            }
            return result;
        }
    }

    private static final class Piece {
        private final Element element;
        private final Template template;
        private final Rotation rotation;
        private final BlockPos origin;
        private final StructureBoundingBox bounds;
        private CollisionSpace space;
        private CollisionSpace inside;
        private int groundDelta = 1;
        private final ObjectArrayList<BlockPos> junctions = new ObjectArrayList<>();

        private Piece(Element element, Template template, Rotation rotation, BlockPos origin) {
            this(element, template, rotation, origin, templateBounds(template, rotation, origin));
        }

        private Piece(Element element, Template template, Rotation rotation, BlockPos origin, StructureBoundingBox bounds) {
            this.element = element;
            this.template = template;
            this.rotation = rotation;
            this.origin = origin;
            this.bounds = bounds;
        }

        private static StructureBoundingBox templateBounds(Template template, Rotation rotation, BlockPos origin) {
            PlacementSettings settings = new PlacementSettings().setRotation(rotation).setMirror(Mirror.NONE);
            BlockPos corner = origin.add(Template.transformedBlockPos(settings, template.getSize().add(-1, -1, -1)));
            return new StructureBoundingBox(Math.min(origin.getX(), corner.getX()), Math.min(origin.getY(), corner.getY()),
                    Math.min(origin.getZ(), corner.getZ()), Math.max(origin.getX(), corner.getX()),
                    Math.max(origin.getY(), corner.getY()), Math.max(origin.getZ(), corner.getZ()));
        }

        public Connector[] connectors(Random random) {
            return FFDJigsawPlacement.connectors(template, rotation, origin, random);
        }

        public CollisionSpace childSpace(BlockPos entrance) {
            if (!bounds.isVecInside(entrance)) return space;
            if (inside == null) inside = new CollisionSpace(bounds);
            return inside;
        }
    }

    static final class Connector {
        final BlockPos position;
        private final EnumFacing front;
        private final EnumFacing top;
        private final ResourceLocation name;
        private final ResourceLocation target;
        private final ResourceLocation pool;
        private final boolean aligned;
        private final String finalState;
        private final int selectionPriority;
        final int placementPriority;

        Connector(BlockPos position, BlockJigsaw.Orientation orientation, NBTTagCompound data) {
            this(position, orientation, data, false);
        }

        private Connector(BlockPos position, BlockJigsaw.Orientation orientation, NBTTagCompound data, boolean wildcard) {
            this.position = position;
            front = orientation.front;
            top = orientation.top;
            name = wildcard ? null : identifier(data, "name");
            target = identifier(data, "target");
            pool = identifier(data, "pool");
            aligned = data.hasKey("joint", 8) ? "aligned".equals(data.getString("joint")) : front.getAxis() != EnumFacing.Axis.Y;
            finalState = data.hasKey("final_state", 8) ? data.getString("final_state") : "minecraft:air";
            selectionPriority = data.getInteger("selection_priority");
            placementPriority = data.getInteger("placement_priority");
        }

        private Connector(BlockPos position, Connector local, Rotation rotation) {
            this.position = position;
            front = rotation == Rotation.NONE ? local.front : rotation.rotate(local.front);
            top = rotation == Rotation.NONE ? local.top : rotation.rotate(local.top);
            name = local.name;
            target = local.target;
            pool = local.pool;
            aligned = local.aligned;
            finalState = local.finalState;
            selectionPriority = local.selectionPriority;
            placementPriority = local.placementPriority;
        }

        public boolean canAttach(Connector other) {
            return front == other.front.getOpposite() && (!aligned || top == other.top)
                    && (other.name == null || target.equals(other.name));
        }

        public static ResourceLocation identifier(NBTTagCompound data, String key) {
            return data.hasKey(key, 8) && !data.getString(key).isEmpty() ? new ResourceLocation(data.getString(key)) : EMPTY;
        }
    }

    private static final class Expansion {
        private final Piece parent;
        private final int depth;
        private final int priority;
        private final long order;

        private Expansion(Piece parent, int depth, int priority, long order) {
            this.parent = parent;
            this.depth = depth;
            this.priority = priority;
            this.order = order;
        }
    }
}
