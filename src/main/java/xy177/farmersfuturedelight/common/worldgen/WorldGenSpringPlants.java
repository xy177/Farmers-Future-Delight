package xy177.farmersfuturedelight.common.worldgen;

import java.util.Random;
import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.block.BlockCactus;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.ForgeHooks;
import xy177.farmersfuturedelight.common.block.BlockFlowerBed;
import xy177.farmersfuturedelight.common.block.BlockLeafLitter;
import xy177.farmersfuturedelight.common.block.BlockSegmentedPlant;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.world.noise.FFDSimplexNoise;

public final class WorldGenSpringPlants {
    private static final int FLAGS = 2 | 16;
    private static final EnumFacing[] HORIZONTAL = EnumFacing.Plane.HORIZONTAL.facings();
    private static final FFDSimplexNoise BIOME_NOISE = new FFDSimplexNoise(new Random(2345L));

    private static boolean enabled(Block plant) {
        return xy177.farmersfuturedelight.common.registry.FFDItems.isConfiguredContent(plant);
    }

    private WorldGenSpringPlants() {
    }

    public static void generate(World world, int chunkX, int chunkZ, Biome biome) {
        if (!world.isRemote) generate(new SurfacePlantAccess(world), world.getSeed(), chunkX, chunkZ, biome,
                WorldGenSpringPlants::enabled);
    }

    static void generate(SurfacePlantAccess area, long seed, int chunkX, int chunkZ, Biome biome,
                         Predicate<Block> enabled) {
        ResourceLocation id = biome.getRegistryName();
        if (id == null) return;
        String path = id.getResourcePath();
        Random random = new Random(seed ^ 0x9D332E1ED353B5L ^ chunkX * 341873128712L ^ chunkZ * 132897987541L);

        if (isBirchForest(path) || "meadow".equals(path)) {
            generateWildflowers(area, chunkX, chunkZ, random, biome, "meadow".equals(path), enabled);
        }
        if (isBushBiome(path) && random.nextInt(4) == 0) {
            patch(area, chunkX, chunkZ, random, surface(area, chunkX, chunkZ, random, false), 24, 5, 3,
                    FFDBlocks.BUSH, enabled);
        }
        if (litterBiome(biome, path)) {
            for (int index = 0; index < 2; index++) {
                patch(area, chunkX, chunkZ, random, surface(area, chunkX, chunkZ, random, true), 32, 7, 3,
                        FFDBlocks.LEAF_LITTER, enabled);
            }
        }
        boolean desert = desertBiome(biome, path);
        if (desert || badlands(path)) {
            if (random.nextInt(desert ? 3 : 6) == 0) {
                patch(area, chunkX, chunkZ, random, surface(area, chunkX, chunkZ, random, false), 64, 7, 3,
                        FFDBlocks.SHORT_DRY_GRASS, enabled);
            }
        }
        if (swamp(biome, path)) {
            if (random.nextInt(8) == 0) {
                patch(area, chunkX, chunkZ, random, surface(area, chunkX, chunkZ, random, false), 20, 4, 3,
                        FFDBlocks.FIREFLY_BUSH, enabled);
            }
            generateBanks(area, chunkX, chunkZ, random, biome, 3, enabled);
        } else if (hasWaterBanks(path, desert)) {
            generateBanks(area, chunkX, chunkZ, random, biome, 2, enabled);
        }
    }

    static boolean hasWrites(Biome biome, Predicate<Block> enabled) {
        ResourceLocation id = biome.getRegistryName();
        if (id == null) return false;
        String path = id.getResourcePath();
        boolean desert = desertBiome(biome, path);
        return (isBirchForest(path) || "meadow".equals(path)) && enabled.test(FFDBlocks.WILDFLOWERS)
                || isBushBiome(path) && enabled.test(FFDBlocks.BUSH)
                || litterBiome(biome, path) && enabled.test(FFDBlocks.LEAF_LITTER)
                || (desert || badlands(path)) && (enabled.test(FFDBlocks.SHORT_DRY_GRASS) || enabled.test(FFDBlocks.TALL_DRY_GRASS))
                || (swamp(biome, path) || hasWaterBanks(path, desert)) && enabled.test(FFDBlocks.FIREFLY_BUSH);
    }

    private static boolean litterBiome(Biome biome, String path) {
        return biome == Biomes.ROOFED_FOREST || biome == Biomes.MUTATED_ROOFED_FOREST || "dark_forest".equals(path);
    }

    private static boolean desertBiome(Biome biome, String path) {
        return biome == Biomes.DESERT || biome == Biomes.DESERT_HILLS || "desert".equals(path) || "mutated_desert".equals(path);
    }

    private static boolean badlands(String path) {
        return path.startsWith("mesa") || path.startsWith("mutated_mesa") || path.endsWith("badlands");
    }

    private static boolean swamp(Biome biome, String path) {
        return biome == Biomes.SWAMPLAND || biome == Biomes.MUTATED_SWAMPLAND || "swamp".equals(path);
    }

