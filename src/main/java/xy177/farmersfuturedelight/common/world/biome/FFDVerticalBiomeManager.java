package xy177.farmersfuturedelight.common.world.biome;

import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Biomes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderHell;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.ChunkWatchEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import xy177.farmersfuturedelight.api.biome.EndBiomes;
import xy177.farmersfuturedelight.common.FFDMapIterators;
import xy177.farmersfuturedelight.common.network.FFDNetwork;
import xy177.farmersfuturedelight.common.world.deep.DeepCaves;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationLifecycle;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationScheduler;
import xy177.farmersfuturedelight.common.world.nether.NetherApiCompat;
import xy177.farmersfuturedelight.common.world.nether.NetherBiomeSource;
import xy177.farmersfuturedelight.common.world.nether.NetherGeneration;
import xy177.farmersfuturedelight.common.world.terrain.FFDEndBiomeProvider;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.worldgen.FFDStructureActors;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nullable;
import java.lang.ref.WeakReference;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

public final class FFDVerticalBiomeManager {
    private static final String NBT_VERSION = "FFDVerticalBiomeVersion";
    private static final String NBT_DATA = "FFDVerticalBiomes";
    private static final int DATA_VERSION = 4;
    // The two sides in an integrated game never share columns. A missing server
    // column may need full legacy climate sampling while the renderer reads its page.
    private static final WorldTable CLIENT = new WorldTable();
    private static final WorldTable SERVER = new WorldTable();

    private static WorldTable table(World world) {
        return world != null && world.isRemote ? CLIENT : SERVER;
    }

    public static void put(World world, int chunkX, int chunkZ,
                           FFDVerticalBiomeData data) {
        synchronized (table(world)) {
            WorldState state = stateLocked(world, true);
            if (world.isRemote && data.getZoomSeed() != null) {
                state.zoomSeed = data.getZoomSeed();
                state.hasZoomSeed = true;
            } else if (!world.isRemote && data.hasNaturalBiomes()) {
                data.setZoomSeed(state.zoomSeed(world));
            }
            state.put(chunkKey(chunkX, chunkZ), data);
        }
    }

    private static final Map<Chunk, FFDVerticalBiomeData> UNLOADED_DATA = new WeakHashMap<>();

    public static FFDVerticalBiomeZoomer.Source searchColumn(World world, int x, int z) {
        if (world.isRemote || NetherGeneration.isModern(world)) {
            return (qx, qy, qz) -> rawBiome(world, qx, qy, qz);
        }
        FFDVerticalBiomeSampler sampler;
        synchronized (table(world)) {
            sampler = stateLocked(world, true).sampler(world);
        }
        FFDVerticalBiomeZoomer.Source prediction = sampler.sampleSearchColumn(x, z);
        return (qx, qy, qz) -> {
            FFDVerticalBiomeData data = storedData(world, qx >> 2, qz >> 2);
            return data == null ? prediction.getNoiseBiome(qx, qy, qz) : data.get(qx << 2, qy << 2, qz << 2);
        };
    }

    private FFDVerticalBiomeManager() {
    }

    public static boolean supported(World world) {
        return FFDHeightHooks.isExtended(world) || NetherGeneration.isModern(world) || DeepCaves.isDeepCaves(world);
    }

    public static FFDVerticalBiome getBiome(World world, BlockPos pos) {
        if (world instanceof FFDStructureActors.Habitat) return ((FFDStructureActors.Habitat) world).verticalBiome(pos);
        if (world != null && world.isRemote && (FFDHeightHooks.isExtended(world) || DeepCaves.isDeepCaves(world))
                && !NetherApiCompat.isWorld(world) && !NetherGeneration.isModern(world)) {
            synchronized (table(world)) {
                WorldState state = stateLocked(world, false);
                return state == null ? FFDVerticalBiome.NONE : state.clientBiome(world, pos);
            }
        }
        if (FFDHeightHooks.isExtended(world) && !world.isRemote
                && !(world.provider instanceof WorldProviderHell) && !DeepCaves.isDeepCaves(world)) {
            synchronized (table(world)) {
                WorldState state = stateLocked(world, false);
                FFDVerticalBiomeData owner = state == null ? null : state.get(chunkKey(pos.getX() >> 4, pos.getZ() >> 4));
                if (owner != null) {
                    if (owner.hasOverrides() && withinBuildHeight(world, pos.getY())) {
                        ResourceLocation override = owner.getOverride(pos);
                        if (override != null) return FFDVerticalBiome.byRegistryName(override);
                    }
                    FFDVerticalBiome biome = FFDVerticalBiomeZoomer.getBiome(state.zoomSeed(world),
                            pos.getX(), pos.getY(), pos.getZ(), state);
                    if (biome != null) {
                        return attachedBiome(owner, biome, pos.getX(), pos.getY(), pos.getZ());
                    }
                }
            }
            return getNaturalBiome(world, pos);
        }
        ResourceLocation override = getOverride(world, pos);
        return override == null ? getNaturalBiome(world, pos) : FFDVerticalBiome.byRegistryName(override);
    }

