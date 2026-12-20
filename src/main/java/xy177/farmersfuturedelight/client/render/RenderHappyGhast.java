package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelHappyGhast;
import xy177.farmersfuturedelight.common.entity.EntityHappyGhast;

public final class RenderHappyGhast extends RenderLiving<EntityHappyGhast> {
    private static final ResourceLocation ADULT = texture("ghast/happy_ghast");
    private static final ResourceLocation BABY = texture("ghast/happy_ghast_baby");
    private static final ResourceLocation ROPES = texture("ghast/happy_ghast_ropes");
    private final ModelHappyGhast adult;
    private final ModelHappyGhast baby = new ModelHappyGhast(true);

    public RenderHappyGhast(RenderManager manager) {
        super(manager, new ModelHappyGhast(false), 2.0F);
        adult = (ModelHappyGhast) mainModel;
        addLayer(new LayerRenderer<EntityHappyGhast>() {
            @Override
            public void doRenderLayer(EntityHappyGhast entity, float swing, float amount, float partial,
                                      float age, float yaw, float pitch, float scale) {
                if (entity.getHarness().isEmpty()) return;
                String name = entity.getHarness().getItem().getRegistryName().getResourcePath();
                bindTexture(texture("equipment/happy_ghast_body/" + name));
                ((ModelHappyGhast) mainModel).renderHarness(entity.isBeingRidden(), scale);
                if (entity.isCarrying()) {
                    bindTexture(ROPES);
                    ((ModelHappyGhast) mainModel).renderRopes(age, scale);
                }
            }

            @Override
            public boolean shouldCombineTextures() {
                return false;
            }
        });
    }

    @Override
    public void doRender(EntityHappyGhast ghast, double x, double y, double z, float yaw, float partial) {
        mainModel = ghast.isChild() ? baby : adult;
        shadowSize = ghast.isChild() ? 0.475F : 2.0F;
        super.doRender(ghast, x, y, z, yaw, partial);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityHappyGhast ghast) {
        return ghast.isChild() ? BABY : ADULT;
    }

    @Override
    protected void renderLeash(EntityHappyGhast ghast, double x, double y, double z, float yaw, float partial) {
        Entity holder = ghast.getLeashHolder();
        if (!renderOutlines && holder != null) RenderFFDLeash.render(ghast, holder, x, y, z, yaw, partial);
    }

    public static ResourceLocation texture(String path) {
        return new ResourceLocation(FarmerFutureDelight.MODID, "textures/entity/" + path + ".png");
    }
}
