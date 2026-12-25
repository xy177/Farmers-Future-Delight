package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.ints.Int2ByteOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.block.BlockSweetBerryBush;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;

import javax.annotation.Nullable;
import java.util.Random;
import java.util.function.IntBinaryOperator;

public final class FFDSurfacePlants {
    public enum Kind {
        FLOWERS, SPRING_PLANTS, SWEET_BERRIES, BAMBOO
    }

    @FunctionalInterface
    public interface ExternalPlacement {
        boolean canPlace(FFDFeature.View area, Block block, BlockPos pos);
    }

    @FunctionalInterface
    public interface NaturalTree {
        boolean generate(FFDFeature.Editor area, Random random, BlockPos origin);
    }

    public static final int FALLEN_TREE_REACH = 15;
    private static final int FLAGS = 2 | 16;
    private static final byte CONIFEROUS = 1, SNOWY = 2;
    private final long seed;
    private final Block cornflower, lily;
    private final WorldGenModernBamboo.Palette bamboo;
    private final ExternalPlacement external;
    private final int externalReadRadius;
    private final int bambooBiome;
    private final boolean berries;
    private final int berryRare, berryCommon, berryAttempts, berryHorizontal, berryVertical;
    private final Int2ByteOpenHashMap biomeTypes = new Int2ByteOpenHashMap();
    private final Int2FloatOpenHashMap naturalNestChances = new Int2FloatOpenHashMap();
    private final BeeNestTreeGeneration.Settings nests;
    private final ReferenceOpenHashSet<Block> springPlants = new ReferenceOpenHashSet<>();

    public static FFDSurfacePlants capture(long seed, boolean allowFlowers, boolean modernBamboo) {
        return capture(seed, allowFlowers, modernBamboo, null, 0);
    }

    public static FFDSurfacePlants capture(long seed, boolean allowFlowers, boolean modernBamboo,
                                           @Nullable ExternalPlacement external, int externalReadRadius) {
        synchronized (FFDConfig.class) {
            return new FFDSurfacePlants(seed, allowFlowers, modernBamboo, external, externalReadRadius);
        }
    }

    private FFDSurfacePlants(long seed, boolean allowFlowers, boolean modernBamboo,
                             ExternalPlacement external, int externalReadRadius) {
        if (externalReadRadius < 0) throw new IllegalArgumentException("Invalid placement read radius");
        this.seed = seed;
        this.external = external;
        this.externalReadRadius = externalReadRadius;
        cornflower = allowFlowers ? FFDItems.effectiveBlock(FFDBlocks.CORNFLOWER) : null;
        lily = allowFlowers ? FFDItems.effectiveBlock(FFDBlocks.LILY_OF_THE_VALLEY) : null;
        Block bambooBlock = modernBamboo && FFDItems.isBambooEnabled() ? FFDItems.effectiveBlock(FFDBlocks.BAMBOO) : null;
        bamboo = bambooBlock == null ? null : new WorldGenModernBamboo.Palette(bambooBlock);
        bambooBiome = Biome.getIdForBiome(FFDBiomes.BAMBOO_JUNGLE);
        FFDLushCaveBlockProvider.get();
        berries = FFDItems.isBlockRegistered(FFDBlocks.SWEET_BERRY_BUSH);
        berryRare = FFDConfig.sweetBerryRareRarity;
        berryCommon = FFDConfig.sweetBerryCommonRarity;
        berryAttempts = FFDConfig.sweetBerryPatchAttempts;
        berryHorizontal = FFDConfig.sweetBerryHorizontalOffset;
        berryVertical = FFDConfig.sweetBerryVerticalOffset;
        nests = BeeNestTreeGeneration.freezeSettings();
        for (Biome biome : Biome.REGISTRY) {
            int id = Biome.getIdForBiome(biome);
            biomeTypes.put(id, berryBiome(biome));
            if (nests.enabled) {
                float chance = BeeNestTreeGeneration.naturalChance(biome);
                if (chance > 0) naturalNestChances.put(id, chance);
            }
        }
        Block[] plants = {FFDBlocks.WILDFLOWERS, FFDBlocks.BUSH, FFDBlocks.LEAF_LITTER,
                FFDBlocks.SHORT_DRY_GRASS, FFDBlocks.TALL_DRY_GRASS, FFDBlocks.FIREFLY_BUSH, FFDBlocks.CACTUS_FLOWER};
        for (Block plant : plants) {
            if (FFDItems.isConfiguredContent(plant)) springPlants.add(plant);
        }
    }

    public boolean needsExternalPlacement(Kind kind) {
        if (kind == Kind.FLOWERS) {
            return cornflower != null && cornflower != FFDBlocks.CORNFLOWER
                    || lily != null && lily != FFDBlocks.LILY_OF_THE_VALLEY;
        }
        return kind == Kind.BAMBOO && bamboo != null && bamboo.block != FFDBlocks.BAMBOO;
    }