    @SubscribeEvent
    public static void unloadWorld(WorldEvent.Unload event) {
        World world = event.getWorld();
        WorldTable side = table(world);
        synchronized (side) {
            if (side.worlds.remove(world) == side.recent) side.recent = null;
            NetherGeneration.unload(world);
        }
    }

    public static FFDVerticalBiome resolveOverworldSnapshot(long zoomSeed, FFDVerticalBiomeData owner,
            FFDVerticalBiomeZoomer.Source frozenNoise, int x, int y, int z) {
        if (owner == null) throw new IllegalStateException("Missing owning vertical biome snapshot");
        if (y >= FFDModernWorldgenData.MIN_Y && y < FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT) {
            ResourceLocation override = owner.getOverride(x, y, z);
            if (override != null) return FFDVerticalBiome.byRegistryName(override);
        }
        FFDVerticalBiome biome = FFDVerticalBiomeZoomer.getBiome(zoomSeed, x, y, z, frozenNoise);
        if (biome == null) throw new IllegalStateException("Missing neighboring vertical biome snapshot");
        return attachedBiome(owner, biome, x, y, z);
    }

    private static FFDVerticalBiome attachedBiome(FFDVerticalBiomeData owner, FFDVerticalBiome biome, int x, int y, int z) {
        return biome.caveGeneration() > 0 && !owner.supports(biome) ? owner.get(x, y, z) : biome;
    }

    public static int setBiomes(WorldServer world, Map<BlockPos, ResourceLocation> updates) {
        if (!world.isCallingFromMinecraftThread()) {
            throw new IllegalStateException("Vertical biome updates require the server thread");
        }
        int minY = FFDHeightHooks.minY(world);
        int maxY = buildHeight(world);
        Object2ObjectLinkedOpenHashMap<Chunk, Int2ObjectLinkedOpenHashMap<ResourceLocation>> byChunk =
            new Object2ObjectLinkedOpenHashMap<>();
        Iterator<? extends Map.Entry<BlockPos, ResourceLocation>> changes = FFDMapIterators.fastIterator(updates);
        while (changes.hasNext()) {
            Map.Entry<BlockPos, ResourceLocation> update = changes.next();
            BlockPos pos = update.getKey();
            if (pos.getY() < minY || pos.getY() >= maxY) continue;
            ResourceLocation biome = update.getValue();
            if (biome == null || (FFDVerticalBiome.byRegistryName(biome) == FFDVerticalBiome.NONE
                && !ForgeRegistries.BIOMES.containsKey(biome))) continue;
            Chunk chunk = world.getChunkProvider().getLoadedChunk(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) continue;
            int index = FFDVerticalBiomeData.overrideIndex(pos);
            byChunk.computeIfAbsent(chunk, key -> new Int2ObjectLinkedOpenHashMap<>()).put(index, biome);
        }

        int changed = 0;
        for (ObjectIterator<Object2ObjectMap.Entry<Chunk, Int2ObjectLinkedOpenHashMap<ResourceLocation>>> chunks =
                byChunk.object2ObjectEntrySet().fastIterator(); chunks.hasNext(); ) {
            Object2ObjectMap.Entry<Chunk, Int2ObjectLinkedOpenHashMap<ResourceLocation>> entry = chunks.next();
            Chunk chunk = entry.getKey();
            FFDVerticalBiomeData existing = getOrGenerate(world, chunk.x, chunk.z);
            FFDVerticalBiomeData data = existing == null ? new FFDVerticalBiomeData() : existing.copy();
            int count = 0;
            for (ObjectIterator<Int2ObjectMap.Entry<ResourceLocation>> it =
                    entry.getValue().int2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
                Int2ObjectMap.Entry<ResourceLocation> update = it.next();
                if (data.setOverride(update.getIntKey(), update.getValue())) count++;
            }
            if (count == 0) continue;
            put(world, chunk.x, chunk.z, data);
            chunk.markDirty();
            for (EntityPlayerMP player : world.getMinecraftServer().getPlayerList().getPlayers()) {
                if (player.world == world && world.getPlayerChunkMap().isPlayerWatchingChunk(player, chunk.x, chunk.z)) {
                    FFDNetwork.sendVerticalBiomes(player, world.provider.getDimension(), chunk.x, chunk.z, data);
                }
            }
            changed += count;
        }
        return changed;
    }

