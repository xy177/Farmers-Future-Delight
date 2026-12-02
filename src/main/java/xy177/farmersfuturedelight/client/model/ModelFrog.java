package xy177.farmersfuturedelight.client.model;

import net.minecraft.client.model.ModelBase;
import net.minecraft.entity.Entity;
import xy177.farmersfuturedelight.common.entity.EntityFrog;

public final class ModelFrog extends ModelBase {
    private final AnimatedEntityModelParts model = new AnimatedEntityModelParts(this, "frog");
    private final AnimatedEntityModelParts.Part croakingBody = model.part("croaking_body");
    private final AnimatedEntityModelParts.Animation jump = model.animation("jump");
    private final AnimatedEntityModelParts.Animation croak = model.animation("croak");
    private final AnimatedEntityModelParts.Animation tongue = model.animation("tongue");
    private final AnimatedEntityModelParts.Animation walk = model.animation("walk");
    private final AnimatedEntityModelParts.Animation swim = model.animation("swim");
    private final AnimatedEntityModelParts.Animation idleWater = model.animation("idle_water");

    @Override
    public void render(Entity entity, float swing, float amount, float age, float yaw, float pitch, float scale) {
        EntityFrog frog = (EntityFrog) entity;
        model.reset();
        float partial = age - frog.ticksExisted;
        float actionTicks = frog.getActionTicks(partial);
        int action = frog.getFrogAction();
        if (action == EntityFrog.JUMP) jump.apply(actionTicks, 1.0F);
        if (action == EntityFrog.CROAK) croak.apply(actionTicks, 1.0F);
        if (action == EntityFrog.TONGUE) tongue.apply(actionTicks, 1.0F);
        float weight = Math.min(amount * 2.5F, 1.0F);
        if (frog.isInWater()) swim.apply(swing, weight);
        else walk.apply(swing * 1.5F, weight);
        float idleTicks = frog.getIdleSwimTicks(partial);
        if (idleTicks >= 0.0F) idleWater.apply(idleTicks, 1.0F);
        croakingBody.visible = action == EntityFrog.CROAK;
        model.render(scale);
    }
}
