package xy177.farmersfuturedelight.common.entity;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.advancement.FFDAdvancements;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDWolfArmor {
    private static final String SAVE_KEY = "FFDWolfArmor";
    private static DataParameter<ItemStack> armorKey;

    private FFDWolfArmor() {
    }

    public static void defineKey() {
        armorKey = EntityDataManager.createKey(EntityWolf.class, DataSerializers.ITEM_STACK);
    }

    public static void initialize(EntityWolf wolf) {
        if (supported(wolf)) wolf.getDataManager().register(armorKey, ItemStack.EMPTY);
    }

    public static boolean supported(Object entity) {
        return entity.getClass() == EntityWolf.class;
    }

    public static ItemStack get(EntityWolf wolf) {
        return supported(wolf) ? wolf.getDataManager().get(armorKey) : ItemStack.EMPTY;
    }

    public static void set(EntityWolf wolf, ItemStack armor) {
        wolf.getDataManager().set(armorKey, armor);
    }

    public static void write(EntityWolf wolf, NBTTagCompound tag) {
        ItemStack armor = get(wolf);
        if (!armor.isEmpty()) tag.setTag(SAVE_KEY, armor.writeToNBT(new NBTTagCompound()));
    }

    public static void read(EntityWolf wolf, NBTTagCompound tag) {
        if (!supported(wolf)) return;
        ItemStack armor = new ItemStack(tag.getCompoundTag(SAVE_KEY));
        set(wolf, armor.getItem() == FFDItems.WOLF_ARMOR ? armor : ItemStack.EMPTY);
    }

    public static boolean canEquip(EntityWolf wolf) {
        return supported(wolf) && wolf.isEntityAlive() && wolf.isTamed() && !wolf.isChild() && get(wolf).isEmpty();
    }

    public static void equip(EntityWolf wolf, ItemStack stack) {
        ItemStack armor = stack.copy();
        armor.setCount(1);
        set(wolf, armor);
        wolf.playSound(FFDSounds.WOLF_ARMOR_EQUIP, 1.0F, 1.0F);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!supported(event.getTarget())) return;
        EntityWolf wolf = (EntityWolf) event.getTarget();
        EntityPlayer player = event.getEntityPlayer();
        if (!wolf.isTamed() || !wolf.isOwner(player)) return;
        ItemStack held = event.getItemStack();
        ItemStack armor = get(wolf);
        Item item = held.getItem();
        if (item == FFDItems.WOLF_ARMOR && canEquip(wolf)) {
            if (!wolf.world.isRemote) {
                equip(wolf, held);
                if (!player.capabilities.isCreativeMode) held.shrink(1);
            }
        } else if (!armor.isEmpty() && item == Items.SHEARS) {
            if (!wolf.world.isRemote) {
                set(wolf, ItemStack.EMPTY);
                wolf.entityDropItem(armor, 0.0F);
                wolf.playSound(FFDSounds.WOLF_ARMOR_UNEQUIP, 1.0F, 1.0F);
                held.damageItem(1, player);
                if (player instanceof EntityPlayerMP) FFDAdvancements.REMOVE_WOLF_ARMOR.trigger((EntityPlayerMP) player);
            }
        } else if (!armor.isEmpty() && item == FFDItems.ARMADILLO_SCUTE && armor.isItemDamaged() && wolf.isSitting()) {
            if (!wolf.world.isRemote) {
                ItemStack repaired = armor.copy();
                repaired.setItemDamage(Math.max(0, armor.getItemDamage() - armor.getMaxDamage() / 8));
                set(wolf, repaired);
                held.shrink(1);
                wolf.playSound(FFDSounds.WOLF_ARMOR_REPAIR, 1.0F, 1.0F);
                if (!repaired.isItemDamaged() && player instanceof EntityPlayerMP) {
                    FFDAdvancements.REPAIR_WOLF_ARMOR.trigger((EntityPlayerMP) player);
                }
            }
        } else {
            return;
        }
        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
    }

    public static int crackLevel(ItemStack armor) {
        if (armor.isEmpty()) return 0;
        float remaining = 1.0F - (float) armor.getItemDamage() / armor.getMaxDamage();
        return remaining < 0.32F ? 3 : remaining < 0.69F ? 2 : remaining < 0.95F ? 1 : 0;
    }

    public static boolean canAbsorb(DamageSource source) {
        switch (source.getDamageType()) {
            case "cramming": case "drown": case "dryOut": case "dry_out": case "freeze":
            case "inWall": case "indirectMagic": case "magic": case "outOfWorld":
            case "outside_border": case "generic_kill": case "starve": case "thorns": case "wither":
                return false;
            default:
                return true;
        }
    }

    public static SoundEvent hurtSound(SoundEvent original, EntityWolf wolf, DamageSource source) {
        return !get(wolf).isEmpty() && canAbsorb(source) ? FFDSounds.WOLF_ARMOR_DAMAGE : original;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurt(LivingHurtEvent event) {
        if (!supported(event.getEntity()) || event.getEntity().world.isRemote
                || event.getAmount() <= 0.0F || !canAbsorb(event.getSource())) return;
        EntityWolf wolf = (EntityWolf) event.getEntity();
        ItemStack armor = get(wolf);
        if (armor.isEmpty()) return;
        ItemStack damaged = armor.copy();
        damaged.attemptDamageItem(MathHelper.ceil(event.getAmount()), wolf.getRNG(), null);
        if (damaged.getItemDamage() >= damaged.getMaxDamage()) {
            damaged = ItemStack.EMPTY;
            wolf.playSound(FFDSounds.WOLF_ARMOR_BREAK, 1.0F, 1.0F);
        }
        set(wolf, damaged);
        if (crackLevel(armor) != crackLevel(damaged)) {
            wolf.playSound(FFDSounds.WOLF_ARMOR_CRACK, 1.0F, 1.0F);
            ((WorldServer) wolf.world).spawnParticle(EnumParticleTypes.ITEM_CRACK,
                    wolf.posX, wolf.posY + 1.0D, wolf.posZ, 20, 0.2D, 0.1D, 0.2D, 0.1D,
                    Item.getIdFromItem(FFDItems.ARMADILLO_SCUTE), 0);
        }
        event.setAmount(0.0F);
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (!supported(event.getEntity())) return;
        EntityWolf wolf = (EntityWolf) event.getEntity();
        ItemStack armor = get(wolf);
        if (armor.isEmpty()) return;
        set(wolf, ItemStack.EMPTY);
        EntityItem drop = new EntityItem(wolf.world, wolf.posX, wolf.posY, wolf.posZ, armor);
        drop.setDefaultPickupDelay();
        event.getDrops().add(drop);
    }
}
