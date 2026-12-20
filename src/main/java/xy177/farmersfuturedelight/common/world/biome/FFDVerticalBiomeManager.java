package xy177.farmersfuturedelight.common.world.biome;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.ChunkWatchEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import xy177.farmersfuturedelight.common.network.FFDNetwork;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.core.FFDHeightHooks;
import xy177.farmersfuturedelight.common.world.nether.NetherGeneration;
import xy177.farmersfuturedelight.common.world.nether.NetherApiCompat;
import xy177.farmersfuturedelight.common.world.deep.DeepCaves;

public final class FFDVerticalBiomeManager {
    private static final String NBT_VERSION = "FFDVerticalBiomeVersion";
    private static final String NBT_DATA = "FFDVerticalBiomes";
    private static final int DATA_VERSION = 4;
    private static final Object LOCK = new Object();
    private static final Map<World, Long2ObjectOpenHashMap<FFDVerticalBiomeData>> WORLD_DATA =
            new WeakHashMap<>();
    private static WeakReference<World> recentClientWorld = new WeakReference<>(null);
    private static Long2ObjectOpenHashMap<FFDVerticalBiomeData> recentClientData;
    private static final Map<Chunk, FFDVerticalBiomeData> UNLOADED_DATA = new WeakHashMap<>();
    private static final Map<World, FFDVerticalBiomeSampler> SAMPLERS =
            new WeakHashMap<>();
    private static final Map<World, Long> ZOOM_SEEDS = new WeakHashMap<>();

    private FFDVerticalBiomeManager() {
    }

    public static boolean supported(World world) {
        return FFDHeightHooks.isExtended(world) || NetherGeneration.isModern(world) || DeepCaves.isDeepCaves(world);
    }

    public static void put(World world, int chunkX, int chunkZ,
                           FFDVerticalBiomeData data) {
        synchronized (LOCK) {
            if (world.isRemote && data.getZoomSeed() != null) ZOOM_SEEDS.put(world, data.getZoomSeed());
            else if (!world.isRemote && data.hasNaturalBiomes()) {
                data.setZoomSeed(zoomSeed(world));
            }
            dataForLocked(world, true).put(chunkKey(chunkX, chunkZ), data);
        }
    }

    public static FFDVerticalBiome getBiome(World world, BlockPos pos) {
        ResourceLocation override = getOverride(world, pos);
        return override == null ? getNaturalBiome(world, pos) : FFDVerticalBiome.byRegistryName(override);
    }

    public static FFDVerticalBiomeZoomer.Source searchColumn(World world, int x, int z) {
        if (world.isRemote || NetherGeneration.isModern(world)) {
            return (qx, qy, qz) -> rawBiome(world, qx, qy, qz);
        }
        FFDVerticalBiomeSampler sampler;
        synchronized (LOCK) {
            sampler = SAMPLERS.get(world);
            if (sampler == null) {
                sampler = new FFDVerticalBiomeSampler(new FFDModernWorldgenData(world.getSeed()));
                SAMPLERS.put(world, sampler);
            }
        }
        FFDVerticalBiomeZoomer.Source prediction = sampler.sampleSearchColumn(x, z);
        return (qx, qy, qz) -> {
            FFDVerticalBiomeData data = storedData(world, qx >> 2, qz >> 2);
            return data == null ? prediction.getNoiseBiome(qx, qy, qz) : data.get(qx << 2, qy << 2, qz << 2);
        };
    }

    @Nullable
    public static ResourceLocation getOverride(World world, BlockPos pos) {
        FFDVerticalBiomeData data = storedData(world, pos.getX() >> 4, pos.getZ() >> 4);
        return data != null && data.hasOverrides() && withinBuildHeight(world, pos.getY())
                ? data.getOverride(pos) : null;
    }

