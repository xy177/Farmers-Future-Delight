package xy177.farmersfuturedelight.common.item;

import net.minecraft.block.BlockBed;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.block.BlockStrawBed;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class ItemStrawBed extends ItemBlock {
    public ItemStrawBed(BlockStrawBed bed) {
        super(bed);
        setRegistryName(bed.getRegistryName());
        setMaxStackSize(16);
        setCreativeTab(FFDCreativeTab.INSTANCE);
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
            EnumFacing side, float hitX, float hitY, float hitZ) {
        if (side != EnumFacing.UP) return EnumActionResult.FAIL;
        BlockPos foot = world.getBlockState(pos).getBlock().isReplaceable(world, pos) ? pos : pos.up();
        EnumFacing facing = player.getHorizontalFacing();
        BlockPos head = foot.offset(facing);
        ItemStack stack = player.getHeldItem(hand);
        if (!player.canPlayerEdit(foot, side, stack) || !player.canPlayerEdit(head, side, stack)
                || !world.mayPlace(block, foot, false, side, player)
                || !world.mayPlace(block, head, false, side, player)) {
            return EnumActionResult.FAIL;
        }
        if (world.isRemote) return EnumActionResult.SUCCESS;
        IBlockState state = block.getDefaultState().withProperty(BlockBed.FACING, facing);
        if (!world.setBlockState(foot, state.withProperty(BlockBed.PART, BlockBed.EnumPartType.FOOT), 10)) {
            return EnumActionResult.FAIL;
        }
        if (!world.setBlockState(head, state.withProperty(BlockBed.PART, BlockBed.EnumPartType.HEAD), 10)) {
            world.setBlockToAir(foot);
            return EnumActionResult.FAIL;
        }
        world.notifyNeighborsOfStateChange(foot, block, false);
        world.notifyNeighborsOfStateChange(head, block, false);
        world.playSound(null, foot, FFDSounds.STRAW_BED.getPlaceSound(), SoundCategory.BLOCKS, 1, 1);
        if (!player.capabilities.isCreativeMode) stack.shrink(1);
        return EnumActionResult.SUCCESS;
    }
}

