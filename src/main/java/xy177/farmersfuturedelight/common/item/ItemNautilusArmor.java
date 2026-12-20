package xy177.farmersfuturedelight.common.item;

import net.minecraft.item.Item;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;

public class ItemNautilusArmor extends Item {
    private final int defense;
    private final float toughness;
    private final float knockbackResistance;
    private final String texture;

    public ItemNautilusArmor(String material, String texture, int defense, float toughness, float knockbackResistance) {
        String name = material + "_nautilus_armor";
        setRegistryName(FarmerFutureDelight.MODID, name);
        setUnlocalizedName(FarmerFutureDelight.MODID + "." + name);
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setMaxStackSize(1);
        this.texture = texture;
        this.defense = defense;
        this.toughness = toughness;
        this.knockbackResistance = knockbackResistance;
    }

    public int defense() {
        return defense;
    }

    public float toughness() {
        return toughness;
    }

    public float knockbackResistance() {
        return knockbackResistance;
    }

    public String texture() {
        return texture;
    }

    public static final class Netherite extends ItemNautilusArmor implements INetheriteItem {
        public Netherite() {
            super("netherite", "netherite", 19, 3.0F, 0.1F);
        }
    }
}
