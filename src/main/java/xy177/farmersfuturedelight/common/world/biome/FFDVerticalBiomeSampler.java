package xy177.farmersfuturedelight.common.world.biome;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import javax.annotation.Nullable;

import xy177.farmersfuturedelight.api.biome.VerticalBiomeDefinition;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeSample;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.world.terrain.FFDNoiseRouter;

public final class FFDVerticalBiomeSampler {
    private static final int CURRENT_CAVE_GENERATION = 2;
    private static final int MAX_CACHED_CHUNKS = 256;
    private static final int MAX_PREDICTED_COLUMNS = MAX_CACHED_CHUNKS
        * FFDVerticalBiomeData.CELLS_X * FFDVerticalBiomeData.CELLS_Z;
    private static final double[] TEMPERATURE_THRESHOLDS = {
            -0.45D, -0.15D, 0.2D, 0.55D
    };
    private static final double[] HUMIDITY_THRESHOLDS = {
            -0.35D, -0.1D, 0.1D, 0.3D
    };
    private static final double[] EROSION_THRESHOLDS = {
            -0.78D, -0.375D, -0.2225D, 0.05D, 0.45D, 0.55D
    };
    private static final double COAST_START = -0.19D;
    private static final double NEAR_INLAND_START = -0.11D;
    private static final double MID_INLAND_START = 0.03D;
    private static final double FAR_INLAND_START = 0.3D;

    private static final double VALLEY_END = 0.05D;
    private static final double LOW_END = 0.26666668D;
    private static final double MID_END = 0.4D;
    private static final double HIGH_END = 0.56666666D;
    private static final double PEAK_END = 0.7666667D;
    private static final double OUTER_HIGH_END = 0.93333334D;

    private final FFDNoiseRouter router;
    private final FFDModernWorldgenData worldgenData;
    private final Cache cache;

    public FFDVerticalBiomeSampler(FFDModernWorldgenData worldgenData) {
        this(worldgenData, new Cache(worldgenData.worldSeed()));
    }

    private FFDVerticalBiomeSampler(FFDModernWorldgenData worldgenData, Cache cache) {
        this.cache = cache;
        this.worldgenData = worldgenData;
        router = worldgenData.router();
    }

    public static final class Cache {
        private final long seed;
        private final Long2ObjectLinkedOpenHashMap<FFDVerticalBiomeData> chunks =
                new Long2ObjectLinkedOpenHashMap<>(MAX_CACHED_CHUNKS);
        private final Long2ObjectLinkedOpenHashMap<FFDVerticalBiome[]> predictedColumns =
                new Long2ObjectLinkedOpenHashMap<>();
        private FFDVerticalBiome[] samplingEntries;
        private int configurationRevision;
        private long revision;

        public Cache(long seed) {
            this.seed = seed;
        }

        public FFDVerticalBiomeSampler sampler(FFDModernWorldgenData data) {
            if (data.worldSeed() != seed) throw new IllegalArgumentException("Mismatched vertical biome seed");
            return new FFDVerticalBiomeSampler(data, this);
        }

        private long checkRevision() {
            int config = FFDConfig.configurationRevision();
            FFDVerticalBiome[] entries = FFDVerticalBiome.samplingEntries();
            if (configurationRevision != config || samplingEntries != entries) {
                chunks.clear();
                predictedColumns.clear();
                configurationRevision = config;
                samplingEntries = entries;
                revision++;
            }
            return revision;
        }

        @Nullable
        public synchronized FFDVerticalBiome cachedBiome(int quartX, int quartY, int quartZ) {
            checkRevision();
            FFDVerticalBiomeData data = chunks.getAndMoveToLast(chunkKey(quartX >> 2, quartZ >> 2));
            if (data == null) return null;
            int cellY = quartY - FFDModernWorldgenData.MIN_Y / FFDVerticalBiomeData.CELL_SIZE;
            if (cellY < 0 || cellY >= FFDVerticalBiomeData.CELLS_Y) return FFDVerticalBiome.NONE;
            return data.get(quartX << 2, quartY << 2, quartZ << 2);
        }
    }

    public FFDVerticalBiomeData sampleChunkForGeneration(int chunkX, int chunkZ) {
        return sampleChunk(chunkX, chunkZ).copy();
    }

