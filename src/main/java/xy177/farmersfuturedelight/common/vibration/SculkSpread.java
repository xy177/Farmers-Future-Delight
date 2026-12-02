package xy177.farmersfuturedelight.common.vibration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRedSandstone;
import net.minecraft.block.BlockSandStone;
import net.minecraft.block.BlockStone;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.block.BlockSculkVein;
import xy177.farmersfuturedelight.common.block.BlockSculkShrieker;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class SculkSpread {
    public static final int MAX_CHARGE = 1000;
    private static final int MAX_DISTANCE = 1024;
    private static final int PATCH_RADIUS = 12;
    private static final List<BlockPos> NEIGHBORS = movementOffsets();

    private SculkSpread() {
    }

    private static List<BlockPos> movementOffsets() {
        List<BlockPos> offsets = new ArrayList<>(18);
        for (BlockPos offset : BlockPos.getAllInBox(new BlockPos(-1, -1, -1), new BlockPos(1, 1, 1))) {
            int distance = Math.abs(offset.getX()) + Math.abs(offset.getY()) + Math.abs(offset.getZ());
            if (distance == 1 || distance == 2) offsets.add(offset);
        }
        return offsets;
    }

    public static boolean isNaturalStone(IBlockState state) {
        if (state.getBlock() != Blocks.STONE) return false;
        BlockStone.EnumType variant = state.getValue(BlockStone.VARIANT);
        return variant == BlockStone.EnumType.STONE || variant == BlockStone.EnumType.GRANITE
                || variant == BlockStone.EnumType.DIORITE || variant == BlockStone.EnumType.ANDESITE;
    }

    public static boolean isReplaceableSubstrate(IBlockState state) {
        Block block = state.getBlock();
        if (block == Blocks.STONE) return isNaturalStone(state);
        if (block == Blocks.SANDSTONE || block == Blocks.RED_SANDSTONE) return true;
        return Substrates.BLOCKS.contains(block);
    }

    private static boolean ordinarySculk(IBlockState state) {
        return state.getBlock() == FFDBlocks.SCULK;
    }

    private static boolean canSpreadFace(World world, BlockPos start, BlockPos target, EnumFacing face,
                                         boolean replacePlants) {
        if (!world.isBlockLoaded(target, false) || !world.isBlockLoaded(target.offset(face), false)) return false;
        Block support = world.getBlockState(target.offset(face)).getBlock();
        if (support == FFDBlocks.SCULK || support == FFDBlocks.SCULK_CATALYST || support == Blocks.PISTON_EXTENSION) return false;
        if (start.distanceSq(target) == 2 && !openSide(world, start, face.getOpposite())) return false;
        return BlockSculkVein.growFace(world, target, face, replacePlants);
    }

    private static boolean growVeins(World world, BlockPos pos, int faces, int previousFaces, boolean nonVein, boolean sameOnly) {
        boolean changed = false;
        if (nonVein && previousFaces > 0 && sameOnly) {
            IBlockState state = world.getBlockState(pos);
            if (state.getMaterial() != Material.AIR && !BlockSculkVein.isSourceWater(state)) return false;
            for (EnumFacing face : EnumFacing.VALUES) {
                if ((previousFaces & BlockSculkVein.bit(face)) != 0) {
                    changed |= BlockSculkVein.growFace(world, pos, face, false);
                }
            }
            return changed;
        }
        for (EnumFacing sourceFace : EnumFacing.VALUES) {
            if (!nonVein && (faces & BlockSculkVein.bit(sourceFace)) == 0) continue;
            for (EnumFacing toward : EnumFacing.VALUES) {
                if (toward.getAxis() == sourceFace.getAxis()
                        || !nonVein && (faces & BlockSculkVein.bit(toward)) != 0) continue;
                if (canSpreadFace(world, pos, pos, toward, true)) {
                    changed = true;
                    continue;
                }
                if (sameOnly) continue;
                BlockPos adjacent = pos.offset(toward);
                if (canSpreadFace(world, pos, adjacent, sourceFace, true)) {
                    changed = true;
                } else if (canSpreadFace(world, pos, adjacent.offset(sourceFace), toward.getOpposite(), true)) {
                    changed = true;
                }
            }
        }
        return changed;
    }

    public static boolean generatePatch(World world, BlockPos origin, Random random) {
        IBlockState start = world.getBlockState(origin);
        if (!ordinarySculk(start) && BlockSculkVein.mask(start) == 0) {
            if (start.getMaterial() != Material.AIR && !BlockSculkVein.isSourceWater(start)) return false;
            boolean surface = false;
            for (EnumFacing direction : EnumFacing.VALUES) {
                BlockPos neighbor = origin.offset(direction);
                if (Block.FULL_BLOCK_AABB.equals(world.getBlockState(neighbor).getCollisionBoundingBox(world, neighbor))) {
                    surface = true;
                    break;
                }
            }
            if (!surface) return false;
        }
        List<Cursor> cursors = new ArrayList<>(10);
        for (int index = 0; index < 10; index++) cursors.add(new Cursor(origin, 32));
        for (int attempt = 0; attempt < 64 && !cursors.isEmpty(); attempt++) {
            java.util.Iterator<Cursor> iterator = cursors.iterator();
            while (iterator.hasNext()) {
                Cursor cursor = iterator.next();
                cursor.update(world, origin, random, true);
                if (cursor.charge <= 0) iterator.remove();
            }
        }
        return true;
    }

    public static boolean isWorldgenSubstrate(IBlockState state) {
        Block block = state.getBlock();
        return isReplaceableSubstrate(state) || block == FFDBlocks.COBBLED_DEEPSLATE
                || block == FFDBlocks.POLISHED_DEEPSLATE || block == FFDBlocks.DEEPSLATE_BRICKS
                || block == FFDBlocks.CRACKED_DEEPSLATE_BRICKS || block == FFDBlocks.DEEPSLATE_TILES
                || block == FFDBlocks.CRACKED_DEEPSLATE_TILES;
    }

    private static boolean replaceSubstrate(World world, BlockPos pos, int faces, Random random, boolean worldgen) {
        List<EnumFacing> order = new ArrayList<>(Arrays.asList(EnumFacing.VALUES));
        Collections.shuffle(order, random);
        for (EnumFacing face : order) {
            if ((faces & BlockSculkVein.bit(face)) == 0) continue;
            BlockPos supportPos = pos.offset(face);
            if (!world.isBlockLoaded(supportPos, false)) continue;
            IBlockState substrate = world.getBlockState(supportPos);
            if (!(worldgen ? isWorldgenSubstrate(substrate) : isReplaceableSubstrate(substrate))) continue;
            if (!world.setBlockState(supportPos, FFDBlocks.SCULK.getDefaultState(), 3)) continue;
            if (!worldgen) playSpread(world, supportPos);
            growVeins(world, supportPos, 0, 0, true, false);
            for (EnumFacing adjacent : EnumFacing.VALUES) {
                if (adjacent != face.getOpposite()) discharge(world, supportPos.offset(adjacent));
            }
            return true;
        }
        return false;
    }

    private static void discharge(World world, BlockPos pos) {
        if (!world.isBlockLoaded(pos, false)) return;
        IBlockState state = world.getBlockState(pos);
        int mask = BlockSculkVein.mask(state);
        int remaining = mask;
        for (EnumFacing face : EnumFacing.VALUES) {
            BlockPos support = pos.offset(face);
            if ((remaining & BlockSculkVein.bit(face)) != 0 && world.isBlockLoaded(support, false)
                    && ordinarySculk(world.getBlockState(support))) remaining &= ~BlockSculkVein.bit(face);
        }
        if (remaining == mask) return;
        if (remaining == 0) WaterloggedBlockApi.restoreFluid(world, pos, state, 3);
        else world.setBlockState(pos, BlockSculkVein.stateFor(remaining, WaterloggedBlockApi.isWaterlogged(world, pos)), 3);
    }

    private static boolean substrateAccess(World world, BlockPos pos, int mask) {
        for (EnumFacing face : EnumFacing.VALUES) {
            BlockPos support = pos.offset(face);
            if ((mask & BlockSculkVein.bit(face)) != 0 && world.isBlockLoaded(support, false)
                    && isReplaceableSubstrate(world.getBlockState(support))) return true;
        }
        return false;
    }

    private static boolean openSide(World world, BlockPos pos, EnumFacing face) {
        return world.isBlockLoaded(pos.offset(face), false) && !BlockSculkVein.hasSupport(world, pos, face);
    }

    private static boolean openPath(World world, BlockPos from, BlockPos offset) {
        if (offset.distanceSq(BlockPos.ORIGIN) == 1) return true;
        return offset.getX() != 0 && openSide(world, from, offset.getX() > 0 ? EnumFacing.EAST : EnumFacing.WEST)
                || offset.getY() != 0 && openSide(world, from, offset.getY() > 0 ? EnumFacing.UP : EnumFacing.DOWN)
                || offset.getZ() != 0 && openSide(world, from, offset.getZ() > 0 ? EnumFacing.SOUTH : EnumFacing.NORTH);
    }

    private static BlockPos movement(World world, BlockPos pos, BlockPos origin, Random random, boolean worldgen) {
        List<BlockPos> offsets = new ArrayList<>(NEIGHBORS);
        Collections.shuffle(offsets, random);
        BlockPos result = pos;
        for (BlockPos offset : offsets) {
            BlockPos target = pos.add(offset);
            if (worldgen) {
                int deltaX = target.getX() - origin.getX();
                int deltaZ = target.getZ() - origin.getZ();
                if (deltaX * deltaX + deltaZ * deltaZ > PATCH_RADIUS * PATCH_RADIUS) continue;
            }
            if (!world.isBlockLoaded(target, false)) continue;
            IBlockState state = world.getBlockState(target);
            int mask = BlockSculkVein.mask(state);
            if ((mask != 0 || ordinarySculk(state)) && openPath(world, pos, offset)) {
                result = target;
                if (substrateAccess(world, target, mask)) break;
            }
        }
        return result;
    }

    private static boolean canPlaceGrowth(World world, BlockPos pos) {
        IBlockState above = world.getBlockState(pos.up());
        if (above.getMaterial() != Material.AIR && !BlockSculkVein.isSourceWater(above)) return false;
        int count = 0;
        for (BlockPos nearby : BlockPos.getAllInBoxMutable(pos.add(-4, 0, -4), pos.add(4, 2, 4))) {
            if (!world.isBlockLoaded(nearby, false)) continue;
            Block growth = world.getBlockState(nearby).getBlock();
            if ((growth == FFDBlocks.SCULK_SENSOR || growth == FFDBlocks.SCULK_SHRIEKER) && ++count > 2) {
                return false;
            }
        }
        return true;
    }

    private static int chargeOnSculk(World world, BlockPos pos, BlockPos origin, int charge, Random random, boolean worldgen) {
        if (random.nextInt(worldgen ? 5 : 10) != 0) return charge;
        int radius = worldgen ? 1 : 4;
        int cost = worldgen ? 50 : 10;
        double distance = Math.sqrt(pos.distanceSq(origin));
        if (distance < radius || !canPlaceGrowth(world, pos)) {
            if (random.nextInt(worldgen ? 10 : 5) != 0) return charge;
            double falloff = (distance - radius) / (24 - radius);
            double factor = Math.min(1.0, falloff * falloff);
            return charge - (distance < radius ? 1 : Math.max(1, (int) (charge * factor * 0.5)));
        }
        if (random.nextInt(cost) < charge) {
            BlockPos growth = pos.up();
            boolean waterlogged = BlockSculkVein.isSourceWater(world.getBlockState(growth));
            IBlockState state = growth(random, worldgen, waterlogged);
            if (world.setBlockState(growth, state, 3) && !worldgen) {
                world.playSound(null, pos, state.getBlock().getSoundType(state, world, growth, null).getPlaceSound(),
                        SoundCategory.BLOCKS, 1.0F, 1.0F);
            }
        }
        return Math.max(0, charge - cost);
    }

    public static IBlockState growth(Random random, boolean natural, boolean waterlogged) {
        IBlockState growth = random.nextInt(11) == 0
                ? FFDBlocks.SCULK_SHRIEKER.getDefaultState().withProperty(BlockSculkShrieker.CAN_SUMMON, natural)
                : FFDBlocks.SCULK_SENSOR.getDefaultState();
        return growth.withProperty(WaterloggedBlockApi.UNIVERSAL_WATERLOGGED, waterlogged);
    }

    private static void playSpread(World world, BlockPos pos) {
        world.playSound(null, pos, FFDSounds.SCULK_SPREAD, SoundCategory.BLOCKS, 1.0F, 1.0F);
    }

    public static final class Cursor {
        public BlockPos pos;
        public int charge;
        public int faces = -1;
        private int delay;
        private int life = 1;

        public Cursor(BlockPos pos, int charge) {
            this.pos = pos.toImmutable();
            this.charge = charge;
        }

        public boolean update(World world, BlockPos origin) {
            return update(world, origin, world.rand, false);
        }

        private boolean update(World world, BlockPos origin, Random random, boolean worldgen) {
            if (Math.abs(pos.getX() - origin.getX()) > MAX_DISTANCE || Math.abs(pos.getY() - origin.getY()) > MAX_DISTANCE
                    || Math.abs(pos.getZ() - origin.getZ()) > MAX_DISTANCE) {
                charge = 0;
                return false;
            }
            if (!world.isBlockLoaded(pos, false)) return false;
            if (delay > 0) {
                --delay;
                return false;
            }
            IBlockState state = world.getBlockState(pos);
            boolean sculk = ordinarySculk(state);
            int veins = BlockSculkVein.mask(state);
            if (growVeins(world, pos, veins, faces, veins == 0, !sculk && veins == 0 && faces != 0)) {
                if (!worldgen) playSpread(world, pos);
                if (!sculk) veins = BlockSculkVein.mask(world.getBlockState(pos));
            }
            if (veins != 0) {
                if (replaceSubstrate(world, pos, veins, random, worldgen)) --charge;
                else if (random.nextInt(worldgen ? 5 : 10) == 0) charge /= 2;
            } else if (sculk) {
                charge = chargeOnSculk(world, pos, origin, charge, random, worldgen);
            } else if (life == 0) {
                charge = 0;
            }
            if (charge == 0) {
                if (veins != 0) discharge(world, pos);
                return true;
            }
            BlockPos target = movement(world, pos, origin, random, worldgen);
            if (!target.equals(pos)) {
                if (veins != 0) discharge(world, pos);
                pos = target;
            } else if (worldgen) {
                if (veins != 0) discharge(world, pos);
                charge = 0;
                return true;
            }
            IBlockState arrival = world.getBlockState(pos);
            if (arrival.getBlock() instanceof BlockSculkVein || ordinarySculk(arrival)) faces = BlockSculkVein.mask(arrival);
            life = veins != 0 || sculk ? 1 : 0;
            delay = 1;
            return true;
        }

        public void absorb(Cursor other) {
            charge += other.charge;
            delay = Math.min(delay, other.delay);
        }

        public NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setLong("Pos", pos.toLong());
            tag.setInteger("Charge", charge);
            tag.setInteger("Faces", faces);
            tag.setInteger("Delay", delay);
            tag.setInteger("Life", life);
            return tag;
        }

        @Nullable
        public static Cursor read(NBTTagCompound tag) {
            int charge = tag.getInteger("Charge");
            if (charge < 1 || charge > MAX_CHARGE) return null;
            Cursor cursor = new Cursor(BlockPos.fromLong(tag.getLong("Pos")), charge);
            cursor.faces = Math.max(-1, Math.min(63, tag.getInteger("Faces")));
            cursor.delay = Math.max(0, Math.min(1, tag.getInteger("Delay")));
            cursor.life = Math.max(0, Math.min(1, tag.getInteger("Life")));
            return cursor;
        }
    }

    private static final class Substrates {
        private static final Set<Block> BLOCKS = new HashSet<>(Arrays.asList(
                Blocks.DIRT, Blocks.GRASS, Blocks.MYCELIUM, Blocks.HARDENED_CLAY,
                Blocks.STAINED_HARDENED_CLAY, Blocks.NETHERRACK, Blocks.SAND, Blocks.GRAVEL, Blocks.SOUL_SAND,
                Blocks.CLAY, Blocks.END_STONE, FFDBlocks.ROOTED_DIRT,
                FFDBlocks.DEEPSLATE, FFDBlocks.TUFF, FFDBlocks.CALCITE, FFDBlocks.SMOOTH_BASALT, FFDBlocks.BASALT,
                FFDBlocks.SOUL_SOIL, FFDBlocks.DRIPSTONE_BLOCK, FFDBlocks.CRIMSON_NYLIUM, FFDBlocks.WARPED_NYLIUM,
                FFDBlocks.MUD, FFDBlocks.MUDDY_MANGROVE_ROOTS, FFDBlocks.MOSS_BLOCK, FFDBlocks.BLACKSTONE));
    }
}
