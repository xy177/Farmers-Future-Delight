package xy177.farmersfuturedelight.common.world.modern;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.chunk.Chunk;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeDefinition.Stage;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeSampler;
import xy177.farmersfuturedelight.common.world.noise.FFDXoroshiroRandom;
import xy177.farmersfuturedelight.common.world.terrain.FFDDensityFunction;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernAquifer;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.worldgen.FFDModernStoneProvider;
import xy177.farmersfuturedelight.common.worldgen.WorldGenModernOreVeins;

public final class ModernNoiseContext implements ModernNoiseChunk.NodeSource {
    final FFDModernWorldgenData data;
    final WorldGenModernOreVeins veins;
    private final long seed;
    final boolean deepCaves;
    final boolean extended;
    private final FFDModernStoneProvider stones;
    final ModernGenerationCache cache;
    private ModernNoiseChunk.Sweep sweep;
    private ModernTerrainPipeline pipeline;
    private ModernTerrainPipeline previewPipeline;
    private ObjectArrayList<ModernTerrainPipeline.TerrainSample> borrowed;
    private FFDVerticalBiomeSampler verticalSampler;
    private final FFDDensityFunction[] fields;
    private final FFDXoroshiroRandom.PositionalFactory deepslateRandom;
    private final IBlockState deepslate;
    final int transitionMinimum;
    final int transitionMaximum;
    private final FFDXoroshiroRandom.PositionalFactory bedrockRandom;

    public ModernNoiseContext(long seed, FFDModernStoneProvider stones) {
        this(seed, stones, new ModernGenerationCache(), false);
    }

    ModernNoiseContext(long seed, FFDModernStoneProvider stones, ModernGenerationCache cache,
                       boolean deepCaves) {
        this(seed, stones, cache, deepCaves, false);
    }

    ModernNoiseContext(long seed, FFDModernStoneProvider stones, ModernGenerationCache cache,
                       boolean deepCaves, boolean extended) {
        this.seed = seed;
        this.stones = stones;
        this.cache = cache;
        this.deepCaves = deepCaves;
        this.extended = extended;
        data = FFDModernWorldgenData.forWorker(seed, 32768);
        veins = new WorldGenModernOreVeins(data, stones);
        FFDModernWorldgenData.FinalDensityComponents components = data.finalDensityComponents();
        fields = new FFDDensityFunction[] {components.main(), components.noodleToggle(),
                components.noodleThickness(), components.noodleRidgeA(), components.noodleRidgeB()};
        deepslateRandom = data.positionalFactory("minecraft:deepslate");
        bedrockRandom = deepCaves ? data.positionalFactory("minecraft:bedrock_floor") : null;
        deepslate = stones.deepslate();
        transitionMinimum = FFDConfig.deepslateTransitionMinY;
        transitionMaximum = FFDConfig.deepslateTransitionMaxY;
    }

    static ModernNoiseContext pooled(long seed, FFDModernStoneProvider stones, ModernGenerationCache cache,
                                     boolean deepCaves, boolean extended) {
        ModernNoiseContext context = new ModernNoiseContext(seed, stones, cache, deepCaves, extended);
        context.borrowed = new ObjectArrayList<>();
        return context;
    }

    private static long columnKey(int blockX, int blockZ) {
        return (long) blockX << 32 | (blockZ & 0xffffffffL);
    }

    void borrow(ModernTerrainPipeline.TerrainSample sample) {
        if (borrowed == null || sample.borrowed) return;
        sample.borrowed = true;
        borrowed.add(sample);
    }

    void releaseSamples() {
        if (borrowed == null) return;
        Object[] samples = borrowed.elements();
        for (int i = 0, count = borrowed.size(); i < count; ++i) {
            ((ModernTerrainPipeline.TerrainSample) samples[i]).release();
        }
        borrowed.clear();
    }

    @Override
    public double[] column(int blockX, int blockZ) {
        long key = columnKey(blockX, blockZ);
        double[] column = cache.nodes.get(key);
        if (column != null) return column;
        ModernNodeCache.Partial partial = cache.nodes.partial(key, false);
        final int stride = ModernNoiseChunk.GRID_HEIGHT;
        column = new double[fields.length * stride];
        for (int y = 0; y < stride; y++) {
            int blockY = FFDModernWorldgenData.MIN_Y + y * FFDModernWorldgenData.CELL_HEIGHT;
            double[] prior = partial == null ? null : partial.get(y);
            for (int field = 0; field < fields.length; field++) {
                column[field * stride + y] = prior == null
                    ? fields[field].sample(blockX, blockY, blockZ) : prior[field];
            }
        }
        cache.nodes.put(key, column);
        return column;
    }

    @Override
    public double[] cachedColumn(int blockX, int blockZ) {
        return cache.nodes.get(columnKey(blockX, blockZ));
    }