    public FFDVerticalBiomeData sampleChunk(int chunkX, int chunkZ) {
        long key = chunkKey(chunkX, chunkZ);
        long revision;
        synchronized (cache) {
            revision = cache.checkRevision();
            FFDVerticalBiomeData cached = cache.chunks.getAndMoveToLast(key);
            if (cached != null) {
                return cached;
            }
        }
        FFDVerticalBiomeData generated = generateChunk(chunkX, chunkZ, CURRENT_CAVE_GENERATION);
        synchronized (cache) {
            if (revision != cache.checkRevision()) return generated;
            FFDVerticalBiomeData cached = cache.chunks.getAndMoveToLast(key);
            if (cached != null) {
                return cached;
            }
            cache.chunks.put(key, generated);
            if (cache.chunks.size() > MAX_CACHED_CHUNKS) cache.chunks.removeFirst();
        }
        return generated;
    }

    FFDVerticalBiome predictBiome(int quartX, int quartY, int quartZ) {
        int cellY = quartY - FFDModernWorldgenData.MIN_Y / FFDVerticalBiomeData.CELL_SIZE;
        if (cellY < 0 || cellY >= FFDVerticalBiomeData.CELLS_Y) return FFDVerticalBiome.NONE;
        long key = chunkKey(quartX, quartZ);
        long revision;
        synchronized (cache) {
            revision = cache.checkRevision();
            FFDVerticalBiome[] cached = cache.predictedColumns.getAndMoveToLast(key);
            if (cached != null) return cached[cellY];
        }
        int blockX = quartX * FFDVerticalBiomeData.CELL_SIZE;
        int blockZ = quartZ * FFDVerticalBiomeData.CELL_SIZE;
        ColumnClimate climate = sampleColumnClimate(blockX, blockZ);
        FFDVerticalBiome[] generated = new FFDVerticalBiome[FFDVerticalBiomeData.CELLS_Y];
        for (int y = 0; y < generated.length; y++) {
            int blockY = FFDModernWorldgenData.MIN_Y + y * FFDVerticalBiomeData.CELL_SIZE;
            generated[y] = sampleAtBlock(blockX, blockY, blockZ, climate, CURRENT_CAVE_GENERATION);
        }
        synchronized (cache) {
            if (revision != cache.checkRevision()) return generated[cellY];
            FFDVerticalBiome[] cached = cache.predictedColumns.getAndMoveToLast(key);
            if (cached != null) return cached[cellY];
            cache.predictedColumns.put(key, generated);
            if (cache.predictedColumns.size() > MAX_PREDICTED_COLUMNS) cache.predictedColumns.removeFirst();
        }
        return generated[cellY];
    }

    public FFDVerticalBiome sampleNoiseBiome(int quartX, int quartY, int quartZ) {
        return sampleAtBlock(quartX * FFDVerticalBiomeData.CELL_SIZE,
                quartY * FFDVerticalBiomeData.CELL_SIZE,
                quartZ * FFDVerticalBiomeData.CELL_SIZE, CURRENT_CAVE_GENERATION);
    }

    FFDVerticalBiomeZoomer.Source sampleSearchColumn(int blockX, int blockZ) {
        int baseX = (blockX - 2) >> 2;
        int baseZ = (blockZ - 2) >> 2;
        ColumnClimate[] columns = new ColumnClimate[4];
        return (x, y, z) -> {
            int blockY = y * FFDVerticalBiomeData.CELL_SIZE;
            if (blockY < FFDModernWorldgenData.MIN_Y
                    || blockY >= FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT) {
                return FFDVerticalBiome.NONE;
            }
            int index = ((x - baseX) << 1) + z - baseZ;
            ColumnClimate column = columns[index];
            if (column == null) {
                column = sampleColumnClimate(x * FFDVerticalBiomeData.CELL_SIZE, z * FFDVerticalBiomeData.CELL_SIZE);
                columns[index] = column;
            }
            return sampleAtBlock(x * FFDVerticalBiomeData.CELL_SIZE, blockY,
                    z * FFDVerticalBiomeData.CELL_SIZE, column, CURRENT_CAVE_GENERATION);
        };
    }

    FFDVerticalBiomeData sampleLegacyChunk(int chunkX, int chunkZ) {
        return generateChunk(chunkX, chunkZ, 0);
    }

