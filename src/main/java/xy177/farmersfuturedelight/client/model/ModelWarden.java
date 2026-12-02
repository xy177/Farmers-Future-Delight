package xy177.farmersfuturedelight.client.model;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.ModelBase;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import xy177.farmersfuturedelight.common.entity.EntityWarden;
import xy177.farmersfuturedelight.common.entity.EntityWarden.Action;

public final class ModelWarden extends ModelBase {
    private static final float RADIANS = (float) Math.PI / 180.0F;
    private final AnimatedEntityModelParts parts;
    private final AnimatedEntityModelParts.Part body;
    private final AnimatedEntityModelParts.Part head;
    private final AnimatedEntityModelParts.Part leftLeg;
    private final AnimatedEntityModelParts.Part rightLeg;
    private final AnimatedEntityModelParts.Part leftArm;
    private final AnimatedEntityModelParts.Part rightArm;
    private final AnimatedEntityModelParts.Part leftTendril;
    private final AnimatedEntityModelParts.Part rightTendril;
    private final Map<Action, AnimatedEntityModelParts.Animation> actions = new EnumMap<>(Action.class);

    public ModelWarden() {
        textureWidth = textureHeight = 128;
        parts = new AnimatedEntityModelParts(this, "warden", "warden");
        body = parts.part("body");
        head = parts.part("head");
        leftLeg = parts.part("left_leg");
        rightLeg = parts.part("right_leg");
        leftArm = parts.part("left_arm");
        rightArm = parts.part("right_arm");
        leftTendril = parts.part("left_tendril");
        rightTendril = parts.part("right_tendril");
        actions.put(Action.EMERGING, parts.animation("emerge"));
        actions.put(Action.DIGGING, parts.animation("dig"));
        actions.put(Action.SNIFFING, parts.animation("sniff"));
        actions.put(Action.ROARING, parts.animation("roar"));
        actions.put(Action.MELEE, parts.animation("attack"));
        actions.put(Action.SONIC, parts.animation("sonic_boom"));
    }

    @Override
    public void render(Entity entity, float swing, float amount, float age, float yaw, float pitch, float scale) {
        pose((EntityWarden) entity, swing, amount, age, yaw, pitch);
        parts.render(scale);
    }

    private void pose(EntityWarden warden, float swing, float amount, float age, float yaw, float pitch) {
        parts.reset();
        float phase = swing * 0.8662F;
        float walkWeight = Math.min(0.5F, amount * 3.0F);
        float leanWeight = Math.min(0.35F, walkWeight);
        float walkSin = MathHelper.sin(phase);
        float walkCos = MathHelper.cos(phase);
        float idleSin = MathHelper.sin(age * 0.1F);
        float idleCos = MathHelper.cos(age * 0.1F);
        head.addRotation(pitch * RADIANS - 1.2F * walkSin * leanWeight + 0.06F * idleSin,
                yaw * RADIANS, 0.3F * walkSin * walkWeight + 0.06F * idleCos);
        body.addRotation(walkCos * leanWeight + 0.025F * idleCos, 0.0F,
                0.1F * walkSin * walkWeight + 0.025F * idleSin);
        leftLeg.addRotation(walkCos * walkWeight, 0.0F, 0.0F);
        rightLeg.addRotation(-walkCos * walkWeight, 0.0F, 0.0F);
        leftArm.addRotation(-0.8F * walkCos * walkWeight, 0.0F, 0.0F);
        rightArm.addRotation(-0.8F * walkSin * walkWeight, 0.0F, 0.0F);
        float partialTicks = age - warden.ticksExisted;
        float tendril = warden.getTendrilAnimation(partialTicks) * MathHelper.cos(age * 2.25F) * (float) Math.PI * 0.1F;
        leftTendril.addRotation(tendril, 0.0F, 0.0F);
        rightTendril.addRotation(-tendril, 0.0F, 0.0F);
        AnimatedEntityModelParts.Animation action = actions.get(warden.getAction());
        if (action != null) action.apply(warden.getActionAge(partialTicks), 1.0F);
    }

    public void renderGlow(float scale, Set<String> meshes) {
        parts.render(scale, meshes);
    }
}
