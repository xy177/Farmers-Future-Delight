package xy177.farmersfuturedelight.common.entity;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

final class FFDMountFlightInput {
    private FFDMountFlightInput() {
    }

    static Vec3d fromPlayer(EntityPlayer rider, boolean jumping) {
        float strafe = rider.moveStrafing;
        float forwardInput = rider.moveForward;
        float length = MathHelper.sqrt(strafe * strafe + forwardInput * forwardInput);
        if (length > 0.0F) {
            float direction = strafe / length;
            float ratio = Math.min(Math.abs(strafe), Math.abs(forwardInput))
                    / Math.max(Math.abs(strafe), Math.abs(forwardInput));
            strafe = direction * Math.min(length * MathHelper.sqrt(1.0F + ratio * ratio), 1.0F);
        }
        float forward = 0.0F;
        float vertical = 0.0F;
        if (forwardInput != 0.0F) {
            Vec3d look = FFDLeashes.rotateAttachment(new Vec3d(1.0D, 0.0D, 0.0D),
                    rider.rotationPitch * 0.017453292F);
            float direction = forwardInput < 0.0F ? -0.5F : 1.0F;
            forward = (float) look.x * direction;
            vertical = (float) look.z * direction;
        }
        if (jumping) vertical += 0.5F;
        return new Vec3d(strafe, vertical, forward);
    }
}
