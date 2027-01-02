package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockOldLeaf;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.BlockSapling;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenTaiga2;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.TerrainGen;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.block.BlockLeafLitter;
import xy177.farmersfuturedelight.common.block.BlockShelfMushroom;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.world.biome.FFDChunkBiomes;

import java.util.Random;

public final class WorldGenPoplar {
    private static final int FLAGS = 2 | 16;
    private static final EnumFacing[] HORIZONTAL = EnumFacing.Plane.HORIZONTAL.facings();

    private WorldGenPoplar() {
    }

    public static void growSapling(World world, Random random, BlockPos pos) {
        generateTree(world, pos, random, leaves(random.nextInt(3)), false);
    }

    static boolean generateForStructure(IBlockAccess world, Random random, BlockPos pos, int color) {
        generateTree(world, pos, random, leaves(color), true);
        return world.getBlockState(pos).getBlock() == FFDBlocks.POPLAR_LOG;
    }

    public static void decorate(World world, int chunkX, int chunkZ) {
        if (!FFDConfig.isContentEnabled("dappled_forest")
                || !FFDChunkBiomes.containsNearby(world, chunkX, chunkZ, FFDBiomes.DAPPLED_FOREST)) {
            return;
        }
        BlockPos origin = new BlockPos(chunkX << 4, 0, chunkZ << 4);
        Random random = new Random(world.getSeed() ^ 0x4D4F50A91F4BL
                ^ chunkX * 341873128712L ^ chunkZ * 132897987541L);
        if (TerrainGen.decorate(world, random, origin, DecorateBiomeEvent.Decorate.EventType.TREE)) {
            trees(world, origin, random);
        }
        if (FFDConfig.isContentEnabled("red_shrub")
                && TerrainGen.decorate(world, random, origin, DecorateBiomeEvent.Decorate.EventType.FLOWERS)) {
            flowers(world, origin, random);
        }
    }

    static void trees(IBlockAccess area, BlockPos origin, Random random) {
        for (int i = 0; i < 6; i++) {
            FFDCanopyFeatures.attempt(area, () -> {
                BlockPos root = surface(area, origin, random);
                if (FFDFeatureAccess.biome(area, root) != FFDBiomes.DAPPLED_FOREST || !validSoil(area, root)) return;
                placeVariant(area, root, random, random.nextInt(677));
            });
        }
    }

    private static void placeVariant(IBlockAccess area, BlockPos root, Random random, int variant) {
        if (variant < 530) {
            generateTree(area, root, random, leaves(variant < 200 ? 0 : variant < 440 ? 1 : 2), true);
        } else if (variant < 557) {
            if (area instanceof World) new WorldGenTaiga2(false).generate((World) area, random, root);
            else generateSpruce((FFDFeature.Editor) area, random, root);
        } else {
            generateFallen(area, root, random);
        }
    }

    static void flowers(IBlockAccess area, BlockPos origin, Random random) {
        BlockPos center = surface(area, origin, random);
        for (int i = 0; i < 8; i++) {
            BlockPos shrub = center.add(random.nextInt(8) - random.nextInt(8),
                    random.nextInt(4) - random.nextInt(4), random.nextInt(8) - random.nextInt(8));
            if (FFDCanopyFeatures.loaded(area, shrub)
                    && FFDFeatureAccess.biome(area, shrub) == FFDBiomes.DAPPLED_FOREST
                    && area.isAirBlock(shrub) && FFDBlocks.RED_SHRUB.canPlaceForGeneration(area, shrub)) {
                FFDFeatureAccess.set(area, shrub, FFDBlocks.RED_SHRUB.getDefaultState(), FLAGS);
            }
        }
    }

    public static BlockPos surface(World world, BlockPos origin, Random random) {
        return surface((IBlockAccess) world, origin, random);
    }

