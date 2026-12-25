package xy177.farmersfuturedelight.common;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeRegistry;
import xy177.farmersfuturedelight.common.FFDWorldGenerator.SeagrassSettings;
import xy177.farmersfuturedelight.common.biome.BiomeModernOcean;
import xy177.farmersfuturedelight.common.block.BlockKelpHead;
import xy177.farmersfuturedelight.common.block.BlockKelpPlant;
import xy177.farmersfuturedelight.common.block.BlockSeaPickle;
import xy177.farmersfuturedelight.common.block.BlockSeagrass;
import xy177.farmersfuturedelight.common.block.BlockTallSeagrass;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeProvider;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeResolver;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.worldgen.FFDFeature;
import xy177.farmersfuturedelight.common.worldgen.WorldGenCoralReefs;

import java.util.BitSet;
import java.util.Random;

public final class FFDAquaticFeatures {
    private final long seed;
    private final FFDModernBiomeResolver climate;
    private final Int2ObjectOpenHashMap<Profile> profiles = new Int2ObjectOpenHashMap<>();
    private final boolean kelp, grass, pickles;
    private final boolean kelpFilter, grassFilter;
    private final int warmRatio = FFDConfig.kelpWarmNoiseRatio;
    private final int coldRatio = FFDConfig.kelpColdNoiseRatio;
    private final int scale = FFDConfig.kelpNoiseScale;
    private final int maxBody = FFDConfig.kelpWorldgenMaxBodyHeight;
    private final int pickleRarity = FFDConfig.seaPickleRarity;
    private final int pickleAttempts = FFDConfig.seaPickleWorldgenAttempts;
    private final int pickleOffset = FFDConfig.seaPickleWorldgenOffsetRadius;
    private final WorldGenCoralReefs.Palette reefs;

    public static FFDAquaticFeatures capture(long seed, FFDModernBiomeProvider provider) {
        return new FFDAquaticFeatures(seed,
                provider == null ? null : new FFDModernBiomeResolver(new FFDModernWorldgenData(seed), seed,
                        provider.resolver().hasStableTies()),
                FFDItems.isBlockRegistered(FFDBlocks.KELP) && FFDItems.isKelpEnabled(),
                FFDItems.isBlockRegistered(FFDBlocks.SEAGRASS) && FFDItems.isSeagrassEnabled(),
                FFDItems.isBlockRegistered(FFDBlocks.SEA_PICKLE) && FFDItems.isSeaPickleEnabled(),
                WorldGenCoralReefs.capture());
    }

    FFDAquaticFeatures(long seed, FFDModernBiomeResolver climate, boolean kelp, boolean grass, boolean pickles,
                       WorldGenCoralReefs.Palette reefs) {
        this.seed = seed;
        this.climate = climate;
        this.kelp = kelp;
        this.grass = grass;
        this.pickles = pickles;
        this.reefs = reefs;
        kelpFilter = VerticalBiomeRegistry.hasKelpFilter();
        grassFilter = VerticalBiomeRegistry.hasSeagrassFilters();
        for (Biome biome : Biome.REGISTRY) profiles.put(Biome.getIdForBiome(biome), new Profile(biome));
    }

    private Profile profile(FFDFeature.View source, int x, int z) {
        int id = source.surfaceBiomeId(x, z);
        Profile profile = profiles.get(id);
        if (profile == null) throw new IllegalStateException("Unknown aquatic biome " + id);
        return profile;
    }

    private boolean warmOcean(FFDFeature.View source, int x, int z) {
        Profile profile = profile(source, x, z);
        if (profile.modernOcean) return profile.warmOnly;
        return climate != null && climate.sampleFuzzy(x, z).biome == FFDModernBiomeResolver.ModernBiome.WARM_OCEAN;
    }

    public boolean needsKelpFilter() { return kelp && kelpFilter; }
    public boolean needsSeagrassFilter() { return grass && grassFilter; }

