package xy177.farmersfuturedelight.common.worldgen;

import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.MapGenStructure;
import net.minecraft.world.gen.structure.StructureStart;
import net.minecraft.world.storage.loot.LootTableList;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.common.world.deep.DeepCaves;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class MapGenFFDAncientCity extends MapGenStructure {
    private static final Logger LOGGER = LogManager.getLogger("FFD Ancient City");
    private static final String NAME = "FFDAncientCity";
    private static final ResourceLocation START_POOL = new ResourceLocation(FarmerFutureDelight.MODID, "ancient_city/city_center");
    private static final ResourceLocation ANCHOR = new ResourceLocation(FarmerFutureDelight.MODID, "city_anchor");
    private static final int SPACING = 24;
    private static final int SEPARATION = 8;
    private static final int SALT = 20083232;
    private static final int ANCHOR_Y = -27;
    private static final int DEPTH = 7;
    private static final int MAX_DISTANCE = 116;
    private static final Map<World, Optional<MapGenFFDAncientCity>> GENERATORS = new WeakHashMap<>();
    private boolean valid = true;

    private MapGenFFDAncientCity() {
        range = (MAX_DISTANCE + 15) / 16 + 1;
    }

    static void init() {
        LootTableList.register(new ResourceLocation(FarmerFutureDelight.MODID, "chests/ancient_city"));
        LootTableList.register(new ResourceLocation(FarmerFutureDelight.MODID, "chests/ancient_city_ice_box"));
    }

    public static boolean matches(String name) {
        return NAME.equals(name) || "Ancient_City".equals(name) || "ancient_city".equals(name)
                || "minecraft:ancient_city".equals(name) || "farmers_future_delight:ancient_city".equals(name);
    }

    @Nullable
    public static MapGenFFDAncientCity generator(World world) {
        if (!(world instanceof WorldServer) || !world.getWorldInfo().isMapFeaturesEnabled()
                || !(world.provider.getDimension() == 0 && FFDHeightHooks.isExtended(world) || DeepCaves.isDeepCaves(world))) {
            return null;
        }
        return GENERATORS.computeIfAbsent(world, level -> FFDJigsawPlacement.hasPool((WorldServer) level, START_POOL)
                ? Optional.of(new MapGenFFDAncientCity()) : Optional.empty()).orElse(null);
    }

    public static void populate(World world, int chunkX, int chunkZ) {
        MapGenFFDAncientCity generator = generator(world);
        if (generator == null) return;
        generator.generate(world, chunkX, chunkZ, null);
        generator.generateStructure(world, new Random(world.getSeed() ^ (long) chunkX * 341873128712L
                ^ (long) chunkZ * 132897987541L ^ SALT), new ChunkPos(chunkX, chunkZ));
    }

    static int addTerrain(World world, int chunkX, int chunkZ, FFDStructureBeard.Builder builder) {
        MapGenFFDAncientCity generator = generator(world);
        if (generator == null) return -1;
        generator.collectTerrain(world, chunkX, chunkZ, builder);
        return generator.range;
    }

    public static FFDStructureBeard deepCavesTerrain(World world, int chunkX, int chunkZ) {
        MapGenFFDAncientCity generator = generator(world);
        if (generator == null) return FFDStructureBeard.EMPTY;
        FFDStructureBeard.Builder builder = new FFDStructureBeard.Builder(chunkX, chunkZ, 0, DeepCaves.ROOF);
        generator.collectTerrain(world, chunkX, chunkZ, builder);
        return builder.build();
    }

    public void collectTerrain(World world, int chunkX, int chunkZ, FFDStructureBeard.Builder builder) {
        generate(world, chunkX, chunkZ, null);
        for (int nearbyX = chunkX - range; nearbyX <= chunkX + range; nearbyX++) {
            for (int nearbyZ = chunkZ - range; nearbyZ <= chunkZ + range; nearbyZ++) {
                StructureStart start = structureMap.get(ChunkPos.asLong(nearbyX, nearbyZ));
                if (start instanceof FFDJigsawStructureStart) ((FFDJigsawStructureStart) start).addTerrain(builder, true);
            }
        }
    }

    @Nullable
    public static BlockPos locate(World world, BlockPos position, boolean unexplored) {
        return locate(world, position, unexplored, 100);
    }

    @Nullable
    static BlockPos locate(World world, BlockPos position, boolean unexplored, int radius) {
        MapGenFFDAncientCity generator = generator(world);
        return generator == null ? null : generator.findNearest(world, position, unexplored, radius);
    }

    public static boolean inside(World world, BlockPos position) {
        MapGenFFDAncientCity generator = generator(world);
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

    @Nullable
    @Override
    public BlockPos getNearestStructurePos(World world, BlockPos position, boolean unexplored) {
        return findNearest(world, position, unexplored, 100);
    }

    @Nullable
    public BlockPos findNearest(World world, BlockPos position, boolean unexplored, int radius) {
        if (!valid) return null;
        this.world = world;
        BlockPos found = findNearestStructurePosBySpacing(world, this, position, SPACING, SEPARATION, SALT,
                false, radius, unexplored);
        if (found == null) return null;
        int chunkX = found.getX() >> 4;
        int chunkZ = found.getZ() >> 4;
        generate(world, chunkX, chunkZ, null);
        StructureStart start = structureMap.get(ChunkPos.asLong(chunkX, chunkZ));
        return start != null && start.isSizeableStructure() ? anchor(world, chunkX, chunkZ) : null;
    }

    @Override
    protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
        if (!valid) return false;
        int regionX = Math.floorDiv(chunkX, SPACING);
        int regionZ = Math.floorDiv(chunkZ, SPACING);
        Random placement = new Random(world.getSeed() + regionX * 341873128712L + regionZ * 132897987541L + SALT);
        return chunkX == regionX * SPACING + placement.nextInt(SPACING - SEPARATION)
                && chunkZ == regionZ * SPACING + placement.nextInt(SPACING - SEPARATION)
                && FFDVerticalBiomeManager.isBiome(world, anchor(world, chunkX, chunkZ), FFDVerticalBiome.DEEP_DARK);
    }

    @Override
    protected StructureStart getStructureStart(int chunkX, int chunkZ) {
        try {
            return new FFDJigsawStructureStart((WorldServer) world, rand, chunkX, chunkZ, START_POOL, ANCHOR,
                    DEPTH, NAME, anchor(world, chunkX, chunkZ).getY(), MAX_DISTANCE);
        } catch (IllegalArgumentException invalidTemplate) {
            valid = false;
            LOGGER.error("Cannot generate {} with template pool {}", NAME, START_POOL, invalidTemplate);
            return new FFDJigsawStructureStart();
        }
    }

    public static BlockPos anchor(World world, int chunkX, int chunkZ) {
        int height = ANCHOR_Y + (DeepCaves.isDeepCaves(world) ? DeepCaves.OFFSET : 0);
        return new BlockPos(chunkX << 4, height, chunkZ << 4);
    }
}
