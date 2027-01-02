package xy177.farmersfuturedelight.common.world.modern;

import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.block.Block;
import net.minecraft.block.BlockPistonBase;
import net.minecraft.block.BlockPistonExtension;
import net.minecraft.block.BlockPistonMoving;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.fluids.IFluidBlock;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeDefinition.Stage;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeRegistry;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.block.BlockPointedDripstone;
import xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid;
import xy177.farmersfuturedelight.common.fluid.FFDStoredFluidStates;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.world.ChunkGeneratorExtended;
import xy177.farmersfuturedelight.common.world.ChunkGeneratorModern;
import xy177.farmersfuturedelight.common.world.FFDGeneratedBlockEntities;
import xy177.farmersfuturedelight.common.world.FFDGeneratedFluidTicks;
import xy177.farmersfuturedelight.common.world.biome.FFDChunkBiomes;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeProvider;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeData;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.common.world.deep.DeepCaves;
import xy177.farmersfuturedelight.common.world.nether.ChunkGeneratorNether;
import xy177.farmersfuturedelight.common.world.terrain.FFDBiomeTerrainBridge;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernSurfaceRules;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.worldgen.FFDLushCaveBlockProvider;
import xy177.farmersfuturedelight.common.worldgen.FFDModernStoneProvider;
import xy177.farmersfuturedelight.common.worldgen.FFDStructureBeard;
import xy177.farmersfuturedelight.common.worldgen.FFDStructurePlans;
import xy177.farmersfuturedelight.common.worldgen.WorldGenAmethystGeodes;
import xy177.farmersfuturedelight.common.worldgen.WorldGenModernCarvers;
import xy177.farmersfuturedelight.common.worldgen.WorldGenModernOres;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nullable;
import java.io.DataInput;
import java.io.IOException;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.function.Consumer;

public final class ModernGenerationBridge implements AutoCloseable {
    public interface Source extends ModernGenerationLifecycle.ScheduledGenerator { }

    public static final class ExtendedSource {
        private final World owner;
        private final long seed;
        private final FFDModernStoneProvider stones;
        private final FFDBiomeTerrainBridge climate;
        private final FFDModernSurfaceRules surface;
        private final WorldGenModernOres ores;
        private volatile ModernGenerationBridge active;
        private boolean started;

        public ExtendedSource(World owner, long seed, FFDModernStoneProvider stones, FFDBiomeTerrainBridge climate,
                              FFDModernSurfaceRules surface, WorldGenModernOres ores) {
            this.owner = owner;
            this.seed = seed;
            this.stones = stones;
            this.climate = climate;
            this.surface = surface;
            this.ores = ores;
        }

        public void beginStandalone() {
            if (active != null) throw new IllegalStateException("Extended terrain belongs to the external provider");
            started = true;
        }

        private ModernGenerationBridge open(World world, IChunkGenerator generator) {
            if (owner != world || seed != world.getSeed()) throw new IllegalArgumentException("Foreign extended generator");
            if (started || active != null) throw new IllegalStateException("Extended terrain generation has already started");
            ModernGenerationBridge result = new ModernGenerationBridge(world, seed, world.provider.hasSkyLight(),
                    false, stones, this);
            result.generator = generator;
            active = result;
            return result;
        }
    }

    @FunctionalInterface
    public interface ChangeListener {
        void changed(int localX, int logicalY, int localZ, IBlockState before, IBlockState after);
    }

    /**
     * Configurable piston outputs of the managed ROCK, ORE and UNDER decoration layers.
     */
    public static PistonMaterials nativePistonCandidates(WorldServer world, IChunkGenerator generator) {
        checkMaterialOwner(world, generator);
        Set<IBlockState> states = new LinkedHashSet<>();
        List<String> unresolved = new ObjectArrayList<>();
        Consumer<IBlockState> output = state -> addPistonCandidate(states, state);
        if (generator instanceof ChunkGeneratorNether) {
            ((ChunkGeneratorNether) generator).visitDecorationMaterials(world, output, unresolved::add);
            return new PistonMaterials(states, unresolved);
        }
        FFDModernStoneProvider stones = materialStones(generator);
        if (stones == null) {
            unresolved.add("ROCK/ORE/UNDER materials of " + generator.getClass().getName());
            return new PistonMaterials(states, unresolved);
        }
        long seed = world.getSeed();
        new WorldGenAmethystGeodes(seed).visitMaterials(output);
        new WorldGenModernOres(seed, stones).visitConfiguredMaterials(output);
        if (FFDItems.isDripstoneEnabled()) {
            output.accept(stones.dripstoneBlock());
            for (EnumFacing side : new EnumFacing[]{EnumFacing.UP, EnumFacing.DOWN}) {
                for (BlockPointedDripstone.Thickness thickness : BlockPointedDripstone.Thickness.values()) {
                    output.accept(stones.pointedDripstone(side, thickness.getName()));
                }
            }
        }
        unresolvedFeatures(unresolved, "ROCK", Stage.LOCAL_MODIFICATIONS);
        unresolvedFeatures(unresolved, "UNDER", Stage.UNDERGROUND_DECORATION);
        return new PistonMaterials(states, unresolved);
    }

    @FunctionalInterface
    public interface Protection {
        boolean protectedAt(int localX, int logicalY, int localZ);
    }

    /**
     * Configurable piston outputs of the initial terrain shared by the managed decoration layers.
     */
    public static PistonMaterials basePistonCandidates(WorldServer world, IChunkGenerator generator) {
        checkMaterialOwner(world, generator);
        Set<IBlockState> states = new LinkedHashSet<>();
        List<String> unresolved = new ObjectArrayList<>();
        Consumer<IBlockState> output = state -> addPistonCandidate(states, state);
        if (generator instanceof ChunkGeneratorNether) {
            ((ChunkGeneratorNether) generator).visitBaseMaterials(world, output);
            return new PistonMaterials(states, unresolved);
        }
        FFDModernStoneProvider stones = materialStones(generator);
        if (stones == null) {
            unresolved.add("TERRAIN materials of " + generator.getClass().getName());
            return new PistonMaterials(states, unresolved);
        }
        long seed = world.getSeed();
        ModernNoiseContext context = new ModernNoiseContext(seed, stones);
        new ModernSurfaceStage(seed, context.data, context.verticalSampler(), stones)
            .visitMaterials(DeepCaves.isNativeGenerator(generator), output);
        context.veins.visitMaterials(output);
        output.accept(stones.deepslate());
        output.accept(stones.tuff());
        output.accept(stones.dripstoneBlock());
        FFDLushCaveBlockProvider lush = FFDLushCaveBlockProvider.get();
        output.accept(lush.mossBlock());
        output.accept(lush.rootedDirt());
        unresolvedFeatures(unresolved, "TERRAIN", Stage.PRE_CARVER_SURFACE);
        return new PistonMaterials(states, unresolved);
    }
    public enum Height {
        WORLD_SURFACE_WG, OCEAN_FLOOR_WG, WORLD_SURFACE, OCEAN_FLOOR, MOTION_BLOCKING, MOTION_BLOCKING_NO_LEAVES
    }