    public void coral(FFDFeature.View source, FFDFeature.Plan plan, Random random, int ordinal) {
        if (source.seed() != seed || ordinal < 0) throw new IllegalArgumentException("Invalid reef source");
        if (reefs != null) reefs.place(source, plan, random, ordinal, (x, z) -> warmOcean(source, x, z));
    }

    public int plants(FFDFeature.View source, FFDFeature.Plan plan, Random random, int firstOrdinal,
                      FFDFeature.PositionTest allowKelp, FFDFeature.PositionTest allowGrass) {
        if (source.seed() != seed || firstOrdinal < 0) throw new IllegalArgumentException("Invalid plant source");
        if (needsKelpFilter() && allowKelp == null || needsSeagrassFilter() && allowGrass == null) {
            throw new IllegalStateException("Missing frozen aquatic filter");
        }
        int cx = source.chunkX(), cz = source.chunkZ();
        int centerX = (cx << 4) + 8, centerZ = (cz << 4) + 8;
        Profile center = profile(source, centerX, centerZ);
        Columns columns = new Columns(source, plan, firstOrdinal, allowKelp, allowGrass);
        if (kelp && center.ocean && !center.frozen && !center.warmOnly) {
            int attempts = FFDWorldGenerator.kelpAttempts(cx, cz, center.warm ? warmRatio : coldRatio, scale);
            FFDWorldGenerator.kelp(random, cx, cz, center.warm, attempts, maxBody, columns);
        }
        if (grass && center.grass != null && !center.frozen) {
            FFDWorldGenerator.seagrass(random, cx, cz, center.grass, columns);
        }
        if (pickles && warmOcean(source, centerX, centerZ) && random.nextInt(pickleRarity) == 0) {
            FFDWorldGenerator.pickles(random, cx, cz, pickleAttempts, pickleOffset, columns);
        }
        return columns.ordinal;
    }

    interface Plants {
        BlockPos base(int x, int z);
        boolean kelpBiome(int x, int z, boolean warm);
        boolean grassBiome(int x, int z, SeagrassSettings settings);
        boolean canKelp(BlockPos pos);
        boolean canGrass(BlockPos pos, boolean tall);
        boolean allowGrass(BlockPos pos);
        boolean canPickle(BlockPos pos);
        int kelpHeight(BlockPos pos, int requested);
        void kelp(BlockPos pos, int body, Random random);
        void grass(BlockPos pos, boolean tall);
        void pickle(BlockPos pos, int amount);
    }

    private static final class Profile {
        final boolean ocean, warm, frozen, warmOnly, modernOcean, pickle;
        final SeagrassSettings grass;

        Profile(Biome biome) {
            ocean = BiomeDictionary.hasType(biome, BiomeDictionary.Type.OCEAN);
            warm = FFDWorldGenerator.isWarmOcean(biome);
            frozen = FFDWorldGenerator.isFrozenOcean(biome);
            modernOcean = biome instanceof BiomeModernOcean;
            warmOnly = FFDWorldGenerator.isWarmOceanOnly(biome);
            pickle = BlockSeaPickle.isSeaPickleBiome(biome);
            grass = FFDWorldGenerator.getSeagrassSettings(biome);
        }
    }

    private final class Columns implements Plants {
        private final FFDFeature.View source;
        private final FFDFeature.Plan plan;
        private final FFDFeature.PositionTest allowKelp, allowGrass;
        private final BitSet occupied = new BitSet(256);
        private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        private int ordinal;

        Columns(FFDFeature.View source, FFDFeature.Plan plan, int ordinal, FFDFeature.PositionTest kelp,
                FFDFeature.PositionTest grass) {
            this.source = source;
            this.plan = plan;
            this.ordinal = ordinal;
            allowKelp = kelp;
            allowGrass = grass;
        }

        @Override public BlockPos base(int x, int z) {
            if (occupied.get((z & 15) << 4 | (x & 15))) return null;
            int y = source.waterBaseY(x, z);
            if (y <= source.minY() || y >= source.maxYExclusive()
                    || !WorldGenCoralReefs.isSourceWater(source.get(x, y, z))) return null;
            return cursor.setPos(x, y, z);
        }

