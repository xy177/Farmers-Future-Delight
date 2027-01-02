package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.structure.MapGenNetherBridge;
import net.minecraft.world.gen.structure.MapGenStructure;
import net.minecraft.world.gen.structure.StructureStart;
import net.minecraft.world.storage.loot.LootTableList;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.nether.NetherApiCompat;
import xy177.farmersfuturedelight.common.world.nether.NetherGeneration;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDNetherStructures {
    public static final String BASTION_NAME = "FFDBastionRemnant";
    static final int SPACING = 27;
    static final int SEPARATION = 4;
    static final int SALT = 30084232;
    private static final Map<World, Bastion> BASTIONS = new WeakHashMap<>();
    private static final Set<ResourceLocation> LOOT_TABLES = new ObjectOpenHashSet<>();

    private FFDNetherStructures() {
    }

    public static void init() {
        for (String name : new String[] {"bastion_bridge", "bastion_hoglin_stable", "bastion_other", "bastion_treasure", "ruined_portal"}) {
            LOOT_TABLES.add(LootTableList.register(new ResourceLocation(FarmerFutureDelight.MODID, "chests/" + name)));
        }
    }

    public static boolean isLootTable(ResourceLocation id) { return LOOT_TABLES.contains(id); }

    public static boolean bastionsEnabled() {
        return FFDConfig.bastionRemnantMode != FFDConfig.FeatureMode.DISABLED
                && FFDItems.effectiveBlockState(FFDBlocks.BLACKSTONE) != null
                && FFDItems.effectiveBlockState(FFDBlocks.BASALT) != null;
    }

    public static boolean generatesBastions(World world) {
        return world instanceof WorldServer && (NetherGeneration.isModern(world) || NetherApiCompat.isWorld(world)) && bastionsEnabled()
                && world.getWorldInfo().isMapFeaturesEnabled();
    }

    public static boolean candidate(World world, int chunkX, int chunkZ) {
        return FFDSpacedStructure.placement(world.getSeed(), Math.floorDiv(chunkX, SPACING),
                Math.floorDiv(chunkZ, SPACING), SPACING, SPACING - SEPARATION, SALT) == ChunkPos.asLong(chunkX, chunkZ);
    }

    public static int firstChoice(World world, int chunkX, int chunkZ) {
        Random random = new Random(world.getSeed());
        long first = random.nextLong();
        long second = random.nextLong();
        random.setSeed((long) chunkX * first ^ (long) chunkZ * second ^ world.getSeed());
        return random.nextInt(5);
    }

    public static boolean bastionBiome(World world, int chunkX, int chunkZ) {
        if (NetherGeneration.isModern(world)) {
            return NetherGeneration.source(world).get(chunkX * 16 + 8, 33, chunkZ * 16 + 8) != FFDVerticalBiome.BASALT_DELTAS;
        }
        Biome biome = world.getBiomeProvider().getBiome(new BlockPos(chunkX * 16 + 8, 33, chunkZ * 16 + 8));
        return NetherApiCompat.verticalBiome(biome) != FFDVerticalBiome.BASALT_DELTAS;
    }

    public static MapGenNetherBridge fortress() { return new Fortress(); }

    static boolean fortressChoice(World world, int x, int z) {
        return !bastionsEnabled() || firstChoice(world, x, z) < 2 || !bastionBiome(world, x, z);
    }

    public static MapGenStructure bastion() { return new Bastion(); }

    static FFDStructurePlans.Rule layout(WorldServer world) {
        return new Bastion().layout(world);
    }

    public static void prepare(World world, int chunkX, int chunkZ) {
        if (FFDStructureQueries.binding(world, BASTION_NAME) == null && bastionsEnabled()) {
            BASTIONS.computeIfAbsent(world, ignored -> new Bastion()).generate(world, chunkX, chunkZ, null);
        }
    }

    public static void populate(World world, int chunkX, int chunkZ, Random random) {
        if (FFDStructureQueries.binding(world, BASTION_NAME) == null && bastionsEnabled()) {
            BASTIONS.computeIfAbsent(world, ignored -> new Bastion()).generateStructure(world, random, new ChunkPos(chunkX, chunkZ));
        }
    }

    public static boolean isBastion(String name) {
        return "Bastion_Remnant".equals(name) || BASTION_NAME.equals(name)
                || "bastion_remnant".equals(name) || "farmers_future_delight:bastion_remnant".equals(name);
    }

    @Nullable public static BlockPos locate(World world, BlockPos pos, boolean unexplored) {
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(world, BASTION_NAME);
        if (index != null) return index.locate(BASTION_NAME, "", pos, unexplored, 100);
        if (!generatesBastions(world)) return null;
        if (NetherApiCompat.isWorld(world)) {
            return ((WorldServer) world).getChunkProvider().chunkGenerator
                    .getNearestStructurePos(world, BASTION_NAME, pos, unexplored);
        }
        return BASTIONS.computeIfAbsent(world, ignored -> new Bastion()).getNearestStructurePos(world, pos, unexplored);
    }

    public static boolean inside(World world, BlockPos pos) {
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(world, BASTION_NAME);
        if (index != null) return index.inside(BASTION_NAME, "", pos, false);
        if (!generatesBastions(world)) return false;
        if (NetherApiCompat.isWorld(world)) {
            return ((WorldServer) world).getChunkProvider().chunkGenerator.isInsideStructure(world, BASTION_NAME, pos);
        }
        Bastion bastion = BASTIONS.computeIfAbsent(world, ignored -> new Bastion());
        bastion.generate(world, pos.getX() >> 4, pos.getZ() >> 4, null);
        return bastion.isInsideStructure(pos);
    }

    @SubscribeEvent public static void unload(WorldEvent.Unload event) { BASTIONS.remove(event.getWorld()); }

    private static final ResourceLocation BASTION_POOL = new ResourceLocation(FarmerFutureDelight.MODID, "bastion/starts");
    private static final int BASTION_DISTANCE = 80;

    static int referenceRadius(WorldServer world) {
        return FFDJigsawPlacement.referenceRadius(world, BASTION_POOL, null, BASTION_DISTANCE);
    }

    private static final class Fortress extends MapGenNetherBridge {
        @Override public boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
            return candidate(world, chunkX, chunkZ) && fortressChoice(world, chunkX, chunkZ);
        }

        @Override
        public BlockPos getNearestStructurePos(@Nonnull World level, @Nonnull BlockPos pos, boolean unexplored) {
            FFDStructureQueries.Binding index = FFDStructureQueries.binding(level, FFDStructureQueries.FORTRESS);
            if (index != null) return index.locate(FFDStructureQueries.FORTRESS, "", pos, unexplored, 100);
            world = level;
            return findNearestStructurePosBySpacing(level, this, pos, SPACING, SEPARATION, SALT, false, 100, unexplored);
        }
    }

    private static final class Bastion extends MapGenStructure {
        private FFDStructurePlans.Rule layout(WorldServer level) {
            world = level;
            return new FFDStructurePlans.Rule(BASTION_NAME, range, SPACING, SPACING - SEPARATION, SALT,
                    false, null, (plans, x, z) -> canSpawnStructureAtCoords(x, z), (x, z, seed) -> {
                        rand.setSeed(seed);
                        rand.nextInt();
                        return (FFDJigsawStructureStart) getStructureStart(x, z);
                    });
        }
        @Override public String getStructureName() { return BASTION_NAME; }

        @Override
        public boolean isInsideStructure(@Nonnull BlockPos pos) {
            FFDStructureQueries.Binding index = FFDStructureQueries.binding(world, BASTION_NAME);
            return index == null ? super.isInsideStructure(pos) : index.inside(BASTION_NAME, "", pos, false);
        }

        @Override
        public boolean isPositionInStructure(@Nonnull World level, @Nonnull BlockPos pos) {
            FFDStructureQueries.Binding index = FFDStructureQueries.binding(level, BASTION_NAME);
            return index == null ? super.isPositionInStructure(level, pos) : index.inside(BASTION_NAME, "", pos, true);
        }
        @Override public boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
            return candidate(world, chunkX, chunkZ) && firstChoice(world, chunkX, chunkZ) >= 2 && bastionBiome(world, chunkX, chunkZ);
        }
        @Override protected StructureStart getStructureStart(int chunkX, int chunkZ) {
            return new FFDJigsawStructureStart((WorldServer) world, rand, chunkX, chunkZ,
                BASTION_POOL, 6, getStructureName(), 33, BASTION_DISTANCE);
        }

        @Override
        public BlockPos getNearestStructurePos(@Nonnull World level, @Nonnull BlockPos pos, boolean unexplored) {
            FFDStructureQueries.Binding index = FFDStructureQueries.binding(level, BASTION_NAME);
            if (index != null) return index.locate(BASTION_NAME, "", pos, unexplored, 100);
            world = level;
            return findNearestStructurePosBySpacing(level, this, pos, SPACING, SEPARATION, SALT, false, 100, unexplored);
        }
    }
}

