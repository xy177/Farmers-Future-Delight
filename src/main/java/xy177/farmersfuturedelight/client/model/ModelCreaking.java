package xy177.farmersfuturedelight.client.model;

import java.util.Collections;
import net.minecraft.client.model.ModelBase;
import net.minecraft.entity.Entity;
import xy177.farmersfuturedelight.common.entity.EntityCreaking;

public final class ModelCreaking extends ModelBase {
    private final AnimatedEntityModelParts parts;
    private final AnimatedEntityModelParts.Part head;
    private final AnimatedEntityModelParts.Animation walk;
    private final AnimatedEntityModelParts.Animation attack;
    private final AnimatedEntityModelParts.Animation invulnerable;
    private final AnimatedEntityModelParts.Animation death;

    public ModelCreaking() {
        textureWidth = textureHeight = 64;
        parts = new AnimatedEntityModelParts(this, "creaking", "creaking");
        head = parts.part("head");
        walk = parts.animation("walk");
        attack = parts.animation("attack");
        invulnerable = parts.animation("invulnerable");
        death = parts.animation("death");
    }

    @Override
    public void render(Entity entity, float swing, float distance, float age, float yaw, float pitch, float scale) {
        EntityCreaking creaking = (EntityCreaking) entity;
        parts.reset();
        head.setXRotation((float) Math.toRadians(pitch));
        head.setYRotation((float) Math.toRadians(yaw));
        float partial = age - creaking.ticksExisted;
        if (creaking.canMove()) {
            walk.apply(swing, Math.min(1.0F, distance));
        }
        if (creaking.attackAge() < 15.0F) {
            attack.apply(creaking.attackAge() + partial, 1.0F);
        }
        if (creaking.invulnerabilityAge() < 6.0F) {
            invulnerable.apply(creaking.invulnerabilityAge() + partial, 1.0F);
        }
        if (creaking.isTearingDown()) {
            death.apply(creaking.deathTime + partial, 1.0F);
        }
        parts.render(scale);
    }

    public void renderEyes(float scale) {
        parts.render(scale, Collections.singleton("head"));
    }
}
