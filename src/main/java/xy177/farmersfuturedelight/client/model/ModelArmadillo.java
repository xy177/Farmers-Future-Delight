package xy177.farmersfuturedelight.client.model;

import net.minecraft.client.model.ModelBase;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import xy177.farmersfuturedelight.common.entity.EntityArmadillo;

public final class ModelArmadillo extends ModelBase {
    private final AnimatedEntityModelParts model;
    private final AnimatedEntityModelParts.Animation walk;
    private final AnimatedEntityModelParts.Animation rollUp;
    private final AnimatedEntityModelParts.Animation rollOut;
    private final AnimatedEntityModelParts.Animation peek;

    public ModelArmadillo(boolean baby) {
        model = new AnimatedEntityModelParts(this, "armadillo", baby ? "baby" : "adult");
        String prefix = baby ? "baby_" : "";
        walk = model.animation(prefix + "walk");
        rollUp = model.animation(prefix + "roll_up");
        rollOut = model.animation(prefix + "roll_out");
        peek = model.animation(prefix + "peek");
    }

    @Override
    public void render(Entity entity, float swing, float amount, float age, float yaw, float pitch, float scale) {
        EntityArmadillo armadillo = (EntityArmadillo) entity;
        float partial = age - armadillo.ticksExisted;
        float stateTime = armadillo.stateTime(partial);
        int state = armadillo.state();
        boolean hiding = state == EntityArmadillo.SCARED
                || state == EntityArmadillo.ROLLING && stateTime >= 6.0F
                || state == EntityArmadillo.UNROLLING && stateTime < 26.0F;
        model.reset();
        model.part("body").visible = !hiding;
        model.part("left_hind_leg").visible = !hiding;
        model.part("right_hind_leg").visible = !hiding;
        model.part("tail").visible = !hiding;
        model.part("cube").visible = hiding;
        if (!hiding) {
            AnimatedEntityModelParts.Part head = model.part("head");
            head.setXRotation(MathHelper.clamp(pitch, -22.5F, 25.0F) * 0.017453292F);
            head.setYRotation(MathHelper.clamp(yaw, -32.5F, 32.5F) * 0.017453292F);
            walk.apply(swing * 16.5F, Math.min(amount * 2.5F, 1.0F));
        }
        if (state == EntityArmadillo.ROLLING) rollUp.apply(stateTime, 1.0F);
        else if (state == EntityArmadillo.UNROLLING) rollOut.apply(stateTime, 1.0F);
        else if (state == EntityArmadillo.SCARED) peek.apply(armadillo.peekTime(partial), 1.0F);
        model.render(scale);
    }
}
