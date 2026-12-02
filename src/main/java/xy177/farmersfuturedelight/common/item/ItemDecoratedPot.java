package xy177.farmersfuturedelight.common.item;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.tile.TileEntityDecoratedPot;

public final class ItemDecoratedPot extends ItemBlock {
    public ItemDecoratedPot(Block block) {
        super(block);
        setMaxStackSize(64);
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        List<ItemStack> decorations = TileEntityDecoratedPot.decorationsFromStack(stack);
        if (decorations.stream().allMatch(ItemStack::isEmpty)) return;
        tooltip.add("");
        for (int side : new int[] {TileEntityDecoratedPot.FRONT, TileEntityDecoratedPot.LEFT,
                TileEntityDecoratedPot.RIGHT, TileEntityDecoratedPot.BACK}) {
            ItemStack decoration = decorations.get(side);
            if (!decoration.isEmpty()) tooltip.add(TextFormatting.GRAY + decoration.getDisplayName());
        }
    }
}
