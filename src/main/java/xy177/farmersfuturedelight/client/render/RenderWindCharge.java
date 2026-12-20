package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelWindCharge;
import xy177.farmersfuturedelight.common.entity.EntityWindCharge;

public final class RenderWindCharge extends Render<EntityWindCharge> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(
            FarmerFutureDelight.MODID, "textures/entity/projectiles/wind_charge.png");
    private final ModelWindCharge model = new ModelWindCharge();

    public RenderWindCharge(RenderManager manager) {
        super(manager);
    }

    @Override
    public void doRender(EntityWindCharge entity, double x, double y, double z, float yaw, float partialTicks) {
        float age = entity.ticksExisted + partialTicks;
        bindEntityTexture(entity);
        boolean lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.matrixMode(GL11.GL_TEXTURE);
        GlStateManager.pushMatrix();
        GlStateManager.translate(age * 0.03F % 1.0F, 0.0F, 0.0F);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        model.render(age);
        GlStateManager.matrixMode(GL11.GL_TEXTURE);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.disableBlend();
        if (cull) GlStateManager.enableCull();
        if (lighting) GlStateManager.enableLighting();
        GlStateManager.popMatrix();
        super.doRender(entity, x, y, z, yaw, partialTicks);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityWindCharge entity) {
        return TEXTURE;
    }
}
