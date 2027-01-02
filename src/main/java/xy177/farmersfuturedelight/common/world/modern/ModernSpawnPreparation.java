package xy177.farmersfuturedelight.common.world.modern;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;

import java.util.Map;

@Mod.EventBusSubscriber(modid = "farmers_future_delight")
public final class ModernSpawnPreparation {
    public static final int PREPARE_RADIUS = 3;
    public static final int LOAD_RADIUS = PREPARE_RADIUS + 1;
    private static final int PLAYER_RING_RADIUS = LOAD_RADIUS + 1;
    private static final int REQUEST_BATCH_SIZE = 12;
    private static final Map<World, SpawnRing> PENDING = new Reference2ObjectOpenHashMap<>();

    private ModernSpawnPreparation() {
    }

    public static boolean prepare(MinecraftServer server) {
        WorldServer world = server.getWorld(0);
        if (ModernGenerationBridge.managed(world)) return false;
        ModernGenerationScheduler scheduler = world == null ? null : ModernGenerationLifecycle.schedulerFor(world);
        if (scheduler == null) return false;
        BlockPos spawn = world.getSpawnPoint();
        int centerX = spawn.getX() >> 4;
        int centerZ = spawn.getZ() >> 4;
        FFDChunkLoadProgress progress = scheduler.loadingProgress();
        if (progress != null) progress.beginSpawnPreparation();
        long started = System.nanoTime();
        int loaded = 0;
        long[] positions = new long[chunkCount(LOAD_RADIUS)];
        int positionCount = 0;
        for (int radius = 0; radius <= LOAD_RADIUS && server.isServerRunning(); radius++) {
            for (int offsetX = -radius; offsetX <= radius && server.isServerRunning(); offsetX++) {
                for (int offsetZ = -radius; offsetZ <= radius && server.isServerRunning(); offsetZ++) {
                    if (Math.max(Math.abs(offsetX), Math.abs(offsetZ)) != radius) continue;
                    positions[positionCount++] = ChunkPos.asLong(centerX + offsetX, centerZ + offsetZ);
                }
            }
        }
        int nextInner = 0;
        int displayedRadius = -1;
        int[] lightReadyAt = progress == null ? null : lightReadyAfterLoad(positions, positionCount, centerX, centerZ);
        scheduler.beginExplicitGeneration();
        try {
            for (int index = 0; index < positionCount && server.isServerRunning(); index++) {
                int requestEnd = Math.min(positionCount, index + REQUEST_BATCH_SIZE);
                for (int pending = index; pending < requestEnd; pending++) {
                    long requested = positions[pending];
                    ModernGenerationLifecycle.requestChunk(world, (int) requested, (int) (requested >> 32));
                }
                long position = positions[index];
                world.getChunkProvider().provideChunk((int) position, (int) (position >> 32));
                loaded++;
                if (progress != null) {
                    long outside = positions[requestEnd - 1];
                    int requestedRadius = Math.max(Math.abs((int) outside - centerX),
                            Math.abs((int) (outside >> 32) - centerZ));
                    if (requestedRadius > displayedRadius) {
                        displayedRadius = requestedRadius;
                        progress.recordSpawnDependencies(requestedRadius);
                    }
                }
                if (lightReadyAt == null || loaded == positionCount) continue;
                while (nextInner < lightReadyAt.length && loaded >= lightReadyAt[nextInner]
                        && server.isServerRunning()) {
                    long candidate = positions[nextInner++];
                    Chunk chunk = world.getChunkProvider().getLoadedChunk((int) candidate, (int) (candidate >> 32));
                    if (chunk == null || !chunk.isTerrainPopulated()) continue;
                    if (!chunk.isLightPopulated()) {
                        progress.recordInitializingLight(chunk);
                        chunk.checkLight();
                    }
                    progress.recordLoadedChunk(chunk);
                }
            }
        } finally {
            scheduler.endExplicitGeneration();
        }
        int ready = 0;
        for (int i = 0; i < positionCount; i++) {
            long position = positions[i];
            int x = (int) position;
            int z = (int) (position >> 32);
            if (!server.isServerRunning() || Math.max(Math.abs(x - centerX), Math.abs(z - centerZ)) > PREPARE_RADIUS) break;
            Chunk chunk = world.getChunkProvider().provideChunk(x, z);
            if (!chunk.isLightPopulated()) {
                if (progress != null) progress.recordInitializingLight(chunk);
                chunk.checkLight();
            }
            if (progress != null) progress.recordLoadedChunk(chunk);
            if (chunk.isTerrainPopulated() && chunk.isLightPopulated()) ready++;
        }
        LogManager.getLogger("FFD Modern Worldgen").info("Prepared {} complete initial spawn chunks with {} loaded chunks in {} ms", ready, loaded,
                (System.nanoTime() - started) / 1000000L);
        if (!server.isDedicatedServer()) {
            PENDING.put(world, new SpawnRing());
            if (progress != null && loaded == positionCount && server.isServerRunning()) {
                progress.recordSpawnDependencies(PLAYER_RING_RADIUS);
            }
        }
        return true;
    }