    public FFDVerticalBiomeData generateChunk(int chunkX, int chunkZ, int caveGeneration) {
        int[] sampled = new int[FFDVerticalBiomeData.ENTRY_COUNT];
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;
        for (int cellX = 0; cellX < FFDVerticalBiomeData.CELLS_X; cellX++) {
            int blockX = startX + cellX * FFDVerticalBiomeData.CELL_SIZE;
            for (int cellZ = 0; cellZ < FFDVerticalBiomeData.CELLS_Z; cellZ++) {
                int blockZ = startZ + cellZ * FFDVerticalBiomeData.CELL_SIZE;
                ColumnClimate climate = sampleColumnClimate(blockX, blockZ);
                for (int cellY = 0; cellY < FFDVerticalBiomeData.CELLS_Y; cellY++) {
                    int blockY = FFDModernWorldgenData.MIN_Y
                            + cellY * FFDVerticalBiomeData.CELL_SIZE;
                    sampled[FFDVerticalBiomeData.index(cellX, cellY, cellZ)] =
                            sampleAtBlock(blockX, blockY, blockZ, climate, caveGeneration).id();
                }
            }
        }
        return new FFDVerticalBiomeData(sampled, caveGeneration);
    }

    public FFDVerticalBiome sampleAtBlock(int blockX, int blockY, int blockZ, int caveGeneration) {
        return sampleAtBlock(blockX, blockY, blockZ, sampleColumnClimate(blockX, blockZ), caveGeneration);
    }

    public FFDVerticalBiome sampleAtBlock(int blockX, int blockY, int blockZ,
                                           ColumnClimate climate, int caveGeneration) {
        if (blockY < FFDModernWorldgenData.MIN_Y
                || blockY >= FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT) {
            return FFDVerticalBiome.NONE;
        }
        climate.blockY = blockY;
        climate.depthSampled = false;
        FFDVerticalBiome selected = climate.surfaceBiome;
        double bestFitness = Double.POSITIVE_INFINITY;
        int priority = Integer.MIN_VALUE;
        for (FFDVerticalBiome biome : FFDVerticalBiome.samplingEntries()) {
            VerticalBiomeDefinition definition = biome.definition();
            if (definition.getCategory() == VerticalBiomeDefinition.Category.NETHER
                    || biome.caveGeneration() > caveGeneration
                    || !biome.isEnabledForNaturalGeneration()) {
                continue;
            }
            double fitness = definition.getSelectionRule().applyAsDouble(climate);
            if (!Double.isFinite(fitness) || fitness < 0.0D) {
                continue;
            }
            double depth = climate.getDepth();
            double surfaceFitness = Math.min(square(depth), square(depth - 1.0D));
            if (fitness < surfaceFitness && (definition.getPriority() > priority
                    || definition.getPriority() == priority && fitness < bestFitness)) {
                bestFitness = fitness;
                priority = definition.getPriority();
                selected = biome;
            }
        }
        return selected;
    }

    public ColumnClimate sampleColumnClimate(int blockX, int blockZ) {
        double temperature = quantize(router.temperature.sample(blockX, 0, blockZ));
        double humidity = quantize(router.vegetation.sample(blockX, 0, blockZ));
        double continentalness = quantize(router.continents.sample(blockX, 0, blockZ));
        double erosion = quantize(router.erosion.sample(blockX, 0, blockZ));
        double weirdness = quantize(router.ridges.sample(blockX, 0, blockZ));
        return new ColumnClimate(blockX, blockZ, temperature, humidity,
                continentalness, erosion, weirdness,
                worldgenData.preliminarySurfaceLevel(blockX, blockZ),
                sampleSurfaceBiome(temperature, humidity, continentalness, erosion, weirdness));
    }

    public static long chunkKey(int chunkX, int chunkZ) {
        return chunkX & 0xFFFFFFFFL | (long) chunkZ << 32;
    }

