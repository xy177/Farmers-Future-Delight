package xy177.farmersfuturedelight.api.biome;

import java.util.Random;

import javax.annotation.Nullable;

import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;

public interface VerticalBiomeGenerationContext {
    long getWorldSeed();

    default boolean isMapFeaturesEnabled() {
        return true;
    }

    int getChunkX();

    int getChunkZ();

    int getMinY();

    int getMaxYExclusive();

    VerticalBiomeDefinition getBiome();

    VerticalBiomeDefinition.Stage getStage();

    Random getRandom();

    default boolean isTerrainPreview() {
        return false;
    }

    IBlockState getBlockState(int x, int y, int z);

    default IBlockState getDecorationBlockState(int x, int y, int z, VerticalBiomeDefinition.Stage beforeStage) {
        return getBlockState(x, y, z);
    }

    default IBlockState getDecorationSnapshotBlockState(int x, int y, int z, VerticalBiomeDefinition.Stage beforeStage) {
        return getDecorationBlockState(x, y, z, beforeStage);
    }

    boolean setBlockState(int x, int y, int z, IBlockState state);

    default boolean setBlockState(int x, int y, int z, IBlockState state, boolean scheduleFluidUpdate) {
        return scheduleFluidUpdate && setBlockState(x, y, z, state);
    }

    default boolean setBlockEntityData(int x, int y, int z, NBTTagCompound data) {
        return false;
    }


    default boolean setBiome(int x, int y, int z, ResourceLocation biomeId) {
        return false;
    }

    boolean isTargetChunk(int x, int z);

    @Nullable
    VerticalBiomeDefinition getBiome(int x, int y, int z);

    default boolean isBiome(int x, int y, int z, ResourceLocation biomeId) {
        VerticalBiomeDefinition biome = getBiome(x, y, z);
        return biome != null && biome.getRegistryName().equals(biomeId);
    }

    void markFluidUpdate(int x, int y, int z);

    int getOceanFloorY(int x, int z);
}