        @Override public boolean kelpBiome(int x, int z, boolean warm) {
            Profile profile = profile(source, x, z);
            return profile.ocean && !profile.frozen && profile.warm == warm;
        }

        @Override public boolean grassBiome(int x, int z, SeagrassSettings settings) {
            Profile profile = profile(source, x, z);
            return profile.grass != null && !profile.frozen && profile.grass.type == settings.type;
        }

        @Override public boolean canKelp(BlockPos pos) {
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            if (source.waterTopY(x, z) <= y) return false;
            BlockPos support = pos.down();
            return BlockKelpPlant.canSupportKelp(source.getBlockState(support), source, support)
                    && (allowKelp == null || allowKelp.test(x, y, z));
        }

        @Override public boolean canGrass(BlockPos pos, boolean tall) {
            if (tall) return source.waterTopY(pos.getX(), pos.getZ()) > pos.getY();
            BlockPos support = pos.down();
            return BlockSeagrass.hasSeagrassSupport(source.getBlockState(support), source, support);
        }

        @Override public boolean allowGrass(BlockPos pos) {
            return allowGrass == null || allowGrass.test(pos.getX(), pos.getY(), pos.getZ());
        }

        @Override public boolean canPickle(BlockPos pos) {
            if (!profile(source, pos.getX(), pos.getZ()).pickle) return false;
            BlockPos base = pos.down();
            IBlockState state = source.getBlockState(base);
            if (state.isSideSolid(source, base, EnumFacing.UP)
                    || state.getBlock().canPlaceTorchOnTop(state, source, base)) return true;
            AxisAlignedBB box = state.getCollisionBoundingBox(source, base);
            return box != null && box.maxY >= 1.0 && box.maxX > box.minX && box.maxZ > box.minZ;
        }

        @Override public int kelpHeight(BlockPos pos, int requested) {
            return Math.min(requested, source.waterTopY(pos.getX(), pos.getZ()) - pos.getY() - 1);
        }

        private FFDFeature.ObjectPlan object(BlockPos pos) {
            occupied.set((pos.getZ() & 15) << 4 | pos.getX() & 15);
            return plan.atomic(ordinal++);
        }

        private void write(FFDFeature.ObjectPlan object, BlockPos pos, int dy, IBlockState state) {
            int x = pos.getX(), y = pos.getY() + dy, z = pos.getZ();
            IBlockState expected = source.get(x, y, z);
            if (!WorldGenCoralReefs.isSourceWater(expected)) throw new IllegalStateException("Discontinuous source water");
            object.set(x, y, z, expected, state);
        }

        @Override public void kelp(BlockPos pos, int body, Random random) {
            FFDFeature.ObjectPlan object = object(pos);
            for (int dy = 0; dy < body; dy++) write(object, pos, dy, FFDBlocks.KELP_PLANT.getDefaultState());
            write(object, pos, body, BlockKelpHead.stateForAgeValue(random.nextInt(23)));
        }

        @Override public void grass(BlockPos pos, boolean tall) {
            FFDFeature.ObjectPlan object = object(pos);
            if (tall) {
                IBlockState lower = FFDBlocks.TALL_SEAGRASS.getDefaultState();
                write(object, pos, 0, lower.withProperty(BlockTallSeagrass.HALF, BlockDoublePlant.EnumBlockHalf.LOWER));
                write(object, pos, 1, lower.withProperty(BlockTallSeagrass.HALF, BlockDoublePlant.EnumBlockHalf.UPPER));
            } else write(object, pos, 0, FFDBlocks.SEAGRASS.getDefaultState());
        }

        @Override public void pickle(BlockPos pos, int amount) {
            write(object(pos), pos, 0, FFDBlocks.SEA_PICKLE.getDefaultState()
                    .withProperty(BlockSeaPickle.PICKLES, amount).withProperty(BlockSeaPickle.WATERLOGGED, true));
        }
    }
}
