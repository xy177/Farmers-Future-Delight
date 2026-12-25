package xy177.farmersfuturedelight.common.world.modern;

import com.google.common.base.Predicate;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Biomes;
import net.minecraft.server.management.PlayerChunkMapEntry;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import xy177.farmersfuturedelight.api.IntIntFunction;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeDefinition.Stage;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.worldgen.FFDModernStoneProvider;
import xy177.farmersfuturedelight.common.worldgen.FFDStructureBeard;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nullable;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

public final class ModernGenerationScheduler implements AutoCloseable {
    private final ModernGenerationSettings settings;
    private static final int CONSUMED_LIMIT = 4096;
    private static final int TERRAIN_HINT = 2;
    private static final boolean STRUCTURE_TERRAIN = Boolean.parseBoolean(
            System.getProperty("ffd.worldgen.structureTerrain", "true"));
    private final long seed;
    private final FFDModernStoneProvider stones;
    private volatile ModernGenerationBridge external;
    private final boolean skylight;
    private final boolean deepCaves;
    private final Thread owner = Thread.currentThread();
    private final ModernGenerationCache cache = new ModernGenerationCache();
    private final ModernNoiseContext synchronousContext;
    private final ThreadLocal<ModernNoiseContext> contexts;
    private final ThreadPoolExecutor executor;
    private static final int PLAYER_BUDGET_MILLIS = 15;
    private final IntIntFunction<ModernGenerationInput> inputs;
    private final Long2ObjectLinkedOpenHashMap<Task> pending = new Long2ObjectLinkedOpenHashMap<>(32);
    private volatile FFDChunkLoadProgress loadingProgress;
    private final AtomicLong completed = new AtomicLong();
    private final AtomicLong calculationNanos = new AtomicLong();
    private final AtomicLong calculationCpuNanos = new AtomicLong();
    private final AtomicLong baseNanos = new AtomicLong();
    private final ThreadMXBean threadMetrics = ManagementFactory.getThreadMXBean();
    private long requests;
    private long reused;
    private long waitNanos;
    private long inputNanos;
    private long sequence;
    private int peakPending;
    private boolean closed;
    private int previousX;
    private int previousZ;
    private boolean hasPrevious;
    private int directionX;
    private int directionZ = 1;
    private int straightSteps;
    private int rowWidth;
    private int rowStep;
    private int focusX;
    private int focusZ;
    private final LongLinkedOpenHashSet consumed = new LongLinkedOpenHashSet(CONSUMED_LIMIT);
    private long playerTickStart;
    private long playerDeadline = Long.MAX_VALUE;
    private int explicitGenerationDepth;
    private int inputDepth;
    private World structureDecorationWorld;
    private FFDStructureBeard.Previews structurePreviews;

    public ModernGenerationScheduler(long seed, boolean skylight, FFDModernStoneProvider stones,
                                     ModernGenerationSettings settings) {
        this(seed, skylight, stones, settings, null);
    }

    public ModernGenerationScheduler(long seed, boolean skylight, FFDModernStoneProvider stones,
                                     ModernGenerationSettings settings,
                                     IntIntFunction<ModernGenerationInput> inputs) {
        this(seed, skylight, stones, settings, inputs, false);
    }

    private ModernGenerationScheduler(long seed, boolean skylight, FFDModernStoneProvider stones,
                                     ModernGenerationSettings settings,
                                      IntIntFunction<ModernGenerationInput> inputs,
                                     boolean deepCaves) {
        this.seed = seed;
        this.stones = stones;
        this.inputs = inputs;
        this.skylight = skylight;
        this.deepCaves = deepCaves;
        this.settings = settings;
        synchronousContext = settings.workers == 0 ? new ModernNoiseContext(seed, stones, cache, deepCaves) : null;
        contexts = ThreadLocal.withInitial(() -> new ModernNoiseContext(seed, stones, cache, deepCaves));
        if (settings.workers == 0) {
            executor = null;
        } else {
            AtomicInteger threadNumber = new AtomicInteger();
            executor = new ThreadPoolExecutor(settings.workers, settings.workers, 30L, TimeUnit.SECONDS,
                    new PriorityBlockingQueue<>(11, ModernGenerationScheduler::compareWork), runnable -> {
                        Thread thread = new Thread(runnable, "FFD-Worldgen-" + threadNumber.incrementAndGet());
                        thread.setDaemon(true);
                        return thread;
                    }) {
                @Override
                protected void terminated() {
                    cache.clear();
                    super.terminated();
                }
            };
            executor.allowCoreThreadTimeOut(true);
        }
    }

