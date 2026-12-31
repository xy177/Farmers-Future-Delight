package xy177.farmersfuturedelight.common.registry;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.block.BlockOre;
import net.minecraft.init.Items;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.oredict.OreDictionary;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.FurnaceExperience;
import xy177.farmersfuturedelight.api.WorkstationRecipes;

final class FFDFurnaceWorkstationCompat {
    private static final Set<String> MO_CREATURES_BLASTING = new HashSet<>(Arrays.asList(
            "ancient_ore", "wyvern_diamond_ore", "wyvern_emerald_ore", "wyvern_gold_ore",
            "wyvern_iron_ore", "wyvern_lapis_ore", "ancientsilverscrap", "ancientsilveringot",
            "ancientsilvernugget", "ancient_silver_block", "ancient_silver_helmet",
            "ancient_silver_chestplate", "ancient_silver_leggings", "ancient_silver_boots",
            "ancient_silver_mattock", "silveraxe", "silversword"));

    private FFDFurnaceWorkstationCompat() {
    }

    static void register() {
        FurnaceRecipes furnace = FurnaceRecipes.instance();
        List<Map.Entry<ItemStack, ItemStack>> smelting = new ArrayList<>(furnace.getSmeltingList().entrySet());
        smelting.sort(Comparator.comparingInt(entry -> entry.getKey().getMetadata()));
        for (Map.Entry<ItemStack, ItemStack> entry : smelting) {
            ItemStack input = entry.getKey();
            ResourceLocation inputId = input.getItem().getRegistryName();
            if (input.isEmpty() || inputId == null) continue;

            ItemStack output = furnace.getSmeltingResult(input);
            ResourceLocation outputId = output.getItem().getRegistryName();
            if (output.isEmpty() || outputId == null || isBuiltIn(inputId) && isBuiltIn(outputId)) continue;

            WorkstationRecipes.Type type = null;
            if (output.getItem() instanceof ItemFood) {
                type = WorkstationRecipes.Type.SMOKING;
            } else if (isBlastable(input, inputId, output)) {
                type = WorkstationRecipes.Type.BLASTING;
            }
            if (type == null || WorkstationRecipes.find(type, Collections.singletonList(input)) != null) continue;

            Float registeredExperience = FurnaceExperience.getRegisteredExperience(input);
            float experience = registeredExperience == null ? furnace.getSmeltingExperience(output) : registeredExperience;
            ResourceLocation id = new ResourceLocation(FarmerFutureDelight.MODID,
                    "furnace_compat/" + inputId.getResourceDomain() + "/" + inputId.getResourcePath()
                            + "/" + input.getMetadata());
            WorkstationRecipes.registerFallback(type, id, Ingredient.fromStacks(input.copy()), output, 100,
                    Float.isFinite(experience) && experience >= 0.0F ? experience : 0.0F);
        }
    }

    private static boolean isBuiltIn(ResourceLocation id) {
        String namespace = id.getResourceDomain();
        return "minecraft".equals(namespace) || FarmerFutureDelight.MODID.equals(namespace);
    }

    private static boolean isBlastable(ItemStack input, ResourceLocation inputId, ItemStack output) {
        if ("mocreatures".equals(inputId.getResourceDomain())
                && MO_CREATURES_BLASTING.contains(inputId.getResourcePath())) {
            return true;
        }
        if (input.getItem() instanceof ItemBlock && ((ItemBlock) input.getItem()).getBlock() instanceof BlockOre
                || hasOreType(input, "ore", "rawOre", "rawMaterial", "rawBlock", "blockRaw")) {
            return true;
        }
        return (input.getItem() instanceof ItemArmor || input.getItem() instanceof ItemTool
                || input.getItem() instanceof ItemSword)
                && (output.getItem() == Items.IRON_NUGGET || output.getItem() == Items.GOLD_NUGGET
                || hasOreType(output, "ingot", "nugget"));
    }

    private static boolean hasOreType(ItemStack stack, String... prefixes) {
        for (int oreId : OreDictionary.getOreIDs(stack)) {
            String name = OreDictionary.getOreName(oreId);
            for (String prefix : prefixes) {
                if (name.startsWith(prefix) && name.length() > prefix.length()
                        && Character.isUpperCase(name.charAt(prefix.length()))) return true;
            }
        }
        return false;
    }
}
