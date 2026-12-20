package xy177.farmersfuturedelight.client.model;

import com.google.common.collect.ImmutableSet;
import java.util.Set;
import net.minecraft.client.model.ModelBase;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import xy177.farmersfuturedelight.common.entity.EntityCamel;

public final class ModelCamel extends ModelBase {
    private static final float RADIANS = (float) Math.PI / 180.0F;
    private static final Set<String> BODY = ImmutableSet.of("body", "hump", "tail", "head", "left_ear", "right_ear",
            "left_front_leg", "right_front_leg", "left_hind_leg", "right_hind_leg");
    private static final Set<String> EQUIPMENT = ImmutableSet.of("saddle", "bridle", "reins");
    private final AnimatedEntityModelParts parts;
    private final AnimatedEntityModelParts.Animation walk;
    private final AnimatedEntityModelParts.Animation sit;
    private final AnimatedEntityModelParts.Animation sitting;
    private final AnimatedEntityModelParts.Animation stand;
    private final AnimatedEntityModelParts.Animation idle;
    private final AnimatedEntityModelParts.Animation dash;

    public ModelCamel(boolean baby) {
        this(baby, false);
    }

    public ModelCamel(boolean baby, boolean husk) {
        textureWidth = textureHeight = baby ? 64 : 128;
        String name = husk ? "husk" : baby ? "baby" : "adult";
        parts = new AnimatedEntityModelParts(this, "camel", name);
        walk = parts.animation(name + "_walk");
        sit = parts.animation(name + "_sit");
        sitting = parts.animation(name + "_sit_pose");
        stand = parts.animation(name + "_standup");
        idle = parts.animation(name + "_idle");
        dash = parts.animation(name + "_dash");
    }

    @Override
    public void render(Entity entity, float limbSwing, float limbSwingAmount, float age,
                       float yaw, float pitch, float scale) {
        EntityCamel camel = (EntityCamel) entity;
        pose(camel, age, yaw, pitch);
        parts.render(scale, BODY);
    }

    public void renderEquipment(EntityCamel camel, float age, float yaw, float pitch, float scale) {
        pose(camel, age, yaw, pitch);
        parts.part("reins").visible = camel.isBeingRidden();
        parts.render(scale, EQUIPMENT);
    }

    public void pose(EntityCamel camel, float age, float yaw, float pitch) {
        parts.reset();
        float partial = MathHelper.clamp(age - camel.ticksExisted, 0.0F, 1.0F);
        yaw = MathHelper.clamp(yaw, -30.0F, 30.0F);
        pitch = MathHelper.clamp(pitch, -25.0F, 45.0F);
        if (camel.getDashCooldown() > 0) {
            pitch = MathHelper.clamp(pitch + 45.0F * camel.getDashCooldown() / 55.0F, -25.0F, 70.0F);
        }
        parts.part("head").addRotation(pitch * RADIANS, yaw * RADIANS, 0.0F);
        walk.apply(camel.getStride(partial) * 2.0F, Math.min(1.0F, camel.getStrideAmount(partial) * 2.5F));
        float poseTicks = camel.getPoseAnimationTicks(age);
        switch (camel.getPoseAnimation()) {
            case SIT_DOWN: sit.apply(poseTicks, 1.0F); break;
            case SITTING: sitting.apply(poseTicks, 1.0F); break;
            case STAND_UP: stand.apply(poseTicks, 1.0F); break;
            default: break;
        }
        idle.apply(age - camel.idleAnimationStart(), 1.0F);
        if (camel.isDashing()) dash.apply(age - camel.dashAnimationStart(), 1.0F);
    }
}