    public static ModernGenerationScheduler deepCaves(long seed, FFDModernStoneProvider stones,
                                                      IntIntFunction<FFDStructureBeard> terrain) {
        return deepCaves(seed, stones, terrain, true);
    }

    public static ModernGenerationScheduler deepCaves(long seed, FFDModernStoneProvider stones,
                                                      IntIntFunction<FFDStructureBeard> terrain, boolean mapFeaturesEnabled) {
        return new ModernGenerationScheduler(seed, false, stones, ModernGenerationSettings.deepCavesDefaults(),
            (chunkX, chunkZ) -> new ModernGenerationInput(chunkX, chunkZ, Biomes.PLAINS,
                terrain.apply(chunkX, chunkZ), mapFeaturesEnabled), true);
    }

    public static long key(int chunkX, int chunkZ) {
        return (long) chunkX << 32 ^ chunkZ & 0xffffffffL;
    }

    ModernGenerationBridge handOff(World world) {
        checkOwner();
        if (structureDecorationWorld != world || seed != world.getSeed()) {
            throw new IllegalArgumentException("Generator belongs to a different world");
        }
        if (requests != 0 || sequence != 0 || inputDepth != 0 || explicitGenerationDepth != 0 || !pending.isEmpty()) {
            throw new IllegalStateException("External generation must be selected before the first terrain request");
        }
        ModernGenerationBridge bridge = new ModernGenerationBridge(world, seed, skylight, deepCaves, stones);
        external = bridge;
        close();
        return bridge;
    }

    public boolean externallyManaged() {
        return external != null;
    }

    ModernGenerationBridge bridge() {
        return external;
    }

    FFDModernStoneProvider materialStones() {
        return stones;
    }

    public void enableStructureDecoration(World world) {
        structureDecorationWorld = world;
    }

    @Nullable
    public FFDVerticalBiome cachedVerticalBiome(World world, int quartX, int quartY, int quartZ) {
        if (Thread.currentThread() != owner || closed || world != structureDecorationWorld || world.getSeed() != seed) {
            return null;
        }
        return cache.cachedVerticalBiome(quartX, quartY, quartZ);
    }

    public ModernProtoChunk take(int chunkX, int chunkZ) {
        checkOwner();
        requests++;
        long key = key(chunkX, chunkZ);
        Task task = pending.getAndMoveToLast(key);
        if (task != null) {
            reused++;
            promote(task);
        }
        while (true) {
            if (task == null) {
                makeRoom();
                task = createTask(chunkX, chunkZ, 0);
                pending.putAndMoveToLast(key, task);
                peakPending = Math.max(peakPending, pending.size());
                if (executor == null) task.run();
                else executor.execute(task);
            }
            long start = System.nanoTime();
            try {
                ModernProtoChunk result = task.get();
                consumed.addAndMoveToLast(key);
                if (consumed.size() > CONSUMED_LIMIT) consumed.removeFirstLong();
                return result;
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted awaiting modern chunk " + chunkX + "," + chunkZ, exception);
            } catch (ExecutionException | CancellationException exception) {
                if (!task.hinted || closed) {
                    throw new IllegalStateException("Modern generation failed at " + chunkX + "," + chunkZ + " seed=" + seed,
                            exception instanceof ExecutionException ? exception.getCause() : exception);
                }
                task = null;
            } finally {
                waitNanos += System.nanoTime() - start;
                pending.remove(key);
            }
        }
    }

