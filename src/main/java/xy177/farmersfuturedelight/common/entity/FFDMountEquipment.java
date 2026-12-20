package xy177.farmersfuturedelight.common.entity;

import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityLlama;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntityZombieHorse;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDMountEquipment {
    private FFDMountEquipment() {
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onShear(PlayerInteractEvent.EntityInteract event) {
        Entity target = event.getTarget();
        EntityPlayer player = event.getEntityPlayer();
        ItemStack tool = event.getItemStack();
        if (tool.getItem() != Items.SHEARS || player.isSneaking() || target.isBeingRidden()
                || !target.isEntityAlive()) return;
        if (target instanceof AbstractHorse) {
            if (!shearHorse((AbstractHorse) target, player, tool)) return;
        } else if (target instanceof EntityPig && ((EntityPig) target).getSaddled()) {
            EntityPig pig = (EntityPig) target;
            ItemStack saddle = FFDSpringAnimals.getPigSaddle(pig);
            if (!canShear(player, saddle)) return;
            if (!pig.world.isRemote) {
                FFDSpringAnimals.clearPigSaddle(pig);
                finishShearing(pig, player, tool, saddle, FFDSounds.SADDLE_UNEQUIP);
            }
        } else {
            return;
        }
        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
    }

    public static boolean shearHorse(AbstractHorse horse, EntityPlayer player, ItemStack tool) {
        IInventory inventory = ObfuscationReflectionHelper.getPrivateValue(AbstractHorse.class, horse, "field_110296_bG");
        ItemStack body = inventory.getStackInSlot(1);
        ItemStack saddle = inventory.getStackInSlot(0);
        if (horse.isArmor(body) && canShear(player, body)) {
            if (!horse.world.isRemote) {
                inventory.setInventorySlotContents(1, ItemStack.EMPTY);
                boolean inventoryPlaysSound = horse.ticksExisted > 20
                        && (horse.getClass() == EntityHorse.class || horse.getClass() == EntityZombieHorse.class);
                SoundEvent sound = horse instanceof EntityLlama ? FFDSounds.LLAMA_CARPET_UNEQUIP
                        : inventoryPlaysSound ? null : FFDSounds.HORSE_ARMOR_UNEQUIP;
                finishShearing(horse, player, tool, body, sound);
            }
            return true;
        }
        if (saddle.getItem() != Items.SADDLE || !canShear(player, saddle)) return false;
        if (!horse.world.isRemote) {
            inventory.setInventorySlotContents(0, ItemStack.EMPTY);
            finishShearing(horse, player, tool, saddle, FFDSounds.SADDLE_UNEQUIP);
        }
        return true;
    }

    static boolean canShear(EntityPlayer player, ItemStack equipment) {
        return !equipment.isEmpty() && (player.capabilities.isCreativeMode || !EnchantmentHelper.hasBindingCurse(equipment));
    }

    static void finishShearing(Entity target, EntityPlayer player, ItemStack tool, ItemStack removed, SoundEvent sound) {
        target.entityDropItem(removed, target.getMountedYOffset() > 0 ? (float) target.getMountedYOffset() : 0);
        tool.damageItem(1, player);
        FFDVibrations.emit(target.world, FFDVibrations.Event.UNEQUIP, target.getPosition(), target, null);
        FFDVibrations.emit(target.world, FFDVibrations.Event.SHEAR, target.getPosition(), player, null);
        if (sound != null) target.playSound(sound, 1.0F, 1.0F);
    }
}
