package xy177.farmersfuturedelight.common.world.biome;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntMaps;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeDesert;
import net.minecraft.world.biome.BiomeHills;
import net.minecraft.world.biome.BiomeJungle;
import net.minecraft.world.biome.BiomeMesa;
import net.minecraft.world.biome.BiomeSavanna;
import net.minecraft.world.biome.BiomeSnow;
import net.minecraft.world.biome.BiomeTaiga;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeManager;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.FFDMapIterators;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeResolver.ModernBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeResolver.Sample;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeResolver.TerrainRole;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

final class FFDBiomeCandidateSelector {
    private static final Family[] FAMILIES = Family.values();
    private static final Logger LOGGER = LogManager.getLogger("FFD Biome Candidates");
    private static final int MAX_CELL_CACHE = 32768;
    private static final int DEFAULT_MODDED_WEIGHT = 3;
    private static final int DEFAULT_SPECIAL_WEIGHT = 10;
    private static final int REGION_SIZE = 1024;
    private static final int REGION_CANDIDATES = 12;
    private static final double REGION_JITTER = 0.72D;
    private static final long REGION_SHAPE_SALT = 0x243F6A8885A308D3L;
    private static final long REGION_SELECTION_SALT = 0x13198A2E03707344L;
    private static final double LEGACY_REGION_SCALE = 640.0D;
    private static final double LEGACY_REGION_DETAIL_SCALE = 160.0D;
    private static final double LEGACY_REGION_DETAIL_STRENGTH = 0.25D;
    private static final double LEGACY_REGION_VARIATION = 0.22D;
    private static final double WEIGHT_INFLUENCE = 0.045D;
    private static final double FALLBACK_BONUS = 0.12D;
    private static final double VANILLA_MUTATION_CHANCE = 1.0D / 29.0D;
    private static final double VANILLA_HILLS_CHANCE = 1.0D / 3.0D;
    private static final int VANILLA_VARIANT_REGION_SIZE = 128;
    private static final long VANILLA_VARIANT_SALT = 0xA4093822299F31D0L;
    private static final long VANILLA_MUTATION_SALT = 0x082EFA98EC4E6C89L;
    private static final Map<Biome, Family> BIOME_FAMILIES = new ConcurrentHashMap<>();

    private static final double[] TEMPERATURE_MIN = {
            -1.0D, -0.45D, -0.15D, 0.2D, 0.55D
    };
    private static final double[] TEMPERATURE_MAX = {
            -0.45D, -0.15D, 0.2D, 0.55D, 1.0D
    };
    private static final double[] HUMIDITY_MIN = {
            -1.0D, -0.35D, -0.1D, 0.1D, 0.3D
    };
    private static final double[] HUMIDITY_MAX = {
            -0.35D, -0.1D, 0.1D, 0.3D, 1.0D
    };

    private final long seed;
    private final boolean biomesOPlentyLoaded;
    private final EnumMap<Family, ObjectArrayList<Entry>> entriesByFamily;
    private final List<Biome> spawnBiomes;
    private final Entry iceAndFireGlacier;
    private final double iceAndFireGlacierShare;
    private final ThreadLocal<CandidateScratch> candidateScratch =
        ThreadLocal.withInitial(CandidateScratch::new);
    private final Long2ObjectLinkedOpenHashMap<Biome> cellCache =
        new Long2ObjectLinkedOpenHashMap<>(MAX_CELL_CACHE);

    FFDBiomeCandidateSelector(long seed) {
        this.seed = seed;
        biomesOPlentyLoaded = Loader.isModLoaded("biomesoplenty");
        List<Entry> entries = loadEntries();
        entriesByFamily = indexFamilies(entries);
        spawnBiomes = buildSpawnBiomes(entries);
        iceAndFireGlacier = findIceAndFireGlacier(entries);
        iceAndFireGlacierShare = sourcePoolShare(
                iceAndFireGlacier == null ? null : iceAndFireGlacier.biome);
        LOGGER.info("Loaded {} unified climate-biome candidates for ffd_cac", entries.size());
    }

    private static EnumMap<Family, ObjectArrayList<Entry>> indexFamilies(List<Entry> entries) {
        EnumMap<Family, ObjectArrayList<Entry>> index = new EnumMap<>(Family.class);
        for (Family family : FAMILIES) {
            index.put(family, new ObjectArrayList<>());
        }
        Object[] entryArray = entries instanceof ObjectArrayList ? ((ObjectArrayList<?>) entries).elements() : null;
        int entryCount = entries.size();
        for (int entryIndex = 0; entryIndex < entryCount; entryIndex++) {
            Entry entry = entryArray == null ? entries.get(entryIndex) : (Entry) entryArray[entryIndex];
            for (Family target : FAMILIES) {
                if (entry.profile.glacier || target.accepts(entry.profile.family)) {
                    index.get(target).add(entry);
                }
            }
        }
        return index;
    }

    void clearCache() {
        synchronized (cellCache) {
            cellCache.clear();
        }
    }

    List<Biome> spawnBiomes() {
        return spawnBiomes;
    }