    public void enableStructurePreviews(FFDStructureBeard.Previews previews) {
        checkOwner();
        structurePreviews = previews;
    }

    public void finishStructureDecoration(ModernProtoChunk prepared, Chunk target) {
        if (prepared.decorationTerrain == null) return;
        checkOwner();
        ModernNoiseContext context = executor == null ? synchronousContext : contexts.get();
        context.finishStructureDecoration(prepared, target, skylight, loadingProgress);
        prepared.generateTerrainStages(skylight);
    }

    public ModernProtoChunk restoreUnmodifiedTerrain(ModernProtoChunk prepared) {
        ModernGenerationInput input = prepared.previewInput;
        if (input == null) return prepared;
        checkOwner();
        ModernNoiseContext context = executor == null ? synchronousContext : contexts.get();
        FFDChunkLoadProgress progress = loadingProgress;
        int index = progress == null ? -1 : progress.index(input.chunkX, input.chunkZ);
        ModernProtoChunk result = ModernProtoChunk.generate(context, input.chunkX, input.chunkZ, skylight, input.structureTerrain);
        result.decorationSelection = prepared.decorationSelection;
        result.terrainWork = prepared.terrainWork == null ? null : prepared.terrainWork.retry(structureDecorationWorld);
        context.finish(result, input, skylight, progress, index, result.decorationSelection != null);
        result.generateTerrainStages(skylight);
        return result;
    }

    public DecorationTerrainSnapshots.Terrain prepareDecorationPreview(StructureDecorationStage.Selection source,
                                                                         Stage beforeStage) {
        checkOwner();
        int x = source.getChunkX();
        int z = source.getChunkZ();
        ModernGenerationInput input;
        inputDepth++;
        try {
            input = deepCaves
                    ? new ModernGenerationInput(x, z, Biomes.PLAINS, FFDStructureBeard.EMPTY,
                            source.isMapFeaturesEnabled())
                    : inputs.apply(x, z);
        } finally {
            inputDepth--;
        }
        if (beforeStage == Stage.LOCAL_MODIFICATIONS) {
            Task task = pending.get(key(x, z));
            if (task != null) {
                DecorationTerrainSnapshots.Terrain local = task.localPreview;
                if (local != null && task.input.matchesPreview(input)) return local;
            }
        }
        ModernNoiseContext context = executor == null ? synchronousContext : contexts.get();
        ModernProtoChunk buffer = ModernProtoChunk.generate(context, x, z, skylight, input.structureTerrain);
        buffer.decorationSelection = source;
        return context.prepareDecorationPreview(buffer, input, skylight, beforeStage);
    }

    public void beginPlayerTick() {
        checkOwner();
        playerTickStart = System.nanoTime();
        playerDeadline = playerTickStart + TimeUnit.MILLISECONDS.toNanos(PLAYER_BUDGET_MILLIS);
    }

    void discardUntrackedRequests(ChunkPredicate needed) {
        checkOwner();
        if (executor == null || explicitGenerationDepth != 0) return;
        ObjectIterator<Long2ObjectMap.Entry<Task>> iterator = pending.long2ObjectEntrySet().fastIterator();
        while (iterator.hasNext()) {
            Task task = iterator.next().getValue();
            if (task.failedHint() || (task.priority == 0 && !needed.test(task.chunkX, task.chunkZ)
                    && (task.isDone() || executor.remove(task)))) {
                task.cancel(false);
                iterator.remove();
            }
        }
    }

