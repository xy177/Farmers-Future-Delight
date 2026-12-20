package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import xy177.farmersfuturedelight.common.tile.TileEntityVault;

public final class RenderVault extends TileEntitySpecialRenderer<TileEntityVault> {
    @Override public void render(TileEntityVault tile, double x, double y, double z, float partialTicks,
            int destroyStage, float alpha) {
        if (tile.getDisplay().isEmpty()) return;
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x + 0.5, y + 0.4, z + 0.5);
            GlStateManager.rotate(((tile.getWorld().getTotalWorldTime() % 36) + partialTicks) * 10, 0, 1, 0);
            Minecraft.getMinecraft().getRenderItem().renderItem(tile.getDisplay(), ItemCameraTransforms.TransformType.GROUND);
        } finally { GlStateManager.popMatrix(); }
    }
}
