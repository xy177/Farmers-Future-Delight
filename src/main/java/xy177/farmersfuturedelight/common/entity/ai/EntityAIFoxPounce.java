package xy177.farmersfuturedelight.common.entity.ai;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityRabbit;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import xy177.farmersfuturedelight.common.entity.EntityFox;

public class EntityAIFoxPounce extends EntityAIBase {
    private static final double LEGACY_GROUND_STALK_SPEED = 1.5D / Math.sqrt(0.98D);
    private final EntityFox fox;
    private EntityLivingBase target;
    private boolean lookOnlyTick;

    public EntityAIFoxPounce(EntityFox fox) {
        this.fox = fox;
        setMutexBits(7);
    }

    @Override
    public boolean shouldExecute() {
        target = fox.getAttackTarget();
        return (target instanceof EntityChicken || target instanceof EntityRabbit)
                && target.isEntityAlive() && fox.onGround && !fox.isInWater() && !fox.isFaceplanted()
                && fox.getDistanceSq(target) > 36.0D;
    }

    @Override
    public boolean shouldContinueExecuting() {
        if (fox.isPouncing() && lookOnlyTick && !fox.isInWater()) {
            return true;
        }
        if (target == null || !target.isEntityAlive() || fox.getAttackTarget() != target || fox.isInWater()) {
            return false;
        }
        if (fox.isPouncing()) {
            return !fox.onGround || fox.motionY * fox.motionY >= 0.05D
                    || Math.abs(fox.rotationPitch) >= 15.0F;
        }
        return fox.isCrouching() || fox.getDistanceSq(target) > 36.0D || hasClearPath();
    }

    @Override
    public boolean isInterruptible() {
        return !fox.isPouncing();
    }

    @Override
    public void startExecuting() {
        fox.setSleeping(false);
        fox.setSitting(false);
    }

    @Override
    public void updateTask() {
        if (lookOnlyTick) {
            lookOnlyTick = false;
            if (!fox.isFaceplanted()) {
                lookAtPrey(60.0F, 90.0F);
                fox.setPouncePitch(fox.rotationPitch);
            }
            return;
        }
        if (!fox.isCrouching() && fox.getDistanceSq(target) > 36.0D) {
            lookAtPrey(fox.getHorizontalFaceSpeed(), fox.getVerticalFaceSpeed());
            fox.getNavigator().tryMoveToEntityLiving(target, fox.onGround ? LEGACY_GROUND_STALK_SPEED : 1.5D);
            return;
        }
        if (!fox.isCrouching()) {
            fox.getNavigator().clearPath();
            fox.setCrouching(true);
            fox.setInterested(true);
        }
        if (!fox.isPouncing()) {
            lookAtPrey(60.0F, 30.0F);
            if (fox.getCrouchAmount(1.0F) < 5.0F || !fox.onGround) {
                return;
            }
            if (!hasClearPath()) {
                fox.setCrouching(false);
                fox.setInterested(false);
                return;
            }
            Vec3d direction = target.getPositionVector().subtract(fox.getPositionVector()).normalize();
            fox.setInterested(false);
            fox.setPouncing(true);
            fox.addVelocity(direction.x * 0.8D, 0.9D, direction.z * 0.8D);
            fox.velocityChanged = true;
        }
        lookAtPrey(60.0F, 90.0F);
        lookOnlyTick = true;
        if (fox.motionY * fox.motionY < 0.03D && fox.rotationPitch != 0.0F) {
            fox.setPouncePitch(fox.rotationPitch * 0.8F);
        } else {
            double horizontal = Math.sqrt(fox.motionX * fox.motionX + fox.motionZ * fox.motionZ);
            double vertical = fox.motionY * (fox.onGround && fox.motionY > 0.0D ? 6.5D : 1.0D);
            fox.setPouncePitch((float) Math.toDegrees(Math.atan2(-vertical, horizontal)));
        }
        if (fox.getDistanceSq(target) <= 4.0D) {
            fox.attackEntityAsMob(target);
        } else if (fox.rotationPitch > 0.0F && fox.onGround && (float) fox.motionY != 0.0F
                && fox.world.getBlockState(fox.getPosition()).getBlock() == Blocks.SNOW_LAYER) {
            fox.faceplant();
        }
    }

    public void lookAtPrey(float yawSpeed, float pitchSpeed) {
        float eyeHeight = target.getEyeHeight();
        if (target.getClass() == EntityChicken.class) {
            eyeHeight = target.isChild() ? 0.28125F : 0.644F;
        }
        fox.getLookHelper().setLookPosition(target.posX, target.posY + eyeHeight, target.posZ, yawSpeed, pitchSpeed);
    }

    public boolean hasClearPath() {
        for (int step = 0; step < 6; step++) {
            double x = fox.posX + (target.posX - fox.posX) * step / 6.0D;
            double z = fox.posZ + (target.posZ - fox.posZ) * step / 6.0D;
            for (int y = 1; y <= 3; y++) {
                BlockPos pos = new BlockPos(x, fox.posY + y, z);
                if (!fox.world.getBlockState(pos).getBlock().isReplaceable(fox.world, pos)) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public void resetTask() {
        lookOnlyTick = false;
        fox.setPouncing(false);
        fox.setCrouching(false);
        fox.setInterested(false);
        target = null;
    }
}
