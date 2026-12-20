package xy177.farmersfuturedelight.common.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityLookHelper;
import net.minecraft.util.math.MathHelper;

final class FFDSwimmingLookHelper extends EntityLookHelper {
    private final EntityLiving swimmer;
    private double targetX;
    private double targetY;
    private double targetZ;
    private float maxYawChange;
    private float maxPitchChange;
    private final int lookDuration;
    private int remainingLookTicks;

    FFDSwimmingLookHelper(EntityLiving swimmer, int lookDuration) {
        super(swimmer);
        this.swimmer = swimmer;
        this.lookDuration = lookDuration;
    }

    @Override
    public void setLookPositionWithEntity(Entity entity, float deltaYaw, float deltaPitch) {
        targetX = entity.posX;
        targetY = entity instanceof EntityLivingBase
                ? entity.posY + entity.getEyeHeight()
                : (entity.getEntityBoundingBox().minY
                + entity.getEntityBoundingBox().maxY) * 0.5D;
        targetZ = entity.posZ;
        maxYawChange = deltaYaw;
        maxPitchChange = deltaPitch;
        remainingLookTicks = lookDuration;
    }

    @Override
    public void setLookPosition(double x, double y, double z,
                                float deltaYaw, float deltaPitch) {
        targetX = x;
        targetY = y;
        targetZ = z;
        maxYawChange = deltaYaw;
        maxPitchChange = deltaPitch;
        remainingLookTicks = lookDuration;
    }

    @Override
    public void onUpdateLook() {
        if (remainingLookTicks > 0) {
            --remainingLookTicks;
            double x = targetX - swimmer.posX;
            double y = targetY - (swimmer.posY + swimmer.getEyeHeight());
            double z = targetZ - swimmer.posZ;
            double horizontal = Math.sqrt(x * x + z * z);
            float yaw = (float) (MathHelper.atan2(z, x) * 57.295776D) - 70.0F;
            float pitch = (float) (-(MathHelper.atan2(y, horizontal) * 57.295776D))
                    + 10.0F;
            swimmer.rotationYawHead = rotateTowards(swimmer.rotationYawHead,
                    yaw, maxYawChange);
            swimmer.rotationPitch = rotateTowards(swimmer.rotationPitch,
                    pitch, maxPitchChange);
        } else {
            if (swimmer.getNavigator().noPath()) {
                swimmer.rotationPitch = rotateTowards(swimmer.rotationPitch, 0.0F, 5.0F);
            }
            swimmer.rotationYawHead = rotateTowards(swimmer.rotationYawHead,
                    swimmer.renderYawOffset, 10.0F);
        }
        float difference = MathHelper.wrapDegrees(
                swimmer.rotationYawHead - swimmer.renderYawOffset);
        if (difference < -10.0F) {
            swimmer.renderYawOffset -= 4.0F;
        } else if (difference > 10.0F) {
            swimmer.renderYawOffset += 4.0F;
        }
    }

    public static float rotateTowards(float current, float target, float maximum) {
        float difference = MathHelper.wrapDegrees(target - current);
        return current + MathHelper.clamp(difference, -maximum, maximum);
    }
}
