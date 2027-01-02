package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.init.Biomes;
import net.minecraft.block.Block;
import net.minecraft.block.BlockSnow;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeDecorator;
import net.minecraft.world.biome.BiomeHills;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.gen.NoiseGeneratorPerlin;
import net.minecraft.world.gen.feature.WorldGenerator;
import net.minecraft.world.gen.layer.GenLayer;
import net.minecraft.world.gen.layer.GenLayerRiverMix;
import net.minecraft.world.gen.layer.GenLayerVoronoiZoom;
import net.minecraft.world.gen.layer.IntCache;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.InitMapGenEvent;
import net.minecraftforge.event.terraingen.OreGenEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.event.terraingen.TerrainGen;
import net.minecraftforge.event.terraingen.WorldTypeEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.world.FFDWorldTypes;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeProvider;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeResolver;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeResolver.ModernBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.common.world.biome.GenLayerCherryGrove;
import xy177.farmersfuturedelight.common.world.biome.GenLayerDappledForest;
import xy177.farmersfuturedelight.common.world.biome.GenLayerMangroveSwamp;
import xy177.farmersfuturedelight.common.world.biome.GenLayerModernOcean;
import xy177.farmersfuturedelight.common.world.biome.GenLayerPaleGarden;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge.Height;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nullable;
import java.util.Objects;
import java.util.Random;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDWorldgenEvents {
    private static final String GEOGRAPHICRAFT_LAYER = "climateControl.customGenLayer.GenLayerRiverMixWrapper";
    private static final NoiseGeneratorPerlin FROZEN_TEMPERATURE_NOISE =
            new NoiseGeneratorPerlin(new Random(3456L), 3);
    private static final NoiseGeneratorPerlin BIOME_INFO_NOISE =
            new NoiseGeneratorPerlin(new Random(2345L), 1);
    private static final NoiseGeneratorPerlin TEMPERATURE_NOISE =
            new NoiseGeneratorPerlin(new Random(1234L), 1);
    private static final ThreadLocal<PrivateDecorate> PRIVATE_DECORATE = new ThreadLocal<>();

    private FFDWorldgenEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void addModernOceanTemperatures(WorldTypeEvent.InitBiomeGens event) {
        WorldType type = event.getWorldType();
        if (type == FFDWorldTypes.EXTENDED || type != WorldType.DEFAULT
                && type != WorldType.DEFAULT_1_1 && type != WorldType.LARGE_BIOMES
                && type != WorldType.AMPLIFIED && type != WorldType.CUSTOMIZED || isBetweenlands(event)) {
            return;
        }
        GenLayer[] layers = event.getNewBiomeGens();
        if (layers == null || layers.length < 2 || isGeographicraftLayer(layers[0])) {
            return;
        }
        GenLayer generation = new GenLayerModernOcean(4071L, event.getSeed(), layers[0], 4);
        GenLayer index = new GenLayerModernOcean(4072L, event.getSeed(), layers[1], 1);
        generation.initWorldGenSeed(event.getSeed());
        index.initWorldGenSeed(event.getSeed());
        layers[0] = generation;
        layers[1] = index;
        if (layers.length > 2) {
            GenLayer riverMix = new GenLayerModernOcean(4073L, event.getSeed(), layers[2], 4);
            riverMix.initWorldGenSeed(event.getSeed());
            layers[2] = riverMix;
        }
        event.setNewBiomeGens(layers);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void addOptionalSurfaceBiomes(WorldTypeEvent.InitBiomeGens event) {
        if (event.getWorldType() == FFDWorldTypes.EXTENDED
                || isBetweenlands(event)) {
            return;
        }
        GenLayer[] layers = event.getNewBiomeGens();
        if (layers == null || layers.length < 2 || isGeographicraftLayer(layers[0])) {
            return;
        }
        GenLayer[] original = event.getOriginalBiomeGens();
        GenLayer land = null;
        GenLayer blockLand = null;
        if (FFDConfig.legacyMangroveSwampGeneration && original[0].getClass() == GenLayerRiverMix.class) {
            land = ((GenLayerRiverMix) original[0]).biomePatternGeneratorChain;
            blockLand = new GenLayerVoronoiZoom(10L, land);
            blockLand.initWorldGenSeed(event.getSeed());
        }
        for (int index = 0; index < Math.min(3, layers.length); index++) {
            if (layers[index] != null) {
                GenLayer originalLayer = index < original.length ? original[index] : null;
                boolean usesVanillaLayer = layers[index] == originalLayer || layers[index] instanceof GenLayerModernOcean
                        && ((GenLayerModernOcean) layers[index]).wraps(originalLayer);
                GenLayer landBeforeRivers = usesVanillaLayer ? index == 1 ? blockLand : land : null;
                layers[index] = withOptionalSurfaceBiomes(layers[index], event.getSeed(),
                        index == 1 ? 1 : 4, true, landBeforeRivers);
                if (event.getWorldType() == WorldType.DEFAULT || event.getWorldType() == WorldType.LARGE_BIOMES
                        || event.getWorldType() == WorldType.AMPLIFIED) {
                    int scale = index == 1 ? 1 : 4;
                    if (FFDBiomes.paleGardenForGeneration() == FFDBiomes.PALE_GARDEN) {
                        GenLayer paleGarden = new GenLayerPaleGarden(event.getSeed(), layers[index], scale);
                        paleGarden.initWorldGenSeed(event.getSeed());
                        layers[index] = paleGarden;
                    }
                    if (FFDConfig.isContentEnabled("dappled_forest")) {
                        GenLayer dappledForest = new GenLayerDappledForest(event.getSeed(), layers[index], scale);
                        dappledForest.initWorldGenSeed(event.getSeed());
                        layers[index] = dappledForest;
                    }
                }
            }
        }
        event.setNewBiomeGens(layers);
    }

    public static boolean isBetweenlands(WorldTypeEvent.InitBiomeGens event) {
        GenLayer[] layers = event.getOriginalBiomeGens();
        return layers != null && layers.length > 0 && layers[0] != null
                && "thebetweenlands.common.world.gen.layer.GenLayerResetCache".equals(layers[0].getClass().getName());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void addGeographicraftSurfaceBiomes(WorldEvent.CreateSpawnPosition event) {
        addGeographicraftSurfaceBiomes(event.getWorld());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void addGeographicraftSurfaceBiomes(WorldEvent.Load event) {
        addGeographicraftSurfaceBiomes(event.getWorld());
    }

    public static void addGeographicraftSurfaceBiomes(World world) {
        if (!hasOptionalSurfaceBiomes() || !Loader.isModLoaded("geographicraft")
                || !(world instanceof WorldServer) || world.provider.getDimension() != 0
                || world.getWorldInfo().getTerrainType() == FFDWorldTypes.EXTENDED
                || DimensionManager.getWorld(0) != world) {
            return;
        }
        BiomeProvider provider = world.getBiomeProvider();
        GenLayer generation = provider.genBiomes;
        if (!isGeographicraftLayer(generation)) return;
        GenLayer index = provider.biomeIndexLayer;
        if (index == null) return;

        IntCache.resetIntCache();
        generation.getInts(world.getWorldInfo().getSpawnX() >> 2, world.getWorldInfo().getSpawnZ() >> 2, 1, 1);
        IntCache.resetIntCache();
        long seed = world.getSeed();
        provider.genBiomes = withOptionalSurfaceBiomes(generation, seed, 4, false, null);
        provider.biomeIndexLayer = withOptionalSurfaceBiomes(index, seed, 1, false, null);
    }

    public static boolean isGeographicraftLayer(GenLayer layer) {
        return layer != null && GEOGRAPHICRAFT_LAYER.equals(layer.getClass().getName());
    }

    public static boolean hasOptionalSurfaceBiomes() {
        return FFDConfig.legacyCherryGroveGeneration || FFDConfig.legacyMangroveSwampGeneration;
    }

    public static GenLayer withOptionalSurfaceBiomes(GenLayer layer, long seed, int scale, boolean seedChain,
            GenLayer landBeforeRivers) {
        if (FFDConfig.legacyCherryGroveGeneration) {
            layer = new GenLayerCherryGrove(seed, layer, scale);
            if (seedChain) layer.initWorldGenSeed(seed);
        }
        if (FFDConfig.legacyMangroveSwampGeneration) {
            layer = new GenLayerMangroveSwamp(seed, layer, scale, landBeforeRivers);
            if (seedChain) layer.initWorldGenSeed(seed);
        }
        return layer;
    }

    @SubscribeEvent
    public static void replaceCaveGenerator(InitMapGenEvent event) {
        if (event.getType() != InitMapGenEvent.EventType.CAVE
                || !FFDItems.isLushCaveEnabled() && !FFDItems.isGlowLichenEnabled()
                || event.getNewGen() instanceof MapGenLushCaves) {
            return;
        }
        event.setNewGen(new MapGenLushCaves(event.getNewGen()));
    }

    @SubscribeEvent
    public static void suppressLegacyOverworldOres(OreGenEvent.GenerateMinable event) {
        if (event.getWorld().provider.getDimension() != 0
                || !FFDHeightHooks.isExtended(event.getWorld())
                || event.getType() == OreGenEvent.GenerateMinable.EventType.CUSTOM
                || event.getType() == OreGenEvent.GenerateMinable.EventType.QUARTZ
                || !isVanillaOverworldOre(event)) {
            return;
        }
        event.setResult(Event.Result.DENY);
    }

    public static boolean isVanillaOverworldOre(OreGenEvent.GenerateMinable event) {
        WorldGenerator generator = event.getGenerator();
        if (generator == null) {
            return false;
        }
        Biome biome = event.getWorld().getBiome(event.getPos());
        if (biome == null) {
            return false;
        }
        BiomeDecorator decorator = biome.decorator;
        if (decorator != null) {
            switch (event.getType()) {
                case DIRT:
                    return generator == decorator.dirtGen;
                case GRAVEL:
                    return generator == decorator.gravelOreGen;
                case DIORITE:
                    return generator == decorator.dioriteGen;
                case GRANITE:
                    return generator == decorator.graniteGen;
                case ANDESITE:
                    return generator == decorator.andesiteGen;
                case COAL:
                    return generator == decorator.coalGen;
                case IRON:
                    return generator == decorator.ironGen;
                case GOLD:
                    return generator == decorator.goldGen;
                case REDSTONE:
                    return generator == decorator.redstoneGen;
                case DIAMOND:
                    return generator == decorator.diamondGen;
                case LAPIS:
                    return generator == decorator.lapisGen;
                default:
                    break;
            }
        }
        if (event.getType() == OreGenEvent.GenerateMinable.EventType.EMERALD
                && generator.getClass().getEnclosingClass() == BiomeHills.class) {
            return true;
        }
        if (event.getType() == OreGenEvent.GenerateMinable.EventType.SILVERFISH
                && biome instanceof BiomeHills) {
            return generator == ((BiomeHills) biome).silverfishSpawner;
        }
        return false;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void suppressLegacyMountainSurfaceDecoration(DecorateBiomeEvent.Decorate event) {
        if (event.getWorld().provider.getDimension() != 0
                || !FFDHeightHooks.isExtended(event.getWorld())
                || !isLegacySurfaceDecoration(event.getType())) {
            return;
        }

        ChunkPos chunk = event.getChunkPos();
        PrivateDecorate privateEvent = PRIVATE_DECORATE.get();
        if (privateEvent != null && privateEvent.world == event.getWorld()
                && privateEvent.x == chunk.x && privateEvent.z == chunk.z && privateEvent.type == event.getType()) {
            if (privateEvent.mountain) event.setResult(Event.Result.DENY);
            return;
        }
        if (ModernGenerationBridge.managed(event.getWorld())) return;
        int x = (chunk.x << 4) + 8;
        int z = (chunk.z << 4) + 8;
        int y = FFDHeightHooks.getWorldHeight(event.getWorld(), x, z) - 1;
        BlockPos pos = new BlockPos(x, Math.max(FFDHeightHooks.minY(event.getWorld()), y), z);
        if (FFDVerticalBiomeManager.getBiome(event.getWorld(), pos).isMountain()) {
            event.setResult(Event.Result.DENY);
        }
    }

    public static boolean mountainSurface(FFDFeature.View source) {
        int x = (source.chunkX() << 4) + 8;
        int z = (source.chunkZ() << 4) + 8;
        int y = Math.max(source.minY(), source.legacyHeight(x, z) - 1);
        return source.verticalBiome(x, y, z).isMountain();
    }

    public static boolean decoratePrivate(WorldServer world, Random random, BlockPos origin,
            DecorateBiomeEvent.Decorate.EventType type, boolean mountain) {
        if (!world.isCallingFromMinecraftThread() || !ModernGenerationBridge.managed(world)) {
            throw new IllegalStateException("Expected a managed world decoration event on the owner thread");
        }
        PrivateDecorate previous = PRIVATE_DECORATE.get();
        PRIVATE_DECORATE.set(new PrivateDecorate(world, origin.getX() >> 4, origin.getZ() >> 4, type, mountain));
        try {
            return TerrainGen.decorate(world, random, origin, type);
        } finally {
            if (previous == null) PRIVATE_DECORATE.remove();
            else PRIVATE_DECORATE.set(previous);
        }
    }

    private static final class PrivateDecorate {
        final World world;
        final int x, z;
        final DecorateBiomeEvent.Decorate.EventType type;
        final boolean mountain;

        PrivateDecorate(World world, int x, int z, DecorateBiomeEvent.Decorate.EventType type, boolean mountain) {
            this.world = world;
            this.x = x;
            this.z = z;
            this.type = type;
            this.mountain = mountain;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preserveModernFrozenOceanSurface(PopulateChunkEvent.Populate event) {
        if (event.getType() != PopulateChunkEvent.Populate.EventType.ICE
                || event.getWorld().provider.getDimension() != 0
                || !FFDHeightHooks.isExtended(event.getWorld())
                || !(event.getWorld().getBiomeProvider() instanceof FFDModernBiomeProvider)) {
            return;
        }
        FFDModernBiomeResolver resolver = ((FFDModernBiomeProvider) event.getWorld()
                .getBiomeProvider()).resolver();
        int startX = (event.getChunkX() << 4) + 8;
        int startZ = (event.getChunkZ() << 4) + 8;
        if (resolver.hasStableTies() && !hasFrozenOceanCandidate(resolver, startX, startZ)) return;
        FFDModernBiomeResolver.FuzzySampler sampler = resolver.fuzzySampler();
        int firstFrozen = firstFrozenOcean(sampler, startX, startZ);
        if (firstFrozen < 0) {
            return;
        }
        event.setResult(Event.Result.DENY);
        World world = event.getWorld();
        if (ModernGenerationBridge.managed(world)) return;
        applyFrozenOceanIce(resolver, sampler, startX, startZ, firstFrozen, world.getSeaLevel(), new FreezeAccess() {
            @Override public BlockPos precipitation(int x, int z) {
                return world.getPrecipitationHeight(new BlockPos(x, 0, z));
            }

            @Override public void ice(BlockPos pos) {
                if (world.canBlockFreezeWater(pos)) world.setBlockState(pos, Blocks.ICE.getDefaultState(), 2);
            }

            @Override public void snow(BlockPos pos) {
                if (world.canSnowAt(pos, true)) world.setBlockState(pos, Blocks.SNOW_LAYER.getDefaultState(), 2);
            }
        });
    }

    private interface FreezeAccess {
        BlockPos precipitation(int x, int z);
        void ice(BlockPos pos);
        void snow(BlockPos pos);
    }

    private static void applyFrozenOceanIce(FFDModernBiomeResolver resolver, FFDModernBiomeResolver.FuzzySampler sampler,
            int startX, int startZ, int firstFrozen, int seaLevel, FreezeAccess columns) {
        int knownOtherCount = resolver.hasStableTies() ? firstFrozen : 0;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                BlockPos top = columns.precipitation(startX + x, startZ + z);
                BlockPos surface = top.down();
                boolean knownOther = x * 16 + z < knownOtherCount
                        && surface.getX() == startX + x && surface.getZ() == startZ + z;
                ModernBiome biome = knownOther ? null : sampler.sampleFuzzy(surface.getX(), surface.getZ()).biome;
                freezeColumn(biome, top, surface, seaLevel, columns);
            }
        }
    }

    private static void freezeColumn(@Nullable ModernBiome biome, BlockPos top, BlockPos surface,
                                     int seaLevel, FreezeAccess columns) {
        boolean frozen = isFrozenOcean(biome);
        double temperature = frozen ? oceanTemperature(biome, surface) : 0.0D;
        if (!frozen || isColdAtHeight(temperature, surface, seaLevel)) columns.ice(surface);
        if (!frozen || isColdAtHeight(temperature, top, seaLevel)) columns.snow(top);
    }

    @FunctionalInterface
    public interface FreezeLight {
        boolean belowTen(FFDFeature.View area, int x, int y, int z);
    }

    @Nullable
    public static FrozenOceanIce captureFrozenOceanIce(WorldServer world) {
        if (!world.isCallingFromMinecraftThread()) throw new IllegalStateException("Capture requires the world thread");
        if (world.provider.getDimension() != 0 || !FFDHeightHooks.isExtended(world)
                || !(world.getBiomeProvider() instanceof FFDModernBiomeProvider)) return null;
        return new FrozenOceanIce(world.getSeed(), world.getSeaLevel(), ((FFDModernBiomeProvider) world.getBiomeProvider()).resolver());
    }

    public static final class FrozenOceanIce {
        private final long seed;
        private final int seaLevel;
        private final FFDModernBiomeResolver resolver;
        private final Thread owner;
        private final boolean stableTies;

        private FrozenOceanIce(long seed, int seaLevel, FFDModernBiomeResolver resolver) {
            this.seed = seed;
            this.seaLevel = seaLevel;
            this.resolver = resolver;
            owner = Thread.currentThread();
            stableTies = resolver.hasStableTies();
        }

        public boolean replacesVanillaIce(int chunkX, int chunkZ) {
            if (!stableTies) requireOwner();
            int x = (chunkX << 4) + 8;
            int z = (chunkZ << 4) + 8;
            return mayFreeze(x, z) && firstFrozenOcean(resolver.fuzzySampler(), x, z) >= 0;
        }

        private boolean mayFreeze(int startX, int startZ) {
            return !stableTies || hasFrozenOceanCandidate(resolver, startX, startZ);
        }

        private void requireOwner() {
            if (Thread.currentThread() != owner)
                throw new IllegalStateException("Frozen ocean inputs require the world thread");
        }

        public PreparedIce prepare(int chunkX, int chunkZ) {
            requireOwner();
            return prepareColumns(chunkX, chunkZ);
        }

        private PreparedIce prepareColumns(int chunkX, int chunkZ) {
            int x = (chunkX << 4) + 8, z = (chunkZ << 4) + 8;
            byte[] cells = new byte[0];
            if (mayFreeze(x, z)) {
                FFDModernBiomeResolver.FuzzySampler sampler = resolver.fuzzySampler();
                int first = firstFrozenOcean(sampler, x, z);
                if (first >= 0) {
                    cells = new byte[256];
                    for (int i = stableTies ? first : 0; i < cells.length; i++) {
                        ModernBiome biome = sampler.sampleFuzzy(x + (i >> 4), z + (i & 15)).biome;
                        if (biome == ModernBiome.FROZEN_OCEAN) cells[i] = 1;
                        else if (biome == ModernBiome.DEEP_FROZEN_OCEAN) cells[i] = 2;
                    }
                }
            }
            return new PreparedIce(seed, seaLevel, stableTies, chunkX, chunkZ, cells);
        }

        public PreparedIce restore(NBTTagCompound tag) {
            return restore(tag.getInteger("ChunkX"), tag.getInteger("ChunkZ"), tag);
        }

        public PreparedIce restore(int chunkX, int chunkZ, NBTTagCompound tag) {
            if (tag.getInteger("Version") != 1 || tag.getLong("Seed") != seed || tag.getInteger("SeaLevel") != seaLevel
                || tag.getBoolean("StableTies") != stableTies || tag.getInteger("ChunkX") != chunkX
                || tag.getInteger("ChunkZ") != chunkZ || !tag.hasKey("Cells", 7)) {
                throw new IllegalArgumentException("Invalid frozen ocean input");
            }
            byte[] cells = tag.getByteArray("Cells").clone();
            if (cells.length != 0 && cells.length != 256)
                throw new IllegalArgumentException("Invalid frozen ocean grid");
            for (byte cell : cells)
                if (cell < 0 || cell > 2) throw new IllegalArgumentException("Invalid frozen ocean cell");
            return new PreparedIce(seed, seaLevel, stableTies, chunkX, chunkZ, cells);
        }

        public boolean place(FFDFeature.View source, FFDFeature.Plan plan, int ordinal, FreezeLight light) {
            if (!stableTies) requireOwner();
            return prepareColumns(source.chunkX(), source.chunkZ()).place(source, plan, ordinal, light);
        }
    }

    /**
     * Immutable, resolver-free input shared by the private placement and the vanilla ICE gate.
     */
    public static final class PreparedIce {
        private final long seed;
        private final int seaLevel;
        private final boolean stableTies;
        private final int chunkX, chunkZ;
        private final byte[] cells;

        private PreparedIce(long seed, int seaLevel, boolean stableTies, int chunkX, int chunkZ, byte[] cells) {
            this.seed = seed;
            this.seaLevel = seaLevel;
            this.stableTies = stableTies;
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.cells = cells;
        }

        public boolean replacesVanillaIce() {
            return cells.length != 0;
        }

        public NBTTagCompound save() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("Version", 1);
            tag.setLong("Seed", seed);
            tag.setInteger("SeaLevel", seaLevel);
            tag.setBoolean("StableTies", stableTies);
            tag.setInteger("ChunkX", chunkX);
            tag.setInteger("ChunkZ", chunkZ);
            tag.setByteArray("Cells", cells.clone());
            return tag;
        }

        public boolean place(FFDFeature.View source, FFDFeature.Plan plan, int ordinal, FreezeLight light) {
            if (source.seed() != seed || source.chunkX() != chunkX || source.chunkZ() != chunkZ || ordinal < 0) {
                throw new IllegalArgumentException("Invalid frozen ocean input");
            }
            Objects.requireNonNull(light, "Private block-light query");
            if (!replacesVanillaIce()) return false;
            int x = (chunkX << 4) + 8;
            int z = (chunkZ << 4) + 8;
            FFDDirectPlacement area = new FFDDirectPlacement(source, plan, ordinal);
            int minimum = Math.max(0, area.minY());
            int maximum = Math.min(256, area.maxYExclusive());
            FreezeAccess columns = new FreezeAccess() {
                @Override public BlockPos precipitation(int x, int z) {
                    for (int y = Math.min(maximum, area.height(Height.WORLD_SURFACE, x, z)) - 1; y >= minimum; y--) {
                        Material material = area.get(x, y, z).getMaterial();
                        if (material.blocksMovement() || material.isLiquid()) return new BlockPos(x, y + 1, z);
                    }
                    return new BlockPos(x, minimum, z);
                }

                private boolean eligible(BlockPos pos) {
                    return pos.getY() >= minimum && pos.getY() < maximum
                            && area.getBiome(pos).getTemperature(pos) < 0.15F
                            && light.belowTen(area, pos.getX(), pos.getY(), pos.getZ());
                }

                @Override public void ice(BlockPos pos) {
                    if (WorldGenCoralReefs.isSourceWater(area.getBlockState(pos)) && eligible(pos)) {
                        area.set(pos, Blocks.ICE.getDefaultState());
                    }
                }

                @Override public void snow(BlockPos pos) {
                    if (!area.isAirBlock(pos) || !eligible(pos)) return;
                    BlockPos below = pos.down();
                    IBlockState state = area.getBlockState(below);
                    Block block = state.getBlock();
                    if (block == Blocks.ICE || block == Blocks.BARRIER) return;
                    boolean supported = block == Blocks.PACKED_ICE
                        ? area.verticalBiome(pos.getX(), pos.getY(), pos.getZ()) == FFDVerticalBiome.ICE_CAVES
                        : state.getBlockFaceShape(area, below, EnumFacing.UP) == BlockFaceShape.SOLID
                            || block.isLeaves(state, area, below)
                        || block == Blocks.SNOW_LAYER && state.getValue(BlockSnow.LAYERS) == 8;
                    if (supported) {
                        area.set(pos, Blocks.SNOW_LAYER.getDefaultState());
                    }
                }
            };
            for (int i = 0; i < cells.length; i++) {
                BlockPos top = columns.precipitation(x + (i >> 4), z + (i & 15));
                ModernBiome biome = cells[i] == 1 ? ModernBiome.FROZEN_OCEAN
                    : cells[i] == 2 ? ModernBiome.DEEP_FROZEN_OCEAN : null;
                freezeColumn(biome, top, top.down(), seaLevel, columns);
            }
            return true;
        }
    }

    static int firstFrozenOcean(FFDModernBiomeResolver.FuzzySampler sampler, int startX, int startZ) {
        for (int index = 0; index < 256; index++) {
            if (isFrozenOcean(sampler.sampleFuzzy(startX + (index >> 4), startZ + (index & 15)).biome)) {
                return index;
            }
        }
        return -1;
    }

    static boolean hasFrozenOceanCandidate(FFDModernBiomeResolver resolver, int startX, int startZ) {
        int minX = (startX - 2) >> 2;
        int minZ = (startZ - 2) >> 2;
        for (int x = 0; x < 6; x++) {
            for (int z = 0; z < 6; z++) {
                if (isFrozenOcean(resolver.sample((minX + x) * FFDModernWorldgenData.CELL_WIDTH,
                    (minZ + z) * FFDModernWorldgenData.CELL_WIDTH).biome)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean isModernFrozenOcean(FFDModernBiomeResolver resolver, int x, int z) {
        return isFrozenOcean(resolver.sampleFuzzy(x, z).biome);
    }

    private static boolean isFrozenOcean(ModernBiome biome) {
        return biome == ModernBiome.FROZEN_OCEAN || biome == ModernBiome.DEEP_FROZEN_OCEAN;
    }

    public static boolean isColdModernFrozenOcean(FFDModernBiomeResolver resolver,
                                                    BlockPos pos, int seaLevel) {
        ModernBiome biome = resolver.sampleFuzzy(pos.getX(), pos.getZ()).biome;
        return isColdAtHeight(oceanTemperature(biome, pos), pos, seaLevel);
    }

    private static double oceanTemperature(ModernBiome biome, BlockPos pos) {
        double largeVariation = FROZEN_TEMPERATURE_NOISE.getValue(
                pos.getX() * 0.05D, pos.getZ() * 0.05D);
        double edgeVariation = BIOME_INFO_NOISE.getValue(
                pos.getX() * 0.2D, pos.getZ() * 0.2D);
        if (largeVariation + edgeVariation < 0.3D
                && BIOME_INFO_NOISE.getValue(pos.getX() * 0.09D,
                pos.getZ() * 0.09D) < 0.8D) {
            return 0.2D;
        }
        return biome == ModernBiome.FROZEN_OCEAN ? 0.0D : 0.5D;
    }

    private static boolean isColdAtHeight(double temperature, BlockPos pos, int seaLevel) {
        int snowLevel = seaLevel + 17;
        if (pos.getY() > snowLevel) {
            double heightNoise = TEMPERATURE_NOISE.getValue(
                    pos.getX() / 8.0D, pos.getZ() / 8.0D) * 8.0D;
            temperature -= (heightNoise + pos.getY() - snowLevel) * 0.05D / 40.0D;
        }
        return temperature < 0.15D;
    }

    public static boolean isLegacySurfaceDecoration(DecorateBiomeEvent.Decorate.EventType type) {
        switch (type) {
            case BIG_SHROOM:
            case CACTUS:
            case DEAD_BUSH:
            case FLOWERS:
            case GRASS:
            case ICE:
            case LILYPAD:
            case PUMPKIN:
            case REED:
            case ROCK:
            case SHROOM:
            case TREE:
                return true;
            default:
                return false;
        }
    }
}
