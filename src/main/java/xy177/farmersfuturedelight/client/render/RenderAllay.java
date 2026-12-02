package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelAllay;
import xy177.farmersfuturedelight.common.entity.EntityAllay;

@SideOnly(Side.CLIENT)
public class RenderAllay extends RenderLiving<EntityAllay> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(
            FarmerFutureDelight.MODID, "textures/entity/allay/allay.png");
    private final ModelAllay model;

    public RenderAllay(RenderManager manager) {
        this(manager, new ModelAllay());
    }

    private RenderAllay(RenderManager manager, ModelAllay model) {
        super(manager, model, 0.4F);
        this.model = model;
        addLayer(new HeldItemLayer());
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityAllay entity) {
        return TEXTURE;
    }

    private final class HeldItemLayer implements LayerRenderer<EntityAllay> {
        @Override
        public void doRenderLayer(EntityAllay entity, float limbSwing, float limbSwingAmount,
                                  float partialTicks, float ageInTicks, float netHeadYaw,
                                  float headPitch, float scale) {
            ItemStack stack = entity.getHeldItemMainhand();
            if (stack.isEmpty()) {
                return;
            }
            GlStateManager.pushMatrix();
            model.postRenderHoldingArm(scale);
            GlStateManager.translate(0.0F, 0.0625F, 0.1875F);
            GlStateManager.rotate(model.getRightArmRotateAngleX() * 57.29578F, 1.0F, 0.0F, 0.0F);
            GlStateManager.scale(0.7F, 0.7F, 0.7F);
            GlStateManager.translate(0.0625F, 0.0F, 0.0F);
            GlStateManager.rotate(-90.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.translate(0.0625F, 0.125F, -0.625F);
            Minecraft.getMinecraft().getRenderItem().renderItem(stack,
                    ItemCameraTransforms.TransformType.THIRD_PERSON_RIGHT_HAND);
            GlStateManager.popMatrix();
        }

        @Override
        public boolean shouldCombineTextures() {
            return false;
        }
    }
}
