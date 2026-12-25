package xy177.farmersfuturedelight.common.world.modern;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.common.property.IExtendedBlockState;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.world.FFDGeneratedBlockEntities;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeProvider;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeData;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernAquifer;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.worldgen.FFDStructureBeard;
import xy177.farmersfuturedelight.common.worldgen.WorldGenModernOreVeins;
import xy177.farmersfuturedelight.common.worldgen.WorldGenVerticalCaveBiomes;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.CancellationException;

public final class ModernProtoChunk {
    public static final int DEEP_CAVES_ROOF = 62;
    public static final int DEEP_CAVES_TOP = 64;
    public static final int DEEP_CAVES_OFFSET = -FFDModernWorldgenData.MIN_Y;
    // Managed checkpoints do not allocate the lattice until a native stage requires it.
    @Nullable
    public ModernNoiseChunk noise;
    private final FFDStructureBeard structureTerrain;
    private final int transitionMinimum;
    private final int transitionMaximum;
    ModernGenerationInput previewInput;
    StructureInputs structureInputs;
    ModernTerrainWork terrainWork;
    private final ExtendedBlockStorage[] sections;
    private int[] surfaceHeights;
    private final FFDGeneratedBlockEntities.Pending blockEntities = new FFDGeneratedBlockEntities.Pending();
    private final IntArrayList fluidUpdates;
    private FFDVerticalBiomeData verticalBiomes;
    private boolean committed;
    ModernTerrainPipeline.DecorationTerrain decorationTerrain;
    StructureDecorationStage.Selection decorationSelection;

    private ModernProtoChunk(ModernNoiseContext context, ModernNoiseChunk noise,
                             FFDStructureBeard structureTerrain, ExtendedBlockStorage[] sections,
                             int[] surfaceHeights, IntArrayList fluidUpdates) {
        this(context.transitionMinimum, context.transitionMaximum, noise, structureTerrain, sections,
                surfaceHeights, fluidUpdates);
    }

    ModernProtoChunk(int transitionMinimum, int transitionMaximum, @Nullable ModernNoiseChunk noise,
                     FFDStructureBeard structureTerrain, ExtendedBlockStorage[] sections,
                     int[] surfaceHeights, IntArrayList fluidUpdates) {
        this.noise = noise;
        this.structureTerrain = structureTerrain;
        this.transitionMinimum = transitionMinimum;
        this.transitionMaximum = transitionMaximum;
        this.sections = sections;
        this.surfaceHeights = surfaceHeights;
        this.fluidUpdates = fluidUpdates;
    }

    static ModernProtoChunk generate(ModernNoiseContext context, int chunkX, int chunkZ, boolean skylight,
                                     FFDStructureBeard structureTerrain) {
        return generate(context, chunkX, chunkZ, skylight, structureTerrain, FFDModernWorldgenData.HEIGHT >> 4);
    }

