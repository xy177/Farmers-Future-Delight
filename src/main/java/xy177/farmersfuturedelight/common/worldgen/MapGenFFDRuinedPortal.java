package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockStoneBrick;
import net.minecraft.block.BlockStoneSlab;
import net.minecraft.block.BlockVine;
import net.minecraft.block.BlockWall;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.structure.MapGenStructureIO;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureStart;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraft.world.gen.structure.template.TemplateManager;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.IntIntFunction;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.FFDEnumValues;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge.Height;
import xy177.farmersfuturedelight.common.world.nether.NetherApiCompat;
import xy177.farmersfuturedelight.common.world.nether.NetherGeneration;
import xy177.farmersfuturedelight.common.world.nether.NetherNoise;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;
import java.util.function.IntBinaryOperator;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class MapGenFFDRuinedPortal extends FFDSpacedStructure {
    public static final String NOTIFY = "farmers_future_delight:ruined_portal_notify";
    public static final String ACTIVATE_LAVA = "farmers_future_delight:ruined_portal_activate_lava";
    private static final String NAME = FFDStructureQueries.PORTAL;
    static final int SPACING = 40;
    static final int SEPARATION = 15;
    static final int SALT = 34222645;
    private static final double[] SPREAD = {1, 1, 1, 1, 1, 1, 1, .9, .9, .8, .7, .6, .4, .2};
    private static final Mirror[] MIRRORS = {Mirror.NONE, Mirror.FRONT_BACK};
    private static final Map<World, MapGenFFDRuinedPortal> GENERATORS = new WeakHashMap<>();

    private MapGenFFDRuinedPortal() {
        super(SPACING, SEPARATION, SALT);
        range = 3;
    }

    static void init() {
        MapGenStructureIO.registerStructure(Start.class, NAME);
        MapGenStructureIO.registerStructureComponent(Piece.class, "FFDRuinedPortalPiece");
    }

    public static boolean enabled(World world) {
        return FFDConfig.ruinedPortalMode != FFDConfig.FeatureMode.DISABLED
                && world instanceof WorldServer && world.getWorldInfo().isMapFeaturesEnabled()
                && (NetherGeneration.isModern(world) || NetherApiCompat.isWorld(world) || FFDModernStructures.supported(world));
    }

    @FunctionalInterface
    public interface SourceConsumer {
        void accept(int chunkX, int chunkZ);
    }

    public static final class PortalBounds {
        private final int minX, minZ, maxX, maxZ;

        private PortalBounds(int minX, int minZ, int maxX, int maxZ) {
            this.minX = minX;
            this.minZ = minZ;
            this.maxX = maxX;
            this.maxZ = maxZ;
        }

        public int readMinX() { return (minX - 1) >> 4; }
        public int readMinZ() { return (minZ - 1) >> 4; }
        public int readMaxX() { return (maxX + 1) >> 4; }
        public int readMaxZ() { return (maxZ + 1) >> 4; }
        public int writeMinX() { return minX >> 4; }
        public int writeMinZ() { return minZ >> 4; }
        public int writeMaxX() { return maxX >> 4; }
        public int writeMaxZ() { return maxZ >> 4; }

        private PortalBounds union(PortalBounds other) {
            return new PortalBounds(Math.min(minX, other.minX), Math.min(minZ, other.minZ),
                    Math.max(maxX, other.maxX), Math.max(maxZ, other.maxZ));
        }
    }

    public static PrivatePlans capture(WorldServer world) {
        if (!world.isCallingFromMinecraftThread()) throw new IllegalStateException("Portal capture requires the server thread");
        return new PrivatePlans(world);
    }

    @Override
    public BlockPos getNearestStructurePos(@Nonnull World world, @Nonnull BlockPos position, boolean unexplored) {
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(world, NAME);
        if (index != null) return index.locate(NAME, "", position, unexplored, 100);
        this.world = world;
        return findNearestStructurePosBySpacing(world, this, position, SPACING, SEPARATION, SALT, false, 100, unexplored);
    }

    private static boolean validChunk(int x, int z) {
        return x >= -1875000 && x < 1875000 && z >= -1875000 && z < 1875000;
    }

    public static final class PrivatePlans {
        private final WorldServer world;
        private final long seed, epoch;
        private final int revision;
        private final boolean enabled, terrainRequired;
        private final PortalBounds bounds;

        private PrivatePlans(WorldServer world) {
            this.world = world;
            seed = world.getSeed();
            epoch = FFDConfig.generationEpoch();
            revision = FFDConfig.configurationRevision();
            enabled = MapGenFFDRuinedPortal.enabled(world);
            terrainRequired = enabled && world.provider.getDimension() == -1 && !NetherGeneration.isModern(world);
            PortalBounds merged = null;
            if (enabled) {
                TemplateManager manager = world.getSaveHandler().getStructureTemplateManager();
                for (int i = 0; i < 13; i++) {
                    Template template = load(manager, i < 10 ? "portal_" + (i + 1) : "giant_portal_" + (i - 9));
                    BlockPos size = template.getSize();
                    for (int rot = 0; rot < FFDEnumValues.ROTATION_COUNT; rot++) {
                        Rotation rotation = FFDEnumValues.rotation(rot);
                        BlockPos origin = templateOrigin(BlockPos.ORIGIN, size, rotation);
                        for (Mirror mirror : MIRRORS) {
                            StructureBoundingBox frame = templateBounds(origin, size, rotation, mirror);
                            PortalBounds footprint = geometry(template, origin, rotation, mirror, frame, BlockPos.ORIGIN,
                                    SPREAD.length - 1, world.provider.getDimension() != -1);
                            merged = merged == null ? footprint : merged.union(footprint);
                        }
                    }
                }
            }
            bounds = merged == null ? new PortalBounds(0, 0, 0, 0) : merged;
        }

        public boolean enabled() { return enabled; }
        public boolean requiresTerrain() { return terrainRequired; }
        public PortalBounds bounds() { return bounds; }

        public boolean candidate(int chunkX, int chunkZ) {
            return enabled && validChunk(chunkX, chunkZ)
                    && placement(seed, Math.floorDiv(chunkX, SPACING), Math.floorDiv(chunkZ, SPACING),
                        SPACING, SPACING - SEPARATION, SALT) == ChunkPos.asLong(chunkX, chunkZ);
        }

        public void sources(int targetX, int targetZ, SourceConsumer out) {
            if (!enabled || !validChunk(targetX, targetZ)) return;
            int minX = targetX - bounds.writeMaxX(), maxX = targetX - bounds.writeMinX();
            int minZ = targetZ - bounds.writeMaxZ(), maxZ = targetZ - bounds.writeMinZ();
            int lastX = Math.floorDiv(maxX, SPACING), lastZ = Math.floorDiv(maxZ, SPACING);
            for (int rx = Math.floorDiv(minX, SPACING); rx <= lastX; rx++) {
                for (int rz = Math.floorDiv(minZ, SPACING); rz <= lastZ; rz++) {
                    long key = placement(seed, rx, rz, SPACING, SPACING - SEPARATION, SALT);
                    int x = (int) key, z = (int) (key >> 32);
                    if (x >= minX && x <= maxX && z >= minZ && z <= maxZ && validChunk(x, z)) out.accept(x, z);
                }
            }
        }

        /**
         * A native portal's horizontal geometry is fixed even on NetherAPI terrain.
         */
        @Nullable
        public PrivateStart startForReferences(int chunkX, int chunkZ) {
            if (!world.isCallingFromMinecraftThread())
                throw new IllegalStateException("Portal start requires the server thread");
            if (!candidate(chunkX, chunkZ)) return null;
            validateCurrent();
            try (FFDHeightHooks.WorldgenHeightScope ignored = FFDHeightHooks.enterExtendedWorldgenHeight()) {
                Start start = new Start(world, chunkX, chunkZ, null, terrainRequired);
                return new PrivateStart(seed, chunkX, chunkZ, (Piece) start.getComponents().get(0), terrainRequired);
            }
        }

        public PrivateStart restore(NBTTagCompound tag) {
            if (!world.isCallingFromMinecraftThread())
                throw new IllegalStateException("Portal restore requires the server thread");
            validateCurrent();
            int x = FFDStructureRecords.chunkX(tag), z = FFDStructureRecords.chunkZ(tag);
            if (FFDStructureRecords.seed(tag) != seed || !candidate(x, z))
                throw new IllegalArgumentException("Mismatched portal structure start");
            NBTTagCompound encoded = FFDStructureRecords.portalPiece(tag);
            NBTTagCompound legacy = FFDStructureRecords.compact(tag) ? FFDStructureRecords.legacyPortalPiece(encoded) : encoded;
            Piece piece = new Piece();
            piece.readStructureFromNBT(legacy, world.getSaveHandler().getStructureTemplateManager());
            return new PrivateStart(seed, x, z, piece, FFDStructureRecords.portalRequiresTerrain(tag));
        }

        public void validateCurrent() {
            if (epoch != FFDConfig.generationEpoch() || revision != FFDConfig.configurationRevision()
                || !MapGenFFDRuinedPortal.enabled(world)
                || terrainRequired != (world.provider.getDimension() == -1 && !NetherGeneration.isModern(world))) {
                throw new IllegalStateException("Stale portal generation binding");
            }
        }
        @Nullable
        public PrivateStart start(int chunkX, int chunkZ) {
            return start(chunkX, chunkZ, null);
        }

        @Nullable
        public PrivateStart start(int chunkX, int chunkZ, @Nullable FFDFeature.View source) {
            if (!world.isCallingFromMinecraftThread()) throw new IllegalStateException("Portal start requires the server thread");
            if (!candidate(chunkX, chunkZ)) return null;
            validateCurrent();
            if (source == null ? terrainRequired
                    : source.seed() != seed || source.chunkX() != chunkX || source.chunkZ() != chunkZ) {
                throw new IllegalArgumentException("Expected private terrain at the portal source");
            }
            try (FFDHeightHooks.WorldgenHeightScope ignored = FFDHeightHooks.enterExtendedWorldgenHeight()) {
                Start start = new Start(world, chunkX, chunkZ, terrainRequired ? source : null);
                return new PrivateStart(seed, chunkX, chunkZ, (Piece) start.getComponents().get(0));
            }
        }
    }

    private static final class PortalBlock {
        final BlockPos pos;
        final Block original;
        final IBlockState aged;
        final boolean lavaFallback;
        final NBTTagCompound tile;

        PortalBlock(BlockPos pos, Block original, IBlockState aged, boolean lavaFallback, NBTTagCompound tile) {
            this.pos = pos;
            this.original = original;
            this.aged = aged;
            this.lavaFallback = lavaFallback;
            this.tile = tile;
        }
    }

    public static void applyEffect(WorldServer world, String type, BlockPos pos, IBlockState expected, NBTTagCompound data) {
        if (!world.isCallingFromMinecraftThread()) throw new IllegalStateException("Portal notifications require the server thread");
        if (NOTIFY.equals(type)) {
            FFDFeature.applyNotification(world, pos, data);
        } else if (ACTIVATE_LAVA.equals(type) && expected.getMaterial() == Material.LAVA) {
            expected.getBlock().onBlockAdded(world, pos, expected);
        } else {
            throw new IllegalArgumentException("Invalid portal effect " + type);
        }
    }

    private static PortalBounds geometry(Template template, BlockPos origin, Rotation rotation, Mirror mirror,
                                         StructureBoundingBox frame, BlockPos source, int spreadReach, boolean vines) {
        BlockPos center = center(frame);
        int vineReach = vines ? 1 : 0;
        int minX = Math.min(frame.minX - vineReach, center.getX() - spreadReach);
        int minZ = Math.min(frame.minZ - vineReach, center.getZ() - spreadReach);
        int maxX = Math.max(frame.maxX + vineReach, center.getX() + spreadReach);
        int maxZ = Math.max(frame.maxZ + vineReach, center.getZ() + spreadReach);
        int discoveryReach = SPREAD.length;
        int populationMinX = Math.min(frame.minX - 1, center.getX() - discoveryReach);
        int populationMinZ = Math.min(frame.minZ - 1, center.getZ() - discoveryReach);
        int populationMaxX = Math.max(frame.maxX + 1, center.getX() + discoveryReach);
        int populationMaxZ = Math.max(frame.maxZ + 1, center.getZ() + discoveryReach);
        BlockPos size = template.getSize();
        PlacementSettings settings = null;
        for (Template.BlockInfo block : FFDJigsawPlacement.blocks(template)) {
            BlockPos local = block.pos;
            int margin = block.blockState.getBlock() instanceof BlockChest ? 1 : 0;
            if (local.getX() >= margin && local.getX() < size.getX() - margin
                    && local.getZ() >= margin && local.getZ() < size.getZ() - margin) continue;
            if (settings == null) settings = new PlacementSettings().setMirror(mirror).setRotation(rotation);
            BlockPos placed = origin.add(Template.transformedBlockPos(settings, local));
            int x = placed.getX(), z = placed.getZ();
            int sliceX = ((x - 8) >> 4 << 4) + 8, sliceZ = ((z - 8) >> 4 << 4) + 8;
            if (sliceX > populationMaxX || sliceX + 15 < populationMinX || sliceZ > populationMaxZ
                    || sliceZ + 15 < populationMinZ) continue;
            minX = Math.min(minX, x - margin);
            minZ = Math.min(minZ, z - margin);
            maxX = Math.max(maxX, x + margin);
            maxZ = Math.max(maxZ, z + margin);
        }
        return new PortalBounds(minX - source.getX(), minZ - source.getZ(),
                maxX - source.getX(), maxZ - source.getZ());
    }

    private static BlockPos templateOrigin(BlockPos base, BlockPos size, Rotation rotation) {
        BlockPos pivot = new BlockPos(size.getX() / 2, 0, size.getZ() / 2);
        return base.add(pivot.subtract(Template.transformedBlockPos(new PlacementSettings().setRotation(rotation), pivot)));
    }

    public static boolean matches(String name) {
        return NAME.equals(name) || "Ruined_Portal".equals(name) || "ruined_portal".equals(name)
                || "minecraft:ruined_portal".equals(name) || "farmers_future_delight:ruined_portal".equals(name);
    }

    public static void generate(World world, int chunkX, int chunkZ) {
        if (FFDStructureQueries.binding(world, NAME) != null || !enabled(world)) return;
        MapGenFFDRuinedPortal generator = GENERATORS.computeIfAbsent(world, ignored -> new MapGenFFDRuinedPortal());
        generator.generate(world, chunkX, chunkZ, null);
        generator.generateStructure(world, new Random(world.getSeed() ^ (long) chunkX * 341873128712L
                ^ (long) chunkZ * 132897987541L ^ SALT), new ChunkPos(chunkX, chunkZ));
    }

    @Nullable public static BlockPos locate(World world, BlockPos position, boolean unexplored) {
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(world, NAME);
        if (index != null) return index.locate(NAME, "", position, unexplored, 100);
        if (!enabled(world)) return null;
        return GENERATORS.computeIfAbsent(world, ignored -> new MapGenFFDRuinedPortal())
                .getNearestStructurePos(world, position, unexplored);
    }

    public static boolean inside(World world, BlockPos position) {
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(world, NAME);
        if (index != null) return index.inside(NAME, "", position, false);
        if (!enabled(world)) return false;
        MapGenFFDRuinedPortal generator = GENERATORS.computeIfAbsent(world, ignored -> new MapGenFFDRuinedPortal());
        generator.generate(world, position.getX() >> 4, position.getZ() >> 4, null);
        return generator.isInsideStructure(position);
    }

    @SubscribeEvent public static void unload(WorldEvent.Unload event) { GENERATORS.remove(event.getWorld()); }

    @Override public String getStructureName() { return NAME; }

    @Override public boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
        return isRegionCandidate(chunkX, chunkZ);
    }

    public static final class PrivateStart implements FFDStructurePlans.PlannedStart {
        private final long worldSeed;
        private final int chunkX, chunkZ;
        private final Piece piece;
        private final boolean unresolvedNetherHeight;
        private final PortalBounds bounds;
        private final int spreadOffset;
        private final Long2ObjectOpenHashMap<ObjectArrayList<PortalBlock>> bySlice;

        private PrivateStart(long worldSeed, int chunkX, int chunkZ, Piece piece) {
            this(worldSeed, chunkX, chunkZ, piece, false);
        }

        private PrivateStart(long worldSeed, int chunkX, int chunkZ, Piece piece, boolean unresolvedNetherHeight) {
            this.worldSeed = worldSeed;
            this.unresolvedNetherHeight = unresolvedNetherHeight;
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.piece = piece;
            spreadOffset = piece.spreadOffset();
            bounds = geometry(piece.template, piece.origin, piece.rotation, piece.mirror, piece.frame,
                    new BlockPos(chunkX << 4, 0, chunkZ << 4), SPREAD.length - 1 - spreadOffset, piece.site.vines());
            bySlice = new Long2ObjectOpenHashMap<>();
            PlacementSettings transform = new PlacementSettings().setMirror(piece.mirror).setRotation(piece.rotation);
            BlockPos size = piece.template.getSize();
            if (size.getX() < 1 || size.getY() < 1 || size.getZ() < 1) return;
            for (Template.BlockInfo original : FFDJigsawPlacement.blocks(piece.template)) {
                BlockPos pos = piece.origin.add(Template.transformedBlockPos(transform, original.pos));
                IBlockState aged = piece.ageBlock(pos, original.blockState);
                long key = ChunkPos.asLong((pos.getX() - 8) >> 4, (pos.getZ() - 8) >> 4);
                bySlice.computeIfAbsent(key, ignored -> new ObjectArrayList<>()).add(new PortalBlock(pos,
                        original.blockState.getBlock(), aged == null ? null : aged.withMirror(piece.mirror)
                            .withRotation(piece.rotation), aged != null && !aged.isFullCube(),
                        original.tileentityData == null ? null : original.tileentityData.copy()));
            }
        }

        public PortalBounds bounds() { return bounds; }

        public String type() { return NAME; }
        public int chunkX() { return chunkX; }
        public int chunkZ() { return chunkZ; }
        public int size() { return 1; }
        public StructureBoundingBox pieceBounds(int index) {
            if (index != 0) throw new IndexOutOfBoundsException("Portal piece " + index);
            return new StructureBoundingBox(piece.getBoundingBox());
        }

        public NBTTagCompound save() {
            NBTTagCompound tag = FFDStructureRecords.header(worldSeed, chunkX, chunkZ);
            if (unresolvedNetherHeight) tag.setBoolean("U", true);
            tag.setTag("P", FFDStructureRecords.compactPortalPiece(piece.createStructureBaseNBT()));
            return tag;
        }

        public boolean requiresTerrain() {
            return unresolvedNetherHeight;
        }

        public StructureBoundingBox terrainCorners() {
            return new StructureBoundingBox(piece.frame);
        }

        public StructureBoundingBox referenceBounds() {
            StructureBoundingBox result = pieceBounds(0);
            result.minX -= 8;
            result.minZ -= 8;
            return result;
        }

        public PrivateStart resolve(FFDFeature.View source) {
            if (source.seed() != worldSeed || source.chunkX() != chunkX || source.chunkZ() != chunkZ)
                throw new IllegalArgumentException("Invalid portal height input");
            if (!unresolvedNetherHeight) return this;
            int height = Start.existingNetherHeight(source, piece.origin.getY(), piece.frame, source.minY() + 15);
            BlockPos origin = new BlockPos(piece.origin.getX(), height, piece.origin.getZ());
            return new PrivateStart(worldSeed, chunkX, chunkZ,
                new Piece(piece.template, piece.name, origin, piece.rotation, piece.mirror, piece.site, piece.cold, piece.seed));
        }

        public void placeChunk(FFDFeature.View source, FFDFeature.Plan plan, int ordinal, int x, int z) {
            place(source, plan, ordinal, x, z, true);
        }
        public void place(FFDFeature.View source, FFDFeature.Plan plan, int ordinal) {
            place(source, plan, ordinal, 0, 0, false);
        }

        private void place(FFDFeature.View source, FFDFeature.Plan plan, int ordinal, int targetX, int targetZ, boolean local) {
            if (unresolvedNetherHeight) throw new IllegalStateException("Unresolved portal height");
            if (source.seed() != worldSeed || source.chunkX() != chunkX || source.chunkZ() != chunkZ || ordinal < 0) {
                throw new IllegalArgumentException("Invalid portal terrain binding");
            }
            FFDFeatureBuffer area = new FFDFeatureBuffer(source);
            StructureBoundingBox full = piece.getBoundingBox();
            int top = source.maxYExclusive() - 1;
            int firstX = (full.minX - 8) >> 4, lastX = (full.maxX - 8) >> 4;
            int firstZ = (full.minZ - 8) >> 4, lastZ = (full.maxZ - 8) >> 4;
            for (int x = firstX; x <= lastX; x++) {
                for (int z = firstZ; z <= lastZ; z++) {
                    if (local && (x < targetX - 1 || x > targetX || z < targetZ - 1 || z > targetZ)) continue;
                    int minX = (x << 4) + 8, minZ = (z << 4) + 8;
                    StructureBoundingBox slice = new StructureBoundingBox(minX, source.minY(), minZ,
                            minX + 15, top, minZ + 15);
                    if (!full.intersectsWith(slice)) continue;
                    ObjectArrayList<PortalBlock> blocks = bySlice.get(ChunkPos.asLong(x, z));
                    Object[] entries = blocks == null ? null : blocks.elements();
                    int count = blocks == null ? 0 : blocks.size();
                    if (entries != null) {
                        for (int i = 0; i < count; i++) {
                            PortalBlock block = (PortalBlock) entries[i];
                            if (block.aged == null || !slice.isVecInside(block.pos)) continue;
                            IBlockState old = area.getBlockState(block.pos);
                            if (protectedBlock(old)) continue;
                            IBlockState state = old.getMaterial() == Material.LAVA && block.lavaFallback
                                    ? Blocks.LAVA.getDefaultState() : block.aged;
                            boolean tile = block.tile != null && state.getBlock().hasTileEntity(state);
                            if (old == state && !tile) {
                                area.reserve(block.pos);
                            } else if (state.getBlock() == Blocks.LAVA || state.getBlock() == Blocks.FLOWING_LAVA) {
                                if (old.getBlock() == state.getBlock()) area.updateHost(block.pos, state);
                                else {
                                    area.set(block.pos, state);
                                    area.effect(ACTIVATE_LAVA, block.pos, new NBTTagCompound());
                                }
                                TemplateBlockActions.observers(area, block.pos, state.getBlock());
                            } else {
                                TemplateBlockActions.put(area, block.pos, old, state, tile, 2);
                            }
                            if (tile) {
                                NBTTagCompound data = new NBTTagCompound();
                                data.setTag("Data", block.tile);
                                data.setByte("Mirror", FFDTransformIds.mirror(piece.mirror));
                                data.setByte("Rotation", FFDTransformIds.rotation(piece.rotation));
                                data.setBoolean("VanillaTemplate", true);
                                area.effect(FFDFeature.TILE, block.pos, data);
                            }
                        }
                    }
                    if (entries != null) {
                        for (int i = 0; i < count; i++) {
                            PortalBlock block = (PortalBlock) entries[i];
                            if (!slice.isVecInside(block.pos)) continue;
                            area.notifyTemplate(NOTIFY, block.pos.getX(), block.pos.getY(), block.pos.getZ(),
                                    block.original, block.tile != null, false);
                        }
                    }
                    piece.spreadBlocks(area, slice, spreadOffset);
                }
            }
            if (!area.isEmpty()) area.emit(plan, plan.atomic(ordinal));
        }
    }

    @Override protected StructureStart getStructureStart(int chunkX, int chunkZ) {
        return new Start((WorldServer) world, chunkX, chunkZ);
    }

    private enum Site {
        LAND, UNDERGROUND, MOUNTAIN, DESERT, JUNGLE, OCEAN, SWAMP, NETHER;

        boolean floor() { return this == OCEAN || this == SWAMP; }
        boolean airPocket() { return this == UNDERGROUND || this == MOUNTAIN; }
        boolean followSurface() { return this == LAND || this == JUNGLE || floor(); }
        boolean vines() { return this == JUNGLE || this == SWAMP; }
        float moss() { return this == JUNGLE || this == OCEAN ? .8F : this == SWAMP ? .5F : this == DESERT || this == NETHER ? 0 : .2F; }
    }

    public static final class Start extends StructureStart {
        public Start() { }

        private Start(WorldServer world, int chunkX, int chunkZ) {
            this(world, chunkX, chunkZ, null);
        }

        private Start(WorldServer world, int chunkX, int chunkZ, @Nullable FFDFeature.View netherTerrain) {
            this(world, chunkX, chunkZ, netherTerrain, false);
        }

        private Start(WorldServer world, int chunkX, int chunkZ, @Nullable FFDFeature.View netherTerrain, boolean unresolvedNether) {
            super(chunkX, chunkZ);
            Random random = new Random(world.getSeed());
            random.setSeed((long) chunkX * random.nextLong() ^ (long) chunkZ * random.nextLong() ^ world.getSeed());
            BlockPos base = new BlockPos(chunkX * 16, 0, chunkZ * 16);
            boolean nether = world.provider.getDimension() == -1;
            Biome biome = nether ? null : world.getBiomeProvider().getBiome(base.add(8, 0, 8));
            Site site = nether ? Site.NETHER : selectSite(world, biome, random);
            String name = random.nextFloat() < .05F ? "giant_portal_" + (1 + random.nextInt(3)) : "portal_" + (1 + random.nextInt(10));
            TemplateManager manager = world.getSaveHandler().getStructureTemplateManager();
            Template template = load(manager, name);
            Rotation rotation = FFDEnumValues.rotation(random.nextInt(4));
            Mirror mirror = random.nextFloat() < .5F ? Mirror.NONE : Mirror.FRONT_BACK;
            BlockPos size = template.getSize();
            BlockPos origin = templateOrigin(base, size, rotation);
            StructureBoundingBox box = templateBounds(origin, size, rotation, mirror);
            int height = unresolvedNether ? initialNetherHeight(random) : netherTerrain == null ? height(world, random, site, box)
                    : existingNetherHeight(netherTerrain, random, box, FFDHeightHooks.minY(world) + 15);
            BlockPos middle = center(box);
            boolean cold = site != Site.NETHER && site != Site.JUNGLE && site != Site.DESERT && site != Site.SWAMP
                    && biome.getTemperature(new BlockPos(middle.getX(), height, middle.getZ())) < .15F;
            components.add(new Piece(template, name, origin.up(height), rotation, mirror, site, cold, random.nextLong()));
            updateBoundingBox();
        }

        private static int existingNetherHeight(IBlockAccess world, Random random, StructureBoundingBox box, int minimum) {
            return existingNetherHeight(world, initialNetherHeight(random), box, minimum);
        }

        public static Site selectSite(World world, Biome biome, Random random) {
            if (world.provider.getDimension() == -1) return Site.NETHER;
            if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.OCEAN)) return Site.OCEAN;
            if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.SWAMP)) return Site.SWAMP;
            if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.JUNGLE)) return Site.JUNGLE;
            if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.SANDY)
                    && BiomeDictionary.hasType(biome, BiomeDictionary.Type.DRY)
                    && !BiomeDictionary.hasType(biome, BiomeDictionary.Type.MESA)) return Site.DESERT;
            boolean mountain = BiomeDictionary.hasType(biome, BiomeDictionary.Type.MOUNTAIN)
                    || BiomeDictionary.hasType(biome, BiomeDictionary.Type.HILLS) || BiomeDictionary.hasType(biome, BiomeDictionary.Type.MESA);
            return random.nextFloat() >= .5F ? Site.LAND : mountain ? Site.MOUNTAIN : Site.UNDERGROUND;
        }

        public static int existingNetherHeight(WorldServer world, Random random, StructureBoundingBox box, int minimum) {
            return existingNetherHeight((IBlockAccess) world, random, box, minimum);
        }

        private static int initialNetherHeight(Random random) {
            return random.nextFloat() < .5F ? inclusive(random, 27, 29) : inclusive(random, 29, 100);
        }

        private static int existingNetherHeight(IBlockAccess world, int height, StructureBoundingBox box, int minimum) {
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            for (; height > minimum; height--) {
                int supported = 0;
                for (int corner = 0; corner < 4; corner++) {
                    int blockX = corner < 2 ? box.minX : box.maxX;
                    int blockZ = (corner & 1) == 0 ? box.minZ : box.maxZ;
                    IBlockState state = world.getBlockState(cursor.setPos(blockX, height, blockZ));
                    if (state.getMaterial() != Material.AIR) supported++;
                }
                if (supported >= 3) break;
            }
            return height;
        }

        @Override
        public void generateStructure(@Nonnull World world, @Nonnull Random random, StructureBoundingBox bounds) {
            super.generateStructure(world, random, new StructureBoundingBox(bounds.minX, FFDHeightHooks.minY(world),
                    bounds.minZ, bounds.maxX, FFDHeightHooks.maxYExclusive(world) - 1, bounds.maxZ));
        }

        static int modernNetherHeight(NetherNoise noise, Random random, StructureBoundingBox box, int minimum) {
            int height = random.nextFloat() < .5F ? inclusive(random, 27, 29) : inclusive(random, 29, 100);
            if (height <= minimum || height < NetherGeneration.SEA_LEVEL) return height;
            Long2ObjectOpenHashMap<float[]> lattices = new Long2ObjectOpenHashMap<>(4);
            float[][] corners = new float[4][];
            for (int corner = 0; corner < 4; corner++) {
                int chunkX = (corner < 2 ? box.minX : box.maxX) >> 4;
                int chunkZ = ((corner & 1) == 0 ? box.minZ : box.maxZ) >> 4;
                long key = ChunkPos.asLong(chunkX, chunkZ);
                float[] lattice = lattices.get(key);
                if (lattice == null) {
                    lattice = noise.lattice(chunkX, chunkZ);
                    lattices.put(key, lattice);
                }
                corners[corner] = lattice;
            }
            for (; height > minimum; height--) {
                int supported = 0;
                for (int corner = 0; corner < 4; corner++) {
                    int blockX = corner < 2 ? box.minX : box.maxX;
                    int blockZ = (corner & 1) == 0 ? box.minZ : box.maxZ;
                    if (height < NetherGeneration.SEA_LEVEL
                        || NetherNoise.density(corners[corner], blockX & 15, height, blockZ & 15) > 0) supported++;
                }
                if (supported >= 3) break;
            }
            return height;
        }

        public static int height(WorldServer world, Random random, Site site, StructureBoundingBox box) {
            int minimum = FFDHeightHooks.minY(world) + 15;
            BlockPos center = center(box);
            if (site == Site.NETHER) {
                if (!NetherGeneration.isModern(world)) return existingNetherHeight(world, random, box, minimum);
                return modernNetherHeight(NetherGeneration.source(world).noise(), random, box, minimum);
            }
            IntBinaryOperator heights = site.floor() ? FFDStructureTerrain.floorHeights(world) : FFDStructureTerrain.heights(world);
            int surface = heights.applyAsInt(center.getX(), center.getZ()) - 1;
            int maximum = surface - box.getYSize();
            int height = site == Site.DESERT ? maximum + inclusive(random, 2, 8)
                    : site.airPocket() ? inclusive(random, site == Site.MOUNTAIN ? 70 : minimum, maximum) : surface;
            IntIntFunction<IBlockState[]> sampler = FFDStructureTerrain.columns(world);
            IBlockState[][] columns = {sampler.apply(box.minX, box.minZ), sampler.apply(box.minX, box.maxZ),
                    sampler.apply(box.maxX, box.minZ), sampler.apply(box.maxX, box.maxZ)};
            int bottom = FFDHeightHooks.minY(world);
            for (; height > minimum; height--) {
                int supported = 0;
                for (IBlockState[] column : columns) {
                    int offset = height - bottom;
                    if (column == null || offset < 0 || offset >= column.length) continue;
                    Material material = column[offset].getMaterial();
                    if (site.floor() ? material.blocksMovement() : material != Material.AIR) supported++;
                }
                if (supported >= 3) break;
            }
            return height;
        }
    }

    public static final class Piece extends StructureComponent {
        private Template template;
        private String name;
        private BlockPos origin;
        private Rotation rotation;
        private Mirror mirror;
        private Site site;
        private boolean cold;
        private long seed;
        private StructureBoundingBox frame;

        public Piece() { }

        private Piece(Template template, String name, BlockPos origin, Rotation rotation, Mirror mirror, Site site, boolean cold, long seed) {
            super(0);
            this.template = template;
            this.name = name;
            this.origin = origin;
            this.rotation = rotation;
            this.mirror = mirror;
            this.site = site;
            this.cold = cold;
            this.seed = seed;
            updateBounds();
        }

        public void updateBounds() {
            frame = templateBounds(origin, template.getSize(), rotation, mirror);
            BlockPos center = center(frame);
            int radius = SPREAD.length;
            boundingBox = new StructureBoundingBox(Math.min(frame.minX - 1, center.getX() - radius), frame.minY - 12,
                    Math.min(frame.minZ - 1, center.getZ() - radius), Math.max(frame.maxX + 1, center.getX() + radius),
                    frame.maxY + 1, Math.max(frame.maxZ + 1, center.getZ() + radius));
        }

        @Override protected void writeStructureToNBT(NBTTagCompound tag) {
            tag.setString("Template", name);
            tag.setLong("Origin", origin.toLong());
            tag.setByte("Rotation", FFDTransformIds.rotation(rotation));
            tag.setByte("Mirror", FFDTransformIds.mirror(mirror));
            tag.setString("Site", site.name());
            tag.setBoolean("Cold", cold);
            tag.setLong("Seed", seed);
        }

        @Override
        protected void readStructureFromNBT(NBTTagCompound tag, @Nonnull TemplateManager manager) {
            name = tag.getString("Template");
            origin = BlockPos.fromLong(tag.getLong("Origin"));
            rotation = FFDTransformIds.rotation(tag, "Rotation");
            mirror = FFDTransformIds.mirror(tag, "Mirror");
            site = Site.valueOf(tag.getString("Site"));
            cold = tag.getBoolean("Cold");
            seed = tag.getLong("Seed");
            template = load(manager, name);
            updateBounds();
        }

        @Override
        public boolean addComponentParts(@Nonnull World world, @Nonnull Random random, @Nonnull StructureBoundingBox bounds) {
            PlacementSettings settings = new PlacementSettings().setRotation(rotation).setMirror(mirror)
                    .setBoundingBox(bounds).setIgnoreEntities(true).setSeed(seed);
            template.addBlocksToWorld(world, origin, (level, position, block) -> {
                if (!bounds.isVecInside(position)) return null;
                IBlockState old = level.getBlockState(position);
                if (protectedBlock(old)) return null;
                IBlockState state = ageBlock(position, block.blockState);
                if (state == null) return null;
                if (old.getMaterial() == Material.LAVA && !state.isFullCube()) state = Blocks.LAVA.getDefaultState();
                return new Template.BlockInfo(block.pos, state, block.tileentityData == null ? null : block.tileentityData.copy());
            }, settings, 2);
            spread(world, bounds);
            return true;
        }

        @Nullable
        private IBlockState ageBlock(BlockPos position, IBlockState state) {
            if (state.getBlock() == Blocks.STRUCTURE_VOID || state.getBlock() == Blocks.STRUCTURE_BLOCK
                    || state.getBlock() == Blocks.AIR && !site.airPocket()) return null;
            Random aging = new Random(positionSeed(position));
            if (state.getMaterial() == Material.LAVA && site.floor()) state = Blocks.MAGMA.getDefaultState();
            else if (state.getMaterial() == Material.LAVA && cold) state = Blocks.NETHERRACK.getDefaultState();
            else if (state.getMaterial() == Material.LAVA && site != Site.NETHER && aging.nextFloat() < .2F) state = Blocks.MAGMA.getDefaultState();
            return age(state, aging);
        }

        public IBlockState age(IBlockState state, Random random) {
            if (state.getBlock() == Blocks.GOLD_BLOCK && random.nextFloat() < .3F) return Blocks.AIR.getDefaultState();
            if (state.getBlock() == Blocks.NETHERRACK && !cold && random.nextFloat() < .07F) return Blocks.MAGMA.getDefaultState();
            if (state.getBlock() == Blocks.OBSIDIAN && random.nextFloat() < .15F) return material(FFDBlocks.CRYING_OBSIDIAN, state);
            if ((state.getBlock() == Blocks.STONEBRICK && (state.getValue(BlockStoneBrick.VARIANT) == BlockStoneBrick.EnumType.DEFAULT
                    || state.getValue(BlockStoneBrick.VARIANT) == BlockStoneBrick.EnumType.CHISELED)
                    || state.getBlock() == Blocks.STONE) && random.nextFloat() < .5F) {
                IBlockState normalStair = randomStair(Blocks.STONE_BRICK_STAIRS.getDefaultState(), random);
                IBlockState mossyStair = randomStair(decor("mossy_stone_brick_stairs", Blocks.STONE_BRICK_STAIRS.getDefaultState()), random);
                boolean mossy = random.nextFloat() < site.moss();
                state = random.nextBoolean() ? mossy ? mossyStair : normalStair
                        : Blocks.STONEBRICK.getDefaultState().withProperty(BlockStoneBrick.VARIANT,
                                mossy ? BlockStoneBrick.EnumType.MOSSY : BlockStoneBrick.EnumType.CRACKED);
            } else if (state.getBlock() instanceof BlockStairs && random.nextFloat() < .5F) {
                if (random.nextFloat() < site.moss()) {
                    state = random.nextBoolean() ? copyStair(state, decor("mossy_stone_brick_stairs", state))
                            : decor("mossy_stone_brick_slab", Blocks.STONE_SLAB.getStateFromMeta(5));
                } else state = random.nextBoolean() ? decor("stone_slab", Blocks.STONE_SLAB.getDefaultState()) : Blocks.STONE_SLAB.getStateFromMeta(5);
            } else if (state.getBlock() instanceof BlockSlab && random.nextFloat() < site.moss()) {
                IBlockState mossy = decor(((BlockSlab) state.getBlock()).isDouble() ? "mossy_stone_brick_double_slab"
                        : "mossy_stone_brick_slab", state);
                state = mossy.getPropertyKeys().contains(BlockSlab.HALF) ? mossy.withProperty(BlockSlab.HALF, state.getValue(BlockSlab.HALF)) : mossy;
            } else if (state.getBlock() instanceof BlockWall && random.nextFloat() < site.moss()) {
                state = decor("mossy_stone_brick_wall", state);
            }
            if (site != Site.NETHER) return state;
            if (state.getBlock() == Blocks.STONE) return material(FFDBlocks.POLISHED_BLACKSTONE, state);
            if (state.getBlock() == Blocks.STONEBRICK) {
                BlockStoneBrick.EnumType variant = state.getValue(BlockStoneBrick.VARIANT);
                return material(variant == BlockStoneBrick.EnumType.CRACKED ? FFDBlocks.CRACKED_POLISHED_BLACKSTONE_BRICKS
                        : variant == BlockStoneBrick.EnumType.CHISELED ? FFDBlocks.CHISELED_POLISHED_BLACKSTONE
                        : FFDBlocks.POLISHED_BLACKSTONE_BRICKS, state);
            }
            String path = state.getBlock().getRegistryName().getResourcePath();
            if (state.getBlock() == Blocks.STONE_BRICK_STAIRS || "mossy_stone_brick_stairs".equals(path)) {
                return copyStair(state, material(FFDBlocks.POLISHED_BLACKSTONE_BRICK_STAIRS, state));
            }
            if (state.getBlock() instanceof BlockSlab) {
                boolean brick = "mossy_stone_brick_slab".equals(path) || "mossy_stone_brick_double_slab".equals(path)
                        || (state.getBlock() == Blocks.STONE_SLAB || state.getBlock() == Blocks.DOUBLE_STONE_SLAB)
                        && state.getValue(BlockStoneSlab.VARIANT).getMetadata() == 5;
                boolean doubled = ((BlockSlab) state.getBlock()).isDouble();
                IBlockState replacement = material(brick ? doubled ? FFDBlocks.POLISHED_BLACKSTONE_BRICK_DOUBLE_SLAB : FFDBlocks.POLISHED_BLACKSTONE_BRICK_SLAB
                        : doubled ? FFDBlocks.POLISHED_BLACKSTONE_DOUBLE_SLAB : FFDBlocks.POLISHED_BLACKSTONE_SLAB, state);
                return !doubled && replacement.getPropertyKeys().contains(BlockSlab.HALF)
                        ? replacement.withProperty(BlockSlab.HALF, state.getValue(BlockSlab.HALF)) : replacement;
            }
            if ("stone_brick_wall".equals(path) || "mossy_stone_brick_wall".equals(path)) return material(FFDBlocks.POLISHED_BLACKSTONE_BRICK_WALL, state);
            if (state.getBlock() == Blocks.IRON_BARS) return material(FFDBlocks.IRON_CHAIN, state);
            return state;
        }

        public static IBlockState decor(String name, IBlockState fallback) {
            try { return FFDJigsawPlacement.parseFinalState("farmers_future_delight:" + name); }
            catch (IllegalArgumentException exception) { return fallback; }
        }

        public static IBlockState randomStair(IBlockState state, Random random) {
            return state.withProperty(BlockStairs.FACING, EnumFacing.HORIZONTALS[random.nextInt(4)])
                    .withProperty(BlockStairs.HALF, random.nextBoolean() ? BlockStairs.EnumHalf.TOP : BlockStairs.EnumHalf.BOTTOM);
        }

        public static IBlockState copyStair(IBlockState original, IBlockState replacement) {
            return replacement.withProperty(BlockStairs.FACING, original.getValue(BlockStairs.FACING))
                    .withProperty(BlockStairs.HALF, original.getValue(BlockStairs.HALF));
        }

        public void spread(World world, StructureBoundingBox bounds) {
            spreadBlocks(world, bounds, spreadOffset());
        }

        private void spreadBlocks(IBlockAccess area, StructureBoundingBox bounds, int offset) {
            BlockPos center = center(frame);
            for (int blockX = Math.max(bounds.minX, boundingBox.minX); blockX <= Math.min(bounds.maxX, boundingBox.maxX); blockX++) {
                for (int blockZ = Math.max(bounds.minZ, boundingBox.minZ); blockZ <= Math.min(bounds.maxZ, boundingBox.maxZ); blockZ++) {
                    int distance = Math.abs(blockX - center.getX()) + Math.abs(blockZ - center.getZ()) + offset;
                    BlockPos floor = new BlockPos(blockX, frame.minY, blockZ);
                    Random random = new Random(positionSeed(floor));
                    if (distance < SPREAD.length && random.nextDouble() < SPREAD[distance]) {
                        BlockPos surface = site == Site.NETHER ? floor : findSurfaceBlock(area, floor);
                        if (!site.followSurface() && surface.getY() > floor.getY()) surface = floor;
                        if (Math.abs(surface.getY() - floor.getY()) <= 3 && replaceable(area.getBlockState(surface))) {
                            placeGroundBlock(area, random, surface);
                            dripBlocks(area, random, surface.down());
                            if (site == Site.JUNGLE && random.nextBoolean()) plantLeaves(area, surface.up());
                        }
                    }
                    if (blockX > frame.minX && blockX < frame.maxX && blockZ > frame.minZ && blockZ < frame.maxZ
                            && area.getBlockState(floor).getBlock() == Blocks.NETHERRACK) dripBlocks(area, random, floor.down());
                    if (!site.vines() || blockX < frame.minX || blockX > frame.maxX || blockZ < frame.minZ || blockZ > frame.maxZ) continue;
                    for (int height = frame.minY; height <= frame.maxY; height++) {
                        BlockPos support = new BlockPos(blockX, height, blockZ);
                        EnumFacing side = EnumFacing.HORIZONTALS[random.nextInt(4)];
                        BlockPos adjacent = support.offset(side);
                        if (bounds.isVecInside(adjacent) && area.isAirBlock(adjacent)
                                && area.getBlockState(support).isSideSolid(area, support, side)) {
                            spreadBlock(area, adjacent, Blocks.VINE.getDefaultState()
                                    .withProperty(BlockVine.getPropertyFor(side.getOpposite()), true));
                        }
                        if (site == Site.JUNGLE && random.nextBoolean() && area.getBlockState(support).getBlock() == Blocks.NETHERRACK) plantLeaves(area, support.up());
                    }
                }
            }
        }

        private int spreadOffset() {
            return new Random(seed).nextInt(Math.max(1, 8 - (frame.getXSize() + frame.getZSize()) / 4));
        }

        public BlockPos findSurface(World world, BlockPos base) {
            int height = site.floor() ? world.getTopSolidOrLiquidBlock(base).getY() : world.getHeight(base).getY();
            return new BlockPos(base.getX(), height - 1, base.getZ());
        }

        private BlockPos findSurfaceBlock(IBlockAccess area, BlockPos base) {
            if (area instanceof World) return findSurface((World) area, base);
            FFDFeature.View view = (FFDFeature.View) area;
            int x = base.getX(), z = base.getZ();
            int upper = Math.min(view.maxYExclusive(),
                    Math.max(view.height(Height.WORLD_SURFACE, x, z), frame.maxY + 5));
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, upper, z);
            for (int y = upper - 1, min = view.minY(); y >= min; y--) {
                pos.setY(y);
                IBlockState state = view.get(x, y, z);
                if (site.floor() ? state.getMaterial().blocksMovement()
                                && !state.getBlock().isLeaves(state, area, pos)
                                && !state.getBlock().isFoliage(area, pos)
                        : state.getLightOpacity(area, pos) != 0) return pos.toImmutable();
            }
            return new BlockPos(x, view.minY() - 1, z);
        }

        public void drip(World world, Random random, BlockPos start) {
            dripBlocks(world, random, start);
        }

        private void dripBlocks(IBlockAccess area, Random random, BlockPos start) {
            placeGroundBlock(area, random, start);
            for (int depth = 1; depth <= 8 && random.nextFloat() < .5F; depth++) placeGroundBlock(area, random, start.down(depth));
        }

        public void placeGround(World world, Random random, BlockPos position) {
            placeGroundBlock(world, random, position);
        }

        private void placeGroundBlock(IBlockAccess area, Random random, BlockPos position) {
            if (position.getY() >= FFDFeatureAccess.minY(area) && replaceable(area.getBlockState(position))) {
                spreadBlock(area, position, (!cold && random.nextFloat() < .07F ? Blocks.MAGMA : Blocks.NETHERRACK).getDefaultState());
            }
        }

        public boolean replaceable(IBlockState state) {
            return state.getBlock() != Blocks.AIR && state.getBlock() != Blocks.OBSIDIAN
                    && state.getBlock() != FFDBlocks.CRYING_OBSIDIAN && !protectedBlock(state)
                    && (site == Site.NETHER || state.getMaterial() != Material.LAVA);
        }

        public void leaves(World world, BlockPos position) {
            plantLeaves(world, position);
        }

        private void plantLeaves(IBlockAccess area, BlockPos position) {
            if (area.isAirBlock(position)) spreadBlock(area, position, Blocks.LEAVES.getStateFromMeta(7)
                    .withProperty(BlockLeaves.CHECK_DECAY, false));
        }

        private static void spreadBlock(IBlockAccess area, BlockPos pos, IBlockState state) {
            if (area instanceof World) {
                ((World) area).setBlockState(pos, state, 2);
                return;
            }
            FFDFeatureBuffer buffer = (FFDFeatureBuffer) area;
            if (pos.getY() < buffer.minY() || pos.getY() >= buffer.maxYExclusive()) return;
            IBlockState old = buffer.getBlockState(pos);
            if (old != state) TemplateBlockActions.put(buffer, pos, old, state, false, 2);
        }

        public long positionSeed(BlockPos position) {
            long mixed = (position.getX() * 3129871L) ^ (long) position.getZ() * 116129781L ^ position.getY();
            return seed ^ (mixed * mixed * 42317861L + mixed * 11L);
        }
    }

    public static boolean protectedBlock(IBlockState state) {
        return state.getBlock() == Blocks.BEDROCK || state.getBlock() == Blocks.MOB_SPAWNER
                || state.getBlock() == Blocks.CHEST || state.getBlock() == Blocks.END_PORTAL_FRAME;
    }

    public static IBlockState material(Block block, IBlockState fallback) {
        IBlockState state = FFDItems.effectiveBlockState(block);
        return state == null ? fallback : state;
    }

    public static int inclusive(Random random, int low, int high) {
        return low < high ? low + random.nextInt(high - low + 1) : high;
    }

    public static Template load(TemplateManager manager, String name) {
        return FFDJigsawPlacement.readTemplate(manager, new ResourceLocation(FarmerFutureDelight.MODID, "ruined_portal/" + name));
    }

    public static StructureBoundingBox templateBounds(BlockPos origin, BlockPos size, Rotation rotation, Mirror mirror) {
        PlacementSettings settings = new PlacementSettings().setRotation(rotation).setMirror(mirror);
        return new StructureBoundingBox(origin, origin.add(Template.transformedBlockPos(settings, size.add(-1, -1, -1))));
    }

    public static BlockPos center(StructureBoundingBox box) {
        return new BlockPos(box.minX + box.getXSize() / 2, box.minY + box.getYSize() / 2, box.minZ + box.getZSize() / 2);
    }
}