    static final int LAYERS = Layer.values().length;
    private final Thread owner = Thread.currentThread();
    private final World world;
    private final BiomeProvider provider;
    private final int seaLevel;
    private final boolean mapFeatures;
    private final ExtendedSource extended;
    private final Kernel kernel;
    private IChunkGenerator generator;
    private FFDStructurePlans plans;

    ModernGenerationBridge(World world, long seed, boolean sky, boolean deep, FFDModernStoneProvider stones) {
        this(world, seed, sky, deep, stones, null);
    }

    private ModernGenerationBridge(World world, long seed, boolean sky, boolean deep, FFDModernStoneProvider stones,
                                   ExtendedSource extended) {
        this.world = world;
        this.extended = extended;
        provider = world.getBiomeProvider();
        seaLevel = world.getSeaLevel();
        mapFeatures = world.getWorldInfo().isMapFeaturesEnabled();
        synchronized (FFDConfig.class) {
            boolean stableSurface = provider instanceof FFDModernBiomeProvider
                    && ((FFDModernBiomeProvider) provider).resolver().hasStableTies();
            kernel = new Kernel(seed, sky, deep, stones, extended != null, world.provider.getDimension(),
                    seaLevel, mapFeatures, stableSurface);
        }
    }

    public static boolean supports(IChunkGenerator generator) {
        return generator instanceof ChunkGeneratorExtended || generator instanceof Source;
    }

    private static void checkMaterialOwner(WorldServer world, IChunkGenerator generator) {
        if (!world.isCallingFromMinecraftThread())
            throw new IllegalStateException("Material capture requires the world thread");
        ChunkProviderServer provider = world.getChunkProvider();
        if (provider == null || provider.chunkGenerator != generator) {
            throw new IllegalArgumentException("Generator is not installed in this world");
        }
    }

    @Nullable
    private static FFDModernStoneProvider materialStones(IChunkGenerator generator) {
        if (generator instanceof ChunkGeneratorExtended) {
            return ((ChunkGeneratorExtended) generator).generationSource().stones;
        }
        if (generator instanceof ChunkGeneratorModern || DeepCaves.isNativeGenerator(generator)) {
            return ((Source) generator).generationScheduler().materialStones();
        }
        return null;
    }

    private static void unresolvedFeatures(List<String> unresolved, String layer, Stage stage) {
        for (FFDVerticalBiome biome : FFDVerticalBiome.featureEntries()) {
            if (stage == Stage.UNDERGROUND_DECORATION && biome == FFDVerticalBiome.DEEP_DARK) continue;
            if (biome.definition().getFeature(stage) != null) {
                unresolved.add(layer + " " + biome.registryName() + " " + stage);
            }
        }
    }

    private static void addPistonCandidate(Set<IBlockState> states, @Nullable IBlockState state) {
        if (state == null) return;
        Block block = state.getBlock();
        if ((block instanceof BlockPistonBase || block instanceof BlockPistonExtension || block instanceof BlockPistonMoving)
            && block.getRegistryName() != null && Block.REGISTRY.getObject(block.getRegistryName()) == block) {
            states.add(state);
        }
    }

    public static Terrain generate(Input input) {
        Kernel kernel = input.kernel;
        ModernNoiseContext context = kernel.acquire();
        boolean complete = false;
        try {
            ModernProtoChunk proto = ModernProtoChunk.generate(context, input.chunkX(), input.chunkZ(), kernel.sky,
                    input.confirmed, kernel.deep ? 9 : FFDModernWorldgenData.HEIGHT >> 4);
            FFDVerticalBiomeData initial = input.climate == null
                    ? context.verticalSampler().sampleChunk(input.chunkX, input.chunkZ)
                    : input.climate.initial(context);
            BitSet mask = context.pipeline().terrain(proto, input.snapshot, kernel.sky, initial);
            Terrain result = new Terrain(input.withoutClimate(), proto, mask);
            kernel.check();
            complete = true;
            return result;
        } finally {
            kernel.release(context, complete);
        }
    }

    public static Terrain resume(ResumeInput input, NBTTagCompound checkpoint) {
        return resume(input, checkpoint, null);
    }

    public static Terrain resume(ResumeInput input, NBTTagCompound checkpoint, @Nullable Climate climate) {
        input.kernel.check();
        Terrain result = ModernTerrainCheckpoint.readTerrain(input, checkpoint, climate);
        input.kernel.check();
        return result;
    }

    public static ModernGenerationBridge open(World world, IChunkGenerator generator) {
        if (!supports(generator) || world.isRemote) throw new IllegalArgumentException("Expected an FFD server generator");
        if (world instanceof WorldServer) {
            WorldServer server = (WorldServer) world;
            if (!server.isCallingFromMinecraftThread()) throw new IllegalStateException("Opening generation off owner");
            ChunkProviderServer provider = server.getChunkProvider();
            if (provider != null && provider.chunkGenerator != generator) {
                throw new IllegalArgumentException("Generator is not installed in this world");
            }
        }
        if (generator instanceof ChunkGeneratorExtended) {
            return ((ChunkGeneratorExtended) generator).generationSource().open(world, generator);
        }
        ModernGenerationBridge bridge = ((Source) generator).generationScheduler().handOff(world);
        bridge.generator = generator;
        return bridge;
    }

    public static boolean managed(World world) {
        return world instanceof WorldServer && managed(((WorldServer) world).getChunkProvider());
    }

    static boolean managed(ChunkProviderServer provider) {
        if (provider == null) return false;
        if (provider.chunkGenerator instanceof ChunkGeneratorExtended) {
            return ((ChunkGeneratorExtended) provider.chunkGenerator).generationSource().active != null;
        }
        return provider.chunkGenerator instanceof Source
                && ((Source) provider.chunkGenerator).generationScheduler().externallyManaged();
    }

    static boolean unload(World world) {
        if (!managed(world)) return false;
        IChunkGenerator generator = ((WorldServer) world).getChunkProvider().chunkGenerator;
        if (generator instanceof ChunkGeneratorExtended) {
            ((ChunkGeneratorExtended) generator).generationSource().active.close();
        } else ((Source) generator).generationScheduler().bridge().close();
        return true;
    }

    private void checkOwner() {
        if (Thread.currentThread() != owner) throw new IllegalStateException("Generation inputs require the world thread");
    }

