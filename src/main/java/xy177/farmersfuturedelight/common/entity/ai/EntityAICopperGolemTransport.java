package xy177.farmersfuturedelight.common.entity.ai;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.inventory.InventoryLargeChest;
import net.minecraft.item.ItemStack;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.ILockableContainer;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.FakePlayerFactory;
import xy177.farmersfuturedelight.common.block.BlockCopperChest;
import xy177.farmersfuturedelight.common.entity.EntityCopperGolem;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class EntityAICopperGolemTransport extends EntityAIBase {
    private static final int HORIZONTAL_RANGE = 32;
    private static final int VERTICAL_RANGE = 8;
    private static final int RETRY_DELAY = 140;
    private static final int INTERACTION_LENGTH = 60;
    private static final int MEMORY_LENGTH = 6000;
    private static final int STACK_LIMIT = 16;
    private final EntityCopperGolem golem;
    private final Map<BlockPos, Long> visited = new LinkedHashMap<>();
    private final Map<BlockPos, Long> unreachable = new LinkedHashMap<>();
    private BlockPos target;
    private Block targetBlock;
    private Path path;
    private ILockableContainer opened;
    private long searchAfter;
    private long travelDeadline;
    private int interactionTick;
    private boolean pickingUp;

    public EntityAICopperGolemTransport(EntityCopperGolem golem) {
        this.golem = golem;
        setMutexBits(3);
    }

    @Override
    public boolean shouldExecute() {
        World world = golem.world;
        long now = world.getTotalWorldTime();
        if (now < searchAfter || golem.isRiding() || !(world instanceof WorldServer)) return false;
        visited.values().removeIf(expiry -> expiry <= now);
        unreachable.values().removeIf(expiry -> expiry <= now);
        pickingUp = golem.getHeldItemMainhand().isEmpty();
        BlockPos origin = golem.getPosition();
        List<BlockPos> candidates = new ArrayList<>();
        for (int chunkX = (origin.getX() - HORIZONTAL_RANGE) >> 4;
                chunkX <= (origin.getX() + HORIZONTAL_RANGE) >> 4; chunkX++) {
            for (int chunkZ = (origin.getZ() - HORIZONTAL_RANGE) >> 4;
                    chunkZ <= (origin.getZ() + HORIZONTAL_RANGE) >> 4; chunkZ++) {
                Chunk chunk = world.getChunkProvider().getLoadedChunk(chunkX, chunkZ);
                if (chunk == null) continue;
                for (TileEntity tile : chunk.getTileEntityMap().values()) {
                    BlockPos pos = tile.getPos();
                    if (tile instanceof TileEntityChest && !tile.isInvalid()
                            && Math.abs(pos.getY() - origin.getY()) <= VERTICAL_RANGE
                            && Math.abs(pos.getX() - origin.getX()) <= HORIZONTAL_RANGE
                            && Math.abs(pos.getZ() - origin.getZ()) <= HORIZONTAL_RANGE
                            && !visited.containsKey(pos) && !unreachable.containsKey(pos)
                            && isTargetType(world.getBlockState(pos).getBlock())) candidates.add(pos);
                }
            }
        }
        candidates.sort(Comparator.comparingDouble(this::distanceSquared));
        for (BlockPos pos : candidates) {
            ILockableContainer chest = getContainer(pos);
            if (chest == null) continue;
            AxisAlignedBB body = golem.getEntityBoundingBox();
            boolean inReach = canReach(pos, body, interactionRange());
            path = inReach ? null : findPath(pos);
            if (inReach || path != null) {
                target = pos;
                targetBlock = world.getBlockState(pos).getBlock();
                return true;
            }
            remember(unreachable, pos, now, 50);
        }
        searchAfter = now + RETRY_DELAY;
        return false;
    }

    @Override
    public void startExecuting() {
        travelDeadline = golem.world.getTotalWorldTime() + 600L;
        if (path != null) golem.getNavigator().setPath(path, 1.0D);
    }

    @Override
    public boolean shouldContinueExecuting() {
        return target != null && golem.world.isBlockLoaded(target) && !golem.isRiding()
                && golem.world.getBlockState(target).getBlock() == targetBlock
                && interactionTick < INTERACTION_LENGTH && golem.world.getTotalWorldTime() < travelDeadline
                && pickingUp == golem.getHeldItemMainhand().isEmpty()
                && (interactionTick == 0 || withinRange(target, golem.getEntityBoundingBox(), 2.0D));
    }

    @Override
    public void updateTask() {
        golem.getLookHelper().setLookPosition(target.getX() + 0.5D, target.getY() + 0.5D,
                target.getZ() + 0.5D, golem.getHorizontalFaceSpeed(), golem.getVerticalFaceSpeed());
        if (interactionTick == 0) {
            if (!canReach(target, golem.getEntityBoundingBox(), interactionRange())) {
                if (golem.getNavigator().noPath()) abandon();
                return;
            }
            ILockableContainer chest = getContainer(target);
            if (chest == null) {
                abandon();
                return;
            }
            golem.getNavigator().clearPath();
            golem.motionX = 0.0D;
            golem.motionZ = 0.0D;
            if (hasAnotherGolemAtChest(chest)) {
                return;
            }
            opened = chest;
            chest.openInventory(FakePlayerFactory.getMinecraft((WorldServer) golem.world));
            ItemStack carried = golem.getHeldItemMainhand();
            golem.setAction(pickingUp ? (chest.isEmpty() ? EntityCopperGolem.GET_NO_ITEM : EntityCopperGolem.GET_ITEM)
                    : (acceptsItem(chest, carried) ? EntityCopperGolem.DROP_ITEM : EntityCopperGolem.DROP_NO_ITEM));
        }
        if (++interactionTick == 9) {
            SoundEvent sound;
            switch (golem.getAction()) {
                case EntityCopperGolem.GET_ITEM: sound = FFDSounds.COPPER_GOLEM_NO_ITEM_GET; break;
                case EntityCopperGolem.DROP_ITEM: sound = FFDSounds.COPPER_GOLEM_ITEM_DROP; break;
                case EntityCopperGolem.DROP_NO_ITEM: sound = FFDSounds.COPPER_GOLEM_ITEM_NO_DROP; break;
                default: sound = FFDSounds.COPPER_GOLEM_NO_ITEM_NO_GET;
            }
            golem.playSound(sound, 1.0F, 1.0F);
        } else if (interactionTick == INTERACTION_LENGTH) {
            ILockableContainer chest = getContainer(target);
            closeChest();
            if (chest != null) finishInteraction(chest);
            golem.setAction(EntityCopperGolem.IDLE);
        }
    }

    public boolean hasAnotherGolemAtChest(ILockableContainer chest) {
        for (EntityCopperGolem other : golem.world.getEntitiesWithinAABB(EntityCopperGolem.class,
                golem.getEntityBoundingBox().grow(7.0D), entity -> entity != golem && entity.isEntityAlive())) {
            EntityAICopperGolemTransport task = other.getTransportTask();
            if (task.opened == null) continue;
            if (target.equals(task.target)) return true;
            TileEntity part = golem.world.getTileEntity(task.target);
            if (chest instanceof InventoryLargeChest && part instanceof TileEntityChest
                    && ((InventoryLargeChest) chest).isPartOfLargeChest((TileEntityChest) part)) return true;
        }
        return false;
    }

    public boolean hasOpened(TileEntityChest chest) {
        return opened == chest || opened instanceof InventoryLargeChest
                && ((InventoryLargeChest) opened).isPartOfLargeChest(chest);
    }

    public void finishInteraction(ILockableContainer chest) {
        if (pickingUp) {
            golem.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, takeFirstStack(chest));
        } else {
            ItemStack carried = golem.getHeldItemMainhand();
            if (acceptsItem(chest, carried)) {
                golem.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, deposit(chest, carried));
            }
        }
        if (pickingUp != golem.getHeldItemMainhand().isEmpty()) {
            visited.clear();
            unreachable.clear();
        } else {
            long now = golem.world.getTotalWorldTime();
            remember(visited, target, now, 10);
            if (chest instanceof InventoryLargeChest) {
                for (EnumFacing side : EnumFacing.Plane.HORIZONTAL) {
                    BlockPos neighbor = target.offset(side);
                    TileEntity part = golem.world.getTileEntity(neighbor);
                    if (part instanceof TileEntityChest
                            && ((InventoryLargeChest) chest).isPartOfLargeChest((TileEntityChest) part)) {
                        remember(visited, neighbor, now, 10);
                    }
                }
            }
        }
    }

    public static ItemStack takeFirstStack(ILockableContainer chest) {
        for (int slot = 0; slot < chest.getSizeInventory(); slot++) {
            if (!chest.getStackInSlot(slot).isEmpty()) {
                ItemStack taken = chest.decrStackSize(slot, STACK_LIMIT);
                chest.markDirty();
                return taken;
            }
        }
        return ItemStack.EMPTY;
    }

    public static boolean acceptsItem(ILockableContainer chest, ItemStack carried) {
        if (chest.isEmpty()) return true;
        for (int slot = 0; slot < chest.getSizeInventory(); slot++) {
            if (chest.getStackInSlot(slot).getItem() == carried.getItem()) return true;
        }
        return false;
    }

    public static ItemStack deposit(ILockableContainer chest, ItemStack carried) {
        ItemStack remaining = carried.copy();
        for (int slot = 0; slot < chest.getSizeInventory() && !remaining.isEmpty(); slot++) {
            ItemStack existing = chest.getStackInSlot(slot);
            if (existing.isEmpty()) {
                chest.setInventorySlotContents(slot, remaining);
                remaining = ItemStack.EMPTY;
            } else if (ItemStack.areItemsEqual(existing, remaining) && ItemStack.areItemStackTagsEqual(existing, remaining)) {
                int space = Math.min(existing.getMaxStackSize(), chest.getInventoryStackLimit()) - existing.getCount();
                int amount = Math.min(space, remaining.getCount());
                if (amount <= 0) continue;
                existing.grow(amount);
                remaining.shrink(amount);
                chest.setInventorySlotContents(slot, existing);
            }
        }
        chest.markDirty();
        return remaining.isEmpty() ? ItemStack.EMPTY : remaining;
    }

    public boolean isTargetType(Block block) {
        return pickingUp ? block instanceof BlockCopperChest : block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST;
    }

    @Nullable
    public ILockableContainer getContainer(BlockPos pos) {
        Block block = golem.world.getBlockState(pos).getBlock();
        if (!isTargetType(block)) return null;
        ILockableContainer chest = ((BlockChest) block).getLockableContainer(golem.world, pos);
        return chest != null && !chest.isLocked() ? chest : null;
    }

    @Nullable
    public Path findPath(BlockPos pos) {
        Path candidate = golem.getNavigator().getPathToPos(pos);
        if (candidate == null) return null;
        PathPoint end = candidate.getFinalPathPoint();
        if (end == null) return null;
        int last = candidate.getCurrentPathLength() - 1;
        if (last > 0 && end.x == pos.getX() && end.z == pos.getZ() && end.y == pos.getY() + 1
                && canReachFrom(pos, candidate.getPathPointFromIndex(last - 1))) {
            candidate.setCurrentPathLength(last);
            return candidate;
        }
        return canReachFrom(pos, end) ? candidate : null;
    }

    public boolean canReachFrom(BlockPos pos, PathPoint end) {
        AxisAlignedBB arrival = golem.getEntityBoundingBox().offset(
                end.x + 0.5D - golem.posX, end.y - golem.posY, end.z + 0.5D - golem.posZ);
        return canReach(pos, arrival, interactionRange());
    }

    public boolean isWalkingToChest() {
        return target != null && interactionTick == 0 && !golem.getNavigator().noPath();
    }

    public double interactionRange() {
        Path current = golem.getNavigator().getPath();
        if (current == null) return 0.5D;
        if (current.isFinished()) return 1.0D;
        if (target == null || current.getCurrentPathIndex() != current.getCurrentPathLength() - 1) return 0.5D;
        PathPoint end = current.getFinalPathPoint();
        double tolerance = 0.75D - golem.width * 0.5D;
        boolean arrived = Math.abs(golem.posX - (end.x + 0.5D)) < tolerance
                && Math.abs(golem.posZ - (end.z + 0.5D)) < tolerance && Math.abs(golem.posY - end.y) < 1.0D;
        return arrived ? 1.0D : 0.5D;
    }

    public double distanceSquared(BlockPos pos) {
        return golem.getDistanceSqToCenter(pos);
    }

    public boolean withinRange(BlockPos pos, AxisAlignedBB body, double range) {
        AxisAlignedBB box = golem.world.getBlockState(pos).getCollisionBoundingBox(golem.world, pos);
        return box != null && box.offset(pos).grow(range, 0.5D, range).intersects(body);
    }

    public boolean canReach(BlockPos pos, AxisAlignedBB body, double range) {
        if (!withinRange(pos, body, range)) return false;
        Vec3d origin = new Vec3d((body.minX + body.maxX) * 0.5D,
                (body.minY + body.maxY) * 0.5D, (body.minZ + body.maxZ) * 0.5D);
        Vec3d center = new Vec3d(pos).addVector(0.5D, 0.5D, 0.5D);
        for (EnumFacing side : EnumFacing.values()) {
            Vec3d face = center.addVector(side.getFrontOffsetX() * 0.5D, side.getFrontOffsetY() * 0.5D,
                    side.getFrontOffsetZ() * 0.5D);
            RayTraceResult hit = golem.world.rayTraceBlocks(origin, face, false, true, false);
            if (hit != null && pos.equals(hit.getBlockPos())) return true;
        }
        return false;
    }

    public void abandon() {
        remember(unreachable, target, golem.world.getTotalWorldTime(), 50);
        target = null;
    }

    public static void remember(Map<BlockPos, Long> memory, BlockPos pos, long now, int limit) {
        memory.put(pos, now + MEMORY_LENGTH);
        if (memory.size() > limit) {
            Iterator<BlockPos> iterator = memory.keySet().iterator();
            iterator.next();
            iterator.remove();
        }
    }

    public void closeChest() {
        if (opened != null) {
            opened.closeInventory(FakePlayerFactory.getMinecraft((WorldServer) golem.world));
            opened = null;
        }
    }

    @Override
    public void resetTask() {
        closeChest();
        golem.getNavigator().clearPath();
        golem.setAction(EntityCopperGolem.IDLE);
        interactionTick = 0;
        target = null;
        path = null;
        searchAfter = golem.world.getTotalWorldTime() + 1L;
    }
}
