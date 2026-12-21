package xy177.farmersfuturedelight.common.item;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.entity.EntityCushion;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;

public final class ItemCushion extends Item {
    private final EnumDyeColor color;

    public ItemCushion(EnumDyeColor color, String name) {
        this.color = color;
        setMaxStackSize(16);
        setRegistryName(FarmerFutureDelight.MODID, name);
        setUnlocalizedName(FarmerFutureDelight.MODID + "." + name);
        setCreativeTab(FFDCreativeTab.INSTANCE);
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos clicked, EnumHand hand,
            EnumFacing side, float hitX, float hitY, float hitZ) {
        ItemStack stack = player.getHeldItem(hand);
        if (side != EnumFacing.UP || !player.canPlayerEdit(clicked, side, stack)
                || !world.isBlockLoaded(clicked.up())) {
            return EnumActionResult.FAIL;
        }
        EntityCushion cushion = new EntityCushion(world);
        cushion.setColor(color);
        cushion.setLocationAndAngles(clicked.getX() + 0.5D, clicked.getY() + hitY,
                clicked.getZ() + 0.5D, player.getHorizontalFacing().getHorizontalAngle(), 0.0F);
        if (!cushion.hasRoom() || !cushion.hasSupport() || !world.getEntitiesWithinAABB(
                EntityCushion.class, cushion.getEntityBoundingBox()).isEmpty()) {
            return EnumActionResult.FAIL;
        }
        if (world.isRemote) return EnumActionResult.SUCCESS;
        if (stack.hasDisplayName()) cushion.setCustomNameTag(stack.getDisplayName());
        if (!world.spawnEntity(cushion)) return EnumActionResult.FAIL;
        world.playSound(null, cushion.posX, cushion.posY, cushion.posZ, FFDSounds.CUSHION_PLACE,
                SoundCategory.BLOCKS, 0.75F, 0.8F);
        FFDVibrations.emit(world, FFDVibrations.Event.ENTITY_PLACE, cushion.getPosition(), player, null);
        if (!player.capabilities.isCreativeMode) stack.shrink(1);
        return EnumActionResult.SUCCESS;
    }
}

