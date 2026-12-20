package xy177.farmersfuturedelight.common.entity;

import xy177.farmersfuturedelight.common.FFDConfig;
import java.util.Random;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAIRunAroundLikeCrazy;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.passive.EntityZombieHorse;
import net.minecraft.entity.passive.HorseArmorType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import xy177.farmersfuturedelight.common.item.ItemSpear;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class FFDZombieHorseBehavior {
    private static final UUID ARMOR_MODIFIER = UUID.fromString("e218c1d1-ed75-4e6f-ac5d-a263c54b3368");
    private static final DataParameter<ItemStack> BODY_ARMOR =
            EntityDataManager.createKey(EntityZombieHorse.class, DataSerializers.ITEM_STACK);

    private FFDZombieHorseBehavior() {
    }

    public static PathNavigate createNavigator(EntityZombieHorse horse, World world) {
        return new FFDZombieSpearGoal.MountNavigation(horse, world);
    }

    public static float spearMovementInput(EntityZombieHorse horse, float input) {
        return FFDZombieSpearGoal.isMountedSpearAttack(horse) ? input / 0.98F : input;
    }

    public static void applyAttributes(EntityZombieHorse horse) {
        Random random = horse.getRNG();
        horse.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(25.0D);
        horse.getAttributeMap().getAttributeInstanceByName("horse.jumpStrength")
                .setBaseValue(0.5D + (random.nextDouble() + random.nextDouble() + random.nextDouble()) / 15.0D);
        horse.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED)
                .setBaseValue((9.0D + random.nextDouble() + random.nextDouble() + random.nextDouble())
                        / 42.15999984741211D);
    }

    public static void addGoals(EntityZombieHorse horse) {
        horse.tasks.taskEntries.stream().filter(entry -> entry.action instanceof EntityAIPanic)
                .findFirst().ifPresent(entry -> horse.tasks.removeTask(entry.action));
        horse.tasks.taskEntries.stream().filter(entry -> entry.action instanceof EntityAIRunAroundLikeCrazy)
                .findFirst().ifPresent(entry -> horse.tasks.removeTask(entry.action));
        horse.tasks.addTask(1, new EntityAIRunAroundLikeCrazy(horse, 1.2D) {
            @Override
            public boolean shouldExecute() {
                return !(horse.getControllingPassenger() instanceof EntityLiving) && super.shouldExecute();
            }
        });
        horse.tasks.addTask(3, new EntityAITempt(horse, 1.25D, Item.getItemFromBlock(Blocks.RED_MUSHROOM), false));
    }

    public static boolean canSpawn(EntityZombieHorse horse) {
        World world = horse.world;
        BlockPos pos = horse.getPosition();
        Random random = horse.getRNG();
        int skyLight = world.getLightFor(EnumSkyBlock.SKY, pos);
        int skyDarken = world.isThundering() ? 10 : world.getSkylightSubtracted();
        return world.getDifficulty() != EnumDifficulty.PEACEFUL
                && skyLight <= random.nextInt(32)
                && world.getLightFor(EnumSkyBlock.BLOCK, pos) == 0
                && skyLight - skyDarken <= random.nextInt(8);
    }

    public static boolean isMonster(EntityZombieHorse horse, EnumCreatureType type, boolean forSpawnCount) {
        return type == EnumCreatureType.MONSTER && (!forSpawnCount || !horse.isNoDespawnRequired());
    }

    public static void spawnRider(EntityZombieHorse horse) {
        if (horse.world.getDifficulty() == EnumDifficulty.PEACEFUL || horse.isBeingRidden()) return;
        EntityZombie rider = new EntityZombie(horse.world);
        rider.setLocationAndAngles(horse.posX, horse.posY, horse.posZ, horse.rotationYaw, 0.0F);
        rider.onInitialSpawn(horse.world.getDifficultyForLocation(horse.getPosition()), null);
        if (FFDConfig.isContentEnabled("iron_spear")) rider.setItemStackToSlot(EntityEquipmentSlot.MAINHAND,
                new ItemStack(FFDItems.SPEARS[ItemSpear.Tier.IRON.ordinal()]));
        if (rider.startRiding(horse) && !horse.world.spawnEntity(rider)) rider.dismountRidingEntity();
    }

    public static Entity controllingPassenger(EntityZombieHorse horse) {
        if (horse.getPassengers().isEmpty()) return null;
        Entity passenger = horse.getPassengers().get(0);
        return passenger instanceof EntityLiving || horse.isHorseSaddled() ? passenger : null;
    }

    public static double mountedYOffset(EntityZombieHorse horse) {
        double seat = 1.31875F * (horse.isChild() ? 0.5D : 1.0D);
        if (horse.getPassengers().isEmpty()) return seat;
        Entity passenger = horse.getPassengers().get(0);
        return seat + FFDRidingAttachments.riderOffset(passenger) - passenger.getYOffset();
    }

    public static boolean canLeash(EntityZombieHorse horse, EntityPlayer player) {
        return !horse.getLeashed() && (horse.isTame() || !(controllingPassenger(horse) instanceof EntityLiving));
    }

    public static boolean canDespawn(EntityZombieHorse horse) {
        return !horse.isTame();
    }

    public static boolean isSpawnEgg(EntityPlayer player, EnumHand hand) {
        return player.getHeldItem(hand).getItem() == Items.SPAWN_EGG;
    }

    public static boolean interact(EntityZombieHorse horse, EntityPlayer player, EnumHand hand) {
        if (!horse.world.isRemote) horse.enablePersistence();
        if (horse.isBeingRidden()) return false;
        if (!horse.isChild() && horse.isTame() && player.isSneaking()) {
            horse.openGUI(player);
            return true;
        }
        ItemStack stack = player.getHeldItem(hand);
        if (stack.getItem() == Item.getItemFromBlock(Blocks.RED_MUSHROOM)) {
            if (!horse.world.isRemote && feed(horse) && !player.capabilities.isCreativeMode) stack.shrink(1);
            return true;
        }
        if (!stack.isEmpty() && !horse.isTame()) {
            if (!horse.world.isRemote) horse.makeMad();
            return true;
        }
        if (stack.interactWithEntity(player, horse, hand)) return true;
        if (horse.isChild()) return false;
        if (stack.getItem() == Items.SADDLE && !horse.isHorseSaddled()
                || isArmor(horse, stack) && armor(horse).isEmpty()) {
            if (!horse.world.isRemote) {
                ItemStack equipment = stack.copy();
                equipment.setCount(1);
                inventory(horse).setInventorySlotContents(stack.getItem() == Items.SADDLE ? 0 : 1, equipment);
                if (!player.capabilities.isCreativeMode) stack.shrink(1);
            }
            return true;
        }
        if (!horse.world.isRemote) {
            player.rotationYaw = horse.rotationYaw;
            player.rotationPitch = horse.rotationPitch;
            horse.setEatingHaystack(false);
            player.startRiding(horse);
        }
        return true;
    }

    public static boolean feed(EntityZombieHorse horse) {
        boolean healed = horse.getHealth() < horse.getMaxHealth();
        if (healed) horse.heal(3.0F);
        boolean trained = (!horse.isTame() || healed) && horse.getTemper() < horse.getMaxTemper();
        if (trained) horse.increaseTemper(3);
        if (healed || trained) {
            horse.playSound(FFDSounds.ZOMBIE_HORSE_EAT, 1.0F, 1.0F + (horse.getRNG().nextFloat() - 0.5F) * 0.2F);
        }
        return healed || trained;
    }

    public static boolean isArmor(EntityZombieHorse horse, ItemStack stack) {
        return !stack.isEmpty() && stack.getItem().getHorseArmorType(stack) != HorseArmorType.NONE;
    }

    public static void registerArmor(EntityZombieHorse horse) {
        horse.getDataManager().register(BODY_ARMOR, ItemStack.EMPTY);
    }

    public static ItemStack armor(EntityZombieHorse horse) {
        return horse.getDataManager().get(BODY_ARMOR);
    }

    public static void updateArmor(EntityZombieHorse horse) {
        if (horse.world.isRemote) return;
        ItemStack previous = armor(horse);
        ItemStack stack = inventory(horse).getStackInSlot(1);
        if (ItemStack.areItemStacksEqual(previous, stack)) return;
        horse.getDataManager().set(BODY_ARMOR, stack.copy());
        IAttributeInstance attribute = horse.getEntityAttribute(SharedMonsterAttributes.ARMOR);
        attribute.removeModifier(ARMOR_MODIFIER);
        if (isArmor(horse, stack)) {
            int protection = stack.getItem().getHorseArmorType(stack).getProtection();
            attribute.applyModifier(new AttributeModifier(ARMOR_MODIFIER, "Horse armor modifier", protection, 0).setSaved(false));
        }
        FFDHorseSounds.applyNetheriteArmorAttributes(horse, stack.getItem() == FFDItems.NETHERITE_HORSE_ARMOR);
        if (horse.ticksExisted > 20 && previous.getItem() != stack.getItem()) {
            horse.playSound(stack.isEmpty() ? FFDSounds.HORSE_ARMOR_UNEQUIP : FFDSounds.HORSE_ARMOR, 0.5F, 1.0F);
        }
    }

    public static void readArmor(EntityZombieHorse horse, NBTTagCompound tag) {
        ItemStack stack = new ItemStack(tag.getCompoundTag("ArmorItem"));
        inventory(horse).setInventorySlotContents(1, isArmor(horse, stack) ? stack : ItemStack.EMPTY);
    }

    public static void writeArmor(EntityZombieHorse horse, NBTTagCompound tag) {
        ItemStack stack = inventory(horse).getStackInSlot(1);
        if (!stack.isEmpty()) tag.setTag("ArmorItem", stack.writeToNBT(new NBTTagCompound()));
    }

    public static IInventory inventory(EntityZombieHorse horse) {
        return ObfuscationReflectionHelper.getPrivateValue(AbstractHorse.class, horse, "field_110296_bG");
    }

    public static void checkSunlight(EntityZombieHorse horse) {
        World world = horse.world;
        if (world.isRemote || !world.isDaytime() || horse.isWet() || !horse.isEntityAlive()) return;
        BlockPos eye = new BlockPos(horse.posX, horse.posY + horse.getEyeHeight(), horse.posZ);
        float brightness = horse.getBrightness();
        Random random = horse.getRNG();
        if (brightness <= 0.5F || random.nextFloat() * 30.0F >= (brightness - 0.4F) * 2.0F
                || !world.canSeeSky(eye)) return;
        ItemStack stack = inventory(horse).getStackInSlot(1);
        if (stack.isEmpty()) {
            horse.setFire(8);
        } else if (stack.isItemStackDamageable()) {
            stack.damageItem(random.nextInt(2), horse);
            inventory(horse).markDirty();
        }
    }
}