    @Nullable
    public static ResourceLocation getOverride(World world, BlockPos pos) {
        FFDVerticalBiomeData data = storedData(world, pos.getX() >> 4, pos.getZ() >> 4);
        return data != null && data.hasOverrides() && withinBuildHeight(world, pos.getY())
                ? data.getOverride(pos) : null;
    }

    public static Biome applyBiomeOverride(Biome original, World world, BlockPos pos) {
        ResourceLocation override = getOverride(world, pos);
        if (override == null || !ForgeRegistries.BIOMES.containsKey(override)) return original;
        Biome biome = ForgeRegistries.BIOMES.getValue(override);
        return FFDEndBiomeProvider.isVanillaEnd(world) ? EndBiomes.asLegacyBiome(biome) : biome;
    }

    public static Biome naturalEndBiome(World world, int chunkX, int chunkZ) {
        FFDEndBiomeProvider source;
        synchronized (table(world)) {
            WorldState state = stateLocked(world, true);
            if (world.isRemote) {
                return state.clientEndBiomes == null ? Biomes.SKY
                        : state.clientEndBiomes.getOrDefault(chunkKey(chunkX, chunkZ), Biomes.SKY);
            }
            if (state.endSource == null) state.endSource = new FFDEndBiomeProvider(world.getSeed());
            source = state.endSource;
        }
        return source.atChunk(chunkX, chunkZ);
    }

    public static void receiveEndBiome(World world, int chunkX, int chunkZ, Biome biome) {
        synchronized (table(world)) {
            WorldState state = stateLocked(world, true);
            if (state.clientEndBiomes == null) state.clientEndBiomes = new Long2ObjectOpenHashMap<>();
            state.clientEndBiomes.put(chunkKey(chunkX, chunkZ), biome);
        }
    }

    public static boolean withinBuildHeight(World world, int y) {
        return y >= FFDHeightHooks.minY(world) && y < buildHeight(world);
    }

    public static int buildHeight(World world) {
        return FFDHeightHooks.usesExtendedHeight(world) || DeepCaves.isDeepCaves(world)
                ? FFDHeightHooks.maxYExclusive(world) : world.provider.getHeight();
    }

    public static FFDVerticalBiome getNaturalBiome(World world, BlockPos pos) {
        return getNaturalBiome(world, pos, null);
    }

    public static FFDVerticalBiome getNaturalBiome(World world, BlockPos pos, @Nullable FFDVerticalBiomeZoomer.Source source) {
        if (NetherApiCompat.isWorld(world)) {
            return NetherApiCompat.verticalBiome(world, pos);
        }
        if (!supported(world)) {
            return FFDVerticalBiome.NONE;
        }
        int height = pos.getY();
        if (DeepCaves.isDeepCaves(world)) {
            if (height < 0 || height >= DeepCaves.ROOF) return FFDVerticalBiome.NONE;
            height -= DeepCaves.OFFSET;
        }
        FFDVerticalBiome biome = FFDVerticalBiomeZoomer.getBiome(zoomSeed(world), pos.getX(), height, pos.getZ(),
                source == null ? (quartX, quartY, quartZ) -> rawBiome(world, quartX, quartY, quartZ) : source);
        if (biome.caveGeneration() > 0) {
            FFDVerticalBiomeData owner = storedData(world, pos.getX() >> 4, pos.getZ() >> 4);
            if (owner == null && world.isRemote) return FFDVerticalBiome.NONE;
            if (owner != null && !owner.supports(biome)) {
                return owner.get(pos.getX(), height, pos.getZ());
            }
        }
        if (biome == FFDVerticalBiome.NONE && world.isRemote && NetherGeneration.isModern(world)) {
            return rawBiome(world, pos.getX() >> 2, height >> 2, pos.getZ() >> 2);
        }
        return biome;
    }

