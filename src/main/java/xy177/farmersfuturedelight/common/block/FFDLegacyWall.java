package xy177.farmersfuturedelight.common.block;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBanner;
import net.minecraft.block.BlockBasePressurePlate;
import net.minecraft.block.BlockSign;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.BlockTripWire;
import net.minecraft.block.BlockWall;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class FFDLegacyWall {
    private static final int POST = 1 << 8;
    private static final AxisAlignedBB POST_SUPPORT = new AxisAlignedBB(7 / 16.0, 0, 7 / 16.0,
            9 / 16.0, 1, 9 / 16.0);

    private FFDLegacyWall() {
    }

    public static boolean isLegacyWall(Block block) {
        return block == Blocks.COBBLESTONE_WALL || block.getClass() == BlockFutureWall.class;
    }

    public static boolean isVanillaPane(Block block) {
        return block == Blocks.GLASS_PANE || block == Blocks.STAINED_GLASS_PANE || block == Blocks.IRON_BARS;
    }

    public static boolean connects(boolean original, Block block, IBlockAccess world, BlockPos pos,
                                   EnumFacing direction) {
        if (original || !direction.getAxis().isHorizontal()) return original;
        if (isLegacyWall(block)) {
            Block adjacent = world.getBlockState(pos.offset(direction)).getBlock();
            return isVanillaPane(adjacent) || adjacent instanceof BlockCopperBars;
        }
        return isVanillaPane(block) && isLegacyWall(world.getBlockState(pos.offset(direction)).getBlock());
    }

    public static int layout(IBlockState state, IBlockAccess world, BlockPos pos) {
        int ceiling = world instanceof World ? FFDHeightHooks.maxYExclusive((World) world)
                : FFDHeightHooks.MAX_Y_EXCLUSIVE;
        if (pos.getY() >= ceiling) return POST;

        BlockPos top = pos.up();
        IBlockState above = world.getBlockState(top);
        while (top.getY() < ceiling && isLegacyWall(above.getBlock())) {
            top = top.up();
            above = world.getBlockState(top);
        }
        List<AxisAlignedBB> support = Collections.emptyList();
        boolean postAbove = false;
        if (top.getY() < ceiling) {
            if (above.getBlock() instanceof BlockModernWall) {
                above = above.getActualState(world, top);
                postAbove = above.getValue(BlockModernWall.UP);
            } else if (above.getBlock() instanceof BlockWall) {
                above = above.getActualState(world, top);
                postAbove = above.getPropertyKeys().contains(BlockWall.UP) && above.getValue(BlockWall.UP);
            }
            support = BlockModernWall.bottomShape(above, world, top);
        }
        int layout = POST;
        for (BlockPos current = top.down(); current.getY() >= pos.getY(); current = current.down()) {
            IBlockState actual = (current.equals(pos) ? state : world.getBlockState(current))
                    .getActualState(world, current);
            layout = connectShape(actual, support, postAbove, above.getBlock());
            if (current.equals(pos)) break;
            support = boxes(layout, true);
            postAbove = hasPost(layout);
            above = actual;
        }
        return layout;
    }

    public static int connectShape(IBlockState actual, List<AxisAlignedBB> support, boolean postAbove,
                                    Block above) {
        int layout = 0;
        for (EnumFacing side : EnumFacing.HORIZONTALS) {
            if (!actual.getValue(property(side))) continue;
            AxisAlignedBB strip = BlockModernWall.arm(side, 7 / 16.0, 9 / 16.0, 9 / 16.0, 1);
            int height = BlockModernWall.covered(support, strip) ? 2 : 1;
            layout |= height << (2 * side.getHorizontalIndex());
        }
        int north = armHeight(layout, EnumFacing.NORTH);
        int east = armHeight(layout, EnumFacing.EAST);
        int south = armHeight(layout, EnumFacing.SOUTH);
        int west = armHeight(layout, EnumFacing.WEST);
        boolean asymmetric = (north == 0) != (south == 0) || (east == 0) != (west == 0);
        boolean tallPair = north == 2 && south == 2 || east == 2 && west == 2;
        boolean override = above instanceof BlockTorch || above instanceof BlockTripWire || above instanceof BlockSign
                || above instanceof BlockBanner || above instanceof BlockBasePressurePlate
                || above == Blocks.BROWN_MUSHROOM || above == Blocks.RED_MUSHROOM;
        if (postAbove || layout == 0 || asymmetric
                || !tallPair && (override || BlockModernWall.covered(support, POST_SUPPORT))) {
            layout |= POST;
        }
        return layout;
    }

    public static PropertyBool property(EnumFacing side) {
        switch (side) {
            case NORTH: return BlockWall.NORTH;
            case EAST: return BlockWall.EAST;
            case SOUTH: return BlockWall.SOUTH;
            default: return BlockWall.WEST;
        }
    }

    public static boolean hasPost(int layout) {
        return (layout & POST) != 0;
    }

    public static int armHeight(int layout, EnumFacing side) {
        return (layout >> (2 * side.getHorizontalIndex())) & 3;
    }

    static List<AxisAlignedBB> boxes(int layout, boolean collision) {
        List<AxisAlignedBB> boxes = new ArrayList<>(5);
        if (hasPost(layout)) {
            boxes.add(new AxisAlignedBB(4 / 16.0, 0, 4 / 16.0, 12 / 16.0, collision ? 1.5 : 1, 12 / 16.0));
        }
        for (EnumFacing side : EnumFacing.HORIZONTALS) {
            int height = armHeight(layout, side);
            if (height > 0) {
                boxes.add(BlockModernWall.arm(side, 5 / 16.0, 11 / 16.0, 11 / 16.0,
                        collision ? 1.5 : height == 2 ? 1 : 14 / 16.0));
            }
        }
        return boxes;
    }

    public static AxisAlignedBB bounds(IBlockState state, IBlockAccess world, BlockPos pos, boolean collision) {
        AxisAlignedBB bounds = null;
        for (AxisAlignedBB box : boxes(layout(state, world, pos), collision)) {
            bounds = bounds == null ? box : bounds.union(box);
        }
        return bounds;
    }

    public static boolean addCollisionBoxes(IBlockState state, World world, BlockPos pos, AxisAlignedBB query,
                                            List<AxisAlignedBB> result) {
        if (!isLegacyWall(state.getBlock())) return false;
        for (AxisAlignedBB box : boxes(layout(state, world, pos), true)) {
            AxisAlignedBB inWorld = box.offset(pos);
            if (query.intersects(inWorld)) result.add(inWorld);
        }
        return true;
    }

    public static RayTraceResult rayTrace(IBlockState state, World world, BlockPos pos, Vec3d start, Vec3d end) {
        RayTraceResult nearest = null;
        for (AxisAlignedBB box : boxes(layout(state, world, pos), false)) {
            RayTraceResult hit = box.offset(pos).calculateIntercept(start, end);
            if (hit != null && (nearest == null || start.squareDistanceTo(hit.hitVec)
                    < start.squareDistanceTo(nearest.hitVec))) {
                nearest = new RayTraceResult(hit.hitVec, hit.sideHit, pos);
            }
        }
        return nearest;
    }
}