    public long preparePlayerChunks(WorldServer world, List<PlayerChunkMapEntry> missing,
                                    Predicate<EntityPlayerMP> canGenerate, int budgetMillis) {
        checkOwner();
        if (executor == null || explicitGenerationDepth != 0 || playerDeadline == Long.MAX_VALUE
            || System.nanoTime() >= playerDeadline || ModernGenerationLifecycle.schedulerFor(world) != this) {
            return Long.MIN_VALUE;
        }
        if (budgetMillis > PLAYER_BUDGET_MILLIS) {
            playerDeadline = Math.max(playerDeadline, playerTickStart + TimeUnit.MILLISECONDS.toNanos(budgetMillis));
        }
        int hints = 0;
        ObjectIterator<Long2ObjectMap.Entry<Task>> iterator = pending.long2ObjectEntrySet().fastIterator();
        while (iterator.hasNext()) {
            Task task = iterator.next().getValue();
            if (task.priority == TERRAIN_HINT) hints++;
            if (task.priority != 0 || !task.isDone() || task.isCancelled() || !task.success
                || ModernSpawnPreparation.hasPendingRequest(world, task.chunkX, task.chunkZ)) continue;
            PlayerChunkMapEntry entry = world.getPlayerChunkMap().getEntry(task.chunkX, task.chunkZ);
            if (entry == null || entry.getChunk() != null || !entry.hasPlayerMatching(canGenerate)) iterator.remove();
        }
        int limit = Math.min(missing.size(), settings.capacity * 2);
        int remaining = settings.capacity - pending.size() + hints;
        Object[] entries = missing instanceof ObjectArrayList ? ((ObjectArrayList<?>) missing).elements() : null;
        for (int i = 0; i < limit && remaining > 0 && canPreparePlayerChunk(); i++) {
            PlayerChunkMapEntry entry = entries == null ? missing.get(i) : (PlayerChunkMapEntry) entries[i];
            if (entry.getChunk() != null || !entry.hasPlayerMatching(canGenerate)) continue;
            ChunkPos pos = entry.getPos();
            Task task = pending.get(key(pos.x, pos.z));
            if ((task == null || task.priority == TERRAIN_HINT)
                    && !world.getChunkProvider().isChunkGeneratedAt(pos.x, pos.z)) {
                requestReady(pos.x, pos.z);
                remaining--;
            }
        }
        return playerDeadline;
    }

    public boolean requestReady(int chunkX, int chunkZ) {
        checkOwner();
        if (executor == null) return true;
        long key = key(chunkX, chunkZ);
        Task task = pending.getAndMoveToLast(key);
        if (task != null && task.failedHint()) {
            pending.remove(key);
            task = null;
        }
        if (task == null) {
            if (!reserveSlot(false)) return false;
            task = createTask(chunkX, chunkZ, 0);
            pending.putAndMoveToLast(key, task);
            peakPending = Math.max(peakPending, pending.size());
            executor.execute(task);
        } else {
            promote(task);
        }
        return task.isDone();
    }

    private void promote(Task task) {
        if (task.priority == 0) return;
        boolean requeue = !task.started && executor != null && executor.remove(task);
        task.priority = 0;
        if (requeue) executor.execute(task);
    }

    public boolean canPreparePlayerChunk() {
        checkOwner();
        return System.nanoTime() < playerDeadline;
    }

    void beginExplicitGeneration() {
        checkOwner();
        explicitGenerationDepth++;
    }

    void endExplicitGeneration() {
        checkOwner();
        explicitGenerationDepth--;
    }

    public void prefetch(int chunkX, int chunkZ) {
        checkOwner();
        if (executor == null || explicitGenerationDepth != 0) return;
        focusX = chunkX;
        focusZ = chunkZ;
        if (hasPrevious) updateDirection(chunkX - previousX, chunkZ - previousZ);
        previousX = chunkX;
        previousZ = chunkZ;
        hasPrevious = true;
        int side = rowWidth == 0 ? 1 : rowStep;
        int sideX = directionZ == 0 ? 0 : side;
        int sideZ = directionX == 0 ? 0 : side;
        int available = settings.lookahead;
        for (int distance = 1; distance <= settings.lookahead; distance++) {
            int rows = rowWidth == 0 ? 0 : (straightSteps + distance) / rowWidth;
            int forward = distance - rows * rowWidth;
            if (offer(chunkX + directionX * forward + sideX * rows,
                    chunkZ + directionZ * forward + sideZ * rows)) available--;
        }
        for (int distance = 0; distance < settings.lookahead && available > 0
                && pending.size() < settings.capacity; distance++) {
            if (offer(chunkX + directionX * distance + sideX, chunkZ + directionZ * distance + sideZ)) available--;
        }
    }

