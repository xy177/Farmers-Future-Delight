package xy177.farmersfuturedelight.common.tile;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.block.BlockPotentSulfur;
import xy177.farmersfuturedelight.common.network.FFDNetwork;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations.Event;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations.Receiver;
import xy177.farmersfuturedelight.common.vibration.FFDWardenWarning;

import javax.annotation.Nullable;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Per-world admission for the actual bell, sculk and sulfur server ticks.
 */
@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDActiveBlockTicks {
    private static final Map<World, Binding> BINDINGS = new IdentityHashMap<>();

    private FFDActiveBlockTicks() {
    }

    public static boolean allowSulfurSource(World world, BlockPos pos, IBlockState state, SulfurSource source,
                                            @Nullable BlockPos neighbor) {
        Gate gate = gate(world);
        return gate == null || gate.beforeSulfurSource((WorldServer) world,
            new SulfurAction(source, pos, state, neighbor, world.getTotalWorldTime()));
    }

    public static boolean allowVibrationPromotion(WorldServer world, BlockPos receiver, long candidateTick) {
        Gate gate = gate(world);
        return gate == null || gate.allowVibrationPromotion(world, receiver.toImmutable(), candidateTick);
    }

    public static boolean tickPending(TileEntity tile) {
        requireOwner(tile.getWorld());
        if (tile instanceof TileEntityBell) return ((TileEntityBell) tile).tickPending();
        if (tile instanceof TileEntitySculkSensor) return ((TileEntitySculkSensor) tile).tickPending();
        if (tile instanceof TileEntitySculkShrieker) return ((TileEntitySculkShrieker) tile).tickPending();
        if (tile instanceof TileEntityPotentSulfur) return ((TileEntityPotentSulfur) tile).tickPending();
        return false;
    }

    public static void sendVibration(World world, Vec3d origin, BlockPos target, int ticks) {
        Gate gate = gate(world);
        if (gate == null || !gate.deferVibrationParticle((WorldServer) world, origin, target.toImmutable(), ticks)) {
            FFDNetwork.sendVibration(world, origin, target, ticks);
        }
    }

    public static void sendSculkParticles(WorldServer world, BlockPos pos, int effect) {
        Gate gate = gate(world);
        if (gate == null || !gate.deferSculkParticle(world, pos.toImmutable(), effect)) {
            FFDNetwork.sendSculkParticles(world, pos, effect);
        }
    }

    public static Binding bind(WorldServer world, Gate gate) {
        requireOwner(world);
        Binding binding = new Binding(world, Objects.requireNonNull(gate));
        synchronized (BINDINGS) {
            if (BINDINGS.containsKey(world)) throw new IllegalStateException("Active block tick gate already bound");
            BINDINGS.put(world, binding);
        }
        return binding;
    }

    @Nullable
    static Gate gate(World world) {
        if (!(world instanceof WorldServer)) return null;
        synchronized (BINDINGS) {
            Binding bound = BINDINGS.get(world);
            return bound == null ? null : bound.gate;
        }
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        synchronized (BINDINGS) {
            BINDINGS.remove(event.getWorld());
        }
    }

    static void requireOwner(World world) {
        if (!(world instanceof WorldServer) || !((WorldServer) world).isCallingFromMinecraftThread()) {
            throw new IllegalStateException("Active block ticks require the world thread");
        }
    }

    public enum SulfurSource {ADDED, NEIGHBOR, LOAD}

    public enum StepKind {SENSOR, SHRIEKER}

    public interface Gate {
        /**
         * Return false before the native tick changes state or delivers any effects.
         */
        boolean beforeTick(TileEntity tile);

        default void afterTick(TileEntity tile) {
        }

        default boolean beforeSulfurSource(WorldServer world, BlockPos pos, IBlockState state, SulfurSource source) {
            return true;
        }

        default boolean beforeSulfurSource(WorldServer world, SulfurAction action) {
            return beforeSulfurSource(world, action.pos, action.state, action.kind);
        }

        default boolean deferVibrationParticle(WorldServer world, Vec3d origin, BlockPos target, int ticks) {
            return false;
        }

        default boolean deferSculkParticle(WorldServer world, BlockPos pos, int effect) {
            return false;
        }

        /**
         * Read-only answer, also used by planning before a candidate is promoted.
         */
        default boolean allowVibrationPromotion(WorldServer world, BlockPos receiver, long candidateTick) {
            return true;
        }

        default boolean beforeSculkStep(TileEntity tile, Entity source) {
            return true;
        }

        default boolean beforeSculkStep(TileEntity tile, StepAction action, Entity source) {
            return beforeSculkStep(tile, source);
        }

        default void afterSculkStep(TileEntity tile, Entity source) {
        }

        default void afterSculkStep(TileEntity tile, StepAction action, Entity source) {
            afterSculkStep(tile, source);
        }
    }

    public interface ActivitySink {
        default void read(BlockPos pos) {
        }

        default void ray(Vec3d from, Vec3d to) {
        }

        default void entities(AxisAlignedBB bounds) {
        }

        default void write(BlockPos pos, IBlockState state, int flags) {
        }

        default void notify(BlockPos pos, Block source, boolean observers) {
        }

        default void dirty(TileEntity tile) {
        }

        default void emit(Event event, int frequency, Vec3d origin, @Nullable Entity source,
                          @Nullable IBlockState affectedState) {
        }

        default void offer(Receiver receiver, Event event, int frequency, Vec3d origin, UUID sourceId,
                           float distance, long tick) {
        }

        default void potion(EntityLivingBase entity, PotionEffect effect) {
        }

        default void velocity(Entity entity, double motionY, float fallDistance) {
        }

        default void warning(EntityPlayerMP player, int level) {
        }

        /**
         * Possible collision and block-read region of native emergence, before drawing random columns.
         */
        default void emergence(BlockPos origin, AxisAlignedBB bounds) {
        }
    }

    /**
     * One direct step, addressed to its original receiver. No broadcast or receiver discovery.
     */
    public static final class StepAction {
        public final StepKind kind;
        public final BlockPos pos;
        public final ResourceLocation host;
        public final Vec3d origin;
        public final BlockPos originBlock;
        public final long tick;
        public final UUID sourceId;
        @Nullable
        public final UUID warningPlayerId;

        private StepAction(StepKind kind, BlockPos pos, ResourceLocation host, Vec3d origin, BlockPos originBlock,
                           long tick, UUID sourceId, @Nullable UUID warningPlayerId) {
            this.kind = kind;
            this.pos = pos.toImmutable();
            this.host = host;
            this.origin = origin;
            this.originBlock = originBlock.toImmutable();
            this.tick = tick;
            this.sourceId = sourceId;
            this.warningPlayerId = warningPlayerId;
        }

        static StepAction capture(TileEntity tile, Entity source, StepKind kind) {
            World world = tile.getWorld();
            BlockPos pos = tile.getPos();
            EntityPlayerMP warning = kind == StepKind.SHRIEKER ? FFDWardenWarning.player(source) : null;
            UUID warningId = FFDWardenWarning.eligible(warning) && warning.world == world ? warning.getUniqueID() : null;
            ResourceLocation host = Objects.requireNonNull(world.getBlockState(pos).getBlock().getRegistryName());
            return new StepAction(kind, pos, host, source.getPositionVector(), source.getPosition(),
                world.getTotalWorldTime(), source.getUniqueID(), warningId);
        }

        public static StepAction read(NBTTagCompound tag) {
            if (tag.getInteger("Version") != 1 || !tag.hasUniqueId("Source")) {
                throw new IllegalArgumentException("Invalid sculk step action");
            }
            return new StepAction(StepKind.valueOf(tag.getString("Kind")), readPos(tag, "Receiver"),
                new ResourceLocation(tag.getString("Host")),
                new Vec3d(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z")),
                readPos(tag, "OriginBlock"), tag.getLong("Tick"), tag.getUniqueId("Source"),
                tag.hasUniqueId("WarningPlayer") ? tag.getUniqueId("WarningPlayer") : null);
        }

        public static StepAction readCanonical(NBTTagCompound tag) {
            boolean warning = tag.hasKey("WarningPlayerMost") || tag.hasKey("WarningPlayerLeast");
            if (tag.getSize() != (warning ? 13 : 11) || !tag.hasKey("Version", 3)
                || !tag.hasKey("Kind", 8) || !tag.hasKey("Host", 8) || !tag.hasKey("Receiver", 11)
                || !tag.hasKey("OriginBlock", 11) || !tag.hasKey("X", 6) || !tag.hasKey("Y", 6)
                || !tag.hasKey("Z", 6) || !tag.hasKey("Tick", 4)
                || !tag.hasKey("SourceMost", 4) || !tag.hasKey("SourceLeast", 4)
                || warning && (!tag.hasKey("WarningPlayerMost", 4) || !tag.hasKey("WarningPlayerLeast", 4))) {
                throw new IllegalArgumentException("Invalid persisted sculk step");
            }
            StepAction action = read(tag);
            if (!action.host.toString().equals(tag.getString("Host")) || !Double.isFinite(action.origin.x)
                || !Double.isFinite(action.origin.y) || !Double.isFinite(action.origin.z)) {
                throw new IllegalArgumentException("Invalid persisted sculk step");
            }
            return action;
        }

        private static void writePos(NBTTagCompound tag, String key, BlockPos pos) {
            tag.setIntArray(key, new int[]{pos.getX(), pos.getY(), pos.getZ()});
        }

        private static BlockPos readPos(NBTTagCompound tag, String key) {
            int[] coords = tag.getIntArray(key);
            if (coords.length != 3) throw new IllegalArgumentException("Invalid sculk step position " + key);
            return new BlockPos(coords[0], coords[1], coords[2]);
        }

        public boolean plan(WorldServer world, ActivitySink sink) {
            requireOwner(world);
            sink.read(pos);
            TileEntity tile = receiver(world);
            if (tile == null) return false;
            if (tile instanceof TileEntitySculkSensor) {
                ((TileEntitySculkSensor) tile).planStep(this, sink);
                return true;
            }
            EntityPlayerMP player = warningPlayer(world);
            if (warningPlayerId != null && player == null) return false;
            ((TileEntitySculkShrieker) tile).planStep(player, sink);
            return true;
        }

        /**
         * Returns false before delivery when the host or a required warning player is unavailable.
         */
        public boolean apply(WorldServer world) {
            requireOwner(world);
            TileEntity tile = receiver(world);
            if (tile == null) return false;
            if (tile instanceof TileEntitySculkSensor) {
                ((TileEntitySculkSensor) tile).applyStep(this);
                return true;
            }
            EntityPlayerMP player = warningPlayer(world);
            if (warningPlayerId != null && player == null) return false;
            ((TileEntitySculkShrieker) tile).tryShriek(player);
            return true;
        }

        @Nullable
        EntityPlayerMP warningPlayer(WorldServer world) {
            Entity player = warningPlayerId == null ? null : world.getEntityFromUuid(warningPlayerId);
            return player instanceof EntityPlayerMP ? (EntityPlayerMP) player : null;
        }

        @Nullable
        private TileEntity receiver(WorldServer world) {
            if (!world.isBlockLoaded(pos, false) || !host.equals(world.getBlockState(pos).getBlock().getRegistryName())) {
                return null;
            }
            TileEntity tile = world.getTileEntity(pos);
            if (tile == null || tile.isInvalid()) return null;
            boolean matches = kind == StepKind.SENSOR ? tile instanceof TileEntitySculkSensor
                : tile instanceof TileEntitySculkShrieker;
            return matches ? tile : null;
        }

        public NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("Version", 1);
            tag.setString("Kind", kind.name());
            tag.setString("Host", host.toString());
            writePos(tag, "Receiver", pos);
            writePos(tag, "OriginBlock", originBlock);
            tag.setDouble("X", origin.x);
            tag.setDouble("Y", origin.y);
            tag.setDouble("Z", origin.z);
            tag.setLong("Tick", tick);
            tag.setUniqueId("Source", sourceId);
            if (warningPlayerId != null) tag.setUniqueId("WarningPlayer", warningPlayerId);
            return tag;
        }

        /**
         * Compares the fields persisted by {@link #write()}.
         */
        public boolean sameEncoding(StepAction other) {
            return kind == other.kind && pos.equals(other.pos) && host.equals(other.host)
                && origin.x == other.origin.x && origin.y == other.origin.y && origin.z == other.origin.z
                && originBlock.equals(other.originBlock) && tick == other.tick && sourceId.equals(other.sourceId)
                && Objects.equals(warningPlayerId, other.warningPlayerId);
        }
    }

    public static final class SulfurAction {
        public final SulfurSource kind;
        public final BlockPos pos;
        public final IBlockState state;
        @Nullable
        public final BlockPos neighbor;
        public final long tick;

        public SulfurAction(SulfurSource kind, BlockPos pos, IBlockState state, @Nullable BlockPos neighbor, long tick) {
            if (!(state.getBlock() instanceof BlockPotentSulfur)) throw new IllegalArgumentException("Expected sulfur");
            this.kind = Objects.requireNonNull(kind);
            this.pos = pos.toImmutable();
            this.state = state;
            this.neighbor = neighbor == null ? null : neighbor.toImmutable();
            this.tick = tick;
        }

        public boolean plan(WorldServer world, ActivitySink sink) {
            requireOwner(world);
            sink.read(pos);
            if (!matches(world)) return false;
            ((BlockPotentSulfur) state.getBlock()).planSulfurSource(world, this, sink);
            return true;
        }

        /**
         * Executes only this source action. Independent nested callbacks still pass their own gates.
         */
        public boolean apply(WorldServer world) {
            requireOwner(world);
            if (!matches(world)) return false;
            ((BlockPotentSulfur) state.getBlock()).applySulfurSource(world, this);
            return true;
        }

        private boolean matches(WorldServer world) {
            return world.isBlockLoaded(pos, false) && world.getBlockState(pos) == state
                && (kind != SulfurSource.LOAD || world.getTileEntity(pos) instanceof TileEntityPotentSulfur);
        }
    }

    public static final class Binding implements AutoCloseable {
        private final WorldServer world;
        private final Gate gate;

        private Binding(WorldServer world, Gate gate) {
            this.world = world;
            this.gate = gate;
        }

        @Override
        public void close() {
            requireOwner(world);
            synchronized (BINDINGS) {
                BINDINGS.remove(world, this);
            }
        }
    }
}
