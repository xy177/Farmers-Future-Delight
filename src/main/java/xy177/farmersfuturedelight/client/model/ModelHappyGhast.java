package xy177.farmersfuturedelight.client.model;

import net.minecraft.client.model.ModelBase;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import xy177.farmersfuturedelight.common.entity.EntityHappyGhast;

public final class ModelHappyGhast extends ModelBase {
    private final AnimatedEntityModelParts model;
    private final AnimatedEntityModelParts harness;
    private final AnimatedEntityModelParts ropes;

    public ModelHappyGhast(boolean baby) {
        String form = baby ? "baby" : "adult";
        model = new AnimatedEntityModelParts(this, "happy_ghast", form);
        harness = new AnimatedEntityModelParts(this, "happy_ghast", form + "_harness");
        ropes = new AnimatedEntityModelParts(this, "happy_ghast", form + "_ropes");
    }

    @Override
    public void render(Entity entity, float swing, float amount, float age, float yaw, float pitch, float scale) {
        EntityHappyGhast ghast = (EntityHappyGhast) entity;
        model.reset();
        if (!ghast.getHarness().isEmpty()) model.part("body").setScale(0.9375F);
        animateTentacles(model, age);
        model.render(scale);
    }

    public void renderHarness(boolean ridden, float scale) {
        harness.reset();
        AnimatedEntityModelParts.Part goggles = harness.part("goggles");
        if (!ridden) {
            goggles.offsetPosition(0, -5, 0);
            goggles.setXRotation(-0.7854F);
        }
        harness.render(scale);
    }

    public void renderRopes(float age, float scale) {
        ropes.reset();
        animateTentacles(ropes, age);
        ropes.render(scale);
    }

    public static void animateTentacles(AnimatedEntityModelParts parts, float age) {
        for (int i = 0; i < 9; i++) {
            parts.part("tentacle" + i).setXRotation(0.2F * MathHelper.sin(age * 0.3F + i) + 0.4F);
        }
    }
}
