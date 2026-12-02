package xy177.farmersfuturedelight.client;

import java.util.Arrays;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.ArmorTrims;
import xy177.farmersfuturedelight.common.item.ItemArmorTrimTemplate;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDArmorTrims;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID, value = Side.CLIENT)
public final class ArmorTrimTooltip {
    private static final int[] CHAT_RGB = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA,
            0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};

    private ArmorTrimTooltip() {
    }

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (event.getToolTip().isEmpty()) return;
        if (stack.getItem() == FFDItems.NETHERITE_UPGRADE_SMITHING_TEMPLATE) {
            event.getToolTip().addAll(1, Arrays.asList(
                    TextFormatting.GRAY + I18n.format(ItemArmorTrimTemplate.TEXT),
                    "",
                    TextFormatting.GRAY + I18n.format(ItemArmorTrimTemplate.TEXT + ".applies_to"),
                    TextFormatting.BLUE + " " + I18n.format(ItemArmorTrimTemplate.TEXT
                            + ".netherite_upgrade.applies_to"),
                    TextFormatting.GRAY + I18n.format(ItemArmorTrimTemplate.TEXT + ".ingredients"),
                    TextFormatting.BLUE + " " + I18n.format(ItemArmorTrimTemplate.TEXT
                            + ".netherite_upgrade.ingredients")));
            return;
        }
        if (ArmorTrims.getArmor(stack) == null) return;
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || (tag.getInteger("HideFlags") & 128) != 0) return;
        ArmorTrims.Trim trim = ArmorTrims.getTrim(stack);
        if (trim == null) return;
        FFDArmorTrims.Template template = FFDArmorTrims.getTemplate(trim.pattern);
        ArmorTrims.Material material = ArmorTrims.getMaterial(trim.material);
        if (template == null || material == null) return;
        TextFormatting color = nearest(material.color);
        event.getToolTip().addAll(1, Arrays.asList(
                TextFormatting.GRAY + I18n.format(ItemArmorTrimTemplate.TEXT + ".upgrade"),
                color + " " + I18n.format(template.translationKey()),
                color + " " + I18n.format(material.translationKey)));
    }

    private static TextFormatting nearest(int rgb) {
        TextFormatting best = TextFormatting.WHITE;
        int distance = Integer.MAX_VALUE;
        for (TextFormatting format : TextFormatting.values()) {
            int index = format.getColorIndex();
            if (index < 1 || index >= CHAT_RGB.length) continue;
            int candidate = CHAT_RGB[index];
            int dr = (rgb >> 16) - (candidate >> 16);
            int dg = ((rgb >> 8) & 255) - ((candidate >> 8) & 255);
            int db = (rgb & 255) - (candidate & 255);
            int comparison = dr * dr + dg * dg + db * db;
            if (comparison < distance) {
                best = format;
                distance = comparison;
            }
        }
        return best;
    }
}
