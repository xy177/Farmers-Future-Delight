package xy177.farmersfuturedelight.common.registry;

import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.item.IIngredient;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.ResourceLocation;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;
import xy177.farmersfuturedelight.api.ArmorTrims;

@ZenRegister
@ZenClass("mods.farmersfuturedelight.ArmorTrims")
public final class FFDArmorTrimScript {
    private FFDArmorTrimScript() {
    }

    @ZenMethod
    public static void addPattern(String id, IIngredient template, String translationKey,
                                  String humanoid, String leggings) {
        Ingredient input = FFDWorkstationScript.toIngredient(template);
        ResourceLocation pattern = new ResourceLocation(id);
        FFDWorkstationScriptActions.apply("Add armor trim pattern " + pattern,
                () -> FFDArmorTrims.registerCustomPattern(pattern, input, translationKey,
                        new ResourceLocation(humanoid), new ResourceLocation(leggings)));
    }

    @ZenMethod
    public static void addMaterial(String id, IIngredient input, String translationKey, int color,
                                   String palette) {
        addMaterial(id, input, translationKey, color, palette, null);
    }

    @ZenMethod
    public static void addMaterial(String id, IIngredient input, String translationKey, int color,
                                   String palette, String matchingArmorPalette) {
        Ingredient ingredient = FFDWorkstationScript.toIngredient(input);
        ResourceLocation material = new ResourceLocation(id);
        FFDWorkstationScriptActions.apply("Add armor trim material " + material,
                () -> ArmorTrims.registerMaterial(material, ingredient, translationKey, color,
                        new ResourceLocation(palette), matchingArmorPalette == null
                                ? null : new ResourceLocation(matchingArmorPalette)));
    }
}
