package xy177.farmersfuturedelight.common.world.modern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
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
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeResolver;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeData;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomePages;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeSampler;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeZoomer;
import xy177.farmersfuturedelight.common.world.noise.FFDXoroshiroRandom;
import xy177.farmersfuturedelight.common.world.terrain.FFDBiomeTerrainBridge;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernSurfaceRules;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.world.terrain.SurfaceBiomeWindow;
import xy177.farmersfuturedelight.common.worldgen.FFDModernStoneProvider;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntBinaryOperator;
import java.util.function.ToIntFunction;

public final class ModernSurfaceStage {
    private static final String RESOURCE_ROOT =
            "/assets/farmers_future_delight/worldgen/26_3/";
    private static final Rule NO_RULE = context -> null;

    private final long seed;
    private final FFDModernWorldgenData data;
    private final IntBinaryOperator preliminarySurfaceSampler;
    private final FFDVerticalBiomeSampler verticalBiomeSampler;
    private final FFDModernStoneProvider stones;
    private final long biomeZoomSeed;
    private final Map<String, Rule> rules = new Object2ObjectOpenHashMap<>();
    private final Map<String, Condition> conditions = new Object2ObjectOpenHashMap<>();
    private final Map<String, IBlockState> blockStates = new Object2ObjectOpenHashMap<>();
    private final IBlockState[] clayBands;
    private final FFDXoroshiroRandom.PositionalFactory deepslateRandom;
    @Nullable
    private final IBlockState deepslateState;
    private final Block deepslateBlock;
    private final Block tuffBlock;
    private final NoiseSlot surfaceNoise;
    private final NoiseSlot secondaryNoise;
    private final Map<String, NoiseSlot> noise2dSlots = new Object2ObjectOpenHashMap<>();
    private final Map<String, NoiseSlot> noise3dSlots = new Object2ObjectOpenHashMap<>();
    private final ObjectArrayList<ToIntFunction<Context>> columnLimits = new ObjectArrayList<>();
    private final RuleProgram overworldRule;
    @Nullable
    private final Interior interior;
    private final RuleProgram sulfurCaveBands;
    private final RuleProgram iceCaveBands;
    private int noiseSlotCount;
    private int aboveFloor = FFDModernWorldgenData.MIN_Y;
    private int columnTestCount;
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
                       IntBinaryOperator preliminarySurfaceSampler) {
        this.seed = seed;
        this.data = data;
        this.preliminarySurfaceSampler = preliminarySurfaceSampler;
        this.verticalBiomeSampler = verticalBiomeSampler;
        this.stones = stones;
        biomeZoomSeed = FFDVerticalBiomeZoomer.obfuscateSeed(seed);
        clayBands = generateClayBands(data.randomFromHashOf("minecraft:clay_bands"));
        deepslateRandom = data.positionalFactory("minecraft:deepslate");
        deepslateState = stones.deepslate();
        deepslateBlock = deepslateState == null ? null : deepslateState.getBlock();
        IBlockState tuff = stones.tuff();
        tuffBlock = tuff == null ? null : tuff.getBlock();
        surfaceNoise = noiseSlot("minecraft:surface", false);
        secondaryNoise = noiseSlot("minecraft:surface_secondary", false);
        Rule overworld = ruleReference("minecraft:overworld");
        interior = Interior.compile(overworld.interior());
        overworldRule = new RuleProgram(overworld);
        sulfurCaveBands = new RuleProgram(ruleReference("minecraft:overworld/sulfur_cave_bands"));
        iceCaveBands = new RuleProgram(ruleReference("minecraft:overworld/ice_cave_bands"));
        Random legacyRandom = new Random(seed);
        new NoiseGeneratorOctaves(legacyRandom, 16);
        new NoiseGeneratorOctaves(legacyRandom, 16);
        new NoiseGeneratorOctaves(legacyRandom, 8);
        legacySurfaceNoise = new NoiseGeneratorPerlin(legacyRandom, 4);
        Random frozenRandom = new Random(seed);
        frozenIceNoise = new NoiseGeneratorPerlin(frozenRandom, 4);
        frozenPillarNoise = new NoiseGeneratorPerlin(frozenRandom, 1);
    }

    public static int[] worldSurfaceHeights(SurfaceStateReader stateReader) {
        int[] heights = new int[256];
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                heights[index(localX, localZ)] = stateReader.highestNonAir(localX, localZ);
            }
        }
        return heights;
    }

    public static boolean isFluid(IBlockState state) {
        if (state == null) {
            return false;
        }
        return isFluidBlock(state.getBlock());
    }

    private static boolean isFluidBlock(Block block) {
        return block == Blocks.WATER || block == Blocks.FLOWING_WATER
                || block == Blocks.LAVA || block == Blocks.FLOWING_LAVA;
    }

    public static boolean isStoneLike(IBlockState state) {
        if (state == null) return false;
        Block block = state.getBlock();
        return block != Blocks.AIR && !isFluidBlock(block);
    }

    public IBlockState stoneStateAt(int blockX, int blockY, int blockZ) {
        return deepslateState != null && isDeepslateAt(blockX, blockY, blockZ)
            ? deepslateState : Blocks.STONE.getDefaultState();
    }

    void visitMaterials(boolean deep, Consumer<IBlockState> output) {
        Set<String> visited = new ObjectOpenHashSet<>();
        if (deep) {
            visitMaterialRule("minecraft:overworld/sulfur_cave_bands", visited, output);
            visitMaterialRule("minecraft:overworld/ice_cave_bands", visited, output);
        } else {
            visitMaterialRule("minecraft:overworld", visited, output);
        }
    }

    private void visitMaterialRule(String id, Set<String> visited, Consumer<IBlockState> output) {
        String key = normalizeId(id);
        if (!visited.add(key)) return;
        boolean top = "minecraft:overworld/biome_surface/default".equals(key);
        if (top || "minecraft:overworld/under_biome_surface/default".equals(key)) {
            // The provider may supply a third-party registered surface biome.
            for (Biome biome : Biome.REGISTRY) {
                if (top) output.accept(biome.topBlock);
                output.accept(biome.fillerBlock);
            }
            return;
        }
        visitMaterialRule(loadJson("material_rule/" + pathOf(key) + ".json"), visited, output);
    }

    private void visitMaterialRule(JsonElement element, Set<String> visited, Consumer<IBlockState> output) {
        if (element.isJsonPrimitive()) {
            visitMaterialRule(element.getAsString(), visited, output);
            return;
        }
        JsonObject rule = element.getAsJsonObject();
        switch (pathOf(rule.get("type").getAsString())) {
            case "sequence":
                for (JsonElement child : rule.getAsJsonArray("sequence")) visitMaterialRule(child, visited, output);
                break;
            case "condition":
                visitMaterialRule(rule.get("then_run"), visited, output);
                break;
            case "block":
                JsonElement result = rule.get("result_state");
                String name = result.isJsonPrimitive() ? result.getAsString()
                    : result.getAsJsonObject().get("Name").getAsString();
                // Use the same resolved state (including a disabled or absent material) as the parser.
                output.accept(blockStates.get(normalizeId(name)));
                break;
            case "bandlands":
                // Fixed vanilla terracotta palette.
                break;
            default:
                throw new IllegalArgumentException("Unsupported surface material rule: " + rule.get("type"));
        }
    }

    public void apply(ModernTerrainBuffer chunk, Biome[] biomes, FFDVerticalBiomeData verticalBiomes,
                      FFDBiomeTerrainBridge terrainBridge, int startX, int startZ, FFDChunkLoadProgress progress) {
        SurfaceStateReader stateReader = new SurfaceStateReader(chunk);
        int[] heights = worldSurfaceHeights(stateReader);
        applyFrozenOceanTerrain(chunk, stateReader, terrainBridge, heights, startX, startZ);
        Context context = new Context(chunk, biomes, verticalBiomes, terrainBridge,
                heights, startX, startZ, progress);
        SurfaceColumn column = new SurfaceColumn(stateReader);
        context.column = column;

        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                context.updateXZ(localX, localZ);
                column.moveTo(localX, localZ);
                int stoneDepthAbove = 0;
                int waterHeight = Integer.MIN_VALUE;
                int top = heights[index(localX, localZ)] + 1;
                int base = FFDModernWorldgenData.MIN_Y;
                if (interior != null && !context.caveBandsPossible) {
                    base = Math.max(base, context.minSurfaceLevel);
                }
                for (int blockY = top; blockY >= base; blockY--) {
                    IBlockState old = column.get(blockY);
                    Block block = old == null ? Blocks.AIR : old.getBlock();
                    if (block == Blocks.AIR) {
                        stoneDepthAbove = 0;
                        waterHeight = Integer.MIN_VALUE;
                        continue;
                    }
                    if (isFluidBlock(block)) {
                        if (waterHeight == Integer.MIN_VALUE) {
                            waterHeight = blockY + 1;
                        }
                        continue;
                    }
                    ++stoneDepthAbove;
                    if (!isSurfaceBase(block)) continue;
                    context.updateY(stoneDepthAbove, waterHeight, blockY);
                    IBlockState replacement = overworldRule.apply(context);
                    if (replacement != null && replacement != old) {
                        stateReader.replace(localX, blockY, localZ, old, replacement);
                    }
                }
                if (base > FFDModernWorldgenData.MIN_Y) {
                    applyInterior(context, column, stateReader, localX, localZ, Math.min(top, base - 1));
                }
            }
        }
    }

    private void applyInterior(Context context, SurfaceColumn column, SurfaceStateReader reader,
                               int localX, int localZ, int top) {
        // Neither interior rule can write above both gradients.
        int minY = FFDConfig.deepslateTransitionMinY;
        int endY = Math.max(minY + 1, FFDConfig.deepslateTransitionMaxY);
        int last = Math.min(top, Math.max(aboveFloor, endY) - 1);
        for (int y = last; y >= FFDModernWorldgenData.MIN_Y; --y) {
            IBlockState old = column.get(y);
            context.blockY = y;
            boolean floor = y < aboveFloor && interior.floor.test(context);
            IBlockState replacement = floor ? interior.bedrock : interior.deep;
            if (old == replacement || !isSurfaceBase(old)) continue;
            if (!floor && y > minY && !isDeepslateAt(context.blockX, y, context.blockZ)) continue;
            reader.replace(localX, y, localZ, old, replacement);
        }
    }

    void applyDeepCaves(ModernTerrainBuffer chunk, Biome[] biomes, FFDVerticalBiomeData verticalBiomes,
                        FFDBiomeTerrainBridge terrainBridge, int startX, int startZ) {
        SurfaceStateReader stateReader = new SurfaceStateReader(chunk);
        Context context = new Context(chunk, biomes, verticalBiomes, terrainBridge,
                null, startX, startZ, null);
        context.updateColumnLimits();
        for (int localZ = 0; localZ < 16; localZ++) {
            for (int localX = 0; localX < 16; localX++) {
                context.moveToColumn(startX + localX, startZ + localZ);
                if (!context.caveBandsPossible) continue;
                for (int sectionIndex = 0, sectionY = FFDModernWorldgenData.MIN_Y;
                     sectionY < ModernProtoChunk.DEEP_CAVES_ROOF;
                     ++sectionIndex, sectionY += 16) {
                    ExtendedBlockStorage section = stateReader.sections[sectionIndex];
                    if (section == null) continue;
                    int endY = Math.min(sectionY + 16, ModernProtoChunk.DEEP_CAVES_ROOF);
                    for (int y = sectionY; y < endY; ++y) {
                        IBlockState old = section.get(localX, y & 15, localZ);
                        if (!isSurfaceBase(old)) continue;
                        context.updateY(0, Integer.MIN_VALUE, y);
                        FFDVerticalBiome biome = context.sampledVerticalBiome();
                        RuleProgram bands = biome == FFDVerticalBiome.SULFUR_CAVES ? sulfurCaveBands
                            : biome == FFDVerticalBiome.ICE_CAVES ? iceCaveBands : null;
                        if (bands == null) continue;
                        IBlockState replacement = bands.apply(context);
                        if (replacement != null) {
                            ModernTerrainBuffer.replaceKnown(section, localX, y & 15, localZ, old, replacement);
                        }
                    }
                }
            }
        }
    }

    public void applyFrozenOceanTerrain(ModernTerrainBuffer chunk, SurfaceStateReader stateReader,
                                         FFDBiomeTerrainBridge terrainBridge, int[] heights,
                                         int startX, int startZ) {
        FFDModernSurfaceRules.SurfaceInput extended = chunk.extendedSurface();
        double[] surfaceNoise = extended == null ? legacySurfaceNoise.getRegion(null, startX, startZ,
                16, 16, 0.0625D, 0.0625D, 1.0D) : null;
        int seaLevel = chunk.seaLevel();
        IBlockState packedIce = Blocks.PACKED_ICE.getDefaultState();
        IBlockState snow = Blocks.SNOW.getDefaultState();
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                int blockX = startX + localX;
                int blockZ = startZ + localZ;
                double upperIce;
                if (extended != null) {
                    upperIce = extended.iceHeight(localX, localZ);
                } else {
                    if (!terrainBridge.isFrozenOcean(blockX, blockZ)) continue;
                    double noiseValue = surfaceNoise[localZ * 16 + localX];
                    double iceNoise = Math.min(Math.abs(noiseValue),
                            frozenIceNoise.getValue(blockX * 0.1D, blockZ * 0.1D));
                    if (iceNoise <= 1.8D) continue;
                    upperIce = Math.min(iceNoise * iceNoise * 1.2D, Math.ceil(Math.abs(frozenPillarNoise.getValue(
                            blockX * 0.09765625D, blockZ * 0.09765625D)) * 40.0D) + 14.0D);
                    BlockPos pos = new BlockPos(blockX, 63, blockZ);
                    if (chunk.structureInputs != null) chunk.structureInputs.frozenColumn(pos);
                    if (chunk.getBiome(pos).getTemperature(pos) > 0.1F) upperIce -= 2.0D;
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
                int upperY = (int) upperIce;
                int lowerY = (int) lowerIce;
                int top = Math.max(heights[columnIndex], upperY + 1);
                for (int blockY = top; blockY >= FFDModernWorldgenData.MIN_Y; blockY--) {
                    IBlockState state = stateReader.get(localX, blockY, localZ);
                    Block block = state.getBlock();
                    if (block == Blocks.AIR && blockY < upperY && random.nextDouble() > 0.01D) {
                        setDirect(chunk, localX, blockY, localZ, packedIce);
                        block = Blocks.PACKED_ICE;
                        heights[columnIndex] = Math.max(heights[columnIndex], blockY);
                    } else if (state.getMaterial() == Material.WATER
                        && blockY > lowerY && blockY < seaLevel
                            && lowerIce != 0.0D && random.nextDouble() > 0.15D) {
                        setDirect(chunk, localX, blockY, localZ, packedIce);
                        block = Blocks.PACKED_ICE;
                    }
                    if (block == Blocks.PACKED_ICE && snowCaps <= snowCapLimit
                            && blockY > snowCapMinimumY) {
                        setDirect(chunk, localX, blockY, localZ, snow);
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
            case "sequence":
                JsonArray sequence = json.getAsJsonArray("sequence");
                Rule[] parsed = new Rule[sequence.size()];
                for (int index = 0; index < parsed.length; index++) {
                    parsed[index] = parseRule(sequence.get(index));
                }
                return new Sequence(parsed);
            case "condition":
                Condition condition = parseCondition(json.get("if_true"));
                Rule nested = parseRule(json.get("then_run"));
                return new Conditional(condition, nested);
            case "block":
                IBlockState state = resolveBlockState(json.get("result_state"));
                return state == null ? NO_RULE : new ConstantBlock(state);
            case "bandlands":
                return Context::clayBand;
            default:
                throw new IllegalArgumentException("Unsupported 26.3 material rule: " + type);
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

    public Condition parseCondition(JsonElement element) {
        if (element.isJsonPrimitive()) {
            return conditionReference(element.getAsString());
        }
        JsonObject json = element.getAsJsonObject();
        String type = pathOf(json.get("type").getAsString());
        switch (type) {
            case "biome":
                Set<String> targets = new ObjectOpenHashSet<>();
                JsonElement target = json.get("biome_is");
                if (target.isJsonArray()) {
                    for (JsonElement entry : target.getAsJsonArray()) {
                        targets.add(normalizeId(entry.getAsString()));
                    }
                } else {
                    targets.add(normalizeId(target.getAsString()));
                }
                Set<String> surfaceTargets = new ObjectOpenHashSet<>();
                Set<FFDVerticalBiome> verticalTargets = new ObjectOpenHashSet<>();
                for (String biomeTarget : targets) {
                    FFDVerticalBiome vertical = verticalBiome(biomeTarget);
                    if (vertical == null) surfaceTargets.add(biomeTarget);
                    else verticalTargets.add(vertical);
                }
                String[] surfaceIds = surfaceTargets.toArray(new String[0]);
                if (verticalTargets.isEmpty()) {
                    return columnCondition(context -> context.matchesSurfaceBiomes(surfaceIds));
                }
                if (surfaceTargets.isEmpty()) {
                    if (verticalTargets.size() == 1) {
                        FFDVerticalBiome targetBiome = verticalTargets.iterator().next();
                        if (targetBiome == FFDVerticalBiome.SULFUR_CAVES || targetBiome == FFDVerticalBiome.ICE_CAVES) {
                            return (OutsideInterior) context -> context.caveBandsPossible
                                && context.sampledVerticalBiome() == targetBiome;
                        }
                        return context -> context.sampledVerticalBiome() == targetBiome;
                    }
                    return context -> verticalTargets.contains(context.sampledVerticalBiome());
                }
                Condition surfaceMatch = columnCondition(context -> context.matchesSurfaceBiomes(surfaceIds));
                return context -> surfaceMatch.test(context)
                        || verticalTargets.contains(context.sampledVerticalBiome());
            case "noise_threshold":
                String noise = normalizeId(json.get("noise").getAsString());
                double min = json.get("min_threshold").getAsDouble();
                double max = json.get("max_threshold").getAsDouble();
                boolean is3d = json.has("is_3d") && json.get("is_3d").getAsBoolean();
                NoiseSlot noiseSample = noiseSlot(noise, is3d);
                Condition threshold = context -> {
                    double value = noiseSample.sample(context);
                    return value >= min && value <= max;
                };
                return is3d ? threshold : columnCondition(threshold);
            case "y_above": {
                int anchor = resolveAnchor(json.getAsJsonObject("anchor"));
                int multiplier = json.get("surface_depth_multiplier").getAsInt();
                boolean addStoneDepth = json.get("add_stone_depth").getAsBoolean();
                if (multiplier == 0) {
                    return context -> context.blockY + (addStoneDepth ? context.stoneDepthAbove : 0) >= anchor;
                }
                int slot = columnLimit(context -> anchor + context.surfaceDepth * multiplier);
                return context -> context.blockY + (addStoneDepth ? context.stoneDepthAbove : 0)
                    >= context.depthLimits[slot];
            }
            case "water": {
                int offset = json.get("offset").getAsInt();
                int multiplier = json.get("surface_depth_multiplier").getAsInt();
                boolean addStoneDepth = json.get("add_stone_depth").getAsBoolean();
                if (multiplier == 0) {
                    return context -> context.waterHeight == Integer.MIN_VALUE
                        || context.blockY + (addStoneDepth ? context.stoneDepthAbove : 0)
                        >= context.waterHeight + offset;
                }
                int slot = columnLimit(context -> offset + context.surfaceDepth * multiplier);
                return context -> context.waterHeight == Integer.MIN_VALUE
                    || context.blockY + (addStoneDepth ? context.stoneDepthAbove : 0)
                    >= context.waterHeight + context.depthLimits[slot];
            }
            case "stone_depth":
                int offset = json.get("offset").getAsInt();
                boolean addSurfaceDepth = json.get("add_surface_depth").getAsBoolean();
                int secondaryRange = json.get("secondary_depth_range").getAsInt();
                boolean ceiling = "ceiling".equals(pathOf(json.get("surface_type").getAsString()));
                if (!addSurfaceDepth && secondaryRange == 0) {
                    int limit = 1 + offset;
                    return ceiling ? context -> context.onCeiling(limit)
                        : context -> context.stoneDepthAbove <= limit;
                }
                int slot = columnLimit(context -> {
                    int surfaceDepth = addSurfaceDepth ? context.surfaceDepth : 0;
                    int secondaryDepth = secondaryRange == 0 ? 0
                        : (int) (context.surfaceSecondaryFactor * secondaryRange);
                    return 1 + offset + surfaceDepth + secondaryDepth;
                });
                return ceiling ? context -> context.onCeiling(context.depthLimits[slot])
                    : context -> context.stoneDepthAbove <= context.depthLimits[slot];
            case "vertical_gradient":
                String randomName = normalizeId(json.get("random_name").getAsString());
                if ("minecraft:deepslate".equals(randomName)) {
                    return (DeepslateTest) context -> isDeepslateAt(context.blockX, context.blockY, context.blockZ);
                }
                int trueAtAndBelow = resolveAnchor(json.getAsJsonObject("true_at_and_below"));
                int falseAtAndAbove = resolveAnchor(json.getAsJsonObject("false_at_and_above"));
                FFDXoroshiroRandom.PositionalFactory randomFactory = data.positionalFactory(randomName);
                Condition gradient = context -> {
                    if (context.blockY <= trueAtAndBelow) {
                        return true;
                    }
                    if (context.blockY >= falseAtAndAbove) {
                        return false;
                    }
                    double probability = (falseAtAndAbove - context.blockY)
                            / (double) (falseAtAndAbove - trueAtAndBelow);
                    return randomFactory.firstFloatAt(context.blockX, context.blockY, context.blockZ)
                            < probability;
                };
                if ("minecraft:bedrock_floor".equals(randomName) && falseAtAndAbove > trueAtAndBelow) {
                    aboveFloor = Math.max(aboveFloor, falseAtAndAbove);
                    return (FloorTest) gradient::test;
                }
                return gradient;
            case "not":
                Condition inverted = parseCondition(json.get("invert"));
                Condition not = context -> !inverted.test(context);
                return inverted instanceof ColumnCondition ? columnCondition(not) : not;
            case "above_preliminary_surface":
                return (OutsideInterior) context -> context.blockY >= context.minSurfaceLevel;
            case "hole":
                return columnCondition(context -> context.surfaceDepth <= 0);
            case "steep":
                return columnCondition(Context::isSteep);
            case "temperature":
                return context -> context.biome.getTemperature(
                        new BlockPos(context.blockX, context.blockY, context.blockZ)) < 0.15F;
            default:
                throw new IllegalArgumentException("Unsupported 26.3 material condition: " + type);
        }
    }

    private Condition columnCondition(Condition test) {
        return new ColumnCondition(columnTestCount++, test);
    }

    private int columnLimit(ToIntFunction<Context> limit) {
        int slot = columnLimits.size();
        columnLimits.add(limit);
        return slot;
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

    private NoiseSlot noiseSlot(String id, boolean is3d) {
        Map<String, NoiseSlot> slots = is3d ? noise3dSlots : noise2dSlots;
        NoiseSlot slot = slots.get(id);
        if (slot == null) {
            slot = new NoiseSlot(noiseSlotCount++, id, is3d);
            slots.put(id, slot);
        }
        return slot;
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
        return deepslateRandom.firstFloatAt(blockX, blockY, blockZ) < probability;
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

    public boolean isSurfaceBase(IBlockState state) {
        return isSurfaceBase(state.getBlock());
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

    private boolean isSurfaceBase(Block block) {
        return block == Blocks.STONE || block == deepslateBlock || block == tuffBlock;
    }

    public IBlockState band(int blockX, int blockY, int blockZ) {
        int offset = clayBandOffset(blockX, blockZ);
        return clayBands[Math.floorMod(blockY + offset, clayBands.length)];
    }

    public static boolean isAir(IBlockState state) {
        return state == null || state.getBlock() == Blocks.AIR;
    }

    private int clayBandOffset(int blockX, int blockZ) {
        return (int) Math.round(data.sampleNoise("minecraft:clay_bands_offset", blockX, 0, blockZ) * 4.0D);
    }

    private interface Rule {
        @Nullable
        IBlockState apply(Context context);

        default Rule interior() {
            return this;
        }
    }

    // Only the preliminary surface and cave bands are known to be absent here.
    private interface OutsideInterior extends Condition {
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

    private interface FloorTest extends Condition {
    }

    private interface DeepslateTest extends Condition {
    }

    static final class SurfaceStateReader {
        private static final int SECTION_COUNT = FFDModernWorldgenData.HEIGHT >> 4;

        private final ExtendedBlockStorage[] sections;

        SurfaceStateReader(ModernTerrainBuffer chunk) {
            sections = Arrays.copyOf(chunk.getBlockStorageArray(), SECTION_COUNT);
        }

        void replace(int x, int y, int z, IBlockState before, IBlockState after) {
            // Surface-base states always belong to an existing section.
            ExtendedBlockStorage section = sections[(y - FFDModernWorldgenData.MIN_Y) >> 4];
            ModernTerrainBuffer.replaceKnown(section, x, y & 15, z, before, after);
        }

        int highestNonAir(int localX, int localZ) {
            for (int index = sections.length - 1; index >= 0; index--) {
                ExtendedBlockStorage section = sections[index];
                if (section == null) continue;
                for (int y = 15; y >= 0; y--) {
                    if (!isAir(section.get(localX, y, localZ))) {
                        return FFDModernWorldgenData.MIN_Y + (index << 4) + y;
                    }
                }
            }
            return FFDModernWorldgenData.MIN_Y - 1;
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

    static final class SurfaceColumn {
        private static final int MIN_Y = FFDModernWorldgenData.MIN_Y;
        private static final int MAX_Y = MIN_Y + FFDModernWorldgenData.HEIGHT;
        private final SurfaceStateReader reader;
        private final IBlockState[] states = new IBlockState[FFDModernWorldgenData.HEIGHT];
        private int localX;
        private int localZ;
        private int lowestReadY;
        private int readSectionIndex;
        private ExtendedBlockStorage readSection;
        private int lowestCeilingStoneY;
        private boolean ceilingBottomKnown;

        SurfaceColumn(SurfaceStateReader reader) {
            this.reader = reader;
        }

        void moveTo(int localX, int localZ) {
            this.localX = localX;
            this.localZ = localZ;
            lowestReadY = MAX_Y;
            readSectionIndex = -1;
            readSection = null;
            lowestCeilingStoneY = MAX_Y;
            ceilingBottomKnown = false;
        }

        IBlockState get(int y) {
            if (y < MIN_Y || y >= MAX_Y) return Blocks.AIR.getDefaultState();
            int index = y - MIN_Y;
            // The surface sweep and its ceiling lookahead advance downward. Writes are
            // made only at the current sweep position, which will not be read again.
            if (y < lowestReadY) {
                int sectionIndex = index >> 4;
                if (sectionIndex != readSectionIndex) {
                    readSectionIndex = sectionIndex;
                    readSection = reader.sections[sectionIndex];
                }
                states[index] = readSection == null ? Blocks.AIR.getDefaultState()
                    : readSection.get(localX, y & 15, localZ);
                lowestReadY = y;
            }
            return states[index];
        }

        boolean ceilingWithin(int y, int limit) {
            if (limit <= 0) return false;
            // Reuse the inspected stone run until the descending sweep passes it.
            if (y < lowestCeilingStoneY) {
                lowestCeilingStoneY = y;
                ceilingBottomKnown = false;
            }
            while (y - lowestCeilingStoneY < limit) {
                if (ceilingBottomKnown) return true;
                int below = lowestCeilingStoneY - 1;
                if (below < MIN_Y || !isStoneLike(get(below))) {
                    ceilingBottomKnown = true;
                    return true;
                }
                lowestCeilingStoneY = below;
            }
            return false;
        }
    }

    private static final class Interior {
        private final Condition floor;
        private final IBlockState bedrock;
        private final IBlockState deep;

        private Interior(Condition floor, IBlockState bedrock, IBlockState deep) {
            this.floor = floor;
            this.bedrock = bedrock;
            this.deep = deep;
        }

        @Nullable
        static Interior compile(Rule reduced) {
            if (!(reduced instanceof Sequence)) return null;
            Rule[] rules = ((Sequence) reduced).children;
            if (rules.length != 2 || !(rules[0] instanceof Conditional) || !(rules[1] instanceof Conditional))
                return null;
            Conditional first = (Conditional) rules[0];
            Conditional second = (Conditional) rules[1];
            if (!(first.test instanceof FloorTest) || !(first.child instanceof ConstantBlock)
                || !(second.test instanceof DeepslateTest) || !(second.child instanceof ConstantBlock)) return null;
            return new Interior(first.test, ((ConstantBlock) first.child).state, ((ConstantBlock) second.child).state);
        }
    }

    private static final class ConstantBlock implements Rule {
        final IBlockState state;

        ConstantBlock(IBlockState state) {
            this.state = state;
        }

        @Override
        public IBlockState apply(Context context) {
            return state;
        }
    }

    private static final class Conditional implements Rule {
        private final Condition test;
        private final Rule child;

        Conditional(Condition test, Rule child) {
            this.test = test;
            this.child = child;
        }

        @Override
        public IBlockState apply(Context context) {
            return test.test(context) ? child.apply(context) : null;
        }

        @Override
        public Rule interior() {
            if (test instanceof OutsideInterior) return NO_RULE;
            Rule selected = child.interior();
            if (selected == NO_RULE) return NO_RULE;
            return selected == child ? this : new Conditional(test, selected);
        }
    }

    private static final class Sequence implements Rule {
        private final Rule[] children;

        Sequence(Rule[] children) {
            this.children = children;
        }

        @Override
        public IBlockState apply(Context context) {
            for (Rule child : children) {
                IBlockState state = child.apply(context);
                if (state != null) return state;
            }
            return null;
        }

        @Override
        public Rule interior() {
            Rule[] selected = new Rule[children.length];
            int count = 0;
            for (Rule child : children) {
                Rule reduced = child.interior();
                if (reduced != NO_RULE) selected[count++] = reduced;
            }
            if (count == 0) return NO_RULE;
            if (count == 1) return selected[0];
            return new Sequence(Arrays.copyOf(selected, count));
        }
    }

    private interface Condition {
        boolean test(Context context);
    }

    private static final class ColumnCondition implements Condition {
        private final int slot;
        private final Condition test;

        ColumnCondition(int slot, Condition test) {
            this.slot = slot;
            this.test = test;
        }

        @Override
        public boolean test(Context context) {
            byte result = context.columnTests[slot];
            if (result == 0) {
                result = test.test(context) ? (byte) 1 : (byte) -1;
                context.columnTests[slot] = result;
            }
            return result > 0;
        }
    }

    // Compile the sequence's null-result continuations into explicit branches.
    // Tests are still reached in source order, including the first evaluation of a column test.
    private static final class RuleProgram {
        private final Step[] steps;
        private final int entry;

        RuleProgram(Rule rule) {
            ObjectArrayList<Step> instructions = new ObjectArrayList<>();
            entry = emit(rule, -1, instructions);
            steps = instructions.toArray(new Step[0]);
        }

        private static int emit(Rule rule, int fallback, ObjectArrayList<Step> instructions) {
            if (rule == NO_RULE) return fallback;
            if (rule instanceof Sequence) {
                Rule[] children = ((Sequence) rule).children;
                for (int i = children.length - 1; i >= 0; --i) {
                    fallback = emit(children[i], fallback, instructions);
                }
                return fallback;
            }
            Step step;
            if (rule instanceof Conditional) {
                Conditional conditional = (Conditional) rule;
                int matched = emit(conditional.child, fallback, instructions);
                step = new Step(conditional.test, null, null, matched, fallback);
            } else if (rule instanceof ConstantBlock) {
                step = new Step(null, ((ConstantBlock) rule).state, null, -1, fallback);
            } else {
                step = new Step(null, null, rule, -1, fallback);
            }
            int index = instructions.size();
            instructions.add(step);
            return index;
        }

        @Nullable
        IBlockState apply(Context context) {
            int cursor = entry;
            while (cursor >= 0) {
                Step step = steps[cursor];
                if (step.condition != null) {
                    boolean matched;
                    if (step.slot < 0) {
                        matched = step.condition.test(context);
                    } else {
                        byte result = context.columnTests[step.slot];
                        if (result == 0) {
                            result = step.condition.test(context) ? (byte) 1 : (byte) -1;
                            context.columnTests[step.slot] = result;
                        }
                        matched = result > 0;
                    }
                    cursor = matched ? step.matched : step.fallback;
                    continue;
                }
                if (step.state != null) return step.state;
                IBlockState state = step.rule.apply(context);
                if (state != null) return state;
                cursor = step.fallback;
            }
            return null;
        }

        private static final class Step {
            private final Condition condition;
            private final int slot;
            private final IBlockState state;
            private final Rule rule;
            private final int matched;
            private final int fallback;

            Step(Condition condition, IBlockState state, Rule rule, int matched, int fallback) {
                if (condition instanceof ColumnCondition) {
                    ColumnCondition column = (ColumnCondition) condition;
                    this.condition = column.test;
                    slot = column.slot;
                } else {
                    this.condition = condition;
                    slot = -1;
                }
                this.state = state;
                this.rule = rule;
                this.matched = matched;
                this.fallback = fallback;
            }
        }
    }

    private final class NoiseSlot {
        private final int index;
        private final String id;
        private final boolean is3d;

        NoiseSlot(int index, String id, boolean is3d) {
            this.index = index;
            this.id = id;
            this.is3d = is3d;
        }

        double sample(Context context) {
            int epoch = is3d ? context.heightEpoch : context.columnEpoch;
            if (context.noiseEpochs[index] != epoch) {
                double value = data.sampleNoise(id, context.blockX, is3d ? context.blockY : 0, context.blockZ);
                context.noiseValues[index] = value;
                context.noiseEpochs[index] = epoch;
            }
            return context.noiseValues[index];
        }
    }

    private final class Context {
        private final ModernTerrainBuffer chunk;
        private final Biome[] biomes;
        private final FFDBiomeTerrainBridge terrainBridge;
        private final int[] heights;
        private final int[] preliminarySurfaceCache = new int[4];
        private final FFDVerticalBiomePages verticalBiomeChunks;
        private final FFDVerticalBiomeZoomer.Column verticalBiomeColumn;
        private final SurfaceBiomeWindow verticalWindow = new SurfaceBiomeWindow();
        private final int startX;
        private final int startZ;
        private final double[] noiseValues = new double[noiseSlotCount];
        private final int[] noiseEpochs = new int[noiseSlotCount];
        private final byte[] columnTests = new byte[columnTestCount];
        private final int[] depthLimits = new int[columnLimits.size()];
        private int columnEpoch;
        private int heightEpoch;

        private int localX;
        private int localZ;
        private int blockX;
        private int blockZ;
        private int blockY;
        private int surfaceDepth;
        private double surfaceSecondaryFactor = 0.5D;
        private int minSurfaceLevel;
        private int waterHeight;
        @Nullable
        private SurfaceColumn column;
        private int stoneDepthAbove;
        private Biome biome;
        private String biomeId;
        private FFDModernBiomeResolver.Sample surfaceSample;
        private boolean noVerticalBiomes;
        private boolean caveBandsPossible;
        private FFDVerticalBiome verticalBiome;
        private int preliminarySurfaceCellX = Integer.MIN_VALUE;
        private int preliminarySurfaceCellZ = Integer.MIN_VALUE;
        private boolean bandOffsetReady;
        private int bandOffset;

        private Context(ModernTerrainBuffer chunk, Biome[] biomes, FFDVerticalBiomeData verticalBiomes,
                        FFDBiomeTerrainBridge terrainBridge, int[] heights,
                        int startX, int startZ, FFDChunkLoadProgress progress) {
            this.chunk = chunk;
            this.biomes = biomes;
            this.terrainBridge = terrainBridge;
            this.heights = heights;
            this.startX = startX;
            this.startZ = startZ;
            verticalBiomeChunks = new FFDVerticalBiomePages(startX >> 4, startZ >> 4, verticalBiomes,
                verticalBiomeSampler, progress == null ? null : progress::recordNoiseBiomes);
            verticalBiomeColumn = new FFDVerticalBiomeZoomer.Column(biomeZoomSeed, this::rawVerticalBiome);
        }

        void moveToColumn(int blockX, int blockZ) {
            this.blockX = blockX;
            this.blockZ = blockZ;
            verticalBiomeColumn.setXZ(blockX, blockZ);
            verticalWindow.setXZ(blockX, blockZ, verticalBiomeChunks);
            // Pages are frozen during the surface pass. An unloaded corner still requires zoom sampling.
            noVerticalBiomes = verticalWindow.isUniformNone();
            caveBandsPossible = verticalWindow.mayContainCaveBands();
            bandOffsetReady = false;
            ++columnEpoch;
            Arrays.fill(columnTests, (byte) 0);
        }

        public void updateXZ(int localX, int localZ) {
            this.localX = localX;
            this.localZ = localZ;
            moveToColumn(startX + localX, startZ + localZ);
            biome = biomes[index(localX, localZ)];
            ResourceLocation registryName = biome.getRegistryName();
            biomeId = registryName == null ? "" : registryName.toString();
            surfaceSample = null;
            double surface = surfaceNoise.sample(this);
            surfaceDepth = (int) (surface * 2.75D + 3.0D
                    + data.positionalRandomAt(blockX, 0, blockZ).nextDouble() * 0.25D);
            surfaceSecondaryFactor = (secondaryNoise.sample(this) + 1.0D) * 0.5D;
            minSurfaceLevel = interpolatedPreliminarySurface(blockX, blockZ) + surfaceDepth - 8;
            updateColumnLimits();
        }

        void updateColumnLimits() {
            Object[] limits = columnLimits.elements();
            for (int i = 0; i < depthLimits.length; i++) {
                @SuppressWarnings("unchecked")
                ToIntFunction<Context> limit = (ToIntFunction<Context>) limits[i];
                depthLimits[i] = limit.applyAsInt(this);
            }
        }

        boolean onCeiling(int limit) {
            // The dedicated deep-cave band pass supplies depth zero for both axes.
            return column == null ? limit >= 0 : column.ceilingWithin(blockY, limit);
        }

        public void updateY(int stoneDepthAbove, int waterHeight, int blockY) {
            this.stoneDepthAbove = stoneDepthAbove;
            this.waterHeight = waterHeight;
            this.blockY = blockY;
            verticalBiome = null;
            ++heightEpoch;
        }

        public FFDVerticalBiome sampledVerticalBiome() {
            if (verticalBiome == null) {
                verticalBiome = noVerticalBiomes ? FFDVerticalBiome.NONE
                    : verticalBiomeColumn.getBiome(blockY);
            }
            return verticalBiome;
        }

        public FFDVerticalBiome rawVerticalBiome(int quartX, int quartY, int quartZ) {
            int chunkX = Math.floorDiv(quartX, FFDVerticalBiomeData.CELLS_X);
            int chunkZ = Math.floorDiv(quartZ, FFDVerticalBiomeData.CELLS_Z);
            FFDVerticalBiomeData data = verticalBiomeChunks.get(chunkX, chunkZ);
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

        IBlockState clayBand() {
            if (!bandOffsetReady) {
                bandOffset = clayBandOffset(blockX, blockZ);
                bandOffsetReady = true;
            }
            return clayBands[Math.floorMod(blockY + bandOffset, clayBands.length)];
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

        boolean matchesSurfaceBiomes(String[] targets) {
            for (String target : targets) {
                if (matchesSurfaceBiome(target)) return true;
            }
            return false;
        }

        public boolean matchesSurfaceBiome(String target) {
            if (!target.startsWith("minecraft:")) {
                return target.equals(biomeId);
            }
            if (surfaceSample == null) {
                surfaceSample = chunk.surfaceSample(terrainBridge, blockX, blockZ);
            }
            return terrainBridge.matchesModernBiome(surfaceSample, target);
        }

    }

    public static double lerp(double amount, double first, double second) {
        return first + amount * (second - first);
    }
}
