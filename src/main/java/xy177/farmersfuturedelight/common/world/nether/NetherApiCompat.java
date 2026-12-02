package xy177.farmersfuturedelight.common.world.nether;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;
import java.util.function.Function;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.structure.MapGenStructure;
import net.minecraftforge.common.BiomeManager;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.event.world.WorldEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCompat;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.worldgen.FFDNetherStructures;
import xy177.farmersfuturedelight.common.worldgen.MapGenFFDRuinedPortal;
import xy177.farmersfuturedelight.common.worldgen.NetherForestWorldgenEvents;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class NetherApiCompat {
    private static final String REGISTRY_EVENT =
            "git.jbredwards.nether_api.api.event.NetherAPIRegistryEvent$Nether";
    private static final String PROVIDER =
            "git.jbredwards.nether_api.mod.common.world.WorldProviderNether";
    private static final int BIOME_WEIGHT = 4;
    private static final Logger LOGGER = LogManager.getLogger("FFD Nether API Compatibility");
    private static final Map<World, NetherBiomeSource> SOURCES = new WeakHashMap<>();
    private static final Map<World, NetherDecoration> DECORATIONS = new WeakHashMap<>();
    private static final Map<World, NetherFossils> FOSSILS = new WeakHashMap<>();

    private NetherApiCompat() {
    }

    public static boolean isWorld(World world) {
        if (world == null || world.provider.getDimension() != -1 || !Loader.isModLoaded("nether_api")) return false;
        for (Class<?> type = world.provider.getClass(); type != null; type = type.getSuperclass()) {
            if (PROVIDER.equals(type.getName())) return true;
        }
        return false;
    }

    public static BlockPos locateStructure(BlockPos original, World world, String name, BlockPos position, boolean unexplored) {
        if (original != null) return original;
        if (MapGenFFDRuinedPortal.matches(name)) return MapGenFFDRuinedPortal.locate(world, position, unexplored);
        if (FFDNetherStructures.isBastion(name) && !FFDNetherStructures.BASTION_NAME.equals(name)) {
            return FFDNetherStructures.locate(world, position, unexplored);
        }
        return null;
    }

    public static boolean isInsideStructure(boolean original, World world, String name, BlockPos position) {
        if (original) return true;
        if (MapGenFFDRuinedPortal.matches(name)) return MapGenFFDRuinedPortal.inside(world, position);
        return FFDNetherStructures.isBastion(name) && !FFDNetherStructures.BASTION_NAME.equals(name)
                && FFDNetherStructures.inside(world, position);
    }

    public static void decorate(World world, Random random, int chunkX, int chunkZ) {
        NetherForestWorldgenEvents.decorateNetherApiForests(world, random, chunkX, chunkZ);
        if (FFDConfig.modernNetherGenerationMode != FFDConfig.FeatureMode.DISABLED) {
            NetherBiomeSource source = SOURCES.computeIfAbsent(world, NetherBiomeSource::new);
            DECORATIONS.computeIfAbsent(world, ignored -> new NetherDecoration(world, source, true)).generate(chunkX, chunkZ);
            if (world.getWorldInfo().isMapFeaturesEnabled()) {
                FOSSILS.computeIfAbsent(world, ignored -> new NetherFossils(world.getSeed(), source)).populate(world, chunkX, chunkZ);
            }
        }
        MapGenFFDRuinedPortal.generate(world, chunkX, chunkZ);
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        SOURCES.remove(event.getWorld());
        DECORATIONS.remove(event.getWorld());
        FOSSILS.remove(event.getWorld());
    }

    public static FFDVerticalBiome verticalBiome(World world, BlockPos position) {
        return verticalBiome(world.getBiome(position));
    }

    static FFDVerticalBiome ownedBiome(Biome biome) {
        if (biome == Biomes.HELL) return FFDVerticalBiome.NETHER_WASTES;
        if (biome == FFDBiomes.CRIMSON_FOREST) return FFDVerticalBiome.CRIMSON_FOREST;
        if (biome == FFDBiomes.WARPED_FOREST) return FFDVerticalBiome.WARPED_FOREST;
        if (biome == FFDBiomes.SOUL_SAND_VALLEY) return FFDVerticalBiome.SOUL_SAND_VALLEY;
        if (biome == FFDBiomes.BASALT_DELTAS) return FFDVerticalBiome.BASALT_DELTAS;
        return FFDVerticalBiome.NONE;
    }

    public static List<Biome.SpawnListEntry> getBiomeSpawns(Biome biome, EnumCreatureType type) {
        List<Biome.SpawnListEntry> original = biome.getSpawnableList(type);
        FFDVerticalBiome target = ownedBiome(biome);
        if (target == FFDVerticalBiome.NONE || (target == FFDVerticalBiome.NETHER_WASTES
                && FFDConfig.modernNetherGenerationMode == FFDConfig.FeatureMode.DISABLED)) return original;
        return NetherSpawns.withModernSpawns(target, type, original);
    }

    public static FFDVerticalBiome verticalBiome(Biome biome) {
        if (biome == Biomes.HELL) return FFDVerticalBiome.NETHER_WASTES;
        ResourceLocation name = biome.getRegistryName();
        if (name == null) return FFDVerticalBiome.NONE;
        switch (name.getResourcePath()) {
            case "nether_wastes": return FFDVerticalBiome.NETHER_WASTES;
            case "crimson_forest": return FFDVerticalBiome.CRIMSON_FOREST;
            case "warped_forest": return FFDVerticalBiome.WARPED_FOREST;
            case "soul_sand_valley": return FFDVerticalBiome.SOUL_SAND_VALLEY;
            case "basalt_deltas": return FFDVerticalBiome.BASALT_DELTAS;
            default: return FFDVerticalBiome.NONE;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void registerNetherContent(Event event) {
        if (!REGISTRY_EVENT.equals(event.getClass().getName())) return;
        try {
            Object registry = event.getClass().getField("registry").get(event);
            Method registerBiome = registry.getClass().getMethod("registerBiome", Biome.class, int.class);
            List<?> entries = (List<?>) registry.getClass().getMethod("getBiomeEntries").invoke(registry);
            if (FFDCompat.shouldGenerateNetherForest(false)) {
                addBiome(registry, registerBiome, entries, FFDBiomes.CRIMSON_FOREST, FFDVerticalBiome.CRIMSON_FOREST);
            }
            if (FFDCompat.shouldGenerateNetherForest(true)) {
                addBiome(registry, registerBiome, entries, FFDBiomes.WARPED_FOREST, FFDVerticalBiome.WARPED_FOREST);
            }
            if (FFDConfig.modernNetherGenerationMode != FFDConfig.FeatureMode.DISABLED) {
                FFDBiomes.SOUL_SAND_VALLEY.topBlock = surface(FFDBlocks.SOUL_SOIL, Blocks.SOUL_SAND);
                FFDBiomes.SOUL_SAND_VALLEY.fillerBlock = Blocks.SOUL_SAND.getDefaultState();
                FFDBiomes.BASALT_DELTAS.topBlock = surface(FFDBlocks.BASALT, Blocks.NETHERRACK);
                FFDBiomes.BASALT_DELTAS.fillerBlock = surface(FFDBlocks.BLACKSTONE, Blocks.NETHERRACK);
                addBiome(registry, registerBiome, entries, FFDBiomes.SOUL_SAND_VALLEY, FFDVerticalBiome.SOUL_SAND_VALLEY);
                addBiome(registry, registerBiome, entries, FFDBiomes.BASALT_DELTAS, FFDVerticalBiome.BASALT_DELTAS);
            }
            if (FFDNetherStructures.bastionsEnabled()) {
                Method registerStructure = registry.getClass().getMethod("registerStructure", String.class, Function.class);
                registerStructure.invoke(registry, FFDNetherStructures.BASTION_NAME,
                        (Function<Object, MapGenStructure>) ignored -> FFDNetherStructures.bastion());
            }
        } catch (ReflectiveOperationException exception) {
            LOGGER.warn("Could not register FFD content with Nether API", exception);
        }
    }

    private static void addBiome(Object registry, Method method, List<?> entries, Biome biome,
                                 FFDVerticalBiome kind) throws ReflectiveOperationException {
        if (net.minecraftforge.fml.common.registry.ForgeRegistries.BIOMES.getValue(biome.getRegistryName()) != biome) return;
        for (Object entry : entries) {
            if (verticalBiome(((BiomeManager.BiomeEntry) entry).biome) == kind) return;
        }
        method.invoke(registry, biome, BIOME_WEIGHT);
    }

    private static IBlockState surface(Block requested, Block fallback) {
        IBlockState state = FFDItems.effectiveBlockState(requested);
        return state == null ? fallback.getDefaultState() : state;
    }
}
