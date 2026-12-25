package xy177.farmersfuturedelight.common.world.modern;

import it.unimi.dsi.fastutil.HashCommon;

import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.concurrent.atomic.AtomicReferenceArray;

final class ModernNodeCache {
    // 4096 complete XZ columns keep the moving generation fronts and their shared edges.
    private static final int CAPACITY = 4096;
    private static final int WAYS = 4;
    private static final int SETS = CAPACITY / WAYS;
    private final AtomicReferenceArray<Node> nodes = new AtomicReferenceArray<>(CAPACITY);
    private final AtomicIntegerArray next = new AtomicIntegerArray(SETS);
    private final AtomicReferenceArray<Partial> partials = new AtomicReferenceArray<>(CAPACITY);

    private static int partialSlot(long key) {
        return (int) HashCommon.mix(key) & (CAPACITY - 1);
    }

    private static int bucket(long key) {
        return (int) HashCommon.mix(key) & (SETS - 1);
    }

    double[] get(long key) {
        int base = bucket(key) * WAYS;
        for (int slot = base; slot < base + WAYS; slot++) {
            Node node = nodes.get(slot);
            if (node != null && node.key == key) return node.values;
        }
        return null;
    }

    void put(long key, double[] values) {
        int bucket = bucket(key);
        int slot = bucket * WAYS + (next.getAndIncrement(bucket) & (WAYS - 1));
        nodes.lazySet(slot, new Node(key, values));
        int index = partialSlot(key);
        Partial points = partials.get(index);
        if (points != null && points.key == key) partials.compareAndSet(index, points, null);
    }

    // Sparse carver and decoration reads never force the other heights. They
    // share just the finished five-field points, independently of worker order.
    Partial partial(long key, boolean create) {
        int slot = partialSlot(key);
        Partial current = partials.get(slot);
        if (current != null && current.key == key) return current;
        if (!create) return null;
        Partial candidate = new Partial(key);
        if (partials.compareAndSet(slot, current, candidate)) return candidate;
        current = partials.get(slot);
        return current != null && current.key == key ? current : candidate;
    }

    int size() {
        int size = 0;
        for (int slot = 0; slot < CAPACITY; slot++) {
            if (nodes.get(slot) != null) size++;
        }
        return size;
    }

    void clear() {
        for (int slot = 0; slot < CAPACITY; slot++) {
            nodes.set(slot, null);
            partials.set(slot, null);
        }
    }

    static final class Partial {
        final long key;
        private final AtomicReferenceArray<double[]> points =
            new AtomicReferenceArray<>(ModernNoiseChunk.GRID_HEIGHT);

        Partial(long key) {
            this.key = key;
        }

        double[] get(int height) {
            return points.get(height);
        }

        double[] publish(int height, double[] values) {
            if (points.compareAndSet(height, null, values)) return values;
            return points.get(height);
        }
    }

    // Publish an entire column of the five fields together with its XZ tag.
    private static final class Node {
        final long key;
        final double[] values;

        Node(long key, double[] values) {
            this.key = key;
            this.values = values;
        }
    }
}
