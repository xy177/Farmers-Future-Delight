package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent.Decorate.EventType;
import net.minecraftforge.fluids.FluidRegistry;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge.Height;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nullable;
import java.util.Objects;
import java.util.Random;
import java.util.function.Consumer;

public final class FFDCanopyFeatures {
    public static final String PLANT_GROW = "farmers_future_delight:plant_grow";
    private static final Kind[] KINDS = Kind.values();
    private static final String[] CONTENT = {
            "pink_petals", "cherry_log", "cherry_leaves",
            "pale_oak_log", "pale_oak_leaves", "pale_moss_block", "pale_moss_carpet",
            "eyeblossom", "pale_hanging_moss", "creaking_heart", "leaf_litter",
            "red_shrub", "poplar_log", "red_poplar_leaves", "orange_poplar_leaves", "yellow_poplar_leaves",
            "shelf_mushroom",
            "mangrove_log", "mangrove_leaves", "mangrove_roots", "muddy_mangrove_roots", "mangrove_propagule"
    };

    public enum Kind {
        CHERRY_GROVE(0x0A33EA7D5919B993L, 0, 1, EventType.FLOWERS, EventType.TREE),
        PALE_GARDEN(0x7300A1C5D14FL, 0, 1, EventType.TREE, EventType.FLOWERS),
        DAPPLED_FOREST(0x4D4F50A91F4BL, 0, 1, EventType.TREE, EventType.FLOWERS),
        MANGROVE_SWAMP(0x28929A6589DB3CA9L, -1, 2, EventType.TREE);

        private final long salt;
        private final int min, max;
        private final EventType[] gates;

        Kind(long salt, int min, int max, EventType... gates) {
            this.salt = salt;
            this.min = min;
            this.max = max;
            this.gates = gates;
        }

        public int minReadOffset() { return min; }
        public int maxReadOffset() { return max; }
        public int minWriteOffset() { return min; }
        public int maxWriteOffset() { return max; }

        public boolean enabled() {
            switch (this) {
                case CHERRY_GROVE: return FFDConfig.isCategoryEnabled("trails_and_tales.generation");
                case PALE_GARDEN: return FFDConfig.isCategoryEnabled("garden_awakens.generation");
                case DAPPLED_FOREST: return FFDConfig.isContentEnabled("dappled_forest");
                case MANGROVE_SWAMP: return FFDConfig.isCategoryEnabled("wild_update.generation");
                default: return true;
            }
        }

        public int biomeId() {
            switch (this) {
                case CHERRY_GROVE: return Biome.getIdForBiome(FFDBiomes.CHERRY_GROVE);
                case PALE_GARDEN: return Biome.getIdForBiome(FFDBiomes.PALE_GARDEN);
                case DAPPLED_FOREST: return Biome.getIdForBiome(FFDBiomes.DAPPLED_FOREST);
                case MANGROVE_SWAMP: return Biome.getIdForBiome(FFDBiomes.MANGROVE_SWAMP);
                default: throw new AssertionError(this);
            }
        }
    }

    private FFDCanopyFeatures() {}

    public static Settings capture() {
        synchronized (FFDConfig.class) {
            return new Settings();
        }
    }

    public static final class Settings {
        private final int[] biomes = new int[KINDS.length];
        private final ObjectOpenHashSet<String> content = new ObjectOpenHashSet<>(CONTENT.length);
        private final BeeNestTreeGeneration.Settings bees = BeeNestTreeGeneration.freezeSettings();
        private final boolean mossCarpet = FFDItems.isMossEnabled() && FFDItems.isBlockRegistered(FFDBlocks.MOSS_CARPET);

        private Settings() {
            FFDLushCaveBlockProvider.get();
            for (Kind kind : KINDS) biomes[kind.ordinal()] = kind.enabled() ? kind.biomeId() : -1;
            for (String id : CONTENT) {
                if (FFDConfig.isContentEnabled(id)) content.add(id);
            }
        }

