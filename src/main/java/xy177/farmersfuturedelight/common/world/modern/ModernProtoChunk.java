package xy177.farmersfuturedelight.common.world.modern;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.Arrays;
import java.util.concurrent.CancellationException;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import xy177.farmersfuturedelight.common.world.FFDGeneratedBlockEntities;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernAquifer;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeData;
import xy177.farmersfuturedelight.common.worldgen.FFDStructureBeard;
import xy177.farmersfuturedelight.common.worldgen.WorldGenModernOreVeins;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class ModernProtoChunk {
    public static final int DEEP_CAVES_ROOF = 62;
    public static final int DEEP_CAVES_TOP = 64;
    public static final int DEEP_CAVES_OFFSET = -FFDModernWorldgenData.MIN_Y;
    public final ModernNoiseChunk noise;
    private final ExtendedBlockStorage[] sections;
    private final int[] surfaceHeights;
    private final FFDGeneratedBlockEntities.Pending blockEntities = new FFDGeneratedBlockEntities.Pending();
    private int[] fluidUpdates;
    private FFDVerticalBiomeData verticalBiomes;
    private boolean committed;
    ModernTerrainPipeline.DecorationTerrain decorationTerrain;
    StructureDecorationStage.Selection decorationSelection;

    private ModernProtoChunk(ModernNoiseChunk noise, ExtendedBlockStorage[] sections,
                             int[] surfaceHeights, int[] fluidUpdates) {
        this.noise = noise;
        this.sections = sections;
        this.surfaceHeights = surfaceHeights;
        this.fluidUpdates = fluidUpdates;
    }

    static ModernProtoChunk generate(ModernNoiseContext context, int chunkX, int chunkZ, boolean skylight,
                                     FFDStructureBeard structureTerrain) {
        ModernNoiseChunk noise = context.sample(chunkX, chunkZ);
        ExtendedBlockStorage[] sections = new ExtendedBlockStorage[FFDModernWorldgenData.HEIGHT >> 4];
        int[] surfaces = new int[256];
        Arrays.fill(surfaces, FFDModernWorldgenData.MIN_Y - 1);
        IntArrayList fluids = new IntArrayList();
        FFDModernAquifer aquifer = context.aquifer(chunkX, chunkZ);
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;
        boolean adaptTerrain = !structureTerrain.isEmpty();
        int structureYOffset = context.deepCaves ? DEEP_CAVES_OFFSET : 0;
        WorldGenModernOreVeins.Sampler veins = context.veins.sampler(startX, startZ);
        for (int localX = 0; localX < 16; localX++) {
            if (Thread.currentThread().isInterrupted()) throw new CancellationException("Modern generation interrupted");
            for (int localZ = 0; localZ < 16; localZ++) {
                int blockX = startX + localX;
                int blockZ = startZ + localZ;
                ModernNoiseChunk.Column density = noise.column(localX, localZ);
                int endY = context.deepCaves ? DEEP_CAVES_TOP + 1
                        : FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT;
                int naturalSurface = context.deepCaves ? context.preliminaryHeight(blockX, blockZ) : endY;
                for (int blockY = FFDModernWorldgenData.MIN_Y;
                     blockY < endY; blockY++) {
                    IBlockState state = context.deepCaves ? context.deepCavesBoundary(blockX, blockY, blockZ) : null;
                    if (state == null && blockY < naturalSurface) {
                        double rockDensity = density.sample(blockY);
                        if (adaptTerrain) rockDensity += structureTerrain.sample(blockX, blockY + structureYOffset, blockZ);
                        state = aquifer.computeSubstance(blockX, blockY, blockZ, rockDensity);
                        if (aquifer.shouldScheduleFluidUpdate() && state != null && isFluid(state)) {
                            fluids.add(FFDHeightHooks.packLocalBlockChange(localX, blockY, localZ));
                        }
                    }
                    if (state == null) state = veins.stateAt(blockX, blockY, blockZ);
                    if (state == null) state = blockY < 0 ? context.stoneAt(blockX, blockY, blockZ) : Blocks.STONE.getDefaultState();
                    if (state.getMaterial().isSolid()) surfaces[localZ * 16 + localX] = blockY;
                    if (state.getMaterial() == net.minecraft.block.material.Material.AIR) continue;
                    int sectionIndex = (blockY - FFDModernWorldgenData.MIN_Y) >> 4;
                    ExtendedBlockStorage section = sections[sectionIndex];
                    if (section == null) {
                        section = new ExtendedBlockStorage(FFDModernWorldgenData.MIN_Y + (sectionIndex << 4), skylight);
                        sections[sectionIndex] = section;
                    }
                    section.set(localX, blockY & 15, localZ, state);
                }
            }
        }
        return new ModernProtoChunk(noise, sections, surfaces, fluids.toIntArray());
    }

    public int[] surfaceHeights() {
        return surfaceHeights.clone();
    }

    ExtendedBlockStorage[] sections() {
        if (committed) throw new IllegalStateException("Modern prototype chunk was already committed");
        return sections;
    }

    ModernTerrainBuffer terrainBuffer(ModernGenerationInput input, boolean skylight) {
        return new ModernTerrainBuffer(sections(), input, skylight, blockEntities);
    }

    public void rememberBlockEntities(Chunk chunk, int yOffset) {
        blockEntities.remember(chunk, yOffset);
    }

    void completeTerrain(FFDVerticalBiomeData biomes, java.util.List<Integer> updates) {
        if (committed || verticalBiomes != null) throw new IllegalStateException("Modern terrain was already completed");
        verticalBiomes = java.util.Objects.requireNonNull(biomes);
        fluidUpdates = new int[updates.size()];
        for (int index = 0; index < fluidUpdates.length; index++) fluidUpdates[index] = updates.get(index);
    }

    public boolean hasTerrain() {
        return verticalBiomes != null;
    }

    public void decorateStructureTerrain(Chunk chunk,
            xy177.farmersfuturedelight.common.worldgen.WorldGenVerticalCaveBiomes.Access access) {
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

    public int[] fluidUpdates() {
        return fluidUpdates.clone();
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
    }

    public void commitDeepCaves(Chunk chunk) {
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
    }

    public static boolean isFluid(IBlockState state) {
        net.minecraft.block.material.Material material = state.getMaterial();
        return material == net.minecraft.block.material.Material.WATER || material == net.minecraft.block.material.Material.LAVA;
    }
}
