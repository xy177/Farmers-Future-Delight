package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelNautilus;
import xy177.farmersfuturedelight.common.entity.EntityNautilus;
import xy177.farmersfuturedelight.common.entity.EntityZombieNautilus;
import xy177.farmersfuturedelight.common.item.ItemNautilusArmor;

public final class RenderNautilus extends RenderLiving<EntityNautilus> {
    private static final ResourceLocation ADULT = texture("nautilus/nautilus");
    private static final ResourceLocation BABY = texture("nautilus/nautilus_baby");
    private static final ResourceLocation ZOMBIE = texture("nautilus/zombie_nautilus");
    private static final ResourceLocation CORAL = texture("nautilus/zombie_nautilus_coral");
    private static final ResourceLocation SADDLE = texture("equipment/nautilus_saddle/saddle");
    private final ModelNautilus adult;
    private final ModelNautilus baby = new ModelNautilus("baby");
    private final ModelNautilus coral = new ModelNautilus("coral");

    public RenderNautilus(RenderManager manager) {
        super(manager, new ModelNautilus("body"), 0.7F);
        adult = (ModelNautilus) mainModel;
        addLayer(new Equipment());
    }

    @Override
    public void doRender(EntityNautilus entity, double x, double y, double z, float yaw, float partial) {
        mainModel = entity.isChild() ? baby : isCoral(entity) ? coral : adult;
        shadowSize = entity.isChild() ? 0.35F : 0.7F;
        super.doRender(entity, x, y, z, yaw, partial);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityNautilus entity) {
        if (entity instanceof EntityZombieNautilus) return isCoral(entity) ? CORAL : ZOMBIE;
        return entity.isChild() ? BABY : ADULT;
    }

    public static boolean isCoral(EntityNautilus entity) {
        return entity instanceof EntityZombieNautilus && ((EntityZombieNautilus) entity).isCoralVariant();
    }

    public static ResourceLocation texture(String path) {
        return new ResourceLocation(FarmerFutureDelight.MODID, "textures/entity/" + path + ".png");
    }

    private final class Equipment implements LayerRenderer<EntityNautilus> {
        private final ModelNautilus armorModel = new ModelNautilus("armor");
        private final ModelNautilus saddleModel = new ModelNautilus("saddle");

        @Override
        public void doRenderLayer(EntityNautilus entity, float swing, float amount, float partial,
                                  float age, float yaw, float pitch, float scale) {
            if (entity.isInvisible() || entity.isChild()) return;
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            ItemStack armor = entity.getBodyArmor();
            if (armor.getItem() instanceof ItemNautilusArmor) {
                bindTexture(texture("equipment/nautilus_body/" + ((ItemNautilusArmor) armor.getItem()).texture()));
                armorModel.render(entity, swing, amount, age, yaw, pitch, scale);
            }
            if (entity.isHorseSaddled()) {
                bindTexture(SADDLE);
                saddleModel.render(entity, swing, amount, age, yaw, pitch, scale);
            }
        }

        @Override
        public boolean shouldCombineTextures() {
            return false;
        }
    }
}