    private boolean current() {
        if (world instanceof WorldServer) {
            ChunkProviderServer chunks = ((WorldServer) world).getChunkProvider();
            if (chunks == null || chunks.chunkGenerator != generator) return false;
        }
        return kernel.current() && world.getSeed() == kernel.seed && world.getBiomeProvider() == provider
                && world.getSeaLevel() == seaLevel && mapFeatures == world.getWorldInfo().isMapFeaturesEnabled()
                && world.provider.getDimension() == kernel.dimension && world.provider.hasSkyLight() == kernel.sky;
    }

    private void checkCurrent() {
        checkOwner();
        if (!current()) throw new IllegalStateException("Stale FFD generation binding");
    }

    public FFDStructurePlans structurePlans() {
        checkCurrent();
        if (plans == null) {
            try (FFDHeightHooks.WorldgenHeightScope ignored = FFDHeightHooks.enterExtendedWorldgenHeight()) {
                FFDStructurePlans layout = new FFDStructurePlans(world, generator, kernel.deep, this::checkCurrent);
                checkCurrent();
                plans = layout;
            }
        }
        return plans;
    }

    public FFDStructureBeard structures(int chunkX, int chunkZ) {
        checkCurrent();
        checkCoordinate(chunkX, chunkZ);
        if (!mapFeatures) return FFDStructureBeard.EMPTY;
        FFDStructurePlans layout = structurePlans();
        return layout.plan(chunkX, chunkZ, layout::start).beard();
    }

    public ResumeInput captureResume(int chunkX, int chunkZ, long attempt, FFDStructureBeard confirmed) {
        checkCurrent();
        checkCoordinate(chunkX, chunkZ);
        if (!confirmed.targets(chunkX, chunkZ) || !mapFeatures && !confirmed.isEmpty()) {
            throw new IllegalArgumentException("Invalid structure outline for " + chunkX + "," + chunkZ);
        }
        return new ResumeInput(kernel, chunkX, chunkZ, attempt, confirmed);
    }

    private ModernGenerationInput snapshot(int chunkX, int chunkZ, int radius, FFDStructureBeard confirmed) {
        return kernel.deep
                ? new ModernGenerationInput(chunkX, chunkZ, Biomes.PLAINS, confirmed, mapFeatures)
                : extended == null
                        ? ModernGenerationInput.capture(chunkX, chunkZ, radius, provider, mapFeatures, seaLevel)
                        : ModernGenerationInput.captureExtended(chunkX, chunkZ, provider, mapFeatures, extended.climate,
                                seaLevel, extended.surface, extended.ores);
    }

    public Input capture(int chunkX, int chunkZ, long attempt, FFDStructureBeard confirmed) {
        ResumeInput binding = captureResume(chunkX, chunkZ, attempt, confirmed);
        Input input = new Input(binding, snapshot(chunkX, chunkZ, kernel.radius, confirmed), null);
        checkCurrent();
        return input;
    }

    public Climate captureClimate(int chunkX, int chunkZ) {
        checkCurrent();
        checkCoordinate(chunkX, chunkZ);
        Climate result = new Climate(kernel, snapshot(chunkX, chunkZ, kernel.climateRadius, FFDStructureBeard.EMPTY), null);
        checkCurrent();
        return result;
    }

    public Climate restoreClimate(int chunkX, int chunkZ, NBTTagCompound data) {
        checkCurrent();
        checkCoordinate(chunkX, chunkZ);
        Climate result = ModernTerrainCheckpoint.readClimate(kernel, chunkX, chunkZ, data);
        checkCurrent();
        return result;
    }

    public Input capture(Climate climate, long attempt, FFDStructureBeard confirmed) {
        ResumeInput binding = captureResume(climate.chunkX(), climate.chunkZ(), attempt, confirmed);
        if (climate.kernel != kernel) throw new IllegalArgumentException("Foreign climate binding");
        ModernGenerationInput snapshot = kernel.deep
                ? new ModernGenerationInput(binding.chunkX, binding.chunkZ, Biomes.PLAINS, confirmed, mapFeatures)
                : kernel.extended ? climate.snapshot
                : ModernGenerationInput.capture(binding.chunkX, binding.chunkZ, kernel.radius, provider,
                        mapFeatures, seaLevel, climate.snapshot);
        Input input = new Input(binding, snapshot, climate);
        checkCurrent();
        return input;
    }

    static void checkCoordinate(int x, int z) {
        if (x < -1875000 || x >= 1875000 || z < -1875000 || z >= 1875000) {
            throw new IllegalArgumentException("Chunk outside the world at " + x + "," + z);
        }
    }

    public boolean accepts(Terrain terrain, long attempt) {
        checkOwner();
        return terrain != null && terrain.input.kernel == kernel && terrain.attempt() == attempt
                && !terrain.failed && !terrain.installed && current();
    }

    public void installInto(Terrain terrain, long attempt, Chunk target) {
        installInto(terrain, attempt, target, ModernGenerationBridge::copySection);
    }

    /**
     * Rebase an exclusively owned section during the one-way handoff to a live chunk.
     * Complete sections can transfer their palette. Only layers below depth are valid.
     * The bridge transfers both light planes after this callback returns.
     */
    @FunctionalInterface
    public interface SectionRebaser {
        ExtendedBlockStorage rebase(ExtendedBlockStorage source, int physicalY, int depth);
    }

    private static ExtendedBlockStorage copySection(ExtendedBlockStorage source, int physicalY, int depth) {
        ExtendedBlockStorage moved = new ExtendedBlockStorage(physicalY, false);
        for (int y = 0; y < depth; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            IBlockState state = source.get(x, y, z);
            if (state.getBlock() != Blocks.AIR) moved.set(x, y, z, state);
        }
        return moved;
    }

    public void installInto(Terrain terrain, long attempt, Chunk target, SectionRebaser rebaser) {
        if (!accepts(terrain, attempt) || !terrain.sealed || target.isLoaded()
                || target.getWorld() != world || target.x != terrain.chunkX() || target.z != terrain.chunkZ()) {
            throw new IllegalStateException("Invalid FFD terrain installation");
        }
        ExtendedBlockStorage[] source = terrain.sections();
        ExtendedBlockStorage[] storage = target.getBlockStorageArray();
        for (ExtendedBlockStorage section : storage) {
            if (section != null) throw new IllegalStateException("Target chunk already has sections");
        }
        ExtendedBlockStorage[] prepared = new ExtendedBlockStorage[storage.length];
        int used = 0;
        for (int i = 0; i < source.length; i++) {
            int logicalY = terrain.minY() + (i << 4);
            int physicalY = logicalY + terrain.yOffset();
            int slot = terrain.deepCaves() ? i : FFDHeightHooks.storageIndexForChunk(physicalY, target);
            if (slot < 0 || slot >= storage.length || (used & 1 << slot) != 0) {
                throw new IllegalStateException("Unsupported chunk height layout");
            }
            used |= 1 << slot;
            ExtendedBlockStorage section = source[i];
            if (section == null) continue;
            if (section.getYLocation() != logicalY) throw new IllegalStateException("Section base changed");
            if (logicalY == physicalY) {
                prepared[slot] = section;
            } else {
                int depth = Math.min(16, terrain.maxYExclusive() - logicalY);
                ExtendedBlockStorage moved = rebaser.rebase(section, physicalY, depth);
                if (moved.getYLocation() != physicalY || (depth != 16 && moved.getData() == section.getData()))
                    throw new IllegalStateException("Invalid transferred section at " + physicalY);
                moved.setBlockLight(section.getBlockLight());
                if (section.getSkyLight() != null) moved.setSkyLight(section.getSkyLight());
                prepared[slot] = moved;
            }
        }
        NBTTagCompound fluids = terrain.storedFluids();
        FFDChunkBiomes.setCheckedIds(target, terrain.input.biomeIds);
        terrain.installed = true;
        System.arraycopy(prepared, 0, storage, 0, storage.length);
        FFDVerticalBiomeManager.put(world, target.x, target.z, terrain.vertical);
        FFDStoredFluidStates.read(world, target.x, target.z, fluids, true);
    }

