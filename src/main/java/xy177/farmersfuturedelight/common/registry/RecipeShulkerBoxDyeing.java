package xy177.farmersfuturedelight.common.registry;

import net.minecraft.block.Block;
import net.minecraft.block.BlockShulkerBox;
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
import xy177.farmersfuturedelight.common.FFDEnumValues;

public final class RecipeShulkerBoxDyeing extends IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {
    private final EnumDyeColor color;

    public RecipeShulkerBoxDyeing(EnumDyeColor color) {
        this.color = color;
    }

    @Override
    public boolean matches(InventoryCrafting inventory, World world) {
        return !getCraftingResult(inventory).isEmpty();
    }

    @Override
    public ItemStack getCraftingResult(InventoryCrafting inventory) {
        ItemStack box = ItemStack.EMPTY;
        EnumDyeColor dyeColor = null;
        Block targetBlock = BlockShulkerBox.getBlockByColor(color);
        for (int slot = 0; slot < inventory.getSizeInventory(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) continue;
            Block inputBlock = Block.getBlockFromItem(stack.getItem());
            if (inputBlock instanceof BlockShulkerBox && box.isEmpty()) {
                if (inputBlock == targetBlock) return ItemStack.EMPTY;
                box = stack;
            } else if (dyeColor == null) {
                dyeColor = DyeUtils.colorFromStack(stack).orElse(null);
                if (dyeColor == null) return ItemStack.EMPTY;
            } else {
                return ItemStack.EMPTY;
            }
        }
        if (box.isEmpty() || dyeColor != color) return ItemStack.EMPTY;
        ItemStack result = getRecipeOutput();
        if (box.hasTagCompound()) result.setTagCompound(box.getTagCompound().copy());
        return result;
    }

    @Override
    public boolean canFit(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public ItemStack getRecipeOutput() {
        return new ItemStack(BlockShulkerBox.getBlockByColor(color));
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> ingredients = NonNullList.create();
        ItemStack[] boxes = new ItemStack[FFDEnumValues.DYE_COUNT - 1];
        int index = 0;
        for (int dyeIndex = 0; dyeIndex < FFDEnumValues.DYE_COUNT; dyeIndex++) {
            EnumDyeColor sourceColor = FFDEnumValues.dyeColor(dyeIndex);
            if (sourceColor == color) continue;
            boxes[index++] = new ItemStack(BlockShulkerBox.getBlockByColor(sourceColor));
        }
        ingredients.add(Ingredient.fromStacks(boxes));
        ingredients.add(FFDRegistryEvents.dyeIngredient(color));
        return ingredients;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(InventoryCrafting inventory) {
        return ForgeHooks.defaultRecipeGetRemainingItems(inventory);
    }

    @Override
    public boolean isDynamic() {
        return false;
    }

    @Override
    public String getGroup() {
        return "shulker_box_dyeing";
    }
}
