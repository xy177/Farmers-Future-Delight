package xy177.farmersfuturedelight.common.vibration;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.scoreboard.Team;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.VibrationBlocks;
import xy177.farmersfuturedelight.common.advancement.FFDAdvancements;
import xy177.farmersfuturedelight.common.entity.EntityWarden;
import xy177.farmersfuturedelight.common.tile.TileEntitySculkShrieker;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDVibrations {
    private static final int RADIUS = 16;
    private static final Map<World, Long2ObjectMap<Set<Receiver>>> RECEIVERS = new Reference2ObjectOpenHashMap<>();
    private static final Map<WorldServer, Binding> BINDINGS = Collections.synchronizedMap(new Reference2ObjectOpenHashMap<>());
    private static final ThreadLocal<Scope> SCOPES = new ThreadLocal<>();

    private FFDVibrations() {
    }

    /**
     * Read-only candidates in native chunk and listener order. Contains live owner-thread references.
     */
    public static List<TrackedReceiver> trackedReceivers(WorldServer world, Vec3d origin) {
        requireOwner(world);
        Long2ObjectMap<Set<Receiver>> chunks = RECEIVERS.get(world);
        if (chunks == null) return Collections.emptyList();
        BlockPos block = new BlockPos(origin);
        List<TrackedReceiver> result = new ArrayList<>();
        for (int x = (block.getX() - RADIUS) >> 4; x <= (block.getX() + RADIUS) >> 4; x++) {
            for (int z = (block.getZ() - RADIUS) >> 4; z <= (block.getZ() + RADIUS) >> 4; z++) {
                Set<Receiver> receivers = chunks.get(ChunkPos.asLong(x, z));
                if (receivers != null) {
                    for (Receiver receiver : receivers) result.add(new TrackedReceiver(receiver));
                }
            }
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * Plans the read domain before dispatch. Calibration power and occlusion are still evaluated
     * by dispatch, after the owner has admitted the relevant columns.
     */
    public static List<TrackedReceiver> trackedReceivers(WorldServer world, Event event, int frequency,
                                                         Vec3d origin, @Nullable Entity source, @Nullable IBlockState affectedState) {
        requireOwner(world);
        Emission emission = Emission.capture(event, frequency, origin, world.getTotalWorldTime(), source, affectedState)
                                    .freeze(world, source);
        return trackedReceivers(world, emission, source);
    }

    /**
     * Matches replay's source decisions. Calibration and occlusion are still evaluated only on delivery.
     */
    public static List<TrackedReceiver> trackedReceivers(WorldServer world, Emission emission, @Nullable Entity source) {
        return trackedReceivers(world, emission, source, null);
    }

    public static List<TrackedReceiver> trackedReceivers(WorldServer world, Emission emission,
                                                         @Nullable Entity source,
                                                         @Nullable Set<ReceiverKey> retained) {
        requireOwner(world);
        if (retained != null && retained.isEmpty()) return Collections.emptyList();
        if (emission.suppressed) return Collections.emptyList();
        source = resolveSource(world, emission, source);
        if (!emission.frozen && emission.sourceId != null && source == null) {
            throw new IllegalStateException("Missing vibration source " + emission.sourceId);
        }
        emission = emission.freeze(world, source);
        Long2ObjectMap<Set<Receiver>> chunks = RECEIVERS.get(world);
        if (chunks == null || emission.suppressed) return Collections.emptyList();
        BlockPos block = new BlockPos(emission.origin);
        List<TrackedReceiver> result = new ArrayList<>();
        for (int x = (block.getX() - RADIUS) >> 4; x <= (block.getX() + RADIUS) >> 4; x++) {
            for (int z = (block.getZ() - RADIUS) >> 4; z <= (block.getZ() + RADIUS) >> 4; z++) {
                Set<Receiver> receivers = chunks.get(ChunkPos.asLong(x, z));
                if (receivers == null) continue;
                for (Receiver receiver : receivers) {
                    if (retained != null && !retained.contains(receiver.key())) continue;
                    BlockPos pos = receiver.vibrationPosition();
                    int radius = receiver.vibrationRadius();
                    if (emission.avoidPlayerId != null) {
                        if (pos.distanceSq(block) <= radius * radius && receiver.canTriggerAvoidVibration()) {
                            return Collections.singletonList(new TrackedReceiver(receiver, pos, false, false));
                        }
                    } else if (receiver.vibrationLocation().squareDistanceTo(emission.origin) <= radius * radius
                        && couldAccept(receiver, emission, block, source)) {
                        result.add(new TrackedReceiver(receiver, pos, true, !pos.equals(block)));
                    }
                }
            }
        }
        return Collections.unmodifiableList(result);
    }

    @Nullable
    public static TrackedReceiver trackedReceiver(WorldServer world, ReceiverKey key) {
        requireOwner(world);
        Long2ObjectMap<Set<Receiver>> chunks = RECEIVERS.get(world);
        if (chunks == null) return null;
        for (Set<Receiver> receivers : chunks.values()) {
            for (Receiver receiver : receivers) {
                if (key.equals(receiver.key())) return new TrackedReceiver(receiver);
            }
        }
        return null;
    }

    private static boolean couldAccept(Receiver receiver, Emission emission, BlockPos origin, @Nullable Entity source) {
        if (receiver instanceof TileEntitySculkShrieker) {
            return ((TileEntitySculkShrieker) receiver).acceptsPrepared(emission.event, emission.warningPlayerId != null);
        }
        if (receiver instanceof EntityWarden) {
            return ((EntityWarden) receiver).acceptsPrepared(emission, origin);
        }
        return receiver.couldAcceptAt(emission.event, emission.frequency, origin, source, emission.tick);
    }

    /**
     * The observer may record or reserve state and must leave the receivers and tick unchanged.
     */
    public static <T> T withOfferObserver(WorldServer world, OfferObserver observer, Supplier<T> action) {
        requireOwner(world);
        return withScope(world, null, Objects.requireNonNull(observer), null, action);
    }

    public static Binding bind(WorldServer world, DispatchGate gate) {
        requireOwner(world);
        Binding binding = new Binding(world, Objects.requireNonNull(gate));
        if (BINDINGS.putIfAbsent(world, binding) != null)
            throw new IllegalStateException("Vibration gate already bound");
        return binding;
    }

    public static <T> T withDispatchGate(WorldServer world, DispatchGate gate, Supplier<T> action) {
        requireOwner(world);
        return withScope(world, null, null, Objects.requireNonNull(gate), action);
    }

    /**
     * Diverts private emissions before the receiver lookup, even when the private world tracks none.
     */
    public static <T> T withCapture(World world, Consumer<Emission> capture, Supplier<T> action) {
        return withScope(world, Objects.requireNonNull(capture), null, null, action);
    }

    private static <T> T withScope(World world, @Nullable Consumer<Emission> capture,
                                   @Nullable OfferObserver observer, @Nullable DispatchGate gate, Supplier<T> action) {
        Scope parent = SCOPES.get();
        Scope outer = scope(world);
        if (outer != null) {
            if (capture == null) capture = outer.capture;
            if (observer == null) observer = outer.observer;
            if (gate == null) gate = outer.gate;
        }
        SCOPES.set(new Scope(world, capture, observer, gate, parent));
        try {
            return action.get();
        } finally {
            if (parent == null) SCOPES.remove();
            else SCOPES.set(parent);
        }
    }

    private static void requireOwner(WorldServer world) {
        if (!world.isCallingFromMinecraftThread())
            throw new IllegalStateException("Vibrations require the world thread");
    }

    @Nullable
    private static Scope scope(World world) {
        for (Scope scope = SCOPES.get(); scope != null; scope = scope.parent) {
            if (scope.world == world) return scope;
        }
        return null;
    }

    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        World world = event.getWorld();
        if (world.isRemote) return;
        RECEIVERS.remove(world);
        BINDINGS.remove(world);
    }

    public static boolean handlesEmissions(World world) {
        if (world.isRemote) return false;
        Scope scope = scope(world);
        return (scope != null && (scope.capture != null || scope.gate != null))
                || BINDINGS.containsKey((WorldServer) world) || hasReceivers(world);
    }

    public static void emit(World world, Event event, BlockPos pos, @Nullable Entity source,
                            @Nullable IBlockState affectedState) {
        if (handlesEmissions(world)) {
            emit(world, event, center(pos), source, affectedState);
        }
    }

    /**
     * Timestamp of one explicit source action; nested emissions still read the world clock.
     */
    public static void emitAt(World world, Event event, BlockPos pos, @Nullable Entity source,
                              @Nullable IBlockState affectedState, long tick) {
        if (event != Event.RESONATE && handlesEmissions(world)) {
            dispatchAt(world, event, event.frequency, center(pos), source, affectedState, tick);
        }
    }

    public static void dispatch(World world, Event event, int frequency, Vec3d origin, @Nullable Entity source,
                                @Nullable IBlockState affectedState) {
        if (world.isRemote) return;
        dispatchAt(world, event, frequency, origin, source, affectedState, world.getTotalWorldTime());
    }

    private static void dispatchAt(World world, Event event, int frequency, Vec3d origin, @Nullable Entity source,
                                   @Nullable IBlockState affectedState, long tick) {
        Scope scope = scope(world);
        if (scope != null && scope.capture != null) {
            scope.capture.accept(Emission.capture(event, frequency, origin, tick, source, affectedState));
            return;
        }
        Binding bound = BINDINGS.get((WorldServer) world);
        DispatchGate gate = scope != null && scope.gate != null ? scope.gate : bound == null ? null : bound.gate;
        if (gate != null) {
            Emission emission = Emission.capture(event, frequency, origin, tick, source, affectedState).freeze(world, source);
            if (gate.defer(emission, source)) return;
        }
        Long2ObjectMap<Set<Receiver>> chunks = RECEIVERS.get(world);
        if (chunks == null) return;
        OfferObserver observer = scope == null ? null : scope.observer;
        EntityPlayerMP avoiding = null;
        if (ignoresSneaking(event, source)) {
            avoiding = avoidingPlayer(source);
            if (avoiding == null) return;
        } else if (dampens(affectedState)) return;
        deliver((WorldServer) world, chunks, event, frequency, origin, source, tick, avoiding, observer, null, null, null);
    }

    /**
     * Delivers one admitted emission without entering either dispatch gate. Other emissions from callbacks still
     * use their normal gates. Native receivers retain a frozen source UUID even after entity unload.
     * Returns false before delivery if a required advancement or warning player is unavailable.
     */
    public static boolean replay(WorldServer world, Emission emission, @Nullable Entity source) {
        return replay(world, emission, source, null);
    }

    public static boolean replay(WorldServer world, Emission emission, @Nullable Entity source,
                                 @Nullable Set<ReceiverKey> retained) {
        requireOwner(world);
        if (emission.suppressed) return true;
        if (retained != null && retained.isEmpty()) return true;
        source = resolveSource(world, emission, source);
        if (!emission.frozen && emission.sourceId != null && source == null) return false;
        emission = emission.freeze(world, source);
        Long2ObjectMap<Set<Receiver>> chunks = RECEIVERS.get(world);
        if (emission.suppressed || chunks == null) return true;
        EntityPlayerMP avoiding = resolvePlayer(world, emission.avoidPlayerId);
        EntityPlayerMP warning = resolvePlayer(world, emission.warningPlayerId);
        if ((emission.avoidPlayerId != null && avoiding == null)
            || (emission.warningPlayerId != null && warning == null)) return false;
        Scope scope = scope(world);
        deliver(world, chunks, emission.event, emission.frequency, emission.origin, source, emission.tick,
            avoiding, scope == null ? null : scope.observer, emission, warning, retained);
        return true;
    }

    @Nullable
    private static Entity resolveSource(WorldServer world, Emission emission, @Nullable Entity source) {
        if (source != null && (source.world != world || !source.getUniqueID().equals(emission.sourceId))) {
            throw new IllegalArgumentException("Vibration source does not match emission");
        }
        return source != null || emission.sourceId == null ? source : world.getEntityFromUuid(emission.sourceId);
    }

    @Nullable
    private static EntityPlayerMP resolvePlayer(WorldServer world, @Nullable UUID id) {
        Entity entity = id == null ? null : world.getEntityFromUuid(id);
        return entity instanceof EntityPlayerMP ? (EntityPlayerMP) entity : null;
    }

    private static void deliver(WorldServer world, Long2ObjectMap<Set<Receiver>> chunks, Event event, int frequency,
                                Vec3d origin, @Nullable Entity source, long tick, @Nullable EntityPlayerMP avoiding,
                                @Nullable OfferObserver observer, @Nullable Emission prepared,
                                @Nullable EntityPlayerMP warning, @Nullable Set<ReceiverKey> retained) {
        BlockPos originBlock = new BlockPos(origin);
        int minChunkX = (originBlock.getX() - RADIUS) >> 4;
        int minChunkZ = (originBlock.getZ() - RADIUS) >> 4;
        int maxChunkX = (originBlock.getX() + RADIUS) >> 4;
        int maxChunkZ = (originBlock.getZ() + RADIUS) >> 4;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                Set<Receiver> receivers = chunks.get(ChunkPos.asLong(chunkX, chunkZ));
                if (receivers == null) continue;
                for (Receiver receiver : receivers) {
                    if (retained != null && !retained.contains(receiver.key())) continue;
                    BlockPos pos = receiver.vibrationPosition();
                    int radius = receiver.vibrationRadius();
                    if (avoiding != null) {
                        if (pos.distanceSq(originBlock) <= radius * radius && receiver.canTriggerAvoidVibration()) {
                            if (observer != null) observer.beforeAvoidVibration(avoiding);
                            FFDAdvancements.AVOID_VIBRATION.trigger(avoiding);
                            return;
                        }
                        continue;
                    }
                    double distance = receiver.vibrationLocation().squareDistanceTo(origin);
                    if (distance > radius * radius) continue;
                    boolean preparedShrieker = prepared != null && receiver instanceof TileEntitySculkShrieker;
                    boolean accepts;
                    if (prepared == null) {
                        accepts = receiver.accepts(event, frequency, originBlock, source);
                    } else if (preparedShrieker) {
                        accepts = ((TileEntitySculkShrieker) receiver).acceptsPrepared(event, warning != null);
                    } else if (receiver instanceof EntityWarden) {
                        accepts = ((EntityWarden) receiver).acceptsPrepared(prepared, originBlock);
                    } else {
                        accepts = receiver.acceptsAt(event, frequency, originBlock, source, tick);
                    }
                    if (accepts && !occluded(world, originBlock, pos)) {
                        if (observer != null) observer.beforeOffer(receiver);
                        float range = (float) Math.sqrt(distance);
                        if (prepared != null && !preparedShrieker) receiver.offerPrepared(prepared, source, range);
                        else receiver.offer(event, frequency, origin, preparedShrieker ? warning : source, range, tick);
                        if (observer != null) observer.afterOffer(receiver, receiver instanceof PersistentReceiver
                            ? ((PersistentReceiver) receiver).vibrationState() : null);
                    }
                }
            }
        }
    }

    public static void track(World world, Receiver receiver) {
        if (world.isRemote) return;
        BlockPos pos = receiver.vibrationPosition();
        Long2ObjectMap<Set<Receiver>> chunks = RECEIVERS.computeIfAbsent(world, ignored -> new Long2ObjectOpenHashMap<>());
        chunks.computeIfAbsent(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4),
                ignored -> Collections.newSetFromMap(new IdentityHashMap<>())).add(receiver);
    }

    public static void untrack(World world, Receiver receiver) {
        untrack(world, receiver, receiver.vibrationPosition());
    }

    public static void untrack(World world, Receiver receiver, BlockPos registeredPosition) {
        Long2ObjectMap<Set<Receiver>> chunks = RECEIVERS.get(world);
        if (chunks == null) return;
        long key = ChunkPos.asLong(registeredPosition.getX() >> 4, registeredPosition.getZ() >> 4);
        Set<Receiver> listeners = chunks.get(key);
        if (listeners != null && listeners.remove(receiver) && listeners.isEmpty()) {
            chunks.remove(key);
            if (chunks.isEmpty()) RECEIVERS.remove(world);
        }
    }

    private static boolean ignoresSneaking(Event event, @Nullable Entity source) {
        return source != null && event.ignoreSneaking() && source.isSneaking();
    }

    public static boolean hasReceivers(World world) {
        return !world.isRemote && RECEIVERS.containsKey(world);
    }

    @Nullable
    private static EntityPlayerMP avoidingPlayer(@Nullable Entity source) {
        if (!(source instanceof EntityPlayerMP)) return null;
        EntityPlayerMP player = (EntityPlayerMP) source;
        return !player.isSpectator() && FFDAdvancements.AVOID_VIBRATION.hasListeners(player) ? player : null;
    }

    public static boolean occludesVibration(Block block) {
        return VibrationBlocks.occludes(block);
    }

    public enum Event {
        STEP(1, true), SWIM(1, true), FLAP(1),
        PROJECTILE_LAND(2), HIT_GROUND(2, true), SPLASH(2), BOUNCE(2),
        ITEM_INTERACT_FINISH(3, true), PROJECTILE_SHOOT(3, true), INSTRUMENT_PLAY(3),
        ENTITY_ACTION(4), ELYTRA_GLIDE(4), UNEQUIP(4),
        ENTITY_DISMOUNT(5), EQUIP(5), ENTITY_INTERACT(6), SHEAR(6), ENTITY_MOUNT(6),
        ENTITY_DAMAGE(7), DRINK(8), EAT(8), CONTAINER_CLOSE(9), BLOCK_CLOSE(9),
        BLOCK_DEACTIVATE(9), BLOCK_DETACH(9), CONTAINER_OPEN(10), BLOCK_OPEN(10),
        BLOCK_ACTIVATE(10), BLOCK_ATTACH(10), PRIME_FUSE(10), NOTE_BLOCK_PLAY(10),
        BLOCK_CHANGE(11), BLOCK_DESTROY(12), FLUID_PICKUP(12), BLOCK_PLACE(13), FLUID_PLACE(13),
        ENTITY_PLACE(14), LIGHTNING_STRIKE(14), TELEPORT(14), ENTITY_DIE(15), EXPLODE(15),
        RESONATE(0), SENSOR_CLICK(0), SHRIEK(0);

        private final int frequency;
        private final boolean ignoreSneaking;

        Event(int frequency) {
            this(frequency, false);
        }

        Event(int frequency, boolean ignoreSneaking) {
            this.frequency = frequency;
            this.ignoreSneaking = ignoreSneaking;
        }

        public int frequency() {
            return frequency;
        }

        public boolean ignoreSneaking() {
            return ignoreSneaking;
        }
    }

    public static void emit(World world, Event event, Vec3d origin, @Nullable Entity source,
                            @Nullable IBlockState affectedState) {
        if (event != Event.RESONATE) dispatch(world, event, event.frequency, origin, source, affectedState);
    }

    public static void resonate(World world, BlockPos pos, int frequency, @Nullable Entity source) {
        dispatch(world, Event.RESONATE, frequency, center(pos), source, null);
    }

    public interface Receiver {
        BlockPos vibrationPosition();

        default Vec3d vibrationLocation() {
            return center(vibrationPosition());
        }

        int vibrationRadius();

        @Nullable
        default EnumFacing vibrationCalibrationBack() {
            return null;
        }

        default boolean canTriggerAvoidVibration() {
            return false;
        }

        boolean accepts(Event event, int frequency, BlockPos origin, @Nullable Entity source);

        /**
         * Pure prerequisites for reach planning, without redstone sampling or ray tests.
         */
        default boolean couldAccept(Event event, int frequency, BlockPos origin, @Nullable Entity source) {
            return true;
        }

        default boolean acceptsAt(Event event, int frequency, BlockPos origin, @Nullable Entity source, long tick) {
            return accepts(event, frequency, origin, source);
        }

        default boolean couldAcceptAt(Event event, int frequency, BlockPos origin, @Nullable Entity source, long tick) {
            return couldAccept(event, frequency, origin, source);
        }

        void offer(Event event, int frequency, Vec3d origin, @Nullable Entity source, float distance, long tick);

        default ReceiverKey key() {
            return ReceiverKey.from(this);
        }

        default void offerPrepared(Emission emission, @Nullable Entity source, float distance) {
            offer(emission.event, emission.frequency, emission.origin, source, distance, emission.tick);
        }
    }

    public interface PersistentReceiver extends Receiver {
        NBTTagCompound vibrationState();

        void restoreVibrationState(NBTTagCompound state);
    }

    public interface IdentityReceiver {
        UUID getReceiverIdentity();
    }

    public interface OfferObserver {
        void beforeOffer(Receiver receiver);

        /**
         * Copied receiver state after the native offer. Null indicates a receiver without a snapshot API.
         */
        void afterOffer(Receiver receiver, @Nullable NBTTagCompound after);

        default void beforeAvoidVibration(EntityPlayerMP player) {
        }
    }

    @FunctionalInterface
    public interface DispatchGate {
        /**
         * Return true to take delivery ownership before any native receiver processing.
         */
        boolean defer(Emission emission, @Nullable Entity source);
    }

    public static final class ReceiverKey {
        private static final int ENTITY = 1;
        private static final int TILE = 2;
        private final int kind;
        private final UUID identity;
        @Nullable
        private final BlockPos position;
        private final String type;

        private ReceiverKey(int kind, UUID identity, @Nullable BlockPos position, String type) {
            this.kind = kind;
            this.identity = Objects.requireNonNull(identity);
            this.position = position == null ? null : position.toImmutable();
            this.type = Objects.requireNonNull(type);
        }

        public static ReceiverKey entity(UUID id, String type) {
            return new ReceiverKey(ENTITY, id, null, type);
        }

        public static ReceiverKey tile(BlockPos pos, UUID id, String type) {
            return new ReceiverKey(TILE, id, pos, type);
        }

        private static ReceiverKey from(Receiver receiver) {
            if (receiver instanceof Entity) {
                Entity entity = (Entity) receiver;
                return entity(entity.getUniqueID(), entity.getClass().getName());
            }
            if (receiver instanceof TileEntity) {
                TileEntity tile = (TileEntity) receiver;
                if (!(tile instanceof IdentityReceiver)) {
                    throw new IllegalArgumentException("Tile receiver has no persistent identity");
                }
                return tile(tile.getPos(), ((IdentityReceiver) tile).getReceiverIdentity(), tile.getClass().getName());
            }
            throw new IllegalArgumentException("Receiver must be an entity or tile entity");
        }

        public static ReceiverKey read(NBTTagCompound tag) {
            int[] coordinates = tag.getIntArray("Position");
            BlockPos position = coordinates.length == 3 ? new BlockPos(coordinates[0], coordinates[1], coordinates[2]) : null;
            int kind = tag.getInteger("Kind");
            if ((kind != ENTITY && kind != TILE) || kind == TILE && position == null
                || kind == ENTITY && position != null || !tag.hasUniqueId("Identity")
                || !tag.hasKey("Type", 8) || tag.getString("Type").isEmpty()) {
                throw new IllegalArgumentException("Invalid vibration receiver key");
            }
            return new ReceiverKey(kind, tag.getUniqueId("Identity"), position,
                tag.getString("Type"));
        }

        public NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("Kind", kind);
            tag.setUniqueId("Identity", identity);
            tag.setString("Type", type);
            if (position != null)
                tag.setIntArray("Position", new int[]{position.getX(), position.getY(), position.getZ()});
            return tag;
        }

        @Nullable
        public BlockPos position() {
            return position;
        }

        public UUID identity() {
            return identity;
        }

        public String type() {
            return type;
        }

        public boolean isEntity() {
            return kind == ENTITY;
        }

        public boolean isTile() {
            return kind == TILE;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof ReceiverKey)) return false;
            ReceiverKey key = (ReceiverKey) other;
            return kind == key.kind && identity.equals(key.identity)
                && Objects.equals(position, key.position) && type.equals(key.type);
        }

        @Override
        public int hashCode() {
            return Objects.hash(kind, identity, position, type);
        }
    }

    public static final class TrackedReceiver {
        public final Receiver receiver;
        public final BlockPos position;
        @Nullable
        public final EnumFacing calibrationBack;
        @Nullable
        public final BlockPos calibrationInput;
        @Nullable
        public final Entity entity;
        public final boolean needsOcclusion;

        private TrackedReceiver(Receiver receiver) {
            this(receiver, receiver.vibrationPosition(), true, true);
        }

        private TrackedReceiver(Receiver receiver, BlockPos position, boolean sampleCalibration, boolean needsOcclusion) {
            this.receiver = receiver;
            this.position = position.toImmutable();
            calibrationBack = sampleCalibration ? receiver.vibrationCalibrationBack() : null;
            calibrationInput = calibrationBack == null ? null : this.position.offset(calibrationBack);
            entity = receiver instanceof Entity ? (Entity) receiver : null;
            this.needsOcclusion = needsOcclusion;
        }

        public ReceiverKey key() {
            return receiver.key();
        }
    }

    public static final class Binding implements AutoCloseable {
        private final WorldServer world;
        private final DispatchGate gate;

        private Binding(WorldServer world, DispatchGate gate) {
            this.world = world;
            this.gate = gate;
        }

        @Override
        public void close() {
            requireOwner(world);
            BINDINGS.remove(world, this);
        }
    }

    public static final class Emission {
        public final Event event;
        public final int frequency;
        public final Vec3d origin;
        public final long tick;
        @Nullable
        public final UUID sourceId;
        @Nullable
        public final IBlockState affectedState;
        public final boolean frozen;
        public final boolean suppressed;
        @Nullable
        public final UUID avoidPlayerId;
        @Nullable
        public final UUID warningPlayerId;
        public final boolean wardenChecksLivingSource;
        public final boolean wardenSourceEligible;
        @Nullable
        public final String wardenSourceTeam;

        private Emission(Event event, int frequency, Vec3d origin, long tick, @Nullable UUID sourceId,
                         @Nullable IBlockState affectedState, boolean frozen, boolean suppressed,
                         @Nullable UUID avoidPlayerId, @Nullable UUID warningPlayerId,
                         boolean wardenChecksLivingSource, boolean wardenSourceEligible, @Nullable String wardenSourceTeam) {
            this.event = event;
            this.frequency = frequency;
            this.origin = origin;
            this.tick = tick;
            this.sourceId = sourceId;
            this.affectedState = affectedState;
            this.frozen = frozen;
            this.suppressed = suppressed;
            this.avoidPlayerId = avoidPlayerId;
            this.warningPlayerId = warningPlayerId;
            this.wardenChecksLivingSource = wardenChecksLivingSource;
            this.wardenSourceEligible = wardenSourceEligible;
            this.wardenSourceTeam = wardenSourceTeam;
        }

        private static Emission capture(Event event, int frequency, Vec3d origin, long tick, @Nullable Entity source,
                                        @Nullable IBlockState affectedState) {
            return new Emission(event, frequency, origin, tick, id(source), affectedState, false, false, null, null,
                false, false, null);
        }

        public static Emission read(NBTTagCompound tag) {
            if (tag.getInteger("Version") != 2)
                throw new IllegalArgumentException("Unknown vibration emission version");
            return new Emission(Event.valueOf(tag.getString("Event")), tag.getInteger("Frequency"),
                new Vec3d(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z")), tag.getLong("Tick"),
                uuid(tag, "Source"), tag.hasKey("Affected", 10) ? NBTUtil.readBlockState(tag.getCompoundTag("Affected")) : null,
                tag.getBoolean("Frozen"), tag.getBoolean("Suppressed"),
                uuid(tag, "AvoidPlayer"), uuid(tag, "WarningPlayer"),
                tag.getBoolean("WardenLivingSource"), tag.getBoolean("WardenSourceEligible"),
                tag.hasKey("WardenSourceTeam", 8) ? tag.getString("WardenSourceTeam") : null);
        }

        public static Emission readCanonical(NBTTagCompound tag) {
            int fields = 11 + uuidFields(tag, "Source", "SourceMost", "SourceLeast")
                + uuidFields(tag, "AvoidPlayer", "AvoidPlayerMost", "AvoidPlayerLeast")
                + uuidFields(tag, "WarningPlayer", "WarningPlayerMost", "WarningPlayerLeast")
                + (tag.hasKey("WardenSourceTeam", 8) ? 1 : 0) + (tag.hasKey("Affected", 10) ? 1 : 0);
            if (tag.getSize() != fields || !tag.hasKey("Version", 3) || !tag.hasKey("Event", 8)
                || !tag.hasKey("Frequency", 3) || !tag.hasKey("X", 6) || !tag.hasKey("Y", 6)
                || !tag.hasKey("Z", 6) || !tag.hasKey("Tick", 4) || !canonicalBoolean(tag, "Frozen")
                || !canonicalBoolean(tag, "Suppressed") || !canonicalBoolean(tag, "WardenLivingSource")
                || !canonicalBoolean(tag, "WardenSourceEligible")) {
                throw new IllegalArgumentException("Noncanonical vibration emission");
            }
            Emission emission = read(tag);
            if (emission.affectedState != null
                && !matchesStateTag(emission.affectedState, tag.getCompoundTag("Affected"))) {
                throw new IllegalArgumentException("Noncanonical vibration state");
            }
            return emission;
        }

        private static int uuidFields(NBTTagCompound tag, String name, String most, String least) {
            if (!tag.hasKey(most) && !tag.hasKey(least)) return 0;
            if (!tag.hasKey(most, 4) || !tag.hasKey(least, 4)) {
                throw new IllegalArgumentException("Malformed vibration UUID " + name);
            }
            return 2;
        }

        private static boolean canonicalBoolean(NBTTagCompound tag, String name) {
            if (!tag.hasKey(name, 1)) return false;
            byte value = tag.getByte(name);
            return value == 0 || value == 1;
        }

        private static boolean matchesStateTag(IBlockState state, NBTTagCompound tag) {
            Map<IProperty<?>, Comparable<?>> values = state.getProperties();
            if (tag.getSize() != (values.isEmpty() ? 1 : 2) || !tag.hasKey("Name", 8)
                || !Block.REGISTRY.getNameForObject(state.getBlock()).toString().equals(tag.getString("Name"))) {
                return false;
            }
            if (values.isEmpty()) return true;
            if (!tag.hasKey("Properties", 10)) return false;
            NBTTagCompound properties = tag.getCompoundTag("Properties");
            if (properties.getSize() != values.size()) return false;
            for (Map.Entry<IProperty<?>, Comparable<?>> entry : values.entrySet()) {
                if (!matchesProperty(properties, entry.getKey(), entry.getValue())) return false;
            }
            return true;
        }

        private static <T extends Comparable<T>> boolean matchesProperty(NBTTagCompound tag, IProperty<T> property,
                                                                         Comparable<?> value) {
            String name = property.getName();
            return tag.hasKey(name, 8) && property.getName(property.getValueClass().cast(value)).equals(tag.getString(name));
        }

        public static Emission prepare(WorldServer world, Event event, int frequency, Vec3d origin, long tick,
                                       @Nullable Entity source, @Nullable IBlockState affectedState) {
            requireOwner(world);
            return capture(event, frequency, origin, tick, source, affectedState).freeze(world, source);
        }

        @Nullable
        private static UUID uuid(NBTTagCompound tag, String name) {
            return tag.hasUniqueId(name) ? tag.getUniqueId(name) : null;
        }

        @Nullable
        private static UUID id(@Nullable Entity entity) {
            return entity == null ? null : entity.getUniqueID();
        }

        private Emission freeze(World world, @Nullable Entity source) {
            if (frozen) return this;
            boolean sneaking = ignoresSneaking(event, source);
            EntityPlayerMP avoiding = sneaking ? avoidingPlayer(source) : null;
            boolean suppressed = sneaking ? avoiding == null : dampens(affectedState);
            EntityPlayerMP warning = !suppressed && event == Event.SENSOR_CLICK ? FFDWardenWarning.player(source) : null;
            boolean checkWardenSource = !suppressed && avoiding == null && source instanceof EntityLivingBase;
            boolean wardenEligible = checkWardenSource && EntityWarden.isTargetableSource(world, source);
            Team team = wardenEligible ? source.getTeam() : null;
            return new Emission(event, frequency, origin, tick, sourceId, affectedState, true, suppressed,
                id(avoiding), FFDWardenWarning.eligible(warning) ? id(warning) : null,
                checkWardenSource, wardenEligible, team == null ? null : team.getName());
        }

        public NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("Version", 2);
            tag.setString("Event", event.name());
            tag.setInteger("Frequency", frequency);
            tag.setDouble("X", origin.x);
            tag.setDouble("Y", origin.y);
            tag.setDouble("Z", origin.z);
            tag.setLong("Tick", tick);
            tag.setBoolean("Frozen", frozen);
            tag.setBoolean("Suppressed", suppressed);
            if (sourceId != null) tag.setUniqueId("Source", sourceId);
            if (avoidPlayerId != null) tag.setUniqueId("AvoidPlayer", avoidPlayerId);
            if (warningPlayerId != null) tag.setUniqueId("WarningPlayer", warningPlayerId);
            tag.setBoolean("WardenLivingSource", wardenChecksLivingSource);
            tag.setBoolean("WardenSourceEligible", wardenSourceEligible);
            if (wardenSourceTeam != null) tag.setString("WardenSourceTeam", wardenSourceTeam);
            if (affectedState != null)
                tag.setTag("Affected", NBTUtil.writeBlockState(new NBTTagCompound(), affectedState));
            return tag;
        }

        public NBTTagCompound save() {
            return write();
        }

        /**
         * Compares the fields persisted by {@link #write()}.
         */
        public boolean sameEncoding(Emission other) {
            return event == other.event && frequency == other.frequency && tick == other.tick
                && origin.x == other.origin.x && origin.y == other.origin.y && origin.z == other.origin.z
                && Objects.equals(sourceId, other.sourceId) && frozen == other.frozen && suppressed == other.suppressed
                && Objects.equals(avoidPlayerId, other.avoidPlayerId) && Objects.equals(warningPlayerId, other.warningPlayerId)
                && wardenChecksLivingSource == other.wardenChecksLivingSource
                && wardenSourceEligible == other.wardenSourceEligible && Objects.equals(wardenSourceTeam, other.wardenSourceTeam)
                && (affectedState == other.affectedState || affectedState != null && other.affectedState != null
                && affectedState.getBlock() == other.affectedState.getBlock()
                && affectedState.getProperties().equals(other.affectedState.getProperties()));
        }
    }

    public static Vec3d center(BlockPos pos) {
        return new Vec3d(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
    }

    public static boolean dampens(@Nullable IBlockState state) {
        return state != null && VibrationBlocks.dampens(state.getBlock());
    }

    private static final class Scope {
        final World world;
        @Nullable
        final Consumer<Emission> capture;
        @Nullable
        final OfferObserver observer;
        @Nullable
        final DispatchGate gate;
        @Nullable
        final Scope parent;

        Scope(World world, @Nullable Consumer<Emission> capture, @Nullable OfferObserver observer,
              @Nullable DispatchGate gate, @Nullable Scope parent) {
            this.world = world;
            this.capture = capture;
            this.observer = observer;
            this.gate = gate;
            this.parent = parent;
        }
    }

    public static boolean occluded(WorldServer world, BlockPos origin, BlockPos destination) {
        if (origin.equals(destination)) return false;
        Vec3d center = center(origin);
        Vec3d target = center(destination);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (EnumFacing face : EnumFacing.VALUES) {
            Vec3d offset = center.addVector(face.getFrontOffsetX() * 1.0E-5D, face.getFrontOffsetY() * 1.0E-5D,
                    face.getFrontOffsetZ() * 1.0E-5D);
            if (!tracesWool(world, offset, target, cursor)) return false;
        }
        return true;
    }

    public static boolean tracesWool(WorldServer world, Vec3d start, Vec3d end, BlockPos.MutableBlockPos cursor) {
        double dx = end.x - start.x;
        double dy = end.y - start.y;
        double dz = end.z - start.z;
        int stepX = Double.compare(dx, 0.0D);
        int stepY = Double.compare(dy, 0.0D);
        int stepZ = Double.compare(dz, 0.0D);
        double strideX = stepX == 0 ? Double.POSITIVE_INFINITY : 1.0D / Math.abs(dx);
        double strideY = stepY == 0 ? Double.POSITIVE_INFINITY : 1.0D / Math.abs(dy);
        double strideZ = stepZ == 0 ? Double.POSITIVE_INFINITY : 1.0D / Math.abs(dz);
        int blockX = MathHelper.floor(start.x);
        int blockY = MathHelper.floor(start.y);
        int blockZ = MathHelper.floor(start.z);
        double nextX = stepX == 0 ? strideX : (stepX > 0 ? blockX + 1 - start.x : start.x - blockX) * strideX;
        double nextY = stepY == 0 ? strideY : (stepY > 0 ? blockY + 1 - start.y : start.y - blockY) * strideY;
        double nextZ = stepZ == 0 ? strideZ : (stepZ > 0 ? blockZ + 1 - start.z : start.z - blockZ) * strideZ;
        for (;;) {
            cursor.setPos(blockX, blockY, blockZ);
            if (world.isBlockLoaded(cursor, false) && occludesVibration(world.getBlockState(cursor).getBlock())) return true;
            if (nextX > 1.0D && nextY > 1.0D && nextZ > 1.0D) return false;
            if (nextX < nextY && nextX < nextZ) {
                blockX += stepX;
                nextX += strideX;
            } else if (nextY < nextZ) {
                blockY += stepY;
                nextY += strideY;
            } else {
                blockZ += stepZ;
                nextZ += strideZ;
            }
        }
    }
}
