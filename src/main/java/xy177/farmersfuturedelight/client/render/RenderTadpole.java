package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelTadpole;
import xy177.farmersfuturedelight.common.entity.EntityTadpole;

public final class RenderTadpole extends RenderLiving<EntityTadpole> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(FarmerFutureDelight.MODID,
            "textures/entity/tadpole/tadpole.png");

    public RenderTadpole(RenderManager manager) {
        super(manager, new ModelTadpole(), 0.14F);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityTadpole tadpole) {
        return TEXTURE;
    }
}
