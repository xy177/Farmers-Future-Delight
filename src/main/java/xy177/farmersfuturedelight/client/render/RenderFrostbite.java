package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.model.ModelZombie;
import net.minecraft.client.renderer.entity.RenderBiped;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelFrostbite;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.entity.EntityFrostbite;

public final class RenderFrostbite extends RenderBiped<EntityFrostbite> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(
            FarmerFutureDelight.MODID, "textures/entity/zombie/frostbite.png");
    private static final ResourceLocation OUTER_TEXTURE = new ResourceLocation(
            FarmerFutureDelight.MODID, "textures/entity/zombie/frostbite_outer_layer.png");
    private final RenderModernBaby babyRenderer;

    public RenderFrostbite(RenderManager manager) {
        super(manager, new ModelFrostbite(0.0F), 0.5F);
        babyRenderer = RenderModernBaby.zombieRenderer(manager);
        addLayer(new LayerBipedArmor(this) {
            @Override
            protected void initArmor() {
                modelLeggings = new ModelZombie(0.5F, true);
                modelArmor = new ModelZombie(1.0F, true);
            }
        });
        addLayer(new OuterLayer());
    }

    @Override
    public void doRender(EntityFrostbite entity, double x, double y, double z, float yaw, float partialTicks) {
        if (entity.isChild() && FFDConfig.modernBabyModels) {
            babyRenderer.doRender(entity, x, y, z, yaw, partialTicks);
        } else {
            super.doRender(entity, x, y, z, yaw, partialTicks);
        }
    }

    @Override
    public void setRenderOutlines(boolean outlines) {
        super.setRenderOutlines(outlines);
        babyRenderer.setRenderOutlines(outlines);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityFrostbite entity) {
        return TEXTURE;
    }

    private final class OuterLayer implements LayerRenderer<EntityFrostbite> {
        private final ModelFrostbite model = new ModelFrostbite(0.25F);

        @Override
        public void doRenderLayer(EntityFrostbite entity, float limbSwing, float limbSwingAmount,
                                  float partialTicks, float ageInTicks, float headYaw, float headPitch, float scale) {
            if (entity.isChild()) return;
            bindTexture(OUTER_TEXTURE);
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