    public enum Layer {LOCAL_MODIFICATIONS, UNDERGROUND_ORES, UNDERGROUND_DECORATION, VEGETAL_DECORATION}

    @FunctionalInterface
    public interface StoredFluidVisitor {
        void accept(int localX, int logicalY, int localZ, IBlockState fluid);
    }

    public static final class PistonMaterials {
        private final Set<IBlockState> states;
        private final List<String> unresolved;

        private PistonMaterials(Set<IBlockState> states, List<String> unresolved) {
            this.states = Collections.unmodifiableSet(states);
            this.unresolved = Collections.unmodifiableList(unresolved);
        }

        public Set<IBlockState> states() {
            return states;
        }

        public boolean complete() {
            return unresolved.isEmpty();
        }

        public List<String> unresolved() {
            return unresolved;
        }
    }

    public static Terrain resume(Input input, NBTTagCompound checkpoint) {
        return resume((ResumeInput) input, checkpoint);
    }

    @Override
    public void close() {
        checkOwner();
        plans = null;
        kernel.close();
    }

    public static class ResumeInput {
        final Kernel kernel;
        final int chunkX, chunkZ;
        final FFDStructureBeard confirmed;
        final long attempt;

        private ResumeInput(Kernel kernel, int chunkX, int chunkZ, long attempt, FFDStructureBeard confirmed) {
            this.kernel = kernel;
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.attempt = attempt;
            this.confirmed = confirmed;
        }

        public int chunkX() { return chunkX; }
        public int chunkZ() { return chunkZ; }
        public long attempt() { return attempt; }
        public long seed() { return kernel.seed; }
        public boolean deepCaves() { return kernel.deep; }
    }

    public static final class Input extends ResumeInput {
        final ModernGenerationInput snapshot;
        private final Climate climate;
        private final int[] biomeIds;

        Input(ResumeInput binding, ModernGenerationInput snapshot, Climate climate) {
            super(binding.kernel, binding.chunkX, binding.chunkZ, binding.attempt, binding.confirmed);
            this.snapshot = snapshot;
            this.climate = climate;
            biomeIds = climate == null ? surfaceIds(snapshot) : climate.biomeIds;
        }

        private Input(Input input) {
            super(input.kernel, input.chunkX, input.chunkZ, input.attempt, input.confirmed);
            snapshot = input.snapshot;
            climate = null;
            biomeIds = input.biomeIds;
        }

        Input withoutClimate() {
            return climate == null ? this : new Input(this);
        }

        public Biome biomeAt(int blockX, int blockZ) { return snapshot.biomeAt(blockX, blockZ); }
    }

    private static int[] surfaceIds(ModernGenerationInput snapshot) {
        int[] ids = new int[256];
        for (int i = 0; i < ids.length; i++) {
            Biome biome = snapshot.biomeAt((snapshot.chunkX << 4) + (i & 15), (snapshot.chunkZ << 4) + (i >> 4));
            int id = Biome.getIdForBiome(biome);
            if (id < 0) throw new IllegalArgumentException("Unregistered surface biome at column " + i);
            ids[i] = id;
        }
        return ids;
    }

    public static final class Climate {
        final Kernel kernel;
        final ModernGenerationInput snapshot;
        private final int[] biomeIds;
        private volatile FFDVerticalBiomeData vertical;
        private volatile byte[] checkpointDigest;

        Climate(Kernel kernel, ModernGenerationInput snapshot, FFDVerticalBiomeData vertical) {
            this.kernel = kernel;
            this.snapshot = snapshot;
            this.vertical = vertical;
            biomeIds = surfaceIds(snapshot);
        }

        public int chunkX() { return snapshot.chunkX; }
        public int chunkZ() { return snapshot.chunkZ; }
        public boolean deepCaves() { return kernel.deep; }
        public int yOffset() { return kernel.deep ? DeepCaves.OFFSET : 0; }
        public int[] biomeIds() { return biomeIds.clone(); }

        public int biomeId(int localX, int localZ) {
            if ((localX | localZ) >>> 4 != 0) throw new IndexOutOfBoundsException("Outside climate tile");
            return biomeIds[localZ << 4 | localX];
        }

        private FFDVerticalBiomeData initial(ModernNoiseContext context) {
            FFDVerticalBiomeData result = vertical;
            if (result != null) return result;
            synchronized (this) {
                if (vertical == null) {
                    FFDVerticalBiomeData sampled = context.verticalSampler().sampleChunk(chunkX(), chunkZ());
                    kernel.check();
                    vertical = sampled;
                }
                return vertical;
            }
        }

        private FFDVerticalBiomeData initial() {
            kernel.check();
            FFDVerticalBiomeData result = vertical;
            if (result != null) return result;
            ModernNoiseContext context = kernel.acquire();
            boolean complete = false;
            try {
                result = initial(context);
                complete = true;
                return result;
            } finally {
                kernel.release(context, complete);
            }
        }

        /**
         * Prepares the noise biome data without exporting a mutable copy.
         */
        public void prepareNoiseBiomes() { initial(); }

        public FFDVerticalBiomeData verticalBiomes() { return initial().copy(); }

