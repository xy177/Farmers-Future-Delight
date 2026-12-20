package xy177.farmersfuturedelight.client.model;

import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.ModelZombie;

public final class ModelFrostbite extends ModelZombie {
    public ModelFrostbite(float dilation) {
        super(dilation, false);
        bipedLeftArm = new ModelRenderer(this, 32, 48);
        bipedLeftArm.addBox(-1.0F, -2.0F, -2.0F, 4, 12, 4, dilation);
        bipedLeftArm.setRotationPoint(5.0F, 2.0F, 0.0F);
        bipedLeftLeg = new ModelRenderer(this, 16, 48);
        bipedLeftLeg.addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, dilation);
        bipedLeftLeg.setRotationPoint(1.9F, 12.0F, 0.0F);
    }
}