    public static boolean isBiome(World world, BlockPos pos, FFDVerticalBiome biome) {
        return getBiome(world, pos) == biome;
    }

    @SubscribeEvent
    public static void saveChunkData(ChunkDataEvent.Save event) {
        World world = event.getWorld();
        if (world.isRemote) {
            return;
        }
        Chunk chunk = event.getChunk();
        FFDVerticalBiomeData data;
        synchronized (table(world)) {
            data = UNLOADED_DATA.get(chunk);
        }
        if (data == null) {
            data = getOrGenerate(world, chunk.x, chunk.z);
        }
        if (data != null) {
            event.getData().setInteger(NBT_VERSION, DATA_VERSION);
            event.getData().setTag(NBT_DATA, data.toNBT());
        }
    }

    @SubscribeEvent
    public static void loadChunkData(ChunkDataEvent.Load event) {
        World world = event.getWorld();
        Chunk chunk = event.getChunk();
        if (FFDEndBiomeProvider.isVanillaEnd(world)) restoreEndBiomeIds(chunk);
        NBTTagCompound nbt = event.getData();
        FFDVerticalBiomeData stored = readChunkData(nbt, chunk.x, chunk.z);
        if (stored != null && (supported(world) || stored.hasOverrides())) {
            put(world, chunk.x, chunk.z, stored);
        } else if (!world.isRemote && supported(world)) {
            getOrGenerate(world, chunk.x, chunk.z);
        }
    }

    private static void restoreEndBiomeIds(Chunk chunk) {
        int sky = Biome.getIdForBiome(Biomes.SKY);
        int[] ids = FFDChunkBiomes.copyIds(chunk);
        int natural = -1;
        for (int id : ids) {
            if (id < 0 || id == sky) continue;
            if (natural < 0) {
                if (EndBiomes.asLegacyBiome(Biome.getBiome(id)) != Biomes.SKY) continue;
                natural = Biome.getIdForBiome(naturalEndBiome(chunk.getWorld(), chunk.x, chunk.z));
            }
            if (id != natural) continue;
            FFDChunkBiomes.setIds(chunk, index -> ids[index] == id ? sky : ids[index]);
            chunk.markDirty();
            return;
        }
    }

    @Nullable
    public static FFDVerticalBiomeData readChunkData(NBTTagCompound nbt, int chunkX, int chunkZ) {
        FFDVerticalBiomeData stored = null;
        if (nbt.getInteger(NBT_VERSION) == DATA_VERSION && nbt.hasKey(NBT_DATA, 10)) {
            try {
                stored = FFDVerticalBiomeData.fromNBT(nbt.getCompoundTag(NBT_DATA));
            } catch (IllegalArgumentException exception) {
                LogManager.getLogger("FFD Vertical Biomes")
                        .warn("Invalid vertical biome data in chunk {}, {}", chunkX, chunkZ,
                                exception);
            }
        } else if (nbt.getInteger(NBT_VERSION) == 3 && nbt.hasKey(NBT_DATA, 7)) {
            byte[] legacy = nbt.getByteArray(NBT_DATA);
            if (legacy.length == FFDVerticalBiomeData.ENTRY_COUNT) {
                stored = new FFDVerticalBiomeData(legacy);
            }
        }
        return stored;
    }

    @SubscribeEvent
    public static void loadChunk(ChunkEvent.Load event) {
        Chunk chunk = event.getChunk();
        if (event.getWorld().isRemote) return;
        synchronized (SERVER) {
            FFDVerticalBiomeData stored = UNLOADED_DATA.remove(chunk);
            if (stored != null) {
                put(event.getWorld(), chunk.x, chunk.z, stored);
            }
        }
    }

