package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.renderer.entity.RenderBoat;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelFutureBoat;
import xy177.farmersfuturedelight.common.entity.EntityFutureBoat;
import xy177.farmersfuturedelight.common.entity.EntityFutureBoat.Wood;

public final class RenderFutureBoat extends RenderBoat {
    private final ModelFutureBoat boat = new ModelFutureBoat(false, false);
    private final ModelFutureBoat chestBoat = new ModelFutureBoat(false, true);
    private final ModelFutureBoat raft = new ModelFutureBoat(true, false);
    private final ModelFutureBoat chestRaft = new ModelFutureBoat(true, true);

    public RenderFutureBoat(RenderManager manager) {
        super(manager);
    }

    @Override
    public void doRender(EntityBoat entity, double x, double y, double z, float yaw, float partialTicks) {
        selectModel((EntityFutureBoat) entity);
        super.doRender(entity, x, y, z, yaw, partialTicks);
    }

    @Override
    public void renderMultipass(EntityBoat entity, double x, double y, double z, float yaw, float partialTicks) {
        selectModel((EntityFutureBoat) entity);
        super.renderMultipass(entity, x, y, z, yaw, partialTicks);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityBoat entity) {
        EntityFutureBoat futureBoat = (EntityFutureBoat) entity;
        return futureBoat.getWood().texture(futureBoat.hasChest());
    }

    private void selectModel(EntityFutureBoat entity) {
        if (entity.getWood() == Wood.BAMBOO) modelBoat = entity.hasChest() ? chestRaft : raft;
        else modelBoat = entity.hasChest() ? chestBoat : boat;
    }
}