        public FFDVerticalBiome noiseBiome(int quartX, int logicalQuartY, int quartZ) {
            kernel.check();
            int cell = logicalQuartY - FFDModernWorldgenData.MIN_Y / FFDVerticalBiomeData.CELL_SIZE;
            if (cell < 0 || cell >= FFDVerticalBiomeData.CELLS_Y) return FFDVerticalBiome.NONE;
            FFDVerticalBiomeData frozen = vertical;
            if (frozen != null && quartX >> 2 == chunkX() && quartZ >> 2 == chunkZ()) {
                return frozen.getClampedNoiseBiome(quartX, logicalQuartY, quartZ);
            }
            FFDVerticalBiome cached = kernel.cache.cachedVerticalBiome(quartX, logicalQuartY, quartZ);
            if (cached != null) return cached;
            ModernNoiseContext context = kernel.acquire();
            boolean complete = false;
            try {
                FFDVerticalBiome result = context.verticalSampler().predictBiome(quartX, logicalQuartY, quartZ);
                kernel.check();
                complete = true;
                return result;
            } finally {
                kernel.release(context, complete);
            }
        }

        public NBTTagCompound save() {
            NBTTagCompound result = ModernTerrainCheckpoint.writeClimate(this, initial());
            kernel.check();
            rememberCheckpoint(result);
            return result;
        }

        void rememberCheckpoint(NBTTagCompound saved) {
            checkpointDigest = saved.getByteArray("Digest").clone();
        }

        byte[] checkpointDigest() {
            byte[] digest = checkpointDigest;
            if (digest == null) throw new IllegalStateException("Shared terrain requires a saved climate");
            return digest;
        }

        FFDVerticalBiomeData checkpointInitial() {
            FFDVerticalBiomeData data = vertical;
            if (data == null) throw new IllegalStateException("Shared terrain requires frozen initial biomes");
            return data;
        }
    }

    static final class Kernel {
        final long seed;
        final boolean sky;
        final boolean deep;
        final boolean extended;
        final int dimension, seaLevel, climateRadius;
        final boolean mapFeatures;
        final byte[] rules, checkpointRules;
        final TerrainStateCodec checkpointStates;
        final FFDModernStoneProvider stones;
        final int radius = WorldGenModernOres.originRadius();
        final long epoch = FFDConfig.generationEpoch();
        final int revision = FFDConfig.configurationRevision();
        final long terrainRevision = VerticalBiomeRegistry.terrainRevision();
        final String[] fluidHosts = FFDConfig.waterloggingAdditionalBlocks;
        final String[] fluidList = FFDConfig.fluidloggingFluidList;
        final FFDConfig.FeatureMode fluidMode = FFDConfig.waterloggingMode;
        final FFDConfig.FluidloggingScope fluidScope = FFDConfig.fluidloggingScope;
        final int minimum = FFDConfig.deepslateTransitionMinY;
        final int maximum = FFDConfig.deepslateTransitionMaxY;
        final int oreScale = FFDConfig.modernOreVeinSizePercent;
        final FFDVerticalBiome[] sampling = FFDVerticalBiome.samplingEntries();
        final FFDVerticalBiome[] features = FFDVerticalBiome.featureEntries();
        final ModernGenerationCache cache = new ModernGenerationCache();
        private final ModernTerrainProfiler.Columns columnProfile =
            ModernTerrainProfiler.ENABLED ? new ModernTerrainProfiler.Columns() : null;
        final ObjectArrayList<ModernNoiseContext> idle = new ObjectArrayList<>();
        private final ObjectArrayList<ModernTerrainCheckpoint.Buffer> checkpointBuffers = new ObjectArrayList<>(1);
        private volatile boolean closed;
        private int inUse;

        Kernel(long seed, boolean sky, boolean deep, FFDModernStoneProvider stones, boolean extended,
               int dimension, int seaLevel, boolean mapFeatures, boolean stableSurface) {
            this.seed = seed;
            this.sky = sky;
            this.deep = deep;
            this.extended = extended;
            this.stones = stones;
            this.dimension = dimension;
            this.seaLevel = seaLevel;
            this.mapFeatures = mapFeatures;
            climateRadius = deep || extended || stableSurface ? 0 : radius;
            rules = ModernGenerationRules.snapshot(this);
            ModernGenerationRules.Checkpoint checkpoint = ModernGenerationRules.checkpointRules(rules);
            checkpointRules = checkpoint.digest;
            checkpointStates = checkpoint.states;
        }

        boolean current() {
            return !closed && FFDConfig.generationEpoch() == epoch && FFDConfig.configurationRevision() == revision
                    && minimum == FFDConfig.deepslateTransitionMinY && maximum == FFDConfig.deepslateTransitionMaxY
                    && oreScale == FFDConfig.modernOreVeinSizePercent
                    && terrainRevision == VerticalBiomeRegistry.terrainRevision()
                    && fluidMode == FFDConfig.waterloggingMode && fluidScope == FFDConfig.fluidloggingScope
                    && Arrays.equals(fluidHosts, FFDConfig.waterloggingAdditionalBlocks)
                    && Arrays.equals(fluidList, FFDConfig.fluidloggingFluidList)
                    && sampling == FFDVerticalBiome.samplingEntries() && features == FFDVerticalBiome.featureEntries();
        }

        void check() {
            if (!current() || Thread.currentThread().isInterrupted()) {
                throw new CancellationException("Expired FFD terrain input");
            }
        }

        ModernNoiseContext acquire() {
            synchronized (this) {
                check();
                inUse++;
                if (!idle.isEmpty()) return idle.pop();
            }
            try {
                return ModernNoiseContext.pooled(seed, stones, cache, deep, extended);
            } catch (RuntimeException | Error failure) {
                release(null, false);
                throw failure;
            }
        }

        void release(ModernNoiseContext context, boolean reusable) {
            if (context != null) context.releaseSamples();
            synchronized (this) {
                inUse--;
                if (columnProfile != null && context != null) columnProfile.collect(context);
                if (closed) {
                    if (inUse == 0) clear();
                } else if (reusable) idle.add(context);
            }
        }

        synchronized ModernTerrainCheckpoint.Buffer borrowCheckpoint() {
            check();
            return checkpointBuffers.isEmpty() ? new ModernTerrainCheckpoint.Buffer() : checkpointBuffers.pop();
        }

        synchronized void releaseCheckpoint(ModernTerrainCheckpoint.Buffer buffer) {
            if (!closed) checkpointBuffers.add(buffer);
        }

        synchronized void close() {
            if (closed) return;
            closed = true;
            idle.clear();
            checkpointBuffers.clear();
            if (inUse == 0) clear();
        }

        private void clear() {
            cache.clear();
            if (columnProfile != null) columnProfile.report(dimension);
        }
    }

    public static final class Terrain implements ModernTerrainStage.Terrain {
        final Input input;
        final ModernProtoChunk proto;
        private final ModernTerrainBuffer buffer;
        private final FFDVerticalBiomeData vertical;
        final BitSet carved;
        final TerrainColumns columns;
        private int next;
        private int applied;
        private boolean sealed;
        private IntLinkedOpenHashSet preparedTicks;
        private boolean installed;
        private ChangeListener listener;
        private Protection protection;
        private boolean applying;
        private boolean notifying;
        private boolean visitingBlockEntities;
        private boolean checkpointing;
        private Int2ObjectLinkedOpenHashMap<IBlockState> stored;
        private boolean failed;
        private int[] updates;

