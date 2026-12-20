package xy177.farmersfuturedelight.common.registry;

import java.util.Arrays;
import javax.annotation.Nullable;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.oredict.ShapedOreRecipe;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.tile.TileEntityDecoratedPot;

public final class RecipeDecoratedPot extends ShapedOreRecipe {
    public static final ResourceLocation ID = new ResourceLocation(FarmerFutureDelight.MODID, "decorated_pot");

    public RecipeDecoratedPot() {
        super(ID, new ItemStack(FFDItems.DECORATED_POT),
                " B ", "B B", " B ", 'B', ingredients());
        setRegistryName(ID);
    }

    public static Ingredient ingredients() {
        NonNullList<ItemStack> choices = NonNullList.create();
        choices.add(new ItemStack(Items.BRICK));
        for (Item sherd : FFDItems.POTTERY_SHERDS) {
            choices.add(new ItemStack(sherd));
        }
        for (Item sherd : FFDPotterySherds.registeredItems()) {
            int start = choices.size();
            sherd.getSubItems(CreativeTabs.SEARCH, choices);
            if (choices.size() == start) choices.add(new ItemStack(sherd));
        }
        ItemStack[] stacks = choices.toArray(new ItemStack[0]);
        if (stacks.length == FFDItems.POTTERY_SHERDS.length + 1) return Ingredient.fromStacks(stacks);
        return new Ingredient(stacks) {
            @Override
            public boolean apply(@Nullable ItemStack stack) {
                return stack != null && !stack.isEmpty()
                        && (FFDPotterySherds.getPatternTexture(stack.getItem()) != null || super.apply(stack));
            }

            @Override
            public boolean isSimple() {
                return false;
            }
        };
    }

    @Override
    public ItemStack getCraftingResult(InventoryCrafting grid) {
        for (int slot = 0; slot < grid.getSizeInventory(); ++slot) {
            ItemStack back = grid.getStackInSlot(slot);
            if (back.isEmpty()) continue;
            int column = slot % grid.getWidth();
            int row = slot / grid.getWidth();
            return TileEntityDecoratedPot.createStack(Arrays.asList(back,
                    grid.getStackInRowAndColumn(column - 1, row + 1), grid.getStackInRowAndColumn(column + 1, row + 1),
                    grid.getStackInRowAndColumn(column, row + 2)));
        }
        return ItemStack.EMPTY;
    }
}
