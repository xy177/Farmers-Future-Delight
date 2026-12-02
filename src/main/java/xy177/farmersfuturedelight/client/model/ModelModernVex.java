package xy177.farmersfuturedelight.client.model;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntityVex;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.MathHelper;

public final class ModelModernVex extends ModelBase {
    private static final float RADIANS = (float) Math.PI / 180.0F;
    private final AnimatedEntityModelParts parts;
    private final AnimatedEntityModelParts.Part root;
    private final AnimatedEntityModelParts.Part body;
    private final AnimatedEntityModelParts.Part head;
    private final AnimatedEntityModelParts.Part rightArm;
    private final AnimatedEntityModelParts.Part leftArm;
    private final AnimatedEntityModelParts.Part rightWing;
    private final AnimatedEntityModelParts.Part leftWing;

    public ModelModernVex() {
        textureWidth = 32;
        textureHeight = 32;
        parts = new AnimatedEntityModelParts(this, "vex", "vex");
        root = parts.part("root");
        body = parts.part("body");
        head = parts.part("head");
        rightArm = parts.part("right_arm");
        leftArm = parts.part("left_arm");
        rightWing = parts.part("right_wing");
        leftWing = parts.part("left_wing");
    }

    @Override
    public void setRotationAngles(float swing, float amount, float age, float yaw, float pitch, float scale, Entity entity) {
        EntityVex vex = (EntityVex) entity;
        parts.reset();
        head.addRotation(pitch * RADIANS, yaw * RADIANS, 0.0F);
        float armSway = MathHelper.cos(age * 5.5F * RADIANS) * 0.1F;
        rightArm.addRotation(0.0F, 0.0F, 0.62831855F + armSway);
        leftArm.addRotation(0.0F, 0.0F, -0.62831855F - armSway);
        if (vex.isCharging()) {
            boolean mainHand = !vex.getHeldItemMainhand().isEmpty();
            boolean offHand = !vex.getHeldItemOffhand().isEmpty();
            boolean unarmed = !mainHand && !offHand;
            boolean rightIsPrimary = vex.getPrimaryHand() == EnumHandSide.RIGHT;
            float armPitch = unarmed ? -1.2217305F : 3.6651914F;
            if (unarmed || (rightIsPrimary ? mainHand : offHand)) {
                rightArm.addRotation(armPitch, 0.2617994F, -1.0995574F - 2.0F * armSway);
            }
            if (unarmed || (rightIsPrimary ? offHand : mainHand)) {
                leftArm.addRotation(armPitch, -0.2617994F, 1.0995574F + 2.0F * armSway);
            }
        } else {
            body.addRotation(0.15707964F, 0.0F, 0.0F);
        }
        float wingYaw = 1.0995574F + MathHelper.cos(age * 45.836624F * RADIANS) * RADIANS * 16.2F;
        leftWing.addRotation(0.47123888F, wingYaw, -0.47123888F);
        rightWing.addRotation(0.47123888F, -wingYaw, 0.47123888F);
    }

    @Override
    public void render(Entity entity, float swing, float amount, float age, float yaw, float pitch, float scale) {
        setRotationAngles(swing, amount, age, yaw, pitch, scale, entity);
        parts.render(scale);
    }

    public void translateToHand(EnumHandSide hand, float scale) {
        boolean right = hand == EnumHandSide.RIGHT;
        root.applyTransform(scale);
        body.applyTransform(scale);
        (right ? rightArm : leftArm).applyTransform(scale);
        GlStateManager.scale(0.55F, 0.55F, 0.55F);
        GlStateManager.translate(right ? 0.046875D : -0.046875D, -0.15625D, 0.078125D);
    }
}