    @SubscribeEvent
    public static void watchChunk(ChunkWatchEvent.Watch event) {
        Chunk chunk = event.getChunkInstance();
        if (chunk == null) {
            return;
        }
        World world = chunk.getWorld();
        if (FFDEndBiomeProvider.isVanillaEnd(world)) {
            Biome biome = naturalEndBiome(world, chunk.x, chunk.z);
            if (biome != Biomes.SKY) {
                FFDNetwork.sendEndBiome(event.getPlayer(), world.provider.getDimension(), chunk.x, chunk.z, biome);
            }
        }
        FFDVerticalBiomeData data = getOrGenerate(world, chunk.x, chunk.z);
        if (data != null) {
            FFDNetwork.sendVerticalBiomes(event.getPlayer(),
                    chunk.getWorld().provider.getDimension(), chunk.x, chunk.z, data);
        }
    }

    @SubscribeEvent
    public static void unloadChunk(ChunkEvent.Unload event) {
        Chunk chunk = event.getChunk();
        synchronized (table(event.getWorld())) {
            WorldState state = stateLocked(event.getWorld(), false);
            if (state != null && state.clientEndBiomes != null) {
                state.clientEndBiomes.remove(chunkKey(chunk.x, chunk.z));
            }
            if (state != null && state.chunks != null) {
                FFDVerticalBiomeData stored = state.remove(chunkKey(chunk.x, chunk.z));
                if (stored != null && !event.getWorld().isRemote) {
                    UNLOADED_DATA.put(chunk, stored);
                }
            }
        }
    }

    @Nullable
    public static FFDVerticalBiomeData getOrGenerate(World world, int chunkX, int chunkZ) {
        synchronized (table(world)) {
            WorldState state = stateLocked(world, false);
            long key = chunkKey(chunkX, chunkZ);
            FFDVerticalBiomeData existing = state == null ? null : state.get(key);
            if (existing != null || world.isRemote) return existing;
            NetherBiomeSource nether = NetherGeneration.source(world);
            if (nether == null && !FFDHeightHooks.isExtended(world) && !DeepCaves.isDeepCaves(world)) return null;
            if (state == null) state = stateLocked(world, true);
            FFDVerticalBiomeData generated = nether != null ? nether.sampleChunk(chunkX, chunkZ)
                : state.sampler(world).sampleLegacyChunk(chunkX, chunkZ);
            generated.setZoomSeed(state.zoomSeed(world));
            state.put(key, generated);
            return generated;
        }
    }

    @Nullable
    public static FFDVerticalBiomeData storedData(World world, int chunkX, int chunkZ) {
        synchronized (table(world)) {
            WorldState state = stateLocked(world, false);
            return state == null ? null : state.get(chunkKey(chunkX, chunkZ));
        }
    }

    public static void receiveClientData(World world, int chunkX, int chunkZ, byte[] data) {
        NetherGeneration.activateClient(world);
        if (supported(world)
                && data.length == FFDVerticalBiomeData.ENTRY_COUNT) {
            put(world, chunkX, chunkZ, new FFDVerticalBiomeData(data));
        }
    }

    public static void receiveClientData(World world, int chunkX, int chunkZ,
                                         FFDVerticalBiomeData data) {
        if (data.hasNaturalBiomes()) NetherGeneration.activateClient(world);
        if (supported(world) || data.hasOverrides()) {
            put(world, chunkX, chunkZ, data);
        }
    }

    public static long revision(World world) {
        synchronized (table(world)) {
            WorldState state = stateLocked(world, false);
            return state == null ? 0L : state.recentData == null ? Long.MIN_VALUE : state.revision;
        }
    }

