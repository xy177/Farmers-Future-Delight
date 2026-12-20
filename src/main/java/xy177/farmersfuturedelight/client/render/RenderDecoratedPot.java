package xy177.farmersfuturedelight.client.render;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.block.BlockDecoratedPot;
import xy177.farmersfuturedelight.common.registry.FFDPotterySherds;
import xy177.farmersfuturedelight.common.tile.TileEntityDecoratedPot;

public final class RenderDecoratedPot extends TileEntitySpecialRenderer<TileEntityDecoratedPot> {
    private static final float EDGE = 7 / 16.0F;
    private static final ResourceLocation BASE = texture("decorated_pot_base");
    private static final ResourceLocation BLANK = texture("decorated_pot_side");
    private static final Map<Item, ResourceLocation> PATTERNS = new HashMap<>();
    private static final PotRim RIM = new PotRim();

    @Override
    public void render(TileEntityDecoratedPot tile, double x, double y, double z, float partialTicks,
                       int destroyStage, float alpha) {
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x + 0.5D, y, z + 0.5D);
            GlStateManager.rotate(180.0F - tile.getWorld().getBlockState(tile.getPos()).getValue(BlockDecoratedPot.FACING)
                    .getHorizontalAngle(), 0, 1, 0);
            tilt(tile.wobbleProgress(partialTicks), tile.lastInsertionSucceeded());
            drawPot(tile.getDecorations());
        } finally {
            GlStateManager.popMatrix();
        }
    }

    public static void tilt(float progress, boolean success) {
        if (progress >= 1.0F) return;
        float degreesPerRadian = 180.0F / (float) Math.PI;
        float phase = progress * (float) Math.PI;
        if (success) {
            float amplitude = degreesPerRadian / 64.0F;
            float cycle = phase * 2.0F;
            GlStateManager.rotate(-1.5F * (MathHelper.cos(cycle) + 0.5F) * MathHelper.sin(phase) * amplitude, 1, 0, 0);
            GlStateManager.rotate(MathHelper.sin(cycle) * amplitude, 0, 0, 1);
        } else {
            GlStateManager.rotate(-MathHelper.sin(phase * 3.0F) * (1.0F - progress) * degreesPerRadian / 8.0F, 0, 1, 0);
        }
    }

    public static void drawPot(List<ItemStack> patterns) {
        drawPanel(patterns.get(TileEntityDecoratedPot.FRONT), 0.0F);
        drawPanel(patterns.get(TileEntityDecoratedPot.BACK), 180.0F);
        drawPanel(patterns.get(TileEntityDecoratedPot.LEFT), -90.0F);
        drawPanel(patterns.get(TileEntityDecoratedPot.RIGHT), 90.0F);
        Minecraft.getMinecraft().getTextureManager().bindTexture(BASE);
        drawLids();
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(0, 1, 0);
            GlStateManager.rotate(180.0F, 1, 0, 0);
            RIM.render();
        } finally {
            GlStateManager.popMatrix();
        }
    }

    public static void drawPanel(ItemStack pattern, float angle) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(patternTexture(pattern));
        GlStateManager.pushMatrix();
        try {
            GlStateManager.rotate(angle, 0, 1, 0);
            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder buffer = tessellator.getBuffer();
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_NORMAL);
            buffer.pos(-EDGE, 0, EDGE).tex(1 / 16.0D, 1).normal(0, 0, 1).endVertex();
            buffer.pos(EDGE, 0, EDGE).tex(15 / 16.0D, 1).normal(0, 0, 1).endVertex();
            buffer.pos(EDGE, 1, EDGE).tex(15 / 16.0D, 0).normal(0, 0, 1).endVertex();
            buffer.pos(-EDGE, 1, EDGE).tex(1 / 16.0D, 0).normal(0, 0, 1).endVertex();
            tessellator.draw();
        } finally {
            GlStateManager.popMatrix();
        }
    }

    public static void drawLids() {
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_NORMAL);
        buffer.pos(-EDGE, 1, EDGE).tex(0, 27 / 32.0D).normal(0, 1, 0).endVertex();
        buffer.pos(EDGE, 1, EDGE).tex(14 / 32.0D, 27 / 32.0D).normal(0, 1, 0).endVertex();
        buffer.pos(EDGE, 1, -EDGE).tex(14 / 32.0D, 13 / 32.0D).normal(0, 1, 0).endVertex();
        buffer.pos(-EDGE, 1, -EDGE).tex(0, 13 / 32.0D).normal(0, 1, 0).endVertex();
        buffer.pos(-EDGE, 0, -EDGE).tex(0, 13 / 32.0D).normal(0, -1, 0).endVertex();
        buffer.pos(EDGE, 0, -EDGE).tex(14 / 32.0D, 13 / 32.0D).normal(0, -1, 0).endVertex();
        buffer.pos(EDGE, 0, EDGE).tex(14 / 32.0D, 27 / 32.0D).normal(0, -1, 0).endVertex();
        buffer.pos(-EDGE, 0, EDGE).tex(0, 27 / 32.0D).normal(0, -1, 0).endVertex();
        tessellator.draw();
    }

    public static ResourceLocation patternTexture(ItemStack stack) {
        if (stack.isEmpty()) return BLANK;
        ResourceLocation external = FFDPotterySherds.getPatternTexture(stack.getItem());
        if (external != null) return external;
        return PATTERNS.computeIfAbsent(stack.getItem(), item -> {
            ResourceLocation id = item.getRegistryName();
            String ending = "_pottery_sherd";
            if (id == null || !FarmerFutureDelight.MODID.equals(id.getResourceDomain())
                    || !id.getResourcePath().endsWith(ending)) return BLANK;
            String path = id.getResourcePath();
            return texture(path.substring(0, path.length() - ending.length()) + "_pottery_pattern");
        });
    }

    public static ResourceLocation texture(String name) {
        return new ResourceLocation(FarmerFutureDelight.MODID, "textures/entity/decorated_pot/" + name + ".png");
    }

    private static final class PotRim extends ModelBase {
        private final ModelRenderer rim;

        private PotRim() {
            textureWidth = textureHeight = 32;
            rim = new ModelRenderer(this, 0, 0);
            rim.addBox(-4.0F, -4.0F, -4.0F, 8, 3, 8, -0.1F);
            rim.setTextureOffset(0, 5);
            rim.addBox(-3.0F, -1.0F, -3.0F, 6, 1, 6, 0.2F);
        }

        public void render() {
            rim.render(1 / 16.0F);
        }
    }

    public static final class ItemRenderer extends TileEntityItemStackRenderer {
        @Override
        public void renderByItem(ItemStack stack, float partialTicks) {
            GlStateManager.pushMatrix();
            try {
                GlStateManager.translate(0.5F, 0, 0.5F);
                drawPot(TileEntityDecoratedPot.decorationsFromStack(stack));
            } finally {
                GlStateManager.popMatrix();
                Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            }
        }
    }
}
