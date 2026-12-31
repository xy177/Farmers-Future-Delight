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
import net.minecraft.util.math.AxisAlignedBB;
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
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.block.BlockJigsaw;
import xy177.farmersfuturedelight.common.tile.TileEntityJigsaw;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nullable;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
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
        Context context = new Context(world, position, heights);
        context.aliases = aliases;
        context.minY = minY;
        context.maxY = maxY;
        Pool starting = context.pool(pool);
        Rotation rotation = Rotation.values()[random.nextInt(4)];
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
        root = new Piece(rootElement, rootTemplate, rotation,
                anchor == null ? position : position.subtract(anchor.position.subtract(position)));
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
        context.center = new BlockPos((root.bounds.minX + root.bounds.maxX) / 2,
                root.bounds.minY + 1, (root.bounds.minZ + root.bounds.maxZ) / 2);
        context.maxDistance = maxDistance;
        context.space.occupied.add(root.bounds);
        context.pieces.add(root);
        ObjectHeapPriorityQueue<Expansion> queue = new ObjectHeapPriorityQueue<>(Comparator
                .comparingInt((Expansion expansion) -> expansion.priority).reversed()
                .thenComparingLong(expansion -> expansion.order));
        long sequence = 0;
        if (levels > 0) queue.enqueue(new Expansion(root, 0, 0, sequence++));
        PieceWeight toroQuestKeep = extensions == null ? null : extensions.toroQuestKeep();
        while (!queue.isEmpty()) {
            Expansion expansion = queue.dequeue();
            for (Connector source : expansion.parent.connectors(random)) {
            if (EMPTY.equals(source.pool)) continue;
            Pool choices = context.pool(source.pool);
            ObjectArrayList<Element> elements = expansion.depth == levels ? new ObjectArrayList<>() : choices.shuffled(random);
            if (extensions != null && expansion.depth < levels
                    && source.pool.getResourcePath().endsWith("/houses")) {
                appendExternalCandidates(elements, extensions.available(), source.pool, random);
                Collections.shuffle(elements, random);
            }
            if (toroQuestKeep != null && expansion.parent.space == context.space
                    && source.front.getAxis() != EnumFacing.Axis.Y
                    && source.pool.getResourcePath().endsWith("/streets")
                    && !expansion.parent.bounds.isVecInside(source.position.offset(source.front))) {
                elements.add(Element.external(toroQuestKeep));
            }
            elements.addAll(context.pool(choices.fallback).shuffled(random));
            boolean accepted = false;
            Object[] elementArray = elements.elements();
            int elementCount = elements.size();
            for (int elementIndex = 0; elementIndex < elementCount; elementIndex++) {
                Element element = (Element) elementArray[elementIndex];
                if (element.external != null) {
                    if (element.external == toroQuestKeep) {
                        BlockPos entrance = source.position.offset(source.front);
                        entrance = new BlockPos(entrance.getX(), context.height(entrance), entrance.getZ());
                        StructureComponent keep = extensions.buildToroQuestKeep(entrance, source.front,
                                expansion.depth + 1, random);
                        if (keep == null || !context.fitsToroQuestKeep(keep.getBoundingBox())) continue;
                        context.externalPieces.add(keep);
                        context.space.occupied.add(keep.getBoundingBox());
                        toroQuestKeep = null;
                        accepted = true;
                        break;
                    }
                    CollisionSpace space = expansion.parent.childSpace(source);
                    ObjectArrayList<StructureBoundingBox> occupied = new ObjectArrayList<>(space.occupied);
                    List<StructureComponent> additions = extensions.build(element.external,
                            source.position.offset(source.front), source.front,
                            expansion.depth + 1, occupied, space.enclosing, random);
                    if (additions.isEmpty()) continue;
                    context.externalPieces.addAll(additions);
                    Object[] added = additions instanceof ObjectArrayList ? ((ObjectArrayList<?>) additions).elements() : null;
                    for (int i = 0, count = additions.size(); i < count; i++) {
                        StructureComponent addition = added == null ? additions.get(i) : (StructureComponent) added[i];
                        space.occupied.add(addition.getBoundingBox());
                    }
                    accepted = true;
                    break;
                }
                if (element.isEmpty()) break;
                Template template = context.template(element);
                Rotation[] rotations = Rotation.values();
                Collections.shuffle(ObjectArrayList.wrap(rotations), random);
                for (Rotation candidateRotation : rotations) {
                    for (Connector candidate : connectors(template, candidateRotation, BlockPos.ORIGIN, random)) {
                        if (!source.canAttach(candidate)) continue;
                        if (++context.attempts > MAX_ATTEMPTS) throw new IllegalArgumentException("Jigsaw planning limit exceeded");
                        BlockPos origin = source.position.offset(source.front)
                                .subtract(candidate.position);
                        if (expansion.parent.element.terrainMatching || element.terrainMatching) {
                            origin = new BlockPos(origin.getX(), context.height(source.position)
                                    - candidate.position.getY(), origin.getZ());
                        }
                        Piece placed = new Piece(element, template, candidateRotation, origin);
                        if (expandPieces) context.expand(placed);
                        CollisionSpace space = expansion.parent.childSpace(source);
                        if (!context.fits(placed, space)) continue;
                        placed.space = space;
                        space.occupied.add(placed.bounds);
                        if (context.pieces.size() >= MAX_PIECES) throw new IllegalArgumentException("Jigsaw piece limit exceeded");
                        context.pieces.add(placed);
                        int sourceLocalY = source.position.getY() - expansion.parent.bounds.minY;
                        int targetLocalY = candidate.position.getY();
                        int deltaY = sourceLocalY - targetLocalY + source.front.getFrontOffsetY();
                        placed.groundDelta = element.terrainMatching ? 1 : expansion.parent.groundDelta - deltaY;
                        int junctionY = !expansion.parent.element.terrainMatching ? source.position.getY()
                                : !element.terrainMatching ? placed.bounds.minY + targetLocalY
                                : context.height(source.position) + deltaY / 2;
                        BlockPos nextPosition = source.position.offset(source.front);
                        expansion.parent.junctions.add(new BlockPos(nextPosition.getX(),
                                junctionY - sourceLocalY + expansion.parent.groundDelta, nextPosition.getZ()));
                        placed.junctions.add(new BlockPos(source.position.getX(),
                                junctionY - targetLocalY + placed.groundDelta, source.position.getZ()));
                        if (expansion.depth + 1 <= levels) {
                            queue.enqueue(new Expansion(placed, expansion.depth + 1, source.placementPriority, sequence++));
                        }
                        accepted = true;
                        break;
                    }
                    if (accepted) break;
                }
                if (accepted) break;
            }
            }
        }
        return new Plan(context.pieces, context.externalPieces);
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
        Collections.sort(candidates, (left, right) -> {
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
            Element[] elements = new Element[count];
            int totalWeight = 0;
            for (int i = 0; i < count; i++) {
                JsonObject weighted = entries.get(i).getAsJsonObject();
                int weight = weighted.get("weight").getAsInt();
                if (weight < 1 || weight > 150 || (totalWeight += weight) > 8192)
                    throw new IllegalArgumentException("Invalid pool weight " + id);
                elements[i] = readElement(weighted.getAsJsonObject("element"), weight, 0);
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
        PlacementSettings settings = new BedPlacement(beds).setRotation(piece.rotation)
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
                JsonElement element = elements.get(i);
                JsonObject child = new JsonParser().parse(element.toString()).getAsJsonObject();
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
            "terrain_matching".equals(projection), feature, definition);
    }

    private static final class BedPlacement extends PlacementSettings {
        private final Map<BlockPos, Template.BlockInfo> beds;

        private BedPlacement(Map<BlockPos, Template.BlockInfo> beds) {
            this.beds = beds;
        }
    }

    @SuppressWarnings("unchecked")
    static List<Template.BlockInfo> blocks(Template template) {
        try {
            return (List<Template.BlockInfo>) TemplateFields.BLOCKS.get(primary(template));
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException("Cannot inspect structure template blocks", exception);
        }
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
            return templates.computeIfAbsent(id, key -> {
                try {
                    File directory = new File((String) TemplateFields.FOLDER.get(manager));
                    return loadTemplate(null, templateFile(null, directory, key), key);
                } catch (IllegalAccessException exception) {
                    throw new IllegalStateException("Cannot read structure template directory", exception);
                }
            });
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
                LoadedTemplate template = new LoadedTemplate(data.getTagList("ffd_contained_fluids", 10));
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

    private static final class TemplateFields {
        static final Field BLOCKS = ObfuscationReflectionHelper.findField(Template.class, "field_186270_a");
        static final Field FOLDER = ObfuscationReflectionHelper.findField(TemplateManager.class, "field_186241_b");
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
        public void addBlocksToWorld(World world, BlockPos position, ITemplateProcessor processor, PlacementSettings settings, int flags) {
            StructureBoundingBox bounds = settings.getBoundingBox();
            if (bounds == null || bounds.isVecInside(position)) {
                FFDJigsawFeatures.place(world, feature, position, settings.getRandom(position));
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
        public void addBlocksToWorld(World world, BlockPos position, ITemplateProcessor processor, PlacementSettings settings, int flags) {
            Object[] layerArray = layers.elements();
            int layerCount = layers.size();
            for (int layerIndex = 0; layerIndex < layerCount; layerIndex++) {
                Template layer = (Template) layerArray[layerIndex];
                layer.addBlocksToWorld(world, position, processor, settings, flags);
            }
        }
    }

    public static final class SavedPiece extends StructureComponent {
        private String definition;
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
            this.definition = piece.element.definition.toString();
            this.origin = piece.origin;
            this.rotation = piece.rotation;
            this.seed = seed;
            this.boundingBox = piece.bounds;
            this.groundDelta = piece.groundDelta;
            this.rigid = !piece.element.terrainMatching;
            this.junctions.addAll(piece.junctions);
        }

        @Override
        protected void writeStructureToNBT(NBTTagCompound tag) {
            tag.setString("Element", definition);
            tag.setLong("Origin", origin.toLong());
            tag.setString("Rotation", rotation.name());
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
        protected void readStructureFromNBT(NBTTagCompound tag, TemplateManager manager) {
            definition = tag.getString("Element");
            if (definition.length() > 1048576) throw new IllegalArgumentException("Oversized saved jigsaw element");
            origin = BlockPos.fromLong(tag.getLong("Origin"));
            rotation = Rotation.valueOf(tag.getString("Rotation"));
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
        public boolean addComponentParts(World world, Random random, StructureBoundingBox bounds) {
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
                Element element = readElement(new JsonParser().parse(definition).getAsJsonObject(), 1, 0);
                Context context = new Context(world, origin, world::getHeight);
                piece = new Piece(element, context.template(element), rotation, origin);
            }
            if (piece.template instanceof FeatureTemplate && !bounds.isVecInside(origin)) return true;
            return placePiece(world, piece, bounds, false, seed, beds);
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
        private BlockPos center;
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
        private final ObjectArrayList<Piece> pieces = new ObjectArrayList<>();
        private final List<StructureComponent> externalPieces = new ObjectArrayList<>();
        private Map<ResourceLocation, ResourceLocation> aliases = Collections.emptyMap();
        private int minY;
        private int maxY;
        private int maxDistance = MAX_DISTANCE;
        private int attempts;

        private Context(WorldServer world, BlockPos center, IntBinaryOperator heights) {
            this.world = world;
            File directory = new File(world.getSaveHandler().getWorldDirectory(), "structures");
            templateDirectory = directory.isDirectory() ? directory : null;
            this.center = center;
            this.heights = new ColumnHeights(heights);
            poolHeights.defaultReturnValue(-1);
            IntBinaryOperator terrain = FFDStructureTerrain.projectedHeights(world);
            this.projectedTerrain = terrain == null ? world::getHeight : terrain;
            this.space = new CollisionSpace(null);
        }

        public int height(BlockPos position) {
            return heights.height(position);
        }

        public void expand(Piece piece) {
            if (piece.bounds.getYSize() > 16) return;
            int expansion = 0;
            for (Connector connector : piece.connectors(new Random(0L))) {
                if (!piece.bounds.isVecInside(connector.position.offset(connector.front))) continue;
                expansion = Math.max(expansion, poolHeight(connector.pool));
                expansion = Math.max(expansion, poolHeight(pool(connector.pool).fallback));
            }
            if (expansion > 0) piece.bounds.maxY = piece.bounds.minY
                    + Math.max(expansion + 1, piece.bounds.getYSize() - 1);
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

        public boolean withinVillageBounds(StructureBoundingBox bounds) {
            return bounds.minX >= center.getX() - maxDistance && bounds.maxX <= center.getX() + maxDistance
                    && bounds.minZ >= center.getZ() - maxDistance && bounds.maxZ <= center.getZ() + maxDistance
                    && bounds.minY >= Math.max(minY, center.getY() - maxDistance)
                    && bounds.maxY < Math.min(maxY, center.getY() + maxDistance + 1);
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

        public boolean fits(Piece piece, CollisionSpace space) {
            StructureBoundingBox bounds = piece.bounds;
            if (!withinVillageBounds(bounds)) return false;
            AxisAlignedBB candidate = new AxisAlignedBB(bounds.minX + 0.25D, bounds.minY + 0.25D, bounds.minZ + 0.25D,
                    bounds.maxX + 0.75D, bounds.maxY + 0.75D, bounds.maxZ + 0.75D);
            if (space.enclosing != null && (bounds.minX < space.enclosing.minX || bounds.maxX > space.enclosing.maxX
                    || bounds.minY < space.enclosing.minY || bounds.maxY > space.enclosing.maxY
                    || bounds.minZ < space.enclosing.minZ || bounds.maxZ > space.enclosing.maxZ)) return false;
            Object[] otherArray = space.occupied.elements();
            int otherCount = space.occupied.size();
            for (int otherIndex = 0; otherIndex < otherCount; otherIndex++) {
                StructureBoundingBox other = (StructureBoundingBox) otherArray[otherIndex];
                if (candidate.intersects(new AxisAlignedBB(other.minX, other.minY, other.minZ,
                        other.maxX + 1.0D, other.maxY + 1.0D, other.maxZ + 1.0D))) return false;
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
        public void addBlocksToWorld(World world, BlockPos position, ITemplateProcessor processor, PlacementSettings settings, int flags) {
            ITemplateProcessor prepared = prepareProcessor(world, position, processor, settings);
            if (terrainMatching) {
                placeProjected(world, position, prepared, settings, flags);
                return;
            }
            StructureBoundingBox bounds = settings.getBoundingBox();
            source.addBlocksToWorld(world, position, (level, target, block) -> {
                if (bounds != null && !bounds.isVecInside(target)) return null;
                Template.BlockInfo result = prepared.processBlock(level, target, block);
                if (result != null && ignoreAir && result.blockState.getBlock() == Blocks.AIR) return null;
                if (result != null && result.blockState.getBlock() != Blocks.STRUCTURE_VOID) {
                    result = deferBed(target, result, settings);
                    if (result != null) prepareSupport(level, target, result.blockState);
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
            FFDStructureProcessors.finalizeBlocks(processors, world, origin, settings, processed);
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

        private LoadedTemplate(NBTTagList fluids) {
            this.fluids = fluids;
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

        public ObjectArrayList<Element> shuffled(Random random) {
            ObjectArrayList<Element> choices = new ObjectArrayList<>(totalWeight);
            for (Element element : elements) {
                for (int index = 0; index < element.weight; index++) choices.add(element);
            }
            Collections.shuffle(choices, random);
            return choices;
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
        private StructureVillagePieces.PieceWeight external;

        private Element(ResourceLocation location, int weight, JsonElement processors, boolean ignoreAir,
                        Element[] children, boolean terrainMatching, ResourceLocation feature, JsonObject definition) {
            this.location = location;
            this.templateKey = location == null ? null : location + "/" + ignoreAir + "/" + processors + "/" + terrainMatching;
            this.weight = weight;
            this.processors = processors;
            this.ignoreAir = ignoreAir;
            this.children = children;
            this.terrainMatching = terrainMatching;
            this.feature = feature;
            this.definition = definition;
        }

        public boolean isEmpty() {
            return location == null && feature == null && external == null && children.length == 0;
        }

        public static Element external(StructureVillagePieces.PieceWeight weight) {
            Element result = new Element(null, 1, null, false, NO_CHILDREN, false, null, new JsonObject());
            result.external = weight;
            return result;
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
            this.element = element;
            this.template = template;
            this.rotation = rotation;
            this.origin = origin;
            BlockPos corner = origin.add(Template.transformedBlockPos(settings(), template.getSize().add(-1, -1, -1)));
            bounds = new StructureBoundingBox(Math.min(origin.getX(), corner.getX()), Math.min(origin.getY(), corner.getY()),
                    Math.min(origin.getZ(), corner.getZ()), Math.max(origin.getX(), corner.getX()),
                    Math.max(origin.getY(), corner.getY()), Math.max(origin.getZ(), corner.getZ()));
        }

        public PlacementSettings settings() {
            return new PlacementSettings().setRotation(rotation).setMirror(Mirror.NONE);
        }

        public Connector[] connectors(Random random) {
            return FFDJigsawPlacement.connectors(template, rotation, origin, random);
        }

        public CollisionSpace childSpace(Connector connector) {
            if (!bounds.isVecInside(connector.position.offset(connector.front))) return space;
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
