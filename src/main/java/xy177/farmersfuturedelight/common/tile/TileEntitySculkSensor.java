package xy177.farmersfuturedelight.common.tile;

import java.util.UUID;
import javax.annotation.Nullable;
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
import xy177.farmersfuturedelight.common.network.FFDNetwork;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations.Event;

public final class TileEntitySculkSensor extends TileEntity implements ITickable, FFDVibrations.Receiver {
    private static final int[] RESONANCE_NOTES = {0, 0, 2, 4, 6, 7, 9, 10, 12, 14, 15, 18, 19, 21, 22, 24};
    private Signal candidate;
    private Signal travelling;
    private int travelTicks;
    private boolean resendParticle;
    private long phaseEnd;
    private int power;
    private int frequency;

    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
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

    @Override
    public boolean canTriggerAvoidVibration() {
        return !isInvalid() && travelling == null;
    }

    @Override
    public boolean accepts(Event event, int frequency, BlockPos origin, @Nullable Entity source) {
        if (frequency == 0 || isInvalid() || travelling != null || phaseEnd != 0
                || origin.equals(pos) && (event == Event.BLOCK_PLACE || event == Event.BLOCK_DESTROY)) return false;
        IBlockState state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof BlockSculkSensor) || state.getValue(BlockSculkSensor.PHASE) != Phase.INACTIVE) return false;
        if (state.getBlock() == FFDBlocks.CALIBRATED_SCULK_SENSOR) {
            EnumFacing back = state.getValue(BlockSculkSensor.FACING).getOpposite();
            int filter = world.getRedstonePower(pos.offset(back), back);
            return filter == 0 || filter == frequency;
        }
        return true;
    }

    @Override
    public void offer(Event event, int frequency, Vec3d origin, @Nullable Entity source, float distance, long tick) {
        if (candidate != null && (candidate.tick != tick || candidate.distance < distance
                || candidate.distance == distance && candidate.frequency >= frequency)) return;
        candidate = new Signal(frequency, origin, source == null ? null : source.getUniqueID(), distance, tick);
        markDirty();
    }

    public void onStep(Entity entity) {
        if (accepts(Event.STEP, 1, entity.getPosition(), entity)) {
            Vec3d origin = entity.getPositionVector();
            float distance = (float) origin.distanceTo(FFDVibrations.center(pos));
            offer(Event.STEP, 1, origin, entity, distance, world.getTotalWorldTime());
        }
    }

    public int strength(boolean comparator) {
        return comparator ? frequency : power;
    }

    @Override
    public void update() {
        if (!(world instanceof WorldServer) || candidate == null && travelling == null && phaseEnd == 0) return;
        long now = world.getTotalWorldTime();
        if (phaseEnd != 0 && now >= phaseEnd) advancePhase(now);
        if (travelling == null && candidate != null && candidate.tick < now) {
            travelling = candidate;
            candidate = null;
            travelTicks = MathHelper.floor(travelling.distance);
            resendParticle = true;
            markDirty();
        }
        if (travelling == null) return;
        if (resendParticle) {
            if (travelTicks > 0) FFDNetwork.sendVibration(world, travelling.origin, pos, travelTicks);
            resendParticle = false;
        }
        if (--travelTicks <= 0) {
            Signal signal = travelling;
            travelling = null;
            activate(signal, now);
            markDirty();
        }
    }

    private void activate(Signal signal, long now) {
        IBlockState state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof BlockSculkSensor) || state.getValue(BlockSculkSensor.PHASE) != Phase.INACTIVE) return;
        frequency = signal.frequency;
        power = Math.max(1, 15 - MathHelper.floor(15.0D / vibrationRadius() * signal.distance));
        phaseEnd = now + (state.getBlock() == FFDBlocks.CALIBRATED_SCULK_SENSOR ? 10 : 30);
        changePhase(state, Phase.ACTIVE);
        playIfDry(FFDSounds.SCULK_SENSOR_CLICKING);
        Entity source = signal.source == null ? null : ((WorldServer) world).getEntityFromUuid(signal.source);
        FFDVibrations.emit(world, Event.SENSOR_CLICK, pos, source, state);
        for (EnumFacing side : EnumFacing.VALUES) {
            BlockPos adjacent = pos.offset(side);
            if (!world.isBlockLoaded(adjacent, false)
                    || world.getBlockState(adjacent).getBlock() != FFDItems.effectiveBlock(FFDBlocks.AMETHYST_BLOCK)) continue;
            FFDVibrations.resonate(world, adjacent, frequency, source);
            float pitch = (float) Math.pow(2.0D, (RESONANCE_NOTES[frequency] - 12.0D) / 12.0D);
            world.playSound(null, adjacent, FFDSounds.AMETHYST_RESONATE, SoundCategory.BLOCKS, 1.0F, pitch);
        }
    }

    private void advancePhase(long now) {
        IBlockState state = world.getBlockState(pos);
        phaseEnd = 0;
        if (!(state.getBlock() instanceof BlockSculkSensor)) return;
        if (state.getValue(BlockSculkSensor.PHASE) == Phase.ACTIVE) {
            power = 0;
            phaseEnd = now + 10;
            changePhase(state, Phase.COOLDOWN);
        } else if (state.getValue(BlockSculkSensor.PHASE) == Phase.COOLDOWN) {
            changePhase(state, Phase.INACTIVE);
            playIfDry(FFDSounds.SCULK_SENSOR_CLICKING_STOP);
        }
        markDirty();
    }

    private void changePhase(IBlockState state, Phase phase) {
        world.setBlockState(pos, state.withProperty(BlockSculkSensor.PHASE, phase), 3);
        world.notifyNeighborsOfStateChange(pos.down(), state.getBlock(), false);
    }

    private void playIfDry(SoundEvent sound) {
        if (!WaterloggedBlockApi.isWaterlogged(world, pos)) {
            world.playSound(null, pos, sound, SoundCategory.BLOCKS, 1.0F, 0.8F + world.rand.nextFloat() * 0.2F);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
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
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        phaseEnd = tag.getLong("PhaseEnd");
        power = MathHelper.clamp(tag.getInteger("Power"), 0, 15);
        frequency = MathHelper.clamp(tag.getInteger("Frequency"), 0, 15);
        candidate = Signal.read(tag.getCompoundTag("Candidate"));
        travelling = Signal.read(tag.getCompoundTag("Travelling"));
        travelTicks = MathHelper.clamp(tag.getInteger("TravelTicks"), 0, 16);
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

        private NBTTagCompound write() {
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
        private static Signal read(NBTTagCompound tag) {
            int frequency = tag.getInteger("Frequency");
            if (frequency < 1 || frequency > 15) return null;
            return new Signal(frequency, new Vec3d(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z")),
                    tag.hasUniqueId("Source") ? tag.getUniqueId("Source") : null,
                    MathHelper.clamp(tag.getFloat("Distance"), 0.0F, 16.0F), tag.getLong("Tick"));
        }
    }
}
