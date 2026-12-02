package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelPiglin;
import xy177.farmersfuturedelight.common.block.BlockPiglinHead;
import xy177.farmersfuturedelight.common.tile.TileEntityPiglinHead;

public final class RenderPiglinHead extends TileEntitySpecialRenderer<TileEntityPiglinHead> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(FarmerFutureDelight.MODID,
            "textures/entity/piglin/piglin.png");
    private final ModelPiglin model = new ModelPiglin(false);

    @Override
    public void render(TileEntityPiglinHead tile, double x, double y, double z, float partialTicks,
                       int destroyStage, float alpha) {
        EnumFacing face = tile.getWorld().getBlockState(tile.getPos()).getValue(BlockPiglinHead.FACING);
        float yaw = face == EnumFacing.UP ? tile.getRotation() * 22.5F : (face.getHorizontalIndex() + 2 & 3) * 90.0F;
        GlStateManager.pushMatrix();
        if (face == EnumFacing.UP) GlStateManager.translate(x + 0.5D, y, z + 0.5D);
        else GlStateManager.translate(x + 0.5D - face.getFrontOffsetX() * 0.24D, y + 0.25D,
                z + 0.5D - face.getFrontOffsetZ() * 0.24D);
        if (destroyStage >= 0) {
            bindTexture(DESTROY_STAGES[destroyStage]);
            GlStateManager.matrixMode(5890);
            GlStateManager.pushMatrix();
            GlStateManager.scale(4.0F, 4.0F, 1.0F);
            GlStateManager.matrixMode(5888);
        } else {
            bindTexture(TEXTURE);
        }
        draw(model, yaw, tile.animationProgress(partialTicks));
        if (destroyStage >= 0) {
            GlStateManager.matrixMode(5890);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(5888);
        }
        GlStateManager.popMatrix();
    }

    private static void draw(ModelPiglin model, float yaw, float animation) {
        GlStateManager.scale(-1.0F, -1.0F, 1.0F);
        GlStateManager.enableRescaleNormal();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        model.renderHead(yaw, animation);
        GlStateManager.disableRescaleNormal();
    }

    public static final class ItemRenderer extends TileEntityItemStackRenderer {
        private final ModelPiglin model = new ModelPiglin(false);

        @Override
        public void renderByItem(ItemStack stack, float partialTicks) {
            Minecraft.getMinecraft().getTextureManager().bindTexture(TEXTURE);
            GlStateManager.pushMatrix();
            GlStateManager.translate(0.5F, 0.0F, 0.5F);
            draw(model, 180.0F, 0.0F);
            GlStateManager.popMatrix();
        }
    }
}
