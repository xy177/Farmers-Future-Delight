package xy177.farmersfuturedelight.common.item;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.block.BlockStandingSign;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.block.BlockHangingSign;
import xy177.farmersfuturedelight.common.tile.TileEntityHangingSign;
import xy177.farmersfuturedelight.core.FFDGameplayHooks;

public final class ItemHangingSign extends Item {
    private final BlockHangingSign ceiling;
    private final BlockHangingSign wall;

    public ItemHangingSign(BlockHangingSign ceiling, BlockHangingSign wall) {
        this.ceiling = ceiling;
        this.wall = wall;
        setRegistryName(ceiling.getRegistryName());
        setUnlocalizedName(FarmerFutureDelight.MODID + "." + ceiling.getWoodName() + "_hanging_sign");
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setMaxStackSize(16);
    }

    @Override
    public int getItemBurnTime(ItemStack stack) {
        return ceiling.isNetherWood() ? 0 : 200;
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
                                      EnumFacing face, float hitX, float hitY, float hitZ) {
        if (face == EnumFacing.UP) return EnumActionResult.FAIL;
        IBlockState clicked = world.getBlockState(pos);
        BlockPos target = clicked.getBlock().isReplaceable(world, pos) ? pos : pos.offset(face);
        ItemStack stack = player.getHeldItem(hand);
        if (!player.canPlayerEdit(target, face, stack)) return EnumActionResult.FAIL;

        EnumFacing forward = player.getHorizontalFacing().getOpposite();
        BlockHangingSign block = face == EnumFacing.DOWN ? ceiling : wall;
        boolean attached = block == ceiling && ceiling.useCenterChain(world, target, forward, player.isSneaking());
        int rotation = face == EnumFacing.DOWN
                ? attached ? MathHelper.floor((player.rotationYaw + 180) * 16 / 360 + 0.5D) & 15
                           : forward.getHorizontalIndex() * 4
                : (forward.getAxis() == face.getAxis() ? nearestPerpendicular(player.rotationYaw, face) : forward)
                        .getHorizontalIndex();
        IBlockState state = block.getStateFromMeta(rotation);
        if (!block.canSurvive(state, world, target) || !world.mayPlace(block, target, false, face, player)) {
            return EnumActionResult.FAIL;
        }
        if (world.isRemote) return EnumActionResult.SUCCESS;
        state = FFDGameplayHooks.waterlogPlacedBlockState(state, world, target);
        if (!world.setBlockState(target, state, 11)) return EnumActionResult.FAIL;
        boolean appliedNBT = ItemBlock.setTileEntityNBT(world, player, target, stack);
        TileEntity tile = world.getTileEntity(target);
        if (tile instanceof TileEntityHangingSign) {
            TileEntityHangingSign sign = (TileEntityHangingSign) tile;
            sign.setAttached(attached);
            if (!appliedNBT) BlockHangingSign.openEditor(player, sign);
        }
        SoundType sound = block.getSoundType(state, world, target, player);
        world.playSound(null, target, sound.getPlaceSound(), SoundCategory.BLOCKS,
                (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
        if (player instanceof EntityPlayerMP) CriteriaTriggers.PLACED_BLOCK.trigger((EntityPlayerMP) player, target, stack);
        if (!player.capabilities.isCreativeMode) stack.shrink(1);
        return EnumActionResult.SUCCESS;
    }

    private static EnumFacing nearestPerpendicular(float yaw, EnumFacing face) {
        double radians = Math.toRadians(yaw);
        return face.getAxis() == EnumFacing.Axis.X
                ? Math.cos(radians) < 0.0D ? EnumFacing.SOUTH : EnumFacing.NORTH
                : Math.sin(radians) < 0.0D ? EnumFacing.WEST : EnumFacing.EAST;
    }
}
