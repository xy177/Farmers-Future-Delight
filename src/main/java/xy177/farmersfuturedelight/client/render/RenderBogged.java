package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.model.ModelSkeleton;
import net.minecraft.client.renderer.entity.RenderBiped;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelBogged;
import xy177.farmersfuturedelight.common.entity.EntityBogged;

public final class RenderBogged extends RenderBiped<EntityBogged> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(FarmerFutureDelight.MODID, "textures/entity/skeleton/bogged.png");
    private static final ResourceLocation OVERLAY =
            new ResourceLocation(FarmerFutureDelight.MODID, "textures/entity/skeleton/bogged_overlay.png");

    public RenderBogged(RenderManager manager) {
        super(manager, new ModelBogged(false), 0.5F);
        addLayer(new LayerBipedArmor(this) {
            @Override
            protected void initArmor() {
                modelLeggings = new ModelSkeleton(0.5F, true);
                modelArmor = new ModelSkeleton(1.0F, true);
            }
        });
        addLayer(new OuterLayer());
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityBogged entity) {
        return TEXTURE;
    }

    private final class OuterLayer implements LayerRenderer<EntityBogged> {
        private final ModelBogged model = new ModelBogged(true);

        @Override
        public void doRenderLayer(EntityBogged entity, float limbSwing, float limbSwingAmount,
                                  float partialTicks, float ageInTicks, float headYaw, float headPitch, float scale) {
            if (entity.isInvisible()) return;
            bindTexture(OVERLAY);
            model.setModelAttributes(getMainModel());
            model.setLivingAnimations(entity, limbSwing, limbSwingAmount, partialTicks);
            model.render(entity, limbSwing, limbSwingAmount, ageInTicks, headYaw, headPitch, scale);
        }

        @Override
        public boolean shouldCombineTextures() {
            return true;
        }
    }
}
