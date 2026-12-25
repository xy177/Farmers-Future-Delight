package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.structure.MapGenStructureData;
import net.minecraft.world.gen.structure.MapGenStructureIO;
import net.minecraft.world.gen.structure.MapGenVillage;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.terraingen.InitMapGenEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCompat;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.entity.EntityPillager;
import xy177.farmersfuturedelight.common.raid.RaiderSpawnConfiguration;
import xy177.farmersfuturedelight.common.registry.FFDEntities;
import xy177.farmersfuturedelight.common.world.FFDWorldTypes;
import xy177.farmersfuturedelight.common.world.FFDWorldgenTerrain;
import xy177.farmersfuturedelight.common.world.modern.FFDChunkLoadProgress;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDModernStructures {
    private static final Map<World, MapGenFFDPillagerOutpost> OUTPOSTS = new WeakHashMap<>();
    private static final Map<World, Set<FFDJigsawStructureStart>> PENDING = new WeakHashMap<>();
    private static final Set<World> CHANGED = Collections.newSetFromMap(new WeakHashMap<World, Boolean>());
    private static boolean initialized;

    private FFDModernStructures() {
    }

    @Nullable
    public static Class<? extends EntityLiving> pillagerType() {
        if (FFDEntities.isLocalPillagerEnabled()) return EntityPillager.class;
        if (FFDConfig.pillagerMode != FFDConfig.FeatureMode.AUTO) return null;
        EntityEntry external = FFDCompat.getExternalEntityEntry(FFDCompat.Feature.PILLAGER, "pillager");
        Class<? extends Entity> type = external == null ? null : external.getEntityClass();
        return type != null && EntityLiving.class.isAssignableFrom(type) ? type.asSubclass(EntityLiving.class) : null;
    }

    public static synchronized void init() {
        if (initialized) return;
        initialized = true;
        MinecraftForge.TERRAIN_GEN_BUS.register(FFDModernStructures.class);
        FFDNetherStructures.init();
        MapGenFFDRuinedPortal.init();
        MapGenFFDAncientCity.init();
        FFDAbandonedCampLoot.register();
        MapGenStructureIO.registerStructure(FFDJigsawStructureStart.class, "FFDJigsawStructure");
        MapGenStructureIO.registerStructureComponent(FFDJigsawPlacement.SavedPiece.class, "FFDJigsawPiece");
    }

    static boolean supported(World world) {
        if (!(world instanceof WorldServer) || world.provider.getDimension() != 0
                || !world.getWorldInfo().isMapFeaturesEnabled()) return false;
        return supported(world, FFDStructureTerrain.generator((WorldServer) world));
    }

    static boolean supported(World world, IChunkGenerator generator) {
        if (!(world instanceof WorldServer) || world.provider.getDimension() != 0
                || !world.getWorldInfo().isMapFeaturesEnabled() || generator == null) return false;
        WorldType type = world.getWorldType();
        boolean standardWorldType = type == WorldType.DEFAULT || type == WorldType.DEFAULT_1_1
                || type == WorldType.LARGE_BIOMES || type == WorldType.AMPLIFIED
                || type == WorldType.CUSTOMIZED || type == FFDWorldTypes.EXTENDED;
        boolean standardGenerator = generator.getClass() == ChunkGeneratorOverworld.class
                || generator instanceof FFDWorldgenTerrain;
        if (standardWorldType && standardGenerator) return true;
        return "BIOMESOP".equals(type.getName()) && FFDStructureTerrain.supportsBiomesOPlenty(generator);
    }

    public static FFDStructureBeard prepareTerrain(World world, ChunkGeneratorOverworld generator, int chunkX, int chunkZ) {
        return prepareTerrain(world, generator, chunkX, chunkZ, null);
    }

    public static FFDStructureBeard prepareTerrain(World world, ChunkGeneratorOverworld generator, int chunkX, int chunkZ,
                                                   @Nullable FFDChunkLoadProgress progress) {
        return prepareTerrain(world, generator, chunkX, chunkZ, progress, null);
    }

    public static FFDStructureBeard prepareTerrain(World world, ChunkGeneratorOverworld generator, int chunkX, int chunkZ,
                                                   @Nullable FFDChunkLoadProgress progress,
                                                   @Nullable FFDStructureBeard.Previews previews) {
        return prepareTerrain(world, generator, chunkX, chunkZ, progress, previews, null);
    }

    public static FFDStructureBeard prepareTerrain(World world, ChunkGeneratorOverworld generator, int chunkX, int chunkZ,
                                                   @Nullable FFDChunkLoadProgress progress,
                                                   @Nullable FFDStructureBeard.Previews previews,
                                                   @Nullable FFDStructureBeard predicted) {
        if (!supported(world, generator)) return FFDStructureBeard.EMPTY;
        FFDStructureBeard.Builder builder;
        try (FFDHeightHooks.WorldgenHeightScope ignored = FFDHeightHooks.enterExtendedWorldgenHeight()) {
            builder = new FFDStructureBeard.Builder(chunkX, chunkZ,
                FFDHeightHooks.minY(world), FFDHeightHooks.maxYExclusive(world), previews);
        }
        int scanRadius = -1;
        FFDModernVillageGenerator villages = FFDStructureHooks.villages(generator);
        if (villages != null && FFDStructureQueries.binding(world, FFDStructureQueries.VILLAGE) == null) {
            villages.generate(world, chunkX, chunkZ, null);
            scanRadius = villages.addTerrain(chunkX, chunkZ, builder);
        }
        if (FFDStructureQueries.binding(world, FFDStructureQueries.OUTPOST) == null && pillagerType() != null) {
            MapGenFFDPillagerOutpost outposts = OUTPOSTS.computeIfAbsent(world, ignored -> new MapGenFFDPillagerOutpost());
            outposts.generate(world, chunkX, chunkZ, null);
            scanRadius = Math.max(scanRadius, outposts.addTerrain(chunkX, chunkZ, builder));
        }
        scanRadius = Math.max(scanRadius, MapGenFFDAncientCity.addTerrain(world, chunkX, chunkZ, builder));
        scanRadius = Math.max(scanRadius, MapGenFFDTrialChambers.addTerrain(world, chunkX, chunkZ, builder));
        scanRadius = Math.max(scanRadius, MapGenFFDTrailRuins.addTerrain(world, chunkX, chunkZ, builder));
        scanRadius = Math.max(scanRadius, MapGenFFDAbandonedCamp.addTerrain(world, chunkX, chunkZ, builder));
        if (progress != null) {
            progress.recordStructureStarts(chunkX, chunkZ, Math.max(0, scanRadius));
            int index = progress.index(chunkX, chunkZ);
            if (index >= 0) progress.advance(index, FFDChunkLoadProgress.STRUCTURE_REFERENCES);
        }
        return builder.confirm(predicted);
    }

    public static boolean isOutpost(String name) {
        return "Pillager_Outpost".equals(name) || "FFDPillagerOutpost".equals(name)
                || "farmers_future_delight:pillager_outpost".equals(name);
    }

    public static BlockPos locateOutpost(World world, BlockPos position, boolean unexplored) {
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(world, FFDStructureQueries.OUTPOST);
        if (index != null) return index.locate(FFDStructureQueries.OUTPOST, "", position, unexplored, 100);
        if (!supported(world) || pillagerType() == null) return null;
        return OUTPOSTS.computeIfAbsent(world, ignored -> new MapGenFFDPillagerOutpost())
                .getNearestStructurePos(world, position, unexplored);
    }

    public static boolean insideOutpost(World world, BlockPos position) {
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(world, FFDStructureQueries.OUTPOST);
        if (index != null) return index.inside(FFDStructureQueries.OUTPOST, "", position, false);
        if (!supported(world) || pillagerType() == null) return false;
        MapGenFFDPillagerOutpost outposts = OUTPOSTS.computeIfAbsent(world, ignored -> new MapGenFFDPillagerOutpost());
        outposts.generate(world, position.getX() >> 4, position.getZ() >> 4, null);
        return outposts.isInsideStructure(position);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onVillageGeneratorInit(InitMapGenEvent event) {
        if (FFDConfig.modernVillageGeneration && event.getType() == InitMapGenEvent.EventType.VILLAGE
                && event.getNewGen().getClass() == MapGenVillage.class
                && !Loader.isModLoaded("villagenames")) {
            event.setNewGen(new FFDModernVillageGenerator());
        }
    }

    @SubscribeEvent
    public static void onWorldLoad(WorldEvent.Load event) {
        initializeWorld(event.getWorld());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onCreateSpawnPosition(WorldEvent.CreateSpawnPosition event) {
        initializeWorld(event.getWorld());
    }

    public static void initializeWorld(World world) {
        if (!(world instanceof WorldServer) || world.provider.getDimension() != 0
                || !world.getWorldInfo().isMapFeaturesEnabled()) return;
        IChunkGenerator generator = FFDStructureTerrain.generator((WorldServer) world);
        if (FFDStructureTerrain.supportsVillageTerrain(generator)) {
            FFDStructureHooks.installModernVillage(generator);
        }
        if (supported(world, generator) && pillagerType() != null) {
            OUTPOSTS.computeIfAbsent(world, ignored -> new MapGenFFDPillagerOutpost());
        }
    }

    public static void generate(World world, int chunkX, int chunkZ) {
        if (ModernGenerationBridge.managed(world)) return;
        MapGenFFDTrialChambers.populate(world, chunkX, chunkZ);
        MapGenFFDTrailRuins.populate(world, chunkX, chunkZ);
        MapGenFFDAbandonedCamp.populate(world, chunkX, chunkZ);
        if (FFDStructureQueries.binding(world, FFDStructureQueries.OUTPOST) != null
                || !supported(world) || pillagerType() == null) return;
        MapGenFFDPillagerOutpost generator = OUTPOSTS.computeIfAbsent(world, ignored -> new MapGenFFDPillagerOutpost());
        generator.generate(world, chunkX, chunkZ, null);
        generator.populateStarts(world, chunkX, chunkZ);
    }

    static void defer(World world, FFDJigsawStructureStart start) {
        PENDING.computeIfAbsent(world, ignored -> new HashSet<>()).add(start);
        CHANGED.add(world);
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!event.getWorld().isRemote && PENDING.containsKey(event.getWorld())) CHANGED.add(event.getWorld());
    }

    @SubscribeEvent
    public static void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer) || !CHANGED.remove(event.world)) return;
        if (ModernGenerationBridge.managed(event.world)) return;
        Set<FFDJigsawStructureStart> pending = PENDING.get(event.world);
        if (pending == null) return;
        Iterator<FFDJigsawStructureStart> iterator = pending.iterator();
        while (iterator.hasNext()) {
            FFDJigsawStructureStart start = iterator.next();
            if (FFDStructureQueries.binding(event.world, start.storage()) != null) continue;
            if (start.resume((WorldServer) event.world)) {
                MapGenFFDTrialChambers.resumeCaveVines(event.world, start);
                MapGenStructureData data = (MapGenStructureData) event.world.getPerWorldStorage()
                        .getOrLoadData(MapGenStructureData.class, start.storage());
                if (data != null) {
                    data.writeInstance(start.writeStructureComponentsToNBT(start.getChunkPosX(), start.getChunkPosZ()),
                            start.getChunkPosX(), start.getChunkPosZ());
                    data.markDirty();
                }
            }
            if (!start.hasPending()) iterator.remove();
        }
        if (pending.isEmpty()) PENDING.remove(event.world);
    }

    @SubscribeEvent
    public static void onPotentialSpawns(WorldEvent.PotentialSpawns event) {
        List<Biome.SpawnListEntry> spawns = RaiderSpawnConfiguration.outpostSpawns(event.getType());
        if (spawns == null) return;
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(event.getWorld(), FFDStructureQueries.OUTPOST);
        if (index != null) {
            if (!index.inside(FFDStructureQueries.OUTPOST, "", event.getPos(), true)) return;
        } else {
            MapGenFFDPillagerOutpost outpost = OUTPOSTS.get(event.getWorld());
            if (outpost == null || !outpost.isPositionInStructure(event.getWorld(), event.getPos())) return;
        }
        event.getList().clear();
        event.getList().addAll(spawns);
    }

    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        MapGenFFDAbandonedCamp.unload(event.getWorld());
        OUTPOSTS.remove(event.getWorld());
        PENDING.remove(event.getWorld());
        CHANGED.remove(event.getWorld());
    }
}
