package xy177.farmersfuturedelight.common.registry;

import java.util.Arrays;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.Ingredient;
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

    private static Ingredient ingredients() {
        ItemStack[] choices = new ItemStack[FFDItems.POTTERY_SHERDS.length + 1];
        choices[0] = new ItemStack(Items.BRICK);
        for (int index = 0; index < FFDItems.POTTERY_SHERDS.length; ++index) {
            choices[index + 1] = new ItemStack(FFDItems.POTTERY_SHERDS[index]);
        }
        return Ingredient.fromStacks(choices);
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
