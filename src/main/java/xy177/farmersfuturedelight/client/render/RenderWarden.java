package xy177.farmersfuturedelight.client.render;

import com.google.common.collect.ImmutableSet;
import java.util.Set;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelWarden;
import xy177.farmersfuturedelight.common.entity.EntityWarden;

public final class RenderWarden extends RenderLiving<EntityWarden> {
    private static final ResourceLocation BASE = texture("warden");
    private static final ResourceLocation BIOLUMINESCENT = texture("warden_bioluminescent_layer");
    private static final ResourceLocation SPOTS_ONE = texture("warden_pulsating_spots_1");
    private static final ResourceLocation SPOTS_TWO = texture("warden_pulsating_spots_2");
    private static final ResourceLocation HEART = texture("warden_heart");
    private static final Set<String> GLOW_MESHES = ImmutableSet.of("head", "left_arm", "right_arm", "left_leg", "right_leg");
    private static final Set<String> SPOT_MESHES = ImmutableSet.<String>builder().addAll(GLOW_MESHES).add("body").build();
    private static final Set<String> TENDRILS = ImmutableSet.of("left_tendril", "right_tendril");
    private static final Set<String> CHEST = ImmutableSet.of("body");

    public RenderWarden(RenderManager manager) {
        super(manager, new ModelWarden(), 0.9F);
        addLayer(new GlowLayer());
    }

    public static ResourceLocation texture(String name) {
        return new ResourceLocation(FarmerFutureDelight.MODID, "textures/entity/warden/" + name + ".png");
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityWarden warden) {
        return BASE;
    }

    private final class GlowLayer implements LayerRenderer<EntityWarden> {
        @Override
        public void doRenderLayer(EntityWarden warden, float swing, float amount, float partialTicks,
                                  float age, float yaw, float pitch, float scale) {
            if (warden.isInvisible()) return;
            float previousLightX = OpenGlHelper.lastBrightnessX;
            float previousLightY = OpenGlHelper.lastBrightnessY;
            boolean lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.enableCull();
            GlStateManager.disableLighting();
            GlStateManager.depthMask(false);
            GlStateManager.alphaFunc(GL11.GL_GREATER, 1.0F / 255.0F);
            draw(BIOLUMINESCENT, GLOW_MESHES, scale, 1.0F);
            float pulse = MathHelper.cos(age * 0.045F) * 0.25F;
            draw(SPOTS_ONE, SPOT_MESHES, scale, pulse);
            draw(SPOTS_TWO, SPOT_MESHES, scale, -pulse);
            draw(BASE, TENDRILS, scale, warden.getTendrilAnimation(partialTicks));
            draw(HEART, CHEST, scale, warden.getHeartAnimation(partialTicks));
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
            GlStateManager.depthMask(true);
            if (lighting) GlStateManager.enableLighting();
            GlStateManager.disableCull();
            GlStateManager.disableBlend();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, previousLightX, previousLightY);
        }

        public void draw(ResourceLocation texture, Set<String> meshes, float scale, float alpha) {
            if (alpha <= 0.0F) return;
            bindTexture(texture);
            GlStateManager.color(1.0F, 1.0F, 1.0F, alpha);
            ((ModelWarden) mainModel).renderGlow(scale, meshes);
        }

        @Override
        public boolean shouldCombineTextures() {
            return false;
        }
    }
}