        private Terrain(Input input, ModernProtoChunk proto, BitSet mask) {
            this.input = input;
            this.proto = proto;
            vertical = proto.decorationTerrain.verticalBiomes;
            carved = mask;
            buffer = proto.terrainBuffer(input.snapshot, input.kernel.sky);
            columns = new TerrainColumns(this);
            buffer.track(this);
        }

        Terrain(Input input, ModernProtoChunk proto, BitSet mask, FFDVerticalBiomeData vertical,
                int next, int applied, Int2ObjectLinkedOpenHashMap<IBlockState> stored, DataInput in, boolean legacy,
                boolean legacyMasks) throws IOException {
            this.input = input;
            this.proto = proto;
            this.next = next;
            this.applied = applied;
            this.stored = stored;
            this.vertical = vertical;
            if ((applied & 1 << Layer.VEGETAL_DECORATION.ordinal()) != 0) proto.completeTerrain(vertical);
            carved = mask;
            buffer = proto.terrainBuffer(input.snapshot, input.kernel.sky);
            columns = new TerrainColumns(this, in, legacy, legacyMasks);
            buffer.track(this);
            if (next == LAYERS) releaseLayers();
        }

        @Override public int chunkX() { return input.chunkX(); }
        @Override public int chunkZ() { return input.chunkZ(); }
        public long attempt() { return input.attempt(); }
        public long seed() { return input.seed(); }
        @Override public boolean deepCaves() { return input.deepCaves(); }
        @Override public int minY() { return FFDModernWorldgenData.MIN_Y; }
        @Override public int maxYExclusive() {
            return deepCaves() ? ModernProtoChunk.DEEP_CAVES_TOP + 1 : minY() + FFDModernWorldgenData.HEIGHT;
        }
        public int yOffset() { return deepCaves() ? DeepCaves.OFFSET : 0; }
        public boolean hasSkyLight() { return input.kernel.sky; }
        @Override public ExtendedBlockStorage[] sections() { return proto.sections(); }
        public int[] biomeIds() { return input.biomeIds.clone(); }
        @Override public Biome biomeAt(int x, int z) { return input.biomeAt(x, z); }
        public FFDVerticalBiomeData verticalBiomes() { return vertical; }
        public long[] carvedMask() {
            if (carved.isEmpty()) return new long[0];
            long[] raw = carved.toLongArray();
            int offset = (WorldGenModernCarvers.blockYAt(0) - minY()) << 2;
            int length = Math.min(raw.length, ((maxYExclusive() - minY()) << 2) - offset);
            while (length > 0 && raw[length - 1] == 0L) length--;
            if (length == 0) return new long[0];
            if (offset == 0 && length == raw.length) return raw;
            long[] result = new long[offset + length];
            System.arraycopy(raw, 0, result, offset, length);
            return result;
        }
        public boolean wasCarved(int x, int y, int z) {
            checkPosition(x, y, z);
            int index = WorldGenModernCarvers.maskIndex(x, y, z);
            return index >= 0 && carved.get(index);
        }
        public int height(Height kind, int x, int z) { return columns.height(kind, x, z); }
        public int waterBaseY(int x, int z) { return columns.waterBaseY(x, z); }
        public int waterTopY(int x, int z) { return columns.waterTopY(x, z); }
        public long[] dirtyColumns() { return columns.dirty.toLongArray(); }
        public int dirtyFaces() { return columns.faces; }

        static boolean acceptsStoredFluid(IBlockState host, IBlockState fluid) {
            // Migrated native hosts can also carry an exact flow level while wet.
            return (FFDConfig.isAdditionalWaterloggingBlock(host.getBlock())
                || WaterloggedBlockApi.isWaterlogged(host) && WaterloggedBlockApi.canBeWaterlogged(host))
                && FFDConfig.isFluidAllowed(WaterloggedBlockApi.getFluidForBlock(fluid.getBlock()));
        }

        public boolean isSealed() {
            return sealed;
        }

        public boolean decorationFinished() { return sealed || preparedTicks != null; }

        public int completedLayers() {
            return next;
        }

        /**
         * Drop the recomputable lattice while an exclusive page waits to be saved.
         */
        public void releaseNoise() {
            writable();
            proto.releaseNoise();
        }

        public NBTTagCompound checkpoint() {
            return checkpoint(null);
        }

        private void checkPosition(int x, int y, int z) {
            if ((x | z) >>> 4 != 0 || y < minY() || y >= maxYExclusive()) {
                throw new IndexOutOfBoundsException("Outside " + chunkX() + "," + chunkZ() + " at " + x + "," + y + "," + z);
            }
        }

        private void writable() {
            if (sealed || failed || notifying || applying || checkpointing) {
                throw new IllegalStateException("Terrain is not writable");
            }
            input.kernel.check();
        }

        @Override public IBlockState stateAt(int x, int y, int z) {
            checkPosition(x, y, z);
            return buffer.stateAt(x, y, z);
        }

        @Override public void setState(int x, int y, int z, IBlockState state) {
            writable();
            checkPosition(x, y, z);
            buffer.setState(x, y, z, Objects.requireNonNull(state));
        }

        public void protect(Protection protection) {
            writable();
            this.protection = protection;
        }

        boolean protectedAt(int x, int y, int z) {
            return applying && protection != null && protection.protectedAt(x & 15, y, z & 15);
        }

        public void onChange(ChangeListener listener) {
            writable();
            this.listener = listener;
        }

        public void changed(int x, int y, int z, IBlockState before) {
            writable();
            IBlockState actual = stateAt(x, y, z);
            if (actual != before) written(x, y, z, Objects.requireNonNull(before), actual);
        }

        public void changed(int x, int y, int z) {
            writable();
            IBlockState actual = stateAt(x, y, z);
            if (listener != null) throw new IllegalStateException("The listener requires the previous state");
            written(x, y, z, null, actual);
        }

        /**
         * The shared form belongs beside the last saved or restored image of this exact climate.
         */
        public NBTTagCompound checkpoint(@Nullable Climate climate) {
            writable();
            if (climate != null && (climate.kernel != input.kernel || climate.chunkX() != chunkX()
                || climate.chunkZ() != chunkZ())) throw new IllegalArgumentException("Foreign terrain climate");
            // A privately restored standalone terrain has its own frozen IDs, even if a climate is now supplied.
            Climate shared = climate != null && input.biomeIds == climate.biomeIds ? climate : null;
            checkpointing = true;
            try {
                NBTTagCompound result = ModernTerrainCheckpoint.writeTerrain(this, applied, stored, shared);
                input.kernel.check();
                return result;
            } finally {
                checkpointing = false;
            }
        }

