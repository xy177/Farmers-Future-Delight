package xy177.farmersfuturedelight.client.model;

import net.minecraft.client.model.ModelBase;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;

public final class ModelTadpole extends ModelBase {
    private final AnimatedEntityModelParts model = new AnimatedEntityModelParts(this, "tadpole");
    private final AnimatedEntityModelParts.Part tail = model.part("tail");

    @Override
    public void render(Entity entity, float swing, float amount, float age, float yaw, float pitch, float scale) {
        model.reset();
        tail.setYRotation(-(entity.isInWater() ? 1.0F : 1.5F) * 0.25F * MathHelper.sin(0.3F * age));
        model.render(scale);
    }
}