    public static boolean hasMountainCandidates(World world, int chunkX, int chunkZ) {
        synchronized (table(world)) {
            WorldState state = stateLocked(world, false);
            if (state == null || state.chunks == null) return true;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    FFDVerticalBiomeData data = state.get(chunkKey(chunkX + dx, chunkZ + dz));
                    if (data == null || data.hasOverrides() || data.hasMountains()) return true;
                }
            }
            return false;
        }
    }

    @Nullable
    public static Long2ObjectMap<FFDVerticalBiomeData> dataFor(World world, boolean create) {
        synchronized (table(world)) {
            WorldState state = stateLocked(world, create);
            if (state == null) return null;
            Long2ObjectMap<FFDVerticalBiomeData> chunks = create ? state.chunks() : state.chunks;
            if (chunks != null) state.recentData = null;
            return chunks;
        }
    }

    @Nullable
    private static WorldState stateLocked(World world, boolean create) {
        WorldTable side = table(world);
        WorldState recent = side.recent;
        if (world != null && recent != null && recent.get() == world) return recent;
        WorldState state = side.worlds.get(world);
        if (state == null && create) {
            state = new WorldState(world, side);
            side.worlds.put(world, state);
        }
        if (state != null) side.recent = state;
        return state;
    }

    public static long zoomSeed(World world) {
        synchronized (table(world)) {
            return stateLocked(world, true).zoomSeed(world);
        }
    }

    public static FFDVerticalBiome rawBiome(World world, int quartX, int quartY, int quartZ) {
        long key = chunkKey(Math.floorDiv(quartX, FFDVerticalBiomeData.CELLS_X),
            Math.floorDiv(quartZ, FFDVerticalBiomeData.CELLS_Z));
        WorldState state;
        FFDVerticalBiomeSampler sampler;
        synchronized (table(world)) {
            NetherBiomeSource nether = world.isRemote ? null : NetherGeneration.source(world);
            if (nether != null || world.isRemote && NetherGeneration.isModern(world)) {
                quartY = Math.max(0, Math.min(63, quartY));
            }
            state = stateLocked(world, false);
            FFDVerticalBiomeData data = state == null ? null : state.get(key);
            if (data != null) {
                return data.get(quartX * FFDVerticalBiomeData.CELL_SIZE,
                        quartY * FFDVerticalBiomeData.CELL_SIZE,
                        quartZ * FFDVerticalBiomeData.CELL_SIZE);
            }
            if (world.isRemote) {
                return FFDVerticalBiome.NONE;
            }
            if (nether != null) return nether.sample(quartX, quartY, quartZ);
            if (state == null) state = stateLocked(world, true);
            sampler = state.sampler;
        }
        FFDVerticalBiome predicted = null;
        if (world instanceof WorldServer && (FFDHeightHooks.isExtended(world) || DeepCaves.isDeepCaves(world))
                && ((WorldServer) world).isCallingFromMinecraftThread()) {
            ModernGenerationScheduler scheduler = ModernGenerationLifecycle.schedulerFor(world);
            if (scheduler != null) predicted = scheduler.cachedVerticalBiome(world, quartX, quartY, quartZ);
        }
        if (predicted == null) {
            if (sampler == null) {
                synchronized (table(world)) {
                    sampler = state.sampler(world);
                }
            }
            predicted = sampler.predictBiome(quartX, quartY, quartZ);
        }
        synchronized (table(world)) {
            if (stateLocked(world, false) != state) return FFDVerticalBiome.NONE;
            FFDVerticalBiomeData stored = state.get(key);
            return stored == null ? predicted : stored.get(quartX * FFDVerticalBiomeData.CELL_SIZE,
                quartY * FFDVerticalBiomeData.CELL_SIZE, quartZ * FFDVerticalBiomeData.CELL_SIZE);
        }
    }

    private static final class WorldTable {
        final Map<World, WorldState> worlds = new WeakHashMap<>();
        WorldState recent;
        long nextRevision;
    }

    private static final class WorldState extends WeakReference<World> implements FFDVerticalBiomeZoomer.Source {
        private long[] cornerKeys;
        private int[] cornerHeights;
        private byte[] corners;
        private long cornerSeed;
        private Long2ObjectOpenHashMap<FFDVerticalBiomeData> chunks;
        private final long[] recentKeys = new long[16];
        private FFDVerticalBiomeData[] recentData = new FFDVerticalBiomeData[16];
        private FFDVerticalBiomeSampler sampler;
        private FFDEndBiomeProvider endSource;
        private Long2ObjectOpenHashMap<Biome> clientEndBiomes;
        private long revision;
        private boolean hasZoomSeed;
        private long zoomSeed;

        private final WorldTable side;

        private WorldState(World world, WorldTable side) {
            super(world);
            this.side = side;
        }

        private FFDVerticalBiome clientBiome(World world, BlockPos pos) {
            int x = pos.getX();
            int y = pos.getY();
            int z = pos.getZ();
            FFDVerticalBiomeData owner = get(chunkKey(x >> 4, z >> 4));
            if (owner != null && owner.hasOverrides() && withinBuildHeight(world, y)) {
                ResourceLocation override = owner.getOverride(pos);
                if (override != null) return FFDVerticalBiome.byRegistryName(override);
            }
            if (DeepCaves.isDeepCaves(world)) {
                if (y < 0 || y >= DeepCaves.ROOF) return FFDVerticalBiome.NONE;
                y -= DeepCaves.OFFSET;
            }
            long seed = zoomSeed(world);
            if (corners == null || cornerSeed != seed) {
                cornerSeed = seed;
                cornerKeys = new long[1024];
                cornerHeights = new int[1024];
                corners = new byte[1024];
            }
            int slot = (x & 31) | ((z & 31) << 5);
            long key = chunkKey(x, z);
            int corner = corners[slot] - 1;
            if (corner < 0 || cornerKeys[slot] != key || cornerHeights[slot] != y) {
                corner = FFDVerticalBiomeZoomer.nearestCorner(seed, x, y, z);
                cornerKeys[slot] = key;
                cornerHeights[slot] = y;
                corners[slot] = (byte) (corner + 1);
            }
            FFDVerticalBiome biome = FFDVerticalBiomeZoomer.sampleCorner(corner, x, y, z, this);
            if (biome == null) return FFDVerticalBiome.NONE;
            if (biome.caveGeneration() <= 0) return biome;
            if (owner == null) return FFDVerticalBiome.NONE;
            return owner.supports(biome) ? biome : owner.get(x, y, z);
        }

        private FFDVerticalBiomeSampler sampler(World world) {
            if (sampler == null) sampler = new FFDVerticalBiomeSampler(new FFDModernWorldgenData(world.getSeed()));
            return sampler;
        }

        private long zoomSeed(World world) {
            if (!hasZoomSeed) {
                zoomSeed = FFDVerticalBiomeZoomer.obfuscateSeed(world.getSeed());
                hasZoomSeed = true;
            }
            return zoomSeed;
        }

        private Long2ObjectOpenHashMap<FFDVerticalBiomeData> chunks() {
            if (chunks == null) chunks = new Long2ObjectOpenHashMap<>();
            return chunks;
        }

        private static int slot(long key) {
            return ((int) key & 3) | (((int) (key >>> 32) & 3) << 2);
        }

        private void put(long key, FFDVerticalBiomeData data) {
            revision = ++side.nextRevision;
            chunks().put(key, data);
            if (recentData != null) {
                int slot = slot(key);
                recentKeys[slot] = key;
                recentData[slot] = data;
            }
        }

        private FFDVerticalBiomeData remove(long key) {
            revision = ++side.nextRevision;
            int slot = slot(key);
            if (recentData != null && recentKeys[slot] == key) recentData[slot] = null;
            return chunks.remove(key);
        }

        @Nullable
        private FFDVerticalBiomeData get(long key) {
            if (chunks == null) return null;
            if (recentData == null) return chunks.get(key);
            int slot = slot(key);
            if (recentKeys[slot] != key || recentData[slot] == null) {
                recentKeys[slot] = key;
                recentData[slot] = chunks.get(key);
            }
            return recentData[slot];
        }

        @Override
        @Nullable
        public FFDVerticalBiome getNoiseBiome(int quartX, int quartY, int quartZ) {
            FFDVerticalBiomeData data = get(chunkKey(quartX >> 2, quartZ >> 2));
            return data == null ? null : data.get(quartX << 2, quartY << 2, quartZ << 2);
        }
    }

    public static long chunkKey(int chunkX, int chunkZ) {
        return chunkX & 0xFFFFFFFFL | (long) chunkZ << 32;
    }
}
