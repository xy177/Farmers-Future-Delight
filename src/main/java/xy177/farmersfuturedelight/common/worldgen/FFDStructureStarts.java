package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureStart;

import java.util.Arrays;
import java.util.function.Predicate;

final class FFDStructureStarts extends Long2ObjectOpenHashMap<StructureStart> {
    private final Int2ObjectOpenHashMap<IntArrayList> rows = new Int2ObjectOpenHashMap<>();
    private final LongOpenHashSet populatedAreas = new LongOpenHashSet();
    private final boolean zFirst;
    private boolean unknownBounds;

    private FFDStructureStarts(boolean zFirst) {
        super(1024);
        this.zFirst = zFirst;
    }

    static Long2ObjectMap<StructureStart> index(Long2ObjectMap<StructureStart> starts, boolean zFirst) {
        return starts.getClass() == Long2ObjectOpenHashMap.class && starts.isEmpty()
                ? new FFDStructureStarts(zFirst) : starts;
    }

    @Override
    public StructureStart put(long key, StructureStart start) {
        StructureStart old = super.put(key, start);
        int x = (int) key;
        int z = (int) (key >>> 32);
        int row = zFirst ? z : x;
        int column = zFirst ? x : z;
        IntArrayList entries = rows.get(row);
        if (entries == null) rows.put(row, entries = new IntArrayList(2));
        int offset = Arrays.binarySearch(entries.elements(), 0, entries.size(), column);
        if (offset < 0) entries.add(~offset, column);
        if (unknownBounds) return old;
        if (!(start instanceof FFDJigsawStructureStart)) {
            unknownBounds = true;
            return old;
        }
        StructureBoundingBox bounds = start.getBoundingBox();
        if (bounds == null || bounds.minX > bounds.maxX || bounds.minZ > bounds.maxZ
                || (long) bounds.maxX - bounds.minX > 1024 || (long) bounds.maxZ - bounds.minZ > 1024) {
            unknownBounds = true;
            return old;
        }
        int firstX = (int) (((long) bounds.minX - 8) >> 6);
        int firstZ = (int) (((long) bounds.minZ - 8) >> 6);
        int lastX = (int) (((long) bounds.maxX - 8) >> 6);
        int lastZ = (int) (((long) bounds.maxZ - 8) >> 6);
        for (int areaX = firstX; areaX <= lastX; areaX++) {
            for (int areaZ = firstZ; areaZ <= lastZ; areaZ++) {
                populatedAreas.add(ChunkPos.asLong(areaX, areaZ));
            }
        }
        return old;
    }

    @Override
    public void clear() {
        super.clear();
        rows.clear();
        populatedAreas.clear();
        unknownBounds = false;
    }

    static boolean mayPopulate(Long2ObjectMap<StructureStart> starts, int chunkX, int chunkZ) {
        if (!(starts instanceof FFDStructureStarts)) return true;
        FFDStructureStarts indexed = (FFDStructureStarts) starts;
        return indexed.unknownBounds || indexed.populatedAreas.contains(ChunkPos.asLong(chunkX >> 2, chunkZ >> 2));
    }

    static void addTerrain(Long2ObjectMap<StructureStart> starts, int x, int z, int range, boolean zFirst,
                           FFDStructureBeard.Builder builder, FFDStructureBeard.Adjustment adjustment) {
        if (starts.isEmpty()) return;
        visit(starts, x, z, range, zFirst, start -> {
            start.addTerrain(builder, adjustment);
            return false;
        });
    }

    static boolean visit(Long2ObjectMap<StructureStart> starts, int x, int z, int range, boolean zFirst,
                         Predicate<FFDJigsawStructureStart> visitor) {
        FFDStructureStarts index = starts instanceof FFDStructureStarts ? (FFDStructureStarts) starts : null;
        int centerRow = zFirst ? z : x;
        int centerColumn = zFirst ? x : z;
        int min = centerColumn - range;
        int max = centerColumn + range;
        for (int row = centerRow - range; row <= centerRow + range; row++) {
            if (index == null || index.zFirst != zFirst) {
                for (int column = min; column <= max; column++) {
                    if (visit(starts, row, column, zFirst, visitor)) return true;
                }
                continue;
            }
            IntArrayList entries = index.rows.get(row);
            if (entries == null) continue;
            int[] columns = entries.elements();
            int size = entries.size();
            int first = Arrays.binarySearch(columns, 0, size, min);
            for (int i = first < 0 ? ~first : first; i < size && columns[i] <= max; i++) {
                if (visit(starts, row, columns[i], zFirst, visitor)) return true;
            }
        }
        return false;
    }

    private static boolean visit(Long2ObjectMap<StructureStart> starts, int row, int column, boolean zFirst,
                                 Predicate<FFDJigsawStructureStart> visitor) {
        StructureStart start = starts.get(zFirst ? ChunkPos.asLong(column, row) : ChunkPos.asLong(row, column));
        return start instanceof FFDJigsawStructureStart && visitor.test((FFDJigsawStructureStart) start);
    }
}
