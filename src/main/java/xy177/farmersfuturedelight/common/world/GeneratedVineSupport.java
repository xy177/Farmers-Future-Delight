package xy177.farmersfuturedelight.common.world;

import net.minecraft.block.BlockVine;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.common.world.modern.ModernSectionContents;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.worldgen.MapGenLushCaves;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import java.util.Arrays;

final class GeneratedVineSupport {
    private static final int MIN_Y = FFDModernWorldgenData.MIN_Y;
    private static final int SECTION_COUNT = FFDModernWorldgenData.HEIGHT >> 4;
    private static final EnumFacing[] HORIZONTAL = EnumFacing.Plane.HORIZONTAL.facings();

    private GeneratedVineSupport() {
    }

    static void validate(World world, int chunkX, int chunkZ, StateReader reader) {
        int startX = (chunkX << 4) + 8;
        int startZ = (chunkZ << 4) + 8;
        if (!world.isAreaLoaded(new BlockPos(startX - 1, MIN_Y, startZ - 1),
            new BlockPos(startX + 16, MIN_Y, startZ + 16))) return;

        Chunk[] checked = new Chunk[4];
        int[] sections = new int[4];
        for (int x = startX; x < startX + 16; x++) {
            for (int z = startZ; z < startZ + 16; z++) {
                Chunk chunk = world.getChunkFromChunkCoords(x >> 4, z >> 4);
                int slot = ((x - startX) >> 3) * 2 + ((z - startZ) >> 3);
                for (int logical = SECTION_COUNT - 1; logical >= 0; logical--) {
                    if (checked[slot] != chunk) {
                        sections[slot] = candidateSections(chunk);
                        checked[slot] = chunk;
                    }
                    if ((sections[slot] & (1 << logical)) == 0) continue;
                    int baseY = MIN_Y + (logical << 4);
                    for (int y = baseY + 15; y >= baseY; y--) {
                        IBlockState state = reader.get(chunk, x & 15, y, z & 15);
                        if (state.getBlock() != Blocks.VINE) continue;
                        BlockPos pos = new BlockPos(x, y, z);
                        if (!FFDVerticalBiomeManager.isBiome(world, pos, FFDVerticalBiome.LUSH_CAVES)) continue;
                        IBlockState valid = supportedState(world, pos, state);
                        if (valid != state) {
                            world.setBlockState(pos, valid, 2);
                            Arrays.fill(checked, null);
                        }
                    }
                }
            }
        }
    }

    static int candidateSections(Chunk chunk) {
        int mask = 0;
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        for (int logical = 0; logical < SECTION_COUNT; logical++) {
            int index = FFDHeightHooks.storageIndex(MIN_Y + (logical << 4), chunk.getWorld());
            if (index >= 0 && index < storage.length
                && ModernSectionContents.mayContain(storage[index], state -> state.getBlock() == Blocks.VINE)) {
                mask |= 1 << logical;
            }
        }
        return mask;
    }

    static IBlockState supportedState(World world, BlockPos pos, IBlockState state) {
        IBlockState valid = state;
        IBlockState above = world.getBlockState(pos.up());
        for (EnumFacing face : HORIZONTAL) {
            if (state.getValue(BlockVine.getPropertyFor(face))
                && !MapGenLushCaves.isClassicVineSupport(world, pos.offset(face), face.getOpposite())
                && !(above.getBlock() == Blocks.VINE && above.getValue(BlockVine.getPropertyFor(face)))) {
                valid = valid.withProperty(BlockVine.getPropertyFor(face), false);
            }
        }
        return BlockVine.getNumGrownFaces(valid) == 0 ? Blocks.AIR.getDefaultState() : valid;
    }

    interface StateReader {
        IBlockState get(Chunk chunk, int localX, int y, int localZ);
    }
}
