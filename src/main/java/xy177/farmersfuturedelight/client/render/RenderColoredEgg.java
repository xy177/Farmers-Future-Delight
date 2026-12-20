package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderSnowball;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import xy177.farmersfuturedelight.common.entity.EntityColoredEgg;
import xy177.farmersfuturedelight.common.entity.FFDSpringAnimals;

public final class RenderColoredEgg extends RenderSnowball<EntityColoredEgg> {
    public RenderColoredEgg(RenderManager manager) {
        super(manager, Items.EGG, Minecraft.getMinecraft().getRenderItem());
    }

    @Override
    public ItemStack getStackToRender(EntityColoredEgg egg) {
        return new ItemStack(FFDSpringAnimals.egg(egg.variant()));
    }
}
