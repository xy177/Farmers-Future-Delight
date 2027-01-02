package xy177.farmersfuturedelight.common.world;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import org.apache.logging.log4j.LogManager;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.block.BlockGlowLichen;
import xy177.farmersfuturedelight.common.world.biome.FFDChunkBiomes;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeProvider;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeResolver;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeData;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeSampler;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeZoomer;
import xy177.farmersfuturedelight.common.world.modern.FFDChunkLoadProgress;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationInput;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationScheduler;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationSettings;
import xy177.farmersfuturedelight.common.world.modern.ModernNoiseChunk;
import xy177.farmersfuturedelight.common.world.modern.ModernNoiseContext;
import xy177.farmersfuturedelight.common.world.modern.ModernProtoChunk;
import xy177.farmersfuturedelight.common.world.modern.StructureDecorationStage;
import xy177.farmersfuturedelight.common.world.terrain.FFDBiomeTerrainBridge;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernAquifer;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernSurfaceRules;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.worldgen.FFDLushCaveBlockProvider;
import xy177.farmersfuturedelight.common.worldgen.FFDModernStoneProvider;
import xy177.farmersfuturedelight.common.worldgen.FFDModernStructures;
import xy177.farmersfuturedelight.common.worldgen.FFDStructureBeard;
import xy177.farmersfuturedelight.common.worldgen.FFDStructureHooks;
import xy177.farmersfuturedelight.common.worldgen.FFDTerrainFeatures;
import xy177.farmersfuturedelight.common.worldgen.GlowLichenSupport;
import xy177.farmersfuturedelight.common.worldgen.MapGenFFDAncientCity;
import xy177.farmersfuturedelight.common.worldgen.WorldGenAmethystGeodes;
import xy177.farmersfuturedelight.common.worldgen.WorldGenModernBamboo;
import xy177.farmersfuturedelight.common.worldgen.WorldGenModernCarvers;
import xy177.farmersfuturedelight.common.worldgen.WorldGenModernFossils;
import xy177.farmersfuturedelight.common.worldgen.WorldGenModernIcebergs;
import xy177.farmersfuturedelight.common.worldgen.WorldGenModernMountainBiomes;
import xy177.farmersfuturedelight.common.worldgen.WorldGenModernOreVeins;
import xy177.farmersfuturedelight.common.worldgen.WorldGenModernOres;
import xy177.farmersfuturedelight.common.worldgen.WorldGenUnderwaterMagma;
import xy177.farmersfuturedelight.common.worldgen.WorldGenVerticalCaveBiomes;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashSet;
import java.util.Set;
import java.util.function.LongFunction;

