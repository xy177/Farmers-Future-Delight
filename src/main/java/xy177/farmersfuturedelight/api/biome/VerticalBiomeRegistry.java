package xy177.farmersfuturedelight.api.biome;

import java.util.Arrays;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;

public final class VerticalBiomeRegistry {
    private static final Map<ResourceLocation, VerticalBiomeDefinition> FORGE_DEFINITIONS = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, BiPredicate<World, BlockPos>> SEAGRASS_FILTERS = new ConcurrentHashMap<>();
    private static volatile BiPredicate<World, BlockPos> kelpFilter;
    private static final Map<ResourceLocation, Predicate<BlockPos>> UNDERWATER_MAGMA_FILTERS = new ConcurrentHashMap<>();
    private static final Set<Block> CARVER_PROTECTED_BLOCKS = ConcurrentHashMap.newKeySet();
    private static volatile long terrainRevision;

    private VerticalBiomeRegistry() {
    }

    public static VerticalBiomeDefinition register(VerticalBiomeDefinition definition) {
        FFDVerticalBiome.register(Objects.requireNonNull(definition, "definition"));
        return definition;
    }

    @Nullable
    public static VerticalBiomeDefinition get(ResourceLocation registryName) {
        return FFDVerticalBiome.byRegistryName(registryName).definition();
    }

    public static Collection<VerticalBiomeDefinition> getEntries() {
        return FFDVerticalBiome.definitions();
    }

    @Nullable
    public static VerticalBiomeDefinition getBiome(World world, BlockPos pos) {
        ResourceLocation override = FFDVerticalBiomeManager.getOverride(world, pos);
        if (override == null) return FFDVerticalBiomeManager.getNaturalBiome(world, pos).definition();
        VerticalBiomeDefinition definition = get(override);
        if (definition != null) return definition;
        return ForgeRegistries.BIOMES.containsKey(override) ? FORGE_DEFINITIONS.computeIfAbsent(override,
                id -> VerticalBiomeDefinition.builder(id).category(VerticalBiomeDefinition.Category.SURFACE).build()) : null;
    }

    public static boolean isBiome(World world, BlockPos pos, ResourceLocation registryName) {
        VerticalBiomeDefinition biome = getBiome(world, pos);
        return biome != null && biome.getRegistryName().equals(registryName);
    }

    public static void registerSeagrassFilter(ResourceLocation biomeId, BiPredicate<World, BlockPos> filter) {
        SEAGRASS_FILTERS.merge(biomeId, filter, BiPredicate::and);
    }

    public static boolean allowsSeagrass(World world, BlockPos pos) {
        return allowsSeagrass(world, pos, null);
    }

    public static boolean allowsSeagrass(World world, BlockPos pos,
                                          @Nullable Function<BlockPos, VerticalBiomeDefinition> lookup) {
        if (SEAGRASS_FILTERS.isEmpty()) return true;
        VerticalBiomeDefinition biome = lookup == null ? getBiome(world, pos) : lookup.apply(pos);
        BiPredicate<World, BlockPos> filter = biome == null ? null : SEAGRASS_FILTERS.get(biome.getRegistryName());
        return filter == null || filter.test(world, pos);
    }

    public static synchronized void registerKelpFilter(BiPredicate<World, BlockPos> filter) {
        Objects.requireNonNull(filter, "filter");
        kelpFilter = kelpFilter == null ? filter : kelpFilter.and(filter);
    }

    public static boolean hasKelpFilter() { return kelpFilter != null; }

    public static boolean hasSeagrassFilters() { return !SEAGRASS_FILTERS.isEmpty(); }

    public static boolean allowsKelp(World world, BlockPos pos) {
        BiPredicate<World, BlockPos> filter = kelpFilter;
        return filter == null || filter.test(world, pos);
    }

    public static synchronized void registerUnderwaterMagmaFilter(ResourceLocation biomeId, Predicate<BlockPos> filter) {
        UNDERWATER_MAGMA_FILTERS.merge(biomeId, filter, Predicate::and);
        terrainRevision++;
    }

    public static boolean hasUnderwaterMagmaFilters() {
        return !UNDERWATER_MAGMA_FILTERS.isEmpty();
    }

    public static boolean allowsUnderwaterMagma(@Nullable ResourceLocation biomeId, BlockPos pos) {
        Predicate<BlockPos> filter = biomeId == null ? null : UNDERWATER_MAGMA_FILTERS.get(biomeId);
        return filter == null || filter.test(pos);
    }

    public static synchronized void registerCarverProtectedBlock(Block block) {
        if (CARVER_PROTECTED_BLOCKS.add(block)) terrainRevision++;
    }

    public static long terrainRevision() {
        return terrainRevision;
    }

    public static synchronized String[] terrainBindings() {
        String[] result = new String[CARVER_PROTECTED_BLOCKS.size() + UNDERWATER_MAGMA_FILTERS.size()];
        int i = 0;
        for (Block block : CARVER_PROTECTED_BLOCKS) {
            result[i++] = "carver:" + Objects.requireNonNull(block.getRegistryName(), "Unregistered protected block");
        }
        for (ResourceLocation id : UNDERWATER_MAGMA_FILTERS.keySet()) result[i++] = "magma:" + id;
        Arrays.sort(result);
        return result;
    }

    public static boolean isCarverProtected(Block block) {
        return CARVER_PROTECTED_BLOCKS.contains(block);
    }

    public static int setBiomes(WorldServer world, Map<BlockPos, ResourceLocation> biomes) {
        return FFDVerticalBiomeManager.setBiomes(world, biomes);
    }
}