    @Override
    public double[] node(int blockX, int blockY, int blockZ) {
        return node(blockX, blockY, blockZ, columnKey(blockX, blockZ), false);
    }

    @Override
    public double[] nodeOrColumn(int blockX, int blockY, int blockZ) {
        long key = columnKey(blockX, blockZ);
        double[] column = cache.nodes.get(key);
        return column != null ? column : node(blockX, blockY, blockZ, key, true);
    }

    private double[] node(int blockX, int blockY, int blockZ, long key, boolean columnMiss) {
        int gridY = (blockY - FFDModernWorldgenData.MIN_Y) / FFDModernWorldgenData.CELL_HEIGHT;
        ModernNodeCache.Partial partial = cache.nodes.partial(key, true);
        double[] result = partial.get(gridY);
        if (result != null) return result;
        // A sparse neighbor has just looked for the complete immutable column. A
        // concurrent publication can only replace our result with identical nodes.
        double[] column = columnMiss ? null : cache.nodes.get(key);
        result = new double[fields.length];
        for (int field = 0; field < fields.length; field++) {
            result[field] = column == null ? fields[field].sample(blockX, blockY, blockZ)
                : column[field * ModernNoiseChunk.GRID_HEIGHT + gridY];
        }
        return partial.publish(gridY, result);
    }

    ModernNoiseChunk.Sweep sweep() {
        if (sweep == null) sweep = new ModernNoiseChunk.Sweep();
        return sweep;
    }

    public ModernNoiseChunk sample(int chunkX, int chunkZ) {
        return cache.noise(this, chunkX, chunkZ);
    }

    public ModernNoiseChunk sampleNeighbor(int chunkX, int chunkZ) {
        return cache.neighborNoise(this, chunkX, chunkZ);
    }

    ModernTerrainPipeline pipeline() {
        if (pipeline == null) pipeline = new ModernTerrainPipeline(seed, this, stones);
        return pipeline;
    }

    FFDVerticalBiomeSampler verticalSampler() {
        if (verticalSampler == null) verticalSampler = cache.verticalBiomeSampler(data);
        return verticalSampler;
    }

    void finish(ModernProtoChunk prepared, ModernGenerationInput input, boolean skylight,
                FFDChunkLoadProgress progress, int progressIndex, boolean pauseForStructureDecoration) {
        pipeline().finish(prepared, input, skylight, progress, progressIndex, pauseForStructureDecoration, false);
    }

    void finishStructureDecoration(ModernProtoChunk prepared, Chunk target,
                                   boolean skylight, FFDChunkLoadProgress progress) {
        ModernGenerationInput input = prepared.decorationTerrain.input;
        int progressIndex = progress == null ? -1 : progress.index(input.chunkX, input.chunkZ);
        pipeline().finishStructureDecoration(prepared, target, skylight, progress, progressIndex);
    }

    DecorationTerrainSnapshots.Terrain prepareDecorationPreview(ModernProtoChunk prepared, ModernGenerationInput input,
                                                                 boolean skylight, Stage beforeStage) {
        if (previewPipeline == null) previewPipeline = new ModernTerrainPipeline(seed, this, stones);
        return previewPipeline.prepareDecorationPreview(prepared, input, skylight, beforeStage);
    }

    IBlockState deepCavesBoundary(int blockX, int blockY, int blockZ) {
        if (blockY >= ModernProtoChunk.DEEP_CAVES_ROOF) {
            return blockY <= ModernProtoChunk.DEEP_CAVES_TOP
                    ? Blocks.BEDROCK.getDefaultState() : Blocks.AIR.getDefaultState();
        }
        int floorDepth = blockY - FFDModernWorldgenData.MIN_Y;
        return floorDepth == 0 || floorDepth > 0 && floorDepth < 5
            && bedrockRandom.firstFloatAt(blockX, blockY, blockZ) < (5 - floorDepth) / 5.0D
                ? Blocks.BEDROCK.getDefaultState() : null;
    }

    int preliminaryHeight(int blockX, int blockZ) {
        return cache.preliminaryHeight(this, blockX, blockZ);
    }

    FFDModernAquifer aquifer(int chunkX, int chunkZ) {
        return new FFDModernAquifer(
                data, chunkX, chunkZ, this::preliminaryHeight);
    }

    IBlockState stoneAt(int blockX, int blockY, int blockZ) {
        if (deepslate == null) return Blocks.STONE.getDefaultState();
        if (blockY <= transitionMinimum) return deepslate;
        if (blockY >= transitionMaximum || transitionMaximum <= transitionMinimum) return Blocks.STONE.getDefaultState();
        double probability = (transitionMaximum - blockY) / (double) (transitionMaximum - transitionMinimum);
        return deepslateRandom.firstFloatAt(blockX, blockY, blockZ) < probability
                ? deepslate : Blocks.STONE.getDefaultState();
    }
}
