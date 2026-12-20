package xy177.farmersfuturedelight.client.model;

import java.util.Collections;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import xy177.farmersfuturedelight.common.entity.EntityCopperGolem;

public final class ModelCopperGolem extends ModelBase {
    private final AnimatedEntityModelParts parts;
    private final AnimatedEntityModelParts.Animation walk;
    private final AnimatedEntityModelParts.Animation walkItem;
    private final AnimatedEntityModelParts.Animation idle;
    private final AnimatedEntityModelParts.Animation[] interactions;

    public ModelCopperGolem() {
        parts = new AnimatedEntityModelParts(this, "copper_golem", "body");
        walk = parts.animation("walk");
        walkItem = parts.animation("walk_item");
        idle = parts.animation("idle");
        interactions = new AnimatedEntityModelParts.Animation[] {
                null, parts.animation("chest_interaction_noitem_get"),
                parts.animation("chest_interaction_noitem_noget"),
                parts.animation("chest_interaction_item_drop"),
                parts.animation("chest_interaction_item_nodrop")
        };
    }

    @Override
    public void render(Entity entity, float swing, float amount, float age, float yaw, float pitch, float scale) {
        EntityCopperGolem golem = (EntityCopperGolem) entity;
        parts.reset();
        parts.part("head").setXRotation(pitch * 0.017453292F);
        parts.part("head").setYRotation(yaw * 0.017453292F);
        boolean carrying = !golem.getHeldItemMainhand().isEmpty() || !golem.getHeldItemOffhand().isEmpty();
        (carrying ? walkItem : walk).apply(swing * 2.0F, Math.min(amount * 2.5F, 1.0F));
        if (golem.getAction() == EntityCopperGolem.IDLE) {
            float spin = golem.spinTime(age);
            if (spin >= 0.0F && spin < 45.0F) idle.apply(spin, 1.0F);
            if (carrying && amount < 0.01F) {
                parts.part("right_arm").limitXRotation(-0.87266463F);
                parts.part("left_arm").limitXRotation(-0.87266463F);
            }
        } else {
            interactions[golem.getAction()].apply(Math.max(0.0F, golem.actionTime(age)), 1.0F);
        }
        parts.render(scale);
    }

    public void renderEyes(float scale) {
        parts.render(scale, Collections.singleton("head"));
    }

    public void positionHand(float scale, boolean left, boolean idleAction) {
        parts.part("root").applyTransform(scale);
        parts.part("body").applyTransform(scale);
        parts.part(left ? "left_arm" : "right_arm").applyTransform(scale);
        if (idleAction) {
            GlStateManager.rotate(left ? 90.0F : -90.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.translate(0.0F, 0.0F, 0.125F);
        } else {
            GlStateManager.scale(0.55F, 0.55F, 0.55F);
            GlStateManager.translate(-0.125F, 0.3125F, -0.1875F);
        }
    }

    public void positionAntenna(float scale) {
        parts.part("root").applyTransform(scale);
        parts.part("body").applyTransform(scale);
        parts.part("head").applyTransform(scale);
        GlStateManager.translate(0.0F, -1.75F, 0.0F);
    }
}