    public static List<Entry> loadEntries() {
        Object2IntLinkedOpenHashMap<Biome> weights = new Object2IntLinkedOpenHashMap<>();
        for (BiomeManager.BiomeType type : BiomeManager.BiomeType.values()) {
            for (BiomeManager.BiomeEntry entry : BiomeManager.getBiomes(type)) {
                mergeWeight(weights, entry.biome, entry.itemWeight);
            }
        }
        for (Biome biome : BiomeManager.oceanBiomes) {
            mergeWeight(weights, biome, DEFAULT_SPECIAL_WEIGHT);
        }

        Object2IntMap<Biome> bopWeights = loadBiomesOPlentyWeights();
        for (ObjectIterator<Object2IntMap.Entry<Biome>> it = FFDMapIterators.fastIterator(bopWeights); it.hasNext(); ) {
            Object2IntMap.Entry<Biome> entry = it.next();
            mergeWeight(weights, entry.getKey(), entry.getIntValue());
        }
        loadConfiguredCandidates(weights);
        loadVanillaSubBiomeCandidates(weights);

        List<Entry> loaded = new ObjectArrayList<>(weights.size());
        for (ObjectIterator<Object2IntMap.Entry<Biome>> it = weights.object2IntEntrySet().fastIterator(); it.hasNext(); ) {
            Object2IntMap.Entry<Biome> entry = it.next();
            if (isCandidate(entry.getKey()) && entry.getIntValue() > 0) {
                loaded.add(new Entry(entry.getKey(), entry.getIntValue()));
            }
        }
        loaded.sort(Comparator.comparing(Entry::registryName));
        return Collections.unmodifiableList(loaded);
    }

    public static void loadVanillaSubBiomeCandidates(Object2IntMap<Biome> weights) {
        Biome[] hills = {
            Biomes.DESERT_HILLS,
            Biomes.FOREST_HILLS,
            Biomes.TAIGA_HILLS,
            Biomes.EXTREME_HILLS_EDGE,
            Biomes.JUNGLE_HILLS,
            Biomes.BIRCH_FOREST_HILLS,
            Biomes.COLD_TAIGA_HILLS,
            Biomes.REDWOOD_TAIGA_HILLS,
            Biomes.EXTREME_HILLS_WITH_TREES,
            Biomes.SAVANNA_PLATEAU,
            Biomes.ICE_MOUNTAINS
        };
        Biome[] mutations = {
            Biomes.MUTATED_PLAINS,
            Biomes.MUTATED_DESERT,
            Biomes.MUTATED_EXTREME_HILLS,
            Biomes.MUTATED_FOREST,
            Biomes.MUTATED_TAIGA,
            Biomes.MUTATED_SWAMPLAND,
            Biomes.MUTATED_ICE_FLATS,
            Biomes.MUTATED_JUNGLE,
            Biomes.MUTATED_JUNGLE_EDGE,
            Biomes.MUTATED_BIRCH_FOREST,
            Biomes.MUTATED_BIRCH_FOREST_HILLS,
            Biomes.MUTATED_ROOFED_FOREST,
            Biomes.MUTATED_TAIGA_COLD,
            Biomes.MUTATED_REDWOOD_TAIGA,
            Biomes.MUTATED_REDWOOD_TAIGA_HILLS,
            Biomes.MUTATED_EXTREME_HILLS_WITH_TREES,
            Biomes.MUTATED_SAVANNA,
            Biomes.MUTATED_SAVANNA_ROCK,
            Biomes.MUTATED_MESA,
            Biomes.MUTATED_MESA_ROCK,
            Biomes.MUTATED_MESA_CLEAR_ROCK
        };
        for (Biome biome : hills) {
            mergeWeight(weights, biome, DEFAULT_MODDED_WEIGHT);
        }
        for (Biome biome : mutations) {
            mergeWeight(weights, biome, 1);
        }
    }

