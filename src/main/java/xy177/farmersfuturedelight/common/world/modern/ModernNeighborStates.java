package xy177.farmersfuturedelight.common.world.modern;

import net.minecraft.block.state.IBlockState;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.worldgen.WorldGenVerticalCaveBiomes;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.concurrent.atomic.AtomicReferenceArray;

final class ModernNeighborStates {
    // Only the pre-carver base materials reach this cache. A zero nibble means unsampled.
    // One word holds the 16 vertical samples at a given X/Z in one section.
    private static final int BITS = Long.SIZE / 16;
    private static final int MASK = (1 << BITS) - 1;
    // Most neighbour probes are scattered magma attempts or a single carver wall.
    // Keep the 16 Y samples together, but allocate only the touched 4 x 4 X/Z tiles.
    private static final int TILES_PER_SECTION = 16;
    final long column;
    private final AtomicReferenceArray<IBlockState> palette = new AtomicReferenceArray<>(1 << BITS);
    private final AtomicReferenceArray<AtomicLongArray> tiles =
        new AtomicReferenceArray<>((FFDModernWorldgenData.HEIGHT >> 4) * TILES_PER_SECTION);
    private volatile WorldGenVerticalCaveBiomes.SculkSource sculk;

    ModernNeighborStates(long column) {
        this.column = column;
    }

    private static int tileIndex(int localX, int height, int localZ) {
        return (height & ~15) | (localZ & 12) | ((localX & 12) >> 2);
    }

    private static int index(int localX, int localZ) {
        return (localZ & 3) << 2 | (localX & 3);
    }

    WorldGenVerticalCaveBiomes.SculkSource sculk() {
        WorldGenVerticalCaveBiomes.SculkSource source = sculk;
        // Concurrent first callers may plan independently. No worker waits on another region.
        if (source == null || !source.current()) sculk = source = new WorldGenVerticalCaveBiomes.SculkSource();
        return source;
    }

    IBlockState get(int localX, int blockY, int localZ) {
        int height = blockY - FFDModernWorldgenData.MIN_Y;
        AtomicLongArray tile = tiles.get(tileIndex(localX, height, localZ));
        if (tile == null) return null;
        long column = tile.get(index(localX, localZ));
        int code = (int) (column >>> ((height & 15) * BITS)) & MASK;
        return code == 0 ? null : palette.get(code);
    }

    void remember(int localX, int blockY, int localZ, IBlockState state) {
        Objects.requireNonNull(state, "base state");
        int height = blockY - FFDModernWorldgenData.MIN_Y;
        int slot = tileIndex(localX, height, localZ);
        AtomicLongArray tile = tiles.get(slot);
        if (tile == null) {
            AtomicLongArray created = new AtomicLongArray(4 * 4);
            tile = tiles.compareAndSet(slot, null, created) ? created : tiles.get(slot);
        }
        int index = index(localX, localZ);
        int shift = (height & 15) * BITS;
        long mask = (long) MASK << shift;
        long value = (long) code(state) << shift;
        for (long old = tile.get(index); (old & mask) == 0; old = tile.get(index)) {
            if (tile.compareAndSet(index, old, old | value)) return;
        }
    }

    private int code(IBlockState state) {
        // Palette entries never move. Publish a state before any word can refer to it.
        for (int i = 1; i <= MASK; i++) {
            IBlockState entry = palette.get(i);
            if (entry == state) return i;
            if (entry == null && (palette.compareAndSet(i, null, state) || palette.get(i) == state)) return i;
        }
        throw new IllegalStateException("Unexpected base terrain palette overflow");
    }

    int populatedStates() {
        // Only diagnostics need the count. Fold each occupied nibble into its low bit.
        int count = 0;
        for (int slot = 0; slot < tiles.length(); slot++) {
            AtomicLongArray tile = tiles.get(slot);
            if (tile == null) continue;
            for (int i = 0; i < tile.length(); i++) {
                long bits = tile.get(i);
                bits |= bits >>> 2;
                bits |= bits >>> 1;
                count += Long.bitCount(bits & 0x1111111111111111L);
            }
        }
        return count;
    }

    int allocatedSections() {
        int count = 0;
        for (int base = 0; base < tiles.length(); base += TILES_PER_SECTION) {
            for (int i = 0; i < TILES_PER_SECTION; i++) {
                if (tiles.get(base + i) == null) continue;
                count++;
                break;
            }
        }
        return count;
    }
}
