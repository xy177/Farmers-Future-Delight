package xy177.farmersfuturedelight.common.world.modern;

import net.minecraft.block.state.IBlockState;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import javax.annotation.Nullable;

@FunctionalInterface
public interface ModernTerrainStage {
    static boolean enabled() {
        return ModernTerrainWork.ENABLED;
    }

    static void register(ModernTerrainStage stage) {
        ModernTerrainWork.register(stage);
    }

    @Nullable
    Task prepare(World world, ModernGenerationInput input);

    @FunctionalInterface
    interface Task {
        @Nullable
        Commit generate(Terrain terrain);
    }

    @FunctionalInterface
    interface Commit {
        void apply(Chunk chunk);
    }

    interface Terrain {
        int chunkX();
        int chunkZ();
        boolean deepCaves();
        ExtendedBlockStorage[] sections();
        int minY();
        int maxYExclusive();
        IBlockState stateAt(int localX, int y, int localZ);
        void setState(int localX, int y, int localZ, IBlockState state);
        Biome biomeAt(int blockX, int blockZ);
    }
}
