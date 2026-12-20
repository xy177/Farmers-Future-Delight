package xy177.farmersfuturedelight.common.entity;

import java.util.UUID;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.passive.EntityDonkey;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityMule;
import net.minecraft.entity.passive.EntitySkeletonHorse;
import net.minecraft.entity.passive.EntityZombieHorse;
import net.minecraft.entity.passive.HorseArmorType;
import net.minecraft.init.SoundEvents;
import net.minecraft.block.material.Material;
import net.minecraft.util.SoundEvent;
import net.minecraft.item.ItemStack;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class FFDHorseSounds {
    private static final UUID NETHERITE_TOUGHNESS = UUID.fromString("323a75b2-b34d-43c7-8621-427a76d5b508");
    private static final UUID NETHERITE_KNOCKBACK_RESISTANCE = UUID.fromString("ca626720-8a57-40e0-a0ee-b2ef1db1034b");
    private FFDHorseSounds() {
    }

    public static boolean skipLegacyAmbientAnimation(AbstractHorse horse) {
        Class<?> type = horse.getClass();
        return type == EntityHorse.class || type == EntityDonkey.class || type == EntityMule.class
                || type == EntityZombieHorse.class || (horse.ticksExisted == 0 && type == EntitySkeletonHorse.class);
    }

    public static void armorChanged(EntityHorse horse, HorseArmorType previous) {
        if (horse.getClass() == EntityHorse.class && !horse.world.isRemote && horse.ticksExisted > 20
                && previous != HorseArmorType.NONE && horse.getHorseArmorType() == HorseArmorType.NONE) {
            horse.playSound(FFDSounds.HORSE_ARMOR_UNEQUIP, 1.0F, 1.0F);
        }
    }

    public static void updateArmorAttributes(EntityHorse horse) {
        if (horse.world.isRemote) return;
        boolean netherite = horse.getHorseArmorType() == FFDItems.NETHERITE_HORSE_ARMOR
                .getHorseArmorType(new ItemStack(FFDItems.NETHERITE_HORSE_ARMOR));
        applyNetheriteArmorAttributes(horse, netherite);
    }

    public static void applyNetheriteArmorAttributes(AbstractHorse horse, boolean netherite) {
        adjustArmorAttribute(horse.getEntityAttribute(SharedMonsterAttributes.ARMOR_TOUGHNESS),
                NETHERITE_TOUGHNESS, 3.0D, netherite);
        adjustArmorAttribute(horse.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE),
                NETHERITE_KNOCKBACK_RESISTANCE, 0.1D, netherite);
    }

    public static void adjustArmorAttribute(IAttributeInstance attribute, UUID id, double amount, boolean equipped) {
        attribute.removeModifier(id);
        if (equipped) attribute.applyModifier(new AttributeModifier(id, "Horse armor modifier", amount, 0).setSaved(false));
    }

    public static SoundEvent angry(SoundEvent sound, AbstractHorse horse) {
        if (horse.getClass() == EntityHorse.class && horse.isChild()) return FFDSounds.BABY_HORSE_ANGRY;
        return horse.getClass() == EntityZombieHorse.class ? FFDSounds.ZOMBIE_HORSE_ANGRY : sound;
    }

    public static boolean useSwimSound(boolean inWater, net.minecraft.entity.Entity entity, net.minecraft.block.Block support) {
        if (!inWater || !entity.onGround || entity.getClass() != EntitySkeletonHorse.class) return inWater;
        return support.getDefaultState().getMaterial().isLiquid();
    }

    public static float volume(float volume, SoundEvent sound, AbstractHorse horse) {
        if (sound == SoundEvents.ENTITY_GENERIC_SWIM && horse.getClass() == EntitySkeletonHorse.class
                && horse.isInWater()) {
            return horse.onGround ? 0.3F : Math.min(0.1F, volume * 25.0F);
        }
        return volume;
    }

    public static SoundEvent adapt(SoundEvent sound, AbstractHorse horse) {
        Class<?> type = horse.getClass();
        if (type != EntityHorse.class && type != EntitySkeletonHorse.class && type != EntityZombieHorse.class) return sound;
        boolean baby = type == EntityHorse.class && horse.isChild();
        if (type == EntitySkeletonHorse.class && horse.isInWater()) {
            if (sound == SoundEvents.ENTITY_HORSE_JUMP) return FFDSounds.SKELETON_HORSE_JUMP_WATER;
        }
        if (sound == SoundEvents.ENTITY_HORSE_ARMOR) return FFDSounds.HORSE_ARMOR;
        if (sound == SoundEvents.ENTITY_HORSE_SADDLE) return FFDSounds.HORSE_SADDLE;
        if (sound == SoundEvents.ENTITY_HORSE_EAT) {
            if (baby) return FFDSounds.BABY_HORSE_EAT;
            return type == EntityZombieHorse.class ? FFDSounds.ZOMBIE_HORSE_EAT : FFDSounds.HORSE_EAT;
        }
        if (sound == SoundEvents.ENTITY_HORSE_AMBIENT) {
            if (baby) return FFDSounds.BABY_HORSE_AMBIENT;
            if (type == EntitySkeletonHorse.class) return FFDSounds.SKELETON_HORSE_AMBIENT;
            if (type == EntityZombieHorse.class) return FFDSounds.ZOMBIE_HORSE_AMBIENT;
            return FFDSounds.HORSE_AMBIENT;
        }
        if (sound == SoundEvents.ENTITY_SKELETON_HORSE_AMBIENT) {
            if (horse.isInsideOfMaterial(Material.WATER)) return FFDSounds.SKELETON_HORSE_AMBIENT_WATER;
            return FFDSounds.SKELETON_HORSE_AMBIENT;
        }
        if (sound == SoundEvents.ENTITY_ZOMBIE_HORSE_AMBIENT) {
            return FFDSounds.ZOMBIE_HORSE_AMBIENT;
        }
        if (sound == SoundEvents.ENTITY_HORSE_ANGRY) {
            if (baby) return FFDSounds.BABY_HORSE_ANGRY;
            if (type == EntityZombieHorse.class) return FFDSounds.ZOMBIE_HORSE_ANGRY;
            return FFDSounds.HORSE_ANGRY;
        }
        if (sound == SoundEvents.ENTITY_HORSE_BREATHE) {
            return baby ? FFDSounds.BABY_HORSE_BREATHE : FFDSounds.HORSE_BREATHE;
        }
        if (sound == SoundEvents.ENTITY_HORSE_DEATH
                || sound == SoundEvents.ENTITY_SKELETON_HORSE_DEATH
                || sound == SoundEvents.ENTITY_ZOMBIE_HORSE_DEATH) {
            if (baby) return FFDSounds.BABY_HORSE_DEATH;
            if (type == EntitySkeletonHorse.class) return FFDSounds.SKELETON_HORSE_DEATH;
            if (type == EntityZombieHorse.class) return FFDSounds.ZOMBIE_HORSE_DEATH;
            return FFDSounds.HORSE_DEATH;
        }
        if (sound == SoundEvents.ENTITY_HORSE_HURT
                || sound == SoundEvents.ENTITY_SKELETON_HORSE_HURT
                || sound == SoundEvents.ENTITY_ZOMBIE_HORSE_HURT) {
            if (baby) return FFDSounds.BABY_HORSE_HURT;
            if (type == EntitySkeletonHorse.class) return FFDSounds.SKELETON_HORSE_HURT;
            if (type == EntityZombieHorse.class) return FFDSounds.ZOMBIE_HORSE_HURT;
            return FFDSounds.HORSE_HURT;
        }
        if (sound == SoundEvents.ENTITY_HORSE_GALLOP) return FFDSounds.HORSE_GALLOP;
        if (sound == SoundEvents.ENTITY_HORSE_JUMP) return FFDSounds.HORSE_JUMP;
        if (sound == SoundEvents.ENTITY_HORSE_LAND) {
            return baby ? FFDSounds.BABY_HORSE_LAND : FFDSounds.HORSE_LAND;
        }
        if (sound == SoundEvents.ENTITY_HORSE_STEP) return baby ? FFDSounds.BABY_HORSE_STEP : FFDSounds.HORSE_STEP;
        if (sound == SoundEvents.ENTITY_HORSE_STEP_WOOD) return baby ? FFDSounds.BABY_HORSE_STEP : FFDSounds.HORSE_STEP_WOOD;
        if (type == EntitySkeletonHorse.class) {
            if (!horse.isInWater()) return sound;
            if (sound == SoundEvents.ENTITY_GENERIC_SWIM) {
                if (horse.onGround) {
                    if (!horse.isBeingRidden()) return FFDSounds.SKELETON_HORSE_STEP_WATER;
                    int count = horse.getEntityData().getInteger("FFDWaterGallop") + 1;
                    horse.getEntityData().setInteger("FFDWaterGallop", count);
                    if (count <= 5) return FFDSounds.SKELETON_HORSE_STEP_WATER;
                    if (count % 3 == 0) return FFDSounds.SKELETON_HORSE_GALLOP_WATER;
                }
                return FFDSounds.SKELETON_HORSE_SWIM;
            }
        }
        return sound;
    }
}
