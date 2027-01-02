package xy177.farmersfuturedelight.common.world.terrain;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import xy177.farmersfuturedelight.common.world.noise.FFDBlendedNoise;
import xy177.farmersfuturedelight.common.world.noise.FFDNormalNoise;
import xy177.farmersfuturedelight.common.world.noise.FFDXoroshiroRandom;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public final class FFDModernWorldgenData {
    public static final int MIN_Y = -64;
    public static final int HEIGHT = 384;
    public static final int SEA_LEVEL = 63;
    public static final int CELL_WIDTH = 4;
    public static final int CELL_HEIGHT = 8;

    private static final String RESOURCE_ROOT = "/assets/farmers_future_delight/worldgen/26_3/";
    private static final boolean PROFILE = Boolean.getBoolean("ffd.worldgen.profile");

    private final FFDXoroshiroRandom.PositionalFactory positionalRandom;
    private final FFDXoroshiroRandom.PositionalFactory aquiferRandom;
    private final long worldSeed;
    private final Map<String, FFDNormalNoise> noises = new Object2ObjectOpenHashMap<>();
    private final Map<String, FFDDensityFunction> densityFunctions = new Object2ObjectOpenHashMap<>();
    private final ThreadLocal<Map<String, FFDDensityFunction>> parsingCachedFunctions = new ThreadLocal<>();
    private final Long2IntMap finalSurfaceCache;
    private final int surfaceCacheLimit;
    private final FinalDensityComponents finalDensityComponents;
    private final VeinDensityComponents veinDensityComponents;
    private final FFDNoiseRouter router;
    private final VerticalDepth depth;
    private final PreliminarySurfaces ownedSurfaces;
    private final ThreadLocal<PreliminarySurfaces> preliminarySurfaces;
    private final FFDNormalNoise patchNoise;
    private final FFDNormalNoise gravelLayerNoise;
    private final FFDNormalNoise surfaceSecondaryNoise;
    private final boolean workerOwned;
    private final ColumnSamples columnSamples;

    public FFDModernWorldgenData(long seed) {
        this(seed, 0);
    }

    public FFDModernWorldgenData(long seed, int surfaceCacheLimit) {
        this(seed, surfaceCacheLimit, false);
    }

    private FFDModernWorldgenData(long seed, int surfaceCacheLimit, boolean workerOwned) {
        this.workerOwned = workerOwned;
        columnSamples = workerOwned && PROFILE ? new ColumnSamples() : null;
        ownedSurfaces = workerOwned ? new PreliminarySurfaces() : null;
        preliminarySurfaces = workerOwned ? null : ThreadLocal.withInitial(PreliminarySurfaces::new);
        if (surfaceCacheLimit < 0) throw new IllegalArgumentException("Surface cache limit must be nonnegative");
        this.surfaceCacheLimit = surfaceCacheLimit;
        finalSurfaceCache = surfaceCacheLimit == 0 ? new Long2IntOpenHashMap()
            : new Long2IntLinkedOpenHashMap(Math.min(1024, surfaceCacheLimit));
        finalSurfaceCache.defaultReturnValue(Integer.MIN_VALUE);
        worldSeed = seed;
        positionalRandom = new FFDXoroshiroRandom(seed).forkPositional();
        aquiferRandom = positionalFactory("minecraft:aquifer");
        JsonObject settings = loadJson("noise_settings/overworld.json").getAsJsonObject();
        JsonObject routerJson = settings.getAsJsonObject("noise_router");
        String depthId = normalizeId(routerJson.get("depth").getAsString());
        depth = verticalDepth(loadJson("density_function/" + pathOf(depthId) + ".json"));
        densityFunctions.put(depthId, depth);
        finalDensityComponents = parseFinalDensityComponents(routerJson.get("final_density"));
        veinDensityComponents = parseVeinDensityComponents(routerJson);
        router = new FFDNoiseRouter(
                parse(routerJson.get("barrier")),
                parse(routerJson.get("fluid_level_floodedness")),
                parse(routerJson.get("fluid_level_spread")),
                parse(routerJson.get("lava")),
                parse(routerJson.get("temperature")),
                parse(routerJson.get("vegetation")),
                parse(routerJson.get("continents")),
                parse(routerJson.get("erosion")),
            depth,
                parse(routerJson.get("ridges")),
                parse(routerJson.get("preliminary_surface_level")),
                finalDensityComponents.function(),
                veinDensityComponents.toggleFunction(),
                veinDensityComponents.ridgedFunction(),
                veinDensityComponents.gap()
        );
        patchNoise = noise("minecraft:patch");
        gravelLayerNoise = noise("minecraft:gravel_layer");
        surfaceSecondaryNoise = noise("minecraft:surface_secondary");
    }

    /**
     * The entire graph, including its column cursors, must be leased to one worker at a time.
     */
    public static FFDModernWorldgenData forWorker(long seed, int surfaceCacheLimit) {
        return new FFDModernWorldgenData(seed, surfaceCacheLimit, true);
    }

    public FFDNoiseRouter router() {
        return router;
    }

    public long worldSeed() {
        return worldSeed;
    }

    public FinalDensityComponents finalDensityComponents() {
        return finalDensityComponents;
    }

    public VeinDensityComponents veinDensityComponents() {
        return veinDensityComponents;
    }

    public FFDXoroshiroRandom.PositionalFactory positionalFactory(String id) {
        return positionalRandom.fromHashOf(normalizeId(id)).forkPositional();
    }

    public static FFDDensityFunction binary(final FFDDensityFunction first, final FFDDensityFunction second,
                                             final BinaryType type) {
        if (type == BinaryType.MUL) {
            return (x, y, z) -> {
                double value = first.sample(x, y, z);
                return value == 0.0D ? 0.0D : value * second.sample(x, y, z);
            };
        }
        return (x, y, z) -> type.apply(first.sample(x, y, z), second.sample(x, y, z));
    }

    public FFDXoroshiroRandom positionalRandomAt(int x, int y, int z) {
        return positionalRandom.at(x, y, z);
    }

    public FFDXoroshiroRandom randomFromHashOf(String id) {
        return positionalRandom.fromHashOf(normalizeId(id));
    }

    public double sampleNoise(String id, int x, int y, int z) {
        return noise(id).sample(x, y, z);
    }

    public double samplePatchNoise(int x, int y, int z) {
        return patchNoise.sample(x, y, z);
    }

    public double sampleGravelLayerNoise(int x, int y, int z) {
        return gravelLayerNoise.sample(x, y, z);
    }

    public double sampleSurfaceSecondaryNoise(int x, int y, int z) {
        return surfaceSecondaryNoise.sample(x, y, z);
    }

    public static FFDDensityFunction cacheOnce(final FFDDensityFunction input) {
        return cacheOnce(input, false);
    }

    public int finalDensitySurfaceLevel(int x, int z) {
        int cacheX = Math.floorDiv(x, CELL_WIDTH) * CELL_WIDTH;
        int cacheZ = Math.floorDiv(z, CELL_WIDTH) * CELL_WIDTH;
        long key = (cacheX & 0xFFFFFFFFL) | (long) cacheZ << 32;
        Long2IntLinkedOpenHashMap bounded = surfaceCacheLimit == 0 ? null
            : (Long2IntLinkedOpenHashMap) finalSurfaceCache;
        synchronized (finalSurfaceCache) {
            int cached = bounded == null ? finalSurfaceCache.get(key) : bounded.getAndMoveToLast(key);
            if (cached != Integer.MIN_VALUE) return cached;
        }

        int upper = MIN_Y + HEIGHT - 1;
        int sampled = MIN_Y - 1;
        for (int y = upper - Math.floorMod(upper, CELL_HEIGHT); y >= MIN_Y; y -= CELL_HEIGHT) {
            if (router.finalDensity.sample(cacheX, y, cacheZ) > 0.0D) {
                sampled = y;
                break;
            }
        }
        synchronized (finalSurfaceCache) {
            if (bounded == null) {
                finalSurfaceCache.put(key, sampled);
            } else {
                bounded.putAndMoveToLast(key, sampled);
                if (bounded.size() > surfaceCacheLimit) bounded.removeFirstInt();
            }
        }
        return sampled;
    }

    public FFDDensityFunction densityFunction(String id) {
        String normalized = normalizeId(id);
        FFDDensityFunction cached = densityFunctions.get(normalized);
        if (cached != null) {
            return cached;
        }
        FFDDensityFunction parsed = parse(loadJson("density_function/" + pathOf(normalized) + ".json"));
        densityFunctions.put(normalized, parsed);
        return parsed;
    }

    public FFDNormalNoise noise(String id) {
        String normalized = normalizeId(id);
        FFDNormalNoise cached = noises.get(normalized);
        if (cached != null) {
            return cached;
        }
        JsonObject json = loadJson("noise/" + pathOf(normalized) + ".json").getAsJsonObject();
        JsonArray values = json.getAsJsonArray("amplitudes");
        double[] amplitudes = new double[values.size()];
        for (int i = 0; i < amplitudes.length; i++) {
            amplitudes[i] = values.get(i).getAsDouble();
        }
        FFDNormalNoise created = new FFDNormalNoise(positionalRandom.fromHashOf(normalized),
                json.get("firstOctave").getAsInt(), amplitudes);
        noises.put(normalized, created);
        return created;
    }

    private static FFDDensityFunction cacheOnce(FFDDensityFunction input, boolean workerOwned) {
        if (workerOwned) return new SampleCache(input)::point;
        ThreadLocal<SampleCache> cache = ThreadLocal.withInitial(() -> new SampleCache(input));
        return (x, y, z) -> cache.get().point(x, y, z);
    }

    public static FFDDensityFunction cache2d(final FFDDensityFunction input) {
        return columnCache(input, false, false);
    }

    public static FFDDensityFunction flatCache(final FFDDensityFunction input) {
        return columnCache(input, true, false);
    }

    public FinalDensityComponents parseFinalDensityComponents(JsonElement finalDensityJson) {
        JsonObject root = expectType(finalDensityJson, "min");
        JsonObject squeezed = expectType(root.get("argument1"), "squeeze");
        JsonObject mainInterpolated = expectType(squeezed.get("argument"), "interpolated");

        JsonElement noodleReference = root.get("argument2");
        if (noodleReference == null || !noodleReference.isJsonPrimitive()
                || !noodleReference.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("Expected final density noodle reference");
        }
        String noodleId = normalizeId(noodleReference.getAsString());
        JsonObject noodle = loadJson("density_function/" + pathOf(noodleId) + ".json").getAsJsonObject();
        JsonObject toggleInterpolated = expectType(noodle.get("input"), "interpolated");
        JsonObject noodleBody = expectType(noodle.get("when_out_of_range"), "add");
        JsonObject thicknessInterpolated = expectType(noodleBody.get("argument1"), "interpolated");
        JsonObject ridgeScale = expectType(noodleBody.get("argument2"), "mul");
        JsonObject ridgeMaximum = expectType(ridgeScale.get("argument2"), "max");
        JsonObject ridgeAAbsolute = expectType(ridgeMaximum.get("argument1"), "abs");
        JsonObject ridgeBAbsolute = expectType(ridgeMaximum.get("argument2"), "abs");
        JsonObject ridgeAInterpolated = expectType(ridgeAAbsolute.get("argument"), "interpolated");
        JsonObject ridgeBInterpolated = expectType(ridgeBAbsolute.get("argument"), "interpolated");

        return new FinalDensityComponents(
                parse(mainInterpolated.get("argument")),
                parse(toggleInterpolated.get("argument")),
                parse(thicknessInterpolated.get("argument")),
                parse(ridgeAInterpolated.get("argument")),
                parse(ridgeBInterpolated.get("argument")));
    }

    public static JsonObject expectType(JsonElement element, String expectedType) {
        if (element == null || !element.isJsonObject()) {
            throw new IllegalArgumentException("Expected density function object: " + expectedType);
        }
        JsonObject object = element.getAsJsonObject();
        JsonElement type = object.get("type");
        if (type == null || !expectedType.equals(pathOf(type.getAsString()))) {
            throw new IllegalArgumentException("Expected density function " + expectedType);
        }
        return object;
    }

    public VeinDensityComponents parseVeinDensityComponents(JsonObject routerJson) {
        JsonObject toggleInterpolated = expectType(routerJson.get("vein_toggle"), "interpolated");
        JsonObject ridged = expectType(routerJson.get("vein_ridged"), "add");
        double ridgedOffset = ridged.get("argument1").getAsDouble();
        JsonObject ridgeMaximum = expectType(ridged.get("argument2"), "max");
        JsonObject ridgeAAbsolute = expectType(ridgeMaximum.get("argument1"), "abs");
        JsonObject ridgeBAbsolute = expectType(ridgeMaximum.get("argument2"), "abs");
        JsonObject ridgeAInterpolated = expectType(ridgeAAbsolute.get("argument"), "interpolated");
        JsonObject ridgeBInterpolated = expectType(ridgeBAbsolute.get("argument"), "interpolated");
        return new VeinDensityComponents(
                parse(toggleInterpolated.get("argument")),
                parse(ridgeAInterpolated.get("argument")),
                parse(ridgeBInterpolated.get("argument")),
                parse(routerJson.get("vein_gap")),
                ridgedOffset);
    }

    public FFDDensityFunction shiftedNoise(JsonObject json) {
        final FFDDensityFunction shiftX = parse(json.get("shift_x"));
        final FFDDensityFunction shiftY = parse(json.get("shift_y"));
        final FFDDensityFunction shiftZ = parse(json.get("shift_z"));
        final FFDNormalNoise noise = noise(json.get("noise").getAsString());
        final double xzScale = json.get("xz_scale").getAsDouble();
        final double yScale = json.get("y_scale").getAsDouble();
        return (x, y, z) -> noise.sample(x * xzScale + shiftX.sample(x, y, z),
                y * yScale + shiftY.sample(x, y, z), z * xzScale + shiftZ.sample(x, y, z));
    }

    public FFDDensityFunction shift(String noiseId, boolean shiftA) {
        final FFDNormalNoise noise = noise(noiseId);
        if (shiftA) {
            return (x, y, z) -> noise.sample(x * 0.25D, 0.0D, z * 0.25D) * 4.0D;
        }
        return (x, y, z) -> noise.sample(z * 0.25D, x * 0.25D, 0.0D) * 4.0D;
    }

    private static FFDDensityFunction columnCache(FFDDensityFunction input, boolean flat, boolean workerOwned) {
        if (workerOwned) {
            SampleCache cache = new SampleCache(input);
            return flat ? cache::flat : cache::column;
        }
        ThreadLocal<SampleCache> cache = ThreadLocal.withInitial(() -> new SampleCache(input));
        return flat ? (x, y, z) -> cache.get().flat(x, y, z)
            : (x, y, z) -> cache.get().column(x, y, z);
    }

    public FFDDensityFunction intervalSelect(JsonObject json) {
        final FFDDensityFunction input = parse(json.get("input"));
        JsonArray thresholdJson = json.getAsJsonArray("thresholds");
        final double[] thresholds = new double[thresholdJson.size()];
        for (int i = 0; i < thresholds.length; i++) {
            thresholds[i] = thresholdJson.get(i).getAsDouble();
        }
        JsonArray functionJson = json.getAsJsonArray("functions");
        final FFDDensityFunction[] functions = new FFDDensityFunction[functionJson.size()];
        for (int i = 0; i < functions.length; i++) {
            functions[i] = parse(functionJson.get(i));
        }
        if (functions.length != thresholds.length + 1) {
            throw new IllegalArgumentException("Interval select needs one more function than threshold");
        }
        return (x, y, z) -> {
            double value = input.sample(x, y, z);
            for (int i = 0; i < thresholds.length; i++) {
                if (value < thresholds[i]) {
                    return functions[i].sample(x, y, z);
                }
            }
            return functions[functions.length - 1].sample(x, y, z);
        };
    }

    FFDXoroshiroRandom.PositionalFactory aquiferFactory() {
        return aquiferRandom;
    }

    public int preliminarySurfaceLevel(int x, int z) {
        long key = ((long) x << 32) | (z & 0xFFFFFFFFL);
        PreliminarySurfaces cache = null;
        int slot = 0;
        if (key != 0 && ((x | z) & (CELL_WIDTH - 1)) == 0) {
            cache = workerOwned ? ownedSurfaces : preliminarySurfaces.get();
            slot = (int) HashCommon.mix(key) & (cache.keys.length - 1);
            if (cache.keys[slot] == key) return cache.heights[slot];
        }
        int height = (int) Math.floor(router.preliminarySurfaceLevel.sample(x, 0, z));
        if (cache != null) {
            cache.heights[slot] = height;
            cache.keys[slot] = key;
        }
        return height;
    }

    public FFDDensityFunction parse(JsonElement element) {
        if (parsingCachedFunctions.get() != null) return parseFunction(element);
        parsingCachedFunctions.set(new Object2ObjectOpenHashMap<>());
        try {
            return parseFunction(element);
        } finally {
            parsingCachedFunctions.remove();
        }
    }

    public FFDDensityFunction yGradient(JsonObject json) {
        final int fromY = json.get("from_y").getAsInt();
        final int toY = json.get("to_y").getAsInt();
        final double fromValue = json.get("from_value").getAsDouble();
        final double toValue = json.get("to_value").getAsDouble();
        return (x, y, z) -> clampedMap(y, fromY, toY, fromValue, toValue);
    }

    private FFDDensityFunction parseFunction(JsonElement element) {
        if (element.isJsonPrimitive()) {
            if (element.getAsJsonPrimitive().isNumber()) {
                return constant(element.getAsDouble());
            }
            return densityFunction(element.getAsString());
        }
        JsonObject json = element.getAsJsonObject();
        String type = pathOf(json.get("type").getAsString());
        switch (type) {
            case "abs":
                return mapped(parse(json.get("argument")), MappedType.ABS);
            case "square":
                return mapped(parse(json.get("argument")), MappedType.SQUARE);
            case "cube":
                return mapped(parse(json.get("argument")), MappedType.CUBE);
            case "half_negative":
                return mapped(parse(json.get("argument")), MappedType.HALF_NEGATIVE);
            case "quarter_negative":
                return mapped(parse(json.get("argument")), MappedType.QUARTER_NEGATIVE);
            case "invert":
                return mapped(parse(json.get("argument")), MappedType.INVERT);
            case "squeeze":
                return mapped(parse(json.get("argument")), MappedType.SQUEEZE);
            case "add":
                return binary(parse(json.get("argument1")), parse(json.get("argument2")), BinaryType.ADD);
            case "mul":
                return binary(parse(json.get("argument1")), parse(json.get("argument2")), BinaryType.MUL);
            case "min":
                return binary(parse(json.get("argument1")), parse(json.get("argument2")), BinaryType.MIN);
            case "max":
                return binary(parse(json.get("argument1")), parse(json.get("argument2")), BinaryType.MAX);
            case "clamp":
                return clamp(parse(json.get("input")), json.get("min").getAsDouble(), json.get("max").getAsDouble());
            case "range_choice":
                return rangeChoice(parse(json.get("input")), json.get("min_inclusive").getAsDouble(),
                        json.get("max_exclusive").getAsDouble(), parse(json.get("when_in_range")),
                        parse(json.get("when_out_of_range")));
            case "interval_select":
                return intervalSelect(json);
            case "noise":
                return noiseFunction(json);
            case "shifted_noise":
                return shiftedNoise(json);
            case "shift_a":
                return shift(json.get("argument").getAsString(), true);
            case "shift_b":
                return shift(json.get("argument").getAsString(), false);
            case "old_blended_noise":
                return blendedNoise(json);
            case "y_clamped_gradient":
                return yGradient(json);
            case "spline":
                return parseSpline(json.get("spline"));
            case "find_top_surface":
                return findTopSurface(json);
            case "end_islands":
                return new FFDEndIslandDensity(worldSeed);
            case "blend_alpha":
                return constant(1.0D);
            case "blend_offset":
                return constant(0.0D);
            case "blend_density":
                return parse(json.get("argument"));
            case "cache_2d":
                return sharedParsedCache(json.get("argument"), true);
            case "flat_cache":
                return parsedFlatCache(json.get("argument"));
            case "cache_once":
                return sharedParsedCache(json.get("argument"), false);
            case "interpolated":
                return interpolated(parse(json.get("argument")));
            default:
                throw new IllegalArgumentException("Unsupported 26.3 density function: " + type);
        }
    }

    public FFDDensityFunction parseSpline(JsonElement element) {
        final Spline spline = parseSplineValue(element);
        return spline::sample;
    }

    public Spline parseSplineValue(JsonElement element) {
        if (element.isJsonPrimitive()) {
            final float value = element.getAsFloat();
            return (x, y, z) -> value;
        }
        JsonObject json = element.getAsJsonObject();
        final FFDDensityFunction coordinate = parse(json.get("coordinate"));
        JsonArray points = json.getAsJsonArray("points");
        final float[] locations = new float[points.size()];
        final float[] derivatives = new float[locations.length];
        final Spline[] values = new Spline[locations.length];
        for (int i = 0; i < locations.length; i++) {
            JsonObject point = points.get(i).getAsJsonObject();
            locations[i] = point.get("location").getAsFloat();
            derivatives[i] = point.get("derivative").getAsFloat();
            values[i] = parseSplineValue(point.get("value"));
        }
        return (x, y, z) -> sampleSpline((float) coordinate.sample(x, y, z), locations, derivatives, values, x, y, z);
    }

    public static float sampleSpline(float input, float[] locations, float[] derivatives, Spline[] values,
                                      int x, int y, int z) {
        int start = -1;
        while (start + 1 < locations.length && input >= locations[start + 1]) {
            start++;
        }
        int last = locations.length - 1;
        if (start < 0) {
            return linearExtend(input, locations, values[0].sample(x, y, z), derivatives, 0);
        }
        if (start == last) {
            return linearExtend(input, locations, values[last].sample(x, y, z), derivatives, last);
        }
        float firstX = locations[start];
        float secondX = locations[start + 1];
        float amount = (input - firstX) / (secondX - firstX);
        float firstY = values[start].sample(x, y, z);
        float secondY = values[start + 1].sample(x, y, z);
        float delta = secondX - firstX;
        float firstCurve = derivatives[start] * delta - (secondY - firstY);
        float secondCurve = -derivatives[start + 1] * delta + (secondY - firstY);
        return lerp(amount, firstY, secondY) + amount * (1.0F - amount)
                * lerp(amount, firstCurve, secondCurve);
    }

    public static float linearExtend(float input, float[] locations, float value, float[] derivatives, int index) {
        return value + derivatives[index] * (input - locations[index]);
    }

    public static FFDDensityFunction constant(final double value) {
        return (x, y, z) -> value;
    }

    public static FFDDensityFunction mapped(final FFDDensityFunction input, final MappedType type) {
        return (x, y, z) -> type.apply(input.sample(x, y, z));
    }

    public FFDDensityFunction noiseFunction(JsonObject json) {
        final FFDNormalNoise noise = noise(json.get("noise").getAsString());
        final double xzScale = json.get("xz_scale").getAsDouble();
        final double yScale = json.get("y_scale").getAsDouble();
        if (workerOwned && yScale != 0.0D) {
            FFDNormalNoise.Column column = noise.new Column(xzScale, yScale);
            return column::sample;
        }
        return (x, y, z) -> noise.sample(x * xzScale, y * yScale, z * xzScale);
    }

    public static FFDDensityFunction clamp(final FFDDensityFunction input, final double min, final double max) {
        return (x, y, z) -> Math.max(min, Math.min(max, input.sample(x, y, z)));
    }

    public static FFDDensityFunction rangeChoice(final FFDDensityFunction input, final double min, final double max,
                                                  final FFDDensityFunction inRange,
                                                  final FFDDensityFunction outOfRange) {
        return (x, y, z) -> {
            double value = input.sample(x, y, z);
            return value >= min && value < max ? inRange.sample(x, y, z) : outOfRange.sample(x, y, z);
        };
    }

    public FFDDensityFunction blendedNoise(JsonObject json) {
        final FFDBlendedNoise noise = new FFDBlendedNoise(positionalRandom.fromHashOf("minecraft:terrain"),
                json.get("xz_scale").getAsDouble(), json.get("y_scale").getAsDouble(),
                json.get("xz_factor").getAsDouble(), json.get("y_factor").getAsDouble(),
                json.get("smear_scale_multiplier").getAsDouble());
        if (workerOwned) return noise.column()::sample;
        final ThreadLocal<FFDBlendedNoise.Column> columns = ThreadLocal.withInitial(noise::column);
        return (x, y, z) -> columns.get().sample(x, y, z);
    }

    private VerticalDepth verticalDepth(JsonElement definition) {
        JsonObject add = expectType(definition, "add");
        FFDDensityFunction gradient = yGradient(expectType(add.get("argument1"), "y_clamped_gradient"));
        String id = normalizeId(add.get("argument2").getAsString());
        expectType(loadJson("density_function/" + pathOf(id) + ".json"), "flat_cache");
        return new VerticalDepth(gradient, densityFunction(id));
    }

    public VerticalDepth verticalDepth() {
        return depth;
    }

    public FFDDensityFunction findTopSurface(JsonObject json) {
        final FFDDensityFunction density = parse(json.get("density"));
        final FFDDensityFunction upperBound = parse(json.get("upper_bound"));
        final int lowerBound = json.get("lower_bound").getAsInt();
        final int cellHeight = json.get("cell_height").getAsInt();
        final TopSurfaceCache owned = workerOwned ? new TopSurfaceCache() : null;
        final ThreadLocal<TopSurfaceCache> cache = workerOwned ? null : ThreadLocal.withInitial(TopSurfaceCache::new);
        return (x, y, z) -> {
            TopSurfaceCache cached = workerOwned ? owned : cache.get();
            if (cached.valid && cached.x == x && cached.z == z) {
                return cached.value;
            }
            int topY = (int) Math.floor(upperBound.sample(x, y, z) / cellHeight) * cellHeight;
            int result;
            if (topY <= lowerBound) {
                result = lowerBound;
            } else {
                result = lowerBound;
                for (int sampleY = topY; sampleY >= lowerBound; sampleY -= cellHeight) {
                    if (density.sample(x, sampleY, z) > 0.0D) {
                        result = sampleY;
                        break;
                    }
                }
            }
            cached.valid = true;
            cached.x = x;
            cached.z = z;
            cached.value = result;
            return result;
        };
    }

    private FFDDensityFunction sharedParsedCache(JsonElement argument, boolean column) {
        // Repeated pure subtrees share a cursor with the same coordinate projection.
        // Textual keys preserve signed zero and distinct number literals.
        String key = (column ? "cache_2d:" : "cache_once:") + argument;
        Map<String, FFDDensityFunction> cachedFunctions = parsingCachedFunctions.get();
        FFDDensityFunction cached = cachedFunctions.get(key);
        if (cached == null) {
            FFDDensityFunction input = parse(argument);
            cached = column ? parsedColumn(input, false) : cacheOnce(input, workerOwned);
            cachedFunctions.put(key, cached);
        }
        return column && columnSamples != null ? columnSamples.site(cached) : cached;
    }

    private FFDDensityFunction parsedFlatCache(JsonElement argument) {
        if (argument.isJsonObject()) {
            JsonObject marker = argument.getAsJsonObject();
            if ("cache_2d".equals(pathOf(marker.get("type").getAsString()))) {
                // The flat cursor already calls its argument at aligned X/Z and Y=0.
                argument = marker.get("argument");
            }
        }
        return parsedColumn(parse(argument), true);
    }

    private FFDDensityFunction parsedColumn(FFDDensityFunction input, boolean flat) {
        return columnSamples == null ? columnCache(input, flat, workerOwned) : columnSamples.measure(input, flat);
    }

    /**
     * The caller still owns this noise graph when attributing the lease to its worker.
     */
    public void drainColumnSamples(Object2LongOpenHashMap<String> totals) {
        if (columnSamples != null) columnSamples.drain(totals);
    }

    /**
     * The offset is flat-cached at Y=0. Keep the original double addition before quantization.
     */
    public static final class VerticalDepth implements FFDDensityFunction {
        private final double[] heights = new double[HEIGHT + 1];
        private final FFDDensityFunction gradient;
        private final FFDDensityFunction offset;

        private VerticalDepth(FFDDensityFunction gradient, FFDDensityFunction offset) {
            this.gradient = gradient;
            this.offset = offset;
            for (int i = 0; i < heights.length; ++i) heights[i] = gradient.sample(0, MIN_Y + i, 0);
        }

        public double offset(int x, int z) {
            return offset.sample(x, 0, z);
        }

        public double sample(int y, double columnOffset) {
            int index = y - MIN_Y;
            return (index >= 0 && index < heights.length ? heights[index] : gradient.sample(0, y, 0)) + columnOffset;
        }

        @Override
        public double sample(int x, int y, int z) {
            return sample(y, offset(x, z));
        }
    }

    public static FFDDensityFunction interpolated(final FFDDensityFunction input) {
        final ThreadLocal<InterpolationCache> cache = ThreadLocal.withInitial(InterpolationCache::new);
        return (x, y, z) -> {
            int cellX = Math.floorDiv(x, CELL_WIDTH) * CELL_WIDTH;
            int cellY = Math.floorDiv(y, CELL_HEIGHT) * CELL_HEIGHT;
            int cellZ = Math.floorDiv(z, CELL_WIDTH) * CELL_WIDTH;
            if (x == cellX && y == cellY && z == cellZ) {
                return input.sample(x, y, z);
            }
            InterpolationCache values = cache.get();
            if (!values.valid || values.x != cellX || values.y != cellY || values.z != cellZ) {
                values.fill(input, cellX, cellY, cellZ);
            }
            double localX = (x - cellX) / (double) CELL_WIDTH;
            double localY = (y - cellY) / (double) CELL_HEIGHT;
            double localZ = (z - cellZ) / (double) CELL_WIDTH;
            return lerp(localZ,
                    lerp(localY, lerp(localX, values.samples[0], values.samples[1]),
                            lerp(localX, values.samples[2], values.samples[3])),
                    lerp(localY, lerp(localX, values.samples[4], values.samples[5]),
                            lerp(localX, values.samples[6], values.samples[7])));
        };
    }

    public JsonElement loadJson(String path) {
        String resource = RESOURCE_ROOT + path;
        try (InputStream stream = FFDModernWorldgenData.class.getResourceAsStream(resource)) {
            if (stream == null) {
                throw new IllegalArgumentException("Missing bundled 26.3 worldgen resource: " + resource);
            }
            return new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to read bundled 26.3 worldgen resource: " + resource, exception);
        }
    }

    public static String normalizeId(String id) {
        return id.indexOf(':') >= 0 ? id : "minecraft:" + id;
    }

    public static String pathOf(String id) {
        int separator = id.indexOf(':');
        return separator >= 0 ? id.substring(separator + 1) : id;
    }

    public static final class FinalDensityComponents {
        private final FFDDensityFunction main;
        private final FFDDensityFunction noodleToggle;
        private final FFDDensityFunction noodleThickness;
        private final FFDDensityFunction noodleRidgeA;
        private final FFDDensityFunction noodleRidgeB;
        private final FFDDensityFunction function;

        private FinalDensityComponents(FFDDensityFunction main,
                                       FFDDensityFunction noodleToggle,
                                       FFDDensityFunction noodleThickness,
                                       FFDDensityFunction noodleRidgeA,
                                       FFDDensityFunction noodleRidgeB) {
            this.main = main;
            this.noodleToggle = noodleToggle;
            this.noodleThickness = noodleThickness;
            this.noodleRidgeA = noodleRidgeA;
            this.noodleRidgeB = noodleRidgeB;
            FFDDensityFunction interpolatedMain = interpolated(main);
            FFDDensityFunction interpolatedToggle = interpolated(noodleToggle);
            FFDDensityFunction interpolatedThickness = interpolated(noodleThickness);
            FFDDensityFunction interpolatedRidgeA = interpolated(noodleRidgeA);
            FFDDensityFunction interpolatedRidgeB = interpolated(noodleRidgeB);
            function = (x, y, z) -> {
                double mainValue = interpolatedMain.sample(x, y, z);
                double toggle = interpolatedToggle.sample(x, y, z);
                if (toggle >= -1000000.0D && toggle < 0.0D) {
                    return combine(mainValue, toggle, 0.0D, 0.0D, 0.0D);
                }
                return combine(mainValue, toggle,
                        interpolatedThickness.sample(x, y, z),
                        interpolatedRidgeA.sample(x, y, z),
                        interpolatedRidgeB.sample(x, y, z));
            };
        }

        public FFDDensityFunction main() {
            return main;
        }

        public FFDDensityFunction noodleToggle() {
            return noodleToggle;
        }

        public FFDDensityFunction noodleThickness() {
            return noodleThickness;
        }

        public FFDDensityFunction noodleRidgeA() {
            return noodleRidgeA;
        }

        public FFDDensityFunction noodleRidgeB() {
            return noodleRidgeB;
        }

        public FFDDensityFunction function() {
            return function;
        }

        public static double combine(double main, double toggle, double thickness,
                                     double ridgeA, double ridgeB) {
            double clampedMain = Math.max(-1.0D, Math.min(1.0D, main));
            double squeezedMain = clampedMain * 0.5D
                    - clampedMain * clampedMain * clampedMain / 24.0D;
            double noodle = toggle >= -1000000.0D && toggle < 0.0D
                    ? 64.0D
                    : thickness + 1.5D * Math.max(Math.abs(ridgeA), Math.abs(ridgeB));
            return Math.min(squeezedMain, noodle);
        }
    }

    public static final class VeinDensityComponents {
        private final FFDDensityFunction toggle;
        private final FFDDensityFunction ridgeA;
        private final FFDDensityFunction ridgeB;
        private final FFDDensityFunction gap;
        private final double ridgedOffset;
        private final FFDDensityFunction toggleFunction;
        private final FFDDensityFunction ridgedFunction;

        private VeinDensityComponents(FFDDensityFunction toggle,
                                      FFDDensityFunction ridgeA,
                                      FFDDensityFunction ridgeB,
                                      FFDDensityFunction gap,
                                      double ridgedOffset) {
            this.toggle = toggle;
            this.ridgeA = ridgeA;
            this.ridgeB = ridgeB;
            this.gap = gap;
            this.ridgedOffset = ridgedOffset;
            toggleFunction = interpolated(toggle);
            FFDDensityFunction interpolatedRidgeA = interpolated(ridgeA);
            FFDDensityFunction interpolatedRidgeB = interpolated(ridgeB);
            ridgedFunction = (x, y, z) -> combineRidged(
                    interpolatedRidgeA.sample(x, y, z),
                    interpolatedRidgeB.sample(x, y, z));
        }

        public FFDDensityFunction toggle() {
            return toggle;
        }

        public FFDDensityFunction ridgeA() {
            return ridgeA;
        }

        public FFDDensityFunction ridgeB() {
            return ridgeB;
        }

        public FFDDensityFunction gap() {
            return gap;
        }

        public FFDDensityFunction toggleFunction() {
            return toggleFunction;
        }

        public FFDDensityFunction ridgedFunction() {
            return ridgedFunction;
        }

        public double combineRidged(double ridgeA, double ridgeB) {
            return ridgedOffset + Math.max(Math.abs(ridgeA), Math.abs(ridgeB));
        }
    }

    public static double clampedMap(double value, double fromMin, double fromMax, double toMin, double toMax) {
        if (value <= fromMin) {
            return toMin;
        }
        if (value >= fromMax) {
            return toMax;
        }
        return toMin + (value - fromMin) / (fromMax - fromMin) * (toMax - toMin);
    }

    public static float lerp(float amount, float first, float second) {
        return first + amount * (second - first);
    }

    public static double lerp(double amount, double first, double second) {
        return first + amount * (second - first);
    }

    private static final class ColumnSamples {
        private long hits, misses, flatHits, flatMisses, siteHits, siteMisses;

        FFDDensityFunction measure(FFDDensityFunction input, boolean flat) {
            SampleCache cache = new SampleCache(input);
            return (x, y, z) -> {
                if (flat) {
                    x &= -CELL_WIDTH;
                    z &= -CELL_WIDTH;
                }
                if (cache.valid && cache.x == x && cache.z == z) {
                    if (flat) flatHits++;
                    else hits++;
                    return cache.value;
                }
                if (flat) flatMisses++;
                else misses++;
                return cache.column(x, 0, z);
            };
        }

        // Shadow just the last coordinates at each original call site, without resampling the density.
        FFDDensityFunction site(final FFDDensityFunction shared) {
            return new FFDDensityFunction() {
                private int lastX, lastZ;
                private boolean valid;

                @Override
                public double sample(int x, int y, int z) {
                    if (valid && lastX == x && lastZ == z) siteHits++;
                    else siteMisses++;
                    lastX = x;
                    lastZ = z;
                    valid = true;
                    return shared.sample(x, y, z);
                }
            };
        }

        void drain(Object2LongOpenHashMap<String> totals) {
            totals.addTo("cache2dHits", hits);
            totals.addTo("cache2dMisses", misses);
            totals.addTo("flatHits", flatHits);
            totals.addTo("flatMisses", flatMisses);
            totals.addTo("separateSiteHits", siteHits);
            totals.addTo("separateSiteMisses", siteMisses);
            hits = misses = flatHits = flatMisses = siteHits = siteMisses = 0;
        }
    }

    private static final class SampleCache {
        private final FFDDensityFunction input;
        private boolean valid;
        private int x;
        private int y;
        private int z;
        private double value;

        SampleCache(FFDDensityFunction input) {
            this.input = input;
        }

        double point(int x, int y, int z) {
            if (valid && this.x == x && this.y == y && this.z == z) return value;
            double sampled = input.sample(x, y, z);
            this.x = x;
            this.y = y;
            this.z = z;
            valid = true;
            return value = sampled;
        }

        double column(int x, int y, int z) {
            if (valid && this.x == x && this.z == z) return value;
            double sampled = input.sample(x, 0, z);
            this.x = x;
            this.z = z;
            valid = true;
            return value = sampled;
        }

        double flat(int x, int y, int z) {
            return column(x & -CELL_WIDTH, 0, z & -CELL_WIDTH);
        }
    }

    private static final class PreliminarySurfaces {
        final long[] keys = new long[2048];
        final int[] heights = new int[keys.length];
    }

    private static final class TopSurfaceCache {
        boolean valid;
        int x;
        int z;
        int value;
    }

    private static final class InterpolationCache {
        boolean valid;
        int x;
        int y;
        int z;
        final double[] samples = new double[8];

        void fill(FFDDensityFunction input, int x, int y, int z) {
            this.valid = true;
            this.x = x;
            this.y = y;
            this.z = z;
            samples[0] = input.sample(x, y, z);
            samples[1] = input.sample(x + CELL_WIDTH, y, z);
            samples[2] = input.sample(x, y + CELL_HEIGHT, z);
            samples[3] = input.sample(x + CELL_WIDTH, y + CELL_HEIGHT, z);
            samples[4] = input.sample(x, y, z + CELL_WIDTH);
            samples[5] = input.sample(x + CELL_WIDTH, y, z + CELL_WIDTH);
            samples[6] = input.sample(x, y + CELL_HEIGHT, z + CELL_WIDTH);
            samples[7] = input.sample(x + CELL_WIDTH, y + CELL_HEIGHT, z + CELL_WIDTH);
        }
    }

    private interface Spline {
        float sample(int x, int y, int z);
    }

    private enum BinaryType {
        ADD, MUL, MIN, MAX;

        double apply(double first, double second) {
            switch (this) {
                case ADD:
                    return first + second;
                case MUL:
                    return first == 0.0D ? 0.0D : first * second;
                case MIN:
                    return Math.min(first, second);
                case MAX:
                    return Math.max(first, second);
                default:
                    throw new AssertionError(this);
            }
        }
    }

    private enum MappedType {
        ABS, SQUARE, CUBE, HALF_NEGATIVE, QUARTER_NEGATIVE, INVERT, SQUEEZE;

        double apply(double value) {
            switch (this) {
                case ABS:
                    return Math.abs(value);
                case SQUARE:
                    return value * value;
                case CUBE:
                    return value * value * value;
                case HALF_NEGATIVE:
                    return value > 0.0D ? value : value * 0.5D;
                case QUARTER_NEGATIVE:
                    return value > 0.0D ? value : value * 0.25D;
                case INVERT:
                    return 1.0D / value;
                case SQUEEZE:
                    double clamped = Math.max(-1.0D, Math.min(1.0D, value));
                    return clamped * 0.5D - clamped * clamped * clamped / 24.0D;
                default:
                    throw new AssertionError(this);
            }
        }
    }
}
