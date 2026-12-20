package xy177.farmersfuturedelight.client.render;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockStandingSign;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiUtilRenderComponents;
import net.minecraft.client.model.ModelSign;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;

import xy177.farmersfuturedelight.common.FFDSignText;
import xy177.farmersfuturedelight.client.SignTextRendering;
import xy177.farmersfuturedelight.common.block.IBlockWoodSign;
import xy177.farmersfuturedelight.common.block.BlockHangingSign;

public class RenderSign extends TileEntitySpecialRenderer<TileEntitySign> {
    private static final ResourceLocation SIGN_TEXTURE = new ResourceLocation("textures/entity/sign.png");
    private final ModelSign model = new ModelSign();

    @Override
    public void render(TileEntitySign sign, double x, double y, double z, float partialTicks,
                       int destroyStage, float alpha) {
        Block block = sign.getBlockType();
        if (block instanceof BlockHangingSign) {
            if (destroyStage >= 0) return;
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + 0.5D, y + 0.3125D, z + 0.5D);
            int rotation = ((BlockHangingSign) block).rotationSegment(sign.getWorld().getBlockState(sign.getPos()));
            GlStateManager.rotate(-rotation * 22.5F, 0.0F, 1.0F, 0.0F);
            GlStateManager.depthMask(false);
            drawTextSide(sign, sign.signText, getFontRenderer(), false, true);
            drawTextSide(sign, FFDSignText.getBackText(sign), getFontRenderer(), true, true);
            GlStateManager.depthMask(true);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.popMatrix();
            return;
        }
        IBlockWoodSign woodSign = block instanceof IBlockWoodSign ? (IBlockWoodSign) block : null;
        boolean baked = woodSign != null && woodSign.usesBlockModel();
        if (baked && destroyStage >= 0) return;
        GlStateManager.pushMatrix();
        if (block instanceof BlockStandingSign) {
            GlStateManager.translate((float) x + 0.5F, (float) y + 0.5F, (float) z + 0.5F);
            GlStateManager.rotate(-(float) (sign.getBlockMetadata() * 360) / 16.0F,
                    0.0F, 1.0F, 0.0F);
            model.signStick.showModel = true;
        } else {
            int metadata = sign.getBlockMetadata();
            float rotation = metadata == 2 ? 180.0F : metadata == 4 ? 90.0F
                    : metadata == 5 ? -90.0F : 0.0F;
            GlStateManager.translate((float) x + 0.5F, (float) y + 0.5F, (float) z + 0.5F);
            GlStateManager.rotate(-rotation, 0.0F, 1.0F, 0.0F);
            GlStateManager.translate(0.0F, -0.3125F, -0.4375F);
            model.signStick.showModel = false;
        }

        if (destroyStage >= 0) {
            bindTexture(DESTROY_STAGES[destroyStage]);
            GlStateManager.matrixMode(5890);
            GlStateManager.pushMatrix();
            GlStateManager.scale(4.0F, 2.0F, 1.0F);
            GlStateManager.translate(0.0625F, 0.0625F, 0.0625F);
            GlStateManager.matrixMode(5888);
        } else if (!baked) {
            bindTexture(woodSign != null
                    ? new ResourceLocation(woodSign.getWoodNamespace(),
                            "textures/entity/signs/" + woodSign.getWoodName() + ".png")
                    : SIGN_TEXTURE);
        }

        if (!baked) {
            GlStateManager.enableRescaleNormal();
            GlStateManager.pushMatrix();
            GlStateManager.scale(0.6666667F, -0.6666667F, -0.6666667F);
            model.renderSign();
            GlStateManager.popMatrix();
        }

        FontRenderer font = getFontRenderer();
        GlStateManager.depthMask(false);
        if (destroyStage < 0) {
            drawTextSide(sign, sign.signText, font, false, false);
            if (sign.getTileData().hasKey("backText1")) {
                ITextComponent[] backText = FFDSignText.getBackText(sign);
                drawTextSide(sign, backText, font, true, false);
            }
        }
        GlStateManager.depthMask(true);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
        if (destroyStage >= 0) {
            GlStateManager.matrixMode(5890);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(5888);
        }
    }

    public void drawTextSide(TileEntitySign sign, ITextComponent[] lines,
                              FontRenderer font, boolean back, boolean hanging) {
        GlStateManager.pushMatrix();
        if (back) {
            GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
        }
        GlStateManager.translate(0.0F, hanging ? 0.0F : 0.33333334F, hanging ? 0.073F : 0.046666667F);
        float scale = hanging ? 0.0140625F : 0.010416667F;
        GlStateManager.scale(scale, -scale, scale);
        GlStateManager.glNormal3f(0.0F, 0.0F, back ? 0.010416667F : -0.010416667F);
        boolean glowing = FFDSignText.isGlowing(sign, back);
        int color = FFDSignText.getTextColor(sign, back);
        net.minecraft.entity.Entity camera = net.minecraft.client.Minecraft.getMinecraft().getRenderViewEntity();
        boolean outline = color == 0 || camera != null && camera.getDistanceSq(sign.getPos()) < 256.0D;
        int packed = sign.getWorld() == null ? 0
                : sign.getWorld().getCombinedLight(sign.getPos(), 0);
        if (glowing) {
            GlStateManager.disableLighting();
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
        }
        for (int line = 0; line < lines.length; line++) {
            if (lines[line] == null) {
                continue;
            }
            ITextComponent text = FFDSignText.getRenderText(sign, lines[line], back);
            List<ITextComponent> split = GuiUtilRenderComponents.splitText(
                    text, hanging ? 60 : 90, font, false, true);
            String value = split != null && !split.isEmpty()
                    ? split.get(0).getFormattedText() : "";
            if (!back && line == sign.lineBeingEdited) {
                value = "> " + value + " <";
            }
            SignTextRendering.draw(font, value, -font.getStringWidth(value) / 2,
                    hanging ? line * 9 - 18 : line * 10 - lines.length * 5, color, glowing, outline);
        }
        if (glowing) {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,
                    packed % 65536, packed / 65536);
            GlStateManager.enableLighting();
        }
        GlStateManager.popMatrix();
    }
}
