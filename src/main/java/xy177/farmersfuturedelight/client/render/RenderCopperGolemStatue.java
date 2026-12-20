package xy177.farmersfuturedelight.client.render;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelCopperGolemStatue;
import xy177.farmersfuturedelight.common.block.BlockCopperGolemStatue;
import xy177.farmersfuturedelight.common.tile.TileEntityCopperGolemStatue;

public final class RenderCopperGolemStatue extends TileEntitySpecialRenderer<TileEntityCopperGolemStatue> {
    private static final String[] SUFFIXES = {"", "_exposed", "_weathered", "_oxidized"};
    private final ModelCopperGolemStatue model = new ModelCopperGolemStatue();

    static ResourceLocation texture(BlockCopperGolemStatue block) {
        return new ResourceLocation(FarmerFutureDelight.MODID, "textures/entity/copper_golem/copper_golem"
                + SUFFIXES[block.getWeatherState().ordinal()] + ".png");
    }

    @Override
    public void render(TileEntityCopperGolemStatue tile, double x, double y, double z,
                       float partialTicks, int destroyStage, float alpha) {
        IBlockState state = tile.getWorld().getBlockState(tile.getPos());
        if (!(state.getBlock() instanceof BlockCopperGolemStatue)) return;
        if (destroyStage >= 0) {
            bindTexture(DESTROY_STAGES[destroyStage]);
            GlStateManager.matrixMode(5890);
            GlStateManager.pushMatrix();
            GlStateManager.scale(4.0F, 4.0F, 1.0F);
            GlStateManager.matrixMode(5888);
        } else {
            bindTexture(texture((BlockCopperGolemStatue) state.getBlock()));
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 0.5D, y, z + 0.5D);
        GlStateManager.rotate(-state.getValue(BlockCopperGolemStatue.FACING).getOpposite().getHorizontalAngle(),
                0.0F, 1.0F, 0.0F);
        GlStateManager.color(1.0F, 1.0F, 1.0F, alpha);
        model.render(state.getValue(BlockCopperGolemStatue.POSE));
        GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        if (destroyStage >= 0) {
            GlStateManager.matrixMode(5890);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(5888);
        }
    }

    public static final class ItemRenderer extends TileEntityItemStackRenderer {
        private final ModelCopperGolemStatue model = new ModelCopperGolemStatue();

        @Override
        public void renderByItem(ItemStack stack, float partialTicks) {
            Block block = Block.getBlockFromItem(stack.getItem());
            if (!(block instanceof BlockCopperGolemStatue)) return;
            Minecraft.getMinecraft().getTextureManager().bindTexture(texture((BlockCopperGolemStatue) block));
            GlStateManager.pushMatrix();
            GlStateManager.translate(0.5F, 1.5F, 0.5F);
            GlStateManager.scale(1.0F, -1.0F, -1.0F);
            model.render(BlockCopperGolemStatue.getItemPose(stack));
            GlStateManager.popMatrix();
        }
    }
}
