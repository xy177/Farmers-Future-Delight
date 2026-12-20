package xy177.farmersfuturedelight.common.worldgen;

import java.util.Random;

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
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.ForgeHooks;
import xy177.farmersfuturedelight.common.block.BlockFlowerBed;
import xy177.farmersfuturedelight.common.block.BlockLeafLitter;
import xy177.farmersfuturedelight.common.block.BlockSegmentedPlant;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.world.noise.FFDSimplexNoise;

public final class WorldGenSpringPlants {
    private static final int FLAGS = 2 | 16;
    private static final FFDSimplexNoise BIOME_NOISE = new FFDSimplexNoise(new Random(2345L));

    private static boolean enabled(Block plant) {
        return xy177.farmersfuturedelight.common.registry.FFDItems.isConfiguredContent(plant);
    }

    private WorldGenSpringPlants() {
    }

    public static void generate(World world, int chunkX, int chunkZ, Biome biome) {
        ResourceLocation id = biome.getRegistryName();
        if (id == null || world.isRemote) {
            return;
        }
        String path = id.getResourcePath();
        Chunk chunk = world.getChunkFromChunkCoords(chunkX, chunkZ);
        Random random = new Random(world.getSeed() ^ 0x9D332E1ED353B5L
                ^ chunkX * 341873128712L ^ chunkZ * 132897987541L);

        if (isBirchForest(path) || "meadow".equals(path)) {
            generateWildflowers(world, chunk, random, biome, "meadow".equals(path));
        }
        if (isBushBiome(path) && random.nextInt(4) == 0) {
            patch(world, chunk, random, surface(world, chunk, random, false), 24, 5, 3, FFDBlocks.BUSH);
        }
        if (biome == Biomes.ROOFED_FOREST || biome == Biomes.MUTATED_ROOFED_FOREST || "dark_forest".equals(path)) {
            for (int index = 0; index < 2; index++) {
                patch(world, chunk, random, surface(world, chunk, random, true), 32, 7, 3, FFDBlocks.LEAF_LITTER);
            }
        }
        boolean desert = biome == Biomes.DESERT || biome == Biomes.DESERT_HILLS || "desert".equals(path)
                || "mutated_desert".equals(path);
        boolean badlands = path.startsWith("mesa") || path.startsWith("mutated_mesa") || path.endsWith("badlands");
        if (desert || badlands) {
            if (random.nextInt(desert ? 3 : 6) == 0) {
                patch(world, chunk, random, surface(world, chunk, random, false), 64, 7, 3, FFDBlocks.SHORT_DRY_GRASS);
            }
        }
        if (biome == Biomes.SWAMPLAND || biome == Biomes.MUTATED_SWAMPLAND || "swamp".equals(path)) {
            if (random.nextInt(8) == 0) {
                patch(world, chunk, random, surface(world, chunk, random, false), 20, 4, 3, FFDBlocks.FIREFLY_BUSH);
            }
            generateBanks(world, chunk, random, biome, 3);
        } else if (hasWaterBanks(path, desert)) {
            generateBanks(world, chunk, random, biome, 2);
        }
    }

    public static void generateWildflowers(World world, Chunk chunk, Random random, Biome biome, boolean meadow) {
        int tries = meadow ? BIOME_NOISE.sample(chunk.x * 16.0D / 200.0D, chunk.z * 16.0D / 200.0D)
                < -0.8D ? 5 : 10 : 3;
        for (int index = 0; index < tries; index++) {
            if (!meadow && random.nextInt(2) != 0) {
                continue;
            }
            BlockPos origin = surface(world, chunk, random, false);
            if (world.getBiome(origin) == biome) {
                patch(world, chunk, random, origin, meadow ? 8 : 64, 6, 2, FFDBlocks.WILDFLOWERS);
            }
        }
    }

    public static void generateBanks(World world, Chunk chunk, Random random, Biome biome, int count) {
        for (int index = 0; index < count; index++) {
            BlockPos origin = surface(world, chunk, random, false);
            if (world.getBiome(origin) != biome || !world.isAirBlock(origin)
                    || !FFDBlocks.FIREFLY_BUSH.canBlockStay(world, origin, FFDBlocks.FIREFLY_BUSH.getDefaultState())) {
                continue;
            }
            BlockPos ground = origin.down();
            for (EnumFacing facing : EnumFacing.Plane.HORIZONTAL) {
                BlockPos neighbor = ground.offset(facing);
                if (world.isBlockLoaded(neighbor)
                        && world.getBlockState(neighbor).getMaterial() == Material.WATER) {
                    patch(world, chunk, random, origin, 20, 4, 3, FFDBlocks.FIREFLY_BUSH);
                    break;
                }
            }
        }
    }

