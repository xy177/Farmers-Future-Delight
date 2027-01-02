package xy177.farmersfuturedelight.common;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntitySnowman;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityMagmaCube;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.entity.monster.EntityStray;
import net.minecraft.entity.monster.EntityPolarBear;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.living.PotionEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.PowderSnowBehaviors;
import xy177.farmersfuturedelight.common.block.BlockPowderSnow;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDPotions;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.entity.EntityDrowned;
import xy177.farmersfuturedelight.common.entity.EntityFrostbite;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDPowderSnowEvents {
    public static final String FROZEN_TICKS_TAG = FarmerFutureDelight.MODID + ".frozenTicks";

    private static final String SKELETON_SNOW_TICKS_TAG =
            FarmerFutureDelight.MODID + ".skeletonPowderSnowTicks";
    private static final String SKELETON_CONVERSION_TAG =
            FarmerFutureDelight.MODID + ".strayConversionTicks";
    private static final String TRANSFORMATION_TICKS_TAG =
            FarmerFutureDelight.MODID + ".powderSnowTransformationTicks";
    private static final String TRANSFORMATION_COUNTDOWN_TAG =
            FarmerFutureDelight.MODID + ".powderSnowTransformationCountdown";
    private static final UUID FROST_SLOW_UUID =
            UUID.fromString("f32d8a13-c64b-49a3-9b66-07fc71f6b96a");
    private static final DamageSource FREEZE = new DamageSource("freeze").setDamageBypassesArmor();
    private static final int TICKS_TO_FREEZE = 140;
    private static final int STRAY_CONVERSION_TIME = 300;
    private static volatile Map<ResourceLocation, ResourceLocation> TRANSFORMATIONS =
            Collections.emptyMap();
    private static volatile Set<ResourceLocation> IMMUNITIES = Collections.emptySet();
    private static volatile Map<ResourceLocation, Float> ADDITIONAL_DAMAGE =
            Collections.emptyMap();
    private static volatile Set<ResourceLocation> WALKABLE_BOOTS = Collections.emptySet();
    private static volatile Set<ResourceLocation> WALKABLE_MOBS = Collections.emptySet();
    private static volatile Set<ResourceLocation> FREEZING_ARMOR = Collections.emptySet();

    private FFDPowderSnowEvents() {
    }

    public static void reloadConfig() {
        Map<ResourceLocation, ResourceLocation> transformations = new HashMap<>();
        if (FFDConfig.powderSnowMobTransformations != null) {
            for (String entry : FFDConfig.powderSnowMobTransformations) {
                String[] parts = entry == null ? new String[0] : entry.split(";", -1);
                if (parts.length < 2) {
                    continue;
                }
                ResourceLocation source = parseId(parts[0]);
                ResourceLocation target = parseId(parts[1]);
                if (source != null && target != null && !source.equals(target)) {
                    transformations.put(source, target);
                }
            }
        }

        Set<ResourceLocation> immunities = new HashSet<>();
        if (FFDConfig.powderSnowMobImmunities != null) {
            for (String entry : FFDConfig.powderSnowMobImmunities) {
                ResourceLocation id = parseId(entry);
                if (id != null) {
                    immunities.add(id);
                }
            }
        }

        Map<ResourceLocation, Float> additionalDamage = new HashMap<>();
        if (FFDConfig.powderSnowAdditionalDamage != null) {
            for (String entry : FFDConfig.powderSnowAdditionalDamage) {
                String[] parts = entry == null ? new String[0] : entry.split(";", -1);
                if (parts.length == 0) {
                    continue;
                }
                ResourceLocation id = parseId(parts[0]);
                if (id == null) {
                    continue;
                }
                float damage = 5.0F;
                if (parts.length > 1) {
                    try {
                        damage = Float.parseFloat(parts[1].trim());
                    } catch (NumberFormatException ignored) {
                    }
                }
                if (damage > 0.0F) {
                    additionalDamage.put(id, damage);
                }
            }
        }

        Set<ResourceLocation> walkableBoots = new HashSet<>();
        if (FFDConfig.powderSnowWalkableBoots != null) {
            for (String entry : FFDConfig.powderSnowWalkableBoots) {
                ResourceLocation id = parseId(entry);
                if (id != null) {
                    walkableBoots.add(id);
                }
            }
        }

        Set<ResourceLocation> walkableMobs = new HashSet<>();
        if (FFDConfig.powderSnowWalkableMobs != null) {
            for (String entry : FFDConfig.powderSnowWalkableMobs) {
                ResourceLocation id = parseId(entry);
                if (id != null) {
                    walkableMobs.add(id);
                }
            }
        }

        Set<ResourceLocation> freezingArmor = new HashSet<>();
        if (FFDConfig.powderSnowFreezingArmor != null) {
            for (String entry : FFDConfig.powderSnowFreezingArmor) {
                ResourceLocation id = parseId(entry);
                if (id != null) {
                    freezingArmor.add(id);
                }
            }
        }

        TRANSFORMATIONS = Collections.unmodifiableMap(transformations);
        IMMUNITIES = Collections.unmodifiableSet(immunities);
        ADDITIONAL_DAMAGE = Collections.unmodifiableMap(additionalDamage);
        WALKABLE_BOOTS = Collections.unmodifiableSet(walkableBoots);
        WALKABLE_MOBS = Collections.unmodifiableSet(walkableMobs);
        FREEZING_ARMOR = Collections.unmodifiableSet(freezingArmor);
    }

    public static ResourceLocation parseId(String value) {
        if (value == null) {
            return null;
        }
        String id = value.trim();
        if (id.isEmpty()) {
            return null;
        }
        if (id.indexOf(':') < 0) {
            id = "minecraft:" + id;
        }
        try {
            return new ResourceLocation(id);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public static boolean isWalkableBoots(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.getItem().getRegistryName() == null) {
            return false;
        }
        return WALKABLE_BOOTS.contains(stack.getItem().getRegistryName());
    }

    public static boolean isWalkableMob(Entity entity) {
        ResourceLocation id = EntityList.getKey(entity);
        return entity instanceof EntityFrostbite
                || id != null && (WALKABLE_MOBS.contains(id) || PowderSnowBehaviors.isWalkable(id))
                || PowderSnowBehaviors.matchesWalkableCondition(entity);
    }

    @SubscribeEvent
    public static void onLivingUpdate(LivingUpdateEvent event) {
        EntityLivingBase entity = event.getEntityLiving();
        boolean powderSnowEnabled = FFDItems.isPowderSnowEnabled();
        boolean freezing = entity.isPotionActive(FFDPotions.FREEZING);
        NBTTagCompound data = entity.getEntityData();
        int previousTicks = data.getInteger(FROZEN_TICKS_TAG);
        int frozenTicks = previousTicks;
        if (!powderSnowEnabled && !freezing && frozenTicks == 0) {
            return;
        }
        BlockPos powderSnowPos = powderSnowEnabled ? findPowderSnow(entity) : null;
        boolean inside = powderSnowPos != null;
        if (inside && entity.world.isRemote
                    && (entity.prevPosX != entity.posX || entity.prevPosZ != entity.posZ)
                    && entity.world.rand.nextBoolean()) {
            BlockPos entityPos = new BlockPos(entity);
            if (entity.world.getBlockState(entityPos).getBlock() == FFDBlocks.POWDER_SNOW) {
                entity.world.spawnParticle(EnumParticleTypes.SNOW_SHOVEL,
                        entity.posX, entityPos.getY() + 1.0D, entity.posZ,
                        (entity.world.rand.nextFloat() * 2.0F - 1.0F) / 12.0F,
                        0.05D,
                        (entity.world.rand.nextFloat() * 2.0F - 1.0F) / 12.0F);
            }
        }
        boolean canFreeze = (inside || freezing || frozenTicks > 0) && canFreeze(entity);
        if ((inside || freezing) && canFreeze) {
            int addedTicks = inside && freezing ? 2 : 1;
            frozenTicks = Math.min(TICKS_TO_FREEZE, frozenTicks + addedTicks);
        } else {
            frozenTicks = Math.max(0, frozenTicks - 2);
        }
        if (frozenTicks != previousTicks || !data.hasKey(FROZEN_TICKS_TAG, 3)) {
            data.setInteger(FROZEN_TICKS_TAG, frozenTicks);
        }

        if (!entity.world.isRemote) {
            if (inside && entity.isBurning()) {
                if (entity instanceof EntityPlayer
                        || entity.world.getGameRules().getBoolean("mobGriefing")) {
                    BlockPowderSnow.destroyPowderSnow(entity.world, powderSnowPos);
                }
                entity.extinguish();
            }
            updateFrostSlowdown(entity, frozenTicks);
            if (canFreeze && frozenTicks >= TICKS_TO_FREEZE && entity.ticksExisted % 40 == 0) {
                ResourceLocation entityId = EntityList.getKey(entity);
                Float extraDamage = ADDITIONAL_DAMAGE.get(entityId);
                float damage = freezing ? 1.5F : 1.0F;
                if (extraDamage != null) damage *= extraDamage;
                applyFreezeDamage(entity, damage);
            }
            if (powderSnowEnabled) updateTransformation(entity, inside);
        }
    }

    @SubscribeEvent
    public static void onFreezingApplicable(PotionEvent.PotionApplicableEvent event) {
        if (event.getPotionEffect().getPotion() == FFDPotions.FREEZING) {
            EntityLivingBase entity = event.getEntityLiving();
            if (entity.isEntityUndead() || entity instanceof EntitySnowman || entity instanceof EntityPolarBear) {
                event.setResult(Event.Result.DENY);
            }
        }
    }

    @SubscribeEvent
    public static void onFreezingAdded(PotionEvent.PotionAddedEvent event) {
        EntityLivingBase entity = event.getEntityLiving();
        if (!entity.world.isRemote && event.getOldPotionEffect() == null
                && event.getPotionEffect().getPotion() == FFDPotions.FREEZING) {
            entity.playSound(FFDSounds.FREEZING_APPLY, 1.0F, 1.0F);
        }
    }

    public static float getFrozenPercent(EntityLivingBase entity) {
        return MathHelper.clamp(entity.getEntityData().getInteger(FROZEN_TICKS_TAG)
                / (float) TICKS_TO_FREEZE, 0.0F, 1.0F);
    }

    public static boolean isInsidePowderSnow(EntityLivingBase entity) {
        return findPowderSnow(entity) != null;
    }

    public static void applyFreezeDamage(EntityLivingBase entity, float damage) {
        if (!(entity instanceof EntityPlayer) || entity.isSilent()) {
            entity.attackEntityFrom(FREEZE, damage);
            return;
        }
        entity.setSilent(true);
        boolean damaged;
        try {
            damaged = entity.attackEntityFrom(FREEZE, damage);
        } finally {
            entity.setSilent(false);
        }
        if (damaged) {
            entity.world.playSound(null, entity.posX, entity.posY, entity.posZ,
                    FFDSounds.PLAYER_HURT_FREEZE, SoundCategory.PLAYERS, 1.0F,
                    (entity.getRNG().nextFloat() - entity.getRNG().nextFloat()) * 0.2F + 1.0F);
        }
    }

    @Nullable
    public static BlockPos findPowderSnow(EntityLivingBase entity) {
        AxisAlignedBB box = entity.getEntityBoundingBox();
        int minX = MathHelper.floor(box.minX + 1.0E-4D);
        int maxX = MathHelper.floor(box.maxX - 1.0E-4D);
        int minY = MathHelper.floor(box.minY + 1.0E-4D);
        int maxY = MathHelper.floor(box.maxY - 1.0E-4D);
        int minZ = MathHelper.floor(box.minZ + 1.0E-4D);
        int maxZ = MathHelper.floor(box.maxZ - 1.0E-4D);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    cursor.setPos(x, y, z);
                    if (entity.world.getBlockState(cursor).getBlock() == FFDBlocks.POWDER_SNOW) {
                        return new BlockPos(x, y, z);
                    }
                }
            }
        }
        return null;
    }

    public static boolean canFreeze(EntityLivingBase entity) {
        if (entity instanceof EntityFrostbite) return false;
        if (entity instanceof EntityPlayer && ((EntityPlayer) entity).isSpectator()) {
            return false;
        }
        ResourceLocation entityId = EntityList.getKey(entity);
        if (entityId != null && (IMMUNITIES.contains(entityId) || PowderSnowBehaviors.isFreezeImmune(entityId))
                || PowderSnowBehaviors.matchesFreezeImmuneCondition(entity)) {
            return false;
        }
        for (EntityEquipmentSlot slot : new EntityEquipmentSlot[] {
                EntityEquipmentSlot.FEET, EntityEquipmentSlot.LEGS,
                EntityEquipmentSlot.CHEST, EntityEquipmentSlot.HEAD}) {
            ItemStack armor = entity.getItemStackFromSlot(slot);
            if (armor.getItem() == Items.LEATHER_BOOTS
                    || armor.getItem() == Items.LEATHER_LEGGINGS
                    || armor.getItem() == Items.LEATHER_CHESTPLATE
                    || armor.getItem() == Items.LEATHER_HELMET
                    || armor.getItem().getRegistryName() != null
                    && FREEZING_ARMOR.contains(armor.getItem().getRegistryName())) {
                return false;
            }
        }
        return true;
    }

    public static void updateFrostSlowdown(EntityLivingBase entity, int frozenTicks) {
        IAttributeInstance speed = entity.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        AttributeModifier old = speed.getModifier(FROST_SLOW_UUID);
        double amount = -0.05D * Math.min(1.0D, frozenTicks / (double) TICKS_TO_FREEZE);
        if (old != null && frozenTicks > 0 && old.getOperation() == 0 && old.getAmount() == amount) return;
        if (old != null) {
            speed.removeModifier(old);
        }
        if (frozenTicks > 0) {
            speed.applyModifier(new AttributeModifier(FROST_SLOW_UUID,
                    "Powder snow frost slowdown", amount, 0).setSaved(false));
        }
    }

    public static void updateTransformation(EntityLivingBase entity, boolean inside) {
        if (entity instanceof net.minecraft.entity.EntityLiving
                && ((net.minecraft.entity.EntityLiving) entity).isAIDisabled()) return;
        String ticksTag = entity instanceof EntitySkeleton
                ? SKELETON_SNOW_TICKS_TAG : TRANSFORMATION_TICKS_TAG;
        String countdownTag = entity instanceof EntitySkeleton
                ? SKELETON_CONVERSION_TAG : TRANSFORMATION_COUNTDOWN_TAG;
        NBTTagCompound data = entity.getEntityData();
        ResourceLocation sourceId = inside ? EntityList.getKey(entity) : null;
        ResourceLocation targetId = sourceId == null ? null : TRANSFORMATIONS.get(sourceId);
        if (targetId == null || !canFreeze(entity)) {
            if (data.getInteger(ticksTag) != -1) data.setInteger(ticksTag, -1);
            if (data.getInteger(countdownTag) != -1) data.setInteger(countdownTag, -1);
            return;
        }
        int conversion = data.hasKey(countdownTag) ? data.getInteger(countdownTag) : -1;
        if (conversion >= 0) {
            conversion--;
            data.setInteger(countdownTag, conversion);
            if (conversion < 0) {
                convertEntity(entity, targetId);
            }
            return;
        }
        int snowTicks = data.getInteger(ticksTag) + 1;
        data.setInteger(ticksTag, snowTicks);
        if (snowTicks >= TICKS_TO_FREEZE) {
            data.setInteger(countdownTag, STRAY_CONVERSION_TIME);
        }
    }

    public static void convertEntity(EntityLivingBase entity, ResourceLocation targetId) {
        if (targetId.equals(new ResourceLocation(FarmerFutureDelight.MODID, "frostbite"))) {
            if (EntityDrowned.convertFrom(entity, targetId) && !entity.isSilent()) {
                entity.world.playSound(null, entity.getPosition(), FFDSounds.ZOMBIE_CONVERTED_TO_FROSTBITE,
                        SoundCategory.HOSTILE, 2.0F, 1.0F);
            }
            return;
        }
        if (entity instanceof net.minecraft.entity.monster.EntityZombie
                && targetId.equals(new ResourceLocation("minecraft", "zombie"))) {
            if (EntityDrowned.convertFrom(entity, targetId) && !entity.isSilent()) {
                SoundEvent sound = entity instanceof EntityDrowned
                        ? FFDSounds.DROWNED_CONVERTED_TO_ZOMBIE
                        : entity instanceof EntityHusk ? FFDSounds.HUSK_CONVERTED_TO_ZOMBIE
                        : FFDSounds.FROSTBITE_CONVERTED;
                entity.world.playSound(null, entity.getPosition(), sound,
                        SoundCategory.HOSTILE, 2.0F, 1.0F);
            }
            return;
        }
        if (entity instanceof EntitySkeleton && "minecraft:stray".equals(targetId.toString())) {
            convertToStray((EntitySkeleton) entity);
            return;
        }
        NBTTagCompound entityData = entity.writeToNBT(new NBTTagCompound());
        entityData.setString("id", targetId.toString());
        Entity converted = EntityList.createEntityFromNBT(entityData, entity.world);
        if (!(converted instanceof EntityLivingBase)) {
            return;
        }
        converted.copyLocationAndAnglesFrom(entity);
        converted.motionX = entity.motionX;
        converted.motionY = entity.motionY;
        converted.motionZ = entity.motionZ;
        if (entity.world.spawnEntity(converted)) {
            entity.setDead();
        }
    }

    public static void convertToStray(EntitySkeleton skeleton) {
        World world = skeleton.world;
        EntityStray stray = new EntityStray(world);
        stray.copyLocationAndAnglesFrom(skeleton);
        stray.setHealth(Math.min(skeleton.getHealth(), stray.getMaxHealth()));
        stray.setNoAI(skeleton.isAIDisabled());
        stray.setCanPickUpLoot(skeleton.canPickUpLoot());
        if (skeleton.hasCustomName()) {
            stray.setCustomNameTag(skeleton.getCustomNameTag());
            stray.setAlwaysRenderNameTag(skeleton.getAlwaysRenderNameTag());
        }
        if (skeleton.isNoDespawnRequired()) {
            stray.enablePersistence();
        }
        for (int slotIndex = 0; slotIndex < FFDEnumValues.SLOT_COUNT; slotIndex++) {
            EntityEquipmentSlot slot = FFDEnumValues.equipmentSlot(slotIndex);
            stray.setItemStackToSlot(slot, skeleton.getItemStackFromSlot(slot).copy());
        }
        for (PotionEffect effect : skeleton.getActivePotionEffects()) {
            stray.addPotionEffect(new PotionEffect(effect));
        }
        skeleton.setDead();
        world.spawnEntity(stray);
        world.playSound(null, new BlockPos(stray), FFDSounds.SKELETON_CONVERTED_TO_STRAY,
                SoundCategory.HOSTILE, 2.0F, 1.0F);
    }
}
