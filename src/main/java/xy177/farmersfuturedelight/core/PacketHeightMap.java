package xy177.farmersfuturedelight.core;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BitArray;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.BlockStateContainer;
import net.minecraft.world.chunk.BlockStatePaletteHashMap;
import net.minecraft.world.chunk.BlockStatePaletteLinear;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IBlockStatePalette;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import javax.annotation.Nullable;
import java.util.Arrays;

/** Per-packet scan. Nothing here survives the current Chunk.read or touches the light arrays. */
final class PacketHeightMap {
    private PacketHeightMap() {
    }

    /** Caller has already reset the heights to minY and verified transparent standard air. */
    static boolean scan(Chunk chunk, World world, int minY, int topExclusive, IBlockState air, int[] heights) {
        if (topExclusive <= minY) return true;
        int bottom = minY >> 4;
        int top = (topExclusive - 1) >> 4;
        ExtendedBlockStorage[] sections = new ExtendedBlockStorage[top - bottom + 1];
        int[] starts = new int[16];
        int count = 0;
        // Walk physical Y, not the backing array: FFD, Depths and Cave Biomes use different slots.
        for (int sy = top; sy >= bottom; --sy) {
            ExtendedBlockStorage section = FFDHeightHooks.getStorageForSectionY(chunk, sy);
            if (section == Chunk.NULL_BLOCK_STORAGE) continue;
            if (section.getClass() != ExtendedBlockStorage.class || section.getYLocation() != sy << 4) {
                return false; // No opacity callbacks or height writes until the entire layout is known.
            }
            if (count == 0) {
                int limit = Math.min(16, topExclusive - (sy << 4));
                if (!findStarts(section, air, limit, starts)) continue;
            }
            sections[count++] = section;
        }
        if (count == 0) return true;

        // Preserve the original column and callback order. A state may query this world, its
        // neighbours, or even a previously completed height in this same chunk.
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; ++x) {
            int worldX = (chunk.x << 4) + x;
            for (int z = 0; z < 16; ++z) {
                int worldZ = (chunk.z << 4) + z;
                int start = starts[z];
                columns:
                for (int i = 0; i < count; ++i) {
                    ExtendedBlockStorage section = sections[i];
                    int base = section.getYLocation();
                    for (int y = start - 1; y >= 0; --y) {
                        IBlockState state = section.get(x, y, z);
                        if (state != air && state.getLightOpacity(world, cursor.setPos(worldX, base + y, worldZ)) != 0) {
                            heights[z << 4 | x] = base + y + 1;
                            break columns;
                        }
                    }
                    start = 16;
                }
            }
        }
        return true;
    }

    /**
     * Skip only rows proved to be standard air. A zero reference count alone is insufficient:
     * lighting mods can materialise empty sections and other mods can write the palette directly.
     * Each group covers whole words (one row for 4/8 bits, two for 6, four for 5/7).
     */
    private static boolean findStarts(ExtendedBlockStorage section, IBlockState air, int limit, int[] starts) {
        long[] words = airZeroWords(section.getData(), air);
        if (words == null) {
            Arrays.fill(starts, limit);
            return true;
        }
        int bits = words.length >>> 6;
        int rows = bits % 4 == 0 ? 1 : bits % 2 == 0 ? 2 : 4;
        int wordsPerGroup = rows * bits >>> 2;
        boolean present = false;
        for (int z = 0; z < 16; z += rows) {
            int y = limit;
            int first = ((limit - 1) * 16 + z) * bits >>> 2;
            search:
            while (y > 0) {
                for (int i = 0; i < wordsPerGroup; ++i) {
                    if (words[first + i] != 0) break search;
                }
                --y;
                first -= bits << 2;
            }
            Arrays.fill(starts, z, z + rows, y);
            present |= y != 0;
        }
        return present;
    }

    @Nullable
    private static long[] airZeroWords(BlockStateContainer data, IBlockState air) {
        if (data.getClass() != BlockStateContainer.class) return null;
        try {
            IBlockStatePalette palette = data.palette;
            if (palette == null || (palette.getClass() != BlockStatePaletteLinear.class
                    && palette.getClass() != BlockStatePaletteHashMap.class)
                    || palette.getBlockState(0) != air) return null;
            BitArray storage = data.storage;
            if (storage == null || storage.getClass() != BitArray.class || storage.size() != 4096) return null;
            long[] words = storage.getBackingLongArray();
            int bits = words.length >>> 6;
            return bits >= 4 && bits <= 8 && words.length == (bits << 6) ? words : null;
        } catch (NoSuchFieldError | IllegalAccessError unavailable) {
            return null;
        }
    }
}
