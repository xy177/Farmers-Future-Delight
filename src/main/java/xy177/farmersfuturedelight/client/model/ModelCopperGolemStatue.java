package xy177.farmersfuturedelight.client.model;

import net.minecraft.client.model.ModelBase;
import xy177.farmersfuturedelight.common.block.BlockCopperGolemStatue.Pose;

public final class ModelCopperGolemStatue extends ModelBase {
    private final AnimatedEntityModelParts[] poses = new AnimatedEntityModelParts[Pose.COUNT];

    public ModelCopperGolemStatue() {
        for (int i = 0; i < Pose.COUNT; i++) {
            Pose pose = Pose.fromId(i);
            AnimatedEntityModelParts mesh = new AnimatedEntityModelParts(this, "copper_golem",
                    pose == Pose.STANDING ? "body" : pose.getName());
            if (pose == Pose.STANDING) mesh.part("root").offsetPosition(0.0F, -24.0F, 0.0F);
            mesh.part("root").setZRotation((float) Math.PI);
            poses[pose.ordinal()] = mesh;
        }
    }

    public void render(Pose pose) {
        poses[pose.ordinal()].render(0.0625F);
    }
}
