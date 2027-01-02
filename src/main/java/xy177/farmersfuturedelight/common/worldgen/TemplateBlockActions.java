package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockGravel;
import net.minecraft.block.BlockSand;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import javax.annotation.Nonnull;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

final class TemplateBlockActions {
    private static final EnumFacing[] HORIZONTAL = EnumFacing.Plane.HORIZONTAL.facings();
    private static final MethodType ADDED = MethodType.methodType(void.class, World.class, BlockPos.class, IBlockState.class);
    private static final MethodType OBSERVED = MethodType.methodType(void.class, IBlockState.class, World.class,
            BlockPos.class, Block.class, BlockPos.class);
    private static final ClassValue<TemplateBlockActions> ACTIONS = new ClassValue<TemplateBlockActions>() {
        @Override
        protected TemplateBlockActions computeValue(@Nonnull Class<?> type) {
            return new TemplateBlockActions(type);
        }
    };

    final boolean added;
    final boolean observes;

    private TemplateBlockActions(Class<?> type) {
        added = overrides(type, ADDED, "onBlockAdded", "func_176213_c");
        observes = overrides(type, OBSERVED, "observedNeighborChange");
    }

    static TemplateBlockActions of(Block block) {
        return ACTIONS.get(block.getClass());
    }

    private static boolean overrides(Class<?> type, MethodType signature, String... names) {
        MethodHandles.Lookup lookup = MethodHandles.lookup();
        for (String name : names) {
            try {
                MethodHandle handle = lookup.findVirtual(type, name, signature);
                return lookup.revealDirect(handle).getDeclaringClass() != Block.class;
            } catch (NoSuchMethodException ignored) {
            } catch (IllegalAccessException inaccessible) {
                return true;
            }
        }
        return true;
    }

    static void put(FFDFeatureBuffer area, BlockPos pos, IBlockState old, IBlockState next, boolean replaceTile, int flags) {
        Block block = next.getBlock();
        if (replaceTile || old.getBlock() != block) {
            area.set(pos, next);
            if (block.getClass() == BlockChest.class) {
                align(area, pos, block);
                for (EnumFacing side : HORIZONTAL) {
                    BlockPos adjacent = pos.offset(side);
                    if (area.getBlockState(adjacent).getBlock() == block) align(area, adjacent, block);
                }
            } else if (block.getClass() == BlockSand.class || block.getClass() == BlockGravel.class) {
                area.effect(FFDFeature.BLOCK_TICK, pos, FFDFeature.blockTickPayload(2, 0));
            } else if (of(block).added) {
                NBTTagCompound data = FFDFeature.notification(block, FFDNotification.ADDED);
                area.effect(FFDFeature.NOTIFY, pos, data);
            }
        } else {
            area.updateHost(pos, next);
        }
        if ((flags & 1) != 0) {
            NBTTagCompound data = FFDFeature.notification(old.getBlock(), FFDNotification.OBSERVERS
                | (next.hasComparatorInputOverride() ? FFDNotification.COMPARATOR : 0));
            area.effect(FFDFeature.NOTIFY, pos, data);
        } else if ((flags & 16) == 0) {
            observers(area, pos, block);
        }
    }

    static void observers(FFDFeatureBuffer area, BlockPos pos, Block changed) {
        BlockPos.MutableBlockPos cursor = area.observerCursor();
        for (EnumFacing side : EnumFacing.VALUES) {
            cursor.setPos(pos.getX() + side.getFrontOffsetX(), pos.getY() + side.getFrontOffsetY(),
                    pos.getZ() + side.getFrontOffsetZ());
            if (!of(area.getBlockState(cursor).getBlock()).observes) continue;
            NBTTagCompound data = FFDFeature.notification(changed, FFDNotification.OBSERVERS_ONLY);
            area.effect(FFDFeature.NOTIFY, pos, data);
            return;
        }
    }

    private static void align(FFDFeatureBuffer area, BlockPos pos, Block chest) {
        if (!orientChest(area, pos, chest)) return;
        NBTTagCompound data = FFDFeature.notification(chest, FFDNotification.OBSERVERS | FFDNotification.COMPARATOR);
        area.effect(FFDFeature.NOTIFY, pos, data);
    }

    static boolean orientChest(FFDFeatureBuffer area, BlockPos pos, Block chest) {
        IBlockState current = area.getBlockState(pos);
        IBlockState north = area.getBlockState(pos.north()), south = area.getBlockState(pos.south());
        IBlockState west = area.getBlockState(pos.west()), east = area.getBlockState(pos.east());
        EnumFacing side = current.getValue(BlockChest.FACING);
        if (north.getBlock() == chest || south.getBlock() == chest) {
            boolean partnerNorth = north.getBlock() == chest;
            BlockPos partner = partnerNorth ? pos.north() : pos.south();
            IBlockState other = partnerNorth ? north : south;
            boolean otherWest = area.getBlockState(partner.west()).isFullBlock();
            boolean otherEast = area.getBlockState(partner.east()).isFullBlock();
            side = other.getValue(BlockChest.FACING) == EnumFacing.WEST ? EnumFacing.WEST : EnumFacing.EAST;
            if ((west.isFullBlock() || otherWest) && !east.isFullBlock() && !otherEast) side = EnumFacing.EAST;
            if ((east.isFullBlock() || otherEast) && !west.isFullBlock() && !otherWest) side = EnumFacing.WEST;
        } else if (west.getBlock() == chest || east.getBlock() == chest) {
            boolean partnerWest = west.getBlock() == chest;
            BlockPos partner = partnerWest ? pos.west() : pos.east();
            IBlockState other = partnerWest ? west : east;
            boolean otherNorth = area.getBlockState(partner.north()).isFullBlock();
            boolean otherSouth = area.getBlockState(partner.south()).isFullBlock();
            side = other.getValue(BlockChest.FACING) == EnumFacing.NORTH ? EnumFacing.NORTH : EnumFacing.SOUTH;
            if ((north.isFullBlock() || otherNorth) && !south.isFullBlock() && !otherSouth) side = EnumFacing.SOUTH;
            if ((south.isFullBlock() || otherSouth) && !north.isFullBlock() && !otherNorth) side = EnumFacing.NORTH;
        }
        if (side == current.getValue(BlockChest.FACING)) return false;
        area.updateHost(pos, current.withProperty(BlockChest.FACING, side));
        return true;
    }
}