    public static int[] lightReadyAfterLoad(long[] positions, int count, int centerX, int centerZ) {
        int diameter = LOAD_RADIUS * 2 + 1;
        int[][] loadOrder = new int[diameter][diameter];
        for (int index = 0; index < count; index++) {
            long position = positions[index];
            loadOrder[(int) position - centerX + LOAD_RADIUS][(int) (position >> 32) - centerZ + LOAD_RADIUS] = index + 1;
        }
        int[] readyAfter = new int[Math.min(chunkCount(PREPARE_RADIUS), count)];
        for (int index = 0; index < readyAfter.length; index++) {
            long position = positions[index];
            int x = (int) position - centerX + LOAD_RADIUS;
            int z = (int) (position >> 32) - centerZ + LOAD_RADIUS;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    readyAfter[index] = Math.max(readyAfter[index], loadOrder[x + dx][z + dz]);
                }
            }
        }
        return readyAfter;
    }

    public static int chunkCount(int radius) {
        int diameter = radius * 2 + 1;
        return diameter * diameter;
    }

    static boolean hasPendingRequest(WorldServer world, int chunkX, int chunkZ) {
        SpawnRing ring = PENDING.get(world);
        return ring != null && ring.centeredOnPlayer
                && world.getPlayerChunkMap().contains(ring.centerX, ring.centerZ)
                && ring.pending.contains(ChunkPos.asLong(chunkX, chunkZ));
    }

    @SubscribeEvent
    public static void preparePlayerSpawn(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.world.playerEntities.isEmpty()) return;
        if (!(event.world instanceof WorldServer)) return;
        WorldServer world = (WorldServer) event.world;
        SpawnRing ring = PENDING.get(world);
        if (ring == null) return;
        if (!ring.centeredOnPlayer) {
            EntityPlayer player = world.playerEntities.get(0);
            ring.centerOn(MathHelper.floor(player.posX) >> 4, MathHelper.floor(player.posZ) >> 4);
        }
        if (!world.getPlayerChunkMap().contains(ring.centerX, ring.centerZ)) {
            PENDING.remove(world);
            return;
        }
        LongIterator requests = ring.pending.iterator();
        for (int queued = 0; queued < REQUEST_BATCH_SIZE && requests.hasNext(); queued++) {
            long position = requests.nextLong();
            ModernGenerationLifecycle.requestChunk(world, (int) position, (int) (position >> 32));
        }
        while (!ring.pending.isEmpty()) {
            long position = ring.pending.firstLong();
            Chunk chunk = ModernGenerationLifecycle.providePlayerChunk(world.getChunkProvider(),
                    (int) position, (int) (position >> 32));
            if (chunk == null) break;
            ring.pending.removeFirstLong();
        }
        if (ring.pending.isEmpty()) PENDING.remove(world);
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        PENDING.remove(event.getWorld());
    }

    private static final class SpawnRing {
        private final LongLinkedOpenHashSet pending = new LongLinkedOpenHashSet(8 * PLAYER_RING_RADIUS);
        private int centerX;
        private int centerZ;
        private boolean centeredOnPlayer;

        public void centerOn(int centerX, int centerZ) {
            this.centerX = centerX;
            this.centerZ = centerZ;
            centeredOnPlayer = true;
            int radius = PLAYER_RING_RADIUS;
            for (int offsetX = -radius; offsetX <= radius; offsetX++) {
                for (int offsetZ = -radius; offsetZ <= radius; offsetZ++) {
                    if (Math.max(Math.abs(offsetX), Math.abs(offsetZ)) == radius) {
                        pending.add(ChunkPos.asLong(centerX + offsetX, centerZ + offsetZ));
                    }
                }
            }
        }
    }
}
