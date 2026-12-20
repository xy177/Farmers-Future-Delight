package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelArmadillo;
import xy177.farmersfuturedelight.common.entity.EntityArmadillo;

public final class RenderArmadillo extends RenderLiving<EntityArmadillo> {
    private static final ResourceLocation ADULT = new ResourceLocation(
            FarmerFutureDelight.MODID, "textures/entity/armadillo/armadillo.png");
    private static final ResourceLocation BABY = new ResourceLocation(
            FarmerFutureDelight.MODID, "textures/entity/armadillo/armadillo_baby.png");
    private final ModelArmadillo adult;
    private final ModelArmadillo baby = new ModelArmadillo(true);

    public RenderArmadillo(RenderManager manager) {
        super(manager, new ModelArmadillo(false), 0.4F);
        adult = (ModelArmadillo) mainModel;
    }

    @Override
    public void doRender(EntityArmadillo entity, double x, double y, double z, float yaw, float partialTicks) {
        mainModel = entity.isChild() ? baby : adult;
        shadowSize = entity.isChild() ? 0.24F : 0.4F;
        super.doRender(entity, x, y, z, yaw, partialTicks);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityArmadillo entity) {
        return entity.isChild() ? BABY : ADULT;
    }
}
