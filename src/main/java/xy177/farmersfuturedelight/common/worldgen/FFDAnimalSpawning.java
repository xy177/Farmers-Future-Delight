package xy177.farmersfuturedelight.common.worldgen;

import com.google.common.base.Predicate;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntitySpawnPlacementRegistry;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.WeightedRandom;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.DimensionType;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldEntitySpawner;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.biome.BiomeProviderSingle;
import net.minecraft.world.border.WorldBorder;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.entity.FFDSpringAnimals;
import xy177.farmersfuturedelight.common.entity.FFDWolfRules;
import xy177.farmersfuturedelight.common.entity.FFDWolfVariants;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeProvider;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.noise.FFDXoroshiroRandom;
import xy177.farmersfuturedelight.common.worldgen.FFDStructureActors.ActorTerrain;
import xy177.farmersfuturedelight.core.FFDGameplayHooks;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDAnimalSpawning {
    private static final Logger LOGGER = LogManager.getLogger(FFDAnimalSpawning.class);
    private static final Reference2ObjectOpenHashMap<WorldServer, Binding> ACTIVE = new Reference2ObjectOpenHashMap<>();
    private final boolean nether, sky, vaporizes, surface;

    public static Binding bind(WorldServer world) {
        if (!world.isCallingFromMinecraftThread()) throw new IllegalStateException("Animal binding requires the world thread");
        synchronized (ACTIVE) {
            if (ACTIVE.containsKey(world)) throw new IllegalStateException("Animal spawning already bound");
            Binding binding = new Binding(world);
            ACTIVE.put(world, binding);
            return binding;
        }
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        if (!(event.getWorld() instanceof WorldServer)) return;
        synchronized (ACTIVE) {
            Binding binding = ACTIVE.remove(event.getWorld());
            if (binding != null) binding.retire();
        }
    }

    private FFDAnimalSpawning(WorldServer world, Resolution resolution) {
        owner = Thread.currentThread();
        this.resolution = resolution;
        WorldInfo info = world.getWorldInfo();
        settings = new WorldSettings(resolution.seed, info.getGameType(), info.isMapFeaturesEnabled(),
                info.isHardcoreModeEnabled(), resolution.type).setGeneratorOptions(resolution.options);
        name = info.getWorldName();
        dimensionType = world.provider.getDimensionType();
        nether = world.provider.isNether();
        sky = world.provider.hasSkyLight();
        vaporizes = world.provider.doesWaterVaporize();
        surface = world.provider.isSurfaceWorld();

        providerHeight = world.provider.getHeight();
        actualHeight = world.provider.getActualHeight();
        difficulty = world.getDifficulty();
        time = world.getWorldTime();
        totalTime = world.getTotalWorldTime();
        moon = world.getCurrentMoonPhaseFactor();
        date = (Calendar) world.getCurrentDate().clone();
        spawn = new BlockPos(info.getSpawnX(), info.getSpawnY(), info.getSpawnZ());
        raining = info.isRaining();
        thundering = info.isThundering();
        rain = world.rainingStrength;
        previousRain = world.prevRainingStrength;
        thunder = world.thunderingStrength;
        previousThunder = world.prevThunderingStrength;
        skyDarkening = world.getSkylightSubtracted();
        rules = world.getGameRules().writeToNBT();
        border = new WorldBorder();
        copyBorder(world.getWorldBorder(), border);
    }

    static boolean inColumn(int x, int z, int minX, int minZ) {
        return x >= minX && x < minX + 16 && z >= minZ && z < minZ + 16;
    }

    private final Thread owner;
    private final Resolution resolution;
    private boolean retired;
    private final WorldSettings settings;
    private final String name;
    private final DimensionType dimensionType;

    static double clampPosition(int value, int minimum, float width) {
        if (!Float.isFinite(width) || width < 0.0F || width > 8.0F)
            throw new IllegalArgumentException("Entity width exceeds spawn column: " + width);
        return Math.max(minimum + (double) width, Math.min(value, minimum + 16.0D - width));
    }
    private final int providerHeight, actualHeight;
    private final EnumDifficulty difficulty;
    private final long time, totalTime;
    private final float moon;
    private final Calendar date;
    private final BlockPos spawn;
    private final boolean raining, thundering;
    private final float rain, previousRain, thunder, previousThunder;
    private final int skyDarkening;
    private final NBTTagCompound rules;
    private final WorldBorder border;

    public static Random decorationRandom(long seed, int chunkX, int chunkZ) {
        Random random = new Random(seed);
        long xMultiplier = random.nextLong() | 1L;
        long zMultiplier = random.nextLong() | 1L;
        random.setSeed((((long) chunkX << 4) * xMultiplier + ((long) chunkZ << 4) * zMultiplier) ^ seed);
        return random;
    }

    private static void copyBorder(WorldBorder source, WorldBorder target) {
        target.setCenter(source.getCenterX(), source.getCenterZ());
        target.setSize(source.getSize());
        target.setTransition(source.getDiameter());
        target.setDamageAmount(source.getDamageAmount());
        target.setDamageBuffer(source.getDamageBuffer());
        target.setWarningTime(source.getWarningTime());
        target.setWarningDistance(source.getWarningDistance());
    }

    private void requireCurrent() {
        if (Thread.currentThread() != owner) throw new IllegalStateException("Animal preparation requires the capture thread");
        if (retired || !resolution.current()) throw new IllegalStateException("Stale animal batch");
    }

    static FFDXoroshiroRandom.PositionalFactory regionFactory(long seed) {
        return new FFDXoroshiroRandom(seed).forkPositional()
                                           .fromHashOf("minecraft:worldgen_region_random").forkPositional();
    }

    static Random regionRandom(FFDXoroshiroRandom.PositionalFactory factory, int chunkX, int chunkZ) {
        return new RegionRandom(factory.at(chunkX << 4, 0, chunkZ << 4));
    }

    private static void spawnOriginalMobs(AnimalWorld world, Biome biome, int minX, int minZ, Random random) {
        if (!world.getGameRules().getBoolean("doMobSpawning")) return;
        List<Biome.SpawnListEntry> spawns = FFDWolfVariants.worldgenSpawns(biome, EnumCreatureType.CREATURE,
            world, minX, minZ, 16, 16);
        if (spawns.isEmpty()) return;
        float probability = FFDWolfVariants.worldgenSpawnChance(biome, world, minX, minZ, 16, 16);
        while (random.nextFloat() < probability) {
            Biome.SpawnListEntry entry = WeightedRandom.getRandomItem(random, spawns);
            if (entry == null) continue;
            int count = entry.minGroupCount + random.nextInt(1 + entry.maxGroupCount - entry.minGroupCount);
            IEntityLivingData group = null;
            int x = minX + random.nextInt(16), z = minZ + random.nextInt(16);
            int originX = x, originZ = z;
            EntityLiving.SpawnPlacementType type = EntitySpawnPlacementRegistry.getPlacementForEntity(entry.entityClass);
            for (int member = 0; member < count; member++) {
                boolean spawned = false;
                for (int attempt = 0; !spawned && attempt < 4; attempt++) {
                    BlockPos pos = world.spawnPosition(x, z, type);
                    if (FFDWolfRules.worldgenPlacement(WorldEntitySpawner.canCreatureTypeSpawnAtLocation(type, world, pos),
                        entry, world, pos)) {
                        EntityLiving entity;
                        try {
                            entity = entry.newInstance(world);
                        } catch (Exception failure) {
                            LOGGER.warn("Failed to create world-generation mob " + entry.entityClass.getName(), failure);
                            continue;
                        }
                        if (entity == null) continue;
                        double px = clampPosition(x, minX, entity.width);
                        double pz = clampPosition(z, minZ, entity.width);
                        // Forge's world-generation CheckSpawn is emitted before positioning the entity.
                        Event.Result allowed = ForgeEventFactory.canEntitySpawn(entity, world, (float) px, pos.getY(), (float) pz, false);
                        if (allowed == Event.Result.DENY) continue;
                        entity.setLocationAndAngles(px, pos.getY(), pz, 0.0F, 0.0F);
                        if (!world.unobstructed(entity)) continue;
                        entity.setLocationAndAngles(px, pos.getY(), pz, random.nextFloat() * 360.0F, 0.0F);
                        if (world.validMob(entity, allowed == Event.Result.ALLOW)) {
                            FFDSpringAnimals.spawnBeforeInitialization(world, entity);
                            IEntityLivingData initialized = entity.onInitialSpawn(world.getDifficultyForLocation(entity.getPosition()),
                                FFDGameplayHooks.prepareNaturalSpawnGroupData(group));
                            group = FFDGameplayHooks.finishNaturalSpawn(entity, initialized, group);
                            group = FFDSpringAnimals.spawnAfterInitialization(entity, group);
                            spawned = true;
                        }
                    }
                    x += random.nextInt(5) - random.nextInt(5);
                    z += random.nextInt(5) - random.nextInt(5);
                    while (!inColumn(x, z, minX, minZ)) {
                        x = originX + random.nextInt(5) - random.nextInt(5);
                        z = originZ + random.nextInt(5) - random.nextInt(5);
                    }
                }
            }
        }
    }

    public NBTTagCompound prepare(int sourceX, int sourceZ, Window window, UUID sourceId,
                                  Random chunkRandom, Random worldRandom) {
        requireCurrent();
        if (Objects.requireNonNull(chunkRandom) == Objects.requireNonNull(worldRandom)) {
            throw new IllegalArgumentException("Animal spawning requires two independent random streams");
        }
        ColumnBiomes columns = resolution.columns;
        AnimalWorld previous = columns == null ? null : columns.active;
        try (FFDHeightHooks.WorldgenHeightScope ignored = FFDHeightHooks.enterExtendedWorldgenHeight()) {
            AnimalWorld view = new AnimalWorld(sourceX, sourceZ, window, Objects.requireNonNull(sourceId), worldRandom);
            if (columns != null) columns.active = view;
            int x = sourceX << 4, z = sourceZ << 4;
            Biome biome = view.getBiome(new BlockPos(x, view.maxY - 1, z));
            window.runSpawns(view, () -> spawnOriginalMobs(view, biome, x, z, chunkRandom));
            NBTTagCompound actors = view.finishSpawns();
            requireCurrent();
            return actors;
        } finally {
            if (columns != null) columns.active = previous;
        }
    }

    public Random regionRandom(int chunkX, int chunkZ) {
        requireCurrent();
        return regionRandom(resolution.regionRandom, chunkX, chunkZ);
    }

    public interface Window {
        ActorTerrain terrain(int chunkX, int chunkZ);
        int seaLevel();

        int spawnHeight(int x, int z);
        int skyLight(int x, int y, int z);
        int blockLight(int x, int y, int z);
        int verticalBiomeId(int x, int y, int z);
        boolean insideTemple(int x, int y, int z);

        default void runSpawns(World world, Runnable action) {
            action.run();
        }
    }

    public static final class Binding implements AutoCloseable {
        private final Thread owner = Thread.currentThread();
        private WorldServer world;
        private WorldInfo info;
        private WorldProvider dimensionProvider;
        private BiomeProvider biomeProvider;
        private IChunkGenerator generator;
        private Resolution resolution;
        private FFDAnimalSpawning batch;
        private boolean capturing;

        private Binding(WorldServer world) {
            this.world = world;
        }

        public FFDAnimalSpawning forTick() {
            return snapshot(true);
        }

        public FFDAnimalSpawning capture() {
            return snapshot(false);
        }

        private void checkOwner() {
            if (Thread.currentThread() != owner) throw new IllegalStateException("Animal capture requires the world thread");
        }

        private FFDAnimalSpawning snapshot(boolean reuse) {
            checkOwner();
            if (world == null) throw new IllegalStateException("Closed animal binding");
            if (capturing) throw new IllegalStateException("Recursive animal capture");
            capturing = true;
            try {
                return capture(world, reuse);
            } finally {
                capturing = false;
            }
        }

        private FFDAnimalSpawning capture(WorldServer source, boolean reuse) {
            WorldInfo currentInfo = source.getWorldInfo();
            BiomeProvider biomes = source.getBiomeProvider();
            IChunkGenerator current = source.getChunkProvider().chunkGenerator;
            boolean fixed = biomes.isFixedBiome();
            Biome fixedBiome = fixed ? biomes.getFixedBiome() : null;
            Resolution inputs = resolution;
            boolean rebuild = inputs == null || info != currentInfo || biomeProvider != biomes
                    || dimensionProvider != source.provider || generator != current
                    || !inputs.matches(source, currentInfo, fixed, fixedBiome);
            if (!rebuild && reuse && batch != null && batch.totalTime == source.getTotalWorldTime()) return batch;
            discardBatch();
            if (rebuild) {
                synchronized (FFDConfig.class) {
                    inputs = new Resolution(source, currentInfo, biomes, fixed, fixedBiome);
                }
            }
            FFDAnimalSpawning fresh = new FFDAnimalSpawning(source, inputs);
            if (world == null) throw new IllegalStateException("Animal binding closed during capture");
            fresh.requireCurrent();
            info = currentInfo;
            biomeProvider = biomes;
            dimensionProvider = source.provider;
            generator = current;
            resolution = inputs;
            batch = fresh;
            return fresh;
        }

        private void discardBatch() {
            if (batch != null) {
                batch.retired = true;
                batch = null;
            }
        }

        private void retire() {
            discardBatch();
            resolution = null;
            info = null;
            dimensionProvider = null;
            biomeProvider = null;
            generator = null;
            world = null;
        }

        @Override public void close() {
            checkOwner();
            synchronized (ACTIVE) {
                if (world != null) {
                    ACTIVE.remove(world);
                    retire();
                }
            }
        }
    }

    private static final class Resolution {
        final long epoch = FFDConfig.generationEpoch();
        final int revision = FFDConfig.configurationRevision();
        final long seed;
        final int dimension;
        final WorldType type;
        final String options;
        final boolean fixed;
        @Nullable final Biome fixedBiome;
        final FFDXoroshiroRandom.PositionalFactory regionRandom;
        final BiomeProvider provider;
        @Nullable final ColumnBiomes columns;

        Resolution(WorldServer world, WorldInfo info, BiomeProvider biomes, boolean fixed, @Nullable Biome fixedBiome) {
            seed = world.getSeed();
            regionRandom = regionFactory(seed);
            dimension = world.provider.getDimension();
            type = info.getTerrainType();
            options = info.getGeneratorOptions();
            this.fixed = fixed;
            this.fixedBiome = fixedBiome;
            if (biomes instanceof BiomeProviderSingle && fixedBiome != null) {
                columns = null;
                provider = new BiomeProviderSingle(fixedBiome);
            } else {
                columns = new ColumnBiomes(fixed, fixedBiome);
                provider = biomes instanceof FFDModernBiomeProvider
                        ? FFDModernBiomeProvider.snapshot(seed, options, columns) : columns;
            }
        }

        boolean matches(WorldServer world, WorldInfo info, boolean fixed, @Nullable Biome fixedBiome) {
            return current() && this.fixed == fixed && this.fixedBiome == fixedBiome
                    && seed == world.getSeed() && dimension == world.provider.getDimension()
                    && type == info.getTerrainType() && Objects.equals(options, info.getGeneratorOptions());
        }

        boolean current() {
            return epoch == FFDConfig.generationEpoch() && revision == FFDConfig.configurationRevision();
        }
    }

    private static final class RegionRandom extends Random {
        private FFDXoroshiroRandom source;

        RegionRandom(FFDXoroshiroRandom source) {
            super(0L);
            this.source = source;
        }

        @Override
        public synchronized void setSeed(long seed) {
            super.setSeed(seed);
            source = new FFDXoroshiroRandom(seed);
        }

        @Override
        protected int next(int bits) {
            return (int) (source.nextLong() >>> (64 - bits));
        }

        @Override
        public int nextInt() {
            return source.nextInt();
        }

        @Override
        public int nextInt(int bound) {
            return source.nextInt(bound);
        }

        @Override
        public long nextLong() {
            return source.nextLong();
        }

        @Override
        public float nextFloat() {
            return source.nextFloat();
        }

        @Override
        public double nextDouble() {
            return source.nextDouble();
        }

        @Override
        public boolean nextBoolean() {
            return source.nextBoolean();
        }
    }

    private static final class ColumnBiomes extends BiomeProvider {
        private final Thread owner = Thread.currentThread();
        private final boolean fixed;
        @Nullable private final Biome fixedBiome;
        @Nullable private AnimalWorld active;

        ColumnBiomes(boolean fixed, @Nullable Biome fixedBiome) {
            this.fixed = fixed;
            this.fixedBiome = fixedBiome;
        }

        private AnimalWorld view() {
            if (Thread.currentThread() != owner || active == null) {
                throw new IllegalStateException("No active animal columns on this thread");
            }
            return active;
        }

        @Override
        public Biome getBiome(@Nonnull BlockPos pos) {
            return view().getBiome(pos);
        }

        @Override
        public Biome getBiome(@Nonnull BlockPos pos, @Nonnull Biome fallback) {
            return getBiome(pos);
        }
        @Override public boolean isFixedBiome() { return fixed; }
        @Nullable @Override public Biome getFixedBiome() { return fixedBiome; }

        @Override public Biome[] getBiomes(@Nullable Biome[] reuse, int x, int z, int width, int depth, boolean cache) {
            AnimalWorld view = view();
            int size = width * depth;
            Biome[] result = reuse != null && reuse.length >= size ? reuse : new Biome[size];
            for (int dz = 0, i = 0; dz < depth; dz++) {
                for (int dx = 0; dx < width; dx++) result[i++] = view.biome(x + dx, z + dz);
            }
            return result;
        }

        @Override public Biome[] getBiomesForGeneration(@Nullable Biome[] reuse, int x, int z, int width, int depth) {
            throw new UnsupportedOperationException("Animal columns contain final biomes, not generation layers");
        }

        @Override
        public boolean areBiomesViable(int x, int z, int radius, @Nonnull List<Biome> allowed) {
            throw new UnsupportedOperationException("Biome viability requires generation layers");
        }

        @Nullable
        @Override
        public BlockPos findBiomePosition(int x, int z, int range, @Nonnull List<Biome> allowed, @Nonnull Random random) {
            throw new UnsupportedOperationException("Biome search requires generation layers");
        }
    }

    private final class Provider extends WorldProvider {
        Provider() {
            setDimension(resolution.dimension);
        }

        @Override protected void init() {
            nether = FFDAnimalSpawning.this.nether;
            hasSkyLight = sky;
            doesWaterVaporize = vaporizes;
            biomeProvider = resolution.provider;
        }

        @Override public boolean isSurfaceWorld() { return surface; }
        @Override public DimensionType getDimensionType() { return dimensionType; }

        @Override
        public int getHeight() {
            return providerHeight;
        }

        @Override
        public int getActualHeight() {
            return actualHeight;
        }
    }

    private final class AnimalWorld extends FFDStructureActors.ActorWorld {
        private final Window window;
        private final ActorTerrain[] pages = new ActorTerrain[9];
        private final int sourceX, sourceZ, minY, maxY;
        private final Calendar today;
        private boolean checkingPlacement;

        AnimalWorld(int sourceX, int sourceZ, Window window, UUID sourceId, Random random) {
            super(new WorldInfo(settings, name), new Provider(), sourceId, "animal/");
            this.sourceX = sourceX;
            this.sourceZ = sourceZ;
            this.window = window;
            // The biome and candidate positions are in the source column. Only a
            // placement/collision check at an edge needs a neighboring terrain page.
            ActorTerrain center = column(0, 0);
            minY = center.minY();
            maxY = center.maxYExclusive();
            if (minY >= maxY) throw new IllegalArgumentException("Empty animal height range");
            rand = random;
            today = (Calendar) date.clone();
            worldInfo.setSpawn(spawn);
            worldInfo.setWorldTime(time);
            worldInfo.setWorldTotalTime(totalTime);
            worldInfo.setDifficulty(difficulty);
            worldInfo.setRaining(raining);
            worldInfo.setThundering(thundering);
            rainingStrength = rain;
            prevRainingStrength = previousRain;
            thunderingStrength = thunder;
            prevThunderingStrength = previousThunder;
            setSkylightSubtracted(skyDarkening);
            getGameRules().readFromNBT(rules);
            setSeaLevel(window.seaLevel());
            copyBorder(border, getWorldBorder());
            provider.setWorld(this);
        }

        private ActorTerrain page(int x, int z) {
            int dx = (x >> 4) - sourceX, dz = (z >> 4) - sourceZ;
            if (Math.abs(dx) > 1 || Math.abs(dz) > 1)
                throw new IllegalStateException("Outside animal window at " + x + ", " + z);
            return column(dx, dz);
        }

        private ActorTerrain column(int dx, int dz) {
            int i = (dz + 1) * 3 + dx + 1;
            ActorTerrain page = pages[i];
            if (page != null) return page;
            int x = sourceX + dx, z = sourceZ + dz;
            page = window.terrain(x, z);
            if (page == null || page.chunkX() != x || page.chunkZ() != z
                || i != 4 && (page.minY() != minY || page.maxYExclusive() != maxY)) {
                throw new IllegalArgumentException("Inconsistent animal terrain at " + x + ", " + z);
            }
            pages[i] = page;
            return page;
        }

        @Override protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) {
            int dx = x - sourceX, dz = z - sourceZ;
            return dx >= -1 && dx <= 1 && dz >= -1 && dz <= 1 && (allowEmpty || !column(dx, dz).isEmpty());
        }

        @Override public boolean isChunkGeneratedAt(int x, int z) { return isChunkLoaded(x, z, true); }
        @Override public boolean isOutsideBuildHeight(BlockPos pos) { return pos.getY() < minY || pos.getY() >= maxY; }
        @Override public Calendar getCurrentDate() { return today; }
        @Override public float getCurrentMoonPhaseFactor() { return moon; }

        @Override public DifficultyInstance getDifficultyForLocation(BlockPos pos) {
            ActorTerrain terrain = page(pos.getX(), pos.getZ());
            return new DifficultyInstance(difficulty, time, terrain.inhabitedTime(), moon);
        }

        @Override
        public IBlockState getBlockState(@Nonnull BlockPos pos) {
            if (isOutsideBuildHeight(pos)) return Blocks.AIR.getDefaultState();
            int x = pos.getX(), z = pos.getZ();
            return page(x, z).get(x, pos.getY(), z);
        }

        @Nullable
        @Override
        public TileEntity getTileEntity(@Nonnull BlockPos pos) {
            IBlockState state = getBlockState(pos);
            if (state.getBlock().hasTileEntity(state)) {
                throw new UnsupportedOperationException("Animal terrain does not contain tile data at " + pos);
            }
            return null;
        }

        @Override
        public boolean isSideSolid(@Nonnull BlockPos pos, @Nonnull EnumFacing side, boolean fallback) {
            if (!isValid(pos) || !isBlockLoaded(pos, false)) return fallback;
            return getBlockState(pos).isSideSolid(this, pos, side);
        }

        @Override
        public boolean isBlockNormalCube(@Nonnull BlockPos pos, boolean fallback) {
            if (isOutsideBuildHeight(pos)) return false;
            if (!isBlockLoaded(pos, false)) return fallback;
            IBlockState state = getBlockState(pos);
            return state.getBlock().isNormalCube(state, this, pos);
        }

        private Biome biome(int x, int z) {
            int id = page(x, z).surfaceBiomeId(x, z);
            Biome biome = Biome.getBiome(id);
            if (biome == null) throw new IllegalStateException("Unknown animal surface biome " + id);
            return biome;
        }

        @Override public Biome getBiome(BlockPos pos) { return biome(pos.getX(), pos.getZ()); }

        @Override public FFDVerticalBiome verticalBiome(BlockPos pos) {
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            ActorTerrain terrain = page(x, z);
            if (y < terrain.minY() || y >= terrain.maxYExclusive()) return FFDVerticalBiome.NONE;
            int id = window.verticalBiomeId(x, y, z);
            FFDVerticalBiome biome = FFDVerticalBiome.byId(id);
            if (biome.id() != id) throw new IllegalStateException("Unknown animal vertical biome " + id);
            return biome;
        }

        @Override public boolean insideTemple(BlockPos pos) {
            page(pos.getX(), pos.getZ());
            return window.insideTemple(pos.getX(), pos.getY(), pos.getZ());
        }

        private boolean unobstructed(EntityLiving entity) {
            checkingPlacement = true;
            try {
                return getCollisionBoxes(entity, entity.getEntityBoundingBox()).isEmpty();
            } finally {
                checkingPlacement = false;
            }
        }

        private boolean validMob(EntityLiving entity, boolean allowed) {
            checkingPlacement = true;
            try {
                return (allowed || entity.getCanSpawnHere()) && entity.isNotColliding();
            } finally {
                checkingPlacement = false;
            }
        }

        @Override
        public <T extends Entity> List<T> getEntitiesWithinAABB(Class<? extends T> type, AxisAlignedBB box,
                                                                @Nullable Predicate<? super T> filter) {
            // WorldGenRegion's spawn checks cannot see entities already serialized to proto chunks.
            // FFD initialization can still inspect this group's actors to construct its native companions.
            return checkingPlacement ? Collections.emptyList() : super.getEntitiesWithinAABB(type, box, filter);
        }

        private BlockPos spawnPosition(int x, int z, EntityLiving.SpawnPlacementType type) {
            int y = window.spawnHeight(x, z);
            if (y < minY || y > maxY) throw new IllegalStateException("Invalid animal height at " + x + ", " + z);
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(x, y, z);
            if (nether) {
                cursor.setY(Math.min(y, maxY - 1));
                while (cursor.getY() > minY && !isAirBlock(cursor)) cursor.move(EnumFacing.DOWN);
                while (cursor.getY() > minY && isAirBlock(cursor.down())) cursor.move(EnumFacing.DOWN);
            }
            if (type == EntityLiving.SpawnPlacementType.ON_GROUND && cursor.getY() > minY) {
                BlockPos below = cursor.down();
                if (getBlockState(below).getBlock().isPassable(this, below)) return below;
            }
            return cursor.toImmutable();
        }

        @Override public BlockPos getTopSolidOrLiquidBlock(BlockPos pos) {
            int x = pos.getX(), z = pos.getZ();
            ActorTerrain terrain = page(x, z);
            for (int y = maxY - 1; y >= minY; y--) {
                IBlockState state = terrain.get(x, y, z);
                if (!state.getMaterial().blocksMovement()) continue;
                BlockPos support = new BlockPos(x, y, z);
                if (!state.getBlock().isLeaves(state, this, support)
                        && !state.getBlock().isFoliage(this, support)) return support.up();
            }
            return new BlockPos(x, minY, z);
        }

        @Override public BlockPos getPrecipitationHeight(BlockPos pos) {
            int x = pos.getX(), z = pos.getZ();
            ActorTerrain terrain = page(x, z);
            for (int y = maxY - 1; y >= minY; y--) {
                Material material = terrain.get(x, y, z).getMaterial();
                if (material.blocksMovement() || material.isLiquid()) return new BlockPos(x, y + 1, z);
            }
            return new BlockPos(x, minY, z);
        }

        private int opaqueHeight(int x, int z) {
            ActorTerrain terrain = page(x, z);
            int floor = terrain.minY();
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(x, floor, z);
            for (int y = terrain.maxYExclusive() - 1; y >= floor; y--) {
                cursor.setY(y);
                if (terrain.get(x, y, z).getLightOpacity(this, cursor) != 0) return y + 1;
            }
            return floor;
        }

        @Override public boolean canSeeSky(BlockPos pos) {
            return pos.getY() >= opaqueHeight(pos.getX(), pos.getZ());
        }

        @Override public int getHeight(int x, int z) {
            if (x < -30000000 || x >= 30000000 || z < -30000000 || z >= 30000000) return getSeaLevel() + 1;
            if (!isChunkLoaded(x >> 4, z >> 4, true)) return minY;
            return opaqueHeight(x, z);
        }

        @Override
        public int getLightFor(@Nonnull EnumSkyBlock type, BlockPos pos) {
            int x = pos.getX(), z = pos.getZ(), y = Math.max(minY, pos.getY());
            if (y >= maxY || !isChunkLoaded(x >> 4, z >> 4, true)
                    || x < -30000000 || x >= 30000000 || z < -30000000 || z >= 30000000) return type.defaultLightValue;
            return type == EnumSkyBlock.BLOCK ? window.blockLight(x, y, z) : sky ? window.skyLight(x, y, z) : 0;
        }

        private int light(BlockPos pos, int subtract) {
            int x = pos.getX(), z = pos.getZ(), y = Math.min(maxY - 1, pos.getY());
            if (y < minY) return 0;
            page(x, z);
            int block = window.blockLight(x, y, z);
            return sky ? Math.max(block, window.skyLight(x, y, z) - subtract) : block;
        }

        @Override
        public int getLight(@Nonnull BlockPos pos) {
            return light(pos, 0);
        }

        @Override public int getLight(BlockPos pos, boolean checkNeighbors) {
            if (pos.getX() < -30000000 || pos.getX() >= 30000000
                    || pos.getZ() < -30000000 || pos.getZ() >= 30000000) return 15;
            int subtract = getSkylightSubtracted();
            if (!checkNeighbors || isOutsideBuildHeight(pos) || !getBlockState(pos).useNeighborBrightness()) {
                return light(pos, subtract);
            }
            int level = light(pos.up(), subtract);
            level = Math.max(level, light(pos.east(), subtract));
            level = Math.max(level, light(pos.west(), subtract));
            level = Math.max(level, light(pos.south(), subtract));
            return Math.max(level, light(pos.north(), subtract));
        }
    }
}