    private static BlockPos surface(IBlockAccess area, BlockPos origin, Random random) {
        int x = origin.getX() + 8 + random.nextInt(16);
        int z = origin.getZ() + 8 + random.nextInt(16);
        BlockPos pos = new BlockPos(x, FFDCanopyFeatures.height(area, x, z), z);
        while (pos.getY() > FFDFeatureAccess.minY(area)) {
            BlockPos below = pos.down();
            IBlockState state = area.getBlockState(below);
            if (!state.getBlock().isLeaves(state, area, below) && !state.getMaterial().isReplaceable()) {
                break;
            }
            pos = below;
        }
        return pos;
    }

    public static IBlockState leaves(int index) {
        return (index == 0 ? FFDBlocks.RED_POPLAR_LEAVES
                : index == 1 ? FFDBlocks.ORANGE_POPLAR_LEAVES : FFDBlocks.YELLOW_POPLAR_LEAVES).getDefaultState();
    }

    public static void generateTree(World world, BlockPos root, Random random, IBlockState leaves, boolean natural) {
        generateTree((IBlockAccess) world, root, random, leaves, natural);
    }

    private static void generateTree(IBlockAccess area, BlockPos root, Random random, IBlockState leaves, boolean natural) {
        if (!FFDCanopyFeatures.contentEnabled(area, "poplar_log")) return;
        if (area instanceof World ? !FFDItems.isConfiguredContent(leaves.getBlock())
                : !FFDCanopyFeatures.contentEnabled(area, leaves.getBlock().getRegistryName().getResourcePath())) return;
        int height = 7 + random.nextInt(5);
        if (root.getY() + height + 2 >= FFDFeatureAccess.maxY(area) || !validSoil(area, root)) {
            return;
        }
        for (int y = 0; y < height; y++) {
            BlockPos pos = root.up(y);
            if (!canReplace(area, pos) && (y != 0 || area.getBlockState(pos).getBlock() != FFDBlocks.POPLAR_SAPLING)) {
                return;
            }
        }
        IBlockState log = FFDBlocks.POPLAR_LOG.getDefaultState();
        for (int y = 0; y < height; y++) {
            FFDFeatureAccess.set(area, root.up(y), log, FLAGS);
        }
        BlockPos crown = root.up(height - 4);
        EnumFacing[] branches = HORIZONTAL.clone();
        shuffle(branches, random);
        int branchCount = 1 + random.nextInt(4);
        for (int i = 0; i < branchCount; i++) {
            EnumFacing side = branches[i];
            place(area, crown.down().offset(side), log.withProperty(BlockRotatedPillar.AXIS, side.getAxis()));
        }
        int canopyHeight = 5 + random.nextInt(2);
        int roll = random.nextInt(12);
        int radius = roll < 5 ? 4 : roll < 10 ? 5 : roll == 10 ? 6 : 7;
        boolean diagonal = random.nextBoolean();
        for (int y = canopyHeight - 1; y >= -1; y--) {
            int rowRadius = y == -1 ? Math.min(2, radius - 2)
                    : y == canopyHeight - 1 ? radius - 2
                    : y >= canopyHeight - 3 || y == 0 ? radius - 1 : radius;
            foliageRow(area, crown.up(y), leaves, random, rowRadius, y >= canopyHeight - 2, diagonal);
        }
        BlockPos branchRow = crown.up(canopyHeight - 4);
        for (EnumFacing side : HORIZONTAL) {
            for (int length = 1; length <= radius - 4; length++) {
                BlockPos pos = branchRow.offset(side, length);
                if (FFDCanopyFeatures.loaded(area, pos)) {
                    IBlockState current = area.getBlockState(pos);
                    if (current.getBlock().isLeaves(current, area, pos)) {
                        FFDFeatureAccess.set(area, pos, log.withProperty(BlockRotatedPillar.AXIS, side.getAxis()), FLAGS);
                    }
                }
            }
        }
        if (natural) {
            placeLitter(area, root, random, 4, 96, 3);
            placeLitter(area, root, random, 1, 150, 4);
        }
        if (random.nextFloat() < 0.4F) {
            shuffle(branches, random);
            for (int i = 0; i < 2; i++) {
                for (int y = 1; y <= 3; y++) {
                    if (random.nextBoolean() && placeMushroom(area, root.up(y), branches[i], random)) break;
                }
            }
        }
    }

