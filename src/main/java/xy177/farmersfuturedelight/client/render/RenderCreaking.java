package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelCreaking;
import xy177.farmersfuturedelight.common.entity.EntityCreaking;

public final class RenderCreaking extends RenderLiving<EntityCreaking> {
    private static final ResourceLocation BODY = texture("creaking");
    private static final ResourceLocation EYES = texture("creaking_eyes");

    public RenderCreaking(RenderManager manager) {
        super(manager, new ModelCreaking(), 0.6F);
        addLayer(new Eyes());
    }

    public static ResourceLocation texture(String name) {
        return new ResourceLocation(FarmerFutureDelight.MODID, "textures/entity/creaking/" + name + ".png");
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityCreaking entity) {
        return BODY;
    }

    @Override
    protected boolean setBrightness(EntityCreaking entity, float partialTicks, boolean combineTextures) {
        return !entity.isTearingDown() && super.setBrightness(entity, partialTicks, combineTextures);
    }

    @Override
    protected float getDeathMaxRotation(EntityCreaking entity) {
        return 0.0F;
    }

    private final class Eyes implements LayerRenderer<EntityCreaking> {
        @Override
        public void doRenderLayer(EntityCreaking entity, float swing, float distance, float tick,
                                  float age, float yaw, float pitch, float scale) {
            if (entity.isInvisible() || !entity.hasGlowingEyes()) {
                return;
            }
            float previousX = OpenGlHelper.lastBrightnessX;
            float previousY = OpenGlHelper.lastBrightnessY;
            bindTexture(EYES);
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            GlStateManager.disableLighting();
            GlStateManager.depthMask(false);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
            ((ModelCreaking) mainModel).renderEyes(scale);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, previousX, previousY);
            GlStateManager.depthMask(true);
            GlStateManager.enableLighting();
            GlStateManager.disableBlend();
        }

        @Override
        public boolean shouldCombineTextures() {
            return false;
        }
    }
}
