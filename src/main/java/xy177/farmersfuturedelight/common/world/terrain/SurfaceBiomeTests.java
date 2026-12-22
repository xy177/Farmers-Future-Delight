package xy177.farmersfuturedelight.common.world.terrain;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;

import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class SurfaceBiomeTests {
    private final Reference2ObjectOpenHashMap<Set<String>, Test> tests = new Reference2ObjectOpenHashMap<>();
    private final Predicate<String> matchesSurface;
    private final Function<String, FFDVerticalBiome> resolveVertical;
    private final Supplier<FFDVerticalBiome> sampleVertical;
    private int column;

    public SurfaceBiomeTests(Predicate<String> matchesSurface) {
        this(matchesSurface, null, null);
    }

    public SurfaceBiomeTests(Predicate<String> matchesSurface, Function<String, FFDVerticalBiome> resolveVertical,
                             Supplier<FFDVerticalBiome> sampleVertical) {
        this.matchesSurface = matchesSurface;
        this.resolveVertical = resolveVertical;
        this.sampleVertical = sampleVertical;
    }

    public void nextColumn() {
        column++;
    }

    public boolean matches(Set<String> targets) {
        Test test = tests.get(targets);
        if (test == null) {
            test = new Test(targets, resolveVertical);
            tests.put(targets, test);
        }
        if (test.column == column) return test.result;
        boolean found = false;
        for (int i = 0; i < test.ids.length; i++) {
            FFDVerticalBiome vertical = test.vertical == null ? null : test.vertical[i];
            if (vertical == null ? matchesSurface.test(test.ids[i]) : sampleVertical.get() == vertical) {
                found = true;
                break;
            }
        }
        if (test.vertical == null) {
            test.column = column;
            test.result = found;
        }
        return found;
    }

    private static final class Test {
        private final String[] ids;
        private FFDVerticalBiome[] vertical;
        private int column = -1;
        private boolean result;

        Test(Set<String> targets, Function<String, FFDVerticalBiome> resolveVertical) {
            ids = targets.toArray(new String[0]);
            if (resolveVertical == null) return;
            for (int i = 0; i < ids.length; i++) {
                FFDVerticalBiome biome = resolveVertical.apply(ids[i]);
                if (biome == null) continue;
                if (vertical == null) vertical = new FFDVerticalBiome[ids.length];
                vertical[i] = biome;
            }
        }
    }
}
