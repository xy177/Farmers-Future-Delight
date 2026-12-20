package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.entity.EntityCushion;
import xy177.farmersfuturedelight.common.registry.FFDCampingContent;

public final class RenderCushion extends Render<EntityCushion> {
    private final ModelRenderer cushion;

    public RenderCushion(RenderManager manager) {
        super(manager);
        ModelBase model = new ModelBase() {};
        model.textureWidth = 64;
        model.textureHeight = 64;
        cushion = new ModelRenderer(model, 0, 0);
        cushion.addBox(-8, 0, -8, 16, 4, 16, -.005F);
    }

    @Override
    public void doRender(EntityCushion entity, double x, double y, double z, float yaw, float partialTicks) {
        bindEntityTexture(entity);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(180.0F - entity.rotationYaw, 0, 1, 0);
        GlStateManager.rotate(180.0F, 1, 0, 0);
        GlStateManager.translate(0, -0.25F, 0);
        cushion.render(1.0F / 16.0F);
        GlStateManager.popMatrix();
        super.doRender(entity, x, y, z, yaw, partialTicks);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityCushion entity) {
        return new ResourceLocation(FarmerFutureDelight.MODID, "textures/entity/cushion/"
                + FFDCampingContent.colorName(entity.getColor()) + "_cushion.png");
    }
}

