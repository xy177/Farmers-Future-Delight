package xy177.farmersfuturedelight.common.world.modern;

import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;

import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.concurrent.atomic.AtomicLongArray;

final class ModernHeightCache {
    static final int MISS = 0;
    private static final int CAPACITY = 65536;
    private static final int WAYS = 4;
    private static final int SETS = CAPACITY / WAYS;
    private static final long MASK = SETS - 1;
    private final AtomicLongArray heights = new AtomicLongArray(CAPACITY);
    private final AtomicIntegerArray next = new AtomicIntegerArray(SETS);

    static int decode(int code) {
        return code == MASK ? Integer.MIN_VALUE : code + FFDModernWorldgenData.MIN_Y - 1;
    }

    // HashCommon.mix is a permutation. The bucket supplies the low key bits, leaving
    // that space for the height in the same atomic word as the remaining key bits.
    int find(long key) {
        int base = (int) (key & MASK) * WAYS;
        long tag = key & ~MASK;
        for (int slot = base; slot < base + WAYS; slot++) {
            long entry = heights.get(slot);
            if (entry != 0 && (entry & ~MASK) == tag) return (int) (entry & MASK);
        }
        return MISS;
    }

    void put(long key, int height) {
        long code = height == Integer.MIN_VALUE ? MASK : (long) height - FFDModernWorldgenData.MIN_Y + 1;
        if (height != Integer.MIN_VALUE && (code <= 0 || code >= MASK)) return;
        int bucket = (int) (key & MASK);
        int slot = bucket * WAYS + (next.getAndIncrement(bucket) & (WAYS - 1));
        heights.lazySet(slot, (key & ~MASK) | code);
    }

    int size() {
        int size = 0;
        for (int slot = 0; slot < CAPACITY; slot++) {
            if (heights.get(slot) != 0) size++;
        }
        return size;
    }

    void clear() {
        for (int slot = 0; slot < CAPACITY; slot++) heights.set(slot, 0);
    }
}
