package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockGravel;
import net.minecraft.block.BlockSand;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureStart;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraft.world.gen.structure.template.TemplateManager;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDCompat;
import xy177.farmersfuturedelight.common.FFDEnumValues;
import xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDEntities;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge.Height;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class FFDOceanPlans {
    public static final String CHEST_LOOT = "farmers_future_delight:ocean_chest";
    public static final String DROWNED = "farmers_future_delight:ocean_drowned";
    public static final String NOTIFY = "farmers_future_delight:ocean_notify";
    public static final String BLOCK_ADDED = "farmers_future_delight:ocean_block_added";
    private static final EnumFacing[] HORIZONTAL = EnumFacing.Plane.HORIZONTAL.facings();
    private static final String BRUSHABLE = "farmers_future_delight:brushable_block";

    public enum Kind {
        SHIPWRECK(FFDStructureQueries.SHIPWRECK, MapGenFFDShipwreck.SALT, MapGenFFDShipwreck.SPACING, MapGenFFDShipwreck.SEPARATION),
        RUIN(FFDStructureQueries.OCEAN_RUIN, MapGenFFDOceanRuin.SALT, MapGenFFDOceanRuin.SPACING, MapGenFFDOceanRuin.SEPARATION),
        BURIED_TREASURE(FFDStructureQueries.TREASURE, MapGenFFDBuriedTreasure.SALT, 0, 0);

        private final String type;
        private final int salt, spacing, separation;
        Kind(String type, int salt, int spacing, int separation) {
            this.type = type;
            this.salt = salt;
            this.spacing = spacing;
            this.separation = separation;
        }
        public String type() { return type; }
    }

    @FunctionalInterface
    public interface SourceConsumer { void accept(int chunkX, int chunkZ); }

    public static final class Bounds {
        private final int readMinX, readMinZ, readMaxX, readMaxZ;
        private final int writeMinX, writeMinZ, writeMaxX, writeMaxZ;

        private Bounds(Footprint read, Footprint write) {
            readMinX = read.minX >> 4;
            readMinZ = read.minZ >> 4;
            readMaxX = read.maxX >> 4;
            readMaxZ = read.maxZ >> 4;
            writeMinX = write.minX >> 4;
            writeMinZ = write.minZ >> 4;
            writeMaxX = write.maxX >> 4;
            writeMaxZ = write.maxZ >> 4;
        }

        public int readMinX() { return readMinX; }
        public int readMinZ() { return readMinZ; }
        public int readMaxX() { return readMaxX; }
        public int readMaxZ() { return readMaxZ; }
        public int writeMinX() { return writeMinX; }
        public int writeMinZ() { return writeMinZ; }
        public int writeMaxX() { return writeMaxX; }
        public int writeMaxZ() { return writeMaxZ; }
    }

    private final Thread owner = Thread.currentThread();
    private final long seed, seedX, seedZ;
    private final boolean features, shipwrecks, drowned;
    private final int seaLevel;
    private final TemplateManager manager;
    private final Bounds shipBounds, ruinBounds;
    private static final Bounds BURIED_BOUNDS = new Bounds(new Footprint(5, 5, 13, 13),
            new Footprint(7, 7, 11, 11));
    private final Reference2ObjectOpenHashMap<Template, FrozenTemplate> templates = new Reference2ObjectOpenHashMap<>();

    public static FFDOceanPlans capture(WorldServer world) {
        if (!world.isCallingFromMinecraftThread()) throw new IllegalStateException("Ocean capture requires the world thread");
        return new FFDOceanPlans(world);
    }

    private FFDOceanPlans(WorldServer world) {
        seed = world.getSeed();
        Random random = new Random(seed);
        seedX = random.nextLong();
        seedZ = random.nextLong();
        features = world.provider.getDimension() == 0 && world.getWorldInfo().isMapFeaturesEnabled();
        shipwrecks = features && FFDCompat.shouldGenerateShipwreck();
        drowned = features && FFDEntities.isDrownedEnabled();
        seaLevel = world.getSeaLevel();
        manager = world.getSaveHandler().getStructureTemplateManager();
        shipBounds = shipwrecks ? shipBounds(manager) : BURIED_BOUNDS;
        ruinBounds = features ? ruinBounds(manager) : BURIED_BOUNDS;
    }

    public boolean enabled(Kind kind) { return kind == Kind.SHIPWRECK ? shipwrecks : features; }

    public Bounds bounds(Kind kind) {
        switch (kind) {
            case SHIPWRECK: return shipBounds;
            case RUIN: return ruinBounds;
            default: return BURIED_BOUNDS;
        }
    }

    public boolean candidate(Kind kind, int chunkX, int chunkZ) {
        if (!enabled(kind)) return false;
        if (kind == Kind.BURIED_TREASURE) {
            return MapGenFFDBuriedTreasure.candidate(seed, chunkX, chunkZ, new Random(0));
        }
        return regionCandidate(kind, Math.floorDiv(chunkX, kind.spacing), Math.floorDiv(chunkZ, kind.spacing))
                == ChunkPos.asLong(chunkX, chunkZ);
    }

    public boolean candidate(Kind kind, int chunkX, int chunkZ, Biome biome) {
        return candidate(kind, chunkX, chunkZ) && suitable(kind, biome);
    }

    private static boolean suitable(Kind kind, Biome biome) {
        switch (kind) {
            case SHIPWRECK: return FFDOceanStructures.isOcean(biome) || FFDOceanStructures.isBeach(biome);
            case RUIN: return FFDOceanStructures.isOcean(biome);
            default: return FFDOceanStructures.isBeach(biome);
        }
    }

    private long regionCandidate(Kind kind, int regionX, int regionZ) {
        return FFDSpacedStructure.placement(seed, regionX, regionZ, kind.spacing, kind.spacing - kind.separation, kind.salt);
    }

    public void sources(Kind kind, int targetX, int targetZ, SourceConsumer out) {
        if (!enabled(kind)) return;
        Bounds bounds = bounds(kind);
        int minX = targetX - bounds.writeMaxX, maxX = targetX - bounds.writeMinX;
        int minZ = targetZ - bounds.writeMaxZ, maxZ = targetZ - bounds.writeMinZ;
        if (kind == Kind.BURIED_TREASURE) {
            Random random = new Random(0);
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (MapGenFFDBuriedTreasure.candidate(seed, x, z, random)) out.accept(x, z);
                }
            }
            return;
        }
        for (int rx = Math.floorDiv(minX, kind.spacing), endX = Math.floorDiv(maxX, kind.spacing); rx <= endX; rx++) {
            for (int rz = Math.floorDiv(minZ, kind.spacing), endZ = Math.floorDiv(maxZ, kind.spacing); rz <= endZ; rz++) {
                long candidate = regionCandidate(kind, rx, rz);
                int x = (int) candidate, z = (int) (candidate >> 32);
                if (x >= minX && x <= maxX && z >= minZ && z <= maxZ) out.accept(x, z);
            }
        }
    }

    @Nullable
    public Start start(Kind kind, int chunkX, int chunkZ, Biome biome) {
        if (Thread.currentThread() != owner) throw new IllegalStateException("Ocean templates require the world thread");
        if (!candidate(kind, chunkX, chunkZ, biome)) return null;
        if (kind == Kind.BURIED_TREASURE) {
            return new Start(kind, seed, seaLevel, drowned, chunkX, chunkZ, new Piece[0], new NBTTagCompound[0]);
        }
        Random random = new Random(chunkX * seedX ^ chunkZ * seedZ ^ seed);
        random.nextInt();
        StructureStart start = kind == Kind.SHIPWRECK
                ? new MapGenFFDShipwreck.Start(manager, random, chunkX, chunkZ,
                        FFDOceanStructures.isBeach(biome) && !FFDOceanStructures.isOcean(biome))
                : new MapGenFFDOceanRuin.Start(manager, random, chunkX, chunkZ, FFDOceanStructures.isWarmOcean(biome));
        List<StructureComponent> components = start.getComponents();
        Piece[] pieces = new Piece[components.size()];
        NBTTagCompound[] saved = new NBTTagCompound[pieces.length];
        int index = 0;
        for (StructureComponent component : components) {
            saved[index] = FFDStructureRecords.compactOceanPiece(kind, component.createStructureBaseNBT());
            pieces[index++] = kind == Kind.SHIPWRECK ? ((MapGenFFDShipwreck.Piece) component).freeze(this)
                    : ((MapGenFFDOceanRuin.Piece) component).freeze(this);
        }
        return new Start(kind, seed, seaLevel, drowned, chunkX, chunkZ, pieces, saved);
    }

    public Start restore(NBTTagCompound tag) {
        if (Thread.currentThread() != owner)
            throw new IllegalStateException("Ocean templates require the world thread");
        boolean compact = FFDStructureRecords.compact(tag);
        Kind kind;
        if (compact) {
            String type = FFDStructureRecords.type(tag);
            if (FFDStructureQueries.SHIPWRECK.equals(type)) kind = Kind.SHIPWRECK;
            else if (FFDStructureQueries.OCEAN_RUIN.equals(type)) kind = Kind.RUIN;
            else if (FFDStructureQueries.TREASURE.equals(type)) kind = Kind.BURIED_TREASURE;
            else throw new IllegalArgumentException("Invalid ocean structure type " + type);
        } else {
            if (!tag.hasKey("Kind", 8)) throw new IllegalArgumentException("Missing ocean structure kind");
            kind = Kind.valueOf(tag.getString("Kind"));
        }
        int cx = FFDStructureRecords.chunkX(tag), cz = FFDStructureRecords.chunkZ(tag);
        if (FFDStructureRecords.seed(tag) != seed || !candidate(kind, cx, cz))
            throw new IllegalArgumentException("Mismatched ocean structure start");
        int count = FFDStructureRecords.templateCount(tag);
        if ((kind == Kind.BURIED_TREASURE) != (count == 0)) {
            throw new IllegalArgumentException("Invalid ocean structure pieces");
        }
        NBTTagCompound[] saved = new NBTTagCompound[count];
        Piece[] pieces = new Piece[count];
        for (int i = 0; i < count; i++) {
            NBTTagCompound encoded = FFDStructureRecords.piece(tag, i).copy();
            NBTTagCompound legacy;
            if (compact) {
                saved[i] = encoded;
                legacy = FFDStructureRecords.legacyOceanPiece(kind, encoded);
            } else {
                legacy = encoded;
                saved[i] = FFDStructureRecords.compactOceanPiece(kind, legacy);
            }
            if (kind == Kind.SHIPWRECK) {
                MapGenFFDShipwreck.Piece piece = new MapGenFFDShipwreck.Piece();
                piece.readStructureFromNBT(legacy, manager);
                pieces[i] = piece.freeze(this);
            } else {
                MapGenFFDOceanRuin.Piece piece = new MapGenFFDOceanRuin.Piece();
                piece.readStructureFromNBT(legacy, manager);
                pieces[i] = piece.freeze(this);
            }
        }
        Start start = new Start(kind, seed, seaLevel, drowned, cx, cz, pieces, saved);
        int[] heights = FFDStructureRecords.oceanHeights(tag);
        if (heights != null) start.resolvedY = heights.clone();
        return start;
    }

    Piece shipwreck(Template template, BlockPos origin, Rotation rotation, StructureBoundingBox bounds,
                    boolean beached, int verticalOffset) {
        return new Piece(freeze(template), origin, rotation, bounds, "", 1, beached, false, false, true, false,
                verticalOffset);
    }

    Piece ruin(Template template, BlockPos origin, Rotation rotation, StructureBoundingBox bounds,
               String name, float integrity, boolean warm, boolean large, boolean primary, boolean archaeology) {
        return new Piece(freeze(template), origin, rotation, bounds, name, integrity, false, warm, large, primary,
                archaeology, 0);
    }

    private FrozenTemplate freeze(Template template) {
        FrozenTemplate frozen = templates.get(template);
        if (frozen == null) {
            frozen = new FrozenTemplate(template);
            templates.put(template, frozen);
        }
        return frozen;
    }

    public static final class Start implements FFDStructurePlans.PlannedStart {
        private final Kind kind;
        private final long seed;
        private final boolean drowned;
        private final int seaLevel, chunkX, chunkZ;
        private final Piece[] pieces;
        private final NBTTagCompound[] saved;
        private int[] resolvedY;
        private final StructureBoundingBox readBounds, writeBounds;

        private Start(Kind kind, long seed, int seaLevel, boolean drowned, int chunkX, int chunkZ, Piece[] pieces, NBTTagCompound[] saved) {
            this.kind = kind;
            this.seed = seed;
            this.seaLevel = seaLevel;
            this.drowned = drowned;
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.pieces = pieces;
            this.saved = saved;
            Footprint writes = new Footprint(), reads = new Footprint();
            if (kind == Kind.BURIED_TREASURE) {
                int x = (chunkX << 4) + 9, z = (chunkZ << 4) + 9;
                writes.add(x - 2, z - 2, x + 2, z + 2);
                reads.add(x - 4, z - 4, x + 4, z + 4);
            }
            for (Piece piece : pieces) {
                writes.add(piece.bounds);
                reads.add(piece.bounds);
                if (kind == Kind.SHIPWRECK) {
                    BlockPos base = piece.origin.subtract(FFDOceanStructures.pivotOffset(piece.rotation));
                    reads.add(base.getX(), base.getZ(), base.getX() + piece.template.size.getX() - 1,
                            base.getZ() + piece.template.size.getZ() - 1);
                }
            }
            if (kind != Kind.BURIED_TREASURE) {
                reads.add(writes.minX - 3, writes.minZ - 3, writes.maxX + 3, writes.maxZ + 3);
                writes.expand(1);
            }
            readBounds = reads.box();
            writeBounds = writes.box();
        }

        public Kind kind() { return kind; }
        public String type() { return kind.type; }
        public String variant() { return kind == Kind.RUIN ? pieces[0].warm ? "warm" : "cold" : ""; }
        public int size() { return kind == Kind.BURIED_TREASURE ? 1 : pieces.length; }
        public int chunkX() { return chunkX; }
        public int chunkZ() { return chunkZ; }
        public StructureBoundingBox readBounds() { return new StructureBoundingBox(readBounds); }
        public StructureBoundingBox writeBounds() { return new StructureBoundingBox(writeBounds); }

        public NBTTagCompound save() {
            NBTTagCompound tag = FFDStructureRecords.header(seed, chunkX, chunkZ);
            FFDStructureRecords.writeType(tag, kind.type());
            if (saved.length == 0) {
                tag.setByte("P", (byte) 0);
            } else {
                NBTTagList list = new NBTTagList();
                for (NBTTagCompound piece : saved) list.appendTag(piece.copy());
                FFDStructureRecords.writePieces(tag, list);
            }
            if (resolvedY != null) tag.setIntArray("Y", resolvedY.clone());
            return tag;
        }

        public boolean requiresTerrain() {
            return kind != Kind.BURIED_TREASURE && resolvedY == null;
        }

        public StructureBoundingBox referenceBounds() {
            StructureBoundingBox result = writeBounds();
            result.minX -= 8;
            result.minZ -= 8;
            return result;
        }

        public void resolve(FFDFeature.View source) {
            if (!requiresTerrain()) return;
            if (source.seed() != seed || source.chunkX() != chunkX || source.chunkZ() != chunkZ)
                throw new IllegalArgumentException("Invalid ocean survey");
            Placement placement = new Placement(this, source);
            int[] heights = new int[pieces.length];
            for (int i = 0; i < heights.length; i++) heights[i] = placement.height(pieces[i]);
            resolvedY = heights;
        }

        public void placeChunk(FFDFeature.View source, FFDFeature.Plan plan, int ordinal,
                               int targetX, int targetZ, @Nullable FFDStructureQueries.PieceSink bounds) {
            if (source.seed() != seed || source.chunkX() != chunkX || source.chunkZ() != chunkZ || ordinal < 0)
                throw new IllegalArgumentException("Invalid ocean structure source");
            Placement placement = new Placement(this, source);
            if (kind == Kind.BURIED_TREASURE) {
                if (targetX != chunkX || targetZ != chunkZ) return;
                placement.placeBuriedTreasure(bounds);
            } else {
                if (requiresTerrain()) throw new IllegalStateException("Unresolved ocean structure heights");
                placement.heights = null;
                if (bounds != null) {
                    for (int i = 0; i < pieces.length; i++)
                        bounds.piece(i, new StructureBoundingBox(new ResolvedPiece(pieces[i], resolvedY[i]).bounds));
                }
                for (int x = targetX - 1; x <= targetX; x++) {
                    for (int z = targetZ - 1; z <= targetZ; z++) placement.placeSlice(x, z, null);
                }
            }
            placement.finish(plan, ordinal);
        }

        public void placeSlice(FFDFeature.View source, FFDFeature.Plan plan, int ordinal,
                               int targetX, int targetZ, @Nullable FFDStructureQueries.PieceSink bounds) {
            if (source.seed() != seed || source.chunkX() != chunkX || source.chunkZ() != chunkZ || ordinal < 0)
                throw new IllegalArgumentException("Invalid ocean structure source");
            Placement placement = new Placement(this, source);
            if (kind == Kind.BURIED_TREASURE) {
                if (targetX != chunkX || targetZ != chunkZ) return;
                placement.placeBuriedTreasure(bounds);
            } else {
                placement.placeSlice(targetX, targetZ, bounds);
            }
            placement.finish(plan, ordinal);
        }
        public void place(FFDFeature.View source, FFDFeature.Plan plan, int ordinal) {
            place(source, plan, ordinal, null);
        }

        public void place(FFDFeature.View source, FFDFeature.Plan plan, int ordinal,
                          @Nullable FFDStructureQueries.PieceSink bounds) {
            if (source.seed() != seed || source.chunkX() != chunkX || source.chunkZ() != chunkZ || ordinal < 0) {
                throw new IllegalArgumentException("Invalid ocean structure source");
            }
            Placement placement = new Placement(this, source);
            if (kind == Kind.BURIED_TREASURE) placement.placeBuriedTreasure(bounds);
            else placement.placeTemplates(bounds);
            placement.finish(plan, ordinal);
        }
    }

    static final class Piece {
        private final FrozenTemplate template;
        private final BlockPos origin;
        private final Rotation rotation;
        private final StructureBoundingBox bounds;
        private final String name;
        private final float integrity;
        private final boolean beached, warm, large, primary, archaeology;
        private final int verticalOffset;

        private Piece(FrozenTemplate template, BlockPos origin, Rotation rotation, StructureBoundingBox bounds,
                      String name, float integrity, boolean beached, boolean warm, boolean large, boolean primary,
                      boolean archaeology, int verticalOffset) {
            this.template = template;
            this.origin = origin.toImmutable();
            this.rotation = rotation;
            this.bounds = new StructureBoundingBox(bounds);
            this.name = name;
            this.integrity = integrity;
            this.beached = beached;
            this.warm = warm;
            this.large = large;
            this.primary = primary;
            this.archaeology = archaeology;
            this.verticalOffset = verticalOffset;
        }
    }

    private static final class FrozenTemplate {
        private final BlockPos size;
        private final Template.BlockInfo[] blocks;

        private FrozenTemplate(Template template) {
            size = template.getSize().toImmutable();
            List<Template.BlockInfo> entries = FFDJigsawPlacement.blocks(template);
            blocks = new Template.BlockInfo[entries.size()];
            int index = 0;
            for (Template.BlockInfo entry : entries) {
                blocks[index++] = new Template.BlockInfo(entry.pos.toImmutable(), entry.blockState,
                        entry.tileentityData == null ? null : entry.tileentityData.copy());
            }
        }
    }

    private static final class Footprint {
        private int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        private int maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        private Footprint() {}
        private Footprint(int x, int z, int endX, int endZ) { add(x, z, endX, endZ); }

        private void add(int x, int z, int endX, int endZ) {
            minX = Math.min(minX, x);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, endX);
            maxZ = Math.max(maxZ, endZ);
        }

        private void add(StructureBoundingBox box) { add(box.minX, box.minZ, box.maxX, box.maxZ); }
        private void expand(int distance) {
            minX -= distance;
            minZ -= distance;
            maxX += distance;
            maxZ += distance;
        }
        private StructureBoundingBox box() { return new StructureBoundingBox(minX, minZ, maxX, maxZ); }
    }

    private static Bounds shipBounds(TemplateManager manager) {
        Footprint writes = new Footprint(), reads = new Footprint();
        MapGenFFDShipwreck.visitTemplates(manager, template -> {
            BlockPos size = template.getSize();
            reads.add(0, 0, size.getX() - 1, size.getZ() - 1);
            for (int i = 0; i < FFDEnumValues.ROTATION_COUNT; i++) {
                Rotation rotation = FFDEnumValues.rotation(i);
                addRotated(writes, template, rotation, FFDOceanStructures.pivotOffset(rotation));
            }
        });
        reads.add(writes.minX - 3, writes.minZ - 3, writes.maxX + 3, writes.maxZ + 3);
        writes.expand(1);
        return new Bounds(reads, writes);
    }

    private static Bounds ruinBounds(TemplateManager manager) {
        Footprint large = new Footprint(), small = new Footprint();
        MapGenFFDOceanRuin.visitTemplates(manager, true, template -> addAllRotations(large, template));
        MapGenFFDOceanRuin.visitTemplates(manager, false, template -> addAllRotations(small, template));
        Footprint writes = new Footprint(Math.min(large.minX, small.minX), Math.min(large.minZ, small.minZ),
                Math.max(large.maxX, small.maxX), Math.max(large.maxZ, small.maxZ));
        writes.add(large.minX - 15 + small.minX, large.minZ - 12 + small.minZ,
                23 + small.maxX, 24 + small.maxZ);
        Footprint reads = new Footprint(writes.minX - 3, writes.minZ - 3, writes.maxX + 3, writes.maxZ + 3);
        writes.expand(1);
        return new Bounds(reads, writes);
    }

    private static void addAllRotations(Footprint area, Template template) {
        for (int i = 0; i < FFDEnumValues.ROTATION_COUNT; i++) {
            addRotated(area, template, FFDEnumValues.rotation(i), BlockPos.ORIGIN);
        }
    }

    private static void addRotated(Footprint area, Template template, Rotation rotation, BlockPos pivot) {
        BlockPos size = template.transformedSize(rotation);
        int x = pivot.getX(), z = pivot.getZ();
        int minX = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.CLOCKWISE_180 ? x - size.getX() : x;
        int minZ = rotation == Rotation.COUNTERCLOCKWISE_90 || rotation == Rotation.CLOCKWISE_180 ? z - size.getZ() : z;
        area.add(minX, minZ, minX + size.getX(), minZ + size.getZ());
    }

    static final class ColumnHeights {
        private final FFDFeature.View source;
        private final FFDFeatureBuffer area;
        private final int seaLevel;
        private Long2IntOpenHashMap floors;
        private Long2IntOpenHashMap writtenTop;

        ColumnHeights(FFDFeature.View source, FFDFeatureBuffer area, int seaLevel) {
            this.source = source;
            this.area = area;
            this.seaLevel = seaLevel;
        }

        private static Long2IntOpenHashMap newHeightMap() {
            Long2IntOpenHashMap map = new Long2IntOpenHashMap();
            map.defaultReturnValue(Integer.MIN_VALUE);
            return map;
        }

        private int writtenTop(long column) {
            return writtenTop == null ? Integer.MIN_VALUE : writtenTop.get(column);
        }

        void changed(BlockPos pos, IBlockState old, IBlockState next) {
            if (old == next) return;
            long column = ChunkPos.asLong(pos.getX(), pos.getZ());
            if (writtenTop == null) writtenTop = newHeightMap();
            int y = pos.getY();
            if (y > writtenTop.get(column)) writtenTop.put(column, y);
            if (floors == null) return;
            boolean wasSolid = old.getMaterial().isSolid();
            boolean solid = next.getMaterial().isSolid();
            if (wasSolid == solid) return;
            int top = floors.get(column);
            if (top == Integer.MIN_VALUE) return;
            if (solid && y + 1 > top) floors.put(column, y + 1);
            else if (!solid && y + 1 == top) floors.remove(column);
        }

        int floor(int x, int z) {
            long column = ChunkPos.asLong(x, z);
            if (floors == null) floors = newHeightMap();
            int top = floors.get(column);
            if (top == Integer.MIN_VALUE) {
                int minimum = area.minY();
                // WORLD_SURFACE excludes Material.AIR, which cannot satisfy isSolid.
                int upper = Math.max(source.height(Height.WORLD_SURFACE, x, z) - 1, writtenTop(column));
                top = minimum;
                for (int y = Math.min(upper, area.maxYExclusive() - 1); y >= minimum; y--) {
                    if (area.get(x, y, z).getMaterial().isSolid()) {
                        top = y + 1;
                        break;
                    }
                }
                floors.put(column, top);
            }
            return top == area.minY() ? seaLevel : top - 1;
        }

        int ship(int x, int z, boolean beached, BlockPos.MutableBlockPos pos) {
            int minimum = area.minY();
            int written = writtenTop(ChunkPos.asLong(x, z));
            // Custom isAir may disagree with Material.AIR. Only sections guaranteed to be
            // vanilla AIR can be skipped; adapters may even convert vanilla AIR to another state.
            boolean skipEmpty = beached || !WaterloggedPlantFluid.hasRegisteredAdapters();
            for (int top = area.maxYExclusive() - 1; top >= minimum; ) {
                int section = top >> 4;
                int bottom = Math.max(minimum, section << 4);
                if (!skipEmpty || written >= bottom || source.hasBlocks(x, z, section)) {
                    for (int y = top; y >= bottom; y--) {
                        IBlockState state = area.get(x, y, z);
                        IBlockState dry = beached ? null : WaterloggedBlockApi.withWaterlogged(state, false);
                        if (beached ? !state.getBlock().isAir(state, area, pos.setPos(x, y, z))
                            : (dry == null ? state : dry).getMaterial().blocksMovement()) return y + 1;
                    }
                }
                top = bottom - 1;
            }
            return minimum;
        }
    }

    private static final class Placement {
        private final Start start;
        private final FFDFeatureBuffer area;
        private final Long2ObjectLinkedOpenHashMap<NBTTagCompound> chests = new Long2ObjectLinkedOpenHashMap<>();
        private final Long2ObjectLinkedOpenHashMap<NBTTagCompound> chestTiles = new Long2ObjectLinkedOpenHashMap<>();
        private ColumnHeights heights;
        private final Long2IntLinkedOpenHashMap ticks = new Long2IntLinkedOpenHashMap();
        private final ObjectArrayList<Callback> callbacks = new ObjectArrayList<>();
        private final Long2ObjectLinkedOpenHashMap<Callback> added = new Long2ObjectLinkedOpenHashMap<>();

        private Placement(Start start, FFDFeature.View source) {
            this.start = start;
            area = new FFDFeatureBuffer(source);
            heights = new ColumnHeights(source, area, start.seaLevel);
        }

        private void finish(FFDFeature.Plan plan, int ordinal) {
            for (ObjectIterator<Long2IntMap.Entry> it = ticks.long2IntEntrySet().fastIterator(); it.hasNext();) {
                Long2IntMap.Entry entry = it.next();
                BlockPos pos = BlockPos.fromLong(entry.getLongKey());
                area.effect(FFDFeature.BLOCK_TICK, pos, FFDFeature.blockTickPayload(entry.getIntValue(), 0));
            }
            for (ObjectIterator<Long2ObjectMap.Entry<NBTTagCompound>> it = chests.long2ObjectEntrySet().fastIterator(); it.hasNext();) {
                Long2ObjectMap.Entry<NBTTagCompound> entry = it.next();
                BlockPos pos = BlockPos.fromLong(entry.getLongKey());
                if (area.getBlockState(pos).getBlock() == Blocks.CHEST) {
                    area.effect(CHEST_LOOT, pos, entry.getValue());
                }
            }
            if (area.isEmpty() && callbacks.isEmpty()) return;
            FFDFeature.ObjectPlan object = plan.atomic(ordinal);
            area.emitWrites(object, false);
            Object[] available = callbacks.elements();
            for (int i = 0, count = callbacks.size(); i < count; i++) {
                Callback callback = (Callback) available[i];
                if (callback.added && added.get(callback.pos.toLong()) != callback) continue;
                BlockPos pos = callback.pos;
                object.effect(plan.nextEffect(), callback.added ? FFDEffectIds.OCEAN_ADDED : FFDEffectIds.OCEAN_NOTIFY,
                        pos.getX(), pos.getY(), pos.getZ(), area.getBlockState(pos), callback.data);
            }
            area.emitEffects(plan, object);
        }

        private void placeTemplates(FFDStructureQueries.PieceSink sink) {
            Piece[] pieces = start.pieces;
            ResolvedPiece[] resolved = new ResolvedPiece[pieces.length];
            int unresolved = pieces.length;
            StructureBoundingBox footprint = StructureBoundingBox.getNewBoundingBox();
            for (Piece piece : pieces) footprint.expandTo(piece.bounds);
            int minY = start.kind == Kind.SHIPWRECK ? area.minY() : Math.max(1, area.minY());
            int maxY = Math.min(area.maxYExclusive() - 1, start.kind == Kind.SHIPWRECK ? Integer.MAX_VALUE : 512);
            for (int x = (footprint.minX - 8) >> 4, endX = (footprint.maxX - 8) >> 4; x <= endX; x++) {
                for (int z = (footprint.minZ - 8) >> 4, endZ = (footprint.maxZ - 8) >> 4; z <= endZ; z++) {
                    int bx = (x << 4) + 8, bz = (z << 4) + 8;
                    StructureBoundingBox clip = new StructureBoundingBox(bx, minY, bz, bx + 15, maxY, bz + 15);
                    Random random = populationRandom(x, z);
                    for (int i = 0, count = pieces.length; i < count; i++) {
                        Piece piece = pieces[i];
                        ResolvedPiece current = resolved[i];
                        StructureBoundingBox bounds = current == null ? piece.bounds : current.bounds;
                        if (!bounds.intersectsWith(clip)) continue;
                        if (current == null) {
                            current = new ResolvedPiece(piece, height(piece));
                            resolved[i] = current;
                            // Subsequent population slices reuse the resolved heights.
                            if (--unresolved == 0) heights = null;
                            if (sink != null) sink.piece(i, new StructureBoundingBox(current.bounds));
                        }
                        place(current, clip, random);
                    }
                }
            }
        }

        private void placeSlice(int x, int z, FFDStructureQueries.PieceSink sink) {
            int bx = (x << 4) + 8, bz = (z << 4) + 8;
            int minY = start.kind == Kind.SHIPWRECK ? area.minY() : Math.max(1, area.minY());
            int maxY = Math.min(area.maxYExclusive() - 1, start.kind == Kind.SHIPWRECK ? Integer.MAX_VALUE : 512);
            StructureBoundingBox clip = new StructureBoundingBox(bx, minY, bz, bx + 15, maxY, bz + 15);
            Random random = populationRandom(x, z);
            for (int i = 0; i < start.pieces.length; i++) {
                Piece piece = start.pieces[i];
                if (!piece.bounds.intersectsWith(clip.minX, clip.minZ, clip.maxX, clip.maxZ)) continue;
                if (start.resolvedY == null) throw new IllegalStateException("Unresolved ocean structure heights");
                ResolvedPiece current = new ResolvedPiece(piece, start.resolvedY[i]);
                if (sink != null) sink.piece(i, new StructureBoundingBox(current.bounds));
                place(current, clip, random);
            }
        }
        private Random populationRandom(int x, int z) {
            return new Random(start.seed ^ (long) x * 341873128712L
                    ^ (long) z * 132897987541L ^ start.kind.salt);
        }

        private int height(Piece piece) {
            BlockPos size = piece.template.size;
            int targetY;
            if (start.kind == Kind.SHIPWRECK) {
                BlockPos base = piece.origin.subtract(FFDOceanStructures.pivotOffset(piece.rotation));
                BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
                int minimum = Integer.MAX_VALUE;
                long sum = 0;
                for (int x = base.getX(), endX = x + size.getX(); x < endX; x++) {
                    for (int z = base.getZ(), endZ = z + size.getZ(); z < endZ; z++) {
                        int height = heights.ship(x, z, piece.beached, pos);
                        sum += height;
                        minimum = Math.min(minimum, height);
                    }
                }
                targetY = piece.beached ? minimum - size.getY() / 2 - piece.verticalOffset
                        : (int) (sum / ((long) size.getX() * size.getZ()));
            } else {
                StructureBoundingBox bounds = piece.bounds;
                int initial = heights.floor(piece.origin.getX(), piece.origin.getZ());
                int minimum = Integer.MAX_VALUE, lower = 0;
                for (int x = bounds.minX; x <= bounds.maxX; x++) {
                    for (int z = bounds.minZ; z <= bounds.maxZ; z++) {
                        int height = heights.floor(x, z);
                        minimum = Math.min(minimum, height);
                        if (height < initial - 2) lower++;
                    }
                }
                int width = Math.max(bounds.getXSize(), bounds.getZSize());
                targetY = initial - minimum > 2 && lower > width - 2 ? minimum + 1 : initial;
            }
            return Math.max(area.minY() + 1, Math.min(targetY, area.maxYExclusive() - 1 - size.getY()));
        }

        private void place(ResolvedPiece resolved, StructureBoundingBox clip, Random random) {
            Piece piece = resolved.piece;
            ObjectArrayList<BlockPos> water = null;
            if (piece.beached && resolved.bounds.intersectsWith(clip)) {
                water = new ObjectArrayList<>();
                for (BlockPos pos : intersection(resolved.bounds, clip, clip.maxY)) {
                    IBlockState state = area.getBlockState(pos);
                    if (WaterloggedBlockApi.isWaterSource(state)
                            || WaterloggedBlockApi.isWaterSource(area.fluidReplacement(pos.getX(), pos.getY(), pos.getZ(), state))) {
                        water.add(pos);
                    }
                }
            }
            Random decay = piece.integrity < 1 ? resolved.settings.getRandom(resolved.origin) : null;
            Map<BlockPos, String> markers = new HashMap<>();
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            for (Template.BlockInfo block : piece.template.blocks) {
                resolved.position(block, cursor);
                BlockPos pos = cursor;
                if (!clip.isVecInside(pos)) continue;
                Block type = block.blockState.getBlock();
                boolean keep = decay == null || decay.nextFloat() <= piece.integrity;
                if (type == Blocks.STRUCTURE_BLOCK) {
                    NBTTagCompound data = block.tileentityData;
                    if (data != null && "DATA".equals(data.getString("mode"))) markers.put(pos.toImmutable(), data.getString("metadata"));
                } else if (keep && type != Blocks.AIR) {
                    put(pos, block.blockState.withRotation(piece.rotation), block.tileentityData, piece.rotation);
                }
            }
            for (Template.BlockInfo block : piece.template.blocks) {
                if (block.blockState.getBlock() == Blocks.AIR) continue;
                resolved.position(block, cursor);
                if (clip.isVecInside(cursor)) notifyNeighbors(cursor, block.blockState.getBlock(), false, false);
            }
            for (Map.Entry<BlockPos, String> marker : markers.entrySet()) {
                if (start.kind == Kind.SHIPWRECK) shipMarker(piece, marker.getKey(), marker.getValue(), clip, random);
                else if (piece.primary) ruinMarker(piece, marker.getKey(), marker.getValue(), random);
            }
            if (piece.archaeology) archaeology(resolved, clip);
            if (!piece.beached) {
                for (BlockPos pos : intersection(resolved.bounds, clip, start.seaLevel - 1)) wet(pos);
            } else if (water != null) {
                Object[] values = water.elements();
                for (int i = 0, count = water.size(); i < count; i++) wet((BlockPos) values[i]);
            }
        }

        private void archaeology(ResolvedPiece resolved, StructureBoundingBox clip) {
            Piece piece = resolved.piece;
            long seed = start.seed ^ resolved.origin.toLong() ^ piece.name.hashCode();
            Block sediment = piece.warm ? Blocks.SAND : Blocks.GRAVEL;
            if (resolved.buriedFinds == null) {
                Long2ObjectLinkedOpenHashMap<Random> decayByArea = new Long2ObjectLinkedOpenHashMap<>();
                ObjectArrayList<BlockPos> candidates = new ObjectArrayList<>();
                BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
                for (Template.BlockInfo block : piece.template.blocks) {
                    resolved.position(block, pos);
                    long key = ChunkPos.asLong((pos.getX() - 8) >> 4, (pos.getZ() - 8) >> 4);
                    Random decay = decayByArea.get(key);
                    if (decay == null) {
                        decay = resolved.settings.getRandom(resolved.origin);
                        decayByArea.put(key, decay);
                    }
                    if (decay.nextFloat() <= piece.integrity && block.blockState.getBlock() == sediment) {
                        candidates.add(pos.toImmutable());
                    }
                }
                Collections.shuffle(candidates, new Random(seed));
                resolved.buriedFinds = new BlockPos[Math.min(5, candidates.size())];
                System.arraycopy(candidates.elements(), 0, resolved.buriedFinds, 0, resolved.buriedFinds.length);
            }
            IBlockState suspicious = (piece.warm ? FFDBlocks.SUSPICIOUS_SAND : FFDBlocks.SUSPICIOUS_GRAVEL).getDefaultState();
            ResourceLocation table = piece.warm ? FFDArchaeology.WARM_OCEAN_RUIN_LOOT : FFDArchaeology.COLD_OCEAN_RUIN_LOOT;
            for (BlockPos pos : resolved.buriedFinds) {
                if (!clip.isVecInside(pos) || area.getBlockState(pos).getBlock() != sediment) continue;
                NBTTagCompound data = new NBTTagCompound();
                data.setString("id", BRUSHABLE);
                data.setString("LootTable", table.toString());
                data.setLong("LootTableSeed", new Random(seed ^ pos.toLong()).nextLong());
                putWithObservers(pos, suspicious, data);
            }
        }

        private void shipMarker(Piece piece, BlockPos marker, String name, StructureBoundingBox clip, Random random) {
            BlockPos pos = marker.down();
            if (!clip.isVecInside(pos)) return;
            if (!piece.beached && pos.getY() <= start.seaLevel) wet(pos);
            if (area.getBlockState(pos).getBlock() != Blocks.CHEST) return;
            switch (name) {
                case "map_chest":
                    loot(pos, FFDOceanStructures.SHIPWRECK_MAP_LOOT, random.nextLong(), true);
                    break;
                case "treasure_chest":
                    loot(pos, FFDOceanStructures.SHIPWRECK_TREASURE_LOOT, random.nextLong(), false);
                    break;
                case "supply_chest":
                    loot(pos, FFDOceanStructures.SHIPWRECK_SUPPLY_LOOT, random.nextLong(), false);
                    break;
                default: break;
            }
        }

        private void ruinMarker(Piece piece, BlockPos pos, String name, Random random) {
            if ("chest".equals(name)) {
                IBlockState state = Blocks.CHEST.getDefaultState();
                IBlockState wet = pos.getY() > start.seaLevel ? null : WaterloggedBlockApi.withWaterlogged(state, true);
                putWithObservers(pos, wet == null ? state : wet, null);
                loot(pos, piece.large ? FFDOceanStructures.OCEAN_RUIN_BIG_LOOT
                        : FFDOceanStructures.OCEAN_RUIN_SMALL_LOOT, random.nextLong(), true);
            } else if ("drowned".equals(name)) {
                putWithObservers(pos, (pos.getY() <= start.seaLevel ? Blocks.WATER : Blocks.AIR).getDefaultState(), null);
                if (start.drowned) area.actor(DROWNED, pos, pos.getY(), new NBTTagCompound());
            }
        }

        private void placeBuriedTreasure(FFDStructureQueries.PieceSink sink) {
            int x = (start.chunkX << 4) + 9, z = (start.chunkZ << 4) + 9;
            int floor = heights.floor(x, z);
            heights = null;
            for (int y = floor; y > area.minY(); y--) {
                BlockPos pos = new BlockPos(x, y, z);
                IBlockState current = area.getBlockState(pos);
                IBlockState below = area.getBlockState(pos.down());
                if (!MapGenFFDBuriedTreasure.Piece.isFoundation(below)) continue;
                IBlockState filler = MapGenFFDBuriedTreasure.Piece.isAirOrWater(current)
                        ? Blocks.SAND.getDefaultState() : current;
                for (EnumFacing facing : EnumFacing.VALUES) {
                    BlockPos neighbor = pos.offset(facing);
                    int ny = neighbor.getY();
                    if (ny < area.minY() || ny >= area.maxYExclusive()
                            || !MapGenFFDBuriedTreasure.Piece.isAirOrWater(area.getBlockState(neighbor))) continue;
                    IBlockState belowNeighbor = area.getBlockState(neighbor.down());
                    IBlockState next = facing != EnumFacing.UP && MapGenFFDBuriedTreasure.Piece.isAirOrWater(belowNeighbor)
                            ? below : filler;
                    IBlockState previous = area.getBlockState(neighbor);
                    if (previous != next) {
                        put(neighbor, next, null, Rotation.NONE);
                        notifyNeighbors(neighbor, previous.getBlock(), true, next.hasComparatorInputOverride());
                    }
                }
                if (y >= 1 && y <= 512 && current.getBlock() != Blocks.CHEST) {
                    putWithObservers(pos, correctFacing(pos), null);
                    loot(pos, FFDOceanStructures.BURIED_TREASURE_LOOT,
                            populationRandom(start.chunkX, start.chunkZ).nextLong(), false);
                    if (sink != null) sink.piece(0, new StructureBoundingBox(x, y, z, x, y, z));
                }
                break;
            }
        }

        private void put(BlockPos pos, IBlockState state, @Nullable NBTTagCompound tile, Rotation rotation) {
            IBlockState old = area.getBlockState(pos);
            if (old == state && tile == null) return;
            chests.remove(pos.toLong());
            chestTiles.remove(pos.toLong());
            if (old.getBlock() != state.getBlock()) {
                ticks.remove(pos.toLong());
                added.remove(pos.toLong());
            }
            area.set(pos, state);
            if (heights != null) heights.changed(pos, old, state);
            if (old.getBlock() != state.getBlock() || tile != null) {
                Block block = state.getBlock();
                if (block.getClass() == BlockChest.class) {
                    orientChest(pos, block);
                    for (EnumFacing side : HORIZONTAL) {
                        BlockPos adjacent = pos.offset(side);
                        if (area.getBlockState(adjacent).getBlock() == block) orientChest(adjacent, block);
                    }
                } else if (block.getClass() == BlockSand.class
                    || block.getClass() == BlockGravel.class) {
                    ticks.put(pos.toLong(), 2);
                } else if (TemplateBlockActions.of(block).added) {
                    Callback callback = new Callback(pos, true, new NBTTagCompound());
                    added.put(pos.toLong(), callback);
                    callbacks.add(callback);
                }
            }
            if (tile != null && state.getBlock().hasTileEntity(state)) {
                NBTTagCompound payload = new NBTTagCompound();
                payload.setTag("Data", tile.copy());
                payload.setByte("Rotation", FFDTransformIds.rotation(rotation));
                payload.setBoolean("VanillaTemplate", true);
                area.effect(FFDFeature.TILE, pos, payload);
                if (state.getBlock() == Blocks.CHEST) chestTiles.put(pos.toLong(), tile);
            }
        }

        private void putWithObservers(BlockPos pos, IBlockState state, @Nullable NBTTagCompound tile) {
            IBlockState previous = area.getBlockState(pos);
            put(pos, state, tile, Rotation.NONE);
            if (previous != state) notifyObservers(pos, state.getBlock());
        }

        private void wet(BlockPos pos) {
            IBlockState state = area.getBlockState(pos);
            if (WaterloggedBlockApi.isWaterlogged(state)) return;
            IBlockState next = WaterloggedBlockApi.withWaterlogged(state, true);
            if (next != null && next != state) {
                area.updateHost(pos, next);
                if (heights != null) heights.changed(pos, state, next);
                notifyObservers(pos, next.getBlock());
            }
        }

        private void notifyObservers(BlockPos pos, Block changed) {
            NBTTagCompound payload = FFDFeature.notification(changed, FFDNotification.OBSERVERS_ONLY);
            callbacks.add(new Callback(pos, false, payload));
        }

        private void notifyNeighbors(BlockPos pos, Block changed, boolean observers, boolean comparator) {
            NBTTagCompound payload = FFDFeature.notification(changed, (observers ? FFDNotification.OBSERVERS : 0)
                | (comparator ? FFDNotification.COMPARATOR : 0));
            callbacks.add(new Callback(pos, false, payload));
        }

        private void loot(BlockPos pos, ResourceLocation table, long seed, boolean eager) {
            NBTTagCompound template = chestTiles.get(pos.toLong());
            chests.put(pos.toLong(), FFDOceanLoot.payload(table, seed, eager, template));
        }

        private IBlockState correctFacing(BlockPos pos) {
            IBlockState state = Blocks.CHEST.getDefaultState();
            EnumFacing wall = null;
            for (EnumFacing side : HORIZONTAL) {
                IBlockState adjacent = area.getBlockState(pos.offset(side));
                if (adjacent.getBlock() == Blocks.CHEST) return state;
                if (!adjacent.isFullBlock()) continue;
                if (wall != null) {
                    wall = null;
                    break;
                }
                wall = side;
            }
            if (wall != null) return state.withProperty(BlockChest.FACING, wall.getOpposite());
            EnumFacing side = state.getValue(BlockChest.FACING);
            if (area.getBlockState(pos.offset(side)).isFullBlock()) side = side.getOpposite();
            if (area.getBlockState(pos.offset(side)).isFullBlock()) side = side.rotateY();
            if (area.getBlockState(pos.offset(side)).isFullBlock()) side = side.getOpposite();
            return state.withProperty(BlockChest.FACING, side);
        }

        private void orientChest(BlockPos pos, Block chest) {
            if (TemplateBlockActions.orientChest(area, pos, chest)) notifyNeighbors(pos, chest, true, true);
        }

        private static Iterable<BlockPos> intersection(StructureBoundingBox a, StructureBoundingBox b, int limit) {
            int x = Math.max(a.minX, b.minX), z = Math.max(a.minZ, b.minZ), y = Math.max(a.minY, b.minY);
            int maxX = Math.min(a.maxX, b.maxX), maxZ = Math.min(a.maxZ, b.maxZ);
            int maxY = Math.min(Math.min(a.maxY, b.maxY), limit);
            return x > maxX || z > maxZ || y > maxY ? Collections.emptyList()
                    : BlockPos.getAllInBox(new BlockPos(x, y, z), new BlockPos(maxX, maxY, maxZ));
        }
    }

    private static final class Callback {
        private final BlockPos pos;
        private final boolean added;
        private final NBTTagCompound data;

        private Callback(BlockPos pos, boolean added, NBTTagCompound data) {
            this.pos = pos.toImmutable();
            this.added = added;
            this.data = data;
        }
    }

    private static final class ResolvedPiece {
        private final Piece piece;
        private final BlockPos origin;
        private final StructureBoundingBox bounds;
        private final PlacementSettings settings;
        private final BlockPos xAxis, zAxis;
        private BlockPos[] buriedFinds;

        private ResolvedPiece(Piece piece, int y) {
            this.piece = piece;
            origin = new BlockPos(piece.origin.getX(), y, piece.origin.getZ());
            bounds = new StructureBoundingBox(piece.bounds);
            bounds.offset(0, y - piece.origin.getY(), 0);
            settings = new PlacementSettings().setRotation(piece.rotation).setIntegrity(piece.integrity);
            xAxis = Template.transformedBlockPos(settings, BlockPos.ORIGIN.east());
            zAxis = Template.transformedBlockPos(settings, BlockPos.ORIGIN.south());
        }

        private void position(Template.BlockInfo block, BlockPos.MutableBlockPos cursor) {
            BlockPos local = block.pos;
            cursor.setPos(origin.getX() + xAxis.getX() * local.getX() + zAxis.getX() * local.getZ(),
                origin.getY() + local.getY(),
                origin.getZ() + xAxis.getZ() * local.getX() + zAxis.getZ() * local.getZ());
        }
    }
}
