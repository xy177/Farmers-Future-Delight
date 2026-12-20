package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelCamel;
import xy177.farmersfuturedelight.common.entity.EntityCamel;
import xy177.farmersfuturedelight.common.entity.EntityCamelHusk;

public final class RenderCamel extends RenderLiving<EntityCamel> {
    private static final ResourceLocation ADULT = texture("camel/camel.png");
    private static final ResourceLocation BABY = texture("camel/camel_baby.png");
    private static final ResourceLocation SADDLE = texture("equipment/camel_saddle/saddle.png");
    private static final ResourceLocation HUSK = texture("camel/camel_husk.png");
    private static final ResourceLocation HUSK_SADDLE = texture("equipment/camel_husk_saddle/saddle.png");
    private final ModelCamel adult;
    private final ModelCamel baby = new ModelCamel(true);
    private final ModelCamel husk = new ModelCamel(false, true);

    public RenderCamel(RenderManager manager) {
        super(manager, new ModelCamel(false), 0.7F);
        adult = (ModelCamel) mainModel;
        addLayer(new SaddleLayer());
    }

    public static ResourceLocation texture(String path) {
        return new ResourceLocation(FarmerFutureDelight.MODID, "textures/entity/" + path);
    }

    @Override
    public void doRender(EntityCamel entity, double x, double y, double z, float yaw, float partialTicks) {
        mainModel = entity instanceof EntityCamelHusk ? husk : entity.isChild() ? baby : adult;
        shadowSize = entity.isChild() ? 0.42F : 0.7F;
        super.doRender(entity, x, y, z, yaw, partialTicks);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityCamel entity) {
        return entity instanceof EntityCamelHusk ? HUSK : entity.isChild() ? BABY : ADULT;
    }

    private final class SaddleLayer implements LayerRenderer<EntityCamel> {
        @Override
        public void doRenderLayer(EntityCamel entity, float limbSwing, float limbSwingAmount, float partialTicks,
                                  float age, float yaw, float pitch, float scale) {
            if (entity.isChild() || entity.isInvisible() || !entity.isHorseSaddled()) return;
            bindTexture(entity instanceof EntityCamelHusk ? HUSK_SADDLE : SADDLE);
            (entity instanceof EntityCamelHusk ? husk : adult).renderEquipment(entity, age, yaw, pitch, scale);
        }

        @Override
        public boolean shouldCombineTextures() { return false; }
    }
}