    static ModernProtoChunk generate(ModernNoiseContext context, int chunkX, int chunkZ, boolean skylight,
                                     FFDStructureBeard structureTerrain, int sectionCount) {
        ModernNoiseChunk noise = context.sample(chunkX, chunkZ);
        ExtendedBlockStorage[] sections = new ExtendedBlockStorage[sectionCount];
        int[] surfaces = new int[256];
        Arrays.fill(surfaces, FFDModernWorldgenData.MIN_Y - 1);
        IntArrayList fluids = new IntArrayList();
        ModernTerrainPipeline pipeline = context.pipeline();
        FFDModernAquifer aquifer = pipeline.aquifer(noise);
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;
        boolean deep = context.deepCaves;
        boolean adaptTerrain = !structureTerrain.isEmpty();
        boolean identityAir = context.extended || adaptTerrain && !deep;
        ModernSurfaceStage extendedSurface = context.extended ? pipeline.surfaceRules : null;
        int structureYOffset = deep ? DEEP_CAVES_OFFSET : 0;
        WorldGenModernOreVeins.Sampler veins = context.veins.sampler(startX, startZ);
        ModernNoiseChunk.Sweep density = context.sweep();
        final int minY = FFDModernWorldgenData.MIN_Y;
        final int endY = deep ? DEEP_CAVES_TOP + 1
            : adaptTerrain ? FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT
            : noise.terrainEndY(aquifer.dryAirFromY());
        short[] materials = deep || adaptTerrain ? null : noise.beginMaterials(endY);
        for (int localX = 0; localX < 16; localX++) {
            if (Thread.currentThread().isInterrupted()) throw new CancellationException("Modern generation interrupted");
            for (int localZ = 0; localZ < 16; localZ++) {
                int blockX = startX + localX;
                int blockZ = startZ + localZ;
                int columnIndex = (localZ << 4) | localX;
                density.column(noise, localX, localZ, endY - minY);
                int naturalSurface = deep ? context.preliminaryHeight(blockX, blockZ) : endY;
                int surface = minY - 1;
                for (int sectionBottom = minY, sectionIndex = 0;
                     sectionBottom < endY; sectionBottom += 16, ++sectionIndex) {
                    ExtendedBlockStorage section = sections[sectionIndex];
                    int sectionEnd = Math.min(endY, sectionBottom + 16);
                    for (int blockY = sectionBottom; blockY < sectionEnd; blockY++) {
                        IBlockState state = deep ? context.deepCavesBoundary(blockX, blockY, blockZ) : null;
                        if (state == null && blockY < naturalSurface) {
                            double rockDensity = density.sample(blockY);
                            if (adaptTerrain)
                                rockDensity += structureTerrain.sample(blockX, blockY + structureYOffset, blockZ);
                            state = aquifer.computeSubstance(blockX, blockY, blockZ, rockDensity);
                            if (state != null) {
                                if (materials != null) {
                                    int height = blockY - minY;
                                    int index = ((height >> 3) << 8) | columnIndex;
                                    Block block = state.getBlock();
                                    int material = block == Blocks.AIR ? ModernNoiseChunk.AIR
                                        : block == Blocks.WATER ? ModernNoiseChunk.WATER : ModernNoiseChunk.LAVA;
                                    materials[index] |= (short) (material << ((height & 7) << 1));
                                }
                                if (aquifer.shouldScheduleFluidUpdate() && isFluid(state)) {
                                    fluids.add(FFDHeightHooks.packLocalBlockChange(localX, blockY, localZ));
                                }
                            }
                        }
                        if (state == null) state = veins.stateAt(blockX, blockY, blockZ);
                        if (state == null) {
                            if (blockY >= 0) state = Blocks.STONE.getDefaultState();
                            else state = extendedSurface == null ? context.stoneAt(blockX, blockY, blockZ)
                                : extendedSurface.stoneStateAt(blockX, blockY, blockZ);
                        }
                        Material material = state.getMaterial();
                        if (material.isSolid()) surface = blockY;
                        if (identityAir ? state.getBlock() == Blocks.AIR : material == Material.AIR) continue;
                        if (section == null) {
                            section = new ExtendedBlockStorage(sectionBottom, skylight);
                            sections[sectionIndex] = section;
                        }
                        writeInitial(section, localX, blockY & 15, localZ, state);
                    }
                }
                surfaces[columnIndex] = surface;
            }
        }
        if (materials != null) noise.publishMaterials(materials);
        return new ModernProtoChunk(context, noise, structureTerrain, sections, surfaces, fluids);
    }

    // The density sweep visits each voxel once on a fresh page. Its old state is always air.
    private static void writeInitial(ExtendedBlockStorage section, int x, int y, int z, IBlockState state) {
        if (state instanceof IExtendedBlockState) state = ((IExtendedBlockState) state).getClean();
        Block block = state.getBlock();
        if (block != Blocks.AIR) {
            section.blockRefCount++;
            if (block.getTickRandomly()) section.tickRefCount++;
        }
        section.getData().set(x, y, z, state);
    }

    public static boolean isFluid(IBlockState state) {
        Material material = state.getMaterial();
        return material == Material.WATER || material == Material.LAVA;
    }

    @Nullable
    public int[] surfaceHeights() {
        return surfaceHeights;
    }

    ModernNoiseChunk requireNoise(ModernNoiseContext context, int chunkX, int chunkZ) {
        if (noise == null) noise = context.sample(chunkX, chunkZ);
        return noise;
    }

    void releaseDecoration(boolean retainNoise) {
        decorationTerrain = null;
        surfaceHeights = null;
        if (!retainNoise) releaseNoise();
    }

    void releaseNoise() {
        noise = null;
    }

    ExtendedBlockStorage[] sections() {
        if (committed) throw new IllegalStateException("Modern prototype chunk was already committed");
        return sections;
    }

    ModernTerrainBuffer terrainBuffer(ModernGenerationInput input, boolean skylight) {
        ModernTerrainBuffer buffer = new ModernTerrainBuffer(sections(), input, skylight, blockEntities);
        buffer.structureInputs = structureInputs;
        return buffer;
    }

    void generateTerrainStages(boolean skylight) {
        if (terrainWork != null && hasTerrain()) {
            terrainWork.generate(terrainBuffer(terrainWork.input, skylight));
        }
    }

    public void finishFallbackStages(Chunk chunk, FFDGeneratedBlockEntities.Pending entities) {
        if (terrainWork != null) terrainWork.finishFallback(chunk, chunk.getWorld().provider.hasSkyLight(), entities);
    }

    FFDGeneratedBlockEntities.Pending blockEntities() {
        return blockEntities;
    }

    public void rememberBlockEntities(Chunk chunk, int yOffset) {
        blockEntities.remember(chunk, yOffset);
    }

    public FFDStructureBeard structureTerrain() {
        return structureTerrain;
    }

    public boolean matchesStructureTerrain(FFDStructureBeard actual) {
        return structureTerrain.matches(actual) && (previewInput == null
            || transitionMinimum == FFDConfig.deepslateTransitionMinY
            && transitionMaximum == FFDConfig.deepslateTransitionMaxY);
    }

