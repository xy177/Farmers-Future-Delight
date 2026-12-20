package xy177.farmersfuturedelight.common.item;

import net.minecraft.block.properties.PropertyInteger;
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
import xy177.farmersfuturedelight.common.block.BlockSegmentedPlant;

public final class ItemSegmentedPlant extends ItemBlock {
    private final PropertyInteger amount;
    private final int burnTime;

    public ItemSegmentedPlant(BlockSegmentedPlant block, int burnTime) {
        super(block);
        amount = block.getAmountProperty();
        this.burnTime = burnTime;
        setRegistryName(block.getRegistryName());
    }

    @Override
    public int getItemBurnTime(ItemStack stack) {
        return burnTime;
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos,
                                     EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
        IBlockState clicked = world.getBlockState(pos);
        BlockPos target = canReplace(world, pos, clicked, player) ? pos : pos.offset(side);
        IBlockState state = world.getBlockState(target);
        if (state.getBlock() == block) {
            return canStack(state, player)
                    ? StackableBlockItemPlacement.tryStackAt(player, world, target, side, hand, block, amount, 4, 11)
                    : EnumActionResult.FAIL;
        }
        return state.getBlock().isReplaceable(world, target)
                ? super.onItemUse(player, world, target, hand, side, hitX, hitY, hitZ)
                : EnumActionResult.FAIL;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public boolean canPlaceBlockOnSide(World world, BlockPos pos, EnumFacing side,
                                       EntityPlayer player, ItemStack stack) {
        BlockPos target = canReplace(world, pos, world.getBlockState(pos), player) ? pos : pos.offset(side);
        IBlockState state = world.getBlockState(target);
        return state.getBlock() == block ? canStack(state, player)
                : state.getBlock().isReplaceable(world, target)
                && super.canPlaceBlockOnSide(world, target, side, player, stack);
    }

    public boolean canReplace(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        return state.getBlock() == block ? canStack(state, player) : state.getBlock().isReplaceable(world, pos);
    }

    public boolean canStack(IBlockState state, EntityPlayer player) {
        return !player.isSneaking() && state.getValue(amount) < 4;
    }
}
