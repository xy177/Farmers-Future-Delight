package xy177.farmersfuturedelight.common.world.modern;

import xy177.farmersfuturedelight.common.world.terrain.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.gen.NoiseGeneratorOctaves;
import net.minecraft.world.gen.NoiseGeneratorPerlin;
import xy177.farmersfuturedelight.common.FFDCompat;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSulfurContent;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeData;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeSampler;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeZoomer;
import xy177.farmersfuturedelight.common.world.noise.FFDXoroshiroRandom;
import xy177.farmersfuturedelight.common.worldgen.FFDModernStoneProvider;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class ModernSurfaceStage {
    private static final String RESOURCE_ROOT =
            "/assets/farmers_future_delight/worldgen/26_3/";
    private static final Rule NO_RULE = context -> null;

    private final long seed;
    private final FFDModernWorldgenData data;
    private final java.util.function.IntBinaryOperator preliminarySurfaceSampler;
    private final FFDVerticalBiomeSampler verticalBiomeSampler;
    private final FFDModernStoneProvider stones;
    private final long biomeZoomSeed;
    private final Map<String, Rule> rules = new HashMap<>();
    private final Map<String, Condition> conditions = new HashMap<>();
    private final Map<String, IBlockState> blockStates = new HashMap<>();
    private final IBlockState[] clayBands;
    private final FFDXoroshiroRandom.PositionalFactory deepslateRandom;
    private final Rule overworldRule;
    private final Rule sulfurCaveBands;
    private final Rule iceCaveBands;
    private final NoiseGeneratorPerlin legacySurfaceNoise;
    private final NoiseGeneratorPerlin frozenIceNoise;
    private final NoiseGeneratorPerlin frozenPillarNoise;

    public ModernSurfaceStage(long seed, FFDModernWorldgenData data,
                                 FFDVerticalBiomeSampler verticalBiomeSampler,
                                 FFDModernStoneProvider stones) {
        this(seed, data, verticalBiomeSampler, stones, data::preliminarySurfaceLevel);
    }

    ModernSurfaceStage(long seed, FFDModernWorldgenData data,
                       FFDVerticalBiomeSampler verticalBiomeSampler, FFDModernStoneProvider stones,
                       java.util.function.IntBinaryOperator preliminarySurfaceSampler) {
        this.seed = seed;
        this.data = data;
        this.preliminarySurfaceSampler = preliminarySurfaceSampler;
        this.verticalBiomeSampler = verticalBiomeSampler;
        this.stones = stones;
        biomeZoomSeed = FFDVerticalBiomeZoomer.obfuscateSeed(seed);
        clayBands = generateClayBands(data.randomFromHashOf("minecraft:clay_bands"));
        deepslateRandom = data.positionalFactory("minecraft:deepslate");
        overworldRule = ruleReference("minecraft:overworld");
        sulfurCaveBands = ruleReference("minecraft:overworld/sulfur_cave_bands");
        iceCaveBands = ruleReference("minecraft:overworld/ice_cave_bands");
        Random legacyRandom = new Random(seed);
        new NoiseGeneratorOctaves(legacyRandom, 16);
        new NoiseGeneratorOctaves(legacyRandom, 16);
        new NoiseGeneratorOctaves(legacyRandom, 8);
        legacySurfaceNoise = new NoiseGeneratorPerlin(legacyRandom, 4);
        Random frozenRandom = new Random(seed);
        frozenIceNoise = new NoiseGeneratorPerlin(frozenRandom, 4);
        frozenPillarNoise = new NoiseGeneratorPerlin(frozenRandom, 1);
    }

    public IBlockState stoneStateAt(int blockX, int blockY, int blockZ) {
        IBlockState deepslate = blockStates.get("minecraft:deepslate");
        return deepslate != null && isDeepslateAt(blockX, blockY, blockZ)
                ? deepslate : Blocks.STONE.getDefaultState();
    }

    public void apply(ModernTerrainBuffer chunk, Biome[] biomes, FFDVerticalBiomeData verticalBiomes,
                      FFDBiomeTerrainBridge terrainBridge, int startX, int startZ, FFDChunkLoadProgress progress) {
        SurfaceStateReader stateReader = new SurfaceStateReader(chunk);
        int[] heights = worldSurfaceHeights(stateReader);
        applyFrozenOceanTerrain(chunk, stateReader, terrainBridge, heights, startX, startZ);
        Context context = new Context(chunk, biomes, verticalBiomes, terrainBridge,
                heights, startX, startZ, progress);

        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                context.updateXZ(localX, localZ);
                int stoneDepthAbove = 0;
                int waterHeight = Integer.MIN_VALUE;
                int nextCeilingStoneY = Integer.MAX_VALUE;
                int top = heights[index(localX, localZ)] + 1;

                for (int blockY = top; blockY >= FFDModernWorldgenData.MIN_Y; blockY--) {
                    IBlockState old = stateReader.get(localX, blockY, localZ);
                    if (isAir(old)) {
                        stoneDepthAbove = 0;
                        waterHeight = Integer.MIN_VALUE;
                        continue;
                    }
                    if (isFluid(old)) {
                        if (waterHeight == Integer.MIN_VALUE) {
                            waterHeight = blockY + 1;
                        }
                        continue;
                    }
                    if (nextCeilingStoneY >= blockY) {
                        nextCeilingStoneY = FFDModernWorldgenData.MIN_Y - 4096;
                        for (int lookaheadY = blockY - 1; lookaheadY >= FFDModernWorldgenData.MIN_Y - 1;
                             lookaheadY--) {
                            IBlockState below = stateReader.get(localX, lookaheadY, localZ);
                            if (isStoneLike(below)) {
                                continue;
                            }
                            nextCeilingStoneY = lookaheadY + 1;
                            break;
                        }
                    }

                    int stoneDepthBelow = blockY - nextCeilingStoneY + 1;
                    context.updateY(++stoneDepthAbove, stoneDepthBelow, waterHeight, blockY);
                    if (!isSurfaceBase(old)) {
                        continue;
                    }
                    IBlockState replacement = overworldRule.apply(context);
                    if (replacement != null && replacement != old) {
                        setDirect(chunk, localX, blockY, localZ, replacement);
                    }
                }
            }
        }
    }

    void applyDeepCaves(ModernTerrainBuffer chunk, Biome[] biomes, FFDVerticalBiomeData verticalBiomes,
                        FFDBiomeTerrainBridge terrainBridge, int startX, int startZ) {
        SurfaceStateReader stateReader = new SurfaceStateReader(chunk);
        Context context = new Context(chunk, biomes, verticalBiomes, terrainBridge,
                null, startX, startZ, null);
        for (int localZ = 0; localZ < 16; localZ++) {
            for (int localX = 0; localX < 16; localX++) {
                int blockX = startX + localX;
                int blockZ = startZ + localZ;
                context.blockX = blockX;
                context.blockZ = blockZ;
                context.verticalBiomeColumn.setXZ(blockX, blockZ);
                for (int y = FFDModernWorldgenData.MIN_Y; y < ModernProtoChunk.DEEP_CAVES_ROOF; y++) {
                    if (!isSurfaceBase(stateReader.get(localX, y, localZ))) continue;
                    context.updateY(0, 0, Integer.MIN_VALUE, y);
                    FFDVerticalBiome biome = context.sampledVerticalBiome();
                    Rule bands = biome == FFDVerticalBiome.SULFUR_CAVES ? sulfurCaveBands
                            : biome == FFDVerticalBiome.ICE_CAVES ? iceCaveBands : null;
                    if (bands == null) continue;
                    IBlockState replacement = bands.apply(context);
                    if (replacement != null) setDirect(chunk, localX, y, localZ, replacement);
                }
            }
        }
    }

    public void applyFrozenOceanTerrain(ModernTerrainBuffer chunk, SurfaceStateReader stateReader,
                                         FFDBiomeTerrainBridge terrainBridge, int[] heights,
                                         int startX, int startZ) {
        double[] surfaceNoise = legacySurfaceNoise.getRegion(null, startX, startZ,
                16, 16, 0.0625D, 0.0625D, 1.0D);
        int seaLevel = FFDModernWorldgenData.SEA_LEVEL;
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                int blockX = startX + localX;
                int blockZ = startZ + localZ;
                if (!terrainBridge.matchesModernBiome(blockX, blockZ, "minecraft:frozen_ocean")
                        && !terrainBridge.matchesModernBiome(blockX, blockZ,
                        "minecraft:deep_frozen_ocean")) {
                    continue;
                }
                double noiseValue = surfaceNoise[localZ * 16 + localX];
                double iceNoise = Math.min(Math.abs(noiseValue),
                        frozenIceNoise.getValue(blockX * 0.1D, blockZ * 0.1D));
                if (iceNoise <= 1.8D) {
                    continue;
                }
                double upperIce = iceNoise * iceNoise * 1.2D;
                upperIce = Math.min(upperIce, Math.ceil(Math.abs(frozenPillarNoise.getValue(
                        blockX * 0.09765625D, blockZ * 0.09765625D)) * 40.0D) + 14.0D);
                Biome biome = chunk.getBiome(new BlockPos(blockX, 63, blockZ));
                if (biome.getTemperature(new BlockPos(blockX, 63, blockZ)) > 0.1F) {
                    upperIce -= 2.0D;
                }
                if (upperIce <= 2.0D) {
                    continue;
                }
                double lowerIce = seaLevel - upperIce - 7.0D;
                upperIce += seaLevel;
                Random random = new Random(seed ^ blockX * 341873128712L
                        ^ blockZ * 132897987541L);
                random.nextDouble();
                int snowCapLimit = 2 + random.nextInt(4);
                int snowCapMinimumY = seaLevel + 18 + random.nextInt(10);
                int snowCaps = 0;
                int columnIndex = index(localX, localZ);
                int top = Math.max(heights[columnIndex], (int) upperIce + 1);
                for (int blockY = top; blockY >= FFDModernWorldgenData.MIN_Y; blockY--) {
                    IBlockState state = stateReader.get(localX, blockY, localZ);
                    if (isAir(state) && blockY < (int) upperIce && random.nextDouble() > 0.01D) {
                        setDirect(chunk, localX, blockY, localZ, Blocks.PACKED_ICE.getDefaultState());
                        state = Blocks.PACKED_ICE.getDefaultState();
                        heights[columnIndex] = Math.max(heights[columnIndex], blockY);
                    } else if (state.getMaterial() == net.minecraft.block.material.Material.WATER
                            && blockY > (int) lowerIce && blockY < seaLevel
                            && lowerIce != 0.0D && random.nextDouble() > 0.15D) {
                        setDirect(chunk, localX, blockY, localZ, Blocks.PACKED_ICE.getDefaultState());
                        state = Blocks.PACKED_ICE.getDefaultState();
                    }
                    if (state.getBlock() == Blocks.PACKED_ICE && snowCaps <= snowCapLimit
                            && blockY > snowCapMinimumY) {
                        setDirect(chunk, localX, blockY, localZ, Blocks.SNOW.getDefaultState());
                        snowCaps++;
                    }
                }
            }
        }
    }

    public Rule parseRule(JsonElement element) {
        if (element.isJsonPrimitive()) {
            return ruleReference(element.getAsString());
        }
        JsonObject json = element.getAsJsonObject();
        String type = pathOf(json.get("type").getAsString());
        switch (type) {
            case "sequence": {
                JsonArray sequence = json.getAsJsonArray("sequence");
                Rule[] parsed = new Rule[sequence.size()];
                for (int index = 0; index < parsed.length; index++) {
                    parsed[index] = parseRule(sequence.get(index));
                }
                return context -> {
                    for (Rule rule : parsed) {
                        IBlockState state = rule.apply(context);
                        if (state != null) {
                            return state;
                        }
                    }
                    return null;
                };
            }
            case "condition": {
                Condition condition = parseCondition(json.get("if_true"));
                Rule nested = parseRule(json.get("then_run"));
                return context -> condition.test(context) ? nested.apply(context) : null;
            }
            case "block": {
                IBlockState state = resolveBlockState(json.get("result_state"));
                return state == null ? NO_RULE : context -> state;
            }
            case "bandlands":
                return context -> band(context.blockX, context.blockY, context.blockZ);
            default:
                throw new IllegalArgumentException("Unsupported 26.3 material rule: " + type);
        }
    }

    public Condition parseCondition(JsonElement element) {
        if (element.isJsonPrimitive()) {
            return conditionReference(element.getAsString());
        }
        JsonObject json = element.getAsJsonObject();
        String type = pathOf(json.get("type").getAsString());
        switch (type) {
            case "biome": {
                Set<String> targets = new HashSet<>();
                JsonElement target = json.get("biome_is");
                if (target.isJsonArray()) {
                    for (JsonElement entry : target.getAsJsonArray()) {
                        targets.add(normalizeId(entry.getAsString()));
                    }
                } else {
                    targets.add(normalizeId(target.getAsString()));
                }
                Set<String> surfaceTargets = new HashSet<>();
                Set<FFDVerticalBiome> verticalTargets = new HashSet<>();
                for (String biomeTarget : targets) {
                    FFDVerticalBiome vertical = verticalBiome(biomeTarget);
                    if (vertical == null) surfaceTargets.add(biomeTarget);
                    else verticalTargets.add(vertical);
                }
                if (verticalTargets.isEmpty()) return context -> context.matchesSurfaceBiomes(surfaceTargets);
                if (surfaceTargets.isEmpty()) return context -> verticalTargets.contains(context.sampledVerticalBiome());
                return context -> context.matchesSurfaceBiomes(surfaceTargets)
                        || verticalTargets.contains(context.sampledVerticalBiome());
            }
            case "noise_threshold": {
                String noise = normalizeId(json.get("noise").getAsString());
                double min = json.get("min_threshold").getAsDouble();
                double max = json.get("max_threshold").getAsDouble();
                boolean is3d = json.has("is_3d") && json.get("is_3d").getAsBoolean();
                return context -> {
                    double value = context.noise(noise, is3d);
                    return value >= min && value <= max;
                };
            }
            case "y_above": {
                int anchor = resolveAnchor(json.getAsJsonObject("anchor"));
                int multiplier = json.get("surface_depth_multiplier").getAsInt();
                boolean addStoneDepth = json.get("add_stone_depth").getAsBoolean();
                return context -> context.blockY + (addStoneDepth ? context.stoneDepthAbove : 0)
                        >= anchor + context.surfaceDepth * multiplier;
            }
            case "water": {
                int offset = json.get("offset").getAsInt();
                int multiplier = json.get("surface_depth_multiplier").getAsInt();
                boolean addStoneDepth = json.get("add_stone_depth").getAsBoolean();
                return context -> context.waterHeight == Integer.MIN_VALUE
                        || context.blockY + (addStoneDepth ? context.stoneDepthAbove : 0)
                        >= context.waterHeight + offset + context.surfaceDepth * multiplier;
            }
            case "stone_depth": {
                int offset = json.get("offset").getAsInt();
                boolean addSurfaceDepth = json.get("add_surface_depth").getAsBoolean();
                int secondaryRange = json.get("secondary_depth_range").getAsInt();
                boolean ceiling = "ceiling".equals(pathOf(json.get("surface_type").getAsString()));
                return context -> {
                    int stoneDepth = ceiling ? context.stoneDepthBelow : context.stoneDepthAbove;
                    int surfaceDepth = addSurfaceDepth ? context.surfaceDepth : 0;
                    int secondaryDepth = secondaryRange == 0 ? 0
                            : (int) ((context.surfaceSecondary + 1.0D) * 0.5D * secondaryRange);
                    return stoneDepth <= 1 + offset + surfaceDepth + secondaryDepth;
                };
            }
            case "vertical_gradient": {
                String randomName = normalizeId(json.get("random_name").getAsString());
                if ("minecraft:deepslate".equals(randomName)) {
                    return context -> isDeepslateAt(context.blockX, context.blockY, context.blockZ);
                }
                int trueAtAndBelow = resolveAnchor(json.getAsJsonObject("true_at_and_below"));
                int falseAtAndAbove = resolveAnchor(json.getAsJsonObject("false_at_and_above"));
                FFDXoroshiroRandom.PositionalFactory randomFactory = data.positionalFactory(randomName);
                return context -> {
                    if (context.blockY <= trueAtAndBelow) {
                        return true;
                    }
                    if (context.blockY >= falseAtAndAbove) {
                        return false;
                    }
                    double probability = (falseAtAndAbove - context.blockY)
                            / (double) (falseAtAndAbove - trueAtAndBelow);
                    return randomFactory.at(context.blockX, context.blockY, context.blockZ).nextFloat()
                            < probability;
                };
            }
            case "not": {
                Condition inverted = parseCondition(json.get("invert"));
                return context -> !inverted.test(context);
            }
            case "above_preliminary_surface":
                return context -> context.blockY >= context.minSurfaceLevel;
            case "hole":
                return context -> context.surfaceDepth <= 0;
            case "steep":
                return Context::isSteep;
            case "temperature":
                return context -> context.biome.getTemperature(
                        new BlockPos(context.blockX, context.blockY, context.blockZ)) < 0.15F;
            default:
                throw new IllegalArgumentException("Unsupported 26.3 material condition: " + type);
        }
    }

    public Rule ruleReference(String id) {
        String normalized = normalizeId(id);
        if ("minecraft:overworld/biome_surface/default".equals(normalized)) {
            return context -> context.stoneDepthAbove == 1 && context.notUnderwater()
                    ? context.defaultTopState() : context.defaultFillerState();
        }
        if ("minecraft:overworld/under_biome_surface/default".equals(normalized)) {
            return Context::defaultFillerState;
        }
        Rule cached = rules.get(normalized);
        if (cached != null) {
            return cached;
        }
        Rule parsed = parseRule(loadJson("material_rule/" + pathOf(normalized) + ".json"));
        rules.put(normalized, parsed);
        return parsed;
    }

    public Condition conditionReference(String id) {
        String normalized = normalizeId(id);
        Condition cached = conditions.get(normalized);
        if (cached != null) {
            return cached;
        }
        Condition parsed = parseCondition(loadJson("material_condition/" + pathOf(normalized) + ".json"));
        conditions.put(normalized, parsed);
        return parsed;
    }

    @Nullable
    public IBlockState resolveBlockState(JsonElement json) {
        String id = normalizeId(json.isJsonPrimitive() ? json.getAsString()
                : json.getAsJsonObject().get("Name").getAsString());
        IBlockState cached = blockStates.get(id);
        if (cached != null) {
            return cached;
        }

        IBlockState state;
        switch (pathOf(id)) {
            case "air":
                state = Blocks.AIR.getDefaultState();
                break;
            case "bedrock":
                state = Blocks.BEDROCK.getDefaultState();
                break;
            case "stone":
                state = Blocks.STONE.getDefaultState();
                break;
            case "grass_block":
                state = Blocks.GRASS.getDefaultState();
                break;
            case "dirt":
                state = Blocks.DIRT.getDefaultState();
                break;
            case "coarse_dirt":
                state = Blocks.DIRT.getStateFromMeta(1);
                break;
            case "podzol":
                state = Blocks.DIRT.getStateFromMeta(2);
                break;
            case "mycelium":
                state = Blocks.MYCELIUM.getDefaultState();
                break;
            case "gravel":
                state = Blocks.GRAVEL.getDefaultState();
                break;
            case "sand":
                state = Blocks.SAND.getDefaultState();
                break;
            case "red_sand":
                state = Blocks.SAND.getStateFromMeta(1);
                break;
            case "sandstone":
                state = Blocks.SANDSTONE.getDefaultState();
                break;
            case "red_sandstone":
                state = Blocks.RED_SANDSTONE.getDefaultState();
                break;
            case "terracotta":
                state = Blocks.HARDENED_CLAY.getDefaultState();
                break;
            case "white_terracotta":
                state = dyedTerracotta(0);
                break;
            case "orange_terracotta":
                state = dyedTerracotta(1);
                break;
            case "snow_block":
                state = Blocks.SNOW.getDefaultState();
                break;
            case "ice":
                state = Blocks.ICE.getDefaultState();
                break;
            case "packed_ice":
                state = Blocks.PACKED_ICE.getDefaultState();
                break;
            case "water":
                state = Blocks.WATER.getDefaultState();
                break;
            case "deepslate":
                state = stones.deepslate();
                break;
            case "calcite":
                state = FFDItems.isBlockRegistered(FFDBlocks.CALCITE)
                        ? FFDBlocks.CALCITE.getDefaultState()
                        : FFDCompat.getExternalBlockState(FFDCompat.Feature.AMETHYST,
                                "calcite");
                break;
            case "mud":
                state = FFDConfig.isContentEnabled("mud") ? FFDBlocks.MUD.getDefaultState() : null;
                break;
            case "powder_snow":
                state = FFDItems.isBlockRegistered(FFDBlocks.POWDER_SNOW)
                        ? FFDBlocks.POWDER_SNOW.getDefaultState()
                        : FFDCompat.getExternalBlockState(FFDCompat.Feature.POWDER_SNOW,
                                "powder_snow");
                break;
            case "sulfur":
                state = FFDConfig.isContentEnabled("sulfur") ? FFDSulfurContent.SULFUR.getDefaultState() : null;
                break;
            case "cinnabar":
                state = FFDConfig.isContentEnabled("cinnabar") ? FFDSulfurContent.CINNABAR.getDefaultState() : null;
                break;
            default:
                state = registryState(id);
                break;
        }
        if (state != null) {
            blockStates.put(id, state);
        }
        return state;
    }

    public boolean isDeepslateAt(int blockX, int blockY, int blockZ) {
        int minimum = FFDConfig.deepslateTransitionMinY;
        int maximum = FFDConfig.deepslateTransitionMaxY;
        if (blockY <= minimum) {
            return true;
        }
        if (blockY >= maximum || maximum <= minimum) {
            return false;
        }
        double probability = (maximum - blockY) / (double) (maximum - minimum);
        return deepslateRandom.at(blockX, blockY, blockZ).nextFloat() < probability;
    }

    public boolean isSurfaceBase(IBlockState state) {
        if (state.getBlock() == Blocks.STONE) {
            return true;
        }
        return stones.isDeepBase(state);
    }

    @Nullable
    public static IBlockState optionalState(String... ids) {
        for (String id : ids) {
            IBlockState state = registryState(id);
            if (state != null) {
                return state;
            }
        }
        return null;
    }

    @Nullable
    public static IBlockState registryState(String id) {
        ResourceLocation key = new ResourceLocation(id);
        Block block = Block.REGISTRY.getObject(key);
        ResourceLocation registered = Block.REGISTRY.getNameForObject(block);
        return key.equals(registered) ? block.getDefaultState() : null;
    }

    public IBlockState band(int blockX, int blockY, int blockZ) {
        int offset = (int) Math.round(data.sampleNoise("minecraft:clay_bands_offset", blockX, 0, blockZ) * 4.0D);
        return clayBands[Math.floorMod(blockY + offset, clayBands.length)];
    }

    public static IBlockState[] generateClayBands(FFDXoroshiroRandom random) {
        IBlockState terracotta = Blocks.HARDENED_CLAY.getDefaultState();
        IBlockState[] bands = new IBlockState[192];
        Arrays.fill(bands, terracotta);
        for (int index = 0; index < bands.length; index++) {
            index += random.nextInt(5) + 1;
            if (index < bands.length) {
                bands[index] = dyedTerracotta(1);
            }
        }
        makeBands(random, bands, 1, dyedTerracotta(4));
        makeBands(random, bands, 2, dyedTerracotta(12));
        makeBands(random, bands, 1, dyedTerracotta(14));
        int whiteBandCount = 9 + random.nextInt(7);
        for (int index = 0, start = 0; index < whiteBandCount && start < bands.length;
             index++, start += random.nextInt(16) + 4) {
            bands[start] = dyedTerracotta(0);
            if (start - 1 > 0 && random.nextBoolean()) {
                bands[start - 1] = dyedTerracotta(8);
            }
            if (start + 1 < bands.length && random.nextBoolean()) {
                bands[start + 1] = dyedTerracotta(8);
            }
        }
        return bands;
    }

    public static void makeBands(FFDXoroshiroRandom random, IBlockState[] bands,
                                  int baseWidth, IBlockState state) {
        int count = 6 + random.nextInt(10);
        for (int index = 0; index < count; index++) {
            int width = baseWidth + random.nextInt(3);
            int start = random.nextInt(bands.length);
            for (int p = 0; start + p < bands.length && p < width; p++) {
                bands[start + p] = state;
            }
        }
    }

    public static IBlockState dyedTerracotta(int metadata) {
        return Blocks.STAINED_HARDENED_CLAY.getStateFromMeta(metadata);
    }

    public int resolveAnchor(JsonObject anchor) {
        if (anchor.has("absolute")) {
            return anchor.get("absolute").getAsInt();
        }
        if (anchor.has("above_bottom")) {
            return FFDModernWorldgenData.MIN_Y + anchor.get("above_bottom").getAsInt();
        }
        if (anchor.has("below_top")) {
            return FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT - 1
                    - anchor.get("below_top").getAsInt();
        }
        throw new IllegalArgumentException("Unsupported vertical anchor: " + anchor);
    }

    public JsonElement loadJson(String path) {
        String resource = RESOURCE_ROOT + path;
        try (InputStream stream = ModernSurfaceStage.class.getResourceAsStream(resource)) {
            if (stream == null) {
                throw new IllegalArgumentException("Missing bundled 26.3 material resource: " + resource);
            }
            return new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to read bundled 26.3 material resource: " + resource,
                    exception);
        }
    }

    public static int[] worldSurfaceHeights(SurfaceStateReader stateReader) {
        int[] heights = new int[256];
        int maxY = FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT - 1;
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                int height = FFDModernWorldgenData.MIN_Y - 1;
                for (int blockY = maxY; blockY >= FFDModernWorldgenData.MIN_Y; blockY--) {
                    if (!isAir(stateReader.get(localX, blockY, localZ))) {
                        height = blockY;
                        break;
                    }
                }
                heights[index(localX, localZ)] = height;
            }
        }
        return heights;
    }

    public void setDirect(ModernTerrainBuffer chunk, int localX, int blockY, int localZ, IBlockState state) {
        int storageIndex = (blockY - FFDModernWorldgenData.MIN_Y) >> 4;
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        if (storageIndex < 0 || storageIndex >= storage.length) {
            return;
        }
        ExtendedBlockStorage section = storage[storageIndex];
        if (section == null) {
            section = new ExtendedBlockStorage(blockY >> 4 << 4, chunk.hasSkylight());
            storage[storageIndex] = section;
        }
        section.set(localX, blockY & 15, localZ, state);
    }

    private static final class SurfaceStateReader {
        private static final int SECTION_COUNT = FFDModernWorldgenData.HEIGHT >> 4;

        private final ExtendedBlockStorage[] sections = new ExtendedBlockStorage[SECTION_COUNT];

        private SurfaceStateReader(ModernTerrainBuffer chunk) {
            ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
            for (int logicalSection = 0; logicalSection < SECTION_COUNT; logicalSection++) {
                int blockY = FFDModernWorldgenData.MIN_Y + (logicalSection << 4);
                int storageIndex = logicalSection;
                if (storageIndex >= 0 && storageIndex < storage.length) {
                    sections[logicalSection] = storage[storageIndex];
                }
            }
        }

        public IBlockState get(int localX, int blockY, int localZ) {
            int logicalSection = (blockY - FFDModernWorldgenData.MIN_Y) >> 4;
            if (logicalSection < 0 || logicalSection >= sections.length) {
                return Blocks.AIR.getDefaultState();
            }
            ExtendedBlockStorage section = sections[logicalSection];
            return section == null
                    ? Blocks.AIR.getDefaultState()
                    : section.get(localX, blockY & 15, localZ);
        }
    }

    public static boolean isAir(IBlockState state) {
        return state == null || state.getBlock() == Blocks.AIR;
    }

    public static boolean isFluid(IBlockState state) {
        if (state == null) {
            return false;
        }
        Block block = state.getBlock();
        return block == Blocks.WATER || block == Blocks.FLOWING_WATER
                || block == Blocks.LAVA || block == Blocks.FLOWING_LAVA;
    }

    public static boolean isStoneLike(IBlockState state) {
        return !isAir(state) && !isFluid(state);
    }

    public static int index(int localX, int localZ) {
        return localX + (localZ << 4);
    }

    public static String normalizeId(String id) {
        return id.indexOf(':') >= 0 ? id : "minecraft:" + id;
    }

    public static String pathOf(String id) {
        int separator = id.indexOf(':');
        return separator >= 0 ? id.substring(separator + 1) : id;
    }

    @Nullable
    public static FFDVerticalBiome verticalBiome(String target) {
        if (!target.startsWith("minecraft:")) return null;
        switch (pathOf(target)) {
            case "lush_caves":
                return FFDVerticalBiome.LUSH_CAVES;
            case "dripstone_caves":
                return FFDVerticalBiome.DRIPSTONE_CAVES;
            case "sulfur_caves":
                return FFDVerticalBiome.SULFUR_CAVES;
            case "ice_caves":
                return FFDVerticalBiome.ICE_CAVES;
            case "meadow":
                return FFDVerticalBiome.MEADOW;
            case "grove":
                return FFDVerticalBiome.GROVE;
            case "snowy_slopes":
                return FFDVerticalBiome.SNOWY_SLOPES;
            case "jagged_peaks":
                return FFDVerticalBiome.JAGGED_PEAKS;
            case "frozen_peaks":
                return FFDVerticalBiome.FROZEN_PEAKS;
            case "stony_peaks":
                return FFDVerticalBiome.STONY_PEAKS;
            default:
                return null;
        }
    }

    private interface Rule {
        @Nullable
        IBlockState apply(Context context);
    }

    private interface Condition {
        boolean test(Context context);
    }

    private final class Context {
        private final Map<Set<String>, Boolean> surfaceBiomeMatches = new IdentityHashMap<>();
        private final ModernTerrainBuffer chunk;
        private final Biome[] biomes;
        private final FFDVerticalBiomeData verticalBiomes;
        private final FFDBiomeTerrainBridge terrainBridge;
        private final int[] heights;
        private final int[] preliminarySurfaceCache = new int[4];
        private final Long2ObjectOpenHashMap<FFDVerticalBiomeData> verticalBiomeChunks = new Long2ObjectOpenHashMap<>(9);
        private final FFDVerticalBiomeZoomer.Column verticalBiomeColumn;
        private final FFDChunkLoadProgress progress;
        private final int startX;
        private final int startZ;
        private final Map<String, Double> noise2d = new HashMap<>();
        private final Map<String, Double> noise3d = new HashMap<>();
        private final Map<String, Boolean> modernBiomeMatches = new HashMap<>();

        private int localX;
        private int localZ;
        private int blockX;
        private int blockZ;
        private int blockY;
        private int surfaceDepth;
        private double surfaceSecondary;
        private int minSurfaceLevel;
        private int waterHeight;
        private int stoneDepthBelow;
        private int stoneDepthAbove;
        private Biome biome;
        private String biomeId;
        private FFDVerticalBiome verticalBiome;
        private int preliminarySurfaceCellX = Integer.MIN_VALUE;
        private int preliminarySurfaceCellZ = Integer.MIN_VALUE;

        private Context(ModernTerrainBuffer chunk, Biome[] biomes, FFDVerticalBiomeData verticalBiomes,
                        FFDBiomeTerrainBridge terrainBridge, int[] heights,
                        int startX, int startZ, FFDChunkLoadProgress progress) {
            this.chunk = chunk;
            this.progress = progress;
            this.biomes = biomes;
            this.verticalBiomes = verticalBiomes;
            this.terrainBridge = terrainBridge;
            this.heights = heights;
            this.startX = startX;
            this.startZ = startZ;
            verticalBiomeChunks.put(chunkKey(startX >> 4, startZ >> 4), verticalBiomes);
            verticalBiomeColumn = new FFDVerticalBiomeZoomer.Column(biomeZoomSeed, this::rawVerticalBiome);
        }

        public void updateXZ(int localX, int localZ) {
            this.localX = localX;
            this.localZ = localZ;
            blockX = startX + localX;
            blockZ = startZ + localZ;
            verticalBiomeColumn.setXZ(blockX, blockZ);
            biome = biomes[index(localX, localZ)];
            ResourceLocation registryName = biome.getRegistryName();
            biomeId = registryName == null ? "" : registryName.toString();
            noise2d.clear();
            noise3d.clear();
            modernBiomeMatches.clear();
            surfaceBiomeMatches.clear();
            double surface = data.sampleNoise("minecraft:surface", blockX, 0, blockZ);
            surfaceDepth = (int) (surface * 2.75D + 3.0D
                    + data.positionalRandomAt(blockX, 0, blockZ).nextDouble() * 0.25D);
            surfaceSecondary = data.sampleNoise("minecraft:surface_secondary", blockX, 0, blockZ);
            minSurfaceLevel = interpolatedPreliminarySurface(blockX, blockZ) + surfaceDepth - 8;
        }

        public void updateY(int stoneDepthAbove, int stoneDepthBelow, int waterHeight, int blockY) {
            this.stoneDepthAbove = stoneDepthAbove;
            this.stoneDepthBelow = stoneDepthBelow;
            this.waterHeight = waterHeight;
            this.blockY = blockY;
            verticalBiome = null;
            noise3d.clear();
        }

        public FFDVerticalBiome sampledVerticalBiome() {
            if (verticalBiome == null) {
                verticalBiome = verticalBiomeColumn.getBiome(blockY);
            }
            return verticalBiome;
        }

        public FFDVerticalBiome rawVerticalBiome(int quartX, int quartY, int quartZ) {
            int chunkX = Math.floorDiv(quartX, FFDVerticalBiomeData.CELLS_X);
            int chunkZ = Math.floorDiv(quartZ, FFDVerticalBiomeData.CELLS_Z);
            long key = chunkKey(chunkX, chunkZ);
            FFDVerticalBiomeData data = verticalBiomeChunks.get(key);
            if (data == null) {
                data = verticalBiomeSampler.sampleChunk(chunkX, chunkZ);
                if (progress != null) progress.recordNoiseBiomes(chunkX, chunkZ);
                verticalBiomeChunks.put(key, data);
            }
            return data.get(quartX * FFDVerticalBiomeData.CELL_SIZE,
                    quartY * FFDVerticalBiomeData.CELL_SIZE,
                    quartZ * FFDVerticalBiomeData.CELL_SIZE);
        }

        public int interpolatedPreliminarySurface(int blockX, int blockZ) {
            int cellX = blockX >> 4;
            int cellZ = blockZ >> 4;
            if (cellX != preliminarySurfaceCellX || cellZ != preliminarySurfaceCellZ) {
                preliminarySurfaceCellX = cellX;
                preliminarySurfaceCellZ = cellZ;
                int cornerX = cellX << 4;
                int cornerZ = cellZ << 4;
                preliminarySurfaceCache[0] = preliminarySurfaceSampler.applyAsInt(cornerX, cornerZ);
                preliminarySurfaceCache[1] = preliminarySurfaceSampler.applyAsInt(cornerX + 16, cornerZ);
                preliminarySurfaceCache[2] = preliminarySurfaceSampler.applyAsInt(cornerX, cornerZ + 16);
                preliminarySurfaceCache[3] = preliminarySurfaceSampler.applyAsInt(cornerX + 16, cornerZ + 16);
            }
            double fractionX = (blockX & 15) / 16.0F;
            double fractionZ = (blockZ & 15) / 16.0F;
            double north = lerp(fractionX, preliminarySurfaceCache[0], preliminarySurfaceCache[1]);
            double south = lerp(fractionX, preliminarySurfaceCache[2], preliminarySurfaceCache[3]);
            return (int) Math.floor(lerp(fractionZ, north, south));
        }

        public double noise(String id, boolean is3d) {
            Map<String, Double> cache = is3d ? noise3d : noise2d;
            Double value = cache.get(id);
            if (value == null) {
                value = data.sampleNoise(id, blockX, is3d ? blockY : 0, blockZ);
                cache.put(id, value);
            }
            return value;
        }

        public boolean notUnderwater() {
            return waterHeight == Integer.MIN_VALUE || blockY >= waterHeight - 1;
        }

        public IBlockState defaultTopState() {
            return sampledVerticalBiome() == FFDVerticalBiome.MEADOW
                    ? Blocks.GRASS.getDefaultState() : biome.topBlock;
        }

        public IBlockState defaultFillerState() {
            return sampledVerticalBiome() == FFDVerticalBiome.MEADOW
                    ? Blocks.DIRT.getDefaultState() : biome.fillerBlock;
        }

        public boolean isSteep() {
            int north = heights[index(localX, Math.max(localZ - 1, 0))];
            int south = heights[index(localX, Math.min(localZ + 1, 15))];
            if (south >= north + 4) {
                return true;
            }
            int west = heights[index(Math.max(localX - 1, 0), localZ)];
            int east = heights[index(Math.min(localX + 1, 15), localZ)];
            return west >= east + 4;
        }

        public boolean matchesSurfaceBiomes(Set<String> targets) {
            Boolean matches = surfaceBiomeMatches.get(targets);
            if (matches == null) {
                matches = false;
                for (String target : targets) {
                    if (matchesSurfaceBiome(target)) {
                        matches = true;
                        break;
                    }
                }
                surfaceBiomeMatches.put(targets, matches);
            }
            return matches;
        }

        public boolean matchesSurfaceBiome(String target) {
            if (!target.startsWith("minecraft:")) {
                return target.equals(biomeId);
            }
            Boolean matches = modernBiomeMatches.get(target);
            if (matches == null) {
                matches = terrainBridge.matchesModernBiome(blockX, blockZ, target);
                modernBiomeMatches.put(target, matches);
            }
            return matches;
        }

    }

    public static double lerp(double amount, double first, double second) {
        return first + amount * (second - first);
    }

    public static long chunkKey(int chunkX, int chunkZ) {
        return chunkX & 0xFFFFFFFFL | (long) chunkZ << 32;
    }
}
