package xy177.farmersfuturedelight.common.registry;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.NonNullList;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.oredict.DyeUtils;
import net.minecraftforge.registries.IForgeRegistryEntry;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDEnumValues;
import xy177.farmersfuturedelight.common.item.ItemBundle;

public final class RecipeBundleDyeing extends IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {
    private final EnumDyeColor color;

    public RecipeBundleDyeing(EnumDyeColor color) {
        this.color = color;
        setRegistryName(FarmerFutureDelight.MODID, color == EnumDyeColor.WHITE ? "bundle_dyeing" :
                "bundle_dyeing_" + color.getName());
    }

    @Override
    public boolean matches(InventoryCrafting inventory, World world) {
        return !getCraftingResult(inventory).isEmpty();
    }

    @Override
    public ItemStack getCraftingResult(InventoryCrafting inventory) {
        ItemStack bundle = ItemStack.EMPTY;
        EnumDyeColor dyeColor = null;
        for (int slot = 0; slot < inventory.getSizeInventory(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) continue;
            if (ItemBundle.isBundle(stack) && bundle.isEmpty()) {
                bundle = stack;
            } else if (dyeColor == null && FFDRecipeLegacyDyeGate.allowsDye(stack)) {
                dyeColor = DyeUtils.colorFromStack(stack).orElse(null);
                if (dyeColor == null) return ItemStack.EMPTY;
            } else {
                return ItemStack.EMPTY;
            }
        }
        if (bundle.isEmpty() || dyeColor != color || bundle.getMetadata() == color.getMetadata() + 1) {
            return ItemStack.EMPTY;
        }
        ItemStack result = bundle.copy();
        result.setCount(1);
        result.setItemDamage(color.getMetadata() + 1);
        return result;
    }

    @Override public boolean canFit(int width, int height) { return width * height >= 2; }
    @Override public ItemStack getRecipeOutput() { return new ItemStack(FFDItems.BUNDLE, 1, color.getMetadata() + 1); }
    @Override public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> ingredients = NonNullList.create();
        ItemStack[] bundles = new ItemStack[FFDEnumValues.DYE_COUNT];
        int index = 0;
        for (int metadata = 0; metadata <= bundles.length; metadata++) {
            if (metadata == color.getMetadata() + 1) continue;
            bundles[index++] = new ItemStack(FFDItems.BUNDLE, 1, metadata);
        }
        ingredients.add(Ingredient.fromStacks(bundles));
        ingredients.add(FFDRegistryEvents.dyeIngredient(color));
        return ingredients;
    }
    @Override public NonNullList<ItemStack> getRemainingItems(InventoryCrafting inventory) {
        return ForgeHooks.defaultRecipeGetRemainingItems(inventory);
    }
    @Override public boolean isDynamic() { return false; }
    @Override public String getGroup() { return "bundle_dyeing"; }
}
