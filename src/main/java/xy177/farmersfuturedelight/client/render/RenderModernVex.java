package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.entity.monster.EntityVex;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelModernVex;

public final class RenderModernVex extends RenderLiving<EntityVex> {
    private static final ResourceLocation NORMAL = new ResourceLocation(FarmerFutureDelight.MODID,
            "textures/entity/illager/vex.png");
    private static final ResourceLocation CHARGING = new ResourceLocation(FarmerFutureDelight.MODID,
            "textures/entity/illager/vex_charging.png");

    public RenderModernVex(RenderManager manager) {
        this(manager, new ModelModernVex());
    }

    private RenderModernVex(RenderManager manager, ModelModernVex model) {
        super(manager, model, 0.3F);
        addLayer(new LayerHeldItem(this) {
            @Override
            protected void translateToHand(EnumHandSide hand) {
                model.translateToHand(hand, 0.0625F);
            }
        });
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityVex vex) {
        return vex.isCharging() ? CHARGING : NORMAL;
    }
}
