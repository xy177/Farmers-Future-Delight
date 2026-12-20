package xy177.farmersfuturedelight.common.world.biome;

import java.util.Objects;
import java.util.Random;
import java.util.function.Consumer;
import javax.annotation.Nullable;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;

import xy177.farmersfuturedelight.api.biome.VerticalBiomeDefinition;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeGenerationContext;
import xy177.farmersfuturedelight.common.world.FFDGeneratedBlockEntities;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.world.modern.DecorationTerrainSnapshots;
import xy177.farmersfuturedelight.common.worldgen.WorldGenVerticalCaveBiomes;

public final class FFDVerticalBiomeGeneration implements VerticalBiomeGenerationContext {
    private final WorldGenVerticalCaveBiomes generator;
    private final long worldSeed;
    private final int chunkX;
    private final int chunkZ;
    private final FFDVerticalBiomeData biomes;
    private final WorldGenVerticalCaveBiomes.Access access;
    private final VerticalBiomeDefinition biome;
    private final VerticalBiomeDefinition.Stage stage;
    private final DecorationTerrainSnapshots.Reader decorationTerrain;
    private final long featureSeed;
    private final Random random;

    private FFDVerticalBiomeGeneration(WorldGenVerticalCaveBiomes generator, long worldSeed,
                                      int chunkX, int chunkZ, FFDVerticalBiomeData biomes,
                                      WorldGenVerticalCaveBiomes.Access access,
                                      VerticalBiomeDefinition biome, VerticalBiomeDefinition.Stage stage,
                                      @Nullable DecorationTerrainSnapshots.Reader decorationTerrain) {
        this.generator = generator;
        this.worldSeed = worldSeed;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.biomes = biomes;
        this.access = access;
        this.biome = biome;
        this.stage = stage;
        this.decorationTerrain = decorationTerrain;
        long salt = 1125899906842597L;
        String name = biome.getRegistryName().toString();
        for (int index = 0; index < name.length(); index++) {
            salt = salt * 31L + name.charAt(index);
        }
        featureSeed = worldSeed ^ salt ^ stage.ordinal() * 0x9E3779B97F4A7C15L;
        random = featureRandom(chunkX, chunkZ);
    }

    public Random featureRandom(int sourceChunkX, int sourceChunkZ) {
        return new Random(featureSeed ^ sourceChunkX * 341873128712L ^ sourceChunkZ * 132897987541L);
    }

    public static void generate(WorldGenVerticalCaveBiomes generator, long worldSeed,
                                int chunkX, int chunkZ, FFDVerticalBiomeData biomes,
                                WorldGenVerticalCaveBiomes.Access access,
                                VerticalBiomeDefinition.Stage stage) {
        generate(generator, worldSeed, chunkX, chunkZ, biomes, access, stage, null);
    }

    public static void generate(WorldGenVerticalCaveBiomes generator, long worldSeed,
                                int chunkX, int chunkZ, FFDVerticalBiomeData biomes,
                                WorldGenVerticalCaveBiomes.Access access,
                                VerticalBiomeDefinition.Stage stage,
                                @Nullable DecorationTerrainSnapshots.Reader decorationTerrain) {
        for (FFDVerticalBiome entry : FFDVerticalBiome.featureEntries()) {
            VerticalBiomeDefinition definition = entry.definition();
            Consumer<VerticalBiomeGenerationContext> feature = definition == null ? null
                    : definition.getFeature(stage);
            if (feature != null) {
                feature.accept(new FFDVerticalBiomeGeneration(generator, worldSeed,
                        chunkX, chunkZ, biomes, access, definition, stage, decorationTerrain));
            }
        }
    }

    public void generateLushVegetation() {
        generator.generateLushVegetation(chunkX, chunkZ, biomes, access);
    }

    public void generateDeepDarkSculk() {
        generator.generateDeepDarkSculk(chunkX, chunkZ, access, this::featureRandom);
    }

    @Override
    public long getWorldSeed() { return worldSeed; }

    @Override
    public boolean isMapFeaturesEnabled() { return access.isMapFeaturesEnabled(); }

    @Override
    public int getChunkX() { return chunkX; }

    @Override
    public int getChunkZ() { return chunkZ; }

