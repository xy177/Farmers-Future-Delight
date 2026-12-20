package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelBreeze;
import xy177.farmersfuturedelight.common.entity.EntityBreeze;

public final class RenderBreeze extends RenderLiving<EntityBreeze> {
    private static final ResourceLocation BODY = texture("breeze");

    public RenderBreeze(RenderManager manager) {
        super(manager, new ModelBreeze("body"), 0.5F);
        addLayer(new BreezeLayer("wind", texture("breeze_wind"), true));
        addLayer(new BreezeLayer("eyes", texture("breeze_eyes"), false));
    }

    public static ResourceLocation texture(String name) {
        return new ResourceLocation(FarmerFutureDelight.MODID, "textures/entity/breeze/" + name + ".png");
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityBreeze entity) {
        return BODY;
    }

    private final class BreezeLayer implements LayerRenderer<EntityBreeze> {
        private final ModelBreeze model;
        private final ResourceLocation texture;
        private final boolean wind;

        private BreezeLayer(String name, ResourceLocation texture, boolean wind) {
            model = new ModelBreeze(name);
            this.texture = texture;
            this.wind = wind;
        }

        @Override
        public void doRenderLayer(EntityBreeze entity, float swing, float distance, float tick,
                                  float age, float yaw, float pitch, float scale) {
            bindTexture(texture);
            float previousX = OpenGlHelper.lastBrightnessX;
            float previousY = OpenGlHelper.lastBrightnessY;
            boolean lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
            boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
            GlStateManager.disableCull();
            GlStateManager.enableBlend();
            boolean alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
            int previousAlphaFunc = GL11.glGetInteger(GL11.GL_ALPHA_TEST_FUNC);
            float previousAlphaRef = GL11.glGetFloat(GL11.GL_ALPHA_TEST_REF);
            GlStateManager.enableAlpha();
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            if (wind) {
                GlStateManager.disableLighting();
                GlStateManager.matrixMode(GL11.GL_TEXTURE);
                GlStateManager.pushMatrix();
                GlStateManager.translate(age * 0.02F % 1.0F, 0.0F, 0.0F);
                GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            } else {
                GlStateManager.depthMask(false);
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
            }
            model.render(entity, swing, distance, age, yaw, pitch, scale);
            if (wind) {
                GlStateManager.matrixMode(GL11.GL_TEXTURE);
                GlStateManager.popMatrix();
                GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            } else {
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, previousX, previousY);
                GlStateManager.depthMask(true);
            }
            if (wind && lighting) GlStateManager.enableLighting();
            if (cull) GlStateManager.enableCull();
            if (alpha) GlStateManager.alphaFunc(previousAlphaFunc, previousAlphaRef);
            else GlStateManager.disableAlpha();
            GlStateManager.disableBlend();
        }

        @Override
        public boolean shouldCombineTextures() {
            return false;
        }
    }
}
