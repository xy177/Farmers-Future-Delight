package xy177.farmersfuturedelight.common.world.modern;

import java.util.concurrent.atomic.AtomicIntegerArray;
import net.minecraft.world.chunk.Chunk;

public final class FFDChunkLoadProgress {
    public static final int RADIUS = 17;
    public static final int SIZE = RADIUS * 2 + 1;
    public static final int QUEUED = 1;
    public static final int STRUCTURE_STARTS = 2;
    public static final int STRUCTURE_REFERENCES = 3;
    private static final int NOISE_BIOMES = 4;
    public static final int BIOMES = 5;
    public static final int TERRAIN = 6;
    public static final int FEATURES = 7;
    public static final int INITIALIZE_LIGHT = 8;
    public static final int FULL = 9;

    private static final int TRACKING_RADIUS = RADIUS + ModernSpawnPreparation.LOAD_RADIUS;
    private static final int TRACKING_SIZE = TRACKING_RADIUS * 2 + 1;
    private static final int PLAYER_STRUCTURE_DEPENDENCY_RADIUS = 11;
    private static final int TERRAIN_STRUCTURE_DEPENDENCY_RADIUS = 9;

    private final boolean generatingSpawn;
    private final int centerX;
    private final int centerZ;
    private final AtomicIntegerArray stages = new AtomicIntegerArray(TRACKING_SIZE * TRACKING_SIZE);
    private final AtomicIntegerArray viewDependencies = new AtomicIntegerArray(TRACKING_SIZE * TRACKING_SIZE);
    private volatile boolean preparingSpawn;
    private volatile boolean showingPlayerGeneration;
    private volatile boolean playerAreaReceived;

    public FFDChunkLoadProgress(int centerX, int centerZ, boolean generatingSpawn) {
        this.generatingSpawn = generatingSpawn;
        this.centerX = centerX;
        this.centerZ = centerZ;
    }

    public int index(int chunkX, int chunkZ) {
        int x = chunkX - centerX + TRACKING_RADIUS;
        int z = chunkZ - centerZ + TRACKING_RADIUS;
        return x < 0 || x >= TRACKING_SIZE || z < 0 || z >= TRACKING_SIZE ? -1 : z * TRACKING_SIZE + x;
    }

    public int centerX() {
        return centerX;
    }

    public int centerZ() {
        return centerZ;
    }

    public boolean coversView(int chunkX, int chunkZ) {
        return Math.abs(chunkX - centerX) <= TRACKING_RADIUS - RADIUS
                && Math.abs(chunkZ - centerZ) <= TRACKING_RADIUS - RADIUS;
    }

    void beginSpawnPreparation() {
        preparingSpawn = true;
    }

    public boolean isPreparingSpawn() {
        return preparingSpawn;
    }

    public int countReady(int radius, int readyStage, boolean includeCenter) {
        int ready = 0;
        for (int z = centerZ - radius; z <= centerZ + radius; z++) {
            for (int x = centerX - radius; x <= centerX + radius; x++) {
                if ((includeCenter || x != centerX || z != centerZ) && stages.get(index(x, z)) >= readyStage) ready++;
            }
        }
        return ready;
    }

    public void recordStructureStarts(int chunkX, int chunkZ, int radius) {
        advanceArea(stages, chunkX, chunkZ, radius, STRUCTURE_STARTS);
    }

    void recordNoiseBiomes(int chunkX, int chunkZ) {
        int index = index(chunkX, chunkZ);
        if (index >= 0) advance(index, NOISE_BIOMES);
    }

    public void recordLoadedChunk(Chunk chunk) {
        int index = index(chunk.x, chunk.z);
        if (index < 0) return;
        advance(index, loadedStage(chunk));
    }

    public void recordPlayerLoadedChunk(Chunk chunk, int playerRadius) {
        int distance = Math.max(Math.abs(chunk.x - centerX), Math.abs(chunk.z - centerZ));
        if (distance > playerRadius + 2) return;
        int stage = loadedStage(chunk);
        if (distance <= playerRadius && stage == FULL) {
            recordPlayerChunkReady(chunk.x, chunk.z);
        } else {
            int limit = distance == playerRadius + 2 ? TERRAIN : INITIALIZE_LIGHT;
            advance(index(chunk.x, chunk.z), Math.min(stage, limit));
        }
    }

    private static int loadedStage(Chunk chunk) {
        if (!chunk.isTerrainPopulated()) return TERRAIN;
        return chunk.isLightPopulated() ? FULL : INITIALIZE_LIGHT;
    }

    public void recordPlayerTerrain(int chunkX, int chunkZ, int playerRadius) {
        int distance = Math.max(Math.abs(chunkX - centerX), Math.abs(chunkZ - centerZ));
        if (distance >= playerRadius + 2) {
            if (tracksPlayerView(distance)) {
                advanceArea(viewDependencies, chunkX, chunkZ, TERRAIN_STRUCTURE_DEPENDENCY_RADIUS, STRUCTURE_STARTS);
                advanceArea(viewDependencies, chunkX, chunkZ, 1, NOISE_BIOMES);
                advance(index(chunkX, chunkZ), TERRAIN);
            }
            return;
        }
        if (!showingPlayerGeneration) {
            // Snapshot 10's FULL generation step reaches structure starts eleven chunks away.
            advanceArea(viewDependencies, centerX, centerZ,
                    playerRadius + PLAYER_STRUCTURE_DEPENDENCY_RADIUS, STRUCTURE_STARTS);
            showingPlayerGeneration = true;
        }
        // The 1.12 generator produces terrain as a unit. Show the dependencies of that stage.
        advanceArea(viewDependencies, chunkX, chunkZ, 1, NOISE_BIOMES);
        advance(index(chunkX, chunkZ), TERRAIN);
    }