    @Override
    public int getMinY() { return FFDModernWorldgenData.MIN_Y; }

    @Override
    public int getMaxYExclusive() {
        return stage == VerticalBiomeDefinition.Stage.PRE_CARVER_SURFACE
                ? access.biomeWriteMaxYExclusive() : FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT;
    }

    @Override
    public VerticalBiomeDefinition getBiome() { return biome; }

    @Override
    public VerticalBiomeDefinition.Stage getStage() { return stage; }

    @Override
    public Random getRandom() { return random; }

    @Override
    public boolean isTerrainPreview() {
        return decorationTerrain != null && decorationTerrain.isPreview();
    }

    @Override
    public IBlockState getBlockState(int x, int y, int z) {
        return validY(y) ? access.getState(x, y, z) : Blocks.AIR.getDefaultState();
    }

    @Override
    public IBlockState getDecorationBlockState(int x, int y, int z, VerticalBiomeDefinition.Stage beforeStage) {
        if (isTargetChunk(x, z)) {
            Objects.requireNonNull(beforeStage, "beforeStage");
            return getBlockState(x, y, z);
        }
        return getDecorationSnapshotBlockState(x, y, z, beforeStage);
    }

    @Override
    public IBlockState getDecorationSnapshotBlockState(int x, int y, int z, VerticalBiomeDefinition.Stage beforeStage) {
        Objects.requireNonNull(beforeStage, "beforeStage");
        if (stage == VerticalBiomeDefinition.Stage.PRE_CARVER_SURFACE) return getBlockState(x, y, z);
        if (!validY(y)) return Blocks.AIR.getDefaultState();
        IBlockState state = decorationTerrain == null ? null : decorationTerrain.get(x, y, z, beforeStage);
        return state == null ? access.getPlanningState(x, y, z) : state;
    }

    @Override
    public boolean setBlockState(int x, int y, int z, IBlockState state) {
        return setBlockState(x, y, z, state, true);
    }

    @Override
    public boolean setBlockState(int x, int y, int z, IBlockState state, boolean scheduleFluidUpdate) {
        Objects.requireNonNull(state, "state");
        if (!validY(y) || !isTargetChunk(x, z)) {
            return false;
        }
        access.setState(x, y, z, state);
        if (scheduleFluidUpdate) {
            Material material = state.getMaterial();
            if (material == Material.WATER || material == Material.LAVA) {
                access.markFluidUpdate(x, y, z);
            }
        }
        return true;
    }

    @Override
    public boolean setBlockEntityData(int x, int y, int z, NBTTagCompound data) {
        if (data == null || isTerrainPreview() || y < getMinY() || y >= access.biomeWriteMaxYExclusive()
                || !isTargetChunk(x, z)) return false;
        FFDGeneratedBlockEntities.Pending pending = access.pendingBlockEntities();
        return pending != null && pending.stage(x, y, z, access.getState(x, y, z), data);
    }

    @Override
    public boolean setBiome(int x, int y, int z, ResourceLocation biomeId) {
        if (stage != VerticalBiomeDefinition.Stage.LOCAL_MODIFICATIONS
                || y < getMinY() || y >= access.biomeWriteMaxYExclusive() || !isTargetChunk(x, z)) {
            return false;
        }
        FFDVerticalBiome target = FFDVerticalBiome.byRegistryName(biomeId);
        if (target == FFDVerticalBiome.NONE) return false;
        biomes.set(FFDVerticalBiomeData.cellIndex(x, y, z), target);
        return true;
    }

    @Override
    public boolean isTargetChunk(int x, int z) {
        return access.isTargetChunk(x, z);
    }

    @Override
    public VerticalBiomeDefinition getBiome(int x, int y, int z) {
        return validY(y) ? access.getBiome(x, y, z).definition() : null;
    }

    @Override
    public void markFluidUpdate(int x, int y, int z) {
        if (validY(y) && isTargetChunk(x, z)) {
            access.markFluidUpdate(x, y, z, true);
        }
    }

    @Override
    public int getOceanFloorY(int x, int z) {
        return access.getOceanFloorY(x, z);
    }

    public boolean validY(int y) {
        return y >= getMinY() && y < getMaxYExclusive();
    }
}
