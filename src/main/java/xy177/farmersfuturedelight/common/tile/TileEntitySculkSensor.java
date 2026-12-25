package xy177.farmersfuturedelight.common.tile;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.block.BlockSculkSensor;
import xy177.farmersfuturedelight.common.block.BlockSculkSensor.Phase;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations.Emission;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations.Event;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.UUID;

public final class TileEntitySculkSensor extends TileEntity implements ITickable, FFDVibrations.PersistentReceiver,
    FFDVibrations.IdentityReceiver {
    private static final int[] RESONANCE_NOTES = {0, 0, 2, 4, 6, 7, 9, 10, 12, 14, 15, 18, 19, 21, 22, 24};
    private Signal candidate;
    private Signal travelling;
    private int travelTicks;
    private boolean resendParticle;
    private long phaseEnd;
    private int power;
    private int frequency;
    private UUID receiverIdentity = UUID.randomUUID();

    private static EnumFacing calibrationBack(IBlockState state) {
        return state.getValue(BlockSculkSensor.FACING).getOpposite();
    }

    private static boolean canActivate(IBlockState state) {
        return state.getBlock() instanceof BlockSculkSensor && state.getValue(BlockSculkSensor.PHASE) == Phase.INACTIVE;
    }

    @Override
    public void onLoad() {
        FFDVibrations.track(world, this);
        resendParticle = travelling != null;
    }

    @Override
    public void invalidate() {
        if (world != null) FFDVibrations.untrack(world, this);
        super.invalidate();
    }

    @Override
    public void onChunkUnload() {
        FFDVibrations.untrack(world, this);
    }

    @Override
    public BlockPos vibrationPosition() {
        return pos;
    }

    @Override
    public int vibrationRadius() {
        return getBlockType() == FFDBlocks.CALIBRATED_SCULK_SENSOR ? 16 : 8;
    }

    @Nullable
    private static Phase nextPhase(IBlockState state) {
        Phase phase = state.getValue(BlockSculkSensor.PHASE);
        if (phase == Phase.ACTIVE) return Phase.COOLDOWN;
        return phase == Phase.COOLDOWN ? Phase.INACTIVE : null;
    }

    @Override
    public UUID getReceiverIdentity() {
        return receiverIdentity;
    }

    @Override
    public boolean canTriggerAvoidVibration() {
        return !isInvalid() && travelling == null;
    }

    @Override
    public boolean shouldRefresh(@Nonnull World world, @Nonnull BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    @Nullable
    @Override
    public EnumFacing vibrationCalibrationBack() {
        if (isInvalid() || !world.isBlockLoaded(pos, false)) return null;
        IBlockState state = world.getBlockState(pos);
        return state.getBlock() == FFDBlocks.CALIBRATED_SCULK_SENSOR ? calibrationBack(state) : null;
    }

    @Override
    public boolean accepts(Event event, int frequency, BlockPos origin, @Nullable Entity source) {
        return acceptsSignal(event, frequency, origin, null);
    }

    private boolean acceptsSignal(Event event, int frequency, BlockPos origin,
                                  @Nullable FFDActiveBlockTicks.ActivitySink sink) {
        if (sink != null) sink.read(pos);
        IBlockState state = listeningState(event, frequency, origin);
        if (state == null) return false;
        if (state.getBlock() == FFDBlocks.CALIBRATED_SCULK_SENSOR) {
            EnumFacing back = calibrationBack(state);
            if (sink != null) sink.read(pos.offset(back));
            int filter = world.getRedstonePower(pos.offset(back), back);
            return filter == 0 || filter == frequency;
        }
        return true;
    }

    @Override
    public boolean couldAccept(Event event, int frequency, BlockPos origin, @Nullable Entity source) {
        return world.isBlockLoaded(pos, false) && listeningState(event, frequency, origin) != null;
    }

    @Nullable
    private IBlockState listeningState(Event event, int frequency, BlockPos origin) {
        if (frequency == 0 || isInvalid() || travelling != null || phaseEnd != 0
            || origin.equals(pos) && (event == Event.BLOCK_PLACE || event == Event.BLOCK_DESTROY)) return null;
        IBlockState state = world.getBlockState(pos);
        return state.getBlock() instanceof BlockSculkSensor
            && state.getValue(BlockSculkSensor.PHASE) == Phase.INACTIVE ? state : null;
    }

    @Override
    public void offer(Event event, int frequency, Vec3d origin, @Nullable Entity source, float distance, long tick) {
        offerSource(frequency, origin, source == null ? null : source.getUniqueID(), distance, tick);
    }

    @Override
    public void offerPrepared(Emission emission, @Nullable Entity source, float distance) {
        offerSource(emission.frequency, emission.origin, emission.sourceId, distance, emission.tick);
    }

    private void offerSource(int frequency, Vec3d origin, @Nullable UUID source, float distance, long tick) {
        if (!canReplaceCandidate(frequency, distance, tick)) return;
        candidate = new Signal(frequency, origin, source, distance, tick);
        markDirty();
    }

    private boolean canReplaceCandidate(int frequency, float distance, long tick) {
        return candidate == null || !(candidate.tick != tick || candidate.distance < distance
            || candidate.distance == distance && candidate.frequency >= frequency);
    }

    public void onStep(Entity entity) {
        FFDActiveBlockTicks.Gate gate = FFDActiveBlockTicks.gate(world);
        if (gate == null) {
            applyStep(entity, world.getTotalWorldTime());
            return;
        }
        FFDActiveBlockTicks.StepAction action = FFDActiveBlockTicks.StepAction.capture(
            this, entity, FFDActiveBlockTicks.StepKind.SENSOR);
        if (!gate.beforeSculkStep(this, action, entity)) return;
        applyStep(action);
        gate.afterSculkStep(this, action, entity);
    }

    public void applyStep(Entity entity, long tick) {
        if (accepts(Event.STEP, 1, entity.getPosition(), entity)) {
            Vec3d origin = entity.getPositionVector();
            float distance = (float) origin.distanceTo(FFDVibrations.center(pos));
            offer(Event.STEP, 1, origin, entity, distance, tick);
        }
    }

    public void planStep(Entity entity, FFDActiveBlockTicks.ActivitySink sink) {
        planStep(entity, world.getTotalWorldTime(), sink);
    }

    public void planStep(Entity entity, long tick, FFDActiveBlockTicks.ActivitySink sink) {
        FFDActiveBlockTicks.requireOwner(world);
        planStep(entity.getPosition(), entity.getPositionVector(), entity.getUniqueID(), tick, sink);
    }

    void planStep(FFDActiveBlockTicks.StepAction action, FFDActiveBlockTicks.ActivitySink sink) {
        planStep(action.originBlock, action.origin, action.sourceId, action.tick, sink);
    }

    public int strength(boolean comparator) {
        return comparator ? frequency : power;
    }

    void applyStep(FFDActiveBlockTicks.StepAction action) {
        if (acceptsSignal(Event.STEP, 1, action.originBlock, null)) {
            float distance = (float) action.origin.distanceTo(FFDVibrations.center(pos));
            offerSource(1, action.origin, action.sourceId, distance, action.tick);
        }
    }

    private void planStep(BlockPos originBlock, Vec3d origin, UUID sourceId, long tick,
                          FFDActiveBlockTicks.ActivitySink sink) {
        if (!acceptsSignal(Event.STEP, 1, originBlock, sink)) return;
        float distance = (float) origin.distanceTo(FFDVibrations.center(pos));
        if (canReplaceCandidate(1, distance, tick)) {
            sink.offer(this, Event.STEP, 1, origin, sourceId, distance, tick);
            sink.dirty(this);
        }
    }

    @Override
    public void update() {
        if (!tickPending()) return;
        FFDActiveBlockTicks.Gate gate = FFDActiveBlockTicks.gate(world);
        if (gate != null && !gate.beforeTick(this)) return;
        tickVibration();
        if (gate != null) gate.afterTick(this);
    }

    boolean tickPending() {
        return world instanceof WorldServer && (candidate != null || travelling != null || phaseEnd != 0);
    }

    private void tickVibration() {
        long now = world.getTotalWorldTime();
        if (phaseEnd != 0 && now >= phaseEnd) advancePhase(now);
        if (startsTravelling(now)) {
            travelling = candidate;
            candidate = null;
            travelTicks = MathHelper.floor(travelling.distance);
            resendParticle = true;
            markDirty();
        }
        if (travelling == null) return;
        if (resendParticle) {
            if (travelTicks > 0) FFDActiveBlockTicks.sendVibration(world, travelling.origin, pos, travelTicks);
            resendParticle = false;
        }
        if (--travelTicks <= 0) {
            Signal signal = travelling;
            travelling = null;
            activate(signal, now);
            markDirty();
        }
    }

    private boolean startsTravelling(long now) {
        return travelling == null && candidate != null && candidate.tick < now
            && FFDActiveBlockTicks.allowVibrationPromotion((WorldServer) world, pos, candidate.tick);
    }

    public void planActivityTick(FFDActiveBlockTicks.ActivitySink sink) {
        FFDActiveBlockTicks.requireOwner(world);
        if (!tickPending()) return;
        long now = world.getTotalWorldTime();
        IBlockState state = null;
        if (phaseEnd != 0 && now >= phaseEnd) {
            sink.read(pos);
            state = world.getBlockState(pos);
        }
        if (state != null && state.getBlock() instanceof BlockSculkSensor) {
            Phase next = nextPhase(state);
            if (next != null) state = planPhase(state, next, sink);
            sink.dirty(this);
        }
        boolean starting = startsTravelling(now);
        Signal signal = starting ? candidate : travelling;
        int remaining = starting ? MathHelper.floor(signal.distance) : travelTicks;
        if (starting) sink.dirty(this);
        if (signal != null && remaining <= 1) {
            if (state == null) {
                sink.read(pos);
                state = world.getBlockState(pos);
            }
            if (canActivate(state)) {
                planPhase(state, Phase.ACTIVE, sink);
                emitSignals(state, signal, sink, (event, frequency, at, source, affected) ->
                    sink.emit(event, frequency, FFDVibrations.center(at), source, affected));
            }
            sink.dirty(this);
        }
    }

    private IBlockState planPhase(IBlockState state, Phase phase, FFDActiveBlockTicks.ActivitySink sink) {
        IBlockState next = state.withProperty(BlockSculkSensor.PHASE, phase);
        sink.write(pos.toImmutable(), next, 3);
        sink.notify(pos.down(), state.getBlock(), false);
        return next;
    }

    public void activate(Signal signal, long now) {
        IBlockState state = world.getBlockState(pos);
        if (!canActivate(state)) return;
        frequency = signal.frequency;
        power = Math.max(1, 15 - MathHelper.floor(15.0D / vibrationRadius() * signal.distance));
        phaseEnd = now + (state.getBlock() == FFDBlocks.CALIBRATED_SCULK_SENSOR ? 10 : 30);
        changePhase(state, Phase.ACTIVE);
        playIfDry(FFDSounds.SCULK_SENSOR_CLICKING);
        emitSignals(state, signal, null, (event, frequency, at, source, affected) -> {
            if (event == Event.RESONATE) {
                FFDVibrations.resonate(world, at, frequency, source);
                float pitch = (float) Math.pow(2.0D, (RESONANCE_NOTES[frequency] - 12.0D) / 12.0D);
                world.playSound(null, at, FFDSounds.AMETHYST_RESONATE, SoundCategory.BLOCKS, 1.0F, pitch);
            } else {
                FFDVibrations.emit(world, event, at, source, affected);
            }
        });
    }

    private void emitSignals(IBlockState state, Signal signal, @Nullable FFDActiveBlockTicks.ActivitySink sink,
                             SignalOutput output) {
        Entity source = signal.source == null ? null : ((WorldServer) world).getEntityFromUuid(signal.source);
        output.emit(Event.SENSOR_CLICK, Event.SENSOR_CLICK.frequency(), pos, source, state);
        for (EnumFacing side : EnumFacing.VALUES) {
            BlockPos adjacent = pos.offset(side);
            if (sink != null) sink.read(adjacent);
            if (!world.isBlockLoaded(adjacent, false)
                    || world.getBlockState(adjacent).getBlock() != FFDItems.effectiveBlock(FFDBlocks.AMETHYST_BLOCK)) continue;
            output.emit(Event.RESONATE, signal.frequency, adjacent, source, null);
        }
    }

    public void advancePhase(long now) {
        IBlockState state = world.getBlockState(pos);
        phaseEnd = 0;
        if (!(state.getBlock() instanceof BlockSculkSensor)) return;
        Phase next = nextPhase(state);
        if (next == Phase.COOLDOWN) {
            power = 0;
            phaseEnd = now + 10;
            changePhase(state, Phase.COOLDOWN);
        } else if (next == Phase.INACTIVE) {
            changePhase(state, Phase.INACTIVE);
            playIfDry(FFDSounds.SCULK_SENSOR_CLICKING_STOP);
        }
        markDirty();
    }

    @Override
    public NBTTagCompound writeToNBT(@Nonnull NBTTagCompound tag) {
        super.writeToNBT(tag);
        writeVibrationState(tag);
        return tag;
    }

    public void changePhase(IBlockState state, Phase phase) {
        world.setBlockState(pos, state.withProperty(BlockSculkSensor.PHASE, phase), 3);
        world.notifyNeighborsOfStateChange(pos.down(), state.getBlock(), false);
    }

    public void playIfDry(SoundEvent sound) {
        if (!WaterloggedBlockApi.isWaterlogged(world, pos)) {
            world.playSound(null, pos, sound, SoundCategory.BLOCKS, 1.0F, 0.8F + world.rand.nextFloat() * 0.2F);
        }
    }

    @Override
    public NBTTagCompound vibrationState() {
        return writeVibrationState(new NBTTagCompound());
    }

    private NBTTagCompound writeVibrationState(NBTTagCompound tag) {
        tag.setUniqueId("FFDReceiverIdentity", receiverIdentity);
        tag.setLong("PhaseEnd", phaseEnd);
        tag.setInteger("Power", power);
        tag.setInteger("Frequency", frequency);
        if (candidate != null) tag.setTag("Candidate", candidate.write());
        if (travelling != null) {
            tag.setTag("Travelling", travelling.write());
            tag.setInteger("TravelTicks", travelTicks);
        }
        return tag;
    }

    @Override
    public void readFromNBT(@Nonnull NBTTagCompound tag) {
        boolean persistedLoad = world == null;
        super.readFromNBT(tag);
        if (persistedLoad && tag.hasUniqueId("FFDReceiverIdentity")) {
            receiverIdentity = tag.getUniqueId("FFDReceiverIdentity");
        }
        readVibrationState(tag);
    }

    @Override
    public void restoreVibrationState(NBTTagCompound tag) {
        readVibrationState(tag);
        resendParticle = false;
    }

    private void readVibrationState(NBTTagCompound tag) {
        phaseEnd = tag.getLong("PhaseEnd");
        power = MathHelper.clamp(tag.getInteger("Power"), 0, 15);
        frequency = MathHelper.clamp(tag.getInteger("Frequency"), 0, 15);
        candidate = Signal.read(tag.getCompoundTag("Candidate"));
        travelling = Signal.read(tag.getCompoundTag("Travelling"));
        travelTicks = MathHelper.clamp(tag.getInteger("TravelTicks"), 0, 16);
    }

    @FunctionalInterface
    private interface SignalOutput {
        void emit(Event event, int frequency, BlockPos origin, @Nullable Entity source, @Nullable IBlockState affected);
    }

    private static final class Signal {
        private final int frequency;
        private final Vec3d origin;
        @Nullable private final UUID source;
        private final float distance;
        private final long tick;

        private Signal(int frequency, Vec3d origin, @Nullable UUID source, float distance, long tick) {
            this.frequency = frequency;
            this.origin = origin;
            this.source = source;
            this.distance = distance;
            this.tick = tick;
        }

        public NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("Frequency", frequency);
            tag.setDouble("X", origin.x);
            tag.setDouble("Y", origin.y);
            tag.setDouble("Z", origin.z);
            if (source != null) tag.setUniqueId("Source", source);
            tag.setFloat("Distance", distance);
            tag.setLong("Tick", tick);
            return tag;
        }

        @Nullable
        public static Signal read(NBTTagCompound tag) {
            int frequency = tag.getInteger("Frequency");
            if (frequency < 1 || frequency > 15) return null;
            return new Signal(frequency, new Vec3d(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z")),
                    tag.hasUniqueId("Source") ? tag.getUniqueId("Source") : null,
                    MathHelper.clamp(tag.getFloat("Distance"), 0.0F, 16.0F), tag.getLong("Tick"));
        }
    }
}
