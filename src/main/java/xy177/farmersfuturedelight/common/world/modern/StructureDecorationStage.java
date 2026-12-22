package xy177.farmersfuturedelight.common.world.modern;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.BlockStateContainer;
import net.minecraft.world.chunk.Chunk;
import xy177.farmersfuturedelight.api.biome.StructureDecorationContext;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeDefinition.Stage;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.worldgen.WorldGenVerticalCaveBiomes;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class StructureDecorationStage {
    private static final ObjectArrayList<Registration> REGISTRATIONS = new ObjectArrayList<>();
    private static final ObjectArrayList<TerrainRegistration> TERRAIN_READERS = new ObjectArrayList<>();
    private static final Map<Chunk, BlockStateContainer[]> LOADED_TERRAIN =
            Collections.synchronizedMap(new WeakHashMap<>());

    private StructureDecorationStage() {
    }

    public static void register(Predicate<StructureDecorationContext.ChunkInfo> matches,
                                Consumer<StructureDecorationContext> decorate) {
        REGISTRATIONS.add(new Registration(Objects.requireNonNull(matches), Objects.requireNonNull(decorate), null));
    }

    public static void register(Predicate<StructureDecorationContext.ChunkInfo> matches,
                                Consumer<StructureDecorationContext> decorate,
                                Consumer<StructureDecorationContext> preview) {
        REGISTRATIONS.add(new Registration(Objects.requireNonNull(matches), Objects.requireNonNull(decorate),
                Objects.requireNonNull(preview)));
    }

    public static void registerTerrain(Predicate<StructureDecorationContext.ChunkInfo> matches) {
        registerTerrain(matches, Stage.LOCAL_MODIFICATIONS, Stage.UNDERGROUND_DECORATION, Stage.VEGETATION);
    }

    public static void registerTerrain(Predicate<StructureDecorationContext.ChunkInfo> matches, Stage... stages) {
        EnumSet<Stage> selection = EnumSet.noneOf(Stage.class);
        for (Stage stage : stages) {
            if (!DecorationTerrainSnapshots.isSnapshotStage(stage)) {
                throw new IllegalArgumentException("Unsupported decoration terrain stage: " + stage);
            }
            selection.add(stage);
        }
        if (selection.isEmpty()) throw new IllegalArgumentException("A decoration terrain stage is required");
        TERRAIN_READERS.add(new TerrainRegistration(Objects.requireNonNull(matches), selection));
    }

    public static void decorate(World world, Chunk chunk, WorldGenVerticalCaveBiomes.Access access) {
        if (!(world instanceof WorldServer) || REGISTRATIONS.isEmpty()) return;
        Selection selection = new Selection((WorldServer) world, chunk.x, chunk.z);
        selection.selectStructureCallbacks();
        selection.decorate(chunk, access, access.biomeWriteMaxYExclusive());
    }

    @Nullable
    static Selection select(World world, int chunkX, int chunkZ) {
        if (!(world instanceof WorldServer) || (REGISTRATIONS.isEmpty() && TERRAIN_READERS.isEmpty())) return null;
        Selection selection = new Selection((WorldServer) world, chunkX, chunkZ);
        selection.selectStructureCallbacks();
        selection.selectTerrainReader();
        return selection.callbacks.isEmpty() && selection.reader == null ? null : selection;
    }

    @Nullable
    public static Selection selectTerrain(World world, int chunkX, int chunkZ) {
        if (!(world instanceof WorldServer) || TERRAIN_READERS.isEmpty()) return null;
        Selection selection = new Selection((WorldServer) world, chunkX, chunkZ);
        selection.selectTerrainReader();
        return selection.reader == null ? null : selection;
    }

    private static final class Registration {
        final Predicate<StructureDecorationContext.ChunkInfo> matches;
        final Consumer<StructureDecorationContext> decorate;
        final Consumer<StructureDecorationContext> preview;

        Registration(Predicate<StructureDecorationContext.ChunkInfo> matches,
                     Consumer<StructureDecorationContext> decorate,
                     @Nullable Consumer<StructureDecorationContext> preview) {
            this.matches = matches;
            this.decorate = decorate;
            this.preview = preview;
        }
    }

    private static final class TerrainRegistration {
        final Predicate<StructureDecorationContext.ChunkInfo> matches;
        final EnumSet<Stage> stages;

        TerrainRegistration(Predicate<StructureDecorationContext.ChunkInfo> matches, EnumSet<Stage> stages) {
            this.matches = matches;
            this.stages = stages;
        }
    }

    public static final class Selection implements StructureDecorationContext.ChunkInfo {
        private final WorldServer world;
        private final long seed;
        private final int dimension;
        private final boolean mapFeatures;
        private final int chunkX;
        private final int chunkZ;
        private final ObjectArrayList<Consumer<StructureDecorationContext>> callbacks = new ObjectArrayList<>();
        private final EnumSet<Stage> terrainStages = EnumSet.noneOf(Stage.class);
        private DecorationTerrainSnapshots.Reader reader;
        private BlockStateContainer[] localTerrain;

        Selection(WorldServer world, int chunkX, int chunkZ) {
            this.world = world;
            seed = world.getSeed();
            dimension = world.provider.getDimension();
            mapFeatures = world.getWorldInfo().isMapFeaturesEnabled();
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
        }

        public void selectStructureCallbacks() {
            Object[] registrationArray = REGISTRATIONS.elements();
            int registrationCount = REGISTRATIONS.size();
            for (int registrationIndex = 0; registrationIndex < registrationCount; registrationIndex++) {
                Registration registration = (Registration) registrationArray[registrationIndex];
                if (registration.matches.test(this)) callbacks.add(registration.decorate);
            }
        }

        private void selectTerrainReader() {
            Object[] registrationArray = TERRAIN_READERS.elements();
            int registrationCount = TERRAIN_READERS.size();
            for (int registrationIndex = 0; registrationIndex < registrationCount; registrationIndex++) {
                TerrainRegistration registration = (TerrainRegistration) registrationArray[registrationIndex];
                if (!terrainStages.containsAll(registration.stages) && registration.matches.test(this)) {
                    terrainStages.addAll(registration.stages);
                }
            }
            if (!terrainStages.isEmpty()) reader = new DecorationTerrainSnapshots.Reader(world, chunkX, chunkZ);
        }

        boolean capturesTerrain(Stage stage) {
            return terrainStages.contains(stage);
        }

        public void decorate(Chunk chunk, WorldGenVerticalCaveBiomes.Access access, int maxYExclusive) {
            if (callbacks.isEmpty()) return;
            Context context = new Context(this, access, maxYExclusive);
            try {
                Object[] callbackArray = callbacks.elements();
                int callbackCount = callbacks.size();
                for (int callbackIndex = 0; callbackIndex < callbackCount; callbackIndex++) {
                    Consumer<StructureDecorationContext> callback = (Consumer<StructureDecorationContext>) callbackArray[callbackIndex];
                    callback.accept(context);
                }
                context.saveColumns();
                LOADED_TERRAIN.put(chunk, DecorationTerrainSnapshots.capture(chunkX, chunkZ, access, maxYExclusive));
            } finally {
                context.active = false;
            }
        }

        public boolean readsDecorationTerrain() { return reader != null; }

        public void enableTerrainPreview(DecorationTerrainSnapshots.Previewer previewer) {
            if (reader != null) reader.previewer = previewer;
        }

        void markPreview() {
            reader.preview = true;
        }

        @Nullable
        public DecorationTerrainSnapshots.Reader previewReader() {
            return reader != null && reader.preview ? reader : null;
        }

        @Nullable
        DecorationTerrainSnapshots.Reader preCarverReader() {
            return reader;
        }

        public DecorationTerrainSnapshots.Terrain preparePreview(WorldGenVerticalCaveBiomes.Access access,
                                                                  int maxYExclusive, Runnable underground) {
            boolean vegetation = capturesTerrain(Stage.VEGETATION);
            reader.current = new DecorationTerrainSnapshots.Terrain(maxYExclusive, localTerrain,
                    captureTerrain(Stage.UNDERGROUND_DECORATION, access, maxYExclusive),
                    vegetation ? () -> previewVegetation(access, maxYExclusive, underground) : null);
            return reader.current;
        }

        private BlockStateContainer[] previewVegetation(WorldGenVerticalCaveBiomes.Access access, int maxYExclusive,
                                                        Runnable underground) {
            underground.run();
            Context context = new Context(this, access, maxYExclusive, true);
            try {
                Object[] registrationArray = REGISTRATIONS.elements();
                int registrationCount = REGISTRATIONS.size();
                for (int registrationIndex = 0; registrationIndex < registrationCount; registrationIndex++) {
                    Registration registration = (Registration) registrationArray[registrationIndex];
                    if (registration.preview != null && registration.matches.test(this)) {
                        registration.preview.accept(context);
                    }
                }
                return DecorationTerrainSnapshots.capture(chunkX, chunkZ, access, maxYExclusive);
            } finally {
                context.active = false;
            }
        }

        @Nullable
        private BlockStateContainer[] captureTerrain(Stage stage, WorldGenVerticalCaveBiomes.Access access,
                                                     int maxYExclusive) {
            return capturesTerrain(stage) ? DecorationTerrainSnapshots.capture(chunkX, chunkZ, access, maxYExclusive)
                    : null;
        }

        public DecorationTerrainSnapshots.Terrain localPreview(int maxYExclusive) {
            return new DecorationTerrainSnapshots.Terrain(maxYExclusive, localTerrain, null);
        }

        @Nullable
        DecorationTerrainSnapshots.Terrain reusableLocalPreview(int maxYExclusive) {
            return localTerrain != null && !reader.preview && !reader.previewStatusRead
                    ? localPreview(maxYExclusive) : null;
        }

        public void beforeLocalModifications(WorldGenVerticalCaveBiomes.Access access, int maxYExclusive) {
            localTerrain = captureTerrain(Stage.LOCAL_MODIFICATIONS, access, maxYExclusive);
        }

        @Nullable
        public DecorationTerrainSnapshots.Reader beforeUnderground(WorldGenVerticalCaveBiomes.Access access,
                                                                    int maxYExclusive) {
            if (reader != null) {
                reader.current = new DecorationTerrainSnapshots.Terrain(maxYExclusive, localTerrain,
                        captureTerrain(Stage.UNDERGROUND_DECORATION, access, maxYExclusive));
                localTerrain = null;
            }
            return reader;
        }

        @Nullable
        public DecorationTerrainSnapshots.Reader beforeVegetation(Chunk chunk, WorldGenVerticalCaveBiomes.Access access,
                                                                   int maxYExclusive) {
            if (reader != null) {
                BlockStateContainer[] vegetation = null;
                if (capturesTerrain(Stage.VEGETATION)) {
                    vegetation = LOADED_TERRAIN.get(chunk);
                    if (vegetation == null) {
                        vegetation = DecorationTerrainSnapshots.capture(chunkX, chunkZ, access, maxYExclusive);
                    }
                }
                DecorationTerrainSnapshots.remember(chunk, reader.current, vegetation);
            }
            return reader;
        }

        @Override
        public long getWorldSeed() { return seed; }

        @Override
        public int getDimension() { return dimension; }

        @Override
        public boolean isMapFeaturesEnabled() { return mapFeatures; }

        @Override
        public int getChunkX() { return chunkX; }

        @Override
        public int getChunkZ() { return chunkZ; }
    }

    private static final class Context implements StructureDecorationContext {
        private final Selection selection;
        private final WorldGenVerticalCaveBiomes.Access access;
        private final int maxYExclusive;
        private final boolean preview;
        private final LongLinkedOpenHashSet retained = new LongLinkedOpenHashSet();
        private final Long2ObjectOpenHashMap<Optional<IBlockState[]>> neighbors = new Long2ObjectOpenHashMap<>();
        private boolean active = true;

        Context(Selection selection, WorldGenVerticalCaveBiomes.Access access, int maxYExclusive) {
            this(selection, access, maxYExclusive, false);
        }

        Context(Selection selection, WorldGenVerticalCaveBiomes.Access access, int maxYExclusive, boolean preview) {
            this.selection = selection;
            this.access = access;
            this.maxYExclusive = maxYExclusive;
            this.preview = preview;
        }

        @Override
        public ChunkInfo getChunk() { return selection; }

        @Override
        public boolean isTerrainPreview() { return preview; }

        @Override
        public WorldServer getWorld() {
            checkActive();
            if (preview) throw new IllegalStateException("Structure terrain previews only expose staged block access");
            return selection.world;
        }

        @Override
        public int getMinY() { return FFDModernWorldgenData.MIN_Y; }

        @Override
        public int getMaxYExclusive() { return maxYExclusive; }

        @Override
        public boolean isTargetChunk(int x, int z) { return access.isTargetChunk(x, z); }

        @Override
        public boolean hasDecorationColumn(int x, int z) {
            checkActive();
            return isTargetChunk(x, z) || neighbor(x, z).isPresent();
        }

        @Override
        public void retainColumn(int x, int z) {
            checkActive();
            if (!isTargetChunk(x, z)) throw new IllegalArgumentException("Column is outside the decoration chunk");
            if (!preview) retained.add(ChunkPos.asLong(x, z));
        }

        @Override
        public IBlockState getBlockState(int x, int y, int z) {
            checkActive();
            if (y < getMinY() || y >= maxYExclusive) return Blocks.AIR.getDefaultState();
            if (isTargetChunk(x, z)) return access.getState(x, y, z);
            IBlockState[] states = neighbor(x, z).orElse(null);
            return states == null ? access.getPlanningState(x, y, z) : states[y - getMinY()];
        }

        @Override
        public int getOceanFloorY(int x, int z) {
            for (int y = maxYExclusive - 1; y >= getMinY(); y--) {
                if (getBlockState(x, y, z).getMaterial().isSolid()) return y;
            }
            return getMinY() - 1;
        }

        @Override
        public boolean setBlockState(int x, int y, int z, IBlockState state) {
            checkActive();
            if (!canWrite(x, y, z)) return false;
            access.setState(x, y, z, Objects.requireNonNull(state));
            return access.getState(x, y, z).equals(state);
        }

        @Override
        public void markFluidUpdate(int x, int y, int z) {
            checkActive();
            if (!preview && canWrite(x, y, z)) access.markFluidUpdate(x, y, z, true);
        }

        private boolean canWrite(int x, int y, int z) {
            return isTargetChunk(x, z) && y >= getMinY() && y < access.biomeWriteMaxYExclusive();
        }

        private Optional<IBlockState[]> neighbor(int x, int z) {
            long key = ChunkPos.asLong(x, z);
            Optional<IBlockState[]> cached = neighbors.get(key);
            if (cached == null) {
                cached = Optional.ofNullable(readNeighbor(x, z));
                neighbors.put(key, cached);
            }
            return cached;
        }

        @Nullable
        private IBlockState[] readNeighbor(int x, int z) {
            Chunk chunk = selection.world.getChunkProvider().id2ChunkMap.get(ChunkPos.asLong(x >> 4, z >> 4));
            BlockStateContainer[] sections = chunk == null ? null : LOADED_TERRAIN.get(chunk);
            if (sections == null) return StructureDecorationColumns.read(selection.world, x, z);
            IBlockState[] states = new IBlockState[maxYExclusive - getMinY()];
            for (int index = 0; index < states.length; index++) {
                states[index] = sections[index >> 4].get(x & 15, index & 15, z & 15);
            }
            return states;
        }

        private void saveColumns() {
            for (LongIterator it = retained.iterator(); it.hasNext(); ) {
                long key = it.nextLong();
                int x = (int) key;
                int z = (int) (key >> 32);
                IBlockState[] states = new IBlockState[maxYExclusive - getMinY()];
                for (int y = getMinY(); y < maxYExclusive; y++) {
                    states[y - getMinY()] = access.getState(x, y, z);
                }
                StructureDecorationColumns.retain(selection.world, x, z, states);
            }
        }

        private void checkActive() {
            if (!active || !selection.world.isCallingFromMinecraftThread()) {
                throw new IllegalStateException("Structure decoration terrain is available during its server callback");
            }
        }
    }
}
