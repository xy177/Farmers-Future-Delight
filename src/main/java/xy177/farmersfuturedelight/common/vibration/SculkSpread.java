package xy177.farmersfuturedelight.common.vibration;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockStone;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.block.BlockSculkVein;
import xy177.farmersfuturedelight.common.block.BlockSculkShrieker;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.worldgen.FFDFeature;

public final class SculkSpread {
    public static final int MAX_CHARGE = 1000;
    private static final int MAX_DISTANCE = 1024;
    private static final int PATCH_RADIUS = 12;
    private static final BlockPos[] NEIGHBORS = movementOffsets().toArray(new BlockPos[18]);

    private SculkSpread() {
    }

    public static List<BlockPos> movementOffsets() {
        ObjectArrayList<BlockPos> offsets = new ObjectArrayList<>(18);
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

    public static boolean ordinarySculk(IBlockState state) {
        return state.getBlock() == FFDBlocks.SCULK;
    }

    private static boolean loaded(IBlockAccess world, BlockPos pos) {
        if (world instanceof World) return ((World) world).isBlockLoaded(pos, false);
        FFDFeature.View area = (FFDFeature.View) world;
        return pos.getY() >= area.minY() && pos.getY() < area.maxYExclusive();
    }

    private static boolean write(IBlockAccess world, BlockPos pos, IBlockState state) {
        if (world instanceof World) return ((World) world).setBlockState(pos, state, 3);
        FFDFeature.Editor area = (FFDFeature.Editor) world;
        if (!loaded(area, pos)) return false;
        IBlockState old = area.getBlockState(pos);
        if (old == state) return false;
        writePrivate(area, pos, old, state);
        BlockPos.MutableBlockPos nearby = new BlockPos.MutableBlockPos();
        for (EnumFacing face : EnumFacing.VALUES) {
            nearby.setPos(pos.getX() + face.getFrontOffsetX(), pos.getY() + face.getFrontOffsetY(),
                    pos.getZ() + face.getFrontOffsetZ());
            IBlockState neighbor = area.getBlockState(nearby);
            if (!(neighbor.getBlock() instanceof BlockSculkVein)) continue;
            int mask = BlockSculkVein.mask(neighbor);
            int valid = BlockSculkVein.supportedMask(area, nearby, mask);
            if (valid != mask || valid == 0) writePrivate(area, nearby, neighbor, remainingState(area, nearby, neighbor, valid));
        }
        return true;
    }

    private static void writePrivate(FFDFeature.Editor area, BlockPos pos, IBlockState old, IBlockState state) {
        area.set(pos, state);
        NBTTagCompound notification = FFDFeature.notification(old.getBlock(), false);
        notification.setBoolean("Observers", true);
        area.effect(FFDFeature.NOTIFY, pos, notification);
        if (state.getMaterial().isLiquid() || WaterloggedBlockApi.isWaterlogged(state)) {
            area.effect(FFDFeature.TICK, pos, new NBTTagCompound());
        }
    }

    private static boolean growFace(IBlockAccess world, BlockPos pos, EnumFacing face, boolean replacePlants) {
        if (world instanceof World) return BlockSculkVein.growFace((World) world, pos, face, replacePlants);
        if (!loaded(world, pos) || !loaded(world, pos.offset(face))) return false;
        FFDFeature.Editor area = (FFDFeature.Editor) world;
        IBlockState next = BlockSculkVein.grownFace(area, pos, face, replacePlants, area.getBlockState(pos));
        return next != null && write(area, pos, next);
    }

    public static boolean canSpreadFace(IBlockAccess world, BlockPos start, BlockPos target, EnumFacing face,
                                         boolean replacePlants) {
        if (!loaded(world, target) || !loaded(world, target.offset(face))) return false;
        Block support = world.getBlockState(target.offset(face)).getBlock();
        if (support == FFDBlocks.SCULK || support == FFDBlocks.SCULK_CATALYST || support == Blocks.PISTON_EXTENSION) return false;
        if (start.distanceSq(target) == 2 && !openSide(world, start, face.getOpposite())) return false;
        return growFace(world, target, face, replacePlants);
    }

    public static boolean growVeins(IBlockAccess world, BlockPos pos, int faces, int previousFaces, boolean nonVein, boolean sameOnly) {
        boolean changed = false;
        if (nonVein && previousFaces > 0 && sameOnly) {
            IBlockState state = world.getBlockState(pos);
            if (state.getMaterial() != Material.AIR && !BlockSculkVein.isSourceWater(state)) return false;
            for (EnumFacing face : EnumFacing.VALUES) {
                if ((previousFaces & BlockSculkVein.bit(face)) != 0) {
                    changed |= growFace(world, pos, face, false);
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

    public static boolean generatePatch(IBlockAccess world, BlockPos origin, Random random) {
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
        Cursor[] cursors = new Cursor[10];
        int count = cursors.length;
        for (int i = 0; i < count; i++) cursors[i] = new Cursor(origin, 32);
        byte[] order = new byte[NEIGHBORS.length];
        for (int attempt = 0; attempt < 64 && count != 0; attempt++) {
            int survivors = 0;
            for (int i = 0; i < count; i++) {
                Cursor cursor = cursors[i];
                cursor.update(world, origin, random, true, order);
                if (cursor.charge > 0) cursors[survivors++] = cursor;
            }
            count = survivors;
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

    private static void shuffle(byte[] order, int count, Random random) {
        for (int i = 0; i < count; i++) order[i] = (byte) i;
        for (int i = count; i > 1; i--) {
            int other = random.nextInt(i);
            byte value = order[other];
            order[other] = order[i - 1];
            order[i - 1] = value;
        }
    }

    public static boolean replaceSubstrate(World world, BlockPos pos, int faces, Random random, boolean worldgen) {
        return replaceSubstrate(world, pos, faces, random, worldgen, new byte[EnumFacing.VALUES.length]);
    }

    private static boolean replaceSubstrate(IBlockAccess world, BlockPos pos, int faces, Random random, boolean worldgen,
                                            byte[] order) {
        shuffle(order, EnumFacing.VALUES.length, random);
        for (int i = 0; i < EnumFacing.VALUES.length; i++) {
            EnumFacing face = EnumFacing.VALUES[order[i]];
            if ((faces & BlockSculkVein.bit(face)) == 0) continue;
            BlockPos supportPos = pos.offset(face);
            if (!loaded(world, supportPos)) continue;
            IBlockState substrate = world.getBlockState(supportPos);
            if (!(worldgen ? isWorldgenSubstrate(substrate) : isReplaceableSubstrate(substrate))) continue;
            if (!write(world, supportPos, FFDBlocks.SCULK.getDefaultState())) continue;
            if (!worldgen) playSpread((World) world, supportPos);
            growVeins(world, supportPos, 0, 0, true, false);
            for (EnumFacing adjacent : EnumFacing.VALUES) {
                if (adjacent != face.getOpposite()) discharge(world, supportPos.offset(adjacent));
            }
            return true;
        }
        return false;
    }

    public static void discharge(IBlockAccess world, BlockPos pos) {
        if (!loaded(world, pos)) return;
        IBlockState state = world.getBlockState(pos);
        int mask = BlockSculkVein.mask(state);
        int remaining = mask;
        for (EnumFacing face : EnumFacing.VALUES) {
            BlockPos support = pos.offset(face);
            if ((remaining & BlockSculkVein.bit(face)) != 0 && loaded(world, support)
                    && ordinarySculk(world.getBlockState(support))) remaining &= ~BlockSculkVein.bit(face);
        }
        if (remaining == mask) return;
        if (world instanceof World) {
            if (remaining == 0) WaterloggedBlockApi.restoreFluid((World) world, pos, state, 3);
            else write(world, pos, BlockSculkVein.stateFor(remaining, WaterloggedBlockApi.isWaterlogged(world, pos, state)));
            return;
        }
        FFDFeature.Editor area = (FFDFeature.Editor) world;
        write(area, pos, remainingState(area, pos, state, remaining));
    }

    private static IBlockState remainingState(FFDFeature.Editor area, BlockPos pos, IBlockState state, int remaining) {
        return remaining == 0 ? WaterloggedBlockApi.restoredFluidState(
                area.fluidReplacement(pos.getX(), pos.getY(), pos.getZ(), state))
                : BlockSculkVein.stateFor(remaining, area.hasFluid(pos.getX(), pos.getY(), pos.getZ()));
    }

    public static boolean substrateAccess(IBlockAccess world, BlockPos pos, int mask) {
        for (EnumFacing face : EnumFacing.VALUES) {
            BlockPos support = pos.offset(face);
            if ((mask & BlockSculkVein.bit(face)) != 0 && loaded(world, support)
                    && isReplaceableSubstrate(world.getBlockState(support))) return true;
        }
        return false;
    }

    public static boolean openSide(IBlockAccess world, BlockPos pos, EnumFacing face) {
        return loaded(world, pos.offset(face)) && !BlockSculkVein.hasSupport(world, pos, face);
    }

    public static boolean openPath(IBlockAccess world, BlockPos from, BlockPos offset) {
        if (offset.distanceSq(BlockPos.ORIGIN) == 1) return true;
        return offset.getX() != 0 && openSide(world, from, offset.getX() > 0 ? EnumFacing.EAST : EnumFacing.WEST)
                || offset.getY() != 0 && openSide(world, from, offset.getY() > 0 ? EnumFacing.UP : EnumFacing.DOWN)
                || offset.getZ() != 0 && openSide(world, from, offset.getZ() > 0 ? EnumFacing.SOUTH : EnumFacing.NORTH);
    }

    public static BlockPos movement(World world, BlockPos pos, BlockPos origin, Random random, boolean worldgen) {
        return movement(world, pos, origin, random, worldgen, new byte[NEIGHBORS.length]);
    }

    private static BlockPos movement(IBlockAccess world, BlockPos pos, BlockPos origin, Random random, boolean worldgen,
                                     byte[] order) {
        shuffle(order, NEIGHBORS.length, random);
        BlockPos result = pos;
        for (byte index : order) {
            BlockPos offset = NEIGHBORS[index];
            BlockPos target = pos.add(offset);
            if (worldgen) {
                int deltaX = target.getX() - origin.getX();
                int deltaZ = target.getZ() - origin.getZ();
                if (deltaX * deltaX + deltaZ * deltaZ > PATCH_RADIUS * PATCH_RADIUS) continue;
            }
            if (!loaded(world, target)) continue;
            IBlockState state = world.getBlockState(target);
            int mask = BlockSculkVein.mask(state);
            if ((mask != 0 || ordinarySculk(state)) && openPath(world, pos, offset)) {
                result = target;
                if (substrateAccess(world, target, mask)) break;
            }
        }
        return result;
    }

    public static boolean canPlaceGrowth(IBlockAccess world, BlockPos pos) {
        IBlockState above = world.getBlockState(pos.up());
        if (above.getMaterial() != Material.AIR && !BlockSculkVein.isSourceWater(above)) return false;
        int count = 0;
        for (BlockPos nearby : BlockPos.getAllInBoxMutable(pos.add(-4, 0, -4), pos.add(4, 2, 4))) {
            if (!loaded(world, nearby)) continue;
            Block growth = world.getBlockState(nearby).getBlock();
            if ((growth == FFDBlocks.SCULK_SENSOR || growth == FFDBlocks.SCULK_SHRIEKER) && ++count > 2) {
                return false;
            }
        }
        return true;
    }

    public static int chargeOnSculk(IBlockAccess world, BlockPos pos, BlockPos origin, int charge, Random random, boolean worldgen) {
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
            if (write(world, growth, state) && !worldgen) {
                World level = (World) world;
                level.playSound(null, pos, state.getBlock().getSoundType(state, level, growth, null).getPlaceSound(),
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

    public static void playSpread(World world, BlockPos pos) {
        world.playSound(null, pos, FFDSounds.SCULK_SPREAD, SoundCategory.BLOCKS, 1.0F, 1.0F);
    }

    public static final class Cursor {
        public BlockPos pos;
        public int charge;
        public int faces = -1;
        private int delay;
        private int life = 1;
        private byte[] order;

        public Cursor(BlockPos pos, int charge) {
            this.pos = pos.toImmutable();
            this.charge = charge;
        }

        public boolean update(World world, BlockPos origin) {
            return update(world, origin, world.rand, false);
        }

        public boolean update(World world, BlockPos origin, Random random, boolean worldgen) {
            if (order == null) order = new byte[NEIGHBORS.length];
            return update(world, origin, random, worldgen, order);
        }

        private boolean update(IBlockAccess world, BlockPos origin, Random random, boolean worldgen, byte[] order) {
            if (Math.abs(pos.getX() - origin.getX()) > MAX_DISTANCE || Math.abs(pos.getY() - origin.getY()) > MAX_DISTANCE
                    || Math.abs(pos.getZ() - origin.getZ()) > MAX_DISTANCE) {
                charge = 0;
                return false;
            }
            if (!loaded(world, pos)) return false;
            if (delay > 0) {
                --delay;
                return false;
            }
            IBlockState state = world.getBlockState(pos);
            boolean sculk = ordinarySculk(state);
            int veins = BlockSculkVein.mask(state);
            if (growVeins(world, pos, veins, faces, veins == 0, !sculk && veins == 0 && faces != 0)) {
                if (!worldgen) playSpread((World) world, pos);
                if (!sculk) veins = BlockSculkVein.mask(world.getBlockState(pos));
            }
            if (veins != 0) {
                if (replaceSubstrate(world, pos, veins, random, worldgen, order)) --charge;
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
            BlockPos target = movement(world, pos, origin, random, worldgen, order);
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
        private static final Set<Block> BLOCKS = new ObjectOpenHashSet<>(Arrays.asList(
                Blocks.DIRT, Blocks.GRASS, Blocks.MYCELIUM, Blocks.HARDENED_CLAY,
                Blocks.STAINED_HARDENED_CLAY, Blocks.NETHERRACK, Blocks.SAND, Blocks.GRAVEL, Blocks.SOUL_SAND,
                Blocks.CLAY, Blocks.END_STONE, FFDBlocks.ROOTED_DIRT,
                FFDBlocks.DEEPSLATE, FFDBlocks.TUFF, FFDBlocks.CALCITE, FFDBlocks.SMOOTH_BASALT, FFDBlocks.BASALT,
                FFDBlocks.SOUL_SOIL, FFDBlocks.DRIPSTONE_BLOCK, FFDBlocks.CRIMSON_NYLIUM, FFDBlocks.WARPED_NYLIUM,
                FFDBlocks.MUD, FFDBlocks.MUDDY_MANGROVE_ROOTS, FFDBlocks.MOSS_BLOCK, FFDBlocks.BLACKSTONE));
    }
}