    private void updateDirection(int dx, int dz) {
        if (dx == directionX && dz == directionZ) {
            straightSteps++;
            if (straightSteps == rowWidth) rowWidth = 0;
        } else if (Math.abs((long) dx) + Math.abs((long) dz) == 1L) {
            directionX = dx;
            directionZ = dz;
            straightSteps = 1;
            rowWidth = 0;
        } else {
            int forward = directionX * dx + directionZ * dz;
            rowStep = directionX == 0 ? dx : dz;
            rowWidth = straightSteps > 0 && forward == -straightSteps && Math.abs(rowStep) == 1
                    ? straightSteps + 1 : 0;
            straightSteps = 0;
        }
    }

    private static int compareWork(Runnable left, Runnable right) {
        if (left instanceof Task) return right instanceof Task ? ((Task) left).compareTo((Task) right) : -1;
        return right instanceof Task ? 1 : 0;
    }

    boolean scheduleMapPreview(FutureTask<?> job) {
        if (!canOffer() || deepCaves || executor.getQueue().size() >= settings.workers) return false;
        try {
            executor.execute(job);
            return true;
        } catch (RejectedExecutionException stopped) {
            return false;
        }
    }

    boolean removeMapPreview(FutureTask<?> job) {
        return executor.remove(job);
    }

    private boolean canOffer() {
        return Thread.currentThread() == owner && !closed && executor != null && !executor.isShutdown()
                && inputDepth == 0;
    }

    public boolean offerTerrainHint(int chunkX, int chunkZ) {
        return offerTerrainHint(chunkX, chunkZ, 0);
    }