    public static Biome applyBiomeOverride(Biome original, World world, BlockPos pos) {
        ResourceLocation override = getOverride(world, pos);
        return override != null && ForgeRegistries.BIOMES.containsKey(override)
                ? ForgeRegistries.BIOMES.getValue(override) : original;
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

    public static int setBiomes(WorldServer world, Map<BlockPos, ResourceLocation> updates) {
        if (!world.isCallingFromMinecraftThread()) {
            throw new IllegalStateException("Vertical biome updates require the server thread");
        }
        int minY = FFDHeightHooks.minY(world);
        int maxY = buildHeight(world);
        Map<Chunk, Map<Integer, ResourceLocation>> byChunk = new HashMap<>();
        for (Map.Entry<BlockPos, ResourceLocation> update : updates.entrySet()) {
            BlockPos pos = update.getKey();
            if (pos.getY() < minY || pos.getY() >= maxY) continue;
            ResourceLocation biome = update.getValue();
            if (biome == null || (FFDVerticalBiome.byRegistryName(biome) == FFDVerticalBiome.NONE
                    && !ForgeRegistries.BIOMES.containsKey(biome))) continue;
            Chunk chunk = world.getChunkProvider().getLoadedChunk(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) continue;
            int index = FFDVerticalBiomeData.overrideIndex(pos);
            byChunk.computeIfAbsent(chunk, key -> new HashMap<>()).put(index, biome);
        }

        int changed = 0;
        for (Map.Entry<Chunk, Map<Integer, ResourceLocation>> entry : byChunk.entrySet()) {
            Chunk chunk = entry.getKey();
            FFDVerticalBiomeData existing = getOrGenerate(world, chunk.x, chunk.z);
            FFDVerticalBiomeData data = existing == null ? new FFDVerticalBiomeData() : existing.copy();
            int count = 0;
            for (Map.Entry<Integer, ResourceLocation> update : entry.getValue().entrySet()) {
                if (data.setOverride(update.getKey(), update.getValue())) count++;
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

    @SubscribeEvent
    public static void loadChunkData(ChunkDataEvent.Load event) {
        World world = event.getWorld();
        Chunk chunk = event.getChunk();
        NBTTagCompound nbt = event.getData();
        FFDVerticalBiomeData stored = readChunkData(nbt, chunk.x, chunk.z);
        if (stored != null && (supported(world) || stored.hasOverrides())) {
            put(world, chunk.x, chunk.z, stored);
        } else if (!world.isRemote && supported(world)) {
            getOrGenerate(world, chunk.x, chunk.z);
        }
    }

    @Nullable
    public static FFDVerticalBiomeData readChunkData(NBTTagCompound nbt, int chunkX, int chunkZ) {
        FFDVerticalBiomeData stored = null;
        if (nbt.getInteger(NBT_VERSION) == DATA_VERSION && nbt.hasKey(NBT_DATA, 10)) {
            try {
                stored = FFDVerticalBiomeData.fromNBT(nbt.getCompoundTag(NBT_DATA));
            } catch (IllegalArgumentException exception) {
                org.apache.logging.log4j.LogManager.getLogger("FFD Vertical Biomes")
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
    public static void saveChunkData(ChunkDataEvent.Save event) {
        World world = event.getWorld();
        if (world.isRemote) {
            return;
        }
        Chunk chunk = event.getChunk();
        FFDVerticalBiomeData data;
        synchronized (LOCK) {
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
    public static void watchChunk(ChunkWatchEvent.Watch event) {
        Chunk chunk = event.getChunkInstance();
        if (chunk == null) {
            return;
        }
        FFDVerticalBiomeData data = getOrGenerate(chunk.getWorld(), chunk.x, chunk.z);
        if (data != null) {
            FFDNetwork.sendVerticalBiomes(event.getPlayer(),
                    chunk.getWorld().provider.getDimension(), chunk.x, chunk.z, data);
        }
    }

    @SubscribeEvent
    public static void loadChunk(ChunkEvent.Load event) {
        Chunk chunk = event.getChunk();
        synchronized (LOCK) {
            FFDVerticalBiomeData stored = UNLOADED_DATA.remove(chunk);
            if (stored != null) {
                put(event.getWorld(), chunk.x, chunk.z, stored);
            }
        }
    }

    @SubscribeEvent
    public static void unloadChunk(ChunkEvent.Unload event) {
        Chunk chunk = event.getChunk();
        synchronized (LOCK) {
            Long2ObjectOpenHashMap<FFDVerticalBiomeData> worldData = dataForLocked(event.getWorld(), false);
            if (worldData != null) {
                FFDVerticalBiomeData stored = worldData.remove(chunkKey(chunk.x, chunk.z));
                if (stored != null && !event.getWorld().isRemote) {
                    UNLOADED_DATA.put(chunk, stored);
                }
            }
        }
    }

    @SubscribeEvent
    public static void unloadWorld(WorldEvent.Unload event) {
        World world = event.getWorld();
        synchronized (LOCK) {
            if (world == recentClientWorld.get()) {
                recentClientWorld.clear();
                recentClientData = null;
            }
            WORLD_DATA.remove(world);
            SAMPLERS.remove(world);
            ZOOM_SEEDS.remove(world);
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

    @Nullable
    public static FFDVerticalBiomeData getOrGenerate(World world, int chunkX, int chunkZ) {
        synchronized (LOCK) {
            Long2ObjectOpenHashMap<FFDVerticalBiomeData> worldData = dataForLocked(world, false);
            long key = chunkKey(chunkX, chunkZ);
            FFDVerticalBiomeData existing = worldData == null ? null : worldData.get(key);
            if (existing != null || world.isRemote || !supported(world)) {
                return existing;
            }
            if (worldData == null) worldData = dataForLocked(world, true);
            if (NetherGeneration.isModern(world)) {
                FFDVerticalBiomeData generated = NetherGeneration.source(world).sampleChunk(chunkX, chunkZ);
                generated.setZoomSeed(zoomSeed(world));
                worldData.put(key, generated);
                return generated;
            }
            FFDVerticalBiomeSampler sampler = SAMPLERS.get(world);
            if (sampler == null) {
                sampler = new FFDVerticalBiomeSampler(new FFDModernWorldgenData(world.getSeed()));
                SAMPLERS.put(world, sampler);
            }
            FFDVerticalBiomeData generated = sampler.sampleLegacyChunk(chunkX, chunkZ);
            generated.setZoomSeed(zoomSeed(world));
            worldData.put(key, generated);
            return generated;
        }
    }

    @Nullable
    public static FFDVerticalBiomeData storedData(World world, int chunkX, int chunkZ) {
        synchronized (LOCK) {
            Long2ObjectOpenHashMap<FFDVerticalBiomeData> data = dataForLocked(world, false);
            return data == null ? null : data.get(chunkKey(chunkX, chunkZ));
        }
    }

    @Nullable
    public static Map<Long, FFDVerticalBiomeData> dataFor(World world, boolean create) {
        synchronized (LOCK) {
            return dataForLocked(world, create);
        }
    }

    @Nullable
    private static Long2ObjectOpenHashMap<FFDVerticalBiomeData> dataForLocked(World world, boolean create) {
        boolean remote = world != null && world.isRemote;
        if (remote && world == recentClientWorld.get()) return recentClientData;
        Long2ObjectOpenHashMap<FFDVerticalBiomeData> data = WORLD_DATA.get(world);
        if (data == null && create) {
            data = new Long2ObjectOpenHashMap<>();
            WORLD_DATA.put(world, data);
        }
        if (remote && data != null) {
            recentClientWorld = new WeakReference<>(world);
            recentClientData = data;
        }
        return data;
    }

    public static long zoomSeed(World world) {
        synchronized (LOCK) {
            Long seed = ZOOM_SEEDS.get(world);
            if (seed == null) {
                seed = FFDVerticalBiomeZoomer.obfuscateSeed(world.getSeed());
                ZOOM_SEEDS.put(world, seed);
            }
            return seed;
        }
    }

    public static FFDVerticalBiome rawBiome(World world, int quartX, int quartY, int quartZ) {
        if (NetherGeneration.isModern(world)) quartY = Math.max(0, Math.min(63, quartY));
        int chunkX = Math.floorDiv(quartX, FFDVerticalBiomeData.CELLS_X);
        int chunkZ = Math.floorDiv(quartZ, FFDVerticalBiomeData.CELLS_Z);
        FFDVerticalBiomeData data;
        FFDVerticalBiomeSampler sampler;
        synchronized (LOCK) {
            Long2ObjectOpenHashMap<FFDVerticalBiomeData> worldData = dataForLocked(world, false);
            data = worldData == null ? null : worldData.get(chunkKey(chunkX, chunkZ));
            if (data != null) {
                return data.get(quartX * FFDVerticalBiomeData.CELL_SIZE,
                        quartY * FFDVerticalBiomeData.CELL_SIZE,
                        quartZ * FFDVerticalBiomeData.CELL_SIZE);
            }
            if (world.isRemote) {
                return FFDVerticalBiome.NONE;
            }
            if (NetherGeneration.isModern(world)) {
                return NetherGeneration.source(world).sample(quartX, quartY, quartZ);
            }
            sampler = SAMPLERS.get(world);
            if (sampler == null) {
                sampler = new FFDVerticalBiomeSampler(new FFDModernWorldgenData(world.getSeed()));
                SAMPLERS.put(world, sampler);
            }
        }
        data = sampler.sampleChunk(chunkX, chunkZ);
        return data == null ? FFDVerticalBiome.NONE : data.get(
                quartX * FFDVerticalBiomeData.CELL_SIZE,
                quartY * FFDVerticalBiomeData.CELL_SIZE,
                quartZ * FFDVerticalBiomeData.CELL_SIZE);
    }

    public static long chunkKey(int chunkX, int chunkZ) {
        return chunkX & 0xFFFFFFFFL | (long) chunkZ << 32;
    }
}