        public boolean enabled(Kind kind) { return biomeId(kind) >= 0; }
        public int biomeId(Kind kind) { return biomes[kind.ordinal()]; }

        @Nullable
        public Run begin(Kind kind, FFDFeature.View source, FFDFeature.Plan plan) {
            return beginDirect(kind, source, plan);
        }

        /**
         * Placement in an exclusive writable generation region.
         */
        @Nullable
        public Run beginDirect(Kind kind, FFDFeature.View source, FFDFeature.Plan plan) {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(source, "source");
            Objects.requireNonNull(plan, "plan");
            int biome = biomeId(kind);
            if (biome < 0) return null;
            int x0 = source.chunkX() << 4, z0 = source.chunkZ() << 4;
            for (int x = x0, endX = x0 + 32; x < endX; x++) {
                for (int z = z0, endZ = z0 + 32; z < endZ; z++) {
                    if (source.surfaceBiomeId(x, z) == biome) return new Run(kind, source, plan, this);
                }
            }
            return null;
        }
    }

    public static final class Run {
        private final Kind kind;
        private final Area area;
        private final BlockPos origin;
        private final long chunkSeed;
        private final Random random;
        private int phase;
        private boolean gateOpen, failed;

        Run(Kind kind, FFDFeature.View source, FFDFeature.Plan plan, Settings settings) {
            this.kind = kind;
            this.area = new Area(source, settings, plan);
            int x = source.chunkX(), z = source.chunkZ();
            this.origin = new BlockPos(x << 4, 0, z << 4);
            this.chunkSeed = source.seed() ^ x * 341873128712L ^ z * 132897987541L;
            this.random = new Random(chunkSeed ^ kind.salt);
        }

        public BlockPos origin() { return origin; }

        @Nullable
        public EventType pendingGate() {
            return phase == kind.gates.length ? null : kind.gates[phase];
        }

        public Random random() {
            requireOpen();
            return random;
        }

        public FFDFeature.Editor editor() {
            requireOpen();
            return area;
        }

        private void requireOpen() {
            if (failed || pendingGate() == null) throw new IllegalStateException("Canopy planning has finished");
        }

        public void beforeStep(Consumer<FFDFeature.Editor> gate) {
            requireOpen();
            if (gateOpen || area.active != null) throw new IllegalStateException("Recursive canopy gate");
            gateOpen = true;
            try {
                area.capture(false, () -> gate.accept(area));
                if (failed) throw new IllegalStateException("A nested canopy placement failed");
            } catch (RuntimeException | Error failure) {
                failed = true;
                throw failure;
            } finally {
                gateOpen = false;
            }
        }

        public void object(boolean atomic, Runnable action) {
            if (!gateOpen || failed) throw new IllegalStateException("Canopy object outside gate");
            try {
                area.capture(atomic, action);
            } catch (RuntimeException | Error failure) {
                failed = true;
                throw failure;
            }
        }

        public boolean step(boolean allowed) {
            requireOpen();
            if (gateOpen || area.active != null) throw new IllegalStateException("Recursive canopy step");
            EventType gate = pendingGate();
            try {
                if (allowed) {
                    if (gate == EventType.TREE) trees();
                    else area.capture(false, this::flowers);
                }
                phase++;
                if (kind == Kind.DAPPLED_FOREST && phase == 1 && !contentEnabled(area, "red_shrub")) phase++;
                return phase == kind.gates.length;
            } catch (RuntimeException | Error failure) {
                failed = true;
                throw failure;
            }
        }

        private void trees() {
            switch (kind) {
                case CHERRY_GROVE: WorldGenCherryGrove.trees(area, origin, random); break;
                case PALE_GARDEN: WorldGenPaleOak.trees(area, origin, random); break;
                case DAPPLED_FOREST: WorldGenPoplar.trees(area, origin, random); break;
                case MANGROVE_SWAMP: WorldGenMangroveSwamp.trees(area, origin, random); break;
                default: throw new AssertionError(kind);
            }
        }