    public boolean offerTerrainHint(int chunkX, int chunkZ, int rank) {
        if (deepCaves || !canOffer() || pending.size() >= settings.capacity) return false;
        long key = key(chunkX, chunkZ);
        if (pending.containsKey(key) || consumed.contains(key)) return false;
        try {
            Task task = createTask(chunkX, chunkZ, TERRAIN_HINT);
            task.rank = rank;
            return submitOffer(key, task);
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    public boolean offer(int chunkX, int chunkZ) {
        if (!canOffer()) return false;
        long key = key(chunkX, chunkZ);
        if (pending.containsKey(key) || consumed.contains(key)) return false;
        if (pending.size() >= settings.capacity) {
            long distance = distance(chunkX, chunkZ);
            Task farthest = null;
            long farthestKey = 0L;
            for (ObjectIterator<Long2ObjectMap.Entry<Task>> iterator = pending.long2ObjectEntrySet().fastIterator();
                 iterator.hasNext(); ) {
                Task candidate = iterator.next().getValue();
                long candidateDistance = distance(candidate.chunkX, candidate.chunkZ);
                if (candidate.priority != 0 && candidateDistance > distance
                    && (candidate.isDone() || !candidate.started)) {
                    farthest = candidate;
                    farthestKey = key(candidate.chunkX, candidate.chunkZ);
                    distance = candidateDistance;
                }
            }
            if (farthest == null) return false;
            farthest.cancel(false);
            executor.remove(farthest);
            pending.remove(farthestKey);
        }
        return submitOffer(key, createTask(chunkX, chunkZ, 1));
    }

    private boolean submitOffer(long key, Task task) {
        if (!canOffer() || pending.size() >= settings.capacity || pending.containsKey(key) || consumed.contains(key)) {
            return false;
        }
        executor.execute(task);
        pending.putAndMoveToLast(key, task);
        peakPending = Math.max(peakPending, pending.size());
        return true;
    }

    private boolean reserveSlot(boolean required) {
        if (pending.size() < settings.capacity) return true;
        Task victim = null;
        for (ObjectIterator<Long2ObjectMap.Entry<Task>> iterator = pending.long2ObjectEntrySet().fastIterator();
             iterator.hasNext(); ) {
            Task task = iterator.next().getValue();
            if (task.priority == TERRAIN_HINT) {
                victim = task;
                if (task.isDone() || !task.started) break;
            } else if (victim == null && (required || task.priority != 0) && (task.isDone() || !task.started)) {
                victim = task;
            }
        }
        if (victim == null) return false;
        victim.cancel(false);
        if (executor != null) executor.remove(victim);
        pending.remove(key(victim.chunkX, victim.chunkZ));
        return true;
    }

    public void makeRoom() {
        if (!reserveSlot(true)) {
            throw new IllegalStateException("Modern generation capacity exhausted by running tasks");
        }
    }

    public long distance(int chunkX, int chunkZ) {
        return Math.abs((long) chunkX - focusX) + Math.abs((long) chunkZ - focusZ);
    }

    public Object2LongMap<String> statistics() {
        checkOwner();
        Object2LongLinkedOpenHashMap<String> result = new Object2LongLinkedOpenHashMap<>();
        result.put("requests", requests);
        result.put("reused", reused);
        result.put("completed", completed.get());
        result.put("calculationNanos", calculationNanos.get());
        result.put("calculationCpuNanos", calculationCpuNanos.get());
        result.put("baseNanos", baseNanos.get());
        result.put("inputNanos", inputNanos);
        result.put("waitNanos", waitNanos);
        result.put("pending", pending.size());
        result.put("peakPending", peakPending);
        result.put("workers", settings.workers);
        cache.statistics(result);
        ModernTerrainProfiler.appendTo(result);
        return result;
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        for (ObjectIterator<Long2ObjectMap.Entry<Task>> iterator = pending.long2ObjectEntrySet().fastIterator();
             iterator.hasNext(); ) iterator.next().getValue().cancel(true);
        pending.clear();
        consumed.clear();
        if (executor != null) {
            for (Runnable queued : executor.shutdownNow()) {
                if (queued instanceof FutureTask) ((FutureTask<?>) queued).cancel(false);
            }
        } else cache.clear();
        contexts.remove();
    }

    boolean isClosed() {
        return closed;
    }

    public Task createTask(int chunkX, int chunkZ, int priority) {
        checkOwner();
        inputDepth++;
        try {
            return buildTask(chunkX, chunkZ, priority);
        } finally {
            inputDepth--;
        }
    }

    private Task buildTask(int chunkX, int chunkZ, int priority) {
        FFDChunkLoadProgress progress = priority == TERRAIN_HINT ? null : loadingProgress;
        int progressIndex = progress == null ? -1 : progress.index(chunkX, chunkZ);
        if (progressIndex >= 0) progress.advance(progressIndex, FFDChunkLoadProgress.QUEUED);
        long inputStart = System.nanoTime();
        ModernGenerationInput input = inputs == null ? null : inputs.apply(chunkX, chunkZ);
        StructureDecorationStage.Selection decoration = input == null ? null
                : StructureDecorationStage.select(structureDecorationWorld, chunkX, chunkZ);
        if (decoration != null) decoration.enableTerrainPreview(this::prepareDecorationPreview);
        FFDStructureBeard terrain = input == null ? FFDStructureBeard.EMPTY : input.structureTerrain;
        Supplier<FFDStructureBeard> preview = structurePreviews != null && !deepCaves
            && (decoration == null || !decoration.readsDecorationTerrain())
            && input != null && input.mapFeaturesEnabled && terrain.isEmpty() && Thread.currentThread() == owner
            ? structurePreviews.capture(chunkX, chunkZ, FFDHeightHooks.MIN_Y, FFDHeightHooks.MAX_Y_EXCLUSIVE)
            : null;
        ModernProtoChunk.StructureInputs structureInputs = preview != null && STRUCTURE_TERRAIN && decoration == null
                ? ModernProtoChunk.StructureInputs.capture(structureDecorationWorld, seed) : null;
        ModernTerrainWork work = input == null || structureDecorationWorld == null ? null
                : ModernTerrainWork.prepare(structureDecorationWorld, input, deepCaves);
        inputNanos += System.nanoTime() - inputStart;
        return new Task(() -> {
            long start = System.nanoTime();
            long cpuStart = threadMetrics.isCurrentThreadCpuTimeSupported()
                    && threadMetrics.isThreadCpuTimeEnabled() ? threadMetrics.getCurrentThreadCpuTime() : -1L;
            ModernNoiseContext context = executor == null ? synchronousContext : contexts.get();
            FFDStructureBeard prediction = preview == null ? FFDStructureBeard.EMPTY : preview.get();
            ModernProtoChunk result = ModernProtoChunk.generate(context, chunkX, chunkZ, skylight,
                    prediction.isEmpty() ? terrain : prediction);
            baseNanos.addAndGet(System.nanoTime() - start);
            result.decorationSelection = decoration;
            result.terrainWork = work;
            if (!prediction.isEmpty()) {
                result.previewInput = input;
                result.structureInputs = structureInputs;
            }
            if (input != null && (prediction.isEmpty() || structureInputs != null)) {
                context.finish(result, input, skylight, progress, progressIndex, decoration != null);
                result.generateTerrainStages(skylight);
            }
            calculationNanos.addAndGet(System.nanoTime() - start);
            if (cpuStart >= 0L) calculationCpuNanos.addAndGet(threadMetrics.getCurrentThreadCpuTime() - cpuStart);
            completed.incrementAndGet();
            return result;
        }, priority, sequence++, chunkX, chunkZ, input);
    }

    public void checkOwner() {
        if (closed) throw new IllegalStateException("Modern generation scheduler is closed");
        if (Thread.currentThread() != owner)
            throw new IllegalStateException("Modern generation requests require the world thread");
    }

    public void setLoadingProgress(FFDChunkLoadProgress progress) {
        loadingProgress = progress;
    }

    public FFDChunkLoadProgress loadingProgress() {
        return loadingProgress;
    }

    @FunctionalInterface
    interface ChunkPredicate {
        boolean test(int chunkX, int chunkZ);
    }

    private static final class Task extends FutureTask<ModernProtoChunk> implements Comparable<Task> {
        private final long order;
        private final int chunkX;
        private final int chunkZ;
        private final ModernGenerationInput input;
        private final boolean hinted;
        private int priority;
        private int rank;
        private volatile boolean started;
        private boolean success;
        private volatile DecorationTerrainSnapshots.Terrain localPreview;

        private Task(Callable<ModernProtoChunk> action, int priority, long order,
                     int chunkX, int chunkZ, ModernGenerationInput input) {
            super(action);
            this.priority = priority;
            hinted = priority == TERRAIN_HINT;
            this.order = order;
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.input = input;
        }

        private boolean failedHint() {
            return hinted && isDone() && (isCancelled() || !success);
        }

        @Override
        protected void set(ModernProtoChunk result) {
            DecorationTerrainSnapshots.Terrain local = result.decorationTerrain == null
                    ? null : result.decorationTerrain.localPreview;
            success = true;
            super.set(result);
            if (!isCancelled()) localPreview = local;
        }

        @Override
        public void run() {
            started = true;
            super.run();
        }

        @Override
        public int compareTo(Task other) {
            int comparison = Integer.compare(priority, other.priority);
            if (comparison == 0 && priority == TERRAIN_HINT) comparison = Integer.compare(rank, other.rank);
            return comparison == 0 ? Long.compare(order, other.order) : comparison;
        }
    }
}
