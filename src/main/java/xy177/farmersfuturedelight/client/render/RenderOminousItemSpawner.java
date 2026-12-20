package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.common.entity.EntityOminousItemSpawner;

public final class RenderOminousItemSpawner extends Render<EntityOminousItemSpawner> {
    public RenderOminousItemSpawner(RenderManager manager) {
        super(manager);
    }

    @Override public void doRender(EntityOminousItemSpawner entity, double x, double y, double z, float yaw, float partialTicks) {
        if (entity.getItem().isEmpty()) return;
        float age = entity.ticksExisted + partialTicks;
        float scale = Math.min(age / 50.0F, 1);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.scale(scale, scale, scale);
        GlStateManager.rotate(age * 40.0F, 0, 1, 0);
        Minecraft.getMinecraft().getRenderItem().renderItem(entity.getItem(), TransformType.GROUND);
        GlStateManager.popMatrix();
        super.doRender(entity, x, y, z, yaw, partialTicks);
    }

    @Override protected ResourceLocation getEntityTexture(EntityOminousItemSpawner entity) {
        return TextureMap.LOCATION_BLOCKS_TEXTURE;
    }
}
