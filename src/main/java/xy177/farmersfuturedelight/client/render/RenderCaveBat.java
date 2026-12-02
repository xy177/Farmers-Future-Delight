package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelCaveBat;

public final class RenderCaveBat extends RenderLiving<EntityBat> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(FarmerFutureDelight.MODID,
            "textures/entity/cave_bat.png");

    public RenderCaveBat(RenderManager manager) {
        super(manager, new ModelCaveBat(), 0.25F);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityBat bat) {
        return TEXTURE;
    }
}