        private void flowers() {
            switch (kind) {
                case CHERRY_GROVE: WorldGenCherryGrove.flowers(area, origin, random); break;
                case PALE_GARDEN: WorldGenPaleOak.flowers(area, origin, random, chunkSeed); break;
                case DAPPLED_FOREST: WorldGenPoplar.flowers(area, origin, random); break;
                default: throw new AssertionError(kind);
            }
        }
    }

    public static void applyPlantGrow(World world, BlockPos ground, IBlockState expected, NBTTagCompound payload) {
        if (world.isRemote || world instanceof WorldServer && !((WorldServer) world).isCallingFromMinecraftThread()) {
            throw new IllegalStateException("Plant growth callback requires the server world thread");
        }
        int x = payload.hasKey("SourceX", 3) ? payload.getInteger("SourceX") : ground.getX();
        int z = payload.hasKey("SourceZ", 3) ? payload.getInteger("SourceZ") : ground.getZ();
        if (payload.getInteger("SourceY") != ground.getY() + 1
                || x < ground.getX() - 1 || x > ground.getX() || z < ground.getZ() - 1 || z > ground.getZ()) {
            throw new IllegalArgumentException("Invalid plant growth position");
        }
        expected.getBlock().onPlantGrow(expected, world, ground, new BlockPos(x, ground.getY() + 1, z));
    }

    static int height(IBlockAccess area, int x, int z) {
        return area instanceof World ? ((World) area).getHeight(x, z) : ((FFDFeature.View) area).legacyHeight(x, z);
    }

    static boolean loaded(IBlockAccess area, BlockPos pos) {
        return !(area instanceof World) || ((World) area).isBlockLoaded(pos);
    }

    static boolean outside(IBlockAccess area, BlockPos pos) {
        if (area instanceof World) return FFDHeightHooks.isOutsideBuildHeight((World) area, pos);
        return pos.getY() < FFDFeatureAccess.minY(area) || pos.getY() >= FFDFeatureAccess.maxY(area);
    }

    static boolean isWaterSource(IBlockAccess area, BlockPos pos) {
        if (!(area instanceof FFDFeature.View)) return WaterloggedBlockApi.isWaterSource(area, pos);
        IBlockState host = area.getBlockState(pos);
        if (host.getMaterial() == Material.WATER && WaterloggedBlockApi.isWaterSource(host)) return true;
        IBlockState fluid = ((FFDFeature.View) area).fluidReplacement(pos.getX(), pos.getY(), pos.getZ(), host);
        return WaterloggedBlockApi.getFluidForBlock(fluid.getBlock()) == FluidRegistry.WATER
                && WaterloggedBlockApi.isWaterSource(fluid);
    }

    static void restoreFluid(FFDFeature.Editor area, BlockPos pos, IBlockState host) {
        IBlockState next = area.fluidReplacement(pos.getX(), pos.getY(), pos.getZ(), host);
        if (next.getBlock() == Blocks.WATER || next.getBlock() == Blocks.LAVA) {
            next = BlockLiquid.getFlowingBlock(next.getMaterial()).getDefaultState()
                    .withProperty(BlockLiquid.LEVEL, next.getValue(BlockLiquid.LEVEL));
        }
        if (FFDFeatureAccess.set(area, pos, next, 2 | 16)
                && (next.getBlock() == Blocks.FLOWING_WATER || next.getBlock() == Blocks.FLOWING_LAVA)) {
            NBTTagCompound tick = new NBTTagCompound();
            tick.setBoolean("Explicit", false);
            area.effect(FFDFeature.TICK, pos, tick);
        }
    }

    static boolean contentEnabled(IBlockAccess area, String id) {
        Settings settings = settings(area);
        return settings == null ? FFDConfig.isContentEnabled(id) : settings.content.contains(id);
    }

