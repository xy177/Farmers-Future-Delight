package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelCopperGolem;
import xy177.farmersfuturedelight.common.entity.EntityCopperGolem;

public final class RenderCopperGolem extends RenderLiving<EntityCopperGolem> {
    private static final ResourceLocation[] BODY = textures("");
    private static final ResourceLocation[] EYES = textures("_eyes");
    public RenderCopperGolem(RenderManager manager) {
        super(manager, new ModelCopperGolem(), 0.5F);
        addLayer(new Details());
    }

    public static ResourceLocation[] textures(String layer) {
        String[] suffixes = {"", "_exposed", "_weathered", "_oxidized"};
        ResourceLocation[] textures = new ResourceLocation[suffixes.length];
        for (int i = 0; i < suffixes.length; i++) {
            textures[i] = new ResourceLocation(FarmerFutureDelight.MODID,
                    "textures/entity/copper_golem/copper_golem" + layer + suffixes[i] + ".png");
        }
        return textures;
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityCopperGolem entity) {
        return BODY[entity.getWeatherState().ordinal()];
    }

    private final class Details implements LayerRenderer<EntityCopperGolem> {
        @Override
        public void doRenderLayer(EntityCopperGolem golem, float swing, float amount, float partial,
                                  float age, float yaw, float pitch, float scale) {
            if (golem.isInvisible()) return;
            ModelCopperGolem model = (ModelCopperGolem) mainModel;
            float previousX = OpenGlHelper.lastBrightnessX;
            float previousY = OpenGlHelper.lastBrightnessY;
            bindTexture(EYES[golem.getWeatherState().ordinal()]);
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.disableLighting();
            GlStateManager.depthMask(false);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
            model.renderEyes(scale);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, previousX, previousY);
            GlStateManager.depthMask(true);
            GlStateManager.enableLighting();
            GlStateManager.disableBlend();

            if (!golem.getHeldItemMainhand().isEmpty()) renderHand(golem, model, golem.getHeldItemMainhand(), false, scale);
            if (!golem.getHeldItemOffhand().isEmpty()) renderHand(golem, model, golem.getHeldItemOffhand(), true, scale);
            ItemStack antenna = golem.getItemStackFromSlot(EntityEquipmentSlot.HEAD);
            if (!antenna.isEmpty()) {
                GlStateManager.pushMatrix();
                model.positionAntenna(scale);
                GlStateManager.scale(1.0F, -1.0F, -1.0F);
                Minecraft.getMinecraft().getItemRenderer().renderItem(golem, antenna, ItemCameraTransforms.TransformType.FIXED);
                GlStateManager.popMatrix();
            }
        }

        public void renderHand(EntityCopperGolem golem, ModelCopperGolem model, ItemStack stack, boolean left, float scale) {
            GlStateManager.pushMatrix();
            model.positionHand(scale, left, golem.getAction() == EntityCopperGolem.IDLE);
            GlStateManager.rotate(-90.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.translate(left ? -0.0625F : 0.0625F, 0.125F, -0.625F);
            Minecraft.getMinecraft().getItemRenderer().renderItemSide(golem, stack, left
                    ? ItemCameraTransforms.TransformType.THIRD_PERSON_LEFT_HAND
                    : ItemCameraTransforms.TransformType.THIRD_PERSON_RIGHT_HAND, left);
            GlStateManager.popMatrix();
        }

        @Override
        public boolean shouldCombineTextures() {
            return false;
        }
    }
}