        static boolean canStore(IBlockState host, IBlockState fluid) {
            return FFDConfig.isAdditionalWaterloggingBlock(host.getBlock())
                    && WaterloggedPlantFluid.isSourceFluid(fluid)
                    && FFDConfig.isFluidAllowed(WaterloggedBlockApi.getFluidForBlock(fluid.getBlock()));
        }

        private void store(int packed, IBlockState fluid) {
            if (stored == null) stored = new Int2ObjectLinkedOpenHashMap<>();
            stored.put(packed, fluid);
        }

        public void importFluid(int localX, int logicalY, int localZ, IBlockState expected, IBlockState fluid) {
            writable();
            if (stateAt(localX, logicalY, localZ) != expected) {
                throw new IllegalStateException("Changed fluid host at " + localX + "," + logicalY + "," + localZ);
            }
            if (!canStore(expected, fluid)) throw new IllegalArgumentException("Invalid contained fluid or host");
            int packed = FFDHeightHooks.packLocalBlockChange(localX, logicalY, localZ);
            if (stored != null && stored.get(packed) == fluid) return;
            store(packed, fluid);
            columns.changed(localX, logicalY, localZ);
        }

        void written(int x, int y, int z, IBlockState before, IBlockState state) {
            proto.blockEntities().blockChanged((chunkX() << 4) + x, y, (chunkZ() << 4) + z, state);
            int packed = FFDHeightHooks.packLocalBlockChange(x, y, z);
            if (preparedTicks != null && (before == null || before.getBlock() != state.getBlock()
                || WaterloggedBlockApi.isWaterlogged(before) && !WaterloggedBlockApi.isWaterlogged(state))) {
                preparedTicks.remove(packed);
                preparedTicks.remove(packed | FFDGeneratedFluidTicks.EXPLICIT);
            }
            if (stored != null && (before == null || before.getBlock() != state.getBlock()
                    || WaterloggedBlockApi.isWaterlogged(before) && !WaterloggedBlockApi.isWaterlogged(state))) {
                stored.remove(packed);
            }
            if (before != null && canStore(state, before)) store(packed, before);
            columns.changed(x, y, z);
            if (listener != null) {
                notifying = true;
                try {
                    listener.changed(x, y, z, before, state);
                } catch (RuntimeException | Error failure) {
                    failed = true;
                    throw failure;
                } finally {
                    notifying = false;
                }
            }
        }

        /**
         * Reconcile a private page's exact stored state after the host write has completed.
         * Null removes only the attachment. Seal derives host ticks from the surviving entries.
         */
        public void replaceStoredFluid(int localX, int logicalY, int localZ, IBlockState expected,
                                       @Nullable IBlockState fluid) {
            writable();
            if (visitingBlockEntities)
                throw new IllegalStateException("Cannot import fluids during a block entity visit");
            if (stateAt(localX, logicalY, localZ) != expected) {
                throw new IllegalStateException("Changed fluid host at " + localX + "," + logicalY + "," + localZ);
            }
            int packed = FFDHeightHooks.packLocalBlockChange(localX, logicalY, localZ);
            if (fluid == null) {
                if (stored == null || stored.remove(packed) == null) return;
            } else {
                if (!acceptsStoredFluid(expected, fluid))
                    throw new IllegalArgumentException("Invalid contained fluid or host");
                if (stored != null && stored.get(packed) == fluid) return;
                store(packed, fluid);
            }
            columns.changed(localX, logicalY, localZ);
        }

        public IBlockState storedFluid(int x, int y, int z) {
            checkPosition(x, y, z);
            return stored == null ? null : stored.get(FFDHeightHooks.packLocalBlockChange(x, y, z));
        }

        public int storedFluidCount() {
            return stored == null ? 0 : stored.size();
        }

        /**
         * Visit the native table in its saved order, without exporting the chunk's NBT image.
         */
        public void visitStoredFluids(StoredFluidVisitor visitor) {
            if (stored == null || stored.isEmpty()) return;
            boolean previous = notifying;
            notifying = true;
            try {
                ObjectIterator<Int2ObjectMap.Entry<IBlockState>> it = stored.int2ObjectEntrySet().fastIterator();
                while (it.hasNext()) {
                    Int2ObjectMap.Entry<IBlockState> pair = it.next();
                    int key = pair.getIntKey();
                    visitor.accept(key >> 12 & 15, FFDHeightHooks.unpackLocalBlockY(key), key >> 8 & 15, pair.getValue());
                }
            } finally {
                notifying = previous;
            }
        }

        public NBTTagCompound storedFluids() {
            NBTTagCompound result = new NBTTagCompound();
            NBTTagList entries = new NBTTagList();
            result.setTag("Entries", entries);
            if (storedFluidCount() == 0) return result;
            visitStoredFluids((x, y, z, fluid) -> {
                NBTTagCompound tag = new NBTTagCompound();
                tag.setLong("Pos", new BlockPos((chunkX() << 4) + x, y + yOffset(), (chunkZ() << 4) + z).toLong());
                FFDStoredFluidStates.writeIdentity(tag, stateAt(x, y, z).getBlock(), fluid);
                entries.appendTag(tag);
            });
            return result;
        }

        public void blockEntity(int x, int y, int z, NBTTagCompound nbt) {
            writable();
            IBlockState expected = stateAt(x, y, z);
            if (!proto.blockEntities().stage((chunkX() << 4) + x, y, (chunkZ() << 4) + z, expected, nbt)) {
                throw new IllegalArgumentException("Block has no tile entity");
            }
        }

        public void visitBlockEntities(FFDGeneratedBlockEntities.Visitor visitor) {
            boolean previous = visitingBlockEntities;
            visitingBlockEntities = true;
            try {
                proto.blockEntities().visit(visitor);
            } finally {
                visitingBlockEntities = previous;
            }
        }

        public void markFluidUpdate(int x, int y, int z, boolean explicit) {
            writable();
            checkPosition(x, y, z);
            int pos = FFDHeightHooks.packLocalBlockChange(x, y, z);
            int key = explicit ? pos | FFDGeneratedFluidTicks.EXPLICIT : pos;
            if (preparedTicks == null) proto.fluidUpdates().add(key);
            else {
                int accepted = normalizeFluid(key);
                if (accepted != -1) preparedTicks.add(accepted);
            }
        }

        int[] pendingFluidUpdates() {
            return preparedTicks == null ? proto.fluidUpdates().toIntArray() : preparedTicks.toIntArray();
        }

        public int[] fluidUpdates() {
            return sealed ? updates : pendingFluidUpdates();
        }