    public static FFDVerticalBiome sampleSurfaceBiome(double temperature, double humidity,
                                                        double continentalness, double erosion,
                                                        double weirdness) {
        if (continentalness < COAST_START) {
            return FFDVerticalBiome.NONE;
        }

        int temperatureIndex = index(temperature, TEMPERATURE_THRESHOLDS);
        int humidityIndex = index(humidity, HUMIDITY_THRESHOLDS);
        int erosionIndex = index(erosion, EROSION_THRESHOLDS);
        int continentalnessIndex = continentalnessIndex(continentalness);
        Slice slice = slice(weirdness);

        switch (slice) {
            case PEAKS:
                return samplePeaks(temperatureIndex, humidityIndex, continentalnessIndex,
                        erosionIndex, weirdness);
            case HIGH:
                return sampleHigh(temperatureIndex, humidityIndex, continentalnessIndex,
                        erosionIndex, weirdness);
            case MID:
                return sampleMid(temperatureIndex, humidityIndex, continentalnessIndex,
                        erosionIndex, weirdness);
            case LOW:
                return sampleLow(temperatureIndex, humidityIndex, continentalnessIndex,
                        erosionIndex, weirdness);
            default:
                return FFDVerticalBiome.NONE;
        }
    }

    public static FFDVerticalBiome samplePeaks(int temperature, int humidity,
                                                 int continentalness, int erosion,
                                                 double weirdness) {
        if (erosion == 0) {
            return pickPeak(temperature, weirdness);
        }
        if (erosion == 1) {
            return continentalness >= Continentalness.MID.ordinal()
                    ? pickPeak(temperature, weirdness)
                    : temperature == 0 ? pickSlope(temperature, humidity, weirdness)
                    : FFDVerticalBiome.NONE;
        }
        if (erosion == 2 && continentalness >= Continentalness.MID.ordinal()
                || erosion == 3 && continentalness == Continentalness.FAR.ordinal()) {
            return pickPlateau(temperature, humidity, weirdness);
        }
        return FFDVerticalBiome.NONE;
    }

    public static FFDVerticalBiome sampleHigh(int temperature, int humidity,
                                                int continentalness, int erosion,
                                                double weirdness) {
        if (erosion == 0) {
            if (continentalness == Continentalness.NEAR.ordinal()) {
                return pickSlope(temperature, humidity, weirdness);
            }
            if (continentalness >= Continentalness.MID.ordinal()) {
                return pickPeak(temperature, weirdness);
            }
        } else if (erosion == 1) {
            if (continentalness == Continentalness.NEAR.ordinal() && temperature == 0
                    || continentalness >= Continentalness.MID.ordinal()) {
                return pickSlope(temperature, humidity, weirdness);
            }
        } else if (erosion == 2 && continentalness >= Continentalness.MID.ordinal()
                || erosion == 3 && continentalness == Continentalness.FAR.ordinal()) {
            return pickPlateau(temperature, humidity, weirdness);
        }
        return FFDVerticalBiome.NONE;
    }

    public static FFDVerticalBiome sampleMid(int temperature, int humidity,
                                               int continentalness, int erosion,
                                               double weirdness) {
        if (erosion == 0 && continentalness >= Continentalness.NEAR.ordinal()) {
            return pickSlope(temperature, humidity, weirdness);
        }
        if (erosion == 1) {
            if (temperature == 0 && continentalness >= Continentalness.NEAR.ordinal()) {
                return pickSlope(temperature, humidity, weirdness);
            }
            if (continentalness == Continentalness.FAR.ordinal()) {
                return pickPlateau(temperature, humidity, weirdness);
            }
        }
        if (erosion == 2 && continentalness == Continentalness.FAR.ordinal()) {
            return pickPlateau(temperature, humidity, weirdness);
        }
        return FFDVerticalBiome.NONE;
    }

    public static FFDVerticalBiome sampleLow(int temperature, int humidity,
                                               int continentalness, int erosion,
                                               double weirdness) {
        return temperature == 0 && erosion <= 1
                && continentalness >= Continentalness.MID.ordinal()
                ? pickSlope(temperature, humidity, weirdness)
                : FFDVerticalBiome.NONE;
    }

    public static FFDVerticalBiome pickPeak(int temperature, double weirdness) {
        if (temperature <= 2) {
            return weirdness < 0.0D
                    ? FFDVerticalBiome.JAGGED_PEAKS : FFDVerticalBiome.FROZEN_PEAKS;
        }
        return temperature == 3 ? FFDVerticalBiome.STONY_PEAKS : FFDVerticalBiome.NONE;
    }

    public static FFDVerticalBiome pickSlope(int temperature, int humidity,
                                               double weirdness) {
        if (temperature >= 3) {
            return pickPlateau(temperature, humidity, weirdness);
        }
        return humidity <= 1
                ? FFDVerticalBiome.SNOWY_SLOPES : FFDVerticalBiome.GROVE;
    }

