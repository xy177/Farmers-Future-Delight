package xy177.farmersfuturedelight.common.entity;

import xy177.farmersfuturedelight.common.FFDConfig;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IRangedAttackMob;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIZombieAttack;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.FFDEntityLootTables;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDPotions;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class EntityFrostbite extends EntityZombie implements IRangedAttackMob {
    private boolean ranged;

    public EntityFrostbite(World world) {
        super(world);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(1, new RangedGoal());
        tasks.addTask(2, new MeleeGoal());
        tasks.addTask(3, new EntityAIWander(this, 1.0D));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, true, EntityPigZombie.class));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, true));
        targetTasks.addTask(3, new EntityAINearestAttackableTarget<>(this, EntityVillager.class, false));
        targetTasks.addTask(3, new EntityAINearestAttackableTarget<>(this, EntityIronGolem.class, true));
        targetTasks.addTask(5, new EntityAINearestAttackableTarget<>(this, EntityTurtle.class,
                10, true, false, turtle -> turtle != null && turtle.isChild() && !turtle.isInWater()));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(24.0D);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.21F);
    }

    @Override
    protected void setEquipmentBasedOnDifficulty(DifficultyInstance difficulty) {
        if (rand.nextFloat() > 0.75F && FFDConfig.isContentEnabled("ice_ball")) {
            setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(FFDItems.ICE_BALL));
        }
    }

    @Override
    protected void updateEquipmentIfNeeded(EntityItem entityItem) {
        ItemStack incoming = entityItem.getItem();
        if (getSlotForItemStack(incoming) == EntityEquipmentSlot.MAINHAND) {
            ItemStack held = getHeldItemMainhand();
            if (incoming.getItem() == FFDItems.ICE_BALL && !held.isEmpty()
                    && held.getItem() != FFDItems.ICE_BALL) {
                if (!canEquipItem(incoming)) return;
                if (rand.nextFloat() - 0.1F < inventoryHandsDropChances[EntityEquipmentSlot.MAINHAND.getIndex()]) {
                    entityDropItem(held, 0.0F);
                }
                setItemStackToSlot(EntityEquipmentSlot.MAINHAND, incoming);
                setDropChance(EntityEquipmentSlot.MAINHAND, 2.0F);
                enablePersistence();
                onItemPickup(entityItem, incoming.getCount());
                entityItem.setDead();
                return;
            }
            if (held.getItem() == FFDItems.ICE_BALL && incoming.getItem() != FFDItems.ICE_BALL) return;
        }
        super.updateEquipmentIfNeeded(entityItem);
    }

    @Override
    public boolean attackEntityAsMob(Entity target) {
        boolean hit = super.attackEntityAsMob(target);
        if (hit && target instanceof EntityLivingBase) {
            ((EntityLivingBase) target).addPotionEffect(new PotionEffect(FFDPotions.FREEZING, 60));
        }
        return hit;
    }

    @Override
    public void attackEntityWithRangedAttack(EntityLivingBase target, float distanceFactor) {
        if (!FFDConfig.isContentEnabled("ice_ball")) return;
        EntityIceBall projectile = new EntityIceBall(world, this);
        double dx = target.posX - posX;
        double dz = target.posZ - posZ;
        double dy = target.posY + target.height / 3.0D - projectile.posY;
        projectile.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.12D, dz,
                1.6F, 14.0F - world.getDifficulty().getDifficultyId() * 4.0F);
        world.spawnEntity(projectile);
        playSound(FFDSounds.FROSTBITE_THROW, 1.0F, 0.4F / (rand.nextFloat() * 0.4F + 0.8F));
        swingArm(EnumHand.MAIN_HAND);
    }

    @Override
    public void setSwingingArms(boolean swingingArms) {
        setArmsRaised(swingingArms);
    }

    public boolean shouldRange() {
        EntityLivingBase target = getAttackTarget();
        if (getHeldItemMainhand().getItem() != FFDItems.ICE_BALL || target == null || !target.isEntityAlive()) {
            return false;
        }
        double distance = getDistanceSq(target);
        if (distance > 256.0D) return false;
        if (distance >= (ranged ? 9.0D : 25.0D)) return true;
        if (getEntityBoundingBox().grow(0.5D, 0.0D, 0.5D).intersects(target.getEntityBoundingBox())) return false;
        Path path = getNavigator().getPath();
        if (path == null) path = getNavigator().getPathToEntityLiving(target);
        PathPoint endpoint = path == null ? null : path.getFinalPathPoint();
        return endpoint != null && !target.getPosition().equals(new BlockPos(endpoint.x, endpoint.y, endpoint.z));
    }

    public int throwInterval(double distance) {
        double fraction = Math.sqrt(distance) / 16.0D;
        switch (world.getDifficulty()) {
            case EASY: return 60;
            case HARD: return (int) (15.0D + 15.0D * fraction);
            default: return (int) (20.0D + 20.0D * fraction);
        }
    }

    private final class RangedGoal extends EntityAIBase {
        private int cooldown;

        private RangedGoal() {
            setMutexBits(3);
        }

        @Override
        public boolean shouldExecute() {
            return shouldRange();
        }

        @Override
        public void startExecuting() {
            ranged = true;
            setArmsRaised(true);
            cooldown = -1;
        }

        @Override
        public void resetTask() {
            ranged = false;
            setArmsRaised(false);
        }

        @Override
        public void updateTask() {
            EntityLivingBase target = getAttackTarget();
            if (target == null) return;
            getLookHelper().setLookPositionWithEntity(target, 30.0F, 30.0F);
            getNavigator().tryMoveToEntityLiving(target, 1.0D);
            double distance = getDistanceSq(target);
            if (--cooldown == 0) {
                if (!getEntitySenses().canSee(target)) return;
                float power = (float) Math.max(0.1D, Math.min(1.0D, Math.sqrt(distance) / 16.0D));
                attackEntityWithRangedAttack(target, power);
                cooldown = throwInterval(distance);
            } else if (cooldown < 0) {
                cooldown = throwInterval(distance);
            }
        }
    }

    private final class MeleeGoal extends EntityAIZombieAttack {
        private MeleeGoal() {
            super(EntityFrostbite.this, 1.0D, false);
        }

        @Override
        protected void checkAndPerformAttack(EntityLivingBase target, double distance) {
            if (distance <= getAttackReachSqr(target) && attackTick <= 0) {
                attackTick = 30;
                swingArm(EnumHand.MAIN_HAND);
                attackEntityAsMob(target);
            }
        }
    }

    @Override
    protected ResourceLocation getLootTable() {
        return FFDEntityLootTables.FROSTBITE;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return FFDSounds.FROSTBITE_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return FFDSounds.FROSTBITE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return FFDSounds.FROSTBITE_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.block.Block block) {
        playSound(FFDSounds.FROSTBITE_STEP, 0.15F, 1.0F);
    }
}
