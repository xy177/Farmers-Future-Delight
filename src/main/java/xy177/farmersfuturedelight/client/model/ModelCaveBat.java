package xy177.farmersfuturedelight.client.model;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.ModelBase;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityBat;

public final class ModelCaveBat extends ModelBase {
    private final AnimatedEntityModelParts parts;
    private final AnimatedEntityModelParts.Animation flying;
    private final AnimatedEntityModelParts.Animation resting;
    private final Map<EntityBat, Integer> flightStartTicks = new WeakHashMap<>();

    public ModelCaveBat() {
        textureWidth = 32;
        textureHeight = 32;
        parts = new AnimatedEntityModelParts(this, "bat", "bat");
        flying = parts.animation("flying");
        resting = parts.animation("resting");
    }

    @Override
    public void render(Entity entity, float swing, float amount, float age, float yaw, float pitch, float scale) {
        EntityBat bat = (EntityBat) entity;
        parts.reset();
        if (bat.getIsBatHanging()) {
            flightStartTicks.remove(bat);
            parts.part("head").setYRotation(yaw * ((float) Math.PI / 180.0F));
            resting.apply(0.0F, 1.0F);
        } else {
            int startTick = flightStartTicks.computeIfAbsent(bat, key -> key.ticksExisted);
            flying.apply(age - startTick, 1.0F);
        }
        parts.render(scale);
    }
}
