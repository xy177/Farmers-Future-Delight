package xy177.farmersfuturedelight.common.item;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;

public final class ItemArmorTrimTemplate extends Item {
    public static final String TEXT = "item." + FarmerFutureDelight.MODID + ".smithing_template";
    public final ResourceLocation pattern;

    public ItemArmorTrimTemplate(String name) {
        String path = name + "_armor_trim_smithing_template";
        this.pattern = new ResourceLocation("minecraft", name);
        setRegistryName(FarmerFutureDelight.MODID, path);
        setUnlocalizedName(FarmerFutureDelight.MODID + "." + path);
        setCreativeTab(FFDCreativeTab.INSTANCE);
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> lines, ITooltipFlag flag) {
        lines.add(TextFormatting.GRAY + I18n.translateToLocal(TEXT));
        lines.add("");
        lines.add(TextFormatting.GRAY + I18n.translateToLocal(TEXT + ".applies_to"));
        lines.add(TextFormatting.BLUE + " " + I18n.translateToLocal(TEXT + ".armor_trim.applies_to"));
        lines.add(TextFormatting.GRAY + I18n.translateToLocal(TEXT + ".ingredients"));
        lines.add(TextFormatting.BLUE + " " + I18n.translateToLocal(TEXT + ".armor_trim.ingredients"));
    }
}
