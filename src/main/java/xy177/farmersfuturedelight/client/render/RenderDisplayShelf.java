package xy177.farmersfuturedelight.client.render;

import net.minecraft.block.Block;
import net.minecraft.block.BlockAnvil;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockWall;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import xy177.farmersfuturedelight.common.block.BlockDisplayShelf;
import xy177.farmersfuturedelight.common.tile.TileEntityDisplayShelf;

public final class RenderDisplayShelf extends TileEntitySpecialRenderer<TileEntityDisplayShelf> {
    @Override
    public void render(TileEntityDisplayShelf shelf, double x, double y, double z, float partialTicks,
                       int destroyStage, float alpha) {
        IBlockState state = shelf.getWorld().getBlockState(shelf.getPos());
        if (!(state.getBlock() instanceof BlockDisplayShelf)) return;
        EnumFacing facing = state.getValue(BlockDisplayShelf.FACING);
        RenderItem renderer = Minecraft.getMinecraft().getRenderItem();
        for (int slot = 0; slot < TileEntityDisplayShelf.SLOTS; slot++) {
            ItemStack stack = shelf.getItem(slot);
            if (stack.isEmpty()) continue;
            IBakedModel model = renderer.getItemModelWithOverrides(stack, shelf.getWorld(), null);
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + 0.5D, y + 0.5D, z + 0.5D);
            GlStateManager.rotate(-facing.getHorizontalAngle(), 0.0F, 1.0F, 0.0F);
            GlStateManager.translate((slot - 1) * 0.3125F, shelf.alignsItemsToBottom() ? -0.25F : 0.0F, -0.25F);
            GlStateManager.scale(0.25F, 0.25F, 0.25F);
            alignModel(model, shelf.alignsItemsToBottom());
            transformItem(stack, model, shelf.alignsItemsToBottom());
            bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.enableRescaleNormal();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ZERO);
            renderer.renderItem(stack, model);
            GlStateManager.disableBlend();
            GlStateManager.disableRescaleNormal();
            GlStateManager.popMatrix();
        }
    }

    public static void alignModel(IBakedModel model, boolean bottom) {
        float min = Float.POSITIVE_INFINITY;
        float max = Float.NEGATIVE_INFINITY;
        for (int face = -1; face < EnumFacing.VALUES.length; face++) {
            for (BakedQuad quad : model.getQuads(null, face < 0 ? null : EnumFacing.VALUES[face], 0L)) {
                int[] vertices = quad.getVertexData();
                int stride = vertices.length / 4;
                for (int vertex = 0; vertex < 4; vertex++) {
                    float y = Float.intBitsToFloat(vertices[vertex * stride + 1]) - 0.5F;
                    min = Math.min(min, y);
                    max = Math.max(max, y);
                }
            }
        }
        if (min <= max) GlStateManager.translate(0.0F, bottom ? -min : -(min + max) * 0.5F, 0.0F);
    }

    public static void transformItem(ItemStack stack, IBakedModel model, boolean bottom) {
        if (stack.getItem() == Items.SHIELD) {
            float offsetY = (bottom ? 0.5F + 11.0F / 16.0F : 0.5F) * 1.4F;
            GlStateManager.translate(11.0F / 16.0F, offsetY, 8.7F / 16.0F);
            GlStateManager.scale(1.4F, 1.4F, 1.4F);
        } else if (stack.getItem() == Items.BED) {
            GlStateManager.translate(0.0F, (bottom ? 1.5F : 0.5F) * 0.9375F, 2.5F / 16.0F);
            GlStateManager.rotate(90.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.scale(0.9375F, 0.9375F, 0.9375F);
        } else if (stack.getItem() == Items.SKULL) {
            float size = stack.getMetadata() == 5 ? 1.25F : 2.0F;
            GlStateManager.scale(size, size, size);
        } else if (stack.getItem() instanceof ItemBlock && model.isGui3d()) {
            Block block = ((ItemBlock) stack.getItem()).getBlock();
            if (block instanceof BlockDisplayShelf) GlStateManager.translate(0.0F, 0.0F, 0.25F);
            float angle = block instanceof BlockFence || block instanceof BlockWall || block instanceof BlockAnvil
                    ? 90.0F : 180.0F;
            GlStateManager.rotate(angle, 0.0F, 1.0F, 0.0F);
        }
    }
}
