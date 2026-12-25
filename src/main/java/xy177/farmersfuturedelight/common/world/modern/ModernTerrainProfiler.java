package xy177.farmersfuturedelight.common.world.modern;

import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import org.apache.logging.log4j.LogManager;

import java.util.concurrent.atomic.AtomicLongArray;

final class ModernTerrainProfiler {
    static final boolean ENABLED = Boolean.getBoolean("ffd.worldgen.profile");
    private static final String[] NAMES = {"surface", "carvers", "caveSurfaces", "local", "ores", "decoration", "vegetation"};
    private static final AtomicLongArray TOTALS = new AtomicLongArray(NAMES.length);
    private static final AtomicLongArray CAVE_SURFACE = new AtomicLongArray(10);

    private ModernTerrainProfiler() {
    }

    static final class Columns {
        private final Object2ObjectOpenHashMap<String, Object2LongOpenHashMap<String>> workers =
            new Object2ObjectOpenHashMap<>();

        void collect(ModernNoiseContext context) {
            String name = Thread.currentThread().getName();
            Object2LongOpenHashMap<String> totals = workers.get(name);
            if (totals == null) {
                totals = new Object2LongOpenHashMap<>();
                workers.put(name, totals);
            }
            context.data.drainColumnSamples(totals);
        }

        void report(int dimension) {
            ObjectIterator<Object2ObjectMap.Entry<String, Object2LongOpenHashMap<String>>> it =
                workers.object2ObjectEntrySet().fastIterator();
            while (it.hasNext()) {
                Object2ObjectMap.Entry<String, Object2LongOpenHashMap<String>> entry = it.next();
                LogManager.getLogger("FFD Terrain").info("Noise columns in dimension {} on {} {}", dimension,
                    entry.getKey(), entry.getValue());
            }
            workers.clear();
        }
    }

    static void record(int stage, long nanos) {
        if (ENABLED) TOTALS.addAndGet(stage, nanos);
    }

    static void recordCaveSurface(long buildNanos, long stateNanos, long patchNanos,
                                  long biomeNanos, long fallbackNanos, int candidates,
                                  int bases, int biomeQueries, int fallbackQueries, int writes) {
        if (!ENABLED) return;
        long[] values = {buildNanos, stateNanos, patchNanos, biomeNanos, fallbackNanos,
                candidates, bases, biomeQueries, fallbackQueries, writes};
        for (int index = 0; index < values.length; index++) CAVE_SURFACE.addAndGet(index, values[index]);
    }

    static void appendTo(Object2LongMap<String> result) {
        if (ENABLED) {
            for (int stage = 0; stage < NAMES.length; stage++) result.put(NAMES[stage] + "Nanos", TOTALS.get(stage));
            result.put("caveSurfaceCandidates", CAVE_SURFACE.get(5));
            result.put("caveSurfaceWrites", CAVE_SURFACE.get(9));
        }
    }
}