    private static void shuffle(EnumFacing[] branches, Random random) {
        for (int n = branches.length; n > 1; n--) {
            int other = random.nextInt(n);
            EnumFacing last = branches[n - 1];
            branches[n - 1] = branches[other];
            branches[other] = last;
        }
    }

    public static void foliageRow(World world, BlockPos center, IBlockState leaves, Random random,
                                   int radius, boolean partial, boolean diagonal) {
        foliageRow((IBlockAccess) world, center, leaves, random, radius, partial, diagonal);
    }

    private static void foliageRow(IBlockAccess area, BlockPos center, IBlockState leaves, Random random,
                                    int radius, boolean partial, boolean diagonal) {
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                int dx = Math.abs(x);
                int dz = Math.abs(z);
                if (partial && (dx == radius || dz == radius)) continue;
                boolean nearDiagonal = x != 0 && z != 0 && ((x > 0) == (z > 0)) == diagonal;
                int cut = radius + (nearDiagonal ? -1 : partial ? 1 : 0);
                if (dx + dz <= 2 * radius - cut - (random.nextFloat() <= 0.15F ? 1 : 0)) {
                    BlockPos pos = center.add(x, 0, z);
                    if (FFDCanopyFeatures.loaded(area, pos) && area.getBlockState(pos).getMaterial().isReplaceable()) {
                        FFDFeatureAccess.set(area, pos, leaves, FLAGS);
                    }
                }
            }
        }
    }

    public static void placeLitter(World world, BlockPos root, Random random, int radius, int attempts, int maxAmount) {
        placeLitter((IBlockAccess) world, root, random, radius, attempts, maxAmount);
    }

    private static void placeLitter(IBlockAccess area, BlockPos root, Random random, int radius, int attempts, int maxAmount) {
        for (int i = 0; i < attempts; i++) {
            BlockPos pos = root.add(random.nextInt(2 * radius + 1) - radius, random.nextInt(5) - 2,
                    random.nextInt(2 * radius + 1) - radius);
            if (FFDCanopyFeatures.loaded(area, pos) && area.isAirBlock(pos)
                    && FFDCanopyFeatures.contentEnabled(area, "leaf_litter")
                    && canPlaceLitter(area, pos)) {
                IBlockState litter = FFDBlocks.LEAF_LITTER.getDefaultState()
                        .withProperty(BlockHorizontal.FACING, EnumFacing.getHorizontal(random.nextInt(4)))
                        .withProperty(BlockLeafLitter.AMOUNT, 1 + random.nextInt(maxAmount));
                FFDFeatureAccess.set(area, pos, litter, FLAGS);
            }
        }
    }

    public static void generateFallen(World world, BlockPos root, Random random) {
        generateFallen((IBlockAccess) world, root, random);
    }

    private static void generateFallen(IBlockAccess area, BlockPos root, Random random) {
        if (!FFDCanopyFeatures.contentEnabled(area, "poplar_log")) return;
        IBlockState log = FFDBlocks.POPLAR_LOG.getDefaultState();
        if (!place(area, root, log)) return;
        EnumFacing along = EnumFacing.getHorizontal(random.nextInt(4));
        int length = 2 + random.nextInt(4);
        BlockPos start = root.offset(along, 2 + random.nextInt(2)).up();
        int drops = 0;
        while (drops < 5 && (!canReplace(area, start) || !isSolidBelow(area, start))) {
            start = start.down();
            drops++;
        }
        if (!isSolidBelow(area, start)) return;
        int gap = 0;
        for (int i = 0; i < length; i++) {
            BlockPos pos = start.offset(along, i);
            if (!canReplace(area, pos)) return;
            gap = isSolidBelow(area, pos) ? 0 : gap + 1;
            if (gap > 2) return;
        }
        IBlockState sideways = log.withProperty(BlockRotatedPillar.AXIS, along.getAxis());
        boolean shelf = random.nextFloat() < 0.8F;
        EnumFacing right = along.rotateY();
        EnumFacing left = along.rotateYCCW();
        for (int i = 0; i < length; i++) {
            BlockPos pos = start.offset(along, i);
            FFDFeatureAccess.set(area, pos, sideways, FLAGS);
            if (random.nextFloat() < 0.1F && area.isAirBlock(pos.up())) {
                FFDFeatureAccess.set(area, pos.up(), Blocks.BROWN_MUSHROOM.getDefaultState(), FLAGS);
            }
            if (shelf) {
                if (random.nextFloat() < 0.25F) placeMushroom(area, pos, right, random);
                if (random.nextFloat() < 0.25F) placeMushroom(area, pos, left, random);
            }
        }
    }

    public static boolean placeMushroom(World world, BlockPos anchor, EnumFacing face, Random random) {
        return placeMushroom((IBlockAccess) world, anchor, face, random);
    }

    private static boolean placeMushroom(IBlockAccess area, BlockPos anchor, EnumFacing face, Random random) {
        if (!FFDCanopyFeatures.contentEnabled(area, "shelf_mushroom")) return false;
        BlockPos pos = anchor.offset(face);
        return FFDCanopyFeatures.loaded(area, pos) && area.isAirBlock(pos)
                && FFDBlocks.SHELF_MUSHROOM.hasSupport(area, pos, face)
                && FFDFeatureAccess.set(area, pos, FFDBlocks.SHELF_MUSHROOM.getDefaultState()
                        .withProperty(BlockHorizontal.FACING, face).withProperty(BlockShelfMushroom.AGE, random.nextInt(2)), FLAGS);
    }

    public static boolean place(World world, BlockPos pos, IBlockState state) {
        return place((IBlockAccess) world, pos, state);
    }

    private static boolean place(IBlockAccess area, BlockPos pos, IBlockState state) {
        return canReplace(area, pos) && FFDFeatureAccess.set(area, pos, state, FLAGS);
    }

    public static boolean canReplace(World world, BlockPos pos) {
        return canReplace((IBlockAccess) world, pos);
    }

    private static boolean canReplace(IBlockAccess area, BlockPos pos) {
        if (!FFDCanopyFeatures.loaded(area, pos)) return false;
        IBlockState state = area.getBlockState(pos);
        Block block = state.getBlock();
        return area.isAirBlock(pos) || block.isLeaves(state, area, pos) || block == Blocks.VINE
                || block == FFDBlocks.LEAF_LITTER || block instanceof BlockBush && state.getMaterial().isReplaceable();
    }

    public static boolean validSoil(World world, BlockPos pos) {
        return validSoil((IBlockAccess) world, pos);
    }

    private static boolean validSoil(IBlockAccess area, BlockPos pos) {
        if (!FFDCanopyFeatures.loaded(area, pos)) return false;
        if (area instanceof World) {
            return FFDBlocks.POPLAR_SAPLING.canBlockStay((World) area, pos, FFDBlocks.POPLAR_SAPLING.getDefaultState());
        }
        BlockPos below = pos.down();
        IBlockState soil = area.getBlockState(below);
        return isVanillaBushSoil(soil) || isLushSoil(soil)
                || soil.getBlock().canSustainPlant(soil, area, below, EnumFacing.UP, FFDBlocks.POPLAR_SAPLING);
    }

    public static boolean isSolidBelow(World world, BlockPos pos) {
        return isSolidBelow((IBlockAccess) world, pos);
    }

    private static boolean isSolidBelow(IBlockAccess area, BlockPos pos) {
        BlockPos below = pos.down();
        return FFDCanopyFeatures.loaded(area, below) && area.getBlockState(below).isSideSolid(area, below, EnumFacing.UP);
    }

    private static boolean canPlaceLitter(IBlockAccess area, BlockPos pos) {
        if (area instanceof World) return FFDBlocks.LEAF_LITTER.canPlaceBlockAt((World) area, pos);
        BlockPos below = pos.down();
        return area.getBlockState(below).isSideSolid(area, below, EnumFacing.UP);
    }

    private static boolean isVanillaBushSoil(IBlockState soil) {
        Block block = soil.getBlock();
        return block == Blocks.GRASS || block == Blocks.DIRT || block == Blocks.FARMLAND;
    }

    private static boolean isLushSoil(IBlockState soil) {
        FFDLushCaveBlockProvider blocks = FFDLushCaveBlockProvider.get();
        return blocks.isMossBlock(soil) || blocks.isRootedDirt(soil);
    }

    private static boolean generateSpruce(FFDFeature.Editor area, Random random, BlockPos root) {
        int height = random.nextInt(4) + 6;
        int bare = 1 + random.nextInt(2);
        int maxRadius = 2 + random.nextInt(2);
        int y = root.getY();
        int ceiling = area.maxYExclusive();
        if (y < 1 || y + height + 1 > ceiling) return false;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int layer = 0; layer <= height + 1; layer++) {
            if (y + layer >= ceiling) return false;
            int radius = layer < bare ? 0 : maxRadius;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    cursor.setPos(root.getX() + dx, y + layer, root.getZ() + dz);
                    IBlockState state = area.getBlockState(cursor);
                    if (!isAirOrLeaves(state, area, cursor)) return false;
                }
            }
        }
        BlockPos ground = root.down();
        IBlockState soil = area.getBlockState(ground);
        Block soilBlock = soil.getBlock();
        if (!soilBlock.canSustainPlant(soil, area, ground, EnumFacing.UP, (BlockSapling) Blocks.SAPLING)
                || y >= ceiling - height - 1) return false;
        if (soilBlock == Blocks.GRASS || soilBlock == Blocks.FARMLAND) {
            FFDFeatureAccess.set(area, ground, Blocks.DIRT.getDefaultState(), 2);
        } else if (soilBlock != Blocks.DIRT && !area.planPlantGrowth(area, ground, root)) {
            NBTTagCompound data = new NBTTagCompound();
            data.setInteger("SourceY", y);
            area.effect(FFDCanopyFeatures.PLANT_GROW, ground, data);
        }

        IBlockState leaves = Blocks.LEAVES.getDefaultState().withProperty(BlockOldLeaf.VARIANT, BlockPlanks.EnumType.SPRUCE)
                .withProperty(BlockLeaves.CHECK_DECAY, false);
        int radius = random.nextInt(2);
        int radiusLimit = 1;
        int resetRadius = 0;
        for (int layer = 0; layer <= height - bare; layer++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (radius > 0 && Math.abs(dx) == radius && Math.abs(dz) == radius) continue;
                    cursor.setPos(root.getX() + dx, y + height - layer, root.getZ() + dz);
                    IBlockState state = area.getBlockState(cursor);
                    if (state.getBlock().canBeReplacedByLeaves(state, area, cursor)) {
                        FFDFeatureAccess.set(area, cursor, leaves, 2);
                    }
                }
            }
            if (radius >= radiusLimit) {
                radius = resetRadius;
                resetRadius = 1;
                radiusLimit = Math.min(radiusLimit + 1, maxRadius);
            } else {
                radius++;
            }
        }
        IBlockState trunk = Blocks.LOG.getDefaultState().withProperty(BlockOldLog.VARIANT, BlockPlanks.EnumType.SPRUCE);
        for (int layer = 0, trunkLength = height - random.nextInt(3); layer < trunkLength; layer++) {
            BlockPos pos = root.up(layer);
            if (isAirOrLeaves(area.getBlockState(pos), area, pos)) FFDFeatureAccess.set(area, pos, trunk, 2);
        }
        return true;
    }

    private static boolean isAirOrLeaves(IBlockState state, IBlockAccess area, BlockPos pos) {
        Block block = state.getBlock();
        return block.isAir(state, area, pos) || block.isLeaves(state, area, pos);
    }
}