    public static void loadConfiguredCandidates(Object2IntMap<Biome> weights) {
        String[] configuredNames = FFDConfig.cavesAndCliffsAdditionalBiomeCandidates;
        if (configuredNames == null) {
            return;
        }
        for (String configuredName : configuredNames) {
            String trimmed = configuredName == null ? "" : configuredName.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            ResourceLocation name;
            try {
                name = new ResourceLocation(trimmed);
            } catch (RuntimeException exception) {
                logConfiguredCandidate(trimmed, "invalid registry name");
                continue;
            }
            Biome biome = ForgeRegistries.BIOMES.getValue(name);
            if (biome == null) {
                logConfiguredCandidate(trimmed, "biome is not registered");
                continue;
            }
            if (!isCandidate(biome)) {
                logConfiguredCandidate(trimmed, "biome is not eligible for the Overworld candidate pool");
                continue;
            }
            int weight = DEFAULT_MODDED_WEIGHT;
            if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.RARE)) {
                weight = Math.max(1, weight / 3);
            }
            mergeWeight(weights, biome, weight);
            logConfiguredCandidate(trimmed, "included with weight " + weight);
        }
    }

    public static double climateScore(Entry entry, Sample sample, Family targetFamily,
                                       Biome fallback) {
        double score = entry.profile.fitness(sample, targetFamily);
        score -= entry.weightInfluence;
        if (entry.biome == fallback) {
            score -= FALLBACK_BONUS;
        }
        return score;
    }

    public static double selectionWeight(Entry entry, double score, double bestScore) {
        return Math.max(1, entry.weight) / (1.0D + Math.max(0.0D, score - bestScore) * 8.0D);
    }

    public double legacyRegionalVariation(long salt, int blockX, int blockZ) {
        double broad = valueNoise(blockX, blockZ, LEGACY_REGION_SCALE, salt);
        double detail = valueNoise(blockX, blockZ, LEGACY_REGION_DETAIL_SCALE,
                salt ^ 0x9E3779B97F4A7C15L);
        return (broad + detail * LEGACY_REGION_DETAIL_STRENGTH)
                / (1.0D + LEGACY_REGION_DETAIL_STRENGTH);
    }

    public double valueNoise(int blockX, int blockZ, double scale, long salt) {
        double latticeX = blockX / scale;
        double latticeZ = blockZ / scale;
        int cellX = (int) Math.floor(latticeX);
        int cellZ = (int) Math.floor(latticeZ);
        double localX = fade(latticeX - cellX);
        double localZ = fade(latticeZ - cellZ);
        double x0 = unitSigned(mix(seed ^ salt, cellX, cellZ)) * 2.0D;
        double x1 = unitSigned(mix(seed ^ salt, cellX + 1, cellZ)) * 2.0D;
        double x2 = unitSigned(mix(seed ^ salt, cellX, cellZ + 1)) * 2.0D;
        double x3 = unitSigned(mix(seed ^ salt, cellX + 1, cellZ + 1)) * 2.0D;
        return lerp(lerp(x0, x1, localX), lerp(x2, x3, localX), localZ);
    }

    public long regionSeed(int blockX, int blockZ, Family family,
                            int temperature, int humidity) {
        long climate = REGION_SELECTION_SALT
                ^ (long) family.ordinal() * 0x9E3779B97F4A7C15L
                ^ (long) temperature * 0xC2B2AE3D27D4EB4FL
                ^ (long) humidity * 0x165667B19E3779F9L;
        return regionSeed(blockX, blockZ, REGION_SIZE, REGION_SHAPE_SALT, climate);
    }

    public long regionSeed(int blockX, int blockZ, int regionSize,
                            long shapeSalt, long selectionSalt) {
        int cellX = Math.floorDiv(blockX, regionSize);
        int cellZ = Math.floorDiv(blockZ, regionSize);
        int selectedX = cellX;
        int selectedZ = cellZ;
        double bestDistance = Double.MAX_VALUE;
        for (int offsetX = -1; offsetX <= 1; offsetX++) {
            for (int offsetZ = -1; offsetZ <= 1; offsetZ++) {
                int candidateX = cellX + offsetX;
                int candidateZ = cellZ + offsetZ;
                long shape = mix(seed ^ shapeSalt, candidateX, candidateZ);
                double centerX = (candidateX + 0.5D) * regionSize
                        + (unit01(shape) - 0.5D) * regionSize * REGION_JITTER;
                double centerZ = (candidateZ + 0.5D) * regionSize
                        + (unit01(mix(shape ^ shapeSalt, candidateZ, candidateX)) - 0.5D)
                        * regionSize * REGION_JITTER;
                double deltaX = blockX - centerX;
                double deltaZ = blockZ - centerZ;
                double distance = deltaX * deltaX + deltaZ * deltaZ;
                if (distance < bestDistance) {
                    bestDistance = distance;
                    selectedX = candidateX;
                    selectedZ = candidateZ;
                }
            }
        }
        return mix(seed ^ selectionSalt, selectedX, selectedZ);
    }

    public static List<Biome> buildSpawnBiomes(List<Entry> entries) {
        List<Biome> biomes = new ObjectArrayList<>();
        Object[] entryArray = entries instanceof ObjectArrayList ? ((ObjectArrayList<?>) entries).elements() : null;
        int entryCount = entries.size();
        for (int entryIndex = 0; entryIndex < entryCount; entryIndex++) {
            Entry entry = entryArray == null ? entries.get(entryIndex) : (Entry) entryArray[entryIndex];
            TerrainRole role = FFDModernBiomeResolver.roleOf(entry.biome);
            if (role != TerrainRole.OCEAN && role != TerrainRole.RIVER) {
                biomes.add(entry.biome);
            }
        }
        for (Biome biome : FFDBiomes.MOUNTAIN_BIOMES) {
            if (biome != null && !biomes.contains(biome)) {
                biomes.add(biome);
            }
        }
        return Collections.unmodifiableList(biomes);
    }

    public static void mergeWeight(Object2IntMap<Biome> weights, Biome biome, int weight) {
        if (!isCandidate(biome) || weight <= 0) {
            return;
        }
        int old = weights.getInt(biome);
        if (weight > old || old == weights.defaultReturnValue() && !weights.containsKey(biome)) {
            weights.put(biome, weight);
        }
    }

    public Biome applyVanillaSubBiomeVariant(Sample sample, Biome selected,
                                             int blockX, int blockZ) {
        if (selected == null || isVanillaSubBiome(selected)) {
            return selected;
        }
        long variantSeed = regionSeed(blockX, blockZ, VANILLA_VARIANT_REGION_SIZE,
                VANILLA_VARIANT_SALT, VANILLA_VARIANT_SALT);
        Biome mutation = Biome.getMutationForBiome(selected);
        if (mutation != null && FFDModernBiomeResolver.isCompatible(sample, mutation)
                && unit01(mix(variantSeed ^ VANILLA_MUTATION_SALT, 0, 0))
                < VANILLA_MUTATION_CHANCE) {
            return mutation;
        }
        Biome hills = vanillaHillsBiome(selected);
        if (hills != null && FFDModernBiomeResolver.isCompatible(sample, hills)) {
            double chance = selected == Biomes.PLAINS
                    ? VANILLA_HILLS_CHANCE / 3.0D : VANILLA_HILLS_CHANCE;
            if (unit01(variantSeed) < chance) {
                return hills;
            }
        }
        return selected;
    }

    public static Biome vanillaHillsBiome(Biome biome) {
        if (biome == Biomes.PLAINS) {
            return Biomes.FOREST_HILLS;
        }
        if (biome == Biomes.DESERT) {
            return Biomes.DESERT_HILLS;
        }
        if (biome == Biomes.FOREST) {
            return Biomes.FOREST_HILLS;
        }
        if (biome == Biomes.BIRCH_FOREST) {
            return Biomes.BIRCH_FOREST_HILLS;
        }
        if (biome == Biomes.TAIGA) {
            return Biomes.TAIGA_HILLS;
        }
        if (biome == Biomes.REDWOOD_TAIGA) {
            return Biomes.REDWOOD_TAIGA_HILLS;
        }
        if (biome == Biomes.COLD_TAIGA) {
            return Biomes.COLD_TAIGA_HILLS;
        }
        if (biome == Biomes.JUNGLE) {
            return Biomes.JUNGLE_HILLS;
        }
        if (biome == Biomes.ICE_PLAINS) {
            return Biomes.ICE_MOUNTAINS;
        }
        if (biome == Biomes.EXTREME_HILLS) {
            return Biomes.EXTREME_HILLS_WITH_TREES;
        }
        if (biome == Biomes.SAVANNA) {
            return Biomes.SAVANNA_PLATEAU;
        }
        return null;
    }

    public static boolean isVanillaSubBiome(Biome biome) {
        return biome == Biomes.DESERT_HILLS
                || biome == Biomes.FOREST_HILLS
                || biome == Biomes.TAIGA_HILLS
                || biome == Biomes.EXTREME_HILLS_EDGE
                || biome == Biomes.JUNGLE_HILLS
                || biome == Biomes.BIRCH_FOREST_HILLS
                || biome == Biomes.COLD_TAIGA_HILLS
                || biome == Biomes.REDWOOD_TAIGA_HILLS
                || biome == Biomes.EXTREME_HILLS_WITH_TREES
                || biome == Biomes.SAVANNA_PLATEAU
                || biome == Biomes.ICE_MOUNTAINS
                || biome == Biomes.MUTATED_PLAINS
                || biome == Biomes.MUTATED_DESERT
                || biome == Biomes.MUTATED_EXTREME_HILLS
                || biome == Biomes.MUTATED_FOREST
                || biome == Biomes.MUTATED_TAIGA
                || biome == Biomes.MUTATED_SWAMPLAND
                || biome == Biomes.MUTATED_ICE_FLATS
                || biome == Biomes.MUTATED_JUNGLE
                || biome == Biomes.MUTATED_JUNGLE_EDGE
                || biome == Biomes.MUTATED_BIRCH_FOREST
                || biome == Biomes.MUTATED_BIRCH_FOREST_HILLS
                || biome == Biomes.MUTATED_ROOFED_FOREST
                || biome == Biomes.MUTATED_TAIGA_COLD
                || biome == Biomes.MUTATED_REDWOOD_TAIGA
                || biome == Biomes.MUTATED_REDWOOD_TAIGA_HILLS
                || biome == Biomes.MUTATED_EXTREME_HILLS_WITH_TREES
                || biome == Biomes.MUTATED_SAVANNA
                || biome == Biomes.MUTATED_SAVANNA_ROCK
                || biome == Biomes.MUTATED_MESA
                || biome == Biomes.MUTATED_MESA_ROCK
                || biome == Biomes.MUTATED_MESA_CLEAR_ROCK;
    }

    public static Object2IntMap<Biome> loadBiomesOPlentyWeights() {
        if (!Loader.isModLoaded("biomesoplenty")) {
            return Object2IntMaps.emptyMap();
        }
        try {
            Class<?> climatesClass = Class.forName("biomesoplenty.api.enums.BOPClimates");
            Method valuesMethod = climatesClass.getMethod("values");
            Field landBiomesField = climatesClass.getDeclaredField("landBiomes");
            landBiomesField.setAccessible(true);
            Object2IntLinkedOpenHashMap<Biome> weights = new Object2IntLinkedOpenHashMap<>();
            for (Object climate : (Object[]) valuesMethod.invoke(null)) {
                for (Object weightedEntry : (List<?>) landBiomesField.get(climate)) {
                    Field biomeField = weightedEntry.getClass().getField("biome");
                    Field weightField = weightedEntry.getClass().getField("weight");
                    Biome biome = (Biome) biomeField.get(weightedEntry);
                    int weight = weightField.getInt(weightedEntry);
                    if (!isCandidate(biome) || weight <= 0) {
                        continue;
                    }
                    weights.addTo(biome, weight);
                }
            }
            LOGGER.info("Loaded {} Biomes O' Plenty climate weights for ffd_cac",
                weights.size());
            return weights;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            LOGGER.warn("Could not read optional Biomes O' Plenty biome weights", exception);
            return Object2IntMaps.emptyMap();
        }
    }

    public static void logConfiguredCandidate(String name, String decision) {
        if (FFDConfig.logAutoCompatibilityDecisions) {
            LOGGER.info("ffd_cac additional biome candidate {}: {}", name, decision);
        }
    }

    static boolean hasCompatibleFamily(Sample sample, Biome candidate) {
        Family target = familyOf(sample.biome);
        Family actual = familyOf(candidate);
        if (!target.accepts(actual)) {
            return false;
        }
        if (target == Family.COAST && !matchesCoast(sample, candidate)) return false;
        return !checksSnow(sample) || snowy(candidate) == snowy(sample.fallbackBiome());
    }

    private static boolean matchesCoast(Sample sample, Biome candidate) {
        boolean stone = candidate.topBlock.getBlock() == Blocks.STONE
                || candidate.topBlock.getBlock() == Blocks.GRAVEL;
        return stone == (sample.biome == ModernBiome.STONY_SHORE);
    }

    private static boolean checksSnow(Sample sample) {
        return sample.role == TerrainRole.LAND || sample.role == TerrainRole.COAST || sample.role == TerrainRole.RIVER;
    }

    private static boolean snowy(Biome biome) {
        return biome.isSnowyBiome() || FFDModernBiomeResolver.biomeTypes(biome).contains(BiomeDictionary.Type.SNOWY);
    }

    Biome select(Sample sample, int blockX, int blockZ) {
        int cellX = Math.floorDiv(blockX, FFDModernWorldgenData.CELL_WIDTH)
            * FFDModernWorldgenData.CELL_WIDTH;
        int cellZ = Math.floorDiv(blockZ, FFDModernWorldgenData.CELL_WIDTH)
            * FFDModernWorldgenData.CELL_WIDTH;
        long key = FFDModernBiomeResolver.packed(cellX, cellZ);
        synchronized (cellCache) {
            Biome cached = cellCache.getAndMoveToLast(key);
            if (cached != null || cellCache.containsKey(key)) {
                return cached;
            }
        }

        Biome selected = selectUncached(sample, cellX, cellZ);
        synchronized (cellCache) {
            cellCache.putAndMoveToLast(key, selected);
            if (cellCache.size() > MAX_CELL_CACHE) {
                cellCache.removeFirst();
            }
        }
        return selected;
    }

    public static boolean isCandidate(Biome biome) {
        if (biome == null || biome.getRegistryName() == null || isOtherDimensionBiome(biome)) {
            return false;
        }
        ResourceLocation name = biome.getRegistryName();
        if (!FarmerFutureDelight.MODID.equals(name.getResourceDomain())) {
            return true;
        }
        for (Biome mountain : FFDBiomes.MOUNTAIN_BIOMES) {
            if (biome == mountain) {
                return false;
            }
        }
        return false;
    }

    public boolean useIceAndFireGlacier(Sample sample, int blockX, int blockZ) {
        if (iceAndFireGlacier == null || iceAndFireGlacierShare <= 0.0D
                || !FFDModernBiomeResolver.isCompatible(sample, iceAndFireGlacier.biome)) {
            return false;
        }
        long region = regionSeed(blockX, blockZ, Family.GENERIC, 0, 0);
        return unit01(region ^ iceAndFireGlacier.salt) < iceAndFireGlacierShare;
    }

    public static Entry findIceAndFireGlacier(List<Entry> entries) {
        Object[] entryArray = entries instanceof ObjectArrayList ? ((ObjectArrayList<?>) entries).elements() : null;
        int entryCount = entries.size();
        for (int entryIndex = 0; entryIndex < entryCount; entryIndex++) {
            Entry entry = entryArray == null ? entries.get(entryIndex) : (Entry) entryArray[entryIndex];
            ResourceLocation name = entry.biome.getRegistryName();
            if (name != null && "iceandfire".equals(name.getResourceDomain())
                    && "glacier".equalsIgnoreCase(name.getResourcePath())) {
                return entry;
            }
        }
        return null;
    }

    public static double sourcePoolShare(Biome target) {
        if (target == null) {
            return 0.0D;
        }
        double share = 0.0D;
        for (BiomeManager.BiomeType type : BiomeManager.BiomeType.values()) {
            int totalWeight = 0;
            int targetWeight = 0;
            for (BiomeManager.BiomeEntry entry : BiomeManager.getBiomes(type)) {
                totalWeight += Math.max(0, entry.itemWeight);
                if (entry.biome == target) {
                    targetWeight += Math.max(0, entry.itemWeight);
                }
            }
            if (targetWeight > 0 && totalWeight > 0) {
                share = Math.max(share, targetWeight / (double) totalWeight);
            }
        }
        return share;
    }

    public Biome selectUncached(Sample sample, int blockX, int blockZ) {
        if (useIceAndFireGlacier(sample, blockX, blockZ)) {
            return iceAndFireGlacier.biome;
        }
        Biome exactMountain = FFDBiomes.forModernBiome(sample.biome);
        if (exactMountain != null) {
            return exactMountain;
        }

        Biome fallback = sample.fallbackBiome();
        Family targetFamily = familyOf(sample.biome);
        Biome selected;
        if (!biomesOPlentyLoaded) {
            selected = selectLegacy(sample, blockX, blockZ, fallback, targetFamily);
            return applyVanillaSubBiomeVariant(sample, selected, blockX, blockZ);
        }
        CandidateScratch scratch = candidateScratch.get();
        Entry[] candidates = scratch.entries;
        double[] scores = scratch.scores;
        int candidateCount = 0;
        ObjectArrayList<Entry> familyEntries = entriesByFamily.get(targetFamily);
        Object[] entryArray = familyEntries.elements();
        int entryCount = familyEntries.size();
        if (entryCount == 0) return applyVanillaSubBiomeVariant(sample, fallback, blockX, blockZ);
        int temperature = FFDModernBiomeResolver.temperatureBand(sample.temperature);
        boolean targetSnowy = checksSnow(sample) && snowy(fallback);
        for (int entryIndex = 0; entryIndex < entryCount; entryIndex++) {
            Entry entry = (Entry) entryArray[entryIndex];
            if (!entry.matchesIndexed(sample, targetFamily, temperature, targetSnowy)) {
                continue;
            }
            double score = climateScore(entry, sample, targetFamily, fallback);
            int insertion = candidateCount;
            while (insertion > 0 && score < scores[insertion - 1]) {
                insertion--;
            }
            if (insertion >= REGION_CANDIDATES) {
                continue;
            }
            int copyLength = Math.min(candidateCount, REGION_CANDIDATES - 1) - insertion;
            if (copyLength > 0) {
                System.arraycopy(candidates, insertion, candidates, insertion + 1, copyLength);
                System.arraycopy(scores, insertion, scores, insertion + 1, copyLength);
            }
            candidates[insertion] = entry;
            scores[insertion] = score;
            if (candidateCount < REGION_CANDIDATES) {
                candidateCount++;
            }
        }
        if (candidateCount == 0) {
            return applyVanillaSubBiomeVariant(sample, fallback, blockX, blockZ);
        }

        long region = regionSeed(blockX, blockZ, targetFamily, temperature,
            climateBand(sample.humidity, HUMIDITY_MAX));
        double totalWeight = 0.0D;
        for (int i = 0; i < candidateCount; i++) {
            totalWeight += selectionWeight(candidates[i], scores[i], scores[0]);
        }
        double selectedWeight = unit01(region) * totalWeight;
        for (int i = 0; i < candidateCount; i++) {
            selectedWeight -= selectionWeight(candidates[i], scores[i], scores[0]);
            if (selectedWeight <= 0.0D) {
                selected = candidates[i].biome;
                return applyVanillaSubBiomeVariant(sample, selected, blockX, blockZ);
            }
        }
        selected = candidates[candidateCount - 1].biome;
        return applyVanillaSubBiomeVariant(sample, selected, blockX, blockZ);
    }

    public static boolean isOtherDimensionBiome(Biome biome) {
        return BiomeDictionary.hasType(biome, BiomeDictionary.Type.NETHER)
                || BiomeDictionary.hasType(biome, BiomeDictionary.Type.END)
                || BiomeDictionary.hasType(biome, BiomeDictionary.Type.VOID);
    }

    public static Family familyOf(ModernBiome biome) {
        switch (biome) {
            case MUSHROOM_FIELDS:
                return Family.MUSHROOM;
            case DEEP_FROZEN_OCEAN:
            case DEEP_COLD_OCEAN:
            case DEEP_OCEAN:
            case DEEP_LUKEWARM_OCEAN:
            case WARM_OCEAN:
            case FROZEN_OCEAN:
            case COLD_OCEAN:
            case OCEAN:
            case LUKEWARM_OCEAN:
                return Family.OCEAN;
            case FROZEN_RIVER:
            case RIVER:
                return Family.RIVER;
            case BEACH:
            case SNOWY_BEACH:
            case STONY_SHORE:
                return Family.COAST;
            case SWAMP:
            case MANGROVE_SWAMP:
                return Family.SWAMP;
            case TAIGA:
            case SNOWY_TAIGA:
            case OLD_GROWTH_PINE_TAIGA:
            case OLD_GROWTH_SPRUCE_TAIGA:
                return Family.TAIGA;
            case FOREST:
            case FLOWER_FOREST:
            case BIRCH_FOREST:
            case OLD_GROWTH_BIRCH_FOREST:
            case DARK_FOREST:
            case DAPPLED_FOREST:
            case PALE_GARDEN:
            case CHERRY_GROVE:
                return Family.FOREST;
            case JUNGLE:
            case SPARSE_JUNGLE:
            case BAMBOO_JUNGLE:
                return Family.JUNGLE;
            case SAVANNA:
            case SAVANNA_PLATEAU:
            case WINDSWEPT_SAVANNA:
                return Family.SAVANNA;
            case DESERT:
                return Family.DESERT;
            case BADLANDS:
            case WOODED_BADLANDS:
            case ERODED_BADLANDS:
                return Family.BADLANDS;
            case WINDSWEPT_GRAVELLY_HILLS:
            case WINDSWEPT_HILLS:
            case WINDSWEPT_FOREST:
                return Family.HILLS;
            case JAGGED_PEAKS:
            case FROZEN_PEAKS:
            case STONY_PEAKS:
            case GROVE:
            case SNOWY_SLOPES:
            case MEADOW:
                return Family.MOUNTAIN;
            case SNOWY_PLAINS:
            case PLAINS:
            case ICE_SPIKES:
            case SUNFLOWER_PLAINS:
            default:
                return Family.PLAINS;
        }
    }

    public static Family familyOf(Biome biome) {
        return BIOME_FAMILIES.computeIfAbsent(biome, FFDBiomeCandidateSelector::classifyFamily);
    }

    public Biome selectLegacy(Sample sample, int blockX, int blockZ,
                              Biome fallback, Family targetFamily) {
        Entry best = null;
        double bestScore = Double.MAX_VALUE;
        ObjectArrayList<Entry> familyEntries = entriesByFamily.get(targetFamily);
        Object[] entryArray = familyEntries.elements();
        int entryCount = familyEntries.size();
        if (entryCount == 0) return fallback;
        int temperature = FFDModernBiomeResolver.temperatureBand(sample.temperature);
        boolean targetSnowy = checksSnow(sample) && snowy(fallback);
        for (int entryIndex = 0; entryIndex < entryCount; entryIndex++) {
            Entry entry = (Entry) entryArray[entryIndex];
            if (!entry.matchesIndexed(sample, targetFamily, temperature, targetSnowy)) {
                continue;
            }
            double score = climateScore(entry, sample, targetFamily, fallback);
            score -= legacyRegionalVariation(entry.salt, blockX, blockZ)
                * LEGACY_REGION_VARIATION;
            if (score < bestScore) {
                bestScore = score;
                best = entry;
            }
        }
        return best == null ? fallback : best.biome;
    }

    public static Family classifyFamily(Biome biome) {
        TerrainRole role = FFDModernBiomeResolver.roleOf(biome);
        if (role == TerrainRole.MUSHROOM) {
            return Family.MUSHROOM;
        }
        if (role == TerrainRole.OCEAN) {
            return Family.OCEAN;
        }
        if (role == TerrainRole.RIVER) {
            return Family.RIVER;
        }
        if (role == TerrainRole.COAST) {
            return Family.COAST;
        }
        if (role == TerrainRole.SWAMP) {
            return Family.SWAMP;
        }
        if (biome instanceof BiomeMesa
                || BiomeDictionary.hasType(biome, BiomeDictionary.Type.MESA)) {
            return Family.BADLANDS;
        }
        if (biome instanceof BiomeHills && biome.getRegistryName() != null
                && "minecraft".equals(biome.getRegistryName().getResourceDomain())) {
            return Family.HILLS;
        }
        if (biome instanceof BiomeJungle
                || BiomeDictionary.hasType(biome, BiomeDictionary.Type.JUNGLE)) {
            return Family.JUNGLE;
        }
        if (biome instanceof BiomeSavanna
                || BiomeDictionary.hasType(biome, BiomeDictionary.Type.SAVANNA)) {
            return Family.SAVANNA;
        }
        if (biome instanceof BiomeTaiga
                || BiomeDictionary.hasType(biome, BiomeDictionary.Type.CONIFEROUS)) {
            return Family.TAIGA;
        }
        if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.FOREST)) {
            return Family.FOREST;
        }
        if (biome instanceof BiomeDesert
                || BiomeDictionary.hasType(biome, BiomeDictionary.Type.SANDY)) {
            return Family.DESERT;
        }
        if (biome instanceof BiomeSnow
                || BiomeDictionary.hasType(biome, BiomeDictionary.Type.PLAINS)) {
            return Family.PLAINS;
        }
        if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.MOUNTAIN)) {
            return Family.MOUNTAIN;
        }
        if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.HILLS)) {
            return Family.HILLS;
        }
        if (biome.topBlock.getBlock() == Blocks.GRASS
                || biome.topBlock.getBlock() == Blocks.DIRT) {
            return Family.PLAINS;
        }
        return Family.GENERIC;
    }

    public static int humidityBand(Biome biome) {
        if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.WET)
                || BiomeDictionary.hasType(biome, BiomeDictionary.Type.LUSH)) {
            return 4;
        }
        if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.DRY)) {
            return 0;
        }
        float rainfall = biome.getRainfall();
        if (rainfall < 0.2F) {
            return 0;
        }
        if (rainfall < 0.4F) {
            return 1;
        }
        if (rainfall < 0.65F) {
            return 2;
        }
        if (rainfall < 0.85F) {
            return 3;
        }
        return 4;
    }

    public static double familyPenalty(Family candidate, Family target) {
        if (candidate == target) {
            return 0.0D;
        }
        if (candidate == Family.GENERIC || target == Family.GENERIC) {
            return 0.3D;
        }
        if (candidate.isWooded() && target.isWooded()) {
            return 0.18D;
        }
        if (candidate.isDry() && target.isDry()) {
            return 0.22D;
        }
        if (candidate.isRelief() && target.isRelief()) {
            return 0.15D;
        }
        if (candidate == Family.PLAINS && target == Family.FOREST
                || candidate == Family.FOREST && target == Family.PLAINS) {
            return 0.35D;
        }
        return 0.9D;
    }

    public static double rangeDistance(double value, double minimum, double maximum) {
        if (value < minimum) {
            return minimum - value;
        }
        return value > maximum ? value - maximum : 0.0D;
    }

    public static int climateBand(double value, double[] maximums) {
        for (int index = 0; index < maximums.length; index++) {
            if (value < maximums[index]) {
                return index;
            }
        }
        return maximums.length - 1;
    }

    public static double fade(double value) {
        return value * value * value * (value * (value * 6.0D - 15.0D) + 10.0D);
    }

    public static double lerp(double first, double second, double progress) {
        return first + (second - first) * progress;
    }

    public static double unitSigned(long value) {
        return (value >>> 11) * 0x1.0p-53 - 0.5D;
    }

    public static double unit01(long value) {
        return (value >>> 11) * 0x1.0p-53;
    }

    public static long mix(long seed, int x, int z) {
        long value = seed ^ x * 341873128712L ^ z * 132897987541L;
        value ^= value >>> 33;
        value *= 0xff51afd7ed558ccdL;
        value ^= value >>> 33;
        value *= 0xc4ceb9fe1a85ec53L;
        return value ^ value >>> 33;
    }

    public static long stableSalt(ResourceLocation name) {
        long value = 0xcbf29ce484222325L;
        String text = name.toString();
        for (int i = 0; i < text.length(); i++) {
            value ^= text.charAt(i);
            value *= 0x100000001b3L;
        }
        return value;
    }

    public enum Family {
        MUSHROOM,
        OCEAN,
        RIVER,
        COAST,
        SWAMP,
        PLAINS,
        FOREST,
        TAIGA,
        JUNGLE,
        SAVANNA,
        DESERT,
        BADLANDS,
        HILLS,
        MOUNTAIN,
        GENERIC;

        boolean accepts(Family candidate) {
            return this == candidate || isRelief() && candidate.isRelief();
        }

        boolean isWooded() {
            return this == FOREST || this == TAIGA || this == JUNGLE;
        }

        boolean isDry() {
            return this == SAVANNA || this == DESERT || this == BADLANDS;
        }

        boolean isRelief() {
            return this == HILLS || this == MOUNTAIN;
        }
    }

    private static final class Profile {
        private final Family family;
        private final Set<BiomeDictionary.Type> types;
        private final int typeCount;
        private final boolean glacier;
        private final TerrainRole role;
        private final int temperature;
        private final double temperatureMin;
        private final double temperatureMax;
        private final double humidityMin;
        private final double humidityMax;
        private final double erosionMin;
        private final double erosionMax;
        private final double weirdnessMin;
        private final double weirdnessMax;

        private Profile(Biome biome) {
            family = familyOf(biome);
            types = FFDModernBiomeResolver.biomeTypes(biome);
            typeCount = types.size();
            glacier = FFDModernBiomeResolver.isIceAndFireGlacier(biome);
            role = FFDModernBiomeResolver.roleOf(biome);
            temperature = FFDModernBiomeResolver.candidateTemperatureBand(biome);
            int humidity = humidityBand(biome);
            temperatureMin = TEMPERATURE_MIN[temperature];
            temperatureMax = TEMPERATURE_MAX[temperature];
            humidityMin = HUMIDITY_MIN[humidity];
            humidityMax = HUMIDITY_MAX[humidity];

            Family relief = BiomeDictionary.hasType(biome, BiomeDictionary.Type.MOUNTAIN)
                    ? Family.MOUNTAIN
                    : BiomeDictionary.hasType(biome, BiomeDictionary.Type.HILLS)
                    ? Family.HILLS : family;
            switch (relief) {
                case MOUNTAIN:
                    erosionMin = -1.0D;
                    erosionMax = -0.2225D;
                    weirdnessMin = 0.4D;
                    weirdnessMax = 0.93333334D;
                    break;
                case HILLS:
                    erosionMin = -0.78D;
                    erosionMax = 0.05D;
                    weirdnessMin = 0.26666668D;
                    weirdnessMax = 0.93333334D;
                    break;
                case PLAINS:
                    erosionMin = 0.05D;
                    erosionMax = 1.0D;
                    weirdnessMin = 0.0D;
                    weirdnessMax = 0.56666666D;
                    break;
                case SWAMP:
                    erosionMin = 0.45D;
                    erosionMax = 1.0D;
                    weirdnessMin = 0.0D;
                    weirdnessMax = 0.26666668D;
                    break;
                case BADLANDS:
                    erosionMin = -0.375D;
                    erosionMax = 0.55D;
                    weirdnessMin = 0.05D;
                    weirdnessMax = 1.0D;
                    break;
                default:
                    erosionMin = -1.0D;
                    erosionMax = 1.0D;
                    weirdnessMin = 0.0D;
                    weirdnessMax = 1.0D;
                    break;
            }
        }

        public double fitness(Sample sample, Family targetFamily) {
            double temperature = rangeDistance(sample.temperature,
                    temperatureMin, temperatureMax);
            double humidity = rangeDistance(sample.humidity, humidityMin, humidityMax);
            double erosion = rangeDistance(sample.erosion, erosionMin, erosionMax);
            double weirdness = rangeDistance(Math.abs(sample.weirdness),
                    weirdnessMin, weirdnessMax);
            return temperature * temperature * 4.0D
                    + humidity * humidity * 1.75D
                    + erosion * erosion * 1.25D
                    + weirdness * weirdness * 0.75D
                    + familyPenalty(family, targetFamily);
        }
    }

    public static final class Entry {
        private final Biome biome;
        private final int weight;
        private final double weightInfluence;
        private final Profile profile;
        private final long salt;

        private Entry(Biome biome, int weight) {
            this.biome = biome;
            this.weight = weight;
            weightInfluence = Math.log1p(weight) * WEIGHT_INFLUENCE;
            profile = new Profile(biome);
            salt = stableSalt(biome.getRegistryName());
        }

        private boolean matchesIndexed(Sample sample, Family target, int temperature, boolean targetSnowy) {
            // Forge exposes a live, append-only type set. Late tags can change role and temperature.
            if (profile.types.size() != profile.typeCount) return FFDModernBiomeResolver.isCompatible(sample, biome);
            if (!FFDModernBiomeResolver.matchesRole(sample, profile.role, biome)) return false;
            // indexFamilies already checked family membership. Glaciers bypass both family restrictions.
            if (!profile.glacier) {
                if (target == Family.COAST && !matchesCoast(sample, biome)) return false;
                if (checksSnow(sample) && (biome.isSnowyBiome()
                        || profile.types.contains(BiomeDictionary.Type.SNOWY)) != targetSnowy) return false;
            }
            return FFDModernBiomeResolver.matchesFrozenOcean(sample, biome)
                    && Math.abs(profile.temperature - temperature) <= 1;
        }

        public String registryName() {
            return biome.getRegistryName().toString();
        }
    }

    private static final class CandidateScratch {
        private final Entry[] entries = new Entry[REGION_CANDIDATES];
        private final double[] scores = new double[REGION_CANDIDATES];
    }
}
