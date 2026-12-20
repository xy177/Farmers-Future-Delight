package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.model.ModelSkeleton;
import net.minecraft.client.renderer.entity.RenderBiped;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelParched;
import xy177.farmersfuturedelight.common.entity.EntityParched;

public final class RenderParched extends RenderBiped<EntityParched> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(FarmerFutureDelight.MODID,
            "textures/entity/skeleton/parched.png");

    public RenderParched(RenderManager manager) {
        super(manager, new ModelParched(), 0.5F);
        addLayer(new LayerBipedArmor(this) {
            @Override
            protected void initArmor() {
                modelLeggings = new ModelSkeleton(0.5F, true);
                modelArmor = new ModelSkeleton(1.0F, true);
            }
        });
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityParched entity) { return TEXTURE; }
}
