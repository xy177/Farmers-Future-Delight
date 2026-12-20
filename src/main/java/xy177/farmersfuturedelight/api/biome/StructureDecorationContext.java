package xy177.farmersfuturedelight.api.biome;

import net.minecraft.block.state.IBlockState;
import net.minecraft.world.WorldServer;

public interface StructureDecorationContext {
    interface ChunkInfo {
        long getWorldSeed();

        int getDimension();

        boolean isMapFeaturesEnabled();

        int getChunkX();

        int getChunkZ();
    }

    ChunkInfo getChunk();

    default boolean isTerrainPreview() {
        return false;
    }

    WorldServer getWorld();

    int getMinY();

    int getMaxYExclusive();

    boolean isTargetChunk(int x, int z);

    boolean hasDecorationColumn(int x, int z);

    void retainColumn(int x, int z);

    IBlockState getBlockState(int x, int y, int z);

    int getOceanFloorY(int x, int z);

    boolean setBlockState(int x, int y, int z, IBlockState state);

    void markFluidUpdate(int x, int y, int z);
}
