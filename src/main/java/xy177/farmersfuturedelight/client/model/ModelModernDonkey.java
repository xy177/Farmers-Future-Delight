package xy177.farmersfuturedelight.client.model;

import net.minecraft.client.model.ModelBase;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.AbstractChestHorse;
import net.minecraft.util.math.MathHelper;

public final class ModelModernDonkey extends ModelBase {
    private final AnimatedEntityModelParts model;
    private final boolean saddle;
    private final AnimatedEntityModelParts.Part body;
    private final AnimatedEntityModelParts.Part neck;
    private final AnimatedEntityModelParts.Part leftFront;
    private final AnimatedEntityModelParts.Part rightFront;
    private final AnimatedEntityModelParts.Part leftHind;
    private final AnimatedEntityModelParts.Part rightHind;
    private final AnimatedEntityModelParts.Part tail;
    private final AnimatedEntityModelParts.Part leftChest;
    private final AnimatedEntityModelParts.Part rightChest;
    private final AnimatedEntityModelParts.Part leftRein;
    private final AnimatedEntityModelParts.Part rightRein;
    private float partialTicks;

    public ModelModernDonkey(String variant, boolean saddle) {
        this.saddle = saddle;
        textureWidth = textureHeight = 64;
        model = new AnimatedEntityModelParts(this, "equine", saddle ? variant + "_saddle" : variant);
        body = model.part("body");
        neck = model.part("head_parts");
        leftFront = model.part("left_front_leg");
        rightFront = model.part("right_front_leg");
        leftHind = model.part("left_hind_leg");
        rightHind = model.part("right_hind_leg");
        tail = model.part("tail");
        leftChest = model.part("left_chest");
        rightChest = model.part("right_chest");
        leftRein = saddle ? model.part("left_saddle_line") : null;
        rightRein = saddle ? model.part("right_saddle_line") : null;
    }

    @Override
    public void setLivingAnimations(EntityLivingBase entity, float swing, float amount, float partial) {
        partialTicks = partial;
    }

    @Override
    public void setRotationAngles(float swing, float amount, float age, float yaw, float pitch, float scale, Entity entity) {
        AbstractChestHorse horse = (AbstractChestHorse) entity;
        model.reset();
        float eating = horse.getGrassEatingAmount(partialTicks);
        float standing = horse.getRearingAmount(partialTicks);
        float feeding = horse.getMouthOpennessAngle(partialTicks);
        float idle = 1.0F - Math.max(standing, eating);
        float headPitch = pitch * 0.017453292F;
        if (amount > 0.2F) headPitch += MathHelper.cos(swing * 0.8F) * 0.15F * amount;
        float headYaw = MathHelper.clamp(yaw, -20.0F, 20.0F) * 0.017453292F;
        float bob = MathHelper.sin(age) * 0.05F;
        neck.setXRotation(standing * (0.2617994F + headPitch) + eating * (2.1816616F + bob)
                + idle * (0.5235988F + headPitch + feeding * bob));
        neck.setYRotation((standing + idle) * headYaw);
        neck.offsetPosition(0.0F, -8.0F * standing * (1.0F - eating) + 7.0F * eating, 8.0F * standing);
        body.setXRotation(-0.7853982F * standing);

        float leg = MathHelper.cos((horse.isInWater() ? 0.2F : 1.0F) * swing * 0.6662F + (float) Math.PI);
        float stride = leg * amount * (1.0F - standing);
        float rearBob = MathHelper.cos(age * 0.6F + (float) Math.PI);
        leftHind.setXRotation(0.2617994F * standing - stride * 0.5F);
        rightHind.setXRotation(0.2617994F * standing + stride * 0.5F);
        leftFront.setXRotation((-1.0471976F + rearBob) * standing + stride * 0.8F);
        rightFront.setXRotation((-1.0471976F - rearBob) * standing - stride * 0.8F);
        leftFront.offsetPosition(0.0F, -12.0F * standing, 4.0F * standing);
        rightFront.offsetPosition(0.0F, -12.0F * standing, 4.0F * standing);

        tail.setXRotation(0.5235988F + amount * 0.75F);
        tail.setYRotation(horse.tailCounter > 0 ? MathHelper.cos(age * 0.7F) : 0.0F);
        tail.offsetPosition(0.0F, amount, amount * 2.0F);
        leftChest.visible = rightChest.visible = !saddle && horse.hasChest();
        if (saddle) leftRein.visible = rightRein.visible = horse.isBeingRidden();
    }

    @Override
    public void render(Entity entity, float swing, float amount, float age, float yaw, float pitch, float scale) {
        setRotationAngles(swing, amount, age, yaw, pitch, scale, entity);
        model.render(scale);
    }
}
