package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.init.Biomes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureStart;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.IntBinaryOperator;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class MapGenFFDTrailRuins extends FFDSpacedStructure {
    private static final Logger LOGGER = LogManager.getLogger("FFD Trail Ruins");
    private static final String NAME = FFDStructureQueries.TRAIL_RUINS;
    private static final ResourceLocation START_POOL = new ResourceLocation("minecraft:trail_ruins/tower");
    private static final int SPACING = 34;
    private static final int SEPARATION = 8;
    private static final int SALT = 83469867;
    private static final int DEPTH = 7;
    private static final int START_Y_OFFSET = -15;
    private static final Map<World, Optional<MapGenFFDTrailRuins>> GENERATORS = new WeakHashMap<>();
    private boolean valid = true;

    static int referenceRadius(WorldServer world) {
        return FFDJigsawPlacement.referenceRadius(world, START_POOL, null, FFDJigsawStructureStart.PROJECTED_MAX_DISTANCE);
    }

    MapGenFFDTrailRuins() {
        super(SPACING, SEPARATION, SALT);
        structureMap = FFDStructureStarts.index(structureMap, false);
        range = 7;
    }

    static boolean matches(String name) {
        return NAME.equals(name) || "Trail_Ruins".equals(name) || "trail_ruins".equals(name)
                || "minecraft:trail_ruins".equals(name) || "farmers_future_delight:trail_ruins".equals(name);
    }

    @Nullable
    public static MapGenFFDTrailRuins generator(World world) {
        if (!(world instanceof WorldServer) || world.provider.getDimension() != 0
                || !(FFDHeightHooks.isExtended(world) || FFDConfig.legacyTrailRuinsGeneration)
                || !world.getWorldInfo().isMapFeaturesEnabled() || FFDStructureTerrain.isSampling()) return null;
        return GENERATORS.computeIfAbsent(world, level -> {
            WorldServer server = (WorldServer) level;
            if (!FFDJigsawPlacement.hasPool(server, START_POOL) || FFDStructureTerrain.heights(server) == null) {
                return Optional.empty();
            }
            return Optional.of(new MapGenFFDTrailRuins());
        }).orElse(null);
    }

    static void populate(World world, int chunkX, int chunkZ) {
        if (FFDStructureQueries.binding(world, NAME) != null) return;
        MapGenFFDTrailRuins generator = generator(world);
        if (generator == null || !generator.valid) return;
        generator.generate(world, chunkX, chunkZ, null);
        generator.populateStarts(world, chunkX, chunkZ);
    }

    static int addTerrain(World world, int chunkX, int chunkZ, FFDStructureBeard.Builder builder) {
        if (FFDStructureQueries.binding(world, NAME) != null) return -1;
        MapGenFFDTrailRuins generator = generator(world);
        if (generator == null || !generator.valid) return -1;
        generator.generate(world, chunkX, chunkZ, null);
        FFDStructureStarts.addTerrain(generator.structureMap, chunkX, chunkZ, generator.range, false,
                builder, FFDStructureBeard.Adjustment.BURY);
        return generator.range;
    }

    @Nullable
    static BlockPos locate(World world, BlockPos position, boolean unexplored) {
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(world, NAME);
        if (index != null) return index.locate(NAME, "", position, unexplored, 100);
        MapGenFFDTrailRuins generator = generator(world);
        return generator == null ? null : generator.getNearestStructurePos(world, position, unexplored);
    }

    static boolean inside(World world, BlockPos position) {
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(world, NAME);
        if (index != null) return index.inside(NAME, "", position, false);
        MapGenFFDTrailRuins generator = generator(world);
        if (generator == null) return false;
        generator.generate(world, position.getX() >> 4, position.getZ() >> 4, null);
        return generator.isInsideStructure(position);
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        if (!event.getWorld().isRemote) GENERATORS.remove(event.getWorld());
    }

    @Override
    public String getStructureName() {
        return NAME;
    }

    @Override
    @Nullable
    public BlockPos getNearestStructurePos(@Nonnull World world, @Nonnull BlockPos position, boolean unexplored) {
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(world, NAME);
        if (index != null) return index.locate(NAME, "", position, unexplored, 100);
        if (!valid) return null;
        this.world = world;
        BlockPos found = findNearestStructurePosBySpacing(world, this, position, SPACING, SEPARATION, SALT,
                false, 100, unexplored);
        if (found == null) return null;
        int chunkX = found.getX() >> 4;
        int chunkZ = found.getZ() >> 4;
        generate(world, chunkX, chunkZ, null);
        StructureStart start = structureMap.get(ChunkPos.asLong(chunkX, chunkZ));
        if (start == null || !start.isSizeableStructure()) return null;
        StructureBoundingBox root = start.getComponents().get(0).getBoundingBox();
        return new BlockPos(root.minX + (root.maxX - root.minX) / 2, root.minY,
                root.minZ + (root.maxZ - root.minZ) / 2);
    }

    @Override
    public boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
        if (!valid || !isRegionCandidate(chunkX, chunkZ)) return false;
        Biome biome = world.getBiomeProvider().getBiome(new BlockPos((chunkX << 4) + 8, 0, (chunkZ << 4) + 8));
        return biome == Biomes.TAIGA || biome == Biomes.TAIGA_HILLS || biome == Biomes.MUTATED_TAIGA
                || biome == Biomes.COLD_TAIGA || biome == Biomes.COLD_TAIGA_HILLS || biome == Biomes.MUTATED_TAIGA_COLD
                || biome == Biomes.REDWOOD_TAIGA || biome == Biomes.REDWOOD_TAIGA_HILLS
                || biome == Biomes.MUTATED_REDWOOD_TAIGA || biome == Biomes.MUTATED_REDWOOD_TAIGA_HILLS
                || biome == Biomes.MUTATED_BIRCH_FOREST || biome == Biomes.MUTATED_BIRCH_FOREST_HILLS
                || biome == Biomes.JUNGLE || biome == Biomes.JUNGLE_HILLS;
    }

    @Override
    protected StructureStart getStructureStart(int chunkX, int chunkZ) {
        try {
            WorldServer server = (WorldServer) world;
            IntBinaryOperator heights = FFDStructureTerrain.heights(server);
            if (heights == null) return new FFDJigsawStructureStart();
            return new FFDJigsawStructureStart(server, rand, chunkX, chunkZ, START_POOL, DEPTH, NAME,
                    (blockX, blockZ) -> heights.applyAsInt(blockX, blockZ) + START_Y_OFFSET + 1, false, false);
        } catch (IllegalArgumentException invalidTemplate) {
            if (planning) throw invalidTemplate;
            valid = false;
            LOGGER.error("Cannot generate {} with template pool {}", NAME, START_POOL, invalidTemplate);
            return new FFDJigsawStructureStart();
        }
    }
}
