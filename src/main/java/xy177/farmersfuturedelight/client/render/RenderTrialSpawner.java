package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.entity.Entity;
import xy177.farmersfuturedelight.common.block.BlockTrialSpawner;
import xy177.farmersfuturedelight.common.tile.TileEntityTrialSpawner;

public final class RenderTrialSpawner extends TileEntitySpecialRenderer<TileEntityTrialSpawner> {
    @Override public void render(TileEntityTrialSpawner tile, double x, double y, double z, float partialTicks,
            int destroyStage, float alpha) {
        BlockTrialSpawner.Stage stage = tile.getWorld().getBlockState(tile.getPos()).getValue(BlockTrialSpawner.STAGE);
        if (stage != BlockTrialSpawner.Stage.WAITING_FOR_PLAYERS && stage != BlockTrialSpawner.Stage.ACTIVE) return;
        Entity entity = tile.getDisplayEntity();
        if (entity == null) return;
        float scale = 0.53125F / Math.max(1.0F, Math.max(entity.width, entity.height));
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x + 0.5, y + 0.4, z + 0.5);
            GlStateManager.rotate((float)tile.getDisplayRotation(partialTicks), 0, 1, 0);
            GlStateManager.translate(0, -0.2, 0);
            GlStateManager.rotate(-30, 1, 0, 0);
            GlStateManager.scale(scale, scale, scale);
            entity.setPosition(tile.getPos().getX() + 0.5, tile.getPos().getY(), tile.getPos().getZ() + 0.5);
            Minecraft.getMinecraft().getRenderManager().renderEntity(entity, 0, 0, 0, 0, partialTicks, false);
        } finally { GlStateManager.popMatrix(); }
    }
}