public final class ChunkGeneratorModern extends ChunkGeneratorOverworld
        implements FFDWorldgenTerrain, ModernGenerationBridge.Source {
    private static final IBlockState STONE = Blocks.STONE.getDefaultState();
    private static final IBlockState WATER = Blocks.WATER.getDefaultState();

    private final World world;
    private final WorldGenAmethystGeodes amethystGeodes;
    private final WorldGenModernOreVeins modernOreVeins;
    private final WorldGenModernFossils modernFossils;
    private final WorldGenModernOres modernOres;
    private final WorldGenUnderwaterMagma underwaterMagma;
    private final WorldGenVerticalCaveBiomes caveBiomes;
    private final WorldGenModernCarvers modernCarvers;
    private final WorldGenModernIcebergs modernIcebergs;
    private final WorldGenModernMountainBiomes mountainBiomes;
    private final FFDModernStoneProvider modernStones;
    private final FFDLushCaveBlockProvider lushBlocks;
    private final FFDModernWorldgenData worldgenData;
    private final FFDBiomeTerrainBridge terrainBridge;
    private final FFDModernSurfaceRules surfaceRules;
    private final FFDVerticalBiomeSampler verticalBiomeSampler;
    private final long biomeZoomSeed;
    private final Long2ObjectOpenHashMap<IntArrayList> pendingFluidUpdates = new Long2ObjectOpenHashMap<>();
    private final Long2IntLinkedOpenHashMap preliminaryHeights = new Long2IntLinkedOpenHashMap(256);
    private final FFDStructureBeard.Previews structurePreviews = new FFDStructureBeard.Previews();
    private Biome[] biomes;
    private long structureTerrainChunks;


    private final ModernNoiseContext noiseContext;
    private final ModernGenerationScheduler scheduler;
    private final Long2ObjectLinkedOpenHashMap<TerrainSample> terrainSamples = new Long2ObjectLinkedOpenHashMap<>(128);

    public ChunkGeneratorModern(World world, long seed, boolean mapFeaturesEnabled, String generatorOptions, ModernGenerationSettings settings) {
        super(world, seed, mapFeaturesEnabled, generatorOptions);
        this.world = world;
        preliminaryHeights.defaultReturnValue(Integer.MIN_VALUE);
        this.amethystGeodes = new WorldGenAmethystGeodes(seed);
        this.modernStones = new FFDModernStoneProvider();
        this.lushBlocks = FFDLushCaveBlockProvider.get();
        this.modernOres = new WorldGenModernOres(seed, modernStones);
        this.underwaterMagma = new WorldGenUnderwaterMagma(seed);
        this.modernCarvers = new WorldGenModernCarvers(seed);
        this.mountainBiomes = new WorldGenModernMountainBiomes(seed);
        FFDModernBiomeProvider biomeProvider = world.getBiomeProvider() instanceof FFDModernBiomeProvider
                ? (FFDModernBiomeProvider) world.getBiomeProvider() : null;
        this.worldgenData = biomeProvider != null
                ? biomeProvider.worldgenData() : new FFDModernWorldgenData(seed);
        this.caveBiomes = new WorldGenVerticalCaveBiomes(seed, modernStones, worldgenData);
        FFDModernBiomeResolver resolver = biomeProvider != null
                ? biomeProvider.resolver() : new FFDModernBiomeResolver(worldgenData, seed, true);
        this.terrainBridge = new FFDBiomeTerrainBridge(resolver);
        this.modernIcebergs = new WorldGenModernIcebergs(seed, resolver);
        this.modernOreVeins = new WorldGenModernOreVeins(worldgenData, modernStones);
        this.modernFossils = new WorldGenModernFossils(seed, modernStones);
        this.verticalBiomeSampler = new FFDVerticalBiomeSampler(worldgenData);
        this.biomeZoomSeed = FFDVerticalBiomeZoomer.obfuscateSeed(seed);
        this.surfaceRules = new FFDModernSurfaceRules(world, worldgenData,
                verticalBiomeSampler, modernStones);
        noiseContext = new ModernNoiseContext(seed, modernStones);
        scheduler = new ModernGenerationScheduler(seed, world.provider.hasSkyLight(), modernStones, settings,
                this::generationInput);
        scheduler.enableStructureDecoration(world);
        if (worldgenData.worldSeed() == seed) scheduler.enableStructurePreviews(structurePreviews);
        LogManager.getLogger("FFD Modern Worldgen").info(
                "Using {} with workers={}, lookahead={}, capacity={}",
                ModernGenerationSettings.ENGINE, settings.workers, settings.lookahead, settings.capacity);
        FFDStructureHooks.installModernGenerators(this, world, this);
        world.setSeaLevel(FFDModernWorldgenData.SEA_LEVEL);
    }

    @Override
    public ModernGenerationScheduler generationScheduler() {
        return scheduler;
    }

    public FFDTerrainFeatures.Frozen captureTerrainFeatures(WorldServer owner) {
        if (world != owner) throw new IllegalArgumentException("Generator belongs to a different world");
        return FFDTerrainFeatures.capture(owner, modernIcebergs, mountainBiomes, modernFossils);
    }

    public int estimateModernSurfaceHeight(int blockX, int blockZ) {
        return worldgenData.preliminarySurfaceLevel(blockX, blockZ);
    }

    public ModernGenerationInput generationInput(int chunkX, int chunkZ) {
        return ModernGenerationInput.capture(chunkX, chunkZ, WorldGenModernOres.originRadius(),
                world.getBiomeProvider(), world.getWorldInfo().isMapFeaturesEnabled());
    }

    public int structureSurfaceHeight(int blockX, int blockZ) {
        return structureSurfaceHeight(blockX, blockZ, FFDStructureBeard.EMPTY);
    }

    public int structureSurfaceHeight(int blockX, int blockZ, FFDStructureBeard beard) {
        return structureHeight(blockX, blockZ, beard, false);
    }

    @Override
    public int structureFloorHeight(int blockX, int blockZ) {
        return structureHeight(blockX, blockZ, FFDStructureBeard.EMPTY, true);
    }

    @Override
    public IBlockState[] structureBaseColumn(int blockX, int blockZ) {
        TerrainSample sample = terrainSample(blockX >> 4, blockZ >> 4);
        ModernNoiseChunk.Column column = sample.densitySampler.column(blockX & 15, blockZ & 15);
        IBlockState[] states = new IBlockState[FFDModernWorldgenData.HEIGHT];
        for (int offset = 0; offset < states.length; offset++) {
            int height = FFDModernWorldgenData.MIN_Y + offset;
            states[offset] = sample.baseStateForDensity(blockX, height, blockZ, column.sample(height), surfaceRules);
        }
        return states;
    }

    public int structureHeight(int blockX, int blockZ, FFDStructureBeard beard, boolean solid) {
        TerrainSample sample = terrainSample(blockX >> 4, blockZ >> 4);
        ModernNoiseChunk.Column column = sample.densitySampler.column(blockX & 15, blockZ & 15);
        for (int height = FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT - 1;
             height >= FFDModernWorldgenData.MIN_Y; height--) {
            Material material = sample.baseStateForDensity(blockX, height, blockZ,
                    column.sample(height) + beard.sample(blockX, height, blockZ), surfaceRules)
                    .getMaterial();
            if (solid ? material.blocksMovement() : material != Material.AIR) return height + 1;
        }
        return FFDModernWorldgenData.MIN_Y;
    }

    @Override
    public Chunk generateChunk(int chunkX, int chunkZ) {
        long profileChunkStart = FFDWorldgenProfiler.ENABLED ? System.nanoTime() : 0L;
        long profileStageStart = profileChunkStart;
        long[] profileStages = FFDWorldgenProfiler.ENABLED ? new long[12] : null;
        ModernProtoChunk prepared = scheduler.take(chunkX, chunkZ);
        scheduler.prefetch(chunkX, chunkZ);
        Chunk chunk = new Chunk(world, chunkX, chunkZ);
        TerrainSample terrainSample = remember(prepared.noise);
        ModernNoiseChunk densitySampler = prepared.noise;
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;
        FFDChunkLoadProgress progress = scheduler.loadingProgress();
        FFDStructureBeard structureBeard = FFDModernStructures.prepareTerrain(world, this, chunkX, chunkZ,
            progress, structurePreviews, prepared.structureTerrain());
        if (!structureBeard.isEmpty()) structureTerrainChunks++;
        else prepared = scheduler.restoreUnmodifiedTerrain(prepared);
        boolean reuseTerrain = prepared.matchesStructureTerrain(structureBeard) && prepared.matchesStructureInputs(world);
        if (FFDWorldgenProfiler.ENABLED) {
            profileStages[0] = System.nanoTime() - profileStageStart;
            profileStageStart = System.nanoTime();
        }
        if (reuseTerrain) scheduler.finishStructureDecoration(prepared, chunk);
        IntArrayList fluidUpdates = reuseTerrain ? prepared.fluidUpdates() : new IntArrayList();
        if (reuseTerrain && prepared.hasTerrain()) {
            prepared.commitTo(chunk);
            prepared.rememberBlockEntities(chunk, 0);
            if (structureBeard.isEmpty()) terrainSample.rememberSurfaceHeights(prepared.surfaceHeights());
            biomes = world.getBiomeProvider().getBiomes(biomes, startX, startZ, 16, 16);
            return finishChunk(chunk, chunkX, chunkZ, prepared.verticalBiomes(), fluidUpdates,
                    profileChunkStart, profileStages);
        }
        // A completed prototype already contains fluids and surfaces. Only the synchronous
        // path or a structure's actual column query needs a second aquifer on this thread.
        FFDModernAquifer aquifer = terrainSample.aquifer();
        GenerationRegion generationRegion = new GenerationRegion();
        int[] oceanFloorY;
        if (reuseTerrain) {
            prepared.commitTo(chunk);
            oceanFloorY = prepared.surfaceHeights().clone();
            if (structureBeard.isEmpty()) terrainSample.rememberSurfaceHeights(oceanFloorY);
        } else {
            oceanFloorY = new int[256];
            Arrays.fill(oceanFloorY, FFDModernWorldgenData.MIN_Y - 1);
            WorldGenModernOreVeins.Sampler oreVeins = modernOreVeins.sampler(startX, startZ);
            ModernNoiseChunk.Column column = densitySampler.column(0, 0);
            for (int localX = 0; localX < 16; localX++) {
                for (int localZ = 0; localZ < 16; localZ++) {
                    column.moveTo(localX, localZ);
                    for (int blockY = FFDModernWorldgenData.MIN_Y;
                         blockY < FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT; blockY++) {
                        int blockX = startX + localX;
                        int blockZ = startZ + localZ;
                        IBlockState state = aquifer.computeSubstance(blockX, blockY, blockZ,
                                column.sample(blockY) + structureBeard.sample(blockX, blockY, blockZ));
                        if (state == null) state = oreVeins.stateAt(blockX, blockY, blockZ);
                        if (state == null) state = blockY < 0 ? surfaceRules.stoneStateAt(blockX, blockY, blockZ) : STONE;
                        if (state.getMaterial().isSolid()) oceanFloorY[localZ * 16 + localX] = blockY;
                        if (aquifer.shouldScheduleFluidUpdate() && isFluid(state)) {
                            fluidUpdates.add(FFDHeightHooks.packLocalBlockChange(localX, blockY, localZ));
                        }
                        if (!isAir(state)) setDirect(chunk, localX, blockY, localZ, state);
                    }
                }
            }
        }
        biomes = world.getBiomeProvider().getBiomes(biomes, startX, startZ, 16, 16);
        if (FFDWorldgenProfiler.ENABLED) {
            profileStages[1] = System.nanoTime() - profileStageStart;
            profileStageStart = System.nanoTime();
        }
        FFDVerticalBiomeData verticalBiomes = verticalBiomeSampler.sampleChunkForGeneration(chunkX, chunkZ);
        int progressIndex = progress == null ? -1 : progress.index(chunkX, chunkZ);
        if (progressIndex >= 0) progress.advance(progressIndex, FFDChunkLoadProgress.BIOMES);
        if (FFDWorldgenProfiler.ENABLED) {
            profileStages[2] = System.nanoTime() - profileStageStart;
            profileStageStart = System.nanoTime();
        }
        surfaceRules.apply(chunk, biomes, verticalBiomes, terrainBridge, startX, startZ);
        Set<Integer> generatedGlowLichen = new HashSet<>();
        NeighborAwareCaveAccess caveAccess = caveBiomeAccess(chunk, chunkX, chunkZ,
                verticalBiomes, fluidUpdates, oceanFloorY, generationRegion,
                generatedGlowLichen);
        caveAccess.setPostCarverNeighbors(false);
        caveBiomes.generatePreCarverSurface(chunkX, chunkZ, verticalBiomes, caveAccess, null);
        caveAccess.setPostCarverNeighbors(true);
        if (FFDWorldgenProfiler.ENABLED) {
            profileStages[3] = System.nanoTime() - profileStageStart;
            profileStageStart = System.nanoTime();
        }
        BitSet carvedPositions = modernCarvers.generate(chunkX, chunkZ,
                new WorldGenModernCarvers.Access() {
            @Override
            public IBlockState getState(int localX, int blockY, int localZ) {
                return chunk.getBlockState(new BlockPos(startX + localX, blockY, startZ + localZ));
            }

            @Override
            public void setState(int localX, int blockY, int localZ, IBlockState state) {
                setDirect(chunk, localX, blockY, localZ, state);
            }

            @Override
            public IBlockState carveState(int localX, int blockY, int localZ) {
                return aquifer.computeSubstance(startX + localX, blockY, startZ + localZ, 0.0D);
            }

            @Override
            public boolean shouldScheduleFluidUpdate() {
                return aquifer.shouldScheduleFluidUpdate();
            }

            @Override
            public void scheduleFluidUpdate(int localX, int blockY, int localZ) {
                fluidUpdates.add(FFDHeightHooks.packLocalBlockChange(localX, blockY, localZ));
            }

            @Override
            public int surfaceY(int localX, int localZ) {
                return structureBeard.isEmpty() ? terrainSample.surfaceY(localX, localZ, surfaceRules)
                        : oceanFloorY[localZ * 16 + localX];
            }
        });
        if (FFDWorldgenProfiler.ENABLED) {
            profileStages[4] = System.nanoTime() - profileStageStart;
            profileStageStart = System.nanoTime();
        }
        if (progressIndex >= 0) progress.advance(progressIndex, FFDChunkLoadProgress.TERRAIN);
        recomputeOceanFloor(chunk, oceanFloorY);
        clearLegacyBedrockLayer(chunk, densitySampler, aquifer, structureBeard, startX, startZ, fluidUpdates);
        applyPostCarverCaveSurfaces(carvedPositions, caveAccess,
                chunkX, chunkZ, generationRegion);
        if (FFDWorldgenProfiler.ENABLED) {
            profileStages[5] = System.nanoTime() - profileStageStart;
            profileStageStart = System.nanoTime();
        }
        caveBiomes.generateSulfurWaterFeatures(chunkX, chunkZ, caveAccess);
        generateAmethystGeodes(chunk, chunkX, chunkZ, fluidUpdates, generationRegion);
        if (FFDWorldgenProfiler.ENABLED) {
            profileStages[6] = System.nanoTime() - profileStageStart;
            profileStageStart = System.nanoTime();
        }
        StructureDecorationStage.Selection decoration = prepared.getDecorationSelection();
        int maxDecorationY = caveAccess.biomeWriteMaxYExclusive();
        if (decoration != null) decoration.beforeLocalModifications(caveAccess, maxDecorationY);
        caveBiomes.generateLocalModifications(chunkX, chunkZ, verticalBiomes, caveAccess);
        if (FFDWorldgenProfiler.ENABLED) {
            profileStages[7] = System.nanoTime() - profileStageStart;
            profileStageStart = System.nanoTime();
        }
        generateModernOres(chunk, chunkX, chunkZ, generationRegion, caveAccess);
        if (FFDWorldgenProfiler.ENABLED) {
            profileStages[8] = System.nanoTime() - profileStageStart;
            profileStageStart = System.nanoTime();
        }
        generateUnderwaterMagma(chunk, chunkX, chunkZ, generationRegion, caveAccess);
        if (FFDWorldgenProfiler.ENABLED) {
            profileStages[9] = System.nanoTime() - profileStageStart;
            profileStageStart = System.nanoTime();
        }
        caveBiomes.generateUndergroundDecoration(chunkX, chunkZ, verticalBiomes, caveAccess,
                decoration == null ? null : decoration.beforeUnderground(caveAccess, maxDecorationY));
        prepared.decorateStructureTerrain(chunk, caveAccess);
        if (FFDWorldgenProfiler.ENABLED) {
            profileStages[10] = System.nanoTime() - profileStageStart;
            profileStageStart = System.nanoTime();
        }
        caveAccess.setPostCarverNeighbors(false);
        verticalBiomes.setTrialCaveVinesPending(structureBeard.hasTrialChamber());
        caveBiomes.generateVegetation(chunkX, chunkZ, verticalBiomes, caveAccess,
                decoration == null ? null : decoration.beforeVegetation(chunk, caveAccess, maxDecorationY));
        caveAccess.setPostCarverNeighbors(true);
        validateGeneratedGlowLichen(caveAccess, generatedGlowLichen, chunkX, chunkZ);
        if (progressIndex >= 0) progress.advance(progressIndex, FFDChunkLoadProgress.FEATURES);
        if (FFDWorldgenProfiler.ENABLED) {
            profileStages[11] = System.nanoTime() - profileStageStart;
            System.nanoTime();
        }
        prepared.finishFallbackStages(chunk, caveAccess.pendingBlockEntities());
        caveAccess.pendingBlockEntities().remember(chunk, 0);
        return finishChunk(chunk, chunkX, chunkZ, verticalBiomes, fluidUpdates, profileChunkStart, profileStages);
    }

    public Chunk finishChunk(Chunk chunk, int chunkX, int chunkZ,
                              FFDVerticalBiomeData verticalBiomes, IntArrayList fluidUpdates,
                              long profileChunkStart, long[] profileStages) {
        long finalizeStart = FFDWorldgenProfiler.ENABLED ? System.nanoTime() : 0L;
        FFDVerticalBiomeManager.put(world, chunkX, chunkZ, verticalBiomes);
        rememberFluidUpdates(chunkX, chunkZ, fluidUpdates);
        FFDGeneratedFluidTicks.rememberOverworld(chunk, fluidUpdates);

        FFDChunkBiomes.setIds(chunk, index -> Biome.getIdForBiome(biomes[index]));
        long profileStructureStart = FFDWorldgenProfiler.ENABLED ? System.nanoTime() : 0L;
        super.recreateStructures(chunk, chunkX, chunkZ);
        long profileStructureNanos = FFDWorldgenProfiler.ENABLED
                ? System.nanoTime() - profileStructureStart : 0L;
        long profileSkylightStart = FFDWorldgenProfiler.ENABLED ? System.nanoTime() : 0L;
        chunk.generateSkylightMap();
        if (FFDWorldgenProfiler.ENABLED) {
            long profileSkylightNanos = System.nanoTime() - profileSkylightStart;
            profileStages[11] += System.nanoTime() - finalizeStart;
            FFDWorldgenProfiler.record(System.nanoTime() - profileChunkStart, profileStages,
                    profileStructureNanos, profileSkylightNanos);
        }
        return chunk;
    }

    public void generateModernOres(Chunk chunk, int chunkX, int chunkZ,
                                    GenerationRegion generationRegion,
                                    WorldGenVerticalCaveBiomes.Access caveAccess) {
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;
        modernOres.generateChunk(chunkX, chunkZ, new WorldGenModernOres.Access() {
            private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

            @Override
            public WorldGenVerticalCaveBiomes.Access caveBiomes() {
                return caveAccess;
            }

            @Override
            public IBlockState getState(int blockX, int blockY, int blockZ) {
                if (blockY < FFDModernWorldgenData.MIN_Y
                        || blockY >= FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT) {
                    return Blocks.AIR.getDefaultState();
                }
                if (blockX >> 4 == chunkX && blockZ >> 4 == chunkZ) {
                    return chunk.getBlockState(cursor.setPos(blockX, blockY, blockZ));
                }
                int sampleChunkX = blockX >> 4;
                int sampleChunkZ = blockZ >> 4;
                TerrainSample sample = generationRegion.sample(sampleChunkX, sampleChunkZ);
                return sample.baseStateAt(blockX - (sampleChunkX << 4), blockY,
                        blockZ - (sampleChunkZ << 4), blockX, blockZ, surfaceRules);
            }

            @Override
            public void setState(int blockX, int blockY, int blockZ, IBlockState state) {
                setDirect(chunk, blockX & 15, blockY, blockZ & 15, state);
            }

            @Override
            public Biome getBiome(int blockX, int blockZ) {
                if (blockX >= startX && blockX < startX + 16 && blockZ >= startZ && blockZ < startZ + 16) {
                    return biomes[(blockZ - startZ) * 16 + blockX - startX];
                }
                return world.getBiomeProvider().getBiome(new BlockPos(blockX, 0, blockZ));
            }

            @Override
            public int targetMinX() {
                return startX;
            }

            @Override
            public int targetMaxX() {
                return startX + 15;
            }

            @Override
            public int targetMinZ() {
                return startZ;
            }

            @Override
            public int targetMaxZ() {
                return startZ + 15;
            }
        });
    }

    public void generateUnderwaterMagma(Chunk chunk, int chunkX, int chunkZ,
                                         GenerationRegion generationRegion) {
        generateUnderwaterMagma(chunk, chunkX, chunkZ, generationRegion, null);
    }

    public void generateUnderwaterMagma(Chunk chunk, int chunkX, int chunkZ,
                                        GenerationRegion generationRegion, WorldGenVerticalCaveBiomes.Access biomes) {
        underwaterMagma.generateChunk(chunkX, chunkZ, new WorldGenUnderwaterMagma.Access() {
            private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

            @Override
            public IBlockState getState(int blockX, int blockY, int blockZ) {
                if (blockY < FFDModernWorldgenData.MIN_Y
                        || blockY >= FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT) {
                    return Blocks.AIR.getDefaultState();
                }
                if (blockX >> 4 == chunkX && blockZ >> 4 == chunkZ) {
                    return chunk.getBlockState(cursor.setPos(blockX, blockY, blockZ));
                }
                int sampleChunkX = blockX >> 4;
                int sampleChunkZ = blockZ >> 4;
                TerrainSample sample = generationRegion.sample(sampleChunkX, sampleChunkZ);
                return sample.baseStateAt(blockX - (sampleChunkX << 4), blockY,
                        blockZ - (sampleChunkZ << 4), blockX, blockZ, surfaceRules);
            }

            @Override
            public void setState(int blockX, int blockY, int blockZ, IBlockState state) {
                setDirect(chunk, blockX & 15, blockY, blockZ & 15, state);
            }

            @Override
            public int surfaceY(int blockX, int blockZ) {
                int sampleChunkX = blockX >> 4;
                int sampleChunkZ = blockZ >> 4;
                TerrainSample sample = generationRegion.sample(sampleChunkX, sampleChunkZ);
                return sample.surfaceY(blockX - (sampleChunkX << 4),
                        blockZ - (sampleChunkZ << 4), surfaceRules);
            }

            @Override
            public boolean isBelowSurface(int blockX, int blockY, int blockZ) {
                int sampleChunkX = blockX >> 4;
                int sampleChunkZ = blockZ >> 4;
                TerrainSample sample = generationRegion.sample(sampleChunkX, sampleChunkZ);
                return sample.isBelowSurface(blockX & 15, blockY, blockZ & 15, surfaceRules);
            }

            @Override
            public BlockFaceShape getFaceShape(int blockX, int blockY, int blockZ, EnumFacing face) {
                BlockPos pos = new BlockPos(blockX, blockY, blockZ);
                return getState(blockX, blockY, blockZ).getBlockFaceShape(world, pos, face);
            }
        }, biomes);
    }

    public void generateAmethystGeodes(Chunk chunk, int chunkX, int chunkZ,
                                        IntArrayList fluidUpdates,
                                        GenerationRegion generationRegion) {
        amethystGeodes.generateChunk(chunkX, chunkZ, new WorldGenAmethystGeodes.CoordinateAccess() {
            private final BlockPos.MutableBlockPos readPos = new BlockPos.MutableBlockPos();

            @Override
            public IBlockState getState(int x, int blockY, int z) {
                if (blockY < FFDModernWorldgenData.MIN_Y
                        || blockY >= FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT) {
                    return Blocks.AIR.getDefaultState();
                }
                if (isTargetChunk(x, blockY, z)) {
                    return chunk.getBlockState(readPos.setPos(x, blockY, z));
                }
                int sampleChunkX = x >> 4;
                int sampleChunkZ = z >> 4;
                TerrainSample sample = generationRegion.sample(sampleChunkX, sampleChunkZ);
                return sample.baseStateAt(x - (sampleChunkX << 4), blockY,
                    z - (sampleChunkZ << 4), x, z, surfaceRules);
            }

            @Override
            public boolean isTargetChunk(int x, int blockY, int z) {
                return x >> 4 == chunkX && z >> 4 == chunkZ;
            }

            @Override
            public void setState(int x, int blockY, int z, IBlockState state) {
                setDirect(chunk, x & 15, blockY, z & 15, state);
            }

            @Override
            public void markFluidUpdate(int x, int blockY, int z) {
                fluidUpdates.add(FFDHeightHooks.packLocalBlockChange(
                    x & 15, blockY, z & 15));
            }
        });
    }

    public NeighborAwareCaveAccess caveBiomeAccess(Chunk chunk, int chunkX, int chunkZ,
                                                    FFDVerticalBiomeData verticalBiomes,
                                                    IntArrayList fluidUpdates,
                                                    int[] oceanFloorY,
                                                    GenerationRegion generationRegion,
                                                    Set<Integer> generatedGlowLichen) {
        Long2ObjectOpenHashMap<IBlockState> decorationOverlay = new Long2ObjectOpenHashMap<>();
        Long2ObjectOpenHashMap<IBlockState> neighborStateCache = new Long2ObjectOpenHashMap<>();
        Long2ObjectOpenHashMap<FFDVerticalBiomeData> verticalBiomeCache = new Long2ObjectOpenHashMap<>();
        verticalBiomeCache.put(chunkKey(chunkX, chunkZ), verticalBiomes);
        LongFunction<FFDVerticalBiomeData> biomesAt = key -> {
            FFDVerticalBiomeData data = verticalBiomeCache.get(key);
            if (data == null) {
                data = verticalBiomeSampler.sampleChunk((int) key, (int) (key >> 32));
                verticalBiomeCache.put(key, data);
            }
            return data;
        };
        FFDVerticalBiomeZoomer.Source verticalBiomeSource = (quartX, quartY, quartZ) -> {
            int sampleChunkX = Math.floorDiv(quartX, FFDVerticalBiomeData.CELLS_X);
            int sampleChunkZ = Math.floorDiv(quartZ, FFDVerticalBiomeData.CELLS_Z);
            FFDVerticalBiomeData data = biomesAt.apply(chunkKey(sampleChunkX, sampleChunkZ));
            return data.getClampedNoiseBiome(quartX, quartY, quartZ);
        };
        boolean mapFeaturesEnabled = world.getWorldInfo().isMapFeaturesEnabled();
        FFDGeneratedBlockEntities.Pending blockEntities = new FFDGeneratedBlockEntities.Pending();
        return new NeighborAwareCaveAccess() {
            @Override
            public FFDGeneratedBlockEntities.Pending pendingBlockEntities() { return blockEntities; }

            @Override
            public boolean isMapFeaturesEnabled() { return mapFeaturesEnabled; }

            private boolean postCarverNeighbors = true;
            private int lastSampleChunkX = Integer.MIN_VALUE;
            private int lastSampleChunkZ = Integer.MIN_VALUE;
            private TerrainSample lastSample;

            @Override
            public void setPostCarverNeighbors(boolean enabled) {
                postCarverNeighbors = enabled;
            }

            @Override
            public IBlockState getState(int blockX, int blockY, int blockZ) {
                if (blockY < FFDModernWorldgenData.MIN_Y
                        || blockY >= FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT) {
                    return Blocks.AIR.getDefaultState();
                }
                IBlockState overlayState = decorationOverlay.get(blockKey(blockX, blockY, blockZ));
                if (overlayState != null) {
                    return overlayState;
                }
                if (isTargetChunk(blockX, blockZ)) {
                    return getDirect(chunk, blockX & 15, blockY, blockZ & 15);
                }
                int sampleChunkX = blockX >> 4;
                int sampleChunkZ = blockZ >> 4;
                TerrainSample sample = sampleAt(sampleChunkX, sampleChunkZ);
                int localX = blockX - (sampleChunkX << 4);
                int localZ = blockZ - (sampleChunkZ << 4);
                if (postCarverNeighbors) {
                    return sample.postCarverStateAt(localX, blockY, localZ, blockX, blockZ, surfaceRules);
                }
                long key = blockKey(blockX, blockY, blockZ);
                IBlockState cachedState = neighborStateCache.get(key);
                if (cachedState != null) {
                    return cachedState;
                }
                IBlockState state = sample.baseStateAt(localX, blockY, localZ, blockX, blockZ, surfaceRules);
                neighborStateCache.put(key, state);
                return state;
            }

            @Override
            public IBlockState getPlanningState(int blockX, int blockY, int blockZ) {
                if (blockY < FFDModernWorldgenData.MIN_Y
                        || blockY >= FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT) {
                    return Blocks.AIR.getDefaultState();
                }
                int sampleChunkX = blockX >> 4;
                int sampleChunkZ = blockZ >> 4;
                TerrainSample sample = sampleAt(sampleChunkX, sampleChunkZ);
                return sample.postCarverStateAt(blockX - (sampleChunkX << 4), blockY,
                        blockZ - (sampleChunkZ << 4), blockX, blockZ, surfaceRules);
            }

            @Override
            public BlockFaceShape getFaceShape(int blockX, int blockY, int blockZ,
                                               EnumFacing face) {
                BlockPos pos = new BlockPos(blockX, blockY, blockZ);
                return getState(blockX, blockY, blockZ).getBlockFaceShape(world, pos, face);
            }

            @Override
            public boolean isTargetChunk(int blockX, int blockZ) {
                return blockX >> 4 == chunkX && blockZ >> 4 == chunkZ;
            }

            @Override
            public FFDVerticalBiome getBiome(int blockX, int blockY, int blockZ) {
                return FFDVerticalBiomeZoomer.getBiome(
                        biomeZoomSeed, blockX, blockY, blockZ, verticalBiomeSource);
            }

            @Override
            public boolean containsPlanningBiome(int sourceChunkX, int sourceChunkZ, FFDVerticalBiome biome) {
                return biomesAt.apply(chunkKey(sourceChunkX, sourceChunkZ)).contains(biome);
            }

            @Override
            public void setState(int blockX, int blockY, int blockZ, IBlockState state) {
                if (blockY < FFDModernWorldgenData.MIN_Y
                        || blockY >= FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT) {
                    return;
                }
                if (isTargetChunk(blockX, blockZ)) {
                    int packed = FFDHeightHooks.packLocalBlockChange(blockX & 15, blockY, blockZ & 15);
                    if (BlockGlowLichen.isGlowLichen(state)) {
                        generatedGlowLichen.add(packed);
                    } else if (!generatedGlowLichen.isEmpty()) {
                        generatedGlowLichen.remove(packed);
                    }
                    blockEntities.blockChanged(blockX, blockY, blockZ, state);
                    setDirect(chunk, blockX & 15, blockY, blockZ & 15, state);
                } else {
                    decorationOverlay.put(blockKey(blockX, blockY, blockZ), state);
                }
            }

            @Override
            public void markFluidUpdate(int blockX, int blockY, int blockZ) {
                markFluidUpdate(blockX, blockY, blockZ, false);
            }

            @Override
            public void markFluidUpdate(int blockX, int blockY, int blockZ, boolean explicit) {
                if (isTargetChunk(blockX, blockZ)) {
                    int packed = FFDHeightHooks.packLocalBlockChange(blockX, blockY, blockZ);
                    fluidUpdates.add(explicit ? packed | FFDGeneratedFluidTicks.EXPLICIT : packed);
                }
            }

            @Override
            public int getOceanFloorY(int blockX, int blockZ) {
                if (isTargetChunk(blockX, blockZ)) {
                    return oceanFloorY[(blockZ & 15) * 16 + (blockX & 15)];
                }
                long key = chunkKey(blockX, blockZ);
                int height = preliminaryHeights.getAndMoveToLast(key);
                if (height == Integer.MIN_VALUE && !preliminaryHeights.containsKey(key)) {
                    height = worldgenData.preliminarySurfaceLevel(blockX, blockZ);
                    preliminaryHeights.putAndMoveToLast(key, height);
                    if (preliminaryHeights.size() > 32768) preliminaryHeights.removeFirstInt();
                }
                return height;
            }

            @Override
            public int getPlanningOceanFloorY(int blockX, int blockZ) {
                int sampleChunkX = blockX >> 4;
                int sampleChunkZ = blockZ >> 4;
                TerrainSample sample = sampleAt(sampleChunkX, sampleChunkZ);
                return sample.surfaceY(blockX - (sampleChunkX << 4), blockZ - (sampleChunkZ << 4),
                        surfaceRules);
            }

            public TerrainSample sampleAt(int sampleChunkX, int sampleChunkZ) {
                if (lastSample == null || sampleChunkX != lastSampleChunkX
                        || sampleChunkZ != lastSampleChunkZ) {
                    lastSampleChunkX = sampleChunkX;
                    lastSampleChunkZ = sampleChunkZ;
                    lastSample = generationRegion.sample(sampleChunkX, sampleChunkZ);
                }
                return lastSample;
            }
        };
    }

    private interface NeighborAwareCaveAccess extends WorldGenVerticalCaveBiomes.Access {
        void setPostCarverNeighbors(boolean enabled);
    }

    public void applyPostCarverCaveSurfaces(BitSet carvedPositions,
                                             WorldGenVerticalCaveBiomes.Access access,
                                             int chunkX, int chunkZ,
                                             GenerationRegion generationRegion) {
        boolean profile = FFDWorldgenProfiler.ENABLED;
        long buildStart = profile ? System.nanoTime() : 0L;
        BitSet candidates = new BitSet(16 * 16 * FFDModernWorldgenData.HEIGHT);
        BitSet floors = new BitSet(16 * 16 * FFDModernWorldgenData.HEIGHT);
        BitSet ceilings = new BitSet(16 * 16 * FFDModernWorldgenData.HEIGHT);
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;

        for (int carvedIndex = carvedPositions.nextSetBit(0); carvedIndex >= 0;
             carvedIndex = carvedPositions.nextSetBit(carvedIndex + 1)) {
            int localX = WorldGenModernCarvers.localXAt(carvedIndex);
            int localZ = WorldGenModernCarvers.localZAt(carvedIndex);
            int blockY = WorldGenModernCarvers.blockYAt(carvedIndex);
            if (localX > 0 && !carvedPositions.get(carvedIndex - 1)) {
                candidates.set(carvedIndex - 1);
            }
            if (localX < 15 && !carvedPositions.get(carvedIndex + 1)) {
                candidates.set(carvedIndex + 1);
            }
            if (localZ > 0 && !carvedPositions.get(carvedIndex - 16)) {
                candidates.set(carvedIndex - 16);
            }
            if (localZ < 15 && !carvedPositions.get(carvedIndex + 16)) {
                candidates.set(carvedIndex + 16);
            }
            if (blockY > FFDModernWorldgenData.MIN_Y
                    && !carvedPositions.get(carvedIndex - 256)) {
                int floor = carvedIndex - 256;
                candidates.set(floor);
                floors.set(floor);
            }
            if (blockY < FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT - 1
                    && !carvedPositions.get(carvedIndex + 256)) {
                int ceiling = carvedIndex + 256;
                candidates.set(ceiling);
                ceilings.set(ceiling);
            }
        }
        addCrossChunkCarverWalls(candidates, generationRegion,
                chunkX - 1, chunkZ, 15, true, 0, startX - 1, startZ);
        addCrossChunkCarverWalls(candidates, generationRegion,
                chunkX + 1, chunkZ, 0, true, 15, startX + 16, startZ);
        addCrossChunkCarverWalls(candidates, generationRegion,
                chunkX, chunkZ - 1, 15, false, 0, startX, startZ - 1);
        addCrossChunkCarverWalls(candidates, generationRegion,
                chunkX, chunkZ + 1, 0, false, 15, startX, startZ + 16);
        long buildNanos = profile ? System.nanoTime() - buildStart : 0L;

        IBlockState tuff = caveTuffState();
        IBlockState dripstone = modernStones.dripstoneBlock();
        long stateNanos = 0L;
        long patchNanos = 0L;
        long biomeNanos = 0L;
        long fallbackNanos = 0L;
        int candidateCount = 0;
        int baseCount = 0;
        int biomeQueries = 0;
        int fallbackQueries = 0;
        int writes = 0;
        for (int index = candidates.nextSetBit(0); index >= 0;
             index = candidates.nextSetBit(index + 1)) {
            boolean sampleTiming = profile && (candidateCount++ & 15) == 0;
            int localX = index & 15;
            int localZ = index >> 4 & 15;
            int blockY = (index >> 8) + FFDModernWorldgenData.MIN_Y;
            int blockX = startX + localX;
            int blockZ = startZ + localZ;
            long operationStart = sampleTiming ? System.nanoTime() : 0L;
            IBlockState current = access.getState(blockX, blockY, blockZ);
            if (!isCaveSurfaceBase(current, blockX, blockY, blockZ)) {
                if (sampleTiming) {
                    stateNanos += System.nanoTime() - operationStart;
                }
                continue;
            }
            if (sampleTiming) {
                stateNanos += System.nanoTime() - operationStart;
            }
            baseCount++;

            boolean floor = floors.get(index);
            boolean ceiling = ceilings.get(index);
            operationStart = sampleTiming ? System.nanoTime() : 0L;
            double patch = worldgenData.samplePatchNoise(blockX, blockY, blockZ);
            if (sampleTiming) {
                patchNanos += System.nanoTime() - operationStart;
            }
            IBlockState replacement = null;
            boolean biomeReplacementPossible = floor ? patch > -0.12D
                    : ceiling ? patch > -0.08D : patch > 0.30D;
            if (biomeReplacementPossible) {
                biomeQueries++;
                operationStart = sampleTiming ? System.nanoTime() : 0L;
                FFDVerticalBiome biome = access.getBiome(blockX, blockY, blockZ);
                if (sampleTiming) {
                    biomeNanos += System.nanoTime() - operationStart;
                }
                if (biome == FFDVerticalBiome.LUSH_CAVES) {
                    if (floor && patch > -0.12D && lushBlocks.hasMoss()) {
                        replacement = lushBlocks.mossBlock();
                    } else if ((ceiling || !floor) && patch > 0.34D
                            && lushBlocks.hasRootedDirt()) {
                        replacement = lushBlocks.rootedDirt();
                    }
                } else if (biome == FFDVerticalBiome.DRIPSTONE_CAVES && dripstone != null) {
                    double threshold = floor || ceiling ? -0.08D : 0.30D;
                    if (patch > threshold) {
                        replacement = dripstone;
                    }
                }
            }
            if (replacement == null && blockY < 32 && tuff != null && patch > 0.30D) {
                replacement = tuff;
            }
            if (replacement == null && floor) {
                fallbackQueries++;
                operationStart = sampleTiming ? System.nanoTime() : 0L;
                double gravel = worldgenData.sampleGravelLayerNoise(blockX, blockY, blockZ);
                if (gravel > 0.62D) {
                    replacement = Blocks.GRAVEL.getDefaultState();
                } else if (worldgenData.sampleSurfaceSecondaryNoise(blockX, blockY, blockZ) < -0.50D) {
                    replacement = Blocks.DIRT.getDefaultState();
                }
                if (sampleTiming) {
                    fallbackNanos += System.nanoTime() - operationStart;
                }
            }
            if (replacement != null && replacement.getBlock() != current.getBlock()) {
                access.setState(blockX, blockY, blockZ, replacement);
                writes++;
            }
        }
        if (profile) {
            FFDWorldgenProfiler.recordCaveSurface(buildNanos,
                    stateNanos * 16L, patchNanos * 16L, biomeNanos * 16L,
                    fallbackNanos * 16L, candidateCount, baseCount,
                    biomeQueries, fallbackQueries, writes);
        }
    }

    public void addCrossChunkCarverWalls(BitSet candidates, GenerationRegion generationRegion,
                                          int neighborChunkX, int neighborChunkZ,
                                          int neighborEdge, boolean xAxis, int targetEdge,
                                          int neighborStartX, int neighborStartZ) {
        TerrainSample sample = generationRegion.sample(neighborChunkX, neighborChunkZ);
        WorldGenModernCarvers.CarvingMask mask = sample.carvingMask();
        int[] entries = mask.edgeEntries(neighborEdge, xAxis);
        for (int entry : entries) {
            int edgeOffset = entry >> 9;
            int blockY = (entry & 0x1FF) - 63;
            int neighborLocalX = xAxis ? neighborEdge : edgeOffset;
            int neighborLocalZ = xAxis ? edgeOffset : neighborEdge;
            int worldX = xAxis ? neighborStartX : neighborStartX + edgeOffset;
            int worldZ = xAxis ? neighborStartZ + edgeOffset : neighborStartZ;
            IBlockState neighborState = sample.carvedStateAt(
                    neighborLocalX, blockY, neighborLocalZ, worldX, worldZ, surfaceRules);
            if (neighborState == null || !isCaveOpening(neighborState)) {
                continue;
            }
            int targetX = xAxis ? targetEdge : edgeOffset;
            int targetZ = xAxis ? edgeOffset : targetEdge;
            candidates.set(caveSurfaceIndex(targetX, blockY, targetZ));
        }
    }

    public boolean isCaveSurfaceBase(IBlockState state, int blockX, int blockY, int blockZ) {
        Block block = state.getBlock();
        return block == Blocks.STONE || modernStones.isDeepBase(state)
                || block == surfaceRules.stoneStateAt(blockX, blockY, blockZ).getBlock();
    }

    public static boolean isCaveOpening(IBlockState state) {
        return state.getMaterial() == Material.AIR
                || state.getMaterial() == Material.WATER
                || state.getMaterial() == Material.LAVA;
    }

    @Nullable
    public IBlockState caveTuffState() {
        return modernStones.tuff();
    }

    public static int caveSurfaceIndex(int localX, int blockY, int localZ) {
        return ((blockY - FFDModernWorldgenData.MIN_Y) * 16 + localZ) * 16 + localX;
    }

    public void validateGeneratedGlowLichen(WorldGenVerticalCaveBiomes.Access access,
                                             Set<Integer> generatedGlowLichen,
                                             int chunkX, int chunkZ) {
        IntArrayList positions = new IntArrayList(generatedGlowLichen);
        int[] packedPositions = positions.elements();
        for (int index = 0, count = positions.size(); index < count; index++) {
            int packed = packedPositions[index];
            int localX = packed >> 12 & 15;
            int localZ = packed >> 8 & 15;
            int blockY = FFDHeightHooks.unpackLocalBlockY(packed);
            int blockX = (chunkX << 4) + localX;
            int blockZ = (chunkZ << 4) + localZ;
            IBlockState state = access.getState(blockX, blockY, blockZ);
            if (!BlockGlowLichen.isGlowLichen(state)) {
                continue;
            }
            int oldMask = BlockGlowLichen.getFaceMask(state);
            int validMask = oldMask;
            for (EnumFacing face : EnumFacing.VALUES) {
                if ((validMask & BlockGlowLichen.faceBit(face)) == 0) {
                    continue;
                }
                int supportX = blockX + face.getDirectionVec().getX();
                int supportY = blockY + face.getDirectionVec().getY();
                int supportZ = blockZ + face.getDirectionVec().getZ();
                BlockPos supportPos = new BlockPos(supportX, supportY, supportZ);
                IBlockState support = access.getState(supportX, supportY, supportZ);
                EnumFacing supportFace = face.getOpposite();
                if (!support.isSideSolid(world, supportPos, supportFace)
                        && access.getFaceShape(supportX, supportY, supportZ,
                        supportFace) != BlockFaceShape.SOLID) {
                    validMask &= ~BlockGlowLichen.faceBit(face);
                }
            }
            if (validMask != oldMask) {
                boolean waterlogged = BlockGlowLichen.isWaterlogged(state);
                access.setState(blockX, blockY, blockZ, BlockGlowLichen.stateFor(validMask, waterlogged));
                if (waterlogged && validMask == 0) {
                    access.markFluidUpdate(blockX, blockY, blockZ);
                }
            }
        }
    }

    public void clearLegacyBedrockLayer(Chunk chunk, ModernNoiseChunk densitySampler, FFDModernAquifer aquifer,
                                         FFDStructureBeard structureBeard, int startX, int startZ,
                                         @Nullable IntArrayList fluidUpdates) {
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                for (int blockY = 0; blockY < 5; blockY++) {
                    BlockPos pos = new BlockPos(startX + localX, blockY, startZ + localZ);
                    if (chunk.getBlockState(pos).getBlock() != Blocks.BEDROCK) {
                        continue;
                    }
                    double density = densitySampler.sample(localX, blockY, localZ)
                            + structureBeard.sample(pos.getX(), blockY, pos.getZ());
                    IBlockState substance = aquifer.computeSubstance(pos.getX(), blockY, pos.getZ(), density);
                    IBlockState replacement = substance == null
                            ? surfaceRules.stoneStateAt(pos.getX(), blockY, pos.getZ()) : substance;
                    setDirect(chunk, localX, blockY, localZ, replacement);
                    if (fluidUpdates != null && aquifer.shouldScheduleFluidUpdate() && isFluid(replacement)) {
                        fluidUpdates.add(FFDHeightHooks.packLocalBlockChange(localX, blockY, localZ));
                    }
                }
            }
        }
    }

    public IntArrayList clearLegacyBedrockAfterPopulate(Chunk chunk, int chunkX, int chunkZ) {
        IntArrayList fluidUpdates = new IntArrayList();
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;
        if (!hasLegacyBedrock(chunk, startX, startZ)) {
            return fluidUpdates;
        }
        TerrainSample terrainSample = terrainSample(chunkX, chunkZ);
        ModernNoiseChunk densitySampler = terrainSample.densitySampler;
        FFDModernAquifer aquifer = terrainSample.aquifer();
        FFDStructureBeard structureBeard = FFDModernStructures.prepareTerrain(world, this, chunkX, chunkZ,
                scheduler.loadingProgress());
        clearLegacyBedrockLayer(chunk, densitySampler, aquifer, structureBeard, startX, startZ, fluidUpdates);
        chunk.markDirty();
        return fluidUpdates;
    }

    public void rememberFluidUpdates(int chunkX, int chunkZ, IntArrayList updates) {
        long key = chunkKey(chunkX, chunkZ);
        if (updates.isEmpty()) {
            pendingFluidUpdates.remove(key);
            return;
        }
        pendingFluidUpdates.put(key, updates);
    }

    public void scheduleFluidUpdates(Chunk chunk, int chunkX, int chunkZ) {
        IntArrayList updates = pendingFluidUpdates.remove(chunkKey(chunkX, chunkZ));
        if (updates != null) scheduleFluidUpdates(chunk, chunkX, chunkZ, updates);
    }

    public void scheduleFluidUpdates(Chunk chunk, int chunkX, int chunkZ, IntArrayList updates) {
        boolean changed = false;
        int[] packed = updates.elements();
        for (int index = 0, count = updates.size(); index < count; index++) {
            changed |= scheduleFluidUpdate(chunk, chunkX, chunkZ, packed[index]);
        }
        if (changed) chunk.markDirty();
    }

    public boolean scheduleFluidUpdate(Chunk chunk, int chunkX, int chunkZ, int packed) {
        int localX = packed >> 12 & 15;
        int localZ = packed >> 8 & 15;
        int blockY = FFDHeightHooks.unpackLocalBlockY(packed);
        BlockPos pos = new BlockPos((chunkX << 4) + localX, blockY, (chunkZ << 4) + localZ);
        IBlockState state = chunk.getBlockState(pos);
        Block block = state.getBlock();
        if (block == Blocks.WATER || block == Blocks.LAVA) {
            Block flowing = block == Blocks.WATER ? Blocks.FLOWING_WATER : Blocks.FLOWING_LAVA;
            setDirect(chunk, localX, blockY, localZ, flowing.getDefaultState().withProperty(
                    BlockLiquid.LEVEL, state.getValue(BlockLiquid.LEVEL)));
            world.scheduleUpdate(pos, flowing, flowing.tickRate(world));
            return true;
        } else if (block == Blocks.FLOWING_WATER || block == Blocks.FLOWING_LAVA) {
            world.scheduleUpdate(pos, block, block.tickRate(world));
        } else if (WaterloggedBlockApi.isWaterlogged(state)) {
            world.scheduleUpdate(pos, block, 5);
        }
        return false;
    }

    public static long chunkKey(int chunkX, int chunkZ) {
        return (chunkX & 0xFFFFFFFFL) | (long) chunkZ << 32;
    }

    public static long blockKey(int blockX, int blockY, int blockZ) {
        return ((long) blockX & 0x3FFFFFFL) << 38
                | ((long) blockZ & 0x3FFFFFFL) << 12
                | (long) blockY & 0xFFFL;
    }

    public static IBlockState getDirect(Chunk chunk, int localX, int blockY, int localZ) {
        int index = FFDHeightHooks.storageIndex(blockY, chunk.getWorld());
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        if (index < 0 || index >= storage.length) {
            return Blocks.AIR.getDefaultState();
        }
        ExtendedBlockStorage section = storage[index];
        return section == Chunk.NULL_BLOCK_STORAGE
                ? Blocks.AIR.getDefaultState() : section.get(localX, blockY & 15, localZ);
    }

    public static boolean hasLegacyBedrock(Chunk chunk, int startX, int startZ) {
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                for (int blockY = 0; blockY < 5; blockY++) {
                    if (chunk.getBlockState(new BlockPos(startX + localX, blockY, startZ + localZ)).getBlock()
                            == Blocks.BEDROCK) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static boolean isAir(IBlockState state) {
        return state == null || state.getBlock() == Blocks.AIR;
    }

    public static void recomputeOceanFloor(Chunk chunk, int[] oceanFloorY) {
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                int found = FFDModernWorldgenData.MIN_Y - 1;
                for (int blockY = FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT - 1;
                     blockY >= FFDModernWorldgenData.MIN_Y; blockY--) {
                    if (chunk.getBlockState(new BlockPos(localX, blockY, localZ))
                            .getMaterial().isSolid()) {
                        found = blockY;
                        break;
                    }
                }
                oceanFloorY[localZ * 16 + localX] = found;
            }
        }
    }

    public static boolean isFluid(IBlockState state) {
        return state != null && isFluid(state.getBlock());
    }

    public static boolean isFluid(Block block) {
        return block == Blocks.WATER || block == Blocks.FLOWING_WATER
                || block == Blocks.LAVA || block == Blocks.FLOWING_LAVA;
    }

    public static int densityIndex(int localX, int blockY, int localZ) {
        return ((localX * 16 + localZ) * FFDModernWorldgenData.HEIGHT)
                + blockY - FFDModernWorldgenData.MIN_Y;
    }

    public TerrainSample terrainSample(int chunkX, int chunkZ) {
        long key = chunkKey(chunkX, chunkZ);
        TerrainSample sample = terrainSamples.getAndMoveToLast(key);
        if (sample == null) sample = remember(noiseContext.sampleNeighbor(chunkX, chunkZ));
        return sample;
    }

    public TerrainSample remember(ModernNoiseChunk noise) {
        TerrainSample sample = new TerrainSample(worldgenData, noise, modernCarvers, noise.chunkX, noise.chunkZ);
        terrainSamples.putAndMoveToLast(chunkKey(noise.chunkX, noise.chunkZ), sample);
        if (terrainSamples.size() > 128) terrainSamples.removeFirst();
        return sample;
    }

    public Object2LongMap<String> generationStatistics() {
        Object2LongMap<String> result = scheduler.statistics();
        result.put("structureTerrainChunks", structureTerrainChunks);
        return result;
    }

    public void validateGeneratedVines(int chunkX, int chunkZ) {
        GeneratedVineSupport.validate(world, chunkX, chunkZ, ChunkGeneratorModern::getDirect);
    }

    private static final class TerrainSample {
        private final ModernNoiseChunk densitySampler;
        private final FFDModernWorldgenData data;
        private FFDModernAquifer aquifer;
        private final WorldGenModernCarvers modernCarvers;
        private final int chunkX;
        private final int chunkZ;
        private final int[] surfaceHeights = new int[16 * 16];
        private final int[] surfaceLowerBounds = new int[16 * 16];
        private final int[] surfaceUpperBounds = new int[16 * 16];
        private WorldGenModernCarvers.CarvingMask carvingMask;

        private TerrainSample(FFDModernWorldgenData data, ModernNoiseChunk noise,
                              WorldGenModernCarvers modernCarvers, int chunkX, int chunkZ) {
            densitySampler = noise;
            this.data = data;
            this.modernCarvers = modernCarvers;
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            Arrays.fill(surfaceHeights, Integer.MIN_VALUE);
            Arrays.fill(surfaceLowerBounds, FFDModernWorldgenData.MIN_Y - 1);
            Arrays.fill(surfaceUpperBounds, FFDModernWorldgenData.MIN_Y
                    + FFDModernWorldgenData.HEIGHT - 1);
        }

        private FFDModernAquifer aquifer() {
            if (aquifer == null) aquifer = new FFDModernAquifer(data, chunkX, chunkZ);
            return aquifer;
        }

        public IBlockState baseStateAt(int localX, int blockY, int localZ,
                                        int worldX, int worldZ,
                                        FFDModernSurfaceRules surfaceRules) {
            return baseStateForDensity(worldX, blockY, worldZ,
                    densitySampler.sample(localX, blockY, localZ), surfaceRules);
        }

        public IBlockState baseStateForDensity(int worldX, int blockY, int worldZ, double density,
                                               FFDModernSurfaceRules surfaceRules) {
            IBlockState substance = aquifer().computeSubstance(worldX, blockY, worldZ, density);
            return substance == null
                    ? surfaceRules.stoneStateAt(worldX, blockY, worldZ) : substance;
        }

        public IBlockState postCarverStateAt(int localX, int blockY, int localZ,
                                              int worldX, int worldZ,
                                              FFDModernSurfaceRules surfaceRules) {
            IBlockState carved = carvedStateAt(
                    localX, blockY, localZ, worldX, worldZ, surfaceRules);
            if (carved != null) {
                return carved;
            }
            return baseStateAt(localX, blockY, localZ, worldX, worldZ, surfaceRules);
        }

        @Nullable
        public IBlockState carvedStateAt(int localX, int blockY, int localZ,
                                          int worldX, int worldZ,
                                          FFDModernSurfaceRules surfaceRules) {
            if (!carvingMask().contains(localX, blockY, localZ)
                    || !hasSurfaceAtOrAbove(localX, blockY + 4, localZ, surfaceRules)) {
                return null;
            }
            return aquifer().computeSubstance(worldX, blockY, worldZ, 0.0D);
        }

        public int surfaceY(int localX, int localZ, FFDModernSurfaceRules surfaceRules) {
            int index = (localZ & 15) * 16 + (localX & 15);
            int cached = surfaceHeights[index];
            if (cached != Integer.MIN_VALUE) {
                return cached;
            }
            int worldX = (chunkX << 4) + (localX & 15);
            int worldZ = (chunkZ << 4) + (localZ & 15);
            int found = FFDModernWorldgenData.MIN_Y - 1;
            ModernNoiseChunk.Column column = densitySampler.column(localX & 15, localZ & 15);
            for (int blockY = FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT - 1;
                 blockY >= FFDModernWorldgenData.MIN_Y; blockY--) {
                if (baseStateForDensity(worldX, blockY, worldZ,
                        column.sample(blockY), surfaceRules).getMaterial().isSolid()) {
                    found = blockY;
                    break;
                }
            }
            surfaceHeights[index] = found;
            return found;
        }

        public boolean isBelowSurface(int localX, int blockY, int localZ,
                                       FFDModernSurfaceRules surfaceRules) {
            return hasSurfaceAtOrAbove(localX, blockY + 2, localZ, surfaceRules);
        }

        private boolean hasSurfaceAtOrAbove(int localX, int threshold, int localZ,
                                            FFDModernSurfaceRules surfaceRules) {
            int index = (localZ & 15) * 16 + (localX & 15);
            int cached = surfaceHeights[index];
            if (cached != Integer.MIN_VALUE) {
                return threshold <= cached;
            }
            if (threshold <= surfaceLowerBounds[index]) {
                return true;
            }
            if (threshold > surfaceUpperBounds[index]) {
                return false;
            }
            int worldX = (chunkX << 4) + (localX & 15);
            int worldZ = (chunkZ << 4) + (localZ & 15);
            ModernNoiseChunk.Column column = densitySampler.column(localX & 15, localZ & 15);
            for (int sampleY = threshold; sampleY <= surfaceUpperBounds[index]; sampleY++) {
                if (baseStateForDensity(worldX, sampleY, worldZ,
                        column.sample(sampleY), surfaceRules).getMaterial().isSolid()) {
                    surfaceLowerBounds[index] = sampleY;
                    if (sampleY == surfaceUpperBounds[index]) {
                        surfaceHeights[index] = sampleY;
                    }
                    return true;
                }
            }
            surfaceUpperBounds[index] = threshold - 1;
            if (surfaceUpperBounds[index] == surfaceLowerBounds[index]) {
                surfaceHeights[index] = surfaceLowerBounds[index];
            }
            return false;
        }

        public void rememberSurfaceHeights(int[] heights) {
            System.arraycopy(heights, 0, surfaceHeights, 0,
                    Math.min(heights.length, surfaceHeights.length));
        }

        public WorldGenModernCarvers.CarvingMask carvingMask() {
            if (carvingMask == null) {
                carvingMask = modernCarvers.maskForChunk(chunkX, chunkZ);
            }
            return carvingMask;
        }
    }

    public void setDirect(Chunk chunk, int localX, int blockY, int localZ, IBlockState state) {
        int index = FFDHeightHooks.storageIndex(blockY, world);
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        if (index < 0 || index >= storage.length) {
            return;
        }
        ExtendedBlockStorage section = storage[index];
        if (section == Chunk.NULL_BLOCK_STORAGE) {
            section = new ExtendedBlockStorage(blockY >> 4 << 4, world.provider.hasSkyLight());
            storage[index] = section;
        }
        section.set(localX, blockY & 15, localZ, state);
    }

    @Override
    public void populate(int blockX, int blockZ) {
        if (scheduler.externallyManaged()) return;
        modernIcebergs.generate(world, blockX, blockZ);
        try (FFDHeightHooks.WorldgenHeightScope ignored = FFDHeightHooks.enterLegacyWorldgenHeight()) {
            super.populate(blockX, blockZ);
        }
        WorldGenModernBamboo.generate(world, blockX, blockZ);
        mountainBiomes.generate(world, blockX, blockZ);
        modernFossils.generateChunk(world, blockX, blockZ);
        Chunk chunk = world.getChunkFromChunkCoords(blockX, blockZ);
        IntArrayList restoredFluidUpdates = clearLegacyBedrockAfterPopulate(chunk, blockX, blockZ);
        scheduleFluidUpdates(chunk, blockX, blockZ);
        scheduleFluidUpdates(chunk, blockX, blockZ, restoredFluidUpdates);
        FFDGeneratedFluidTicks.schedule(chunk, 0);
        validateGeneratedVines(blockX, blockZ);
        MapGenFFDAncientCity.populate(world, blockX, blockZ);
        GlowLichenSupport
                .validatePopulatedRegion(world, blockX, blockZ);
    }

    private final class GenerationRegion {
        private final Long2ObjectOpenHashMap<TerrainSample> local = new Long2ObjectOpenHashMap<>();

        public TerrainSample sample(int chunkX, int chunkZ) {
            long key = chunkKey(chunkX, chunkZ);
            TerrainSample sample = local.get(key);
            if (sample == null) {
                sample = terrainSample(chunkX, chunkZ);
                local.put(key, sample);
            }
            return sample;
        }
    }

    @Override
    public boolean generateStructures(@Nonnull Chunk chunk, int blockX, int blockZ) {
        return !scheduler.externallyManaged() && super.generateStructures(chunk, blockX, blockZ);
    }

    @Nullable
    @Override
    public BlockPos getNearestStructurePos(@Nonnull World world, @Nonnull String structureName, @Nonnull BlockPos position,
                                           boolean findUnexplored) {
        return super.getNearestStructurePos(world, structureName, position, findUnexplored);
    }

    @Override
    public void recreateStructures(@Nonnull Chunk chunk, int blockX, int blockZ) {
        if (!scheduler.externallyManaged()) super.recreateStructures(chunk, blockX, blockZ);
    }

    @Override
    public boolean isInsideStructure(@Nonnull World world, @Nonnull String structureName, @Nonnull BlockPos pos) {
        return super.isInsideStructure(world, structureName, pos);
    }

}
