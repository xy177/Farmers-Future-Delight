package xy177.farmersfuturedelight.common.item;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.block.BlockPiglinHead;
import xy177.farmersfuturedelight.common.tile.TileEntityPiglinHead;

public final class ItemPiglinHead extends ItemBlock {
    public ItemPiglinHead(BlockPiglinHead block) {
        super(block);
    }

    @Override
    public EnumRarity getRarity(ItemStack stack) {
        return EnumRarity.UNCOMMON;
    }

    @Override
    public EntityEquipmentSlot getEquipmentSlot(ItemStack stack) {
        return EntityEquipmentSlot.HEAD;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack held = player.getHeldItem(hand);
        if (!player.getItemStackFromSlot(EntityEquipmentSlot.HEAD).isEmpty()) {
            return new ActionResult<>(EnumActionResult.FAIL, held);
        }
        player.setItemStackToSlot(EntityEquipmentSlot.HEAD, held.splitStack(1));
        return new ActionResult<>(EnumActionResult.SUCCESS, held);
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
                                      EnumFacing facing, float hitX, float hitY, float hitZ) {
        return facing == EnumFacing.DOWN ? EnumActionResult.FAIL : super.onItemUse(player, world, pos, hand, facing, hitX, hitY, hitZ);
    }

    @Override
    public boolean placeBlockAt(ItemStack stack, EntityPlayer player, World world, BlockPos pos, EnumFacing facing,
                                float hitX, float hitY, float hitZ, IBlockState state) {
        if (!super.placeBlockAt(stack, player, world, pos, facing, hitX, hitY, hitZ, state)) return false;
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TileEntityPiglinHead && facing == EnumFacing.UP) {
            ((TileEntityPiglinHead) tile).setRotation(MathHelper.floor(player.rotationYaw * 16.0F / 360.0F + 0.5D));
        }
        return true;
    }
}
