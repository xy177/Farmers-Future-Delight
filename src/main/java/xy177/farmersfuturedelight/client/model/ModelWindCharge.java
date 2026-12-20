package xy177.farmersfuturedelight.client.model;

import net.minecraft.client.model.ModelBase;

public final class ModelWindCharge extends ModelBase {
    private final AnimatedEntityModelParts mesh = new AnimatedEntityModelParts(this, "wind_charge", "body");

    public void render(float age) {
        float angle = age * (16.0F * (float) Math.PI / 180.0F);
        mesh.reset();
        mesh.part("wind_charge").setYRotation(-angle);
        mesh.part("wind").setYRotation(angle);
        mesh.render(1.0F / 16.0F);
    }
}
