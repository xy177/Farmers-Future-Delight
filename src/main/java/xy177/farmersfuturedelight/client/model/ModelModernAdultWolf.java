package xy177.farmersfuturedelight.client.model;

import net.minecraft.client.model.ModelWolf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.util.math.MathHelper;

public final class ModelModernAdultWolf extends ModelWolf {
    private static final float DEGREES = (float) Math.PI / 180.0F;
    private final AnimatedEntityModelParts model;
    private float partialTicks;

    public ModelModernAdultWolf() {
        this(false);
    }

    public ModelModernAdultWolf(boolean armor) {
        model = new AnimatedEntityModelParts(this, "wolf", armor ? "armor" : "adult");
    }

    @Override
    public void setLivingAnimations(EntityLivingBase entity, float swing, float amount, float partial) {
        super.setLivingAnimations(entity, swing, amount, partial);
        partialTicks = partial;
    }

    @Override
    public void render(Entity entity, float swing, float amount, float tail, float yaw, float pitch, float scale) {
        if (!usesAdultModel(entity)) {
            super.render(entity, swing, amount, tail, yaw, pitch, scale);
            return;
        }
        renderAdult((EntityWolf) entity, swing, amount, partialTicks, tail, yaw, pitch, scale);
    }

    public static boolean usesAdultModel(Entity entity) {
        return entity.getClass() == EntityWolf.class && !((EntityWolf) entity).isChild();
    }

    public void renderAdult(EntityWolf wolf, float swing, float amount, float partial, float tailAngle,
                            float yaw, float pitch, float scale) {
        model.reset();
        AnimatedEntityModelParts.Part head = model.part("head");
        AnimatedEntityModelParts.Part body = model.part("body");
        AnimatedEntityModelParts.Part upperBody = model.part("upper_body");
        AnimatedEntityModelParts.Part tail = model.part("tail");
        AnimatedEntityModelParts.Part rightHind = model.part("right_hind_leg");
        AnimatedEntityModelParts.Part leftHind = model.part("left_hind_leg");
        AnimatedEntityModelParts.Part rightFront = model.part("right_front_leg");
        AnimatedEntityModelParts.Part leftFront = model.part("left_front_leg");
        float stride = MathHelper.cos(swing * 0.6662F) * 1.4F * amount;
        tail.setYRotation(wolf.isAngry() ? 0.0F : stride);
        if (wolf.isSitting()) {
            body.offsetPosition(0.0F, 4.0F, -2.0F);
            body.setXRotation(0.7853982F);
            upperBody.offsetPosition(0.0F, 2.0F, 0.0F);
            upperBody.setXRotation(1.2566371F);
            tail.offsetPosition(0.0F, 9.0F, -2.0F);
            rightHind.offsetPosition(0.0F, 6.7F, -5.0F);
            leftHind.offsetPosition(0.0F, 6.7F, -5.0F);
            rightHind.setXRotation(4.712389F);
            leftHind.setXRotation(4.712389F);
            rightFront.offsetPosition(0.01F, 1.0F, 0.0F);
            leftFront.offsetPosition(-0.01F, 1.0F, 0.0F);
            rightFront.setXRotation(5.811947F);
            leftFront.setXRotation(5.811947F);
        } else {
            float opposite = MathHelper.cos(swing * 0.6662F + (float) Math.PI) * 1.4F * amount;
            rightHind.setXRotation(stride);
            leftHind.setXRotation(opposite);
            rightFront.setXRotation(opposite);
            leftFront.setXRotation(stride);
        }
        body.addRotation(0.0F, 0.0F, wolf.getShakeAngle(partial, -0.16F));
        upperBody.addRotation(0.0F, 0.0F, wolf.getShakeAngle(partial, -0.08F));
        model.part("real_head").addRotation(0.0F, 0.0F,
                wolf.getInterestedAngle(partial) + wolf.getShakeAngle(partial, 0.0F));
        model.part("real_tail").addRotation(0.0F, 0.0F, wolf.getShakeAngle(partial, -0.2F));
        head.setXRotation(pitch * DEGREES);
        head.setYRotation(yaw * DEGREES);
        tail.setXRotation(tailAngle);
        model.render(scale);
    }
}