    public int readRadius(Kind kind) {
        int nativeRadius = kind == Kind.SPRING_PLANTS || kind == Kind.BAMBOO ? 1 : 0;
        return needsExternalPlacement(kind) ? Math.max(nativeRadius, externalReadRadius) : nativeRadius;
    }

    public int writeRadius(Kind kind) { return kind == Kind.BAMBOO ? 1 : 0; }

    public boolean enabled(Kind kind, int chunkX, int chunkZ, IntBinaryOperator surfaceBiomeId) {
        int x = chunkX << 4, z = chunkZ << 4;
        switch (kind) {
            case FLOWERS:
                return (cornflower != null || lily != null) && flowersAt(biome(surfaceBiomeId.applyAsInt(x + 8, z + 8)));
            case SPRING_PLANTS:
                return WorldGenSpringPlants.hasWrites(biome(surfaceBiomeId.applyAsInt(x + 8, z + 8)), springPlants::contains);
            case SWEET_BERRIES:
                if (!berries || berryAttempts == 0) return false;
                Random random = FFDFeature.worldGeneratorRandom(seed, chunkX, chunkZ);
                byte corner = biomeTypes.get(surfaceBiomeId.applyAsInt(x, z));
                if (!rollBerryPatch(random, corner)) return false;
                return biomeTypes.get(surfaceBiomeId.applyAsInt(x + random.nextInt(16), z + random.nextInt(16))) == corner;
            case BAMBOO:
                if (bamboo == null || WorldGenModernBamboo.attempts(chunkX, chunkZ) == 0) return false;
                for (int dz = 0; dz < 16; dz++) {
                    for (int dx = 0; dx < 16; dx++) {
                        if (surfaceBiomeId.applyAsInt(x + dx, z + dz) == bambooBiome) return true;
                    }
                }
                return false;
            default:
                throw new AssertionError(kind);
        }
    }

    private static Biome biome(int id) {
        Biome biome = Biome.getBiome(id);
        if (biome == null) throw new IllegalStateException("Unknown surface biome " + id);
        return biome;
    }

    private boolean flowersAt(Biome biome) {
        ResourceLocation id = biome.getRegistryName();
        if (id == null) return false;
        String path = id.getResourcePath();
        return WorldGenModernFlowers.isFlowerForest(biome) || cornflower != null && WorldGenModernFlowers.isPlains(biome, path)
                || lily != null && WorldGenModernFlowers.isModernForest(biome, path);
    }

    private void check(FFDFeature.View source) {
        if (source.seed() != seed) throw new IllegalArgumentException("Surface plants belong to a different world seed");
    }

    private static void berryPatch(SurfacePlantAccess area, Random random, int cx, int cz, int x, int z,
                                   int attempts, int horizontal, int vertical) {
        int y = area.height(x, z);
        IBlockState berry = FFDBlocks.SWEET_BERRY_BUSH.getDefaultState().withProperty(BlockSweetBerryBush.AGE, 3);
        for (int attempt = 0; attempt < attempts; attempt++) {
            int bx = x + WorldGenSpringPlants.spread(random, horizontal);
            int by = y + WorldGenSpringPlants.spread(random, vertical);
            int bz = z + WorldGenSpringPlants.spread(random, horizontal);
            if (bx >> 4 != cx || bz >> 4 != cz) continue;
            BlockPos pos = new BlockPos(bx, by, bz);
            if (area.air(pos) && area.state(pos.down()).getBlock() == Blocks.GRASS) area.set(pos, berry, FLAGS);
        }
    }

    public int plan(FFDFeature.View source, FFDFeature.Plan plan, int ordinal, Kind kind) {
        check(source);
        if (ordinal < 0) throw new IllegalArgumentException("Invalid feature ordinal");
        int cx = source.chunkX(), cz = source.chunkZ();
        if (!enabled(kind, cx, cz, source::surfaceBiomeId)) return ordinal;
        if (needsExternalPlacement(kind) && external == null) {
            throw new IllegalStateException("A private placement rule is required for the selected " + kind + " block");
        }
        FFDDirectPlacement pending = new FFDDirectPlacement(source, plan, ordinal);
        SurfacePlantAccess area = new SurfacePlantAccess(pending, external);
        switch (kind) {
            case FLOWERS:
                Random random = new Random(seed ^ ((long) cx * 341873128712L) ^ ((long) cz * 132897987541L));
                WorldGenModernFlowers.generate(random, cx, cz, area, source.surface((cx << 4) + 8, (cz << 4) + 8),
                        cornflower, lily);
                break;
            case SPRING_PLANTS:
                WorldGenSpringPlants.generate(area, seed, cx, cz, source.surface((cx << 4) + 8, (cz << 4) + 8),
                        springPlants::contains);
                break;
            case SWEET_BERRIES:
                berries(source, area, FFDFeature.worldGeneratorRandom(seed, cx, cz));
                break;
            case BAMBOO:
                WorldGenModernBamboo.generate(area, seed, cx, cz, bamboo, pending::set,
                    (base, height) -> WorldGenModernBamboo.placeColumn(area, base, bamboo, height, pending::set));
                break;
            default:
                throw new AssertionError(kind);
        }
        return pending.changed() ? ordinal + 1 : ordinal;
    }

