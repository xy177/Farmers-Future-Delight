package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BitArray;
import net.minecraft.world.chunk.BlockStateContainer;
import net.minecraft.world.chunk.BlockStatePaletteHashMap;
import net.minecraft.world.chunk.BlockStatePaletteLinear;
import net.minecraft.world.chunk.IBlockStatePalette;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import xy177.farmersfuturedelight.common.block.BlockGlowLichen;
import xy177.farmersfuturedelight.common.world.modern.ModernSectionContents;

import java.lang.reflect.Field;
import java.util.Arrays;

final class GlowLichenCandidates {
    private static final Field PALETTE = ModernSectionContents.paletteField();
    private static final Field STORAGE = storageField();
    private final boolean[] matches = new boolean[256];
    private final short[] positions = new short[32];
    private long[] snapshot;
    private int count;
    private int cursor;

    private static Field storageField() {
        try {
            return ReflectionHelper.findField(BlockStateContainer.class, new String[]{"storage", "field_186021_b"});
        } catch (RuntimeException unavailable) {
            return null;
        }
    }

    int next(ExtendedBlockStorage section, int from) {
        if (PALETTE == null || STORAGE == null || section.getClass() != ExtendedBlockStorage.class) return -1;
        BlockStateContainer data = section.getData();
        if (data.getClass() != BlockStateContainer.class) return -1;
        try {
            IBlockStatePalette palette = (IBlockStatePalette) PALETTE.get(data);
            if (palette.getClass() != BlockStatePaletteLinear.class
                    && palette.getClass() != BlockStatePaletteHashMap.class) return -1;
            BitArray storage = (BitArray) STORAGE.get(data);
            if (storage.getClass() != BitArray.class || storage.size() != 4096) return -1;
            long[] words = storage.getBackingLongArray();
            int bits = words.length >>> 6;
            if (bits < 4 || bits > 8 || words.length != bits << 6) return -1;

            boolean changed = false;
            int matchId = -1;
            int kinds = 0;
            for (int id = 0, limit = 1 << bits; id < limit; id++) {
                IBlockState state = palette.getBlockState(id);
                boolean match = state != null && BlockGlowLichen.isGlowLichen(state);
                changed |= matches[id] != match;
                matches[id] = match;
                if (match) {
                    matchId = id;
                    kinds++;
                }
            }
            if (kinds == 0) return 4096;
            if (from != 0) {
                if (changed || !Arrays.equals(snapshot, words)) return -1;
            } else {
                count = 0;
                cursor = 0;
                if (bits == 4 && kinds == 1) {
                    if (!collectNibbles(words, matchId)) return -1;
                } else {
                    for (int local = 0; local < 4096; local++) {
                        if (matches[storage.getAt(local)] && !add(local)) return -1;
                    }
                }
                if (count == 0) return 4096;
                Arrays.sort(positions, 0, count);
                if (snapshot == null || snapshot.length != words.length) snapshot = new long[words.length];
                System.arraycopy(words, 0, snapshot, 0, words.length);
            }
            return cursor < count ? positions[cursor++] : 4096;
        } catch (IllegalAccessException unavailable) {
            return -1;
        }
    }

    private boolean collectNibbles(long[] words, int id) {
        long repeated = 0x1111111111111111L * id;
        for (int i = 0; i < words.length; i++) {
            long diff = words[i] ^ repeated;
            long hits = ~(((diff & 0x7777777777777777L) + 0x7777777777777777L) | diff) & 0x8888888888888888L;
            while (hits != 0) {
                if (!add((i << 4) + (Long.numberOfTrailingZeros(hits) >>> 2))) return false;
                hits &= hits - 1;
            }
        }
        return true;
    }

    private boolean add(int local) {
        if (count == positions.length) return false;
        positions[count++] = (short) ((local & 15) << 8 | local & 240 | local >>> 8);
        return true;
    }
}
