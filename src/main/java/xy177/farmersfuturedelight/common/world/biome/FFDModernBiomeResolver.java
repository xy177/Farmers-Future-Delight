package xy177.farmersfuturedelight.common.world.biome;

import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.init.Biomes;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import xy177.farmersfuturedelight.common.biome.BiomeModernOcean;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.world.terrain.FFDNoiseRouter;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class FFDModernBiomeResolver {
    private static final int SAMPLE_STEP = FFDModernWorldgenData.CELL_WIDTH;
    private static final int MAX_CACHE_ENTRIES = 32768;
    private static final Map<Biome, Set<BiomeDictionary.Type>> BIOME_TYPES = new ConcurrentHashMap<>();
    private static final int[] COAST_CHECK_OFFSETS = {
            -32, 0, 32, 0, 0, -32, 0, 32,
            -24, -24, -24, 24, 24, -24, 24, 24
    };

    private final FFDModernWorldgenData data;
    private final FFDNoiseRouter router;
    private final long zoomSeed;
    private final boolean stableTies;
    private volatile Sample lastSample;
    private final Long2ObjectLinkedOpenHashMap<Sample> cache;
    private final FFDVerticalBiomeSampler.Cache terrain;
    private final FuzzySampler workerZoom;

    public FFDModernBiomeResolver(FFDModernWorldgenData data) {
        this(data, 0L);
    }

    public FFDModernBiomeResolver(FFDModernWorldgenData data, long worldSeed) {
        this(data, worldSeed, false);
    }

    public FFDModernBiomeResolver(FFDModernWorldgenData data, long worldSeed, boolean stableTies) {
        this.data = data;
        this.stableTies = stableTies;
        router = data.router();
        zoomSeed = FFDVerticalBiomeZoomer.obfuscateSeed(worldSeed);
        cache = new Long2ObjectLinkedOpenHashMap<>();
        terrain = null;
        workerZoom = null;
    }

    // Only a worker with exclusive use of the noise graph may reuse the zoom cursor.
    // Legacy providers retain their own LRU since equal-distance choices depend on visit order.
    FFDModernBiomeResolver(FFDModernWorldgenData data, FFDVerticalBiomeSampler.Cache terrain) {
        this.data = data;
        stableTies = true;
        router = data.router();
        zoomSeed = FFDVerticalBiomeZoomer.obfuscateSeed(data.worldSeed());
        cache = null;
        this.terrain = terrain;
        workerZoom = new FuzzySampler();
    }

    public static long key(int x, int z) {
        return HashCommon.mix(packed(x, z));
    }

    static long packed(int x, int z) {
        return (x & 0xFFFFFFFFL) | (long) z << 32;
    }

    public Sample sampleFuzzy(int blockX, int blockZ) {
        if (workerZoom != null) return workerZoom.sampleFuzzy(blockX, blockZ);
        long quart = FFDVerticalBiomeZoomer.nearestQuartXZ(
            zoomSeed, blockX, FFDModernWorldgenData.SEA_LEVEL, blockZ);
        int quartX = (int) (quart >> 32);
        int quartZ = (int) quart;
        return sample(quartX * SAMPLE_STEP, quartZ * SAMPLE_STEP);
    }

    public boolean hasStableTies() {
        return stableTies;
    }

    public Sample sample(int blockX, int blockZ) {
        int x = Math.floorDiv(blockX, SAMPLE_STEP) * SAMPLE_STEP;
        int z = Math.floorDiv(blockZ, SAMPLE_STEP) * SAMPLE_STEP;
        if (terrain != null) {
            FFDVerticalBiomeSampler.ClimatePoint point = terrain.climate(router, x, z);
            Sample result = point.surface;
            if (result == null) {
                result = resolve(x, z, point.temperature, point.humidity, point.continents, point.erosion, point.ridges);
                point.surface = result;
            }
            return result;
        }
        Sample recent = lastSample;
        if (recent != null && recent.sampleX == x && recent.sampleZ == z) return recent;
        long key = packed(x, z);
        synchronized (cache) {
            Sample cached = cache.getAndMoveToLast(key);
            if (cached != null) {
                lastSample = cached;
                return cached;
            }
        }

        Sample created = resolve(x, z, router.temperature.sample(x, 0, z),
            router.vegetation.sample(x, 0, z), router.continents.sample(x, 0, z),
            router.erosion.sample(x, 0, z), router.ridges.sample(x, 0, z));
        synchronized (cache) {
            Sample cached = cache.getAndMoveToLast(key);
            if (cached != null) {
                lastSample = cached;
                return cached;
            }
            cache.put(key, created);
            if (cache.size() > MAX_CACHE_ENTRIES) cache.removeFirst();
            lastSample = created;
        }
        return created;
    }

    private Sample resolve(int x, int z, double rawTemperature, double rawHumidity, double rawContinents,
                           double rawErosion, double rawRidges) {
        long temperatureValue = FFDModernSurfaceBiomeMap.quantize(rawTemperature);
        long humidityValue = FFDModernSurfaceBiomeMap.quantize(rawHumidity);
        long continentalnessValue = FFDModernSurfaceBiomeMap.quantize(rawContinents);
        long erosionValue = FFDModernSurfaceBiomeMap.quantize(rawErosion);
        long weirdnessValue = FFDModernSurfaceBiomeMap.quantizeWeirdness(rawRidges);
        double temperature = FFDModernSurfaceBiomeMap.unquantize(temperatureValue);
        double humidity = FFDModernSurfaceBiomeMap.unquantize(humidityValue);
        double continentalness = FFDModernSurfaceBiomeMap.unquantize(continentalnessValue);
        double erosion = FFDModernSurfaceBiomeMap.unquantize(erosionValue);
        double weirdness = FFDModernSurfaceBiomeMap.unquantize(weirdnessValue);
        ModernBiome biome = FFDModernSurfaceBiomeMap.select(
                temperatureValue, humidityValue, continentalnessValue, erosionValue, weirdnessValue, stableTies);
        if (biome.isCoast() && !isValidCoast(x, z, biome)) {
            long inlandContinentalness = Math.max(continentalnessValue,
                    FFDModernSurfaceBiomeMap.quantize(0.03D));
            biome = FFDModernSurfaceBiomeMap.select(temperatureValue, humidityValue,
                    inlandContinentalness, erosionValue, weirdnessValue, stableTies);
        }
        TerrainRole role = roleFor(biome);
        return new Sample(temperature, humidity, continentalness, erosion, weirdness,
                biome, role, x, z);
    }

    public Biome resolveLegacy(Sample sample, Biome candidate) {
        Biome modern = FFDBiomes.forModernBiome(sample.biome);
        if (modern instanceof BiomeModernOcean) {
            if (candidate != null && !(candidate instanceof BiomeModernOcean)
                    && candidate != Biomes.OCEAN && candidate != Biomes.DEEP_OCEAN
                    && candidate != Biomes.FROZEN_OCEAN && isCompatible(sample, candidate)) {
                return candidate;
            }
            return modern;
        }
        if (modern != null) {
            return isIceAndFireGlacier(candidate) && isCompatible(sample, candidate)
                    ? candidate : modern;
        }
        if (candidate != null && isCompatible(sample, candidate)) {
            return resolveTaigaVariant(sample, candidate);
        }
        return sample.fallbackBiome();
    }

    public static Biome resolveTaigaVariant(Sample sample, Biome candidate) {
        boolean giant = candidate == Biomes.REDWOOD_TAIGA
                || candidate == Biomes.REDWOOD_TAIGA_HILLS
                || candidate == Biomes.MUTATED_REDWOOD_TAIGA
                || candidate == Biomes.MUTATED_REDWOOD_TAIGA_HILLS;
        boolean ordinary = candidate == Biomes.TAIGA || candidate == Biomes.TAIGA_HILLS
                || candidate == Biomes.MUTATED_TAIGA || candidate == Biomes.COLD_TAIGA
                || candidate == Biomes.COLD_TAIGA_HILLS || candidate == Biomes.MUTATED_TAIGA_COLD;
        boolean oldGrowth = sample.biome == ModernBiome.OLD_GROWTH_PINE_TAIGA
                || sample.biome == ModernBiome.OLD_GROWTH_SPRUCE_TAIGA;
        if (!giant && !ordinary && (!oldGrowth || candidate.getRegistryName() == null
                || !"minecraft".equals(candidate.getRegistryName().getResourceDomain()))) {
            return candidate;
        }
        boolean hills = candidate == Biomes.TAIGA_HILLS || candidate == Biomes.COLD_TAIGA_HILLS
                || candidate == Biomes.REDWOOD_TAIGA_HILLS
                || candidate == Biomes.MUTATED_REDWOOD_TAIGA_HILLS;
        switch (sample.biome) {
            case OLD_GROWTH_PINE_TAIGA:
                return hills ? Biomes.REDWOOD_TAIGA_HILLS : Biomes.REDWOOD_TAIGA;
            case OLD_GROWTH_SPRUCE_TAIGA:
                return hills ? Biomes.MUTATED_REDWOOD_TAIGA_HILLS : Biomes.MUTATED_REDWOOD_TAIGA;
            case TAIGA:
                return giant ? hills ? Biomes.TAIGA_HILLS : Biomes.TAIGA : candidate;
            case SNOWY_TAIGA:
                return giant ? hills ? Biomes.COLD_TAIGA_HILLS : Biomes.COLD_TAIGA : candidate;
            default:
                return candidate;
        }
    }

    public static boolean isIceAndFireGlacier(Biome biome) {
        if (biome == null || biome.getRegistryName() == null) {
            return false;
        }
        return "iceandfire".equals(biome.getRegistryName().getResourceDomain())
                && "glacier".equalsIgnoreCase(biome.getRegistryName().getResourcePath());
    }

    public boolean matches(Sample sample, String target) {
        String normalized = target.indexOf(':') >= 0 ? target : "minecraft:" + target;
        if (normalized.equals(sample.biome.id)) {
            return true;
        }
        switch (normalized) {
            case "minecraft:ocean":
                return sample.role == TerrainRole.OCEAN || sample.role == TerrainRole.DEEP_OCEAN;
            case "minecraft:river":
                return sample.role == TerrainRole.RIVER && !sample.biome.id.endsWith("frozen_river");
            case "minecraft:frozen_river":
                return sample.biome == ModernBiome.FROZEN_RIVER;
            case "minecraft:beach":
                return sample.biome == ModernBiome.BEACH;
        }
        return false;
    }

    public static TerrainRole roleOf(Biome biome) {
        if (biome == null) {
            return TerrainRole.LAND;
        }
        if (biome == Biomes.MUSHROOM_ISLAND || biome == Biomes.MUSHROOM_ISLAND_SHORE) {
            return TerrainRole.MUSHROOM;
        }
        Set<BiomeDictionary.Type> types = biomeTypes(biome);
        if (types.contains(BiomeDictionary.Type.MUSHROOM)) {
            return TerrainRole.MUSHROOM;
        }
        if (types.contains(BiomeDictionary.Type.OCEAN)) {
            return TerrainRole.OCEAN;
        }
        if (types.contains(BiomeDictionary.Type.RIVER)) {
            return TerrainRole.RIVER;
        }
        if (types.contains(BiomeDictionary.Type.BEACH)) {
            return TerrainRole.COAST;
        }
        if (types.contains(BiomeDictionary.Type.SWAMP)) {
            return TerrainRole.SWAMP;
        }
        return TerrainRole.LAND;
    }

    static Set<BiomeDictionary.Type> biomeTypes(Biome biome) {
        return BIOME_TYPES.computeIfAbsent(biome, BiomeDictionary::getTypes);
    }

    static boolean isCompatible(Sample sample, Biome candidate) {
        TerrainRole candidateRole = roleOf(candidate);
        if (sample.role == TerrainRole.MUSHROOM) {
            if (candidateRole != TerrainRole.MUSHROOM) {
                return false;
            }
        } else if (sample.role == TerrainRole.DEEP_OCEAN || sample.role == TerrainRole.OCEAN) {
            if (candidateRole != TerrainRole.OCEAN) {
                return false;
            }
        } else if (sample.role == TerrainRole.RIVER) {
            if (candidateRole != TerrainRole.RIVER) {
                return false;
            }
        } else if (sample.role == TerrainRole.COAST) {
            boolean sandy = biomeTypes(candidate).contains(BiomeDictionary.Type.SANDY);
            if (candidateRole != TerrainRole.COAST
                    && !(sample.biome == ModernBiome.DESERT && sandy)) {
                return false;
            }
        } else if (sample.role == TerrainRole.SWAMP) {
            if (candidateRole != TerrainRole.SWAMP) {
                return false;
            }
        } else if (candidateRole != TerrainRole.LAND) {
            return false;
        }

        if (!isIceAndFireGlacier(candidate)
                && !FFDBiomeCandidateSelector.hasCompatibleFamily(sample, candidate)) {
            return false;
        }

        if ((sample.biome == ModernBiome.FROZEN_OCEAN
                || sample.biome == ModernBiome.DEEP_FROZEN_OCEAN)
                && !biomeTypes(candidate).contains(BiomeDictionary.Type.COLD)
                && !biomeTypes(candidate).contains(BiomeDictionary.Type.SNOWY)) {
            return false;
        }

        int candidateTemperature = candidateTemperatureBand(candidate);
        int modernTemperature = temperatureBand(sample.temperature);
        return Math.abs(candidateTemperature - modernTemperature) <= 1;
    }

    public boolean isValidCoast(int x, int z, ModernBiome biome) {
        int maximumSurface = FFDModernWorldgenData.SEA_LEVEL
                + (biome == ModernBiome.STONY_SHORE ? 20 : 8);
        if (data.preliminarySurfaceLevel(x, z) > maximumSurface) {
            return false;
        }
        for (int index = 0; index < COAST_CHECK_OFFSETS.length; index += 2) {
            if (router.continents.sample(x + COAST_CHECK_OFFSETS[index], 0,
                    z + COAST_CHECK_OFFSETS[index + 1]) <= -0.19D) {
                return true;
            }
        }
        return false;
    }

    public static TerrainRole roleFor(ModernBiome biome) {
        if (biome == ModernBiome.MUSHROOM_FIELDS) {
            return TerrainRole.MUSHROOM;
        }
        if (biome.isDeepOcean()) {
            return TerrainRole.DEEP_OCEAN;
        }
        if (biome.isOcean()) {
            return TerrainRole.OCEAN;
        }
        if (biome.isRiver()) {
            return TerrainRole.RIVER;
        }
        if (biome.isSwamp()) {
            return TerrainRole.SWAMP;
        }
        if (biome.isCoast()) {
            return TerrainRole.COAST;
        }
        return TerrainRole.LAND;
    }

    static int temperatureBand(double value) {
        return index(value, new double[] {-0.45D, -0.15D, 0.2D, 0.55D});
    }

    static int candidateTemperatureBand(Biome biome) {
        Set<BiomeDictionary.Type> types = biomeTypes(biome);
        if (types.contains(BiomeDictionary.Type.SNOWY)) {
            return 0;
        }
        if (types.contains(BiomeDictionary.Type.COLD)) {
            return 1;
        }
        boolean hot = types.contains(BiomeDictionary.Type.HOT);
        boolean dry = types.contains(BiomeDictionary.Type.DRY)
                || types.contains(BiomeDictionary.Type.SANDY);
        if (hot && dry) {
            return 4;
        }
        if (hot) {
            return 3;
        }
        float temperature = biome.getDefaultTemperature();
        if (temperature < 0.15F) {
            return 0;
        }
        if (temperature < 0.4F) {
            return 1;
        }
        if (temperature < 1.0F) {
            return 2;
        }
        return temperature < 1.5F ? 3 : 4;
    }

    public static int index(double value, double[] thresholds) {
        for (int i = 0; i < thresholds.length; i++) {
            if (value < thresholds[i]) {
                return i;
            }
        }
        return thresholds.length;
    }

    public FuzzySampler fuzzySampler() {
        return new FuzzySampler();
    }

    public static final class Sample {
        public final double temperature;
        public final double humidity;
        public final double continentalness;
        public final double erosion;
        public final double weirdness;
        public final ModernBiome biome;
        public final TerrainRole role;
        public final int sampleX;
        public final int sampleZ;

        private Sample(double temperature, double humidity, double continentalness,
                       double erosion, double weirdness, ModernBiome biome, TerrainRole role,
                       int sampleX, int sampleZ) {
            this.temperature = temperature;
            this.humidity = humidity;
            this.continentalness = continentalness;
            this.erosion = erosion;
            this.weirdness = weirdness;
            this.biome = biome;
            this.role = role;
            this.sampleX = sampleX;
            this.sampleZ = sampleZ;
        }

        public String modernId() {
            return biome.id;
        }

        public static Sample readFrozen(DataInput in) throws IOException {
            ModernBiome biome = ModernBiome.valueOf(in.readUTF());
            int x = in.readInt(), z = in.readInt();
            double temperature = in.readDouble(), humidity = in.readDouble(), continentalness = in.readDouble();
            double erosion = in.readDouble(), weirdness = in.readDouble();
            if (!Double.isFinite(temperature) || !Double.isFinite(humidity) || !Double.isFinite(continentalness)
                    || !Double.isFinite(erosion) || !Double.isFinite(weirdness)) {
                throw new IOException("Non-finite surface climate");
            }
            return new Sample(temperature, humidity, continentalness, erosion, weirdness, biome, roleFor(biome), x, z);
        }

        public void writeFrozen(DataOutput out) throws IOException {
            out.writeUTF(biome.name());
            out.writeInt(sampleX);
            out.writeInt(sampleZ);
            out.writeDouble(temperature);
            out.writeDouble(humidity);
            out.writeDouble(continentalness);
            out.writeDouble(erosion);
            out.writeDouble(weirdness);
        }

        public Biome fallbackBiome() {
            switch (biome) {
                case MUSHROOM_FIELDS: return Biomes.MUSHROOM_ISLAND;
                case DEEP_FROZEN_OCEAN:
                case FROZEN_OCEAN:
                case COLD_OCEAN:
                    return Biomes.FROZEN_OCEAN;
                case DEEP_COLD_OCEAN:
                case DEEP_OCEAN:
                case DEEP_LUKEWARM_OCEAN:
                case WARM_OCEAN: return Biomes.DEEP_OCEAN;
                case OCEAN:
                case LUKEWARM_OCEAN: return Biomes.OCEAN;
                case SNOWY_PLAINS:
                case ICE_SPIKES: return Biomes.ICE_PLAINS;
                case SNOWY_TAIGA: return Biomes.COLD_TAIGA;
                case TAIGA: return Biomes.TAIGA;
                case OLD_GROWTH_SPRUCE_TAIGA: return Biomes.MUTATED_REDWOOD_TAIGA;
                case OLD_GROWTH_PINE_TAIGA: return Biomes.REDWOOD_TAIGA;
                case FOREST:
                case FLOWER_FOREST:
                case DAPPLED_FOREST:
                case BIRCH_FOREST:
                case OLD_GROWTH_BIRCH_FOREST:
                case CHERRY_GROVE: return Biomes.FOREST;
                case DARK_FOREST:
                case PALE_GARDEN: return Biomes.ROOFED_FOREST;
                case SAVANNA:
                case WINDSWEPT_SAVANNA: return Biomes.SAVANNA;
                case SAVANNA_PLATEAU: return Biomes.SAVANNA_PLATEAU;
                case JUNGLE:
                case SPARSE_JUNGLE:
                case BAMBOO_JUNGLE: return Biomes.JUNGLE;
                case DESERT: return Biomes.DESERT;
                case BADLANDS:
                case ERODED_BADLANDS: return Biomes.MESA;
                case WOODED_BADLANDS: return Biomes.MESA_ROCK;
                case STONY_SHORE: return Biomes.STONE_BEACH;
                case SWAMP:
                case MANGROVE_SWAMP: return Biomes.SWAMPLAND;
                case BEACH: return Biomes.BEACH;
                case SNOWY_BEACH: return Biomes.COLD_BEACH;
                case FROZEN_RIVER: return Biomes.FROZEN_RIVER;
                case RIVER: return Biomes.RIVER;
                case JAGGED_PEAKS:
                case STONY_PEAKS:
                case WINDSWEPT_GRAVELLY_HILLS:
                case WINDSWEPT_HILLS:
                case WINDSWEPT_FOREST: return Biomes.EXTREME_HILLS;
                case FROZEN_PEAKS:
                case GROVE:
                case SNOWY_SLOPES:
                case MEADOW: return Biomes.ICE_MOUNTAINS;
                case PLAINS:
                case SUNFLOWER_PLAINS:
                default: return Biomes.PLAINS;
            }
        }
    }

    public enum TerrainRole {
        MUSHROOM, DEEP_OCEAN, OCEAN, RIVER, COAST, SWAMP, LAND
    }

    public enum ModernBiome {
        MUSHROOM_FIELDS("minecraft:mushroom_fields"),
        DEEP_FROZEN_OCEAN("minecraft:deep_frozen_ocean"),
        DEEP_COLD_OCEAN("minecraft:deep_cold_ocean"),
        DEEP_OCEAN("minecraft:deep_ocean"),
        DEEP_LUKEWARM_OCEAN("minecraft:deep_lukewarm_ocean"),
        WARM_OCEAN("minecraft:warm_ocean"),
        FROZEN_OCEAN("minecraft:frozen_ocean"),
        COLD_OCEAN("minecraft:cold_ocean"),
        OCEAN("minecraft:ocean"),
        LUKEWARM_OCEAN("minecraft:lukewarm_ocean"),
        SNOWY_PLAINS("minecraft:snowy_plains"),
        SNOWY_TAIGA("minecraft:snowy_taiga"),
        TAIGA("minecraft:taiga"),
        PLAINS("minecraft:plains"),
        FOREST("minecraft:forest"),
        OLD_GROWTH_SPRUCE_TAIGA("minecraft:old_growth_spruce_taiga"),
        FLOWER_FOREST("minecraft:flower_forest"),
        BIRCH_FOREST("minecraft:birch_forest"),
        DARK_FOREST("minecraft:dark_forest"),
        SAVANNA("minecraft:savanna"),
        JUNGLE("minecraft:jungle"),
        DESERT("minecraft:desert"),
        ICE_SPIKES("minecraft:ice_spikes"),
        DAPPLED_FOREST("minecraft:dappled_forest"),
        OLD_GROWTH_PINE_TAIGA("minecraft:old_growth_pine_taiga"),
        SUNFLOWER_PLAINS("minecraft:sunflower_plains"),
        OLD_GROWTH_BIRCH_FOREST("minecraft:old_growth_birch_forest"),
        SPARSE_JUNGLE("minecraft:sparse_jungle"),
        BAMBOO_JUNGLE("minecraft:bamboo_jungle"),
        MEADOW("minecraft:meadow"),
        PALE_GARDEN("minecraft:pale_garden"),
        SAVANNA_PLATEAU("minecraft:savanna_plateau"),
        BADLANDS("minecraft:badlands"),
        WOODED_BADLANDS("minecraft:wooded_badlands"),
        CHERRY_GROVE("minecraft:cherry_grove"),
        ERODED_BADLANDS("minecraft:eroded_badlands"),
        WINDSWEPT_GRAVELLY_HILLS("minecraft:windswept_gravelly_hills"),
        WINDSWEPT_HILLS("minecraft:windswept_hills"),
        WINDSWEPT_FOREST("minecraft:windswept_forest"),
        STONY_SHORE("minecraft:stony_shore"),
        SWAMP("minecraft:swamp"),
        MANGROVE_SWAMP("minecraft:mangrove_swamp"),
        BEACH("minecraft:beach"),
        SNOWY_BEACH("minecraft:snowy_beach"),
        WINDSWEPT_SAVANNA("minecraft:windswept_savanna"),
        FROZEN_RIVER("minecraft:frozen_river"),
        RIVER("minecraft:river"),
        JAGGED_PEAKS("minecraft:jagged_peaks"),
        FROZEN_PEAKS("minecraft:frozen_peaks"),
        STONY_PEAKS("minecraft:stony_peaks"),
        GROVE("minecraft:grove"),
        SNOWY_SLOPES("minecraft:snowy_slopes");

        private final String id;

        ModernBiome(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }

        public boolean isOcean() {
            return name().contains("OCEAN") && !isDeepOcean();
        }

        public boolean isDeepOcean() {
            return name().startsWith("DEEP_");
        }

        public boolean isRiver() {
            return this == RIVER || this == FROZEN_RIVER;
        }

        public boolean isSwamp() {
            return this == SWAMP || this == MANGROVE_SWAMP;
        }

        public boolean isCoast() {
            return this == BEACH || this == SNOWY_BEACH || this == STONY_SHORE;
        }
    }

    public final class FuzzySampler {
        private final long[] columns = new long[64];
        private final Sample[] resolved = terrain == null ? null : new Sample[64];
        private final double[] fiddleX = new double[128];
        private final double[] fiddleZ = new double[128];
        private final double[] distanceY = new double[128];

        private FuzzySampler() {
        }

        public Sample sampleFuzzy(int blockX, int blockZ) {
            int offsetX = blockX - 2;
            int offsetZ = blockZ - 2;
            int parentX = offsetX >> 2;
            int parentZ = offsetZ >> 2;
            double fractionX = (offsetX & 3) * 0.25D;
            double fractionZ = (offsetZ & 3) * 0.25D;
            int nearest = 0;
            double min = Double.POSITIVE_INFINITY;
            for (int corner = 0; corner < 8; corner++) {
                int dx = corner >> 2;
                int dz = corner & 1;
                int x = parentX + dx;
                int z = parentZ + dz;
                int slot = (x & 7) | ((z & 7) << 3);
                long tag = packed(x, z) ^ Long.MIN_VALUE;
                if (columns[slot] != tag) {
                    prepare(slot, x, z);
                    columns[slot] = tag;
                    if (resolved != null) resolved[slot] = null;
                }
                int i = (slot << 1) | ((corner >> 1) & 1);
                double distance = FFDVerticalBiomeZoomer.square(fractionZ - dz + fiddleZ[i])
                    + distanceY[i] + FFDVerticalBiomeZoomer.square(fractionX - dx + fiddleX[i]);
                if (distance < min) {
                    nearest = corner;
                    min = distance;
                }
            }
            int x = parentX + (nearest >> 2);
            int z = parentZ + (nearest & 1);
            if (resolved == null) return sample(x * SAMPLE_STEP, z * SAMPLE_STEP);
            int slot = (x & 7) | ((z & 7) << 3);
            Sample result = resolved[slot];
            if (result == null) resolved[slot] = result = sample(x * SAMPLE_STEP, z * SAMPLE_STEP);
            return result;
        }

        private void prepare(int slot, int x, int z) {
            final int offsetY = FFDModernWorldgenData.SEA_LEVEL - 2;
            for (int dy = 0; dy < 2; dy++) {
                int i = (slot << 1) | dy;
                long random = FFDVerticalBiomeZoomer.cornerRandom(zoomSeed, x, (offsetY >> 2) + dy, z);
                fiddleX[i] = FFDVerticalBiomeZoomer.fiddle(random);
                random = FFDVerticalBiomeZoomer.next(random, zoomSeed);
                distanceY[i] = FFDVerticalBiomeZoomer.square((offsetY & 3) * 0.25D - dy
                    + FFDVerticalBiomeZoomer.fiddle(random));
                random = FFDVerticalBiomeZoomer.next(random, zoomSeed);
                fiddleZ[i] = FFDVerticalBiomeZoomer.fiddle(random);
            }
        }
    }
}
