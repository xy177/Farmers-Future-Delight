package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockOldLeaf;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockVine;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

import java.util.Random;

final class MountainTrees {
    private static final IBlockState OAK_LEAVES = leaves(BlockPlanks.EnumType.OAK);
    private static final IBlockState BIRCH_LEAVES = leaves(BlockPlanks.EnumType.BIRCH);
    private static final IBlockState SPRUCE_LEAVES = leaves(BlockPlanks.EnumType.SPRUCE);
    private static final IBlockState BIRCH_LOG = log(BlockPlanks.EnumType.BIRCH);
    private static final IBlockState SPRUCE_LOG = log(BlockPlanks.EnumType.SPRUCE);
    private static final IBlockState JUNGLE_LOG = Blocks.LOG.getStateFromMeta(3);
    private static final IBlockState JUNGLE_LEAVES = Blocks.LEAVES.getStateFromMeta(3);

    private MountainTrees() {}

    private static IBlockState leaves(BlockPlanks.EnumType type) {
        return Blocks.LEAVES.getDefaultState().withProperty(BlockOldLeaf.VARIANT, type)
                .withProperty(BlockLeaves.CHECK_DECAY, false);
    }

    private static IBlockState log(BlockPlanks.EnumType type) {
        return Blocks.LOG.getDefaultState().withProperty(BlockOldLog.VARIANT, type);
    }

    static boolean birch(FFDFeature.Editor area, Random random, BlockPos origin) {
        return broadleaf(area, random, origin, 5 + random.nextInt(3) + random.nextInt(7), false);
    }

    static boolean shortBirch(FFDFeature.Editor area, Random random, BlockPos origin) {
        return broadleaf(area, random, origin, 5 + random.nextInt(3), false);
    }

    static boolean jungle(FFDFeature.Editor area, Random random, BlockPos origin) {
        return broadleaf(area, random, origin, 4 + random.nextInt(7) + random.nextInt(3), true);
    }