    public static void decorateForestTree(World world, BlockPos trunk, Biome biome) {
        ResourceLocation id = biome.getRegistryName();
        if (id == null || !isTreeLitterBiome(id.getResourcePath())) {
            return;
        }
        Chunk chunk = world.getChunkFromBlockCoords(trunk);
        Random random = new Random(world.getSeed() ^ trunk.toLong() ^ 0x4BE4078DL);
        scatterTreeLitter(world, chunk, random, trunk, 96, 4);
        scatterTreeLitter(world, chunk, random, trunk, 150, 2);
    }

    public static boolean isTreeLitterBiome(String path) {
        return "forest".equals(path) || "forest_hills".equals(path) || "roofed_forest".equals(path)
                || "mutated_roofed_forest".equals(path) || "dark_forest".equals(path)
                || "mesa_rock".equals(path) || "wooded_badlands".equals(path);
    }

    public static void scatterTreeLitter(World world, Chunk chunk, Random random, BlockPos trunk,
                                          int attempts, int radius) {
        for (int index = 0; index < attempts; index++) {
            BlockPos candidate = trunk.add(random.nextInt(2 * radius + 1) - radius,
                    random.nextInt(5) - 3, random.nextInt(2 * radius + 1) - radius);
            if (belongsTo(chunk, candidate) && world.isAirBlock(candidate)) {
                place(world, candidate, FFDBlocks.LEAF_LITTER, random);
            }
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
        if (placed && segment == height - 1) {
            BlockPos flower = pos.up();
            Random random = new Random(world.getSeed() ^ pos.toLong() ^ 0x6EAB832DL);
            if (world.isAirBlock(flower) && random.nextInt(4) == 0) {
                if (enabled(FFDBlocks.CACTUS_FLOWER)) world.setBlockState(flower, FFDBlocks.CACTUS_FLOWER.getDefaultState(), FLAGS);
            }
        }
        return placed;
    }

    public static BlockPos surface(World world, Chunk chunk, Random random, boolean includeLeaves) {
        int x = chunk.x * 16 + random.nextInt(16);
        int z = chunk.z * 16 + random.nextInt(16);
        BlockPos pos = new BlockPos(x, world.getHeight(x, z), z);
        if (!includeLeaves) {
            while (pos.getY() > 0) {
                IBlockState below = world.getBlockState(pos.down());
                Block block = below.getBlock();
                if (below.getMaterial().isLiquid() || below.getMaterial().blocksMovement()
                        && !block.isLeaves(below, world, pos.down())) {
                    break;
                }
                pos = pos.down();
            }
        }
        return pos;
    }

    public static void patch(World world, Chunk chunk, Random random, BlockPos origin,
                              int count, int horizontal, int vertical, Block plant) {
        for (int index = 0; index < count; index++) {
            BlockPos pos = origin.add(spread(random, horizontal), spread(random, vertical), spread(random, horizontal));
            if (belongsTo(chunk, pos) && world.isAirBlock(pos)) {
                Block selected = plant == FFDBlocks.SHORT_DRY_GRASS && random.nextBoolean() && enabled(FFDBlocks.TALL_DRY_GRASS)
                        ? FFDBlocks.TALL_DRY_GRASS : plant;
                place(world, pos, selected, random);
            }
        }
    }

    public static void place(World world, BlockPos pos, Block plant, Random random) {
        if (!enabled(plant)) return;
        IBlockState state = plant.getDefaultState();
        if (!plant.canPlaceBlockAt(world, pos)) {
            return;
        }
        if (plant instanceof BlockSegmentedPlant) {
            state = state.withProperty(BlockSegmentedPlant.FACING, EnumFacing.getHorizontal(random.nextInt(4)));
            if (plant == FFDBlocks.WILDFLOWERS) {
                state = state.withProperty(BlockFlowerBed.AMOUNT, 1 + random.nextInt(4));
            } else if (plant == FFDBlocks.LEAF_LITTER) {
                state = state.withProperty(BlockLeafLitter.AMOUNT, 1 + random.nextInt(4));
            }
        }
        world.setBlockState(pos, state, FLAGS);
    }

    public static int spread(Random random, int radius) {
        return random.nextInt(radius + 1) - random.nextInt(radius + 1);
    }

    public static boolean belongsTo(Chunk chunk, BlockPos pos) {
        return pos.getX() >> 4 == chunk.x && pos.getZ() >> 4 == chunk.z;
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
