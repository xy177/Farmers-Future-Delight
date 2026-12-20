package xy177.farmersfuturedelight.common.item;

import com.google.common.collect.Multimap;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Enchantments;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.CombatRules;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EntitySelectors;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.advancement.FFDAdvancements;
import xy177.farmersfuturedelight.common.entity.WindBurst;
import xy177.farmersfuturedelight.common.registry.FFDEnchantments;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public class ItemMace extends Item {
    public static final int SMASH_EVENT = 2013;
    private static final double SMASH_RADIUS = 3.5D;

    public ItemMace() {
        this(new ResourceLocation(FarmerFutureDelight.MODID, "mace"));
        setCreativeTab(FFDCreativeTab.INSTANCE);
    }

    public ItemMace(ResourceLocation id) {
        setRegistryName(id);
        setUnlocalizedName(id.getResourceDomain() + "." + id.getResourcePath());
        setMaxStackSize(1);
        setMaxDamage(500);
    }

    @Override
    public EnumRarity getRarity(ItemStack stack) {
        return EnumRarity.EPIC;
    }

    @Override
    public int getItemEnchantability() {
        return 15;
    }

    @Override
    public boolean isFull3D() {
        return true;
    }

    @Override
    public boolean getIsRepairable(ItemStack toRepair, ItemStack repair) {
        return repair.getItem() == FFDItems.BREEZE_ROD;
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack, Enchantment enchantment) {
        return supportsWeaponEnchantment(enchantment) || super.canApplyAtEnchantingTable(stack, enchantment);
    }

    public static boolean canApplyEnchantment(boolean original, Enchantment enchantment, ItemStack stack) {
        return original || stack.getItem() instanceof ItemMace && supportsWeaponEnchantment(enchantment)
                || stack.getItem() instanceof ItemSpear && ItemSpear.acceptsWeaponEnchantment(enchantment);
    }

    public static boolean supportsWeaponEnchantment(Enchantment enchantment) {
        return enchantment == Enchantments.SMITE || enchantment == Enchantments.BANE_OF_ARTHROPODS
                || enchantment == Enchantments.FIRE_ASPECT;
    }

    @Override
    public Multimap<String, AttributeModifier> getItemAttributeModifiers(EntityEquipmentSlot slot) {
        Multimap<String, AttributeModifier> modifiers = super.getItemAttributeModifiers(slot);
        if (slot == EntityEquipmentSlot.MAINHAND) {
            modifiers.put(SharedMonsterAttributes.ATTACK_DAMAGE.getName(),
                    new AttributeModifier(ATTACK_DAMAGE_MODIFIER, "Weapon modifier", 5.0D, 0));
            modifiers.put(SharedMonsterAttributes.ATTACK_SPEED.getName(),
                    new AttributeModifier(ATTACK_SPEED_MODIFIER, "Weapon modifier", -3.4F, 0));
        }
        return modifiers;
    }

    @Override
    public boolean onBlockDestroyed(ItemStack stack, World world, IBlockState state,
                                    BlockPos pos, EntityLivingBase entity) {
        if (state.getBlockHardness(world, pos) != 0.0F) stack.damageItem(2, entity);
        return true;
    }

    @Override
    public boolean hitEntity(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker) {
        if (!attacker.world.isRemote && canSmash(attacker)) {
            float fallDistance = attacker.fallDistance;
            if (attacker instanceof EntityPlayer) {
                WindBurst.protectSmashLanding((EntityPlayer) attacker);
            }
            attacker.motionY = 0.01F;
            WindBurst.syncVelocity(attacker);
            playSmash(target, attacker);
            applySmashKnockback(target, attacker);
            int level = EnchantmentHelper.getEnchantmentLevel(FFDEnchantments.WIND_BURST, stack);
            if (level > 0) WindBurst.smashBurst(attacker, level);
            attacker.fallDistance = 0.0F;
            onSmashHit(stack, target, attacker, fallDistance);
        }
        stack.damageItem(1, attacker);
        return true;
    }

    protected void onSmashHit(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker, float fallDistance) {
    }

    public static void playSmash(EntityLivingBase target, EntityLivingBase attacker) {
        if (attacker.isSilent()) return;
        SoundEvent sound = !target.onGround ? FFDSounds.MACE_SMASH_AIR
                : attacker.fallDistance > 5.0F ? FFDSounds.MACE_SMASH_GROUND_HEAVY : FFDSounds.MACE_SMASH_GROUND;
        attacker.world.playSound(null, attacker.posX, attacker.posY, attacker.posZ, sound,
                attacker.getSoundCategory(), 1.0F, 1.0F);
    }

    public static void applySmashKnockback(EntityLivingBase target, EntityLivingBase attacker) {
        World world = attacker.world;
        world.playEvent(SMASH_EVENT, new BlockPos(target.posX, target.posY - 1.0E-5F, target.posZ), 750);
        double power = attacker.fallDistance > 5.0F ? 2.0D : 1.0D;
        for (EntityLivingBase other : world.getEntitiesWithinAABB(EntityLivingBase.class,
                target.getEntityBoundingBox().grow(SMASH_RADIUS), EntitySelectors.NOT_SPECTATING)) {
            if (other == attacker || other == target || attacker.isOnSameTeam(other)
                    || other instanceof EntityTameable && ((EntityTameable) other).isTamed()
                    && ((EntityTameable) other).isOwner(attacker)
                    || other instanceof EntityArmorStand && ((EntityArmorStand) other).hasMarker()
                    || other instanceof EntityPlayer && ((EntityPlayer) other).capabilities.isCreativeMode
                    && ((EntityPlayer) other).capabilities.isFlying) continue;
            Vec3d offset = other.getPositionVector().subtract(target.getPositionVector());
            double resistance = other.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).getAttributeValue();
            double strength = (SMASH_RADIUS - offset.lengthVector()) * 0.7F * power * (1.0D - resistance);
            if (strength <= 0.0D) continue;
            Vec3d impulse = offset.normalize().scale(strength);
            other.addVelocity(impulse.x, 0.7F, impulse.z);
            WindBurst.syncVelocity(other);
        }
    }

    protected static boolean canSmash(EntityLivingBase attacker) {
        return attacker.fallDistance > 1.5F && !attacker.isElytraFlying();
    }

    public static float addSmashDamage(float base, EntityPlayer attacker) {
        ItemStack stack = attacker.getHeldItemMainhand();
        if (!(stack.getItem() instanceof ItemMace) || !canSmash(attacker)) return base;
        float fall = attacker.fallDistance;
        float smash = fall <= 3.0F ? 4.0F * fall : fall <= 8.0F ? 12.0F + 2.0F * (fall - 3.0F) : 22.0F + fall - 8.0F;
        return base + smash + fall * 0.5F * EnchantmentHelper.getEnchantmentLevel(FFDEnchantments.DENSITY, stack);
    }

    public static DamageSource attackSource(EntityPlayer attacker) {
        return applyMaceDamageSource(DamageSource.causePlayerDamage(attacker), attacker, false);
    }

    public static DamageSource applyMaceDamageSource(DamageSource original, EntityPlayer attacker, boolean offhand) {
        if (offhand) return original;
        ItemStack stack = attacker.getHeldItemMainhand();
        if (!(stack.getItem() instanceof ItemMace)) return original;
        boolean smash = canSmash(attacker);
        int breach = EnchantmentHelper.getEnchantmentLevel(FFDEnchantments.BREACH, stack);
        if (!smash && breach == 0) return original;
        return new MaceDamageSource(attacker, smash, breach);
    }

    public static DamageSource attackSourceFromRLCombat(EntityPlayer attacker, boolean offhand) {
        return offhand ? DamageSource.causePlayerDamage(attacker) : attackSource(attacker);
    }

    public static boolean attackTarget(Entity target, DamageSource source, float damage) {
        return onAttackResult(target.attackEntityFrom(source, damage), target, source, damage);
    }

    public static boolean onAttackResult(boolean accepted, Entity target, DamageSource source, float damage) {
        if (accepted && damage >= 100.0F && target instanceof EntityLivingBase
                && source instanceof MaceDamageSource && "mace_smash".equals(source.getDamageType())
                && source.getTrueSource() instanceof EntityPlayerMP) {
            FFDAdvancements.OVEROVERKILL.trigger((EntityPlayerMP) source.getTrueSource());
        }
        return accepted;
    }

    public static boolean attackTargetFromRLCombat(Entity target, DamageSource source, float damage,
                                                   EntityPlayer attacker, boolean offhand) {
        return attackTarget(target, source, addSmashDamageForHand(damage, attacker, offhand));
    }

    public static float addSmashDamageForHand(float damage, EntityPlayer attacker, boolean offhand) {
        return offhand ? damage : addSmashDamage(damage, attacker);
    }

    public static float damageAfterArmor(float damage, float armor, float toughness, DamageSource source) {
        if (!(source instanceof MaceDamageSource) || ((MaceDamageSource) source).breach == 0) {
            return CombatRules.getDamageAfterAbsorb(damage, armor, toughness);
        }
        float effective = MathHelper.clamp(armor - damage / (2.0F + toughness / 4.0F), armor * 0.2F, 20.0F) / 25.0F;
        effective = MathHelper.clamp(effective - 0.15F * ((MaceDamageSource) source).breach, 0.0F, 1.0F);
        return damage * (1.0F - effective);
    }

    public static float applyBreachAfterArmor(float damageAfterArmor, float damage, DamageSource source) {
        if (!(source instanceof MaceDamageSource)) return damageAfterArmor;
        int breach = ((MaceDamageSource) source).breach;
        if (breach <= 0 || damage <= 0.0F || damage <= damageAfterArmor) return damageAfterArmor;
        return Math.min(damage, damageAfterArmor + damage * (0.15F * breach));
    }

    private static final class MaceDamageSource extends EntityDamageSource {
        private final int breach;

        private MaceDamageSource(EntityPlayer attacker, boolean smash, int breach) {
            super(smash ? "mace_smash" : "player", attacker);
            this.breach = breach;
        }
    }
}