    private static boolean broadleaf(FFDFeature.Editor area, Random random, BlockPos origin, int height, boolean jungle) {
        int baseY = origin.getY();
        if (baseY < 1 || !jungle && baseY + height + 1 > 256 || baseY >= area.maxYExclusive() - height - 1) return false;
        for (int dy = 0; dy <= height + 1; dy++) {
            int radius = dy == 0 ? 0 : dy >= height - 1 ? 2 : 1;
            if (!clear(area, origin.up(dy), radius, false)) return false;
        }
        if (!FFDFeatureAccess.supports(area, origin, Blocks.SAPLING.getDefaultState())) return false;
        growSoil(area, origin);
        for (int dy = -3; dy <= 0; dy++) {
            int radius = 1 - dy / 2;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.abs(x) == radius && Math.abs(z) == radius
                            && (random.nextInt(2) == 0 || dy == 0)) continue;
                    pos.setPos(origin.getX() + x, baseY + height + dy, origin.getZ() + z);
                    if (jungle ? jungleReplaceable(area, pos) : area.isAirBlock(pos)) {
                        write(area, pos, jungle ? JUNGLE_LEAVES : BIRCH_LEAVES);
                    }
                }
            }
        }
        if (jungle) {
            for (int dy = 0; dy < height; dy++) {
                BlockPos pos = origin.up(dy);
                if (jungleReplaceable(area, pos)) write(area, pos, JUNGLE_LOG);
            }
        } else {
            trunk(area, origin, height, BIRCH_LOG);
        }
        return true;
    }

    private static boolean jungleReplaceable(FFDFeature.Editor area, BlockPos pos) {
        IBlockState state = area.getBlockState(pos);
        return state.getMaterial() == Material.VINE || state.getBlock().isAir(state, area, pos)
                || state.getBlock().isLeaves(state, area, pos);
    }

    static boolean giant(FFDFeature.Editor area, Random random, BlockPos root, boolean jungle, boolean spruce) {
        int height = (jungle ? 10 : 13) + random.nextInt(3) + random.nextInt(jungle ? 20 : 15);
        if (root.getY() < 2 || root.getY() + height + 1 >= 256) return false;
        for (int dy = 0; dy <= height + 1; dy++) {
            if (!clear(area, root.up(dy), dy == 0 ? 1 : 2, false)) return false;
        }
        if (!FFDFeatureAccess.supports(area, root, Blocks.SAPLING.getDefaultState())) return false;
        BlockPos ground = root.down();
        growSoil(area, ground, root);
        growSoil(area, ground.east(), root);
        growSoil(area, ground.south(), root);
        growSoil(area, ground.south().east(), root);
        if (jungle) {
            for (int dy = -2; dy <= 0; dy++) {
                crownLayer(area, root.up(height + dy), 3 - dy, true, JUNGLE_LEAVES);
            }
            for (int dy = height - 2 - random.nextInt(4); dy > height / 2; dy -= 2 + random.nextInt(4)) {
                float angle = random.nextFloat() * (float) (Math.PI * 2.0D);
                float cos = MathHelper.cos(angle), sin = MathHelper.sin(angle);
                int dx = 0, dz = 0;
                for (int step = 0; step < 5; step++) {
                    dx = (int) (1.5F + cos * step);
                    dz = (int) (1.5F + sin * step);
                    write(area, root.add(dx, dy - 3 + step / 2, dz), JUNGLE_LOG);
                }
                for (int layer = -1 - random.nextInt(2); layer <= 0; layer++) {
                    crownLayer(area, root.add(dx, dy + layer, dz), 1 - layer, false, JUNGLE_LEAVES);
                }
            }
        } else {
            int depth = random.nextInt(5) + (spruce ? 13 : 3);
            int previous = 0;
            for (int offset = depth; offset >= 0; offset--) {
                int y = root.getY() + height - offset;
                int width = MathHelper.floor((float) offset / depth * 3.5F);
                int radius = offset > 0 && width == previous && (y & 1) == 0 ? width + 1 : width;
                crownLayer(area, root.up(height - offset), radius, true, SPRUCE_LEAVES);
                previous = width;
            }
        }
        IBlockState wood = jungle ? JUNGLE_LOG : SPRUCE_LOG;
        for (int dy = 0; dy < height; dy++) {
            BlockPos pos = root.up(dy);
            boolean vines = jungle && dy > 0;
            giantLog(area, random, pos, wood, vines, EnumFacing.WEST, EnumFacing.NORTH);
            if (dy == height - 1) break;
            giantLog(area, random, pos.east(), wood, vines, EnumFacing.EAST, EnumFacing.NORTH);
            giantLog(area, random, pos.south().east(), wood, vines, EnumFacing.EAST, EnumFacing.SOUTH);
            giantLog(area, random, pos.south(), wood, vines, EnumFacing.WEST, EnumFacing.SOUTH);
        }
        return true;
    }

    private static void crownLayer(FFDFeature.Editor area, BlockPos center, int width, boolean wide, IBlockState leaves) {
        int end = wide ? width + 1 : width;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -width; x <= end; x++) {
            int dx = wide && x > 0 ? x - 1 : x;
            for (int z = -width; z <= end; z++) {
                int dz = wide && z > 0 ? z - 1 : z;
                if (dx * dx + dz * dz > width * width) continue;
                pos.setPos(center.getX() + x, center.getY(), center.getZ() + z);
                if (airOrLeaves(area, pos)) write(area, pos, leaves);
            }
        }
    }

    private static void giantLog(FFDFeature.Editor area, Random random, BlockPos pos, IBlockState wood,
                                 boolean vines, EnumFacing first, EnumFacing second) {
        if (!airOrLeaves(area, pos)) return;
        write(area, pos, wood);
        if (vines) {
            vine(area, random, pos, first);
            vine(area, random, pos, second);
        }
    }

    private static void vine(FFDFeature.Editor area, Random random, BlockPos log, EnumFacing side) {
        if (random.nextInt(3) == 0) return;
        BlockPos pos = log.offset(side);
        if (area.isAirBlock(pos)) {
            write(area, pos, Blocks.VINE.getDefaultState().withProperty(BlockVine.getPropertyFor(side.getOpposite()), true));
        }
    }

    static boolean spruce(FFDFeature.Editor area, Random random, BlockPos origin, boolean tallCanopy) {
        int height = tallCanopy ? 6 + random.nextInt(4) : 7 + random.nextInt(5);
        int bare = tallCanopy ? 1 + random.nextInt(2) : height - random.nextInt(2) - 3;
        int maxRadius = tallCanopy ? 2 + random.nextInt(2) : 1 + random.nextInt(height - bare + 1);
        int maxY = tallCanopy ? area.maxYExclusive() : 256;
        if (origin.getY() < 1 || origin.getY() >= maxY - height - 1) return false;
        for (int dy = 0; dy <= height + 1; dy++) {
            if (!clear(area, origin.up(dy), dy < bare ? 0 : maxRadius, tallCanopy)) return false;
        }
        if (!FFDFeatureAccess.supports(area, origin, Blocks.SAPLING.getDefaultState())) return false;
        growSoil(area, origin);
        int radius = tallCanopy ? random.nextInt(2) : 0;
        int limit = 1, resetRadius = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dy = height; dy >= bare; dy--) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (radius > 0 && Math.abs(x) == radius && Math.abs(z) == radius) continue;
                    pos.setPos(origin.getX() + x, origin.getY() + dy, origin.getZ() + z);
                    IBlockState state = area.getBlockState(pos);
                    if (state.getBlock().canBeReplacedByLeaves(state, area, pos)) write(area, pos, SPRUCE_LEAVES);
                }
            }
            if (tallCanopy) {
                if (radius >= limit) {
                    radius = resetRadius;
                    resetRadius = 1;
                    limit = Math.min(maxRadius, limit + 1);
                } else {
                    radius++;
                }
            } else if (radius >= 1 && dy == bare + 1) {
                radius--;
            } else if (radius < maxRadius) {
                radius++;
            }
        }
        trunk(area, origin, height - (tallCanopy ? random.nextInt(3) : 1), SPRUCE_LOG);
        return true;
    }

    static boolean largeOak(FFDFeature.Editor area, Random decorationRandom, BlockPos origin) {
        Random random = new Random(decorationRandom.nextLong());
        int limit = 5 + random.nextInt(12);
        if (!FFDFeatureAccess.supports(area, origin, Blocks.SAPLING.getDefaultState())) return false;
        int obstruction = obstacle(area, origin, origin.up(limit - 1));
        if (obstruction >= 0) {
            if (obstruction < 6) return false;
            limit = obstruction;
        }
        int trunkHeight = (int) (limit * 0.618D);
        int branchesPerLayer = (int) (1.382D + Math.pow(limit / 13.0D, 2.0D));
        BlockPos trunkTop = origin.up(trunkHeight);
        ObjectArrayList<LeafNode> branches = new ObjectArrayList<>();
        branches.add(new LeafNode(origin.up(limit - 4), trunkTop.getY()));
        for (int y = limit - 4; y >= limit * 0.3F; y--) {
            float half = limit / 2.0F;
            float distance = half - y;
            float radius = Math.abs(distance) >= half ? 0.0F
                    : MathHelper.sqrt(half * half - distance * distance) * 0.5F;
            for (int i = 0; i < branchesPerLayer; i++) {
                double length = radius * (random.nextFloat() + 0.328D);
                double angle = random.nextFloat() * 2.0F * Math.PI;
                BlockPos branch = origin.add(length * Math.sin(angle) + 0.5D, y - 1, length * Math.cos(angle) + 0.5D);
                if (obstacle(area, branch, branch.up(4)) >= 0) continue;
                int dx = branch.getX() - origin.getX(), dz = branch.getZ() - origin.getZ();
                double branchHeight = branch.getY() - Math.sqrt(dx * dx + dz * dz) * 0.381D;
                int base = branchHeight > trunkTop.getY() ? trunkTop.getY() : (int) branchHeight;
                if (obstacle(area, new BlockPos(origin.getX(), base, origin.getZ()), branch) < 0) {
                    branches.add(new LeafNode(branch, base));
                }
            }
        }
        Object[] values = branches.elements();
        int count = branches.size();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < count; i++) {
            BlockPos node = ((LeafNode) values[i]).pos;
            for (int y = 0; y < 4; y++) {
                int radius = y == 0 || y == 3 ? 2 : 3;
                for (int x = -radius; x <= radius; x++) {
                    for (int z = -radius; z <= radius; z++) {
                        if (Math.pow(Math.abs(x) + 0.5D, 2.0D) + Math.pow(Math.abs(z) + 0.5D, 2.0D) > radius * radius) continue;
                        pos.setPos(node.getX() + x, node.getY() + y, node.getZ() + z);
                        if (airOrLeaves(area, pos)) write(area, pos, OAK_LEAVES);
                    }
                }
            }
        }
        logLine(area, origin, trunkTop);
        for (int i = 0; i < count; i++) {
            LeafNode branch = (LeafNode) values[i];
            BlockPos start = new BlockPos(origin.getX(), branch.startY, origin.getZ());
            if (!start.equals(branch.pos) && branch.startY - origin.getY() >= limit * 0.2D) {
                logLine(area, start, branch.pos);
            }
        }
        return true;
    }

    private static int obstacle(FFDFeature.Editor area, BlockPos start, BlockPos end) {
        int dx = end.getX() - start.getX(), dy = end.getY() - start.getY(), dz = end.getZ() - start.getZ();
        int steps = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
        if (steps == 0) return -1;
        float sx = (float) dx / steps, sy = (float) dy / steps, sz = (float) dz / steps;
        for (int n = 0; n <= steps; n++) {
            if (!replaceable(area, start.add(0.5F + n * sx, 0.5F + n * sy, 0.5F + n * sz))) return n;
        }
        return -1;
    }

    private static void logLine(FFDFeature.Editor area, BlockPos start, BlockPos end) {
        int dx = end.getX() - start.getX(), dy = end.getY() - start.getY(), dz = end.getZ() - start.getZ();
        int steps = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
        float sx = (float) dx / steps, sy = (float) dy / steps, sz = (float) dz / steps;
        for (int n = 0; n <= steps; n++) {
            BlockPos pos = start.add(0.5F + n * sx, 0.5F + n * sy, 0.5F + n * sz);
            int x = Math.abs(pos.getX() - start.getX()), z = Math.abs(pos.getZ() - start.getZ());
            BlockLog.EnumAxis axis = x == 0 && z == 0 ? BlockLog.EnumAxis.Y
                    : x >= z ? BlockLog.EnumAxis.X : BlockLog.EnumAxis.Z;
            write(area, pos, Blocks.LOG.getDefaultState().withProperty(BlockLog.LOG_AXIS, axis));
        }
    }

    private static void trunk(FFDFeature.Editor area, BlockPos origin, int height, IBlockState state) {
        for (int dy = 0; dy < height; dy++) {
            BlockPos pos = origin.up(dy);
            if (airOrLeaves(area, pos)) write(area, pos, state);
        }
    }

    private static boolean clear(FFDFeature.Editor area, BlockPos center, int radius, boolean airOrLeaves) {
        if (center.getY() < 0 || center.getY() >= area.maxYExclusive()) return false;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                pos.setPos(center.getX() + x, center.getY(), center.getZ() + z);
                if (airOrLeaves ? !airOrLeaves(area, pos) : !replaceable(area, pos)) return false;
            }
        }
        return true;
    }

    private static boolean airOrLeaves(FFDFeature.Editor area, BlockPos pos) {
        IBlockState state = area.getBlockState(pos);
        return state.getBlock().isAir(state, area, pos) || state.getBlock().isLeaves(state, area, pos);
    }

    private static boolean replaceable(FFDFeature.Editor area, BlockPos pos) {
        IBlockState state = area.getBlockState(pos);
        Block block = state.getBlock();
        Material material = block.getDefaultState().getMaterial();
        return block.isAir(state, area, pos) || block.isLeaves(state, area, pos) || block.isWood(area, pos)
                || material == Material.AIR || material == Material.LEAVES
                || block == Blocks.GRASS || block == Blocks.DIRT || block == Blocks.LOG || block == Blocks.LOG2
                || block == Blocks.SAPLING || block == Blocks.VINE;
    }

    private static void growSoil(FFDFeature.Editor area, BlockPos origin) {
        growSoil(area, origin.down(), origin);
    }

    private static void growSoil(FFDFeature.Editor area, BlockPos pos, BlockPos origin) {
        Block soil = area.getBlockState(pos).getBlock();
        if (soil == Blocks.GRASS || soil == Blocks.FARMLAND) {
            FFDFeatureAccess.set(area, pos, Blocks.DIRT.getDefaultState(), 2);
        } else if (soil != Blocks.DIRT && soil != Blocks.AIR && !area.planPlantGrowth(area, pos, origin)) {
            NBTTagCompound data = new NBTTagCompound();
            data.setInteger("SourceX", origin.getX());
            data.setInteger("SourceY", origin.getY());
            data.setInteger("SourceZ", origin.getZ());
            area.effect(FFDCanopyFeatures.PLANT_GROW, pos, data);
        }
    }

    private static void write(FFDFeature.Editor area, BlockPos pos, IBlockState state) {
        if (FFDFeatureAccess.set(area, pos, state, 2 | 16)) BeeNestTreeGeneration.recordPlacement(area, pos, state);
    }

    private static final class LeafNode {
        final BlockPos pos;
        final int startY;

        LeafNode(BlockPos pos, int startY) {
            this.pos = pos;
            this.startY = startY;
        }
    }
}