    private static void generateWildflowers(SurfacePlantAccess area, int chunkX, int chunkZ, Random random,
                                            Biome biome, boolean meadow, Predicate<Block> enabled) {
        int tries = meadow ? BIOME_NOISE.sample(chunkX * 16.0D / 200.0D, chunkZ * 16.0D / 200.0D)
                < -0.8D ? 5 : 10 : 3;
        for (int index = 0; index < tries; index++) {
            if (!meadow && random.nextInt(2) != 0) continue;
            BlockPos origin = surface(area, chunkX, chunkZ, random, false);
            if (area.biome(origin) == biome) {
                patch(area, chunkX, chunkZ, random, origin, meadow ? 8 : 64, 6, 2, FFDBlocks.WILDFLOWERS, enabled);
            }
        }
    }

    private static void generateBanks(SurfacePlantAccess area, int chunkX, int chunkZ, Random random,
                                      Biome biome, int count, Predicate<Block> enabled) {
        for (int index = 0; index < count; index++) {
            BlockPos origin = surface(area, chunkX, chunkZ, random, false);
            if (area.biome(origin) != biome || !area.air(origin) || !area.fireflySupport(origin)) continue;
            BlockPos ground = origin.down();
            for (EnumFacing facing : HORIZONTAL) {
                BlockPos neighbor = ground.offset(facing);
                if (area.loaded(neighbor) && area.state(neighbor).getMaterial() == Material.WATER) {
                    patch(area, chunkX, chunkZ, random, origin, 20, 4, 3, FFDBlocks.FIREFLY_BUSH, enabled);
                    break;
                }
            }
        }
    }

    public static void decorateForestTree(World world, BlockPos trunk, Biome biome) {
        decorateForestTree(new SurfacePlantAccess(world), world.getSeed(), trunk, biome, WorldGenSpringPlants::enabled);
    }

    static void decorateForestTree(SurfacePlantAccess area, long seed, BlockPos trunk, Biome biome, Predicate<Block> enabled) {
        ResourceLocation id = biome.getRegistryName();
        if (id == null || !isTreeLitterBiome(id.getResourcePath())) return;
        Random random = new Random(seed ^ trunk.toLong() ^ 0x4BE4078DL);
        scatterTreeLitter(area, trunk, random, 96, 4, enabled);
        scatterTreeLitter(area, trunk, random, 150, 2, enabled);
    }

    public static boolean isTreeLitterBiome(String path) {
        return "forest".equals(path) || "forest_hills".equals(path) || "roofed_forest".equals(path)
                || "mutated_roofed_forest".equals(path) || "dark_forest".equals(path)
                || "mesa_rock".equals(path) || "wooded_badlands".equals(path);
    }

    private static void scatterTreeLitter(SurfacePlantAccess area, BlockPos trunk, Random random,
                                         int attempts, int radius, Predicate<Block> enabled) {
        int chunkX = trunk.getX() >> 4, chunkZ = trunk.getZ() >> 4;
        BlockPos.MutableBlockPos cursor = area.world == null ? new BlockPos.MutableBlockPos() : null;
        for (int index = 0; index < attempts; index++) {
            int x = trunk.getX() + random.nextInt(2 * radius + 1) - radius;
            int y = trunk.getY() + random.nextInt(5) - 3;
            int z = trunk.getZ() + random.nextInt(2 * radius + 1) - radius;
            if (x >> 4 != chunkX || z >> 4 != chunkZ) continue;
            BlockPos candidate = cursor == null ? new BlockPos(x, y, z) : cursor.setPos(x, y, z);
            if (area.air(candidate)) place(area, candidate.toImmutable(), FFDBlocks.LEAF_LITTER, random, enabled);
        }
    }

    public static boolean allowCactusGrowth(World world, BlockPos above, BlockPos pos,
                                            IBlockState state, Random random) {
        return allowCactusGrowth(world.isAirBlock(above), world, above, pos, state, random);
    }

    public static boolean allowCactusGrowth(boolean air, World world, BlockPos above, BlockPos pos,
                                            IBlockState state, Random random) {
        if (!air) return false;
        int age = state.getValue(BlockCactus.AGE);
        boolean tall = world.getBlockState(pos.down()).getBlock() == Blocks.CACTUS
                && world.getBlockState(pos.down(2)).getBlock() == Blocks.CACTUS;
        if (!tall && age != 8) {
            return true;
        }
        if (!ForgeHooks.onCropsGrowPre(world, above, state, true)) {
            return false;
        }
        if (age == 8 && ((BlockCactus) Blocks.CACTUS).canBlockStay(world, above)
                && random.nextDouble() <= (tall ? 0.25D : 0.1D)) {
            if (enabled(FFDBlocks.CACTUS_FLOWER)) world.setBlockState(above, FFDBlocks.CACTUS_FLOWER.getDefaultState(), 3);
        }
        if (age < 15) {
            world.setBlockState(pos, state.withProperty(BlockCactus.AGE, age + 1), 4);
            ForgeHooks.onCropsGrowPost(world, pos, state, world.getBlockState(pos));
        }
        return false;
    }