    public void recordPlayerChunkReady(int chunkX, int chunkZ) {
        if (!raise(stages, index(chunkX, chunkZ), FULL)) return;
        advanceArea(viewDependencies, chunkX, chunkZ, 1, INITIALIZE_LIGHT);
        if (showingPlayerGeneration) {
            advanceArea(viewDependencies, chunkX, chunkZ, 2, TERRAIN);
            advanceArea(viewDependencies, chunkX, chunkZ, 3, NOISE_BIOMES);
        }
    }

    public void recordPlayerFeatures(int chunkX, int chunkZ, int playerRadius) {
        int distance = Math.max(Math.abs(chunkX - centerX), Math.abs(chunkZ - centerZ));
        if (distance <= playerRadius + 1 || tracksPlayerView(distance)) {
            advance(index(chunkX, chunkZ), FEATURES);
        }
    }

    public void recordPlayerChunkSent(int chunkX, int chunkZ, int playerRadius) {
        int distance = Math.max(Math.abs(chunkX - centerX), Math.abs(chunkZ - centerZ));
        if (distance > playerRadius && tracksPlayerView(distance)) {
            recordPlayerChunkReady(chunkX, chunkZ);
        }
    }

    public void recordPlayerAreaReceived() {
        playerAreaReceived = true;
    }

    private boolean tracksPlayerView(int distance) {
        return showingPlayerGeneration && playerAreaReceived
                && distance <= RADIUS - PLAYER_STRUCTURE_DEPENDENCY_RADIUS;
    }

    public void recordInitializingLight(Chunk chunk) {
        if (!chunk.isTerrainPopulated() || chunk.isLightPopulated()) return;
        int index = index(chunk.x, chunk.z);
        if (index >= 0) advance(index, INITIALIZE_LIGHT);
    }

    public void advance(int index, int stage) {
        if (!raise(stages, index, stage) || !preparingSpawn || stage < INITIALIZE_LIGHT) return;
        int chunkX = centerX + index % TRACKING_SIZE - TRACKING_RADIUS;
        int chunkZ = centerZ + index / TRACKING_SIZE - TRACKING_RADIUS;
        if (stage == FULL) {
            advanceArea(viewDependencies, chunkX, chunkZ, 1, INITIALIZE_LIGHT);
            if (!generatingSpawn) return;
            advanceArea(viewDependencies, chunkX, chunkZ, 2, TERRAIN);
            advanceArea(viewDependencies, chunkX, chunkZ, 3, NOISE_BIOMES);
            advanceArea(viewDependencies, chunkX, chunkZ, 10, STRUCTURE_STARTS);
        } else if (generatingSpawn) {
            advanceArea(viewDependencies, chunkX, chunkZ, 1, TERRAIN);
            advanceArea(viewDependencies, chunkX, chunkZ, 2, NOISE_BIOMES);
            advanceArea(viewDependencies, chunkX, chunkZ, 9, STRUCTURE_STARTS);
        }
    }

    void recordSpawnDependencies(int radius) {
        if (!generatingSpawn) return;
        advanceArea(viewDependencies, centerX, centerZ, radius + 10, STRUCTURE_STARTS);
        advanceArea(viewDependencies, centerX, centerZ, radius + 2, NOISE_BIOMES);
        advanceArea(viewDependencies, centerX, centerZ, radius + 1, TERRAIN);
        advanceArea(viewDependencies, centerX, centerZ, radius, INITIALIZE_LIGHT);
    }

    private static boolean raise(AtomicIntegerArray target, int index, int stage) {
        int previous;
        do {
            previous = target.get(index);
            if (previous >= stage) return false;
        } while (!target.compareAndSet(index, previous, stage));
        return true;
    }

    private void advanceArea(AtomicIntegerArray target, int chunkX, int chunkZ, int radius, int stage) {
        int minX = Math.max(centerX - TRACKING_RADIUS, chunkX - radius);
        int maxX = Math.min(centerX + TRACKING_RADIUS, chunkX + radius);
        int minZ = Math.max(centerZ - TRACKING_RADIUS, chunkZ - radius);
        int maxZ = Math.min(centerZ + TRACKING_RADIUS, chunkZ + radius);
        for (int z = minZ; z <= maxZ; z++) {
            int index = (z - centerZ + TRACKING_RADIUS) * TRACKING_SIZE + minX - centerX + TRACKING_RADIUS;
            for (int x = minX; x <= maxX; x++, index++) {
                raise(target, index, stage);
            }
        }
    }

    public int stage(int chunkX, int chunkZ) {
        int index = index(chunkX, chunkZ);
        return index < 0 ? 0 : Math.max(stages.get(index), viewDependencies.get(index));
    }
}
