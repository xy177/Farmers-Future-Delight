package xy177.farmersfuturedelight.client.model;

import net.minecraft.client.model.ModelBase;
import net.minecraft.entity.Entity;
import xy177.farmersfuturedelight.common.entity.EntitySniffer;

public final class ModelSniffer extends ModelBase {
    private final AnimatedEntityModelParts parts;
    private final AnimatedEntityModelParts.Animation walk;
    private final AnimatedEntityModelParts.Animation search;
    private final AnimatedEntityModelParts.Animation dig;
    private final AnimatedEntityModelParts.Animation sniff;
    private final AnimatedEntityModelParts.Animation sniffSearch;
    private final AnimatedEntityModelParts.Animation rise;
    private final AnimatedEntityModelParts.Animation happy;

    public ModelSniffer(String modelName) {
        textureWidth = textureHeight = "snifflet".equals(modelName) ? 128 : 192;
        parts = new AnimatedEntityModelParts(this, "sniffer", modelName);
        walk = parts.animation("walk");
        search = parts.animation("sniff_search");
        dig = parts.animation("dig");
        sniff = parts.animation("longsniff");
        sniffSearch = parts.animation("sniffsniff");
        rise = parts.animation("stand_up");
        happy = parts.animation("happy");
    }

    @Override
    public void render(Entity entity, float limbSwing, float limbSwingAmount, float age, float netHeadYaw,
                       float headPitch, float scale) {
        EntitySniffer sniffer = (EntitySniffer) entity;
        parts.reset();
        float partial = age - sniffer.ticksExisted;
        float actionTicks = sniffer.getActionTicks(partial);
        parts.part("head").addRotation(headPitch * ((float) Math.PI / 180.0F),
                netHeadYaw * ((float) Math.PI / 180.0F), 0.0F);
        float walking = Math.min(limbSwingAmount * 100.0F, 1.0F);
        (sniffer.getAction() == EntitySniffer.Action.SEARCHING ? search : walk).apply(limbSwing * 9.0F, walking);
        switch (sniffer.getAction()) {
            case SCENTING: sniffSearch.apply(actionTicks, 1.0F); break;
            case SNIFFING: sniff.apply(actionTicks, 1.0F); break;
            case DIGGING: dig.apply(actionTicks, 1.0F); break;
            case RISING: rise.apply(actionTicks, 1.0F); break;
            case HAPPY: happy.apply(actionTicks, 1.0F); break;
            default: break;
        }
        parts.render(scale);
    }
}