    public static boolean placeNaturalCactus(World world, BlockPos pos, IBlockState state,
                                             int flags, int height, int segment) {
        return afterNaturalCactusPlacement(world.setBlockState(pos, state, flags), world, pos, height, segment);
    }

    public static boolean afterNaturalCactusPlacement(boolean placed, World world, BlockPos pos,
                                                      int height, int segment) {
        cactusFlower(new SurfacePlantAccess(world), world.getSeed(), pos, placed, height, segment,
                enabled(FFDBlocks.CACTUS_FLOWER));
        return placed;
    }

    static boolean cactusFlower(SurfacePlantAccess area, long seed, BlockPos pos, boolean placed,
                                 int height, int segment, boolean enabled) {
        if (!placed || segment != height - 1) return false;
        BlockPos flower = pos.up();
        Random random = new Random(seed ^ pos.toLong() ^ 0x6EAB832DL);
        if (!area.air(flower) || random.nextInt(4) != 0 || !enabled) return false;
        return area.set(flower, FFDBlocks.CACTUS_FLOWER.getDefaultState(), FLAGS);
    }

    private static BlockPos surface(SurfacePlantAccess area, int chunkX, int chunkZ, Random random, boolean includeLeaves) {
        int x = chunkX * 16 + random.nextInt(16);
        int z = chunkZ * 16 + random.nextInt(16);
        BlockPos pos = new BlockPos(x, area.height(x, z), z);
        if (!includeLeaves) {
            while (pos.getY() > 0) {
                BlockPos belowPos = pos.down();
                IBlockState below = area.state(belowPos);
                if (below.getMaterial().isLiquid() || below.getMaterial().blocksMovement()
                        && !below.getBlock().isLeaves(below, area.blocks, belowPos)) break;
                pos = belowPos;
            }
        }
        return pos;
    }

    private static void patch(SurfacePlantAccess area, int chunkX, int chunkZ, Random random, BlockPos origin,
                              int count, int horizontal, int vertical, Block plant, Predicate<Block> enabled) {
        BlockPos.MutableBlockPos cursor = area.world == null ? new BlockPos.MutableBlockPos() : null;
        for (int index = 0; index < count; index++) {
            int x = origin.getX() + spread(random, horizontal);
            int y = origin.getY() + spread(random, vertical);
            int z = origin.getZ() + spread(random, horizontal);
            if (x >> 4 != chunkX || z >> 4 != chunkZ) continue;
            BlockPos pos = cursor == null ? new BlockPos(x, y, z) : cursor.setPos(x, y, z);
            if (area.air(pos)) {
                Block selected = plant == FFDBlocks.SHORT_DRY_GRASS && random.nextBoolean() && enabled.test(FFDBlocks.TALL_DRY_GRASS)
                        ? FFDBlocks.TALL_DRY_GRASS : plant;
                place(area, pos.toImmutable(), selected, random, enabled);
            }
        }
    }

    private static void place(SurfacePlantAccess area, BlockPos pos, Block plant, Random random, Predicate<Block> enabled) {
        if (!enabled.test(plant)) return;
        IBlockState state = plant.getDefaultState();
        if (!area.canPlace(plant, pos)) return;
        if (plant instanceof BlockSegmentedPlant) {
            state = state.withProperty(BlockSegmentedPlant.FACING, EnumFacing.getHorizontal(random.nextInt(4)));
            if (plant == FFDBlocks.WILDFLOWERS) {
                state = state.withProperty(BlockFlowerBed.AMOUNT, 1 + random.nextInt(4));
            } else if (plant == FFDBlocks.LEAF_LITTER) {
                state = state.withProperty(BlockLeafLitter.AMOUNT, 1 + random.nextInt(4));
            }
        }
        area.set(pos, state, FLAGS);
    }

    public static int spread(Random random, int radius) {
        return random.nextInt(radius + 1) - random.nextInt(radius + 1);
    }

    public static boolean isBirchForest(String biome) {
        return biome.contains("birch_forest");
    }

    public static boolean isBushBiome(String biome) {
        return isBirchForest(biome) || "forest".equals(biome) || "forest_hills".equals(biome)
                || "plains".equals(biome) || biome.endsWith("river") || biome.startsWith("extreme_hills")
                || biome.startsWith("windswept_") && !"windswept_savanna".equals(biome);
    }

    public static boolean hasWaterBanks(String biome, boolean desert) {
        switch (biome) {
            case "meadow":
            case "grove":
            case "cherry_grove":
            case "snowy_slopes":
            case "jagged_peaks":
            case "frozen_peaks":
            case "stony_peaks":
            case "deep_dark":
            case "lush_caves":
            case "dripstone_caves":
                return false;
            default:
                return !desert;
        }
    }
}
