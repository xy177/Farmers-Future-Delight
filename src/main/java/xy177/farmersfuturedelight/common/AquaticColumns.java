package xy177.farmersfuturedelight.common;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.BiomeDictionary;
import xy177.farmersfuturedelight.common.FFDWorldGenerator.SeagrassSettings;
import xy177.farmersfuturedelight.common.block.BlockKelpHead;
import xy177.farmersfuturedelight.common.block.BlockSeaPickle;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.core.FFDHeightHooks;
import java.util.Random;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeDefinition;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeRegistry;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.core.FFDSectionChanges;

import java.util.Arrays;
import java.util.function.Function;

final class AquaticColumns implements AutoCloseable, Function<BlockPos, VerticalBiomeDefinition>, FFDAquaticFeatures.Plants {
    private final World world;
    private FFDSectionChanges changes;
    private BlockPos[] bases;
    private int[] water;
    private Biome[] biomes;
    private Int2ObjectOpenHashMap<VerticalBiomeDefinition> vertical;
    private long revision = Long.MIN_VALUE;

    AquaticColumns(World world) {
        this.world = world;
    }

    private static int column(int x, int z) {
        return (z & 15) << 4 | (x & 15);
    }

    private void refreshBiomes() {
        long current = FFDVerticalBiomeManager.revision(world);
        if (revision != current || current == Long.MIN_VALUE) {
            if (biomes != null) Arrays.fill(biomes, null);
            if (vertical != null) vertical.clear();
            revision = current;
        }
    }

    Biome surface(int x, int z) {
        refreshBiomes();
        if (biomes == null) biomes = new Biome[256];
        int i = column(x, z);
        Biome biome = biomes[i];
        if (biome == null) biomes[i] = biome = world.getBiome(new BlockPos(x, 0, z));
        return biome;
    }

    @Override
    public VerticalBiomeDefinition apply(BlockPos pos) {
        refreshBiomes();
        if (vertical == null) vertical = new Int2ObjectOpenHashMap<>();
        int key = pos.getY() << 8 | column(pos.getX(), pos.getZ());
        VerticalBiomeDefinition definition = vertical.get(key);
        if (definition == null && !vertical.containsKey(key)) {
            definition = VerticalBiomeRegistry.getBiome(world, pos);
            vertical.put(key, definition);
        }
        return definition;
    }

    @Override public BlockPos base(int x, int z) {
        if (bases == null) {
            Chunk chunk = world.getChunkProvider().getLoadedChunk(x >> 4, z >> 4);
            if (chunk == null || !chunk.isLoaded()) return FFDWorldGenerator.findWaterPlantBase(world, x, z);
            changes = new FFDSectionChanges(chunk);
            bases = new BlockPos[256];
        }
        int i = column(x, z);
        if (changes.valid(i)) return bases[i];
        changes.remember(i);
        if (water != null) water[i] = 0;
        return bases[i] = FFDWorldGenerator.findWaterPlantBase(world, x, z);
    }

    @Override public int kelpHeight(BlockPos pos, int requested) {
        int i = column(pos.getX(), pos.getZ());
        boolean known = changes != null && changes.valid(i) && bases[i] == pos;
        if (water == null) water = new int[256];
        int cells = known ? water[i] : 0;
        if (cells < 0) return Math.min(requested, Math.max(-1, ~cells - 2));
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(pos);
        while (cells < requested + 2) {
            cursor.setY(pos.getY() + cells);
            if (!FFDWorldGenerator.isSourceWater(world, cursor)) {
                if (known) water[i] = ~cells;
                return Math.max(-1, cells - 2);
            }
            cells++;
        }
        if (known) water[i] = cells;
        return requested;
    }

    @Override public boolean kelpBiome(int x, int z, boolean warm) {
        Biome candidate = surface(x, z);
        return BiomeDictionary.hasType(candidate, BiomeDictionary.Type.OCEAN)
                && !FFDWorldGenerator.isFrozenOcean(candidate) && FFDWorldGenerator.isWarmOcean(candidate) == warm;
    }

    @Override public boolean grassBiome(int x, int z, SeagrassSettings settings) {
        Biome candidate = surface(x, z);
        SeagrassSettings profile = FFDWorldGenerator.getSeagrassSettings(candidate);
        return profile != null && !FFDWorldGenerator.isFrozenOcean(candidate) && profile.type == settings.type;
    }

    @Override public boolean canKelp(BlockPos pos) {
        return pos.getY() > FFDHeightHooks.minY(world) && FFDWorldGenerator.isSourceWater(world, pos)
                && FFDWorldGenerator.isSourceWater(world, pos.up()) && FFDBlocks.KELP.canPlaceBlockAt(world, pos)
                && VerticalBiomeRegistry.allowsKelp(world, pos);
    }

    @Override public boolean canGrass(BlockPos pos, boolean tall) {
        return tall ? FFDBlocks.TALL_SEAGRASS.canPlaceBlockAt(world, pos)
                : FFDWorldGenerator.isSourceWater(world, pos) && FFDBlocks.SEAGRASS.canPlaceBlockAt(world, pos);
    }

    @Override public boolean allowGrass(BlockPos pos) {
        return VerticalBiomeRegistry.allowsSeagrass(world, pos, this);
    }

    @Override public boolean canPickle(BlockPos pos) {
        return FFDWorldGenerator.isSourceWater(world, pos) && BlockSeaPickle.isSeaPickleBiome(world.getBiome(pos))
                && FFDBlocks.SEA_PICKLE.canPlaceBlockAt(world, pos);
    }

    @Override public void kelp(BlockPos pos, int body, Random random) {
        for (int i = 0; i < body; i++) {
            world.setBlockState(pos.up(i), FFDBlocks.KELP_PLANT.getDefaultState(), FFDWorldGenerator.WORLDGEN_FLAGS);
        }
        world.setBlockState(pos.up(body), BlockKelpHead.stateForAgeValue(random.nextInt(23)), FFDWorldGenerator.WORLDGEN_FLAGS);
    }

    @Override public void grass(BlockPos pos, boolean tall) {
        if (tall) FFDBlocks.TALL_SEAGRASS.placeAt(world, pos, FFDWorldGenerator.WORLDGEN_FLAGS);
        else world.setBlockState(pos, FFDBlocks.SEAGRASS.getDefaultState(), FFDWorldGenerator.WORLDGEN_FLAGS);
    }

    @Override public void pickle(BlockPos pos, int amount) {
        FFDWorldGenerator.placeAquaticBlock(world, pos, FFDBlocks.SEA_PICKLE.getDefaultState()
                .withProperty(BlockSeaPickle.PICKLES, amount).withProperty(BlockSeaPickle.WATERLOGGED, true),
                FFDWorldGenerator.WORLDGEN_FLAGS);
    }

    @Override
    public void close() {
        if (changes != null) changes.close();
    }
}
