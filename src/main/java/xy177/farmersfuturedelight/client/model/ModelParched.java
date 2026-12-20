package xy177.farmersfuturedelight.client.model;

import net.minecraft.client.model.ModelSkeleton;
import net.minecraft.entity.Entity;

public final class ModelParched extends ModelSkeleton {
    private final AnimatedEntityModelParts mesh;

    public ModelParched() {
        super(0.0F, false);
        mesh = new AnimatedEntityModelParts(this, "parched", "body");
        bipedRightArm.rotationPointX = -5.5F;
        bipedLeftArm.rotationPointX = 5.5F;
        bipedRightLeg.rotationPointX = -2.0F;
        bipedLeftLeg.rotationPointX = 2.0F;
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
        mesh.render(scale);
    }
}
