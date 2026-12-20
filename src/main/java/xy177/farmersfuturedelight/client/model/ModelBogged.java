package xy177.farmersfuturedelight.client.model;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.model.ModelSkeleton;
import net.minecraft.entity.Entity;
import xy177.farmersfuturedelight.common.entity.EntityBogged;

public final class ModelBogged extends ModelSkeleton {
    private static final Set<String> SHEARED_PARTS = new HashSet<>(Arrays.asList(
            "head", "hat", "body", "right_arm", "left_arm", "right_leg", "left_leg"));
    private final AnimatedEntityModelParts mesh;

    public ModelBogged(boolean overlay) {
        super(overlay ? 0.2F : 0.0F, overlay);
        mesh = new AnimatedEntityModelParts(this, "bogged", overlay ? "overlay" : "body");
    }

    @Override
    public void render(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                       float headYaw, float headPitch, float scale) {
        setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, headYaw, headPitch, scale, entity);
        mesh.reset();
        mesh.part("head").copyTransform(bipedHead);
        mesh.part("body").copyTransform(bipedBody);
        mesh.part("right_arm").copyTransform(bipedRightArm);
        mesh.part("left_arm").copyTransform(bipedLeftArm);
        mesh.part("right_leg").copyTransform(bipedRightLeg);
        mesh.part("left_leg").copyTransform(bipedLeftLeg);
        mesh.render(scale, ((EntityBogged) entity).isSheared() ? SHEARED_PARTS : null);
    }
}
