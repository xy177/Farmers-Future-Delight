package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.Chunk;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDItems;

public final class WorldGenLegacyAmethystGeodes {
    private long seed;
    private WorldGenAmethystGeodes geodes;

    public void generate(World world, int chunkX, int chunkZ) {
        if (!isNaturalWorld(world.getWorldType()) || !FFDItems.isAmethystEnabled()) {
            return;
        }
        if (geodes == null || seed != world.getSeed()) {
            seed = world.getSeed();
            geodes = new WorldGenAmethystGeodes(seed);
        }
        Chunk chunk = world.getChunkFromChunkCoords(chunkX, chunkZ);
        geodes.generateChunk(chunkX, chunkZ, new WorldGenAmethystGeodes.CoordinateAccess() {
            private final BlockPos.MutableBlockPos readPos = new BlockPos.MutableBlockPos();

            private final int[] surfaceHeights = new int[256];

            @Override
            public IBlockState getState(int x, int y, int z) {
                if (!isTargetChunk(x, y, z)) {
                    return Blocks.STONE.getDefaultState();
                }
                int localX = x & 15;
                int localZ = z & 15;
                if (y < 16 || y >= 256) {
                    return Blocks.BEDROCK.getDefaultState();
                }
                int column = (localX << 4) | localZ;
                if (surfaceHeights[column] == 0) {
                    for (int surfaceY = 255; surfaceY > 0; surfaceY--) {
                        if (chunk.getBlockState(readPos.setPos(x, surfaceY, z))
                                .getMaterial().isSolid()) {
                            surfaceHeights[column] = surfaceY;
                            break;
                        }
                    }
                }
                if (y > surfaceHeights[column] - 5) {
                    return Blocks.BEDROCK.getDefaultState();
                }
                IBlockState state = chunk.getBlockState(readPos.setPos(x, y, z));
                return state.getMaterial().isSolid() ? state : Blocks.BEDROCK.getDefaultState();
            }

            @Override
            public boolean isTargetChunk(int x, int y, int z) {
                return x >> 4 == chunkX && z >> 4 == chunkZ;
            }

            @Override
            public void setState(int x, int y, int z, IBlockState state) {
                world.setBlockState(new BlockPos(x, y, z), state, 2 | 16);
            }

            @Override
            public void markFluidUpdate(int x, int y, int z) {
            }
        }, FFDConfig.amethystGeodeLegacyMinY, FFDConfig.amethystGeodeLegacyMaxY, false);
    }

    public static boolean isNaturalWorld(WorldType type) {
        return type == WorldType.DEFAULT || type == WorldType.DEFAULT_1_1
                || type == WorldType.LARGE_BIOMES || type == WorldType.AMPLIFIED
                || type == WorldType.CUSTOMIZED;
    }
}
