package xy177.farmersfuturedelight.common.worldgen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.TerrainGen;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.block.BlockCreakingHeart;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.world.biome.FFDChunkBiomes;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class WorldGenPaleOak {
    private static final int WORLDGEN_FLAGS = 2 | 16;

    private WorldGenPaleOak() {
    }

    public static void decorate(World world, int chunkX, int chunkZ) {
        if (!FFDConfig.isCategoryEnabled("garden_awakens.generation")
                || !FFDChunkBiomes.containsNearby(world, chunkX, chunkZ, FFDBiomes.PALE_GARDEN)) {
            return;
        }
        BlockPos chunkOrigin = new BlockPos(chunkX << 4, 0, chunkZ << 4);
        long chunkSeed = world.getSeed() ^ chunkX * 341873128712L ^ chunkZ * 132897987541L;
        Random random = new Random(chunkSeed ^ 0x7300A1C5D14FL);
        if (TerrainGen.decorate(world, random, chunkOrigin, DecorateBiomeEvent.Decorate.EventType.TREE)) {
            for (int i = 0; i < 16; i++) {
                BlockPos pos = surface(world, chunkOrigin, random);
                if (world.getBiome(pos) == FFDBiomes.PALE_GARDEN) {
                    generate(world, pos, random, false);
                }
            }
        }
        if (TerrainGen.decorate(world, random, chunkOrigin, DecorateBiomeEvent.Decorate.EventType.FLOWERS)) {
            Random mossRandom = new Random(chunkSeed ^ 0xF8A781CA68E5L);
            BlockPos patch = surface(world, chunkOrigin, mossRandom);
            if (FFDConfig.isContentEnabled("pale_moss_block") && world.getBiome(patch) == FFDBiomes.PALE_GARDEN) {
                FFDBlocks.PALE_MOSS_BLOCK.spread(world, mossRandom, patch, 2, 4, 0.3F, WORLDGEN_FLAGS);
            }
            if (random.nextInt(8) == 0) {
                BlockPos center = surface(world, chunkOrigin, random);
                for (int i = 0; i < 96; i++) {
                    placeEyeblossom(world, center.add(random.nextInt(8) - random.nextInt(8),
                            random.nextInt(4) - random.nextInt(4), random.nextInt(8) - random.nextInt(8)));
                }
            }
            if (random.nextInt(32) == 0) {
                placeEyeblossom(world, surface(world, chunkOrigin, random));
            }
        }
    }

    public static void placeEyeblossom(World world, BlockPos pos) {
        if (FFDConfig.isContentEnabled("eyeblossom") && world.isBlockLoaded(pos) && world.getBiome(pos) == FFDBiomes.PALE_GARDEN && world.isAirBlock(pos)
                && FFDBlocks.CLOSED_EYEBLOSSOM.canPlaceBlockAt(world, pos)
                && world.setBlockState(pos, FFDBlocks.CLOSED_EYEBLOSSOM.getDefaultState(), WORLDGEN_FLAGS)) {
            world.scheduleUpdate(pos, FFDBlocks.CLOSED_EYEBLOSSOM, 1);
        }
    }

    public static BlockPos surface(World world, BlockPos origin, Random random) {
        int x = origin.getX() + 8 + random.nextInt(16);
        int z = origin.getZ() + 8 + random.nextInt(16);
        BlockPos pos = new BlockPos(x, world.getHeight(x, z), z);
        while (pos.getY() > 0 && isAboveSurface(world, pos.down())) {
            pos = pos.down();
        }
        return pos;
    }

    public static boolean isAboveSurface(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        return !state.getMaterial().blocksMovement() && !state.getMaterial().isLiquid()
                || state.getBlock().isLeaves(state, world, pos);
    }

    public static boolean growSaplings(World world, Random random, BlockPos sapling) {
        for (int dx = 0; dx >= -1; dx--) {
            for (int dz = 0; dz >= -1; dz--) {
                BlockPos root = sapling.add(dx, 0, dz);
                if (world.getBlockState(root).getBlock() == FFDBlocks.PALE_OAK_SAPLING
                        && world.getBlockState(root.east()).getBlock() == FFDBlocks.PALE_OAK_SAPLING
                        && world.getBlockState(root.south()).getBlock() == FFDBlocks.PALE_OAK_SAPLING
                        && world.getBlockState(root.south().east()).getBlock() == FFDBlocks.PALE_OAK_SAPLING) {
                    return generate(world, root, random, true);
                }
            }
        }
        return false;
    }

    static boolean generate(World world, BlockPos root, Random random, boolean saplings) {
        if (!FFDConfig.isContentEnabled("pale_oak_log") || !FFDConfig.isContentEnabled("pale_oak_leaves")) return false;
        int height = 6 + random.nextInt(3) + random.nextInt(2);
        if (root.getY() < 1 || root.getY() + height + 2 >= FFDHeightHooks.maxYExclusive(world)) {
            return false;
        }
        BlockPos ground = root.down();
        if (!world.isAreaLoaded(ground, ground.south().east())) {
            return false;
        }
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                BlockPos base = ground.add(dx, 0, dz);
                IBlockState soil = world.getBlockState(base);
                if ((saplings || dx == 0 && dz == 0)
                        && !soil.getBlock().canSustainPlant(soil, world, base, EnumFacing.UP, FFDBlocks.PALE_OAK_SAPLING)) {
                    return false;
                }
            }
        }
        for (int y = 0; y <= height + 1; y++) {
            int radius = y < height - 1 ? y == 0 ? 0 : 1 : 2;
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (!canReplace(world, root.add(x, y, z), saplings)) {
                        return false;
                    }
                }
            }
        }

        Map<BlockPos, IBlockState> tree = new LinkedHashMap<>();
        List<BlockPos> limbs = new ArrayList<>();
        IBlockState log = FFDBlocks.PALE_OAK_LOG.getDefaultState();
        EnumFacing bend = EnumFacing.getHorizontal(random.nextInt(4));
        int bendStart = height - random.nextInt(4);
        int bendLength = 2 - random.nextInt(3);
        BlockPos trunk = root;
        for (int y = 0; y < height; y++) {
            if (y >= bendStart && bendLength > 0) {
                trunk = trunk.offset(bend);
                bendLength--;
            }
            for (int x = 0; x <= 1; x++) {
                for (int z = 0; z <= 1; z++) {
                    BlockPos pos = trunk.add(x, y, z);
                    if (canReplace(world, pos, saplings)) {
                        tree.put(pos, log);
                    } else if (saplings) {
                        return false;
                    }
                }
            }
        }
        BlockPos crown = trunk.up(height - 1);
        for (int x = -1; x <= 2; x++) {
            for (int z = -1; z <= 2; z++) {
                if ((x < 0 || x > 1 || z < 0 || z > 1) && random.nextInt(3) == 0) {
                    int length = 2 + random.nextInt(3);
                    BlockPos limb = root.add(x, height - 1, z);
                    for (int down = 1; down <= length; down++) {
                        BlockPos segment = limb.down(down);
                        if (canReplace(world, segment, false)) {
                            tree.put(segment, log);
                        }
                    }
                    limbs.add(limb);
                }
            }
        }
        foliage(world, tree, crown, -1, 2, true);
        foliage(world, tree, crown, 0, 3, true);
        foliage(world, tree, crown, 1, 2, true);
        if (random.nextBoolean()) {
            foliage(world, tree, crown, 2, 0, true);
        }
        for (BlockPos limb : limbs) {
            foliage(world, tree, limb, -1, 2, false);
            foliage(world, tree, limb, 0, 1, false);
        }
        int flags = saplings ? 3 : WORLDGEN_FLAGS;
        if (!saplings) {
            for (int dx = 0; dx <= 1; dx++) {
                for (int dz = 0; dz <= 1; dz++) {
                    BlockPos base = ground.add(dx, 0, dz);
                    IBlockState soil = world.getBlockState(base);
                    if (!soil.getBlock().canSustainPlant(soil, world, base, EnumFacing.UP, FFDBlocks.PALE_OAK_SAPLING)
                            && !soil.getBlock().hasTileEntity(soil)) {
                        world.setBlockState(base, Blocks.DIRT.getDefaultState(), flags);
                    }
                }
            }
        }
        for (Map.Entry<BlockPos, IBlockState> entry : tree.entrySet()) {
            world.setBlockState(entry.getKey(), entry.getValue(), flags);
        }
        if (!saplings) {
            decorateTree(world, root, random, tree);
            if (random.nextFloat() < 0.1F) {
                placeHeart(world, random, tree);
            }
        }
        return true;
    }

    public static void decorateTree(World world, BlockPos root, Random random, Map<BlockPos, IBlockState> tree) {
        BlockPos mossOrigin = root.add(random.nextInt(2), 0, random.nextInt(2));
        if (random.nextFloat() < 0.8F) {
            FFDBlocks.PALE_MOSS_BLOCK.spread(world, random, mossOrigin, 2, 4, 0.3F, WORLDGEN_FLAGS);
        }
        for (Map.Entry<BlockPos, IBlockState> entry : tree.entrySet()) {
            Block block = entry.getValue().getBlock();
            float chance = block == FFDBlocks.PALE_OAK_LOG ? 0.4F : 0.15F;
            BlockPos pos = entry.getKey().down();
            if (random.nextFloat() >= chance || !world.isAirBlock(pos)) {
                continue;
            }
            while (pos.getY() >= FFDHeightHooks.minY(world) && world.isAirBlock(pos)) {
                if (FFDConfig.isContentEnabled("pale_hanging_moss")) {
                    world.setBlockState(pos, FFDBlocks.PALE_HANGING_MOSS.getDefaultState(), WORLDGEN_FLAGS);
                }
                if (random.nextFloat() < 0.5F) {
                    break;
                }
                pos = pos.down();
            }
        }
    }

    public static void placeHeart(World world, Random random, Map<BlockPos, IBlockState> tree) {
        List<BlockPos> candidates = new ArrayList<>();
        for (Map.Entry<BlockPos, IBlockState> entry : tree.entrySet()) {
            if (BlockCreakingHeart.isPaleLog(entry.getValue())) {
                candidates.add(entry.getKey());
            }
        }
        Collections.shuffle(candidates, random);
        for (BlockPos pos : candidates) {
            boolean enclosed = true;
            for (EnumFacing side : EnumFacing.values()) {
                if (!BlockCreakingHeart.isPaleLog(world.getBlockState(pos.offset(side)))) {
                    enclosed = false;
                    break;
                }
            }
            if (enclosed) {
                if (!FFDConfig.isContentEnabled("creaking_heart")) return;
                world.setBlockState(pos, FFDBlocks.CREAKING_HEART.getDefaultState()
                        .withProperty(BlockCreakingHeart.PHASE, BlockCreakingHeart.Phase.DORMANT), WORLDGEN_FLAGS);
                return;
            }
        }
    }

    public static void foliage(World world, Map<BlockPos, IBlockState> tree, BlockPos origin,
                                int layer, int radius, boolean doubleTrunk) {
        int end = radius + (doubleTrunk ? 1 : 0);
        for (int x = -radius; x <= end; x++) {
            for (int z = -radius; z <= end; z++) {
                int distanceX = doubleTrunk ? Math.min(Math.abs(x), Math.abs(x - 1)) : Math.abs(x);
                int distanceZ = doubleTrunk ? Math.min(Math.abs(z), Math.abs(z - 1)) : Math.abs(z);
                if (layer == 0 && doubleTrunk && distanceX == radius && distanceZ == radius
                        || layer == -1 && !doubleTrunk && distanceX == radius && distanceZ == radius
                        || layer == 1 && distanceX + distanceZ > radius * 2 - 2) {
                    continue;
                }
                BlockPos pos = origin.add(x, layer, z);
                if (canReplace(world, pos, false)) {
                    tree.putIfAbsent(pos, FFDBlocks.PALE_OAK_LEAVES.getDefaultState());
                }
            }
        }
    }

    public static boolean canReplace(World world, BlockPos pos, boolean saplings) {
        if (!world.isBlockLoaded(pos)) {
            return false;
        }
        IBlockState current = world.getBlockState(pos);
        Block block = current.getBlock();
        return world.isAirBlock(pos) || block.isLeaves(current, world, pos)
                || block == Blocks.VINE || block == FFDBlocks.PALE_MOSS_CARPET
                || current.getMaterial() == Material.PLANTS
                && (saplings || block != FFDBlocks.PALE_OAK_SAPLING);
    }
}
