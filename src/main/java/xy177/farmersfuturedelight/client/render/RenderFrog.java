package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.FrogVariants;
import xy177.farmersfuturedelight.client.model.ModelFrog;
import xy177.farmersfuturedelight.common.entity.EntityFrog;
import xy177.farmersfuturedelight.common.entity.FFDFrogVariants;

public final class RenderFrog extends RenderLiving<EntityFrog> {
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[EntityFrog.Variant.COUNT];

    static {
        for (int i = 0; i < EntityFrog.Variant.COUNT; i++) {
            EntityFrog.Variant variant = EntityFrog.Variant.byOrdinal(i);
            TEXTURES[variant.ordinal()] = new ResourceLocation(FarmerFutureDelight.MODID,
                    "textures/entity/frog/frog_" + variant.id + ".png");
        }
    }

    public RenderFrog(RenderManager manager) {
        super(manager, new ModelFrog(), 0.3F);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityFrog frog) {
        ResourceLocation texture = FFDFrogVariants.getTexture(FrogVariants.getId(frog));
        return texture == null ? TEXTURES[frog.getVariant().ordinal()] : texture;
    }
}
