package xy177.farmersfuturedelight.common;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.block.BlockBubbleColumn;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;

import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.function.Supplier;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDBubbleColumnEvents {
    private static final int PACKED_XZ_LIMIT = 1 << 25;
    private static final int PACKED_Y_LIMIT = 1 << 11;
    private static final Map<World, LongSet> PENDING = new WeakHashMap<>();
    private static final Map<WorldServer, Binding> BINDINGS = new IdentityHashMap<>();
    private static final long[] EMPTY_BATCH = new long[0];
    private static final Map<EntityBoat, BoatState> BOATS = new WeakHashMap<>();
    private static final ThreadLocal<PrivateFluidPlacement> PRIVATE_FLUID_PLACEMENT = new ThreadLocal<>();
    private static final ThreadLocal<PrivateNeighborNotify> PRIVATE_NEIGHBOR_NOTIFY = new ThreadLocal<>();

    private FFDBubbleColumnEvents() {
    }

    @SubscribeEvent
    public static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        World world = event.getWorld();
        if (world.isRemote) return;
        BlockPos pos = event.getPos();
        for (PrivateNeighborNotify scope = PRIVATE_NEIGHBOR_NOTIFY.get(); scope != null; scope = scope.parent) {
            if (scope.world == world && scope.pos.equals(pos)) return;
        }
        if (isRelevantChange(world, pos, event.getState())) queue(world, pos);
    }

    /**
     * Wrap one Forge neighbor notification for a position already refreshed during private generation.
     * Only this subscriber skips queuing that position. The original event and result are unchanged.
     */
    public static <T> T withPrivateNeighborNotify(World world, BlockPos pos, Supplier<T> action) {
        PrivateNeighborNotify parent = PRIVATE_NEIGHBOR_NOTIFY.get();
        PRIVATE_NEIGHBOR_NOTIFY.set(new PrivateNeighborNotify(world, pos.toImmutable(), parent));
        try {
            return action.get();
        } finally {
            if (parent == null) PRIVATE_NEIGHBOR_NOTIFY.remove();
            else PRIVATE_NEIGHBOR_NOTIFY.set(parent);
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.PlaceEvent event) {
        if (!event.getWorld().isRemote) {
            queue(event.getWorld(), event.getPos());
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!event.getWorld().isRemote) {
            queue(event.getWorld(), event.getPos());
        }
    }

    @SubscribeEvent
    public static void onFluidPlace(BlockEvent.FluidPlaceBlockEvent event) {
        World world = event.getWorld();
        if (world.isRemote) {
            return;
        }
        for (PrivateFluidPlacement scope = PRIVATE_FLUID_PLACEMENT.get(); scope != null; scope = scope.parent) {
            if (scope.world == world) {
                return;
            }
        }
        queue(world, event.getPos());
        queue(world, event.getLiquidPos());
    }

    /**
     * Runs fluid placement in an unpublished world without registering its fluid placement events
     * in the bubble column queue. After publishing, queue the accepted positions in the live world.
     */
    public static <T> T withPrivateFluidPlacement(World world, Supplier<T> action) {
        PrivateFluidPlacement parent = PRIVATE_FLUID_PLACEMENT.get();
        PRIVATE_FLUID_PLACEMENT.set(new PrivateFluidPlacement(world, parent));
        try {
            return action.get();
        } finally {
            if (parent == null) {
                PRIVATE_FLUID_PLACEMENT.remove();
            } else {
                PRIVATE_FLUID_PLACEMENT.set(parent);
            }
        }
    }

    @SubscribeEvent
    public static void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (!event.world.isRemote) {
            Binding binding = binding(event.world);
            if (binding != null) binding.end();
            else refreshUnbound(event.world);
        }
        tickBoats(event.world);
    }

    private static void refreshUnbound(World world) {
        LongSet pending;
        synchronized (PENDING) {
            pending = PENDING.remove(world);
        }
        if (pending != null) {
            for (LongIterator it = pending.iterator(); it.hasNext(); ) {
                BlockBubbleColumn.refreshFromChange(world, BlockPos.fromLong(it.nextLong()));
            }
        }
    }

    public static Binding bind(WorldServer world, QueueHost host) {
        requireOwner(world);
        Objects.requireNonNull(host, "Bubble column queue host");
        synchronized (PENDING) {
            if (BINDINGS.containsKey(world)) throw new IllegalStateException("Bubble column queue is already bound");
            LongSet pending = PENDING.remove(world);
            Binding binding = new Binding(world, host, pending == null ? new LongLinkedOpenHashSet() : pending);
            BINDINGS.put(world, binding);
            return binding;
        }
    }

    private static Binding binding(World world) {
        if (!(world instanceof WorldServer)) return null;
        synchronized (PENDING) {
            return BINDINGS.get(world);
        }
    }

    public static void refreshPending(WorldServer world, long[] batch) {
        requireOwner(world);
        for (long pos : batch) BlockBubbleColumn.refreshFromChange(world, BlockPos.fromLong(pos));
    }

    private static void requireOwner(WorldServer world) {
        if (!world.isCallingFromMinecraftThread())
            throw new IllegalStateException("Bubble columns require the world thread");
    }

    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        synchronized (PENDING) {
            Binding binding = BINDINGS.remove(event.getWorld());
            if (binding != null) binding.clear();
        }
    }

    public static void touchBoat(EntityBoat boat, boolean drag) {
        if (boat == null || !FFDItems.isBlockRegistered(FFDBlocks.BUBBLE_COLUMN)) {
            return;
        }
        synchronized (BOATS) {
            BoatState state = BOATS.computeIfAbsent(boat, k -> new BoatState());
            state.touched = true;
            state.drag = drag;
            if (!boat.world.isRemote && state.ticks == 0) {
                state.ticks = 60;
            }
        }
    }

    public static void queue(World world, BlockPos pos) {
        if (!FFDItems.isBlockRegistered(FFDBlocks.BUBBLE_COLUMN)
                || pos.getX() < -PACKED_XZ_LIMIT || pos.getX() >= PACKED_XZ_LIMIT
                || pos.getZ() < -PACKED_XZ_LIMIT || pos.getZ() >= PACKED_XZ_LIMIT
                || pos.getY() < -PACKED_Y_LIMIT || pos.getY() >= PACKED_Y_LIMIT) return;
        long packed = pos.toLong();
        Binding binding = binding(world);
        if (binding != null) {
            binding.queue(packed);
            return;
        }
        synchronized (PENDING) {
            PENDING.computeIfAbsent(world, key -> new LongLinkedOpenHashSet()).add(packed);
        }
    }

    public static boolean isRelevant(IBlockState state) {
        return state.getBlock() == FFDBlocks.BUBBLE_COLUMN
            || state.getBlock() == Blocks.SOUL_SAND
                || state.getBlock() == Blocks.MAGMA
                || state.getMaterial() == Material.WATER;
    }

    public static float getBoatBubbleAngle(EntityBoat boat, float partialTicks) {
        synchronized (BOATS) {
            BoatState state = BOATS.get(boat);
            return state == null ? 0.0F
                    : state.anglePrevious + (state.angle - state.anglePrevious) * partialTicks;
        }
    }

    public interface QueueHost {
        /**
         * Called once when a new position enters the next batch.
         */
        void onQueued(WorldServer world, BlockPos pos);

        /**
         * Owns the detached batch. Call refreshPending here to run the ordinary refresh.
         */
        void onEnd(WorldServer world, long[] batch);
    }

    public static final class Binding implements AutoCloseable {
        private final WorldServer world;
        private final QueueHost host;
        private LongSet queued;
        private boolean draining;
        private boolean closed;

        private Binding(WorldServer world, QueueHost host, LongSet queued) {
            this.world = world;
            this.host = host;
            this.queued = queued;
        }

        public long[] pending() {
            requireOpen();
            return queued.toLongArray();
        }

        public void restorePending(long[] positions) {
            requireOpen();
            if (draining) throw new IllegalStateException("Cannot replace the queue during refresh");
            LongSet restored = new LongLinkedOpenHashSet(positions.length);
            for (long position : positions) restored.add(position);
            queued = restored;
        }

        private void queue(long packed) {
            requireOpen();
            if (!queued.add(packed)) return;
            try {
                host.onQueued(world, BlockPos.fromLong(packed));
            } catch (RuntimeException | Error failure) {
                queued.remove(packed);
                throw failure;
            }
        }

        private void end() {
            requireOpen();
            if (draining) return;
            long[] batch = queued.isEmpty() ? EMPTY_BATCH : queued.toLongArray();
            if (batch.length != 0) queued = new LongLinkedOpenHashSet();
            draining = true;
            try {
                host.onEnd(world, batch);
            } finally {
                draining = false;
            }
        }

        private void requireOpen() {
            requireOwner(world);
            if (closed) throw new IllegalStateException("Bubble column queue is closed");
        }

        /**
         * Clear and unbind without transferring pending changes back to the standalone queue.
         */
        public void discard() {
            requireOwner(world);
            synchronized (PENDING) {
                if (closed) return;
                BINDINGS.remove(world);
                clear();
            }
        }

        private void clear() {
            queued.clear();
            closed = true;
        }

        @Override
        public void close() {
            requireOwner(world);
            if (closed) return;
            if (draining) throw new IllegalStateException("Cannot unbind the queue during refresh");
            synchronized (PENDING) {
                BINDINGS.remove(world);
                if (!queued.isEmpty()) PENDING.put(world, queued);
                closed = true;
            }
        }
    }

    public static boolean isRelevantChange(World world, BlockPos pos, IBlockState state) {
        if (isRelevant(state)) return true;
        if (!world.isBlockLoaded(pos)) return false;
        BlockPos above = pos.up();
        if (!world.isOutsideBuildHeight(above) && isRelevant(world.getBlockState(above))) return true;
        BlockPos below = pos.down();
        return !world.isOutsideBuildHeight(below) && isRelevant(world.getBlockState(below));
    }

    public static void tickBoats(World world) {
        synchronized (BOATS) {
            Iterator<Map.Entry<EntityBoat, BoatState>> iterator = BOATS.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<EntityBoat, BoatState> entry = iterator.next();
                EntityBoat boat = entry.getKey();
                BoatState state = entry.getValue();
                if (boat == null || boat.isDead) {
                    iterator.remove();
                    continue;
                }
                if (boat.world != world) {
                    continue;
                }
                if (world.isRemote) {
                    state.anglePrevious = state.angle;
                    state.multiplier = MathHelper.clamp(state.multiplier
                            + (state.touched ? 0.05F : -0.1F), 0.0F, 1.0F);
                    state.angle = 10.0F * MathHelper.sin(0.5F * boat.ticksExisted)
                            * state.multiplier;
                    state.touched = false;
                    if (state.multiplier == 0.0F) {
                        iterator.remove();
                    }
                    continue;
                }
                if (!state.touched) {
                    iterator.remove();
                    continue;
                }
                state.touched = false;
                if (state.ticks > 0) {
                    state.ticks--;
                }
                if (state.ticks == 0) {
                    applyBoatMotion(boat, state.drag);
                    iterator.remove();
                }
            }
        }
    }

    public static void applyBoatMotion(EntityBoat boat, boolean drag) {
        if (drag) {
            boat.motionY -= 0.7D;
            boat.removePassengers();
            return;
        }
        boat.motionY = 0.6D;
    }

    private static final class PrivateNeighborNotify {
        private final World world;
        private final BlockPos pos;
        private final PrivateNeighborNotify parent;

        private PrivateNeighborNotify(World world, BlockPos pos, PrivateNeighborNotify parent) {
            this.world = world;
            this.pos = pos;
            this.parent = parent;
        }
    }

    private static final class PrivateFluidPlacement {
        private final World world;
        private final PrivateFluidPlacement parent;

        private PrivateFluidPlacement(World world, PrivateFluidPlacement parent) {
            this.world = world;
            this.parent = parent;
        }
    }

    private static final class BoatState {
        private int ticks;
        private boolean drag;
        private boolean touched;
        private float multiplier;
        private float angle;
        private float anglePrevious;
    }
}
