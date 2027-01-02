package xy177.farmersfuturedelight.common.world.modern;

import net.minecraft.block.state.IBlockState;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import xy177.farmersfuturedelight.common.world.FFDGeneratedBlockEntities;
import xy177.farmersfuturedelight.common.world.modern.ModernTerrainStage.Commit;
import xy177.farmersfuturedelight.common.world.modern.ModernTerrainStage.Task;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Objects;

final class ModernTerrainWork {
    static final boolean ENABLED = Boolean.parseBoolean(System.getProperty("ffd.worldgen.terrainStages", "true"));
    private static volatile ModernTerrainStage[] stages = new ModernTerrainStage[0];

    private final Thread owner = Thread.currentThread();
    final ModernGenerationInput input;
    private final boolean deepCaves;
    private final Task[] tasks;
    private final Commit[] commits;
    private int count;
    private boolean generated;
    private boolean committed;

    static synchronized void register(ModernTerrainStage stage) {
        Objects.requireNonNull(stage);
        for (ModernTerrainStage existing : stages) {
            if (existing == stage) return;
        }
        ModernTerrainStage[] next = Arrays.copyOf(stages, stages.length + 1);
        next[stages.length] = stage;
        stages = next;
    }

    @Nullable
    static ModernTerrainWork prepare(World world, ModernGenerationInput input, boolean deepCaves) {
        if (!ENABLED) return null;
        ModernTerrainWork work = null;
        ModernTerrainStage[] current = stages;
        for (ModernTerrainStage stage : current) {
            Task task = stage.prepare(world, input);
            if (task == null) continue;
            if (work == null) work = new ModernTerrainWork(input, deepCaves, current.length);
            work.tasks[work.count++] = task;
        }
        return work;
    }

    private ModernTerrainWork(ModernGenerationInput input, boolean deepCaves, int capacity) {
        this.deepCaves = deepCaves;
        this.input = input;
        tasks = new Task[capacity];
        commits = new Commit[capacity];
    }

    void generate(ModernTerrainBuffer buffer) {
        if (generated) throw new IllegalStateException("Terrain stages already ran");
        View view = new View(input, buffer, deepCaves);
        try {
            for (int i = 0; i < count; i++) {
                commits[i] = tasks[i].generate(view);
            }
            generated = true;
        } finally {
            view.buffer = null;
        }
    }

    @Nullable
    ModernTerrainWork retry(World world) {
        if (committed || Thread.currentThread() != owner) throw new IllegalStateException("Invalid fallback handoff");
        if (!generated) return this;
        committed = true;
        return prepare(world, input, deepCaves);
    }

    void finishFallback(Chunk target, boolean skylight, FFDGeneratedBlockEntities.Pending entities) {
        if (target.x != input.chunkX || target.z != input.chunkZ) throw new IllegalStateException("Wrong fallback chunk");
        ModernTerrainWork actual = retry(target.getWorld());
        if (actual == null) return;
        ExtendedBlockStorage[] targetSections = target.getBlockStorageArray();
        ExtendedBlockStorage[] logical = new ExtendedBlockStorage[FFDModernWorldgenData.HEIGHT >> 4];
        for (int i = 0; i < logical.length; i++) {
            logical[i] = targetSections[FFDHeightHooks.storageIndexForChunk(FFDModernWorldgenData.MIN_Y + (i << 4), target)];
        }
        actual.generate(new ModernTerrainBuffer(logical, input, skylight, entities));
        for (int i = 0; i < logical.length; i++) {
            targetSections[FFDHeightHooks.storageIndexForChunk(FFDModernWorldgenData.MIN_Y + (i << 4), target)] = logical[i];
        }
        actual.commit(target);
    }

    void commit(Chunk target) {
        if (Thread.currentThread() != owner || committed || !generated
                || target.x != input.chunkX || target.z != input.chunkZ) {
            throw new IllegalStateException("Invalid terrain stage handoff");
        }
        committed = true;
        for (int i = 0; i < count; i++) {
            if (commits[i] != null) commits[i].apply(target);
        }
    }

    private static final class View implements ModernTerrainStage.Terrain {
        private final ModernGenerationInput input;
        private final Thread thread = Thread.currentThread();
        private ModernTerrainBuffer buffer;

        private final boolean deepCaves;

        private View(ModernGenerationInput input, ModernTerrainBuffer buffer, boolean deepCaves) {
            this.deepCaves = deepCaves;
            this.input = input;
            this.buffer = buffer;
        }

        @Override public int chunkX() { return input.chunkX; }
        @Override public int chunkZ() { return input.chunkZ; }
        @Override public int minY() { return FFDModernWorldgenData.MIN_Y; }
        @Override public boolean deepCaves() { return deepCaves; }
        @Override public int maxYExclusive() {
            return deepCaves ? ModernProtoChunk.DEEP_CAVES_TOP + 1 : minY() + FFDModernWorldgenData.HEIGHT;
        }

        @Override
        public ExtendedBlockStorage[] sections() {
            check(0, minY(), 0);
            return buffer.getBlockStorageArray();
        }

        private void check(int x, int y, int z) {
            if (Thread.currentThread() != thread || buffer == null) {
                throw new IllegalStateException("Terrain access outside generation");
            }
            if ((x | z) >>> 4 != 0 || y < minY() || y >= maxYExclusive()) {
                throw new IndexOutOfBoundsException("Outside terrain section: " + x + "," + y + "," + z);
            }
        }

        @Override
        public IBlockState stateAt(int x, int y, int z) {
            check(x, y, z);
            return buffer.stateAt(x, y, z);
        }

        @Override
        public void setState(int x, int y, int z, IBlockState state) {
            check(x, y, z);
            buffer.setState(x, y, z, state);
        }

        @Override
        public Biome biomeAt(int blockX, int blockZ) {
            return input.biomeAt(blockX, blockZ);
        }
    }
}
