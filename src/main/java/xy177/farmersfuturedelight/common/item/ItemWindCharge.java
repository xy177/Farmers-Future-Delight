package xy177.farmersfuturedelight.common.item;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.entity.EntityWindCharge;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class ItemWindCharge extends Item {
    private static final int USE_COOLDOWN_TICKS = 10;

    public ItemWindCharge() {
        setRegistryName(FarmerFutureDelight.MODID, "wind_charge");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".wind_charge");
        setCreativeTab(FFDCreativeTab.INSTANCE);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (player.getCooldownTracker().hasCooldown(this)) {
            return new ActionResult<>(EnumActionResult.FAIL, stack);
        }
        if (!world.isRemote) {
            EntityWindCharge charge = new EntityWindCharge(world);
            charge.setPosition(player.posX, player.posY + player.getEyeHeight(), player.posZ);
            charge.setOwner(player);
            charge.shoot(player.getLookVec(), 1.5F, 1.0F);
            charge.motionX += player.motionX;
            charge.motionY += player.onGround ? 0.0D : player.motionY;
            charge.motionZ += player.motionZ;
            world.spawnEntity(charge);
            player.addStat(StatList.getObjectUseStats(this));
        }
        world.playSound(null, player.posX, player.posY, player.posZ, FFDSounds.WIND_CHARGE_THROW,
                SoundCategory.NEUTRAL, 0.5F, 0.4F / (world.rand.nextFloat() * 0.4F + 0.8F));
        player.getCooldownTracker().setCooldown(this, USE_COOLDOWN_TICKS);
        if (!player.capabilities.isCreativeMode) stack.shrink(1);
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }
}
