package xy177.farmersfuturedelight.common.item;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDItems;

public final class ItemWolfArmor extends Item {
    public ItemWolfArmor() {
        setMaxStackSize(1);
        setMaxDamage(64);
        setCreativeTab(FFDCreativeTab.INSTANCE);
        addPropertyOverride(new ResourceLocation(FarmerFutureDelight.MODID, "dyed"),
                (stack, world, entity) -> ItemLeatherHorseArmor.hasColor(stack) ? 1.0F : 0.0F);
    }

    @Override
    public boolean getIsRepairable(ItemStack armor, ItemStack material) {
        return material.getItem() == FFDItems.ARMADILLO_SCUTE || super.getIsRepairable(armor, material);
    }
}
