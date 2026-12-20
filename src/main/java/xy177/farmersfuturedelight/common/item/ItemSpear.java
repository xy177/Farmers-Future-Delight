package xy177.farmersfuturedelight.common.item;

import com.google.common.collect.Multimap;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.init.Enchantments;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.EnumAction;
import net.minecraft.util.ActionResult;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.oredict.OreDictionary;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.advancement.FFDAdvancements;
import xy177.farmersfuturedelight.common.registry.FFDEnchantments;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public class ItemSpear extends Item {
    private static final int USE_DURATION = 72000;
    private static final int CONTACT_COOLDOWN = 10;
    private static final Map<EntityLivingBase, Contacts> CONTACTS = new WeakHashMap<>();
    private static final Map<EntityPlayerMP, PlayerMovement> PLAYER_MOVEMENT = new WeakHashMap<>();

    private final Tier tier;

    public ItemSpear(Tier tier) {
        this(new ResourceLocation(FarmerFutureDelight.MODID, tier.name + "_spear"), tier);
        setCreativeTab(FFDCreativeTab.INSTANCE);
    }

    public ItemSpear(ResourceLocation id, Tier tier) {
        this.tier = tier;
        setRegistryName(id);
        setUnlocalizedName(id.getResourceDomain() + "." + id.getResourcePath());
        setMaxStackSize(1);
        setMaxDamage(tier.durability);
    }

    @Override
    public int getItemEnchantability() {
        return tier.enchantability;
    }

    @Override
    public boolean getIsRepairable(ItemStack toRepair, ItemStack repair) {
        for (int ore : OreDictionary.getOreIDs(repair)) {
            String name = OreDictionary.getOreName(ore);
            if (tier.repairOre.equals(name) || tier == Tier.STONE && name.equals("cobblestoneBlackstone")) return true;
        }
        return false;
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack, Enchantment enchantment) {
        return acceptsWeaponEnchantment(enchantment) || super.canApplyAtEnchantingTable(stack, enchantment);
    }

    public static boolean acceptsWeaponEnchantment(Enchantment enchantment) {
        return enchantment == Enchantments.SHARPNESS || enchantment == Enchantments.SMITE
                || enchantment == Enchantments.BANE_OF_ARTHROPODS || enchantment == Enchantments.KNOCKBACK
                || enchantment == Enchantments.FIRE_ASPECT || enchantment == Enchantments.LOOTING;
    }

    @Override
    public Multimap<String, AttributeModifier> getItemAttributeModifiers(EntityEquipmentSlot slot) {
        Multimap<String, AttributeModifier> modifiers = super.getItemAttributeModifiers(slot);
        if (slot == EntityEquipmentSlot.MAINHAND) {
            modifiers.put(SharedMonsterAttributes.ATTACK_DAMAGE.getName(),
                    new AttributeModifier(ATTACK_DAMAGE_MODIFIER, "Weapon modifier", tier.damage, 0));
            modifiers.put(SharedMonsterAttributes.ATTACK_SPEED.getName(),
                    new AttributeModifier(ATTACK_SPEED_MODIFIER, "Weapon modifier", 1.0F / tier.stabSeconds - 4.0D, 0));
        }
        return modifiers;
    }

    @Override
    public int getMaxItemUseDuration(ItemStack stack) {
        return USE_DURATION;
    }

    @Override
    public EnumAction getItemUseAction(ItemStack stack) {
        return EnumAction.NONE;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        player.setActiveHand(hand);
        if (!world.isRemote) beginCharge(player);
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    public void beginCharge(EntityLivingBase attacker) {
        if (attacker.world.isRemote) return;
        CONTACTS.put(attacker, new Contacts());
        play(attacker, tier == Tier.WOOD ? FFDSounds.WOODEN_SPEAR_USE : FFDSounds.SPEAR_USE);
    }

    @Override
    public void onUsingTick(ItemStack stack, EntityLivingBase attacker, int remaining) {
        if (attacker.world.isRemote) return;
        int elapsed = USE_DURATION - remaining;
        int dismountEnd = dismountUseTicks();
        int knockbackEnd = knockbackUseTicks();
        int damageEnd = damageUseTicks();
        if (elapsed < warmupTicks() || elapsed > Math.max(dismountEnd, Math.max(knockbackEnd, damageEnd))) return;
        Vec3d look = attacker.getLookVec();
        double speed = motion(attacker).dotProduct(look);
        double multiplier = attacker instanceof EntityPlayer ? 1.0D : 0.2D;
        Contacts contacts = CONTACTS.computeIfAbsent(attacker, key -> new Contacts());
        boolean hit = false;
        for (Entity target : targets(attacker)) {
            Integer last = contacts.last.put(target.getEntityId(), attacker.ticksExisted);
            if (last != null && attacker.ticksExisted - last <= CONTACT_COOLDOWN) {
                contacts.last.put(target.getEntityId(), last);
                continue;
            }
            double relative = Math.max(0.0D, speed - motion(target).dotProduct(look));
            boolean dismount = elapsed <= dismountEnd && speed >= tier.dismountSpeed * multiplier;
            boolean knockback = elapsed <= knockbackEnd && speed >= tier.knockbackSpeed * multiplier;
            boolean damage = elapsed <= damageEnd && speed >= 0.0D && relative >= tier.damageSpeed * multiplier;
            if (!dismount && !knockback && !damage) continue;
            float base = (float) attacker.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getBaseValue();
            boolean contacted = strike(attacker, target, stack, base + MathHelper.floor(relative * tier.chargeDamage),
                    damage, knockback, dismount);
            hit |= contacted;
            if (contacted && target instanceof EntityLiving && contacts.hits.add(target.getEntityId())
                    && contacts.hits.size() == 5 && attacker instanceof EntityPlayerMP) {
                FFDAdvancements.SPEAR_MANY_MOBS.trigger((EntityPlayerMP) attacker);
            }
            if (stack.isEmpty()) break;
        }
        if (hit) playHit(attacker);
    }

    @Override
    public void onPlayerStoppedUsing(ItemStack stack, World world, EntityLivingBase attacker, int remaining) {
        if (!world.isRemote) CONTACTS.remove(attacker);
    }

    public void jab(EntityPlayerMP player, ItemStack stack) {
        if (!player.isEntityAlive() || player.isSpectator() || player.isHandActive()
                || player.getCooledAttackStrength(0.5F) < 1.0F) return;
        float damage = (float) player.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue();
        boolean hit = false;
        for (Entity target : targets(player)) {
            if (MinecraftForge.EVENT_BUS.post(new AttackEntityEvent(player, target))) continue;
            hit |= strike(player, target, stack, damage, true, true, false);
            if (stack.isEmpty()) break;
        }
        if (hit) playHit(player);
        play(player, tier == Tier.WOOD ? FFDSounds.WOODEN_SPEAR_ATTACK : FFDSounds.SPEAR_ATTACK);
        lunge(player, stack);
        player.resetCooldown();
    }

    public int warmupTicks() {
        return tier.warmupTicks;
    }

    public int damageUseTicks() {
        return warmupTicks() + tier.damageTicks;
    }

    public int dismountUseTicks() {
        return warmupTicks() + tier.dismountTicks;
    }

    public int knockbackUseTicks() {
        return warmupTicks() + tier.knockbackTicks;
    }

    public int stabTicks() {
        return (int) (tier.stabSeconds * 20.0F);
    }

    public static int swingDuration(int original, EntityLivingBase entity) {
        Item item = entity.getHeldItemMainhand().getItem();
        return item instanceof ItemSpear && entity.swingingHand != EnumHand.OFF_HAND && !entity.isHandActive()
                ? ((ItemSpear) item).stabTicks() : original;
    }

    public static Iterable<Entity> targets(EntityLivingBase attacker) {
        Vec3d eyes = attacker.getPositionEyes(1.0F);
        boolean player = attacker instanceof EntityPlayer;
        Vec3d look = player ? attacker.getLookVec() : attacker.getLook(1.0F);
        Vec3d movement = player ? motion(attacker).scale(0.05D)
                : new Vec3d(attacker.motionX, attacker.motionY, attacker.motionZ);
        double reachScale = player ? 1.0D : 0.5D;
        double reach = player && ((EntityPlayer) attacker).capabilities.isCreativeMode ? 6.5D : 4.5D;
        Vec3d start = eyes.add(look.scale(2.0D * reachScale));
        Vec3d end = eyes.add(look.scale(reach * reachScale + Math.max(0.0D, movement.dotProduct(look))));
        RayTraceResult blockHit = attacker.world.rayTraceBlocks(eyes, end, false, true, false);
        if (blockHit != null && blockHit.hitVec.squareDistanceTo(eyes) < start.squareDistanceTo(eyes)) return Collections.emptyList();
        Vec3d limit = blockHit == null ? end : blockHit.hitVec;
        AxisAlignedBB candidates = new AxisAlignedBB(start.x, start.y, start.z, limit.x, limit.y, limit.z).grow(1.0625D);
        return attacker.world.getEntitiesInAABBexcluding(attacker, candidates,
                target -> target != null && target.isEntityAlive() && target.canBeCollidedWith()
                        && target.getLowestRidingEntity() != attacker.getLowestRidingEntity()
                        && (!(attacker instanceof EntityPlayer) || !(target instanceof EntityPlayer)
                            || ((EntityPlayer) attacker).canAttackPlayer((EntityPlayer) target))
                        && intersects(attacker.world, target.getEntityBoundingBox(), start, limit));
    }

    public static boolean intersects(World world, AxisAlignedBB bounds, Vec3d start, Vec3d limit) {
        if (bounds.contains(start) || bounds.calculateIntercept(start, limit) != null) return true;
        RayTraceResult margin = bounds.grow(0.125D).calculateIntercept(start, limit);
        if (margin == null) return false;
        Vec3d center = new Vec3d((bounds.minX + bounds.maxX) * 0.5D,
                (bounds.minY + bounds.maxY) * 0.5D, (bounds.minZ + bounds.maxZ) * 0.5D);
        RayTraceResult obstruction = world.rayTraceBlocks(margin.hitVec, center, false, true, false);
        return bounds.calculateIntercept(margin.hitVec, obstruction == null ? center : obstruction.hitVec) != null;
    }

    public boolean strike(EntityLivingBase attacker, Entity target, ItemStack stack, float base,
                           boolean damage, boolean knockback, boolean dismount) {
        float enchantmentDamage = EnchantmentHelper.getModifierForCreature(stack, target instanceof EntityLivingBase
                ? ((EntityLivingBase) target).getCreatureAttribute() : net.minecraft.entity.EnumCreatureAttribute.UNDEFINED);
        float amount = base + enchantmentDamage;
        DamageSource source = new EntityDamageSource("spear", attacker);
        boolean canceled = false;
        if (damage && attacker instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) attacker;
            boolean offhand = player.isHandActive() && player.getActiveHand() == EnumHand.OFF_HAND;
            FFDRLCombatCompat.SpearDamage modified = FFDRLCombatCompat.modifySpearDamage(player, target, stack,
                    base, enchantmentDamage, source, offhand);
            amount = modified.damage;
            source = modified.source;
            canceled = modified.canceled;
        }
        boolean hurt = damage && !canceled && target.attackEntityFrom(source, amount);
        if (knockback && target instanceof EntityLivingBase) {
            float radians = attacker.rotationYaw * ((float) Math.PI / 180.0F);
            float strength = 0.4F + EnchantmentHelper.getKnockbackModifier(attacker) * 0.5F;
            ((EntityLivingBase) target).knockBack(attacker, strength, MathHelper.sin(radians), -MathHelper.cos(radians));
        }
        boolean unseated = dismount && target.isRiding();
        if (unseated) target.dismountRidingEntity();
        if (target instanceof EntityLivingBase) {
            if (hurt) onSpearHit(stack, (EntityLivingBase) target, attacker);
            stack.damageItem(1, attacker);
        }
        if (hurt && target instanceof EntityLivingBase) {
            int fireAspect = EnchantmentHelper.getEnchantmentLevel(Enchantments.FIRE_ASPECT, stack);
            if (fireAspect > 0) target.setFire(fireAspect * 4);
            EnchantmentHelper.applyThornEnchantments((EntityLivingBase) target, attacker);
            EnchantmentHelper.applyArthropodEnchantments(attacker, target);
        }
        return hurt || knockback || unseated;
    }

    protected void onSpearHit(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker) {
    }

    public static Vec3d motion(Entity entity) {
        Entity source = !(entity instanceof EntityPlayer) && entity.isRiding() ? entity.getLowestRidingEntity() : entity;
        if (source instanceof EntityPlayerMP) {
            Entity vehicle = source.getRidingEntity();
            if (vehicle == null || vehicle.getControllingPassenger() == source) {
                return playerMovement((EntityPlayerMP) source, vehicle == null ? source : source.getLowestRidingEntity())
                        .scale(20.0D);
            }
            source = vehicle;
        }
        Entity controller = source.getControllingPassenger();
        if (controller instanceof EntityPlayerMP && source.isEntityAlive()) {
            return playerMovement((EntityPlayerMP) controller, source.getLowestRidingEntity()).scale(20.0D);
        }
        return displacement(source).scale(20.0D);
    }

    public static void recordPlayerMovement(EntityPlayerMP player, Entity moved, double x, double y, double z) {
        PLAYER_MOVEMENT.put(player, new PlayerMovement(player.getServer().getTickCounter(), moved.getEntityId(),
                new Vec3d(moved.posX - x, moved.posY - y, moved.posZ - z)));
    }

    public static void clearPlayerMovement(EntityPlayerMP player) {
        PLAYER_MOVEMENT.remove(player);
    }

    public static Vec3d playerMovement(EntityPlayerMP player, Entity moved) {
        PlayerMovement movement = PLAYER_MOVEMENT.get(player);
        if (movement != null && movement.tick == player.getServer().getTickCounter()
                && movement.entityId == moved.getEntityId()) return movement.delta;
        return moved == player ? Vec3d.ZERO : displacement(moved);
    }

    public static Vec3d displacement(Entity source) {
        if (source.ticksExisted == 0) return Vec3d.ZERO;
        return new Vec3d(source.posX - source.prevPosX, source.posY - source.prevPosY,
                source.posZ - source.prevPosZ);
    }

    public static void lunge(EntityPlayerMP player, ItemStack stack) {
        int level = EnchantmentHelper.getEnchantmentLevel(FFDEnchantments.LUNGE, stack);
        if (level == 0 || player.isRiding() || player.isElytraFlying() || player.isInWater()
                || !player.capabilities.isCreativeMode && player.getFoodStats().getFoodLevel() < 7) return;
        stack.damageItem(1, player);
        player.addExhaustion(4.0F * level);
        Vec3d look = player.getLookVec().scale(0.458F * level);
        player.addVelocity(look.x, 0.0D, look.z);
        player.velocityChanged = true;
        play(player, FFDSounds.SPEAR_LUNGE[player.getRNG().nextInt(FFDSounds.SPEAR_LUNGE.length)]);
    }

    public void playHit(EntityLivingBase attacker) {
        play(attacker, tier == Tier.WOOD ? FFDSounds.WOODEN_SPEAR_HIT : FFDSounds.SPEAR_HIT);
    }

    public static void play(EntityLivingBase attacker, SoundEvent sound) {
        if (!attacker.isSilent()) attacker.world.playSound(null, attacker.posX, attacker.posY, attacker.posZ, sound,
                attacker.getSoundCategory(), 1.0F, 1.0F);
    }

    private static final class Contacts {
        final Map<Integer, Integer> last = new HashMap<>();
        final Set<Integer> hits = new HashSet<>();
    }

    private static final class PlayerMovement {
        final int tick;
        final int entityId;
        final Vec3d delta;

        PlayerMovement(int tick, int entityId, Vec3d delta) {
            this.tick = tick;
            this.entityId = entityId;
            this.delta = delta;
        }
    }

    public enum Tier {
        WOOD("wooden", "plankWood", 59, 15, 0, 0.65F, 0.7F, 0.75F, 5, 14, 10, 15),
        STONE("stone", "cobblestone", 131, 5, 1, 0.75F, 0.82F, 0.7F, 4.5F, 13, 9, 13.75F),
        COPPER("copper", "ingotCopper", 190, 13, 1, 0.85F, 0.82F, 0.65F, 4, 12, 8.25F, 12.5F),
        IRON("iron", "ingotIron", 250, 14, 2, 0.95F, 0.95F, 0.6F, 2.5F, 11, 6.75F, 11.25F),
        GOLD("golden", "ingotGold", 32, 22, 0, 0.95F, 0.7F, 0.7F, 3.5F, 13, 8.5F, 13.75F),
        DIAMOND("diamond", "gemDiamond", 1561, 10, 3, 1.05F, 1.075F, 0.5F, 3, 10, 6.5F, 10),
        NETHERITE("netherite", "ingotNetherite", 2031, 15, 4, 1.15F, 1.2F, 0.4F, 2.5F, 9, 5.5F, 8.75F);

        final String name;
        final String repairOre;
        final int durability;
        final int enchantability;
        final int damage;
        final float stabSeconds;
        final float chargeDamage;
        final int warmupTicks;
        final int dismountTicks;
        final float dismountSpeed;
        final int knockbackTicks;
        final int damageTicks;
        final float knockbackSpeed = 5.1F;
        final float damageSpeed = 4.6F;

        Tier(String name, String repairOre, int durability, int enchantability, int damage,
             float stabSeconds, float chargeDamage, float warmup, float dismount, float dismountSpeed,
             float knockback, float damageTime) {
            this.name = name;
            this.repairOre = repairOre;
            this.durability = durability;
            this.enchantability = enchantability;
            this.damage = damage;
            this.stabSeconds = stabSeconds;
            this.chargeDamage = chargeDamage;
            warmupTicks = (int) (warmup * 20.0F);
            dismountTicks = (int) (dismount * 20.0F);
            this.dismountSpeed = dismountSpeed;
            knockbackTicks = (int) (knockback * 20.0F);
            damageTicks = (int) (damageTime * 20.0F);
        }
    }
}