    public boolean matchesStructureInputs(World world) {
        return structureInputs == null || structureInputs.matches(world, previewInput);
    }

    static final class StructureInputs {
        private final BiomeProvider provider;
        private final int configuration = FFDConfig.configurationRevision();
        private final FFDVerticalBiome[] sampling = FFDVerticalBiome.samplingEntries();
        private final FFDVerticalBiome[] features = FFDVerticalBiome.featureEntries();
        private ObjectArrayList<BlockPos> frozenColumns;

        private StructureInputs(BiomeProvider provider) {
            this.provider = provider;
        }

        @Nullable
        static StructureInputs capture(@Nullable World world, long seed) {
            if (world == null || world.getSeed() != seed || world.getSeaLevel() != FFDModernWorldgenData.SEA_LEVEL) {
                return null;
            }
            BiomeProvider provider = world.getBiomeProvider();
            return provider instanceof FFDModernBiomeProvider && ((FFDModernBiomeProvider) provider).resolver().hasStableTies()
                    ? new StructureInputs(provider) : null;
        }

        void frozenColumn(BlockPos pos) {
            if (frozenColumns == null) frozenColumns = new ObjectArrayList<>();
            frozenColumns.add(pos);
        }

        private boolean matches(World world, ModernGenerationInput input) {
            if (configuration != FFDConfig.configurationRevision() || sampling != FFDVerticalBiome.samplingEntries()
                    || features != FFDVerticalBiome.featureEntries() || world.getBiomeProvider() != provider
                    || world.getSeaLevel() != FFDModernWorldgenData.SEA_LEVEL
                    || world.getWorldInfo().isMapFeaturesEnabled() != input.mapFeaturesEnabled) return false;
            if (frozenColumns != null) {
                Object[] positions = frozenColumns.elements();
                for (int i = 0, count = frozenColumns.size(); i < count; i++) {
                    BlockPos pos = (BlockPos) positions[i];
                    if (world.getBiome(pos) != input.biomeAt(pos.getX(), pos.getZ())) return false;
                }
            }
            return true;
        }
    }

    public boolean hasTerrain() {
        return verticalBiomes != null;
    }

    public void decorateStructureTerrain(Chunk chunk,
            WorldGenVerticalCaveBiomes.Access access) {
        if (decorationSelection != null) {
            decorationSelection.decorate(chunk, access, FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT);
        }
    }

    public StructureDecorationStage.Selection getDecorationSelection() {
        return decorationSelection;
    }

    public FFDVerticalBiomeData verticalBiomes() {
        if (verticalBiomes == null) throw new IllegalStateException("Modern terrain is incomplete");
        return verticalBiomes;
    }

    public IntArrayList fluidUpdates() {
        return fluidUpdates;
    }

    public void commitTo(Chunk chunk) {
        if (committed) throw new IllegalStateException("Modern prototype chunk was already committed");
        ExtendedBlockStorage[] target = chunk.getBlockStorageArray();
        if (target.length != sections.length) throw new IllegalStateException("Modern chunk section count mismatch");
        for (int logical = 0; logical < sections.length; logical++) {
            int blockY = FFDModernWorldgenData.MIN_Y + (logical << 4);
            int storage = FFDHeightHooks.storageIndexForChunk(blockY, chunk);
            if (storage < 0 || storage >= target.length) {
                throw new IllegalStateException("Modern chunk storage mapping is invalid at " + blockY);
            }
            target[storage] = sections[logical];
        }
        committed = true;
        if (terrainWork != null && hasTerrain()) terrainWork.commit(chunk);
    }

    public void commitDeepCaves(Chunk chunk) {
        if (committed) throw new IllegalStateException("Modern prototype chunk was already committed");
        ExtendedBlockStorage[] target = chunk.getBlockStorageArray();
        int lastSection = (DEEP_CAVES_TOP + DEEP_CAVES_OFFSET) >> 4;
        for (int index = 0; index <= lastSection; index++) {
            ExtendedBlockStorage source = sections[index];
            if (source == null) continue;
            ExtendedBlockStorage section = new ExtendedBlockStorage(index << 4, false);
            int maximumLayer = index == lastSection ? (DEEP_CAVES_TOP & 15) : 15;
            for (int layer = 0; layer <= maximumLayer; layer++) {
                for (int localZ = 0; localZ < 16; localZ++) {
                    for (int localX = 0; localX < 16; localX++) {
                        section.set(localX, layer, localZ, source.get(localX, layer, localZ));
                    }
                }
            }
            target[index] = section;
        }
        committed = true;
        if (terrainWork != null) terrainWork.commit(chunk);
    }

    void completeTerrain(FFDVerticalBiomeData biomes) {
        if (committed || verticalBiomes != null) throw new IllegalStateException("Modern terrain was already completed");
        verticalBiomes = Objects.requireNonNull(biomes);
    }
}
