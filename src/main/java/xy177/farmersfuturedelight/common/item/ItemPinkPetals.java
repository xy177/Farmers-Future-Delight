package xy177.farmersfuturedelight.common.item;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.common.block.BlockPinkPetals;

public final class ItemPinkPetals extends ItemBlock {
    public ItemPinkPetals(BlockPinkPetals block) {
        super(block);
        setRegistryName(block.getRegistryName());
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos,
                                     EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
        EnumActionResult result = StackableBlockItemPlacement.tryStack(
                player, world, pos, side, hand, block, BlockPinkPetals.AMOUNT, 4, 11);
        return result == EnumActionResult.PASS
                ? super.onItemUse(player, world, pos, hand, side, hitX, hitY, hitZ) : result;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public boolean canPlaceBlockOnSide(World world, BlockPos pos, EnumFacing side,
                                       EntityPlayer player, ItemStack stack) {
        IBlockState state = world.getBlockState(pos);
        BlockPos target = state.getBlock().isReplaceable(world, pos) ? pos : pos.offset(side);
        return !player.isSneaking() && (canStack(state) || canStack(world.getBlockState(target)))
                || super.canPlaceBlockOnSide(world, pos, side, player, stack);
    }

    private boolean canStack(IBlockState state) {
        return state.getBlock() == block && state.getValue(BlockPinkPetals.AMOUNT) < 4;
    }
}
