package xy177.farmersfuturedelight.common.tile;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDPortingGameRules;
import xy177.farmersfuturedelight.common.block.BlockSculkShrieker;
import xy177.farmersfuturedelight.common.entity.EntityWarden;
import xy177.farmersfuturedelight.common.network.PacketSculkParticles;
import xy177.farmersfuturedelight.common.potion.PotionDarkness;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations.Event;
import xy177.farmersfuturedelight.common.vibration.FFDWardenWarning;
import xy177.farmersfuturedelight.common.vibration.SculkVibrationQueue;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.UUID;

public final class TileEntitySculkShrieker extends TileEntity implements ITickable, FFDVibrations.PersistentReceiver,
    FFDVibrations.IdentityReceiver {
    private final SculkVibrationQueue vibrations = new SculkVibrationQueue();
    private long shriekEnds;
    private int warning;
    private UUID receiverIdentity = UUID.randomUUID();

    private static boolean canStartShriek(IBlockState state) {
        return state.getBlock() == FFDBlocks.SCULK_SHRIEKER && !state.getValue(BlockSculkShrieker.SHRIEKING);
    }

    @Override
    public UUID getReceiverIdentity() {
        return receiverIdentity;
    }

    @Override
    public void onLoad() {
        FFDVibrations.track(world, this);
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
        return 8;
    }

    @Override
    public boolean shouldRefresh(@Nonnull World world, @Nonnull BlockPos pos, IBlockState previous, IBlockState replacement) {
        return previous.getBlock() != replacement.getBlock();
    }

    @Override
    public boolean accepts(Event event, int frequency, BlockPos origin, @Nullable Entity source) {
        return couldAccept(event, frequency, origin, source);
    }

    @Override
    public boolean couldAccept(Event event, int frequency, BlockPos origin, @Nullable Entity source) {
        return acceptsPrepared(event, true)
                && FFDWardenWarning.eligible(FFDWardenWarning.player(source));
    }

    @Override
    public void offer(Event event, int frequency, Vec3d origin, @Nullable Entity source, float distance, long tick) {
        EntityPlayerMP player = FFDWardenWarning.player(source);
        if (player != null) {
            vibrations.offer(event, frequency, origin, player, distance, tick);
            markDirty();
        }
    }

    public boolean acceptsPrepared(Event event, boolean eligiblePlayer) {
        return eligiblePlayer && event == Event.SENSOR_CLICK && !isInvalid() && shriekEnds == 0 && vibrations.canReceive();
    }

    public void onStep(Entity entity) {
        FFDActiveBlockTicks.Gate gate = FFDActiveBlockTicks.gate(world);
        if (gate == null) {
            applyStep(entity);
            return;
        }
        FFDActiveBlockTicks.StepAction action = FFDActiveBlockTicks.StepAction.capture(
            this, entity, FFDActiveBlockTicks.StepKind.SHRIEKER);
        if (!gate.beforeSculkStep(this, action, entity)) return;
        tryShriek(action.warningPlayer((WorldServer) world));
        gate.afterSculkStep(this, action, entity);
    }

    public void applyStep(Entity entity) {
        tryShriek(FFDWardenWarning.player(entity));
    }

    public void planStep(Entity entity, FFDActiveBlockTicks.ActivitySink sink) {
        FFDActiveBlockTicks.requireOwner(world);
        planStep(FFDWardenWarning.player(entity), sink);
    }

    void planStep(@Nullable EntityPlayerMP player, FFDActiveBlockTicks.ActivitySink sink) {
        planShriek(player, null, sink);
    }

    public void tryShriek(@Nullable EntityPlayerMP player) {
        if (!(world instanceof WorldServer) || !FFDWardenWarning.eligible(player) || player.world != world) return;
        IBlockState state = world.getBlockState(pos);
        if (!canStartShriek(state)) return;
        boolean responds = canRespond(state);
        warning = responds ? FFDWardenWarning.warn((WorldServer) world, pos, player) : 0;
        if (responds && warning == 0) return;
        shriekEnds = world.getTotalWorldTime() + 90;
        world.setBlockState(pos, state.withProperty(BlockSculkShrieker.SHRIEKING, true), 2);
        FFDActiveBlockTicks.sendSculkParticles((WorldServer) world, pos, PacketSculkParticles.SHRIEK);
        if (!WaterloggedBlockApi.isWaterlogged(world, pos)) {
            world.playSound(null, pos, FFDSounds.SCULK_SHRIEK, SoundCategory.BLOCKS,
                    2.0F, 0.6F + world.rand.nextFloat() * 0.4F);
        }
        FFDVibrations.emit(world, Event.SHRIEK, pos, player, state);
        markDirty();
    }

    private void planShriek(@Nullable EntityPlayerMP player, @Nullable IBlockState plannedState,
                            FFDActiveBlockTicks.ActivitySink sink) {
        if (!FFDWardenWarning.eligible(player) || player.world != world) return;
        sink.read(pos);
        IBlockState state = plannedState == null ? world.getBlockState(pos) : plannedState;
        if (!canStartShriek(state)) return;
        if (canRespond(state) && FFDWardenWarning.planWarning((WorldServer) world, pos, player, sink::entities,
            sink::warning) == 0) return;
        sink.write(pos, state.withProperty(BlockSculkShrieker.SHRIEKING, true), 2);
        sink.emit(Event.SHRIEK, Event.SHRIEK.frequency(), FFDVibrations.center(pos), player, state);
        sink.dirty(this);
    }

    @Override
    public void update() {
        if (!tickPending()) return;
        FFDActiveBlockTicks.Gate gate = FFDActiveBlockTicks.gate(world);
        if (gate != null && !gate.beforeTick(this)) return;
        tickShrieker();
        if (gate != null) gate.afterTick(this);
    }

    boolean tickPending() {
        return world instanceof WorldServer && (shriekEnds != 0 || vibrations.isPending());
    }

    public void planActivityTick(FFDActiveBlockTicks.ActivitySink sink) {
        FFDActiveBlockTicks.requireOwner(world);
        if (!tickPending()) return;
        WorldServer server = (WorldServer) world;
        IBlockState after = null;
        if (shriekEnds != 0 && world.getTotalWorldTime() >= shriekEnds) {
            sink.read(pos);
            IBlockState state = world.getBlockState(pos);
            if (state.getBlock() != FFDBlocks.SCULK_SHRIEKER) return;
            after = state.withProperty(BlockSculkShrieker.SHRIEKING, false);
            sink.write(pos, after, 3);
            sink.dirty(this);
            if (warning != 0 && canRespond(state)) {
                if (warning >= FFDWardenWarning.MAX_LEVEL) {
                    EntityWarden.planEmergence(server, pos, sink::entities, bounds -> sink.emergence(pos, bounds));
                }
                PotionDarkness.visitTargets(server, FFDVibrations.center(pos), null, 40, sink::potion);
            }
        }
        if (vibrations.isPending()) {
            SculkVibrationQueue.Signal signal = vibrations.previewArrival(server, pos);
            if (signal != null) planShriek(FFDWardenWarning.player(signal.source(server)), after, sink);
            sink.dirty(this);
        }
    }

    private void tickShrieker() {
        WorldServer server = (WorldServer) world;
        if (shriekEnds != 0 && world.getTotalWorldTime() >= shriekEnds) {
            shriekEnds = 0;
            IBlockState state = world.getBlockState(pos);
            if (state.getBlock() != FFDBlocks.SCULK_SHRIEKER) return;
            world.setBlockState(pos, state.withProperty(BlockSculkShrieker.SHRIEKING, false), 3);
            respond(state);
        }
        if (vibrations.isPending()) {
            SculkVibrationQueue.Signal signal = vibrations.tick(server, pos);
            if (signal != null) tryShriek(FFDWardenWarning.player(signal.source(server)));
            markDirty();
        }
    }

    public void respond(IBlockState state) {
        int level = warning;
        warning = 0;
        markDirty();
        if (!(world instanceof WorldServer) || level == 0 || !canRespond(state)) return;
        WorldServer server = (WorldServer) world;
        if (level < FFDWardenWarning.MAX_LEVEL || !EntityWarden.tryEmerge(server, pos)) {
            SoundEvent sound = level == 1 ? FFDSounds.WARDEN_NEARBY_CLOSE
                    : level == 2 ? FFDSounds.WARDEN_NEARBY_CLOSER : FFDSounds.WARDEN_NEARBY_CLOSEST;
            BlockPos soundPos = pos.add(world.rand.nextInt(21) - 10, world.rand.nextInt(21) - 10,
                    world.rand.nextInt(21) - 10);
            world.playSound(null, soundPos, sound, SoundCategory.HOSTILE, 5.0F, 1.0F);
        }
        PotionDarkness.applyAround(server, FFDVibrations.center(pos), null, 40);
    }

    public boolean canRespond(IBlockState state) {
        return state.getValue(BlockSculkShrieker.CAN_SUMMON) && world.getDifficulty() != EnumDifficulty.PEACEFUL
                && world.getGameRules().getBoolean(FFDPortingGameRules.SPAWN_WARDENS);
    }

    @Override
    public NBTTagCompound writeToNBT(@Nonnull NBTTagCompound tag) {
        super.writeToNBT(tag);
        writeVibrationState(tag);
        return tag;
    }

    @Override
    public NBTTagCompound vibrationState() {
        return writeVibrationState(new NBTTagCompound());
    }

    private NBTTagCompound writeVibrationState(NBTTagCompound tag) {
        tag.setUniqueId("FFDReceiverIdentity", receiverIdentity);
        tag.setLong("ShriekEnds", shriekEnds);
        tag.setInteger("Warning", warning);
        tag.setTag("Vibrations", vibrations.write());
        return tag;
    }

    @Override
    public void readFromNBT(@Nonnull NBTTagCompound tag) {
        boolean persistedLoad = world == null;
        super.readFromNBT(tag);
        if (persistedLoad && tag.hasUniqueId("FFDReceiverIdentity")) {
            receiverIdentity = tag.getUniqueId("FFDReceiverIdentity");
        }
        readShriekState(tag);
        vibrations.read(tag.getCompoundTag("Vibrations"));
    }

    @Override
    public void restoreVibrationState(NBTTagCompound tag) {
        readShriekState(tag);
        vibrations.restore(tag.getCompoundTag("Vibrations"));
    }

    private void readShriekState(NBTTagCompound tag) {
        shriekEnds = tag.getLong("ShriekEnds");
        warning = MathHelper.clamp(tag.getInteger("Warning"), 0, FFDWardenWarning.MAX_LEVEL);
    }
}
