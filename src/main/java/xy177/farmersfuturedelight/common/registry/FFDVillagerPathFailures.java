package xy177.farmersfuturedelight.common.registry;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.util.math.BlockPos;

final class FFDVillagerPathFailures {
    private final Object2LongOpenHashMap<BlockPos> deadlines = new Object2LongOpenHashMap<>(4);

    void expire(long now) {
        if (deadlines.isEmpty()) return;
        LongIterator entries = deadlines.values().iterator();
        while (entries.hasNext()) {
            if (entries.nextLong() <= now) entries.remove();
        }
    }

    void postpone(long retryAt) {
        if (deadlines.isEmpty()) return;
        ObjectIterator<Object2LongMap.Entry<BlockPos>> entries = deadlines.object2LongEntrySet().fastIterator();
        while (entries.hasNext()) {
            Object2LongMap.Entry<BlockPos> entry = entries.next();
            if (entry.getLongValue() < retryAt) entry.setValue(retryAt);
        }
    }

    boolean contains(BlockPos position) {
        return deadlines.containsKey(position);
    }

    void record(BlockPos position, long retryAt) {
        deadlines.put(position, retryAt);
    }
}