    static boolean mossCarpetEnabled(IBlockAccess area) {
        Settings settings = settings(area);
        return settings == null ? FFDItems.isMossEnabled() && FFDItems.isBlockRegistered(FFDBlocks.MOSS_CARPET)
                : settings.mossCarpet;
    }

    private static Settings settings(IBlockAccess area) {
        if (area instanceof Area) return ((Area) area).settings;
        if (area instanceof FFDFeatureBuffer) {
            FFDJigsawFeatures.Settings features = ((FFDFeatureBuffer) area).features;
            if (features != null) return features.canopy;
        }
        return null;
    }

    static BeeNestTreeGeneration.Settings beeSettings(FFDFeature.Editor area) {
        Settings settings = settings(area);
        if (settings != null) return settings.bees;
        throw new IllegalStateException("Missing frozen bee nest generation settings");
    }

    static void attempt(IBlockAccess area, Runnable run) {
        if (area instanceof Area) ((Area) area).capture(true, run);
        else run.run();
    }

    private static final class Area implements FFDFeature.Editor {
        private final FFDFeature.View source;
        private final Settings settings;
        private final FFDFeature.Plan plan;
        private FFDFeature.ObjectPlan active;
        private int ordinal;

        private Area(FFDFeature.View source, Settings settings, FFDFeature.Plan plan) {
            this.source = source;
            this.settings = settings;
            this.plan = plan;
        }

        private void capture(boolean atomic, Runnable action) {
            FFDFeature.ObjectPlan outer = active;
            active = atomic ? plan.atomic(ordinal++) : plan.compose(ordinal++);
            try {
                action.run();
            } finally {
                active = outer;
            }
        }

        @Override public long seed() { return source.seed(); }
        @Override public int chunkX() { return source.chunkX(); }
        @Override public int chunkZ() { return source.chunkZ(); }
        @Override public boolean containsColumn(int x, int z) { return source.containsColumn(x, z); }
        @Override public int minY() { return source.minY(); }
        @Override public int maxYExclusive() { return source.maxYExclusive(); }
        @Override public int surfaceBiomeId(int x, int z) { return source.surfaceBiomeId(x, z); }
        @Override public int verticalBiomeId(int x, int y, int z) { return source.verticalBiomeId(x, y, z);
        }

        @Override
        public boolean planPlantGrowth(FFDFeature.Editor area, BlockPos ground, BlockPos origin) {
            return source.planPlantGrowth(area, ground, origin);
        }

        @Override
        public int waterBaseY(int x, int z) {
            return source.waterBaseY(x, z);
        }

        @Override
        public int waterTopY(int x, int z) {
            return source.waterTopY(x, z); }
        @Override public WorldType getWorldType() { return source.getWorldType();
        }

        @Override
        public IBlockState get(int x, int y, int z) {
            return source.get(x, y, z); }
        @Override public IBlockState fluidReplacement(int x, int y, int z, IBlockState host) {
            return source.fluidReplacement(x, y, z, host);
        }

        @Override
        public boolean hasFluid(int x, int y, int z) {
            return source.hasFluid(x, y, z);
        }

        @Override
        public int height(Height kind, int x, int z) {
            return source.height(kind, x, z); }

        @Override public void set(int x, int y, int z, IBlockState state) {
            if (active == null) throw new IllegalStateException("Block write outside a canopy placement");
            if (y < minY() || y >= maxYExclusive()) throw new IndexOutOfBoundsException("Block outside terrain");
            IBlockState before = source.get(x, y, z);
            if (before != state) active.set(x, y, z, before, state);
        }

        @Override public void effect(String type, BlockPos pos, NBTTagCompound data) {
            if (active == null) throw new IllegalStateException("Effect outside a canopy placement");
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            FFDFeature.emitEffect(active, plan.nextEffect(), type, x, y, z, source.get(x, y, z), data);
        }
    }
}
