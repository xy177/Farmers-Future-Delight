package xy177.farmersfuturedelight.common.entity;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackRangedBow;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.monster.AbstractSkeleton;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.FFDEntityLootTables;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class EntityParched extends AbstractSkeleton {
    private static final String LEFT_MOUNT = "FFDLeftCamelHusk";

    public EntityParched(World world) {
        super(world);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(16.0D);
    }

    @Override
    public void setCombatTask() {
        super.setCombatTask();
        if (world == null || world.isRemote) return;
        int interval = world.getDifficulty() == EnumDifficulty.HARD ? 50 : 70;
        for (EntityAITasks.EntityAITaskEntry entry : tasks.taskEntries) {
            if (entry.action instanceof EntityAIAttackRangedBow) {
                ((EntityAIAttackRangedBow<?>) entry.action).setAttackCooldown(interval);
            }
        }
    }

    @Override
    public boolean isPotionApplicable(PotionEffect effect) {
        return effect.getPotion() != MobEffects.WEAKNESS && super.isPotionApplicable(effect);
    }

    @Override
    protected EntityArrow getArrow(float distanceFactor) {
        EntityArrow arrow = super.getArrow(distanceFactor);
        if (arrow instanceof EntityTippedArrow) {
            ((EntityTippedArrow) arrow).addEffect(new PotionEffect(MobEffects.WEAKNESS, 600));
        }
        return arrow;
    }

    public static List<Entity> filterMountedArrowTargets(List<Entity> targets, EntityArrow arrow) {
        Entity shooter = arrow.shootingEntity;
        if (!(shooter instanceof EntityParched) || arrow.getEntityData().getBoolean(LEFT_MOUNT)) return targets;
        Entity mount = shooter.getLowestRidingEntity();
        if (!(mount instanceof EntityCamelHusk)) {
            arrow.getEntityData().setBoolean(LEFT_MOUNT, true);
            return targets;
        }
        AxisAlignedBB range = arrow.getEntityBoundingBox().expand(arrow.motionX, arrow.motionY, arrow.motionZ).grow(1.0D);
        if (!range.intersects(mount.getEntityBoundingBox()) && mount.getRecursivePassengers().stream()
                .noneMatch(passenger -> range.intersects(passenger.getEntityBoundingBox()))) {
            arrow.getEntityData().setBoolean(LEFT_MOUNT, true);
            return targets;
        }
        List<Entity> remaining = new ArrayList<>(targets);
        remaining.removeIf(shooter::isRidingSameEntity);
        return remaining;
    }

    @Override
    protected ResourceLocation getLootTable() { return FFDEntityLootTables.PARCHED; }

    @Override
    protected SoundEvent getAmbientSound() { return FFDSounds.PARCHED_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return FFDSounds.PARCHED_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return FFDSounds.PARCHED_DEATH; }

    @Override
    protected SoundEvent getStepSound() { return FFDSounds.PARCHED_STEP; }
}