    /**
     * Consume the native berry pass and publish it before the same stream enters the reef.
     */
    public int planBerries(FFDFeature.View source, FFDFeature.Plan plan, int ordinal, Random random) {
        check(source);
        if (!berries) return ordinal;
        FFDDirectPlacement pending = new FFDDirectPlacement(source, plan, ordinal);
        berries(source, new SurfacePlantAccess(pending, external), random);
        return pending.changed() ? ordinal + 1 : ordinal;
    }

    private boolean rollBerryPatch(Random random, byte corner) {
        return (corner & CONIFEROUS) != 0 && random.nextInt((corner & SNOWY) != 0 ? berryRare : berryCommon) == 0;
    }

    public static void generateSweetBerryPatch(World world, Random random, int cx, int cz, boolean snowy) {
        int x = cx * 16 + random.nextInt(16), z = cz * 16 + random.nextInt(16);
        byte required = (byte) (CONIFEROUS | (snowy ? SNOWY : 0));
        if (berryBiome(world.getBiome(new BlockPos(x, 0, z))) != required) return;
        berryPatch(new SurfacePlantAccess(world), random, cx, cz, x, z, FFDConfig.sweetBerryPatchAttempts,
                FFDConfig.sweetBerryHorizontalOffset, FFDConfig.sweetBerryVerticalOffset);
    }

    private static byte berryBiome(Biome biome) {
        return (byte) ((BiomeDictionary.hasType(biome, BiomeDictionary.Type.CONIFEROUS) ? CONIFEROUS : 0)
                | (BiomeDictionary.hasType(biome, BiomeDictionary.Type.SNOWY) ? SNOWY : 0));
    }

    private void berries(FFDFeature.View source, SurfacePlantAccess area, Random random) {
        int cx = source.chunkX(), cz = source.chunkZ();
        byte corner = biomeTypes.get(source.surfaceBiomeId(cx << 4, cz << 4));
        if (!rollBerryPatch(random, corner)) return;
        int x = cx * 16 + random.nextInt(16), z = cz * 16 + random.nextInt(16);
        if (biomeTypes.get(source.surfaceBiomeId(x, z)) != corner) return;
        berryPatch(area, random, cx, cz, x, z, berryAttempts, berryHorizontal, berryVertical);
    }

    public boolean replacesNaturalTree(FFDFeature.Editor area, BlockPos stump) {
        check(area);
        return WorldGenFallenTree.generate(new SurfacePlantAccess(area, external), seed, stump, area.getBiome(stump));
    }

    public boolean growNaturalTree(FFDFeature.Editor area, Random random, BlockPos stump, NaturalTree tree) {
        return growNaturalTree(area, random, stump, tree, true);
    }

    public boolean growNaturalTree(FFDFeature.Editor area, Random random, BlockPos stump, NaturalTree tree,
                                   boolean overworld) {
        if (overworld) {
            if (replacesNaturalTree(area, stump)) return true;
        } else check(area);
        float chance = naturalNestChances.get(area.surfaceBiomeId(stump.getX(), stump.getZ()));
        boolean generated = BeeNestTreeGeneration.generatePrivate(tree::generate, area, random, stump, chance, nests);
        if (overworld && generated) decorateNaturalTree(area, stump);
        return generated;
    }

    public static void recordNaturalTreePlacement(FFDFeature.Editor area, BlockPos pos, IBlockState state) {
        BeeNestTreeGeneration.recordPlacement(area, pos, state);
    }

    public boolean possibleFallenTree(BlockPos stump, int biomeId) {
        return WorldGenFallenTree.possible(seed, stump, biome(biomeId));
    }

    public boolean hasForestLitter(int biomeId) {
        ResourceLocation id = biome(biomeId).getRegistryName();
        return id != null && springPlants.contains(FFDBlocks.LEAF_LITTER)
                && WorldGenSpringPlants.isTreeLitterBiome(id.getResourcePath());
    }

    public void decorateNaturalTree(FFDFeature.Editor area, BlockPos stump) {
        check(area);
        if (!springPlants.contains(FFDBlocks.LEAF_LITTER)) return;
        WorldGenSpringPlants.decorateForestTree(new SurfacePlantAccess(area, external), seed, stump,
                area.getBiome(stump), springPlants::contains);
    }

    public boolean afterNaturalCactusPlacement(FFDFeature.Editor area, BlockPos pos, boolean placed, int height, int segment) {
        check(area);
        return WorldGenSpringPlants.cactusFlower(new SurfacePlantAccess(area, external), seed, pos, placed, height,
                segment, springPlants.contains(FFDBlocks.CACTUS_FLOWER));
    }
}
