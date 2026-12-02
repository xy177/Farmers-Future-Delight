package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelSniffer;
import xy177.farmersfuturedelight.common.entity.EntitySniffer;

public final class RenderSniffer extends RenderLiving<EntitySniffer> {
    private static final ResourceLocation ADULT = new ResourceLocation(
            FarmerFutureDelight.MODID, "textures/entity/sniffer/sniffer.png");
    private static final ResourceLocation BABY = new ResourceLocation(
            FarmerFutureDelight.MODID, "textures/entity/sniffer/snifflet.png");
    private final ModelSniffer adult;
    private final ModelSniffer baby;

    public RenderSniffer(RenderManager manager) {
        super(manager, new ModelSniffer("sniffer"), 1.1F);
        adult = (ModelSniffer) mainModel;
        baby = new ModelSniffer("snifflet");
    }

    @Override
    public void doRender(EntitySniffer entity, double x, double y, double z, float yaw, float partialTicks) {
        mainModel = entity.isChild() ? baby : adult;
        super.doRender(entity, x, y, z, yaw, partialTicks);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntitySniffer entity) {
        return entity.isChild() ? BABY : ADULT;
    }

    @Override
    protected void preRenderCallback(EntitySniffer entity, float partialTickTime) {
        shadowSize = entity.isChild() ? 0.55F : 1.1F;
    }
}