    public static FFDVerticalBiome pickPlateau(int temperature, int humidity,
                                                 double weirdness) {
        if (weirdness < 0.0D) {
            if (temperature == 1 && humidity <= 1
                    || temperature == 2 && humidity <= 3) {
                return FFDVerticalBiome.MEADOW;
            }
        } else if (temperature == 1 && humidity >= 1 && humidity <= 3) {
            return FFDVerticalBiome.MEADOW;
        }
        return FFDVerticalBiome.NONE;
    }

    public static int index(double value, double[] thresholds) {
        for (int index = 0; index < thresholds.length; index++) {
            if (value < thresholds[index]) {
                return index;
            }
        }
        return thresholds.length;
    }

    public static int continentalnessIndex(double continentalness) {
        if (continentalness < NEAR_INLAND_START) {
            return Continentalness.COAST.ordinal();
        }
        if (continentalness < MID_INLAND_START) {
            return Continentalness.NEAR.ordinal();
        }
        if (continentalness < FAR_INLAND_START) {
            return Continentalness.MID.ordinal();
        }
        return Continentalness.FAR.ordinal();
    }

    public static Slice slice(double weirdness) {
        double absolute = Math.abs(weirdness);
        if (absolute < VALLEY_END) {
            return Slice.VALLEY;
        }
        if (absolute < LOW_END) {
            return Slice.LOW;
        }
        if (absolute < MID_END || absolute >= OUTER_HIGH_END) {
            return Slice.MID;
        }
        if (absolute < HIGH_END || absolute >= PEAK_END) {
            return Slice.HIGH;
        }
        return Slice.PEAKS;
    }

    public static double square(double value) {
        return value * value;
    }

    public double sampleDepth(int blockX, double blockY, int blockZ) {
        int lowerY = (int) Math.floor(blockY);
        int upperY = Math.min(lowerY + 1,
                FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT - 1);
        double lower = router.depth.sample(blockX, lowerY, blockZ);
        if (upperY == lowerY) {
            return lower;
        }
        double upper = router.depth.sample(blockX, upperY, blockZ);
        return lower + (blockY - lowerY) * (upper - lower);
    }

    public static double quantize(double value) {
        return (long) ((float) value * 10000.0F) / 10000.0D;
    }

    private final class ColumnClimate implements VerticalBiomeSample {
        private final int blockX;
        private final int blockZ;
        private final double temperature;
        private final double humidity;
        private final double continentalness;
        private final double erosion;
        private final double weirdness;
        private final int surfaceY;
        private final FFDVerticalBiome surfaceBiome;
        private int blockY;
        private boolean depthSampled;
        private double depth;

        private ColumnClimate(int blockX, int blockZ, double temperature,
                              double humidity, double continentalness,
                              double erosion, double weirdness, int surfaceY,
                              FFDVerticalBiome surfaceBiome) {
            this.blockX = blockX;
            this.blockZ = blockZ;
            this.temperature = temperature;
            this.humidity = humidity;
            this.continentalness = continentalness;
            this.erosion = erosion;
            this.weirdness = weirdness;
            this.surfaceY = surfaceY;
            this.surfaceBiome = surfaceBiome;
        }

        @Override
        public long getWorldSeed() { return worldgenData.worldSeed(); }

        @Override
        public int getX() { return blockX; }

        @Override
        public int getY() { return blockY; }

        @Override
        public int getZ() { return blockZ; }

        @Override
        public int getSurfaceY() { return surfaceY; }

        @Override
        public double getTemperature() { return temperature; }

        @Override
        public double getHumidity() { return humidity; }

        @Override
        public double getContinentalness() { return continentalness; }

        @Override
        public double getErosion() { return erosion; }

        @Override
        public double getWeirdness() { return weirdness; }

        @Override
        public double getDepth() {
            if (!depthSampled) {
                depth = quantize(sampleDepth(blockX, blockY, blockZ));
                depthSampled = true;
            }
            return depth;
        }
    }

    private enum Continentalness {
        COAST,
        NEAR,
        MID,
        FAR
    }

    private enum Slice {
        VALLEY,
        LOW,
        MID,
        HIGH,
        PEAKS
    }
}
