package xy177.farmersfuturedelight.common.worldgen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraft.world.gen.structure.MapGenStructure;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureStart;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeData;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.common.world.deep.DeepCaves;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class MapGenFFDTrialChambers extends MapGenStructure {
    private static final String ID = "trial_chambers";
    private static final String STORAGE = "FFDTrialChambers";
    private static final Logger LOGGER = LogManager.getLogger(STORAGE);
    private static final JsonObject DEFINITION = readDefinition("structure");
    private static final JsonObject PLACEMENT = readDefinition("structure_set").getAsJsonObject("placement");
    private static final ResourceLocation START_POOL = id(DEFINITION, "start_pool");
    private static final int SPACING = PLACEMENT.get("spacing").getAsInt();
    private static final int SEPARATION = PLACEMENT.get("separation").getAsInt();
    private static final int SALT = PLACEMENT.get("salt").getAsInt();
    private static final int PADDING = DEFINITION.get("dimension_padding").getAsInt();
    private static final int DEPTH = DEFINITION.get("size").getAsInt();
    private static final int DISTANCE = DEFINITION.get("max_distance_from_center").getAsInt();
    private static final int MIN_START = startHeight("min_inclusive");
    private static final int MAX_START = startHeight("max_inclusive");
    private static final Map<World, MapGenFFDTrialChambers> GENERATORS = new WeakHashMap<>();
    private static final Map<World, Set<ChunkPos>> CAVE_VINE_CHECKS = new WeakHashMap<>();
    private final Random placement = new Random();

    private MapGenFFDTrialChambers() {
        range = (DISTANCE + 15) / 16 + 2;
    }

    public static JsonObject readDefinition(String type) {
        try (InputStream input = MapGenFFDTrialChambers.class.getResourceAsStream(
                "/assets/minecraft/worldgen/" + type + "/" + ID + ".json")) {
            if (input == null) throw new IllegalStateException("Missing trial chamber " + type);
            return FFDStructureResources.readJson(input, "Invalid trial chamber " + type);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read trial chamber " + type, e);
        }
    }

    public static int startHeight(String end) {
        return DEFINITION.getAsJsonObject("start_height").getAsJsonObject(end).get("absolute").getAsInt();
    }

    public static ResourceLocation id(JsonObject entry, String name) {
        return new ResourceLocation(entry.get(name).getAsString());
    }

    public static boolean matches(String name) {
        return ID.equalsIgnoreCase(name) || STORAGE.equals(name) || ("minecraft:" + ID).equals(name)
                || (FarmerFutureDelight.MODID + ":" + ID).equals(name);
    }

    @Nullable
    public static MapGenFFDTrialChambers generator(World world) {
        if (Loader.isModLoaded("deeperdepths") || FFDStructureTerrain.isSampling()
                || !(world instanceof WorldServer) || !world.getWorldInfo().isMapFeaturesEnabled()) return null;
        boolean allowed = DeepCaves.isDeepCaves(world) ? FFDConfig.deepCavesTrialChambersGeneration
                : FFDModernStructures.supported(world) && (FFDHeightHooks.isExtended(world)
                        ? FFDConfig.extendedTrialChambersGeneration : FFDConfig.legacyTrialChambersGeneration);
        return allowed ? GENERATORS.computeIfAbsent(world, ignored -> new MapGenFFDTrialChambers()) : null;
    }

    public static void populate(World world, int chunkX, int chunkZ) {
        MapGenFFDTrialChambers generator = generator(world);
        if (generator == null) return;
        generator.generate(world, chunkX, chunkZ, null);
        queueCaveVines(world, chunkX, chunkZ);
        if (generator.generateStructure(world, new Random(world.getSeed() ^ (long) chunkX * 341873128712L
                ^ (long) chunkZ * 132897987541L ^ SALT), new ChunkPos(chunkX, chunkZ))) {
            queueCaveVines(world, chunkX + 1, chunkZ);
            queueCaveVines(world, chunkX, chunkZ + 1);
            queueCaveVines(world, chunkX + 1, chunkZ + 1);
        }
    }

    public static void queueCaveVines(World world, int chunkX, int chunkZ) {
        FFDVerticalBiomeData data = FFDVerticalBiomeManager.storedData(world, chunkX, chunkZ);
        if (data != null && data.trialCaveVinesPending()) {
            CAVE_VINE_CHECKS.computeIfAbsent(world, ignored -> new HashSet<>()).add(new ChunkPos(chunkX, chunkZ));
        }
    }

    static void resumeCaveVines(World world, FFDJigsawStructureStart start) {
        if (!STORAGE.equals(start.storage())) return;
        StructureBoundingBox bounds = start.getBoundingBox();
        for (int z = bounds.minZ >> 4; z <= bounds.maxZ >> 4; z++) {
            for (int x = bounds.minX >> 4; x <= bounds.maxX >> 4; x++) queueCaveVines(world, x, z);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void queueLoadedCaveVines(ChunkEvent.Load event) {
        if (event.getWorld() instanceof WorldServer) {
            queueCaveVines(event.getWorld(), event.getChunk().x, event.getChunk().z);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void finishCaveVines(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)) return;
        Set<ChunkPos> checks = CAVE_VINE_CHECKS.remove(event.world);
        if (checks == null) return;
        MapGenFFDTrialChambers generator = generator(event.world);
        for (ChunkPos pos : checks) {
            Chunk chunk = event.world.getChunkProvider().getLoadedChunk(pos.x, pos.z);
            FFDVerticalBiomeData data = FFDVerticalBiomeManager.storedData(event.world, pos.x, pos.z);
            if (chunk == null || !chunk.isTerrainPopulated() || data == null || !data.trialCaveVinesPending()) continue;
            if (generator != null) {
                if (generator.world == null) generator.generate(event.world, pos.x, pos.z, null);
                if (generator.hasUnplacedSlice(pos)) continue;
            }
            WorldGenVerticalCaveBiomes.placeTrialCaveVines(event.world, chunk);
            data.setTrialCaveVinesPending(false);
            chunk.markDirty();
        }
    }

    public boolean hasUnplacedSlice(ChunkPos pos) {
        int minX = pos.x << 4;
        int minZ = pos.z << 4;
        for (int z = pos.z - range; z <= pos.z + range; z++) {
            for (int x = pos.x - range; x <= pos.x + range; x++) {
                StructureStart start = structureMap.get(ChunkPos.asLong(x, z));
                if (start instanceof FFDJigsawStructureStart && ((FFDJigsawStructureStart) start)
                        .hasUnplacedSlice(minX, minZ, minX + 15, minZ + 15)) return true;
            }
        }
        return false;
    }

    static int addTerrain(World world, int chunkX, int chunkZ, FFDStructureBeard.Builder builder) {
        MapGenFFDTrialChambers generator = generator(world);
        if (generator == null) return -1;
        generator.generate(world, chunkX, chunkZ, null);
        for (int z = chunkZ - generator.range; z <= chunkZ + generator.range; z++) {
            for (int x = chunkX - generator.range; x <= chunkX + generator.range; x++) {
                StructureStart start = generator.structureMap.get(ChunkPos.asLong(x, z));
                if (start instanceof FFDJigsawStructureStart) {
                    ((FFDJigsawStructureStart) start).addTerrain(builder, FFDStructureBeard.Adjustment.ENCAPSULATE);
                }
            }
        }
        return generator.range;
    }

    public static FFDStructureBeard deepCavesTerrain(World world, int chunkX, int chunkZ) {
        FFDStructureBeard.Builder builder = new FFDStructureBeard.Builder(chunkX, chunkZ, 0, DeepCaves.ROOF);
        MapGenFFDAncientCity.addTerrain(world, chunkX, chunkZ, builder);
        addTerrain(world, chunkX, chunkZ, builder);
        return builder.build();
    }

    @Nullable
    public static BlockPos locate(World world, BlockPos origin, boolean unexplored, int radius) {
        if (Loader.isModLoaded("deeperdepths")) {
            DeeperDepthsLocator locator = DeeperDepthsLocator.INSTANCE;
            return locator == null ? null : locator.locate(world, origin, unexplored, radius);
        }
        MapGenFFDTrialChambers generator = generator(world);
        return generator == null ? null : generator.find(world, origin, unexplored, radius);
    }

    private static final class DeeperDepthsLocator {
        private static final int SEPARATION = 16;
        private static final int SALT = 19930381;
        private static final DeeperDepthsLocator INSTANCE = create();
        private final Object config;
        private final Method spacing;
        private final Method height;
        private final Method dimensionAllowed;
        private final Method candidate;

        private DeeperDepthsLocator() throws ReflectiveOperationException {
            Class<?> command = Class.forName("com.deeperdepths.common.commands.CommandLocateDD");
            Class<?> worldConfig = Class.forName("com.deeperdepths.config.WorldConfig");
            config = worldConfig.getField("trial_chambers").get(null);
            spacing = config.getClass().getMethod("getSpawnChances");
            height = config.getClass().getMethod("getMinHeight");
            dimensionAllowed = command.getMethod("isAllowedDimensionTooSpawnIn", int.class);
            candidate = command.getDeclaredMethod("IsTrialChambersAtPos", World.class, int.class, int.class);
            candidate.setAccessible(true);
        }

        @Nullable
        public static DeeperDepthsLocator create() {
            try {
                return new DeeperDepthsLocator();
            } catch (ReflectiveOperationException exception) {
                LOGGER.error("Cannot access Deeper Depths trial chamber placement", exception);
                return null;
            }
        }

        @Nullable
        public BlockPos locate(World world, BlockPos origin, boolean unexplored, int radius) {
            if (!(world instanceof WorldServer) || !world.getWorldInfo().isMapFeaturesEnabled()) return null;
            try {
                int configuredSpacing = (Integer) spacing.invoke(config);
                if (configuredSpacing <= SEPARATION || !(Boolean) dimensionAllowed.invoke(null, world.provider.getDimension())) {
                    return null;
                }
                int y = (Integer) height.invoke(config);
                int centerX = Math.floorDiv(origin.getX() >> 4, configuredSpacing);
                int centerZ = Math.floorDiv(origin.getZ() >> 4, configuredSpacing);
                int spread = configuredSpacing - SEPARATION;
                Random placement = new Random();
                FFDStructureMapReferences references = unexplored ? FFDStructureMapReferences.get(world) : null;
                BlockPos closest = null;
                long distance = Long.MAX_VALUE;
                for (int ring = 0; ring <= radius; ring++) {
                    long minimumDistance = ring == 0 ? 0 : (long) (ring - 1) * configuredSpacing * 16 + 8;
                    if (minimumDistance * minimumDistance > distance) break;
                    for (int z = -ring; z <= ring; z++) {
                        int step = Math.abs(z) == ring ? 1 : ring * 2;
                        for (int x = -ring; x <= ring; x += step) {
                            int regionX = centerX + x;
                            int regionZ = centerZ + z;
                            placement.setSeed(world.getSeed() + regionX * 341873128712L + regionZ * 132897987541L + SALT);
                            int chunkX = regionX * configuredSpacing + (placement.nextInt(spread) + placement.nextInt(spread)) / 2;
                            int chunkZ = regionZ * configuredSpacing + (placement.nextInt(spread) + placement.nextInt(spread)) / 2;
                            int blockX = chunkX * 16 + 8;
                            int blockZ = chunkZ * 16 + 8;
                            long dx = (long) blockX - origin.getX();
                            long dz = (long) blockZ - origin.getZ();
                            long distanceToOrigin = dx * dx + dz * dz;
                            if (distanceToOrigin >= distance
                                    || references != null && references.contains(STORAGE, chunkX, chunkZ)
                                    || !(Boolean) candidate.invoke(null, world, chunkX, chunkZ)) continue;
                            closest = new BlockPos(blockX, y, blockZ);
                            distance = distanceToOrigin;
                        }
                    }
                }
                if (closest != null && references != null) {
                    references.claim(STORAGE, closest.getX() >> 4, closest.getZ() >> 4);
                }
                return closest;
            } catch (ReflectiveOperationException exception) {
                LOGGER.error("Cannot locate Deeper Depths trial chambers", exception);
                return null;
            }
        }
    }

    public static boolean inside(World world, BlockPos position) {
        MapGenFFDTrialChambers generator = generator(world);
        if (generator == null) return false;
        generator.generate(world, position.getX() >> 4, position.getZ() >> 4, null);
        return generator.isInsideStructure(position);
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        if (!event.getWorld().isRemote) {
            GENERATORS.remove(event.getWorld());
            CAVE_VINE_CHECKS.remove(event.getWorld());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void restrictSpawns(WorldEvent.PotentialSpawns event) {
        MapGenFFDTrialChambers generator = GENERATORS.get(event.getWorld());
        if (generator != null && generator.isInsideStructure(event.getPos())) event.getList().clear();
    }

    @Override
    public String getStructureName() {
        return STORAGE;
    }

    @Nullable
    @Override
    public BlockPos getNearestStructurePos(World world, BlockPos origin, boolean unexplored) {
        return find(world, origin, unexplored, 100);
    }

    @Nullable
    public BlockPos find(World world, BlockPos origin, boolean unexplored, int radius) {
        this.world = world;
        int regionX = Math.floorDiv(origin.getX() >> 4, SPACING);
        int regionZ = Math.floorDiv(origin.getZ() >> 4, SPACING);
        FFDStructureMapReferences references = unexplored ? FFDStructureMapReferences.get(world) : null;
        for (int ring = 0; ring <= radius; ring++) {
            StructureStart selected = null;
            BlockPos closest = null;
            for (int z = -ring; z <= ring; z++) {
                for (int x = -ring; x <= ring; x++) {
                    if (Math.abs(x) != ring && Math.abs(z) != ring) continue;
                    ChunkPos candidate = candidate(regionX + x, regionZ + z);
                    if (references != null && references.contains(STORAGE, candidate.x, candidate.z)) continue;
                    generate(world, candidate.x, candidate.z, null);
                    StructureStart start = structureMap.get(ChunkPos.asLong(candidate.x, candidate.z));
                    if (start == null || !start.isSizeableStructure()) continue;
                    BlockPos target = new BlockPos(candidate.x << 4, startY(candidate.x, candidate.z), candidate.z << 4);
                    if (closest == null || target.distanceSq(origin) < closest.distanceSq(origin)) {
                        closest = target;
                        selected = start;
                    }
                }
            }
            if (closest != null) {
                if (references != null) references.claim(STORAGE, selected);
                return closest;
            }
        }
        return null;
    }

    public ChunkPos candidate(int regionX, int regionZ) {
        placement.setSeed(world.getSeed() + regionX * 341873128712L + regionZ * 132897987541L + SALT);
        return new ChunkPos(regionX * SPACING + placement.nextInt(SPACING - SEPARATION),
                regionZ * SPACING + placement.nextInt(SPACING - SEPARATION));
    }

    @Override
    protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
        ChunkPos candidate = candidate(Math.floorDiv(chunkX, SPACING), Math.floorDiv(chunkZ, SPACING));
        if (candidate.x != chunkX || candidate.z != chunkZ || isPopulated(chunkX, chunkZ)) return false;
        BlockPos position = new BlockPos(chunkX * 16 + 8, startY(chunkX, chunkZ), chunkZ * 16 + 8);
        return !FFDVerticalBiomeManager.isBiome(world, position, FFDVerticalBiome.DEEP_DARK);
    }

    public boolean isPopulated(int chunkX, int chunkZ) {
        ChunkProviderServer chunks = ((WorldServer) world).getChunkProvider();
        Chunk loaded = chunks.getLoadedChunk(chunkX, chunkZ);
        if (loaded != null) return loaded.isTerrainPopulated();
        if (!chunks.isChunkGeneratedAt(chunkX, chunkZ)) return false;
        if (!(chunks.chunkLoader instanceof AnvilChunkLoader)) return true;
        try {
            Object[] saved = ((AnvilChunkLoader) chunks.chunkLoader).loadChunk__Async(world, chunkX, chunkZ);
            return saved != null && ((Chunk) saved[0]).isTerrainPopulated();
        } catch (IOException exception) {
            LOGGER.warn("Cannot read population state of chunk {}, {}", chunkX, chunkZ, exception);
            return true;
        }
    }

    public Random structureRandom(int chunkX, int chunkZ) {
        Random random = new Random(world.getSeed());
        long xSeed = random.nextLong();
        long zSeed = random.nextLong();
        random.setSeed(chunkX * xSeed ^ chunkZ * zSeed ^ world.getSeed());
        return random;
    }

    public int startY(int chunkX, int chunkZ) {
        return MIN_START + structureRandom(chunkX, chunkZ).nextInt(MAX_START - MIN_START + 1) + heightOffset();
    }

    public int heightOffset() {
        return DeepCaves.isDeepCaves(world) ? DeepCaves.OFFSET : FFDHeightHooks.isExtended(world) ? 0 : 64;
    }

    @Override
    protected StructureStart getStructureStart(int chunkX, int chunkZ) {
        Random random = structureRandom(chunkX, chunkZ);
        int vanillaY = MIN_START + random.nextInt(MAX_START - MIN_START + 1);
        BlockPos origin = new BlockPos(chunkX << 4, vanillaY + heightOffset(), chunkZ << 4);
        Map<ResourceLocation, ResourceLocation> aliases = new HashMap<>();
        long positional = (long) (origin.getX() * 3129871) ^ (long) origin.getZ() * 116129781L ^ vanillaY;
        positional = (positional * positional * 42317861L + positional * 11L) >> 16;
        Random aliasRandom = new Random(new Random(world.getSeed()).nextLong() ^ positional);
        for (JsonElement binding : DEFINITION.getAsJsonArray("pool_aliases")) {
            JsonObject entry = binding.getAsJsonObject();
            if ("minecraft:random_group".equals(entry.get("type").getAsString())) {
                for (JsonElement target : pick(entry.getAsJsonArray("groups"), aliasRandom).getAsJsonArray()) {
                    JsonObject pair = target.getAsJsonObject();
                    aliases.put(id(pair, "alias"), id(pair, "target"));
                }
            } else {
                aliases.put(id(entry, "alias"), new ResourceLocation(
                        pick(entry.getAsJsonArray("targets"), aliasRandom).getAsString()));
            }
        }
        int maxY = DeepCaves.isDeepCaves(world) ? DeepCaves.ROOF : FFDHeightHooks.maxYExclusive(world);
        FFDJigsawPlacement.Plan plan = FFDJigsawPlacement.plan((WorldServer) world, START_POOL, null, DEPTH,
                origin.down(), random, (x, z) -> origin.getY(), false, null, DISTANCE, false, aliases,
                FFDHeightHooks.minY(world) + PADDING, maxY - PADDING);
        return new FFDJigsawStructureStart(chunkX, chunkZ, STORAGE, plan, random);
    }

    public static JsonElement pick(JsonArray entries, Random random) {
        int total = 0;
        for (JsonElement entry : entries) total += entry.getAsJsonObject().get("weight").getAsInt();
        int choice = random.nextInt(total);
        for (JsonElement entry : entries) {
            JsonObject weighted = entry.getAsJsonObject();
            choice -= weighted.get("weight").getAsInt();
            if (choice < 0) return weighted.get("data");
        }
        throw new IllegalArgumentException("Empty trial chamber pool alias");
    }
}