        void restoreDecorationFinished() throws IOException {
            if (next != LAYERS) throw new IOException("Finished decoration has pending layers");
            IntArrayList pending = proto.fluidUpdates();
            int count = pending.size();
            int[] data = pending.elements();
            preparedTicks = new IntLinkedOpenHashSet(count);
            for (int i = 0; i < count; i++) {
                int key = data[i];
                int x = key >> 12 & 15, y = FFDHeightHooks.unpackLocalBlockY(key), z = key >> 8 & 15;
                if (y < minY() || y >= maxYExclusive() || deepCaves() && y >= ModernProtoChunk.DEEP_CAVES_ROOF) {
                    throw new IOException("Finalized fluid tick outside terrain");
                }
                IBlockState state = buffer.stateAt(x, y, z);
                Block block = state.getBlock();
                boolean explicit = (key & FFDGeneratedFluidTicks.EXPLICIT) != 0;
                boolean validHost = block == Blocks.WATER || block == Blocks.LAVA
                    || block == Blocks.FLOWING_WATER || block == Blocks.FLOWING_LAVA
                    || WaterloggedBlockApi.isWaterlogged(state) || explicit && block instanceof IFluidBlock;
                if (!validHost || explicit && !(block instanceof IFluidBlock) || !preparedTicks.add(key)) {
                    throw new IOException("Invalid finalized fluid tick");
                }
            }
            pending.clear();
            pending.trim();
            proto.releaseNoise();
        }

        public void apply(Layer layer) { advance(layer, true); }
        public void skip(Layer layer) { advance(layer, false); }

        private void advance(Layer layer, boolean execute) {
            writable();
            if (layer.ordinal() != next) throw new IllegalStateException("Unexpected FFD layer " + layer);
            if (execute) {
                Kernel kernel = input.kernel;
                ModernNoiseContext context = kernel.acquire();
                boolean complete = false;
                applying = true;
                proto.blockEntities().protect(protection);
                try {
                    if (proto.structureTerrain().isEmpty()) proto.requireNoise(context, chunkX(), chunkZ());
                    context.pipeline().decorate(proto, buffer, layer);
                    if (deepCaves() && layer == Layer.UNDERGROUND_DECORATION) deepEntrance();
                    kernel.check();
                    complete = true;
                } finally {
                    proto.blockEntities().protect(null);
                    applying = false;
                    failed |= !complete;
                    kernel.release(context, complete);
                }
            }
            if (execute) applied |= 1 << next;
            next++;
            if (next == LAYERS) releaseLayers();
        }

        private void releaseLayers() {
            // Extended's final bedrock correction can still need the density sampler.
            proto.releaseDecoration(input.kernel.extended);
        }

        private void deepEntrance() {
            if (chunkX() != DeepCaves.ENTRANCE.getX() >> 4 || chunkZ() != DeepCaves.ENTRANCE.getZ() >> 4) return;
            int feet = DeepCaves.ENTRANCE.getY() - yOffset();
            for (int z = 5; z <= 11; z++) {
                for (int x = 5; x <= 11; x++) {
                    buffer.setState(x, feet - 1, z, Blocks.STONE.getDefaultState());
                    IBlockState state = (x == 5 || x == 11 || z == 5 || z == 11 ? Blocks.STONE : Blocks.AIR).getDefaultState();
                    buffer.setState(x, feet, z, state);
                    buffer.setState(x, feet + 1, z, state);
                }
            }
        }

        /**
         * Complete native block changes at the decoration step. The owner may still place
         * neighboring features, checkpoint, and recompute light before the one-way seal.
         */
        public void finishDecoration() {
            writable();
            if (preparedTicks != null) return;
            if (next != LAYERS) throw new IllegalStateException("Unfinished FFD terrain layers");
            failed = true;
            if (input.kernel.extended) restoreExtendedBedrock();
            proto.releaseNoise();
            IntArrayList pending = proto.fluidUpdates();
            IntLinkedOpenHashSet accepted = new IntLinkedOpenHashSet(pending.size());
            int[] data = pending.elements();
            for (int i = 0, count = pending.size(); i < count; i++) {
                int tick = normalizeFluid(data[i]);
                if (tick != -1) accepted.add(tick);
            }
            pending.clear();
            pending.trim();
            accepted.trim();
            preparedTicks = accepted;
            columns.finish();
            input.kernel.check();
            failed = false;
        }

        public void seal() {
            writable();
            finishDecoration();
            ExtendedBlockStorage[] storage = sections();
            for (int i = 0; i < storage.length; i++) {
                ExtendedBlockStorage section = storage[i];
                if (section != null && section.getYLocation() != minY() + (i << 4)) {
                    throw new IllegalStateException("Misplaced logical section " + i);
                }
            }
            failed = true;
            if (stored != null) preparedTicks.addAll(stored.keySet());
            updates = preparedTicks.toIntArray();
            columns.finish();
            input.kernel.check();
            preparedTicks = null;
            sealed = true;
            listener = null;
            protection = null;
            failed = false;
        }

        private void restoreExtendedBedrock() {
            ExtendedBlockStorage base = sections()[-minY() >> 4];
            if (!ModernSectionContents.mayContain(base, state -> state.getBlock() == Blocks.BEDROCK)) return;
            Kernel kernel = input.kernel;
            ModernNoiseContext context = kernel.acquire();
            boolean complete = false;
            applying = true;
            try {
                ModernTerrainPipeline pipeline = context.pipeline();
                ModernNoiseChunk noise = proto.requireNoise(context, chunkX(), chunkZ());
                pipeline.clearLegacyBedrock(buffer, noise, pipeline.aquifer(noise),
                        chunkX() << 4, chunkZ() << 4, proto.fluidUpdates(), input.confirmed);
                complete = true;
            } finally {
                applying = false;
                kernel.release(context, complete);
            }
        }

        private int normalizeFluid(int packed) {
            int x = packed >> 12 & 15, y = FFDHeightHooks.unpackLocalBlockY(packed), z = packed >> 8 & 15;
            if (y < minY() || y >= maxYExclusive() || deepCaves() && y >= ModernProtoChunk.DEEP_CAVES_ROOF) return -1;
            IBlockState state = buffer.stateAt(x, y, z);
            Block block = state.getBlock();
            // Spread from the original state when the full neighbourhood is ready. A temporary
            // flowing block would dirty light and meshes even at a completely enclosed source.
            if (block == Blocks.WATER || block == Blocks.LAVA) {
                if (protection != null && protection.protectedAt(x, y, z)) return -1;
            } else if (block != Blocks.FLOWING_WATER && block != Blocks.FLOWING_LAVA
                && !WaterloggedBlockApi.isWaterlogged(state)
                && !((packed & FFDGeneratedFluidTicks.EXPLICIT) != 0 && block instanceof IFluidBlock)) {
                return -1;
            }
            return block instanceof IFluidBlock ? packed : packed & ~FFDGeneratedFluidTicks.EXPLICIT;
        }
    }
}
