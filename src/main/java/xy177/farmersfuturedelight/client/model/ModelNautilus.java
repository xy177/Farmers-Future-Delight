package xy177.farmersfuturedelight.client.model;

import net.minecraft.client.model.ModelBase;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import xy177.farmersfuturedelight.common.entity.EntityNautilus;

public final class ModelNautilus extends ModelBase {
    private static final float RADIANS = (float) Math.PI / 180.0F;
    private final AnimatedEntityModelParts parts;
    private final AnimatedEntityModelParts.Animation swimming;
    private final AnimatedEntityModelParts.Part corals;

    public ModelNautilus(String layer) {
        parts = new AnimatedEntityModelParts(this, "nautilus", layer);
        swimming = parts.animation("swimming");
        corals = "coral".equals(layer) ? parts.part("corals") : null;
    }

    @Override
    public void render(Entity entity, float swing, float amount, float age,
                       float yaw, float pitch, float scale) {
        parts.reset();
        if (corals != null) corals.hideSubtree = !((EntityNautilus) entity).getBodyArmor().isEmpty();
        AnimatedEntityModelParts.Part body = parts.part("body");
        body.setYRotation(MathHelper.clamp(yaw, -10.0F, 10.0F) * RADIANS);
        body.setXRotation(MathHelper.clamp(pitch, -10.0F, 10.0F) * RADIANS);
        swimming.apply((swing + age / 5.0F) * 2.0F, Math.min((amount + 0.2F) * 3.0F, 1.0F));
        parts.render(scale);
    }
}
