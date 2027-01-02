package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BitArray;
import net.minecraft.world.chunk.BlockStateContainer;
import net.minecraft.world.chunk.BlockStatePaletteHashMap;
import net.minecraft.world.chunk.BlockStatePaletteLinear;
import net.minecraft.world.chunk.IBlockStatePalette;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import xy177.farmersfuturedelight.common.block.BlockGlowLichen;

import java.util.Arrays;

final class GlowLichenCandidates {
    private final boolean[] matches = new boolean[256];
    private final short[] positions = new short[32];
    private long[] snapshot;
    private int count;
    private int cursor;

    boolean hasPositions() {
        return count > 0;
    }

    int next(ExtendedBlockStorage section, int from) {
        if (from >= 4096) return 4096;
        if (from == 0) cursor = 0;
        boolean reuse = count > 0;
        int candidate = scan(section, reuse ? 1 : 0);
        if (reuse && candidate < 0) candidate = scan(section, 0);
        if (candidate < 0) count = 0;
        while (candidate >= 0 && candidate < from) {
            candidate = cursor < count ? positions[cursor++] : 4096;
        }
        return candidate;
    }

    private int scan(ExtendedBlockStorage section, int from) {
        if (section.getClass() != ExtendedBlockStorage.class) return -1;
        BlockStateContainer data = section.getData();
        if (data.getClass() != BlockStateContainer.class) return -1;
        IBlockStatePalette palette;
        BitArray storage;
        try {
            palette = data.palette;
            storage = data.storage;
        } catch (NoSuchFieldError unavailable) {
            return -1;
        }
        if (palette.getClass() != BlockStatePaletteLinear.class
                && palette.getClass() != BlockStatePaletteHashMap.class) return -1;
        if (storage.getClass() != BitArray.class || storage.size() != 4096) return -1;
        long[] words = storage.getBackingLongArray();
        int bits = words.length >>> 6;
        if (bits < 4 || bits > 8 || words.length != bits << 6) return -1;

        boolean changed = false;
        boolean any = false;
        for (int id = 0, limit = 1 << bits; id < limit; id++) {
            IBlockState state = palette.getBlockState(id);
            boolean match = state != null && BlockGlowLichen.isGlowLichen(state);
            changed |= matches[id] != match;
            matches[id] = match;
            any |= match;
        }
        if (!any) {
            count = 0;
            return 4096;
        }
        if (from != 0) {
            if (changed || !Arrays.equals(snapshot, words)) return -1;
        } else {
            cursor = 0;
            count = collect(storage, bits, matches, positions);
            if (count < 0) return -1;
            if (count == 0) return 4096;
            Arrays.sort(positions, 0, count);
            if (snapshot == null || snapshot.length != words.length) snapshot = new long[words.length];
            System.arraycopy(words, 0, snapshot, 0, words.length);
        }
        return cursor < count ? positions[cursor++] : 4096;
    }

    // BitArray packs IDs across word boundaries. Align a whole group of IDs before
    // comparing the lanes, including the final partial group for 5, 6 and 7 bits.
    static int collect(BitArray storage, int bits, boolean[] matches, short[] positions) {
        int count = 0;
        int lanes = 64 / bits;
        int step = lanes * bits;
        long ones = 0;
        for (int bit = 0; bit < step; bit += bits) ones |= 1L << bit;
        long high = ones << (bits - 1);
        long low = high - ones;
        int kinds = 0;
        long first = 0, second = 0, third = 0;
        for (int id = 0; id < 1 << bits; id++) {
            if (!matches[id]) continue;
            if (++kinds == 1) first = ones * id;
            else if (kinds == 2) second = ones * id;
            else if (kinds == 3) third = ones * id;
            else break;
        }
        if (kinds == 0) return 0;
        long[] words = storage.getBackingLongArray();
        int idMask = (1 << bits) - 1;
        for (int base = 0, bit = 0; base < 4096; base += lanes, bit += step) {
            int i = bit >>> 6;
            int shift = bit & 63;
            long group = words[i] >>> shift;
            if (shift + step > 64 && i + 1 < words.length) group |= words[i + 1] << (64 - shift);
            if (kinds > 3) {
                for (int local = base, end = Math.min(4096, base + lanes); local < end; local++, group >>>= bits) {
                    if (!matches[(int) group & idMask]) continue;
                    if (count == positions.length) return -1;
                    positions[count++] = position(local);
                }
                continue;
            }
            long hits = equalLanes(group ^ first, low, high);
            if (kinds > 1) hits |= equalLanes(group ^ second, low, high);
            if (kinds > 2) hits |= equalLanes(group ^ third, low, high);
            while (hits != 0) {
                int local = base + Long.numberOfTrailingZeros(hits) / bits;
                if (local >= 4096) break;
                if (count == positions.length) return -1;
                positions[count++] = position(local);
                hits &= hits - 1;
            }
        }
        return count;
    }

    private static long equalLanes(long diff, long low, long high) {
        return ~(((diff & low) + low) | diff) & high;
    }

    private static short position(int local) {
        return (short) ((local & 15) << 8 | local & 240 | local >>> 8);
    }
}
