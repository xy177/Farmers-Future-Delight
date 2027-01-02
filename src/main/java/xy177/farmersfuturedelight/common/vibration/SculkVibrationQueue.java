package xy177.farmersfuturedelight.common.vibration;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import xy177.farmersfuturedelight.common.tile.FFDActiveBlockTicks;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations.Event;

import javax.annotation.Nullable;
import java.util.UUID;

public final class SculkVibrationQueue {
    private Signal candidate;
    private Signal travelling;
    private int remaining;
    private boolean showParticle;

    public boolean canReceive() {
        return travelling == null;
    }

    public boolean isPending() {
        return candidate != null || travelling != null;
    }

    public void offer(Event event, int frequency, Vec3d origin, @Nullable Entity source, float distance, long tick) {
        offerSource(event, frequency, origin, source == null ? null : source.getUniqueID(), distance, tick);
    }

    public void offerSource(Event event, int frequency, Vec3d origin, @Nullable UUID source, float distance, long tick) {
        if (!canReceive() || candidate != null && (candidate.tick != tick || candidate.distance < distance
                || candidate.distance == distance && candidate.frequency >= frequency)) return;
        candidate = new Signal(event, frequency, origin, source, distance, tick);
    }

    @Nullable
    public Signal previewArrival(WorldServer world, BlockPos destination) {
        if (travelling != null) return remaining <= 1 ? travelling : null;
        return startsTravelling(world, destination) && MathHelper.floor(candidate.distance) <= 1 ? candidate : null;
    }

    private boolean startsTravelling(WorldServer world, BlockPos destination) {
        return travelling == null && candidate != null && candidate.tick < world.getTotalWorldTime()
            && FFDActiveBlockTicks.allowVibrationPromotion(world, destination, candidate.tick);
    }

    @Nullable
    public Signal tick(WorldServer world, BlockPos destination) {
        if (startsTravelling(world, destination)) {
            travelling = candidate;
            candidate = null;
            remaining = MathHelper.floor(travelling.distance);
            showParticle = true;
        }
        if (travelling == null) return null;
        if (showParticle) {
            if (remaining > 0) FFDActiveBlockTicks.sendVibration(world, travelling.origin, destination, remaining);
            showParticle = false;
        }
        if (remaining > 0 && --remaining > 0) return null;
        Signal received = travelling;
        travelling = null;
        return received;
    }

    public NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        if (candidate != null) tag.setTag("Candidate", candidate.write());
        if (travelling != null) {
            tag.setTag("Travelling", travelling.write());
            tag.setInteger("Remaining", remaining);
        }
        return tag;
    }

    public void read(NBTTagCompound tag) {
        read(tag, true);
    }

    public void restore(NBTTagCompound tag) {
        read(tag, false);
    }

    private void read(NBTTagCompound tag, boolean resend) {
        candidate = Signal.read(tag.getCompoundTag("Candidate"));
        travelling = Signal.read(tag.getCompoundTag("Travelling"));
        remaining = MathHelper.clamp(tag.getInteger("Remaining"), 0, 16);
        showParticle = resend && travelling != null;
    }

    public static final class Signal {
        public final Event event;
        public final Vec3d origin;
        private final int frequency;
        @Nullable private final UUID source;
        private final float distance;
        private final long tick;

        private Signal(Event event, int frequency, Vec3d origin, @Nullable UUID source, float distance, long tick) {
            this.event = event;
            this.frequency = frequency;
            this.origin = origin;
            this.source = source;
            this.distance = distance;
            this.tick = tick;
        }

        @Nullable
        public Entity source(WorldServer world) {
            return source == null ? null : world.getEntityFromUuid(source);
        }

        public NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setString("Event", event.name());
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
            if (!tag.hasKey("Event", 8)) return null;
            Event event;
            try {
                event = Event.valueOf(tag.getString("Event"));
            } catch (IllegalArgumentException exception) {
                return null;
            }
            return new Signal(event, MathHelper.clamp(tag.getInteger("Frequency"), 0, 15),
                    new Vec3d(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z")),
                    tag.hasUniqueId("Source") ? tag.getUniqueId("Source") : null,
                    MathHelper.clamp(tag.getFloat("Distance"), 0.0F, 16.0F), tag.getLong("Tick"));
        }
    }
}
