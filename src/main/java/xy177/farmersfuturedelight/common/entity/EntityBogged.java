package xy177.farmersfuturedelight.common.entity;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackRangedBow;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.monster.AbstractSkeleton;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import xy177.farmersfuturedelight.common.FFDEntityLootTables;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;

public final class EntityBogged extends AbstractSkeleton {
    private static final DataParameter<Boolean> SHEARED =
            EntityDataManager.createKey(EntityBogged.class, DataSerializers.BOOLEAN);

    public EntityBogged(World world) {
        super(world);
    }

    @Override
    public void setLocationAndAngles(double x, double y, double z, float yaw, float pitch) {
        super.setLocationAndAngles(x, y, z, yaw, pitch);
        if (world.isRemote && ticksExisted == 0) {
            renderYawOffset = rotationYaw;
            prevRenderYawOffset = rotationYaw;
        }
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(SHEARED, false);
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
    protected EntityArrow getArrow(float distanceFactor) {
        EntityArrow arrow = super.getArrow(distanceFactor);
        if (arrow instanceof EntityTippedArrow) {
            ((EntityTippedArrow) arrow).addEffect(new PotionEffect(MobEffects.POISON, 100));
        }
        return arrow;
    }

    public boolean isSheared() {
        return dataManager.get(SHEARED);
    }

    @Override
    protected boolean processInteract(EntityPlayer player, EnumHand hand) {
        ItemStack tool = player.getHeldItem(hand);
        if (tool.getItem() != Items.SHEARS || isSheared() || !isEntityAlive()) {
            return super.processInteract(player, hand);
        }
        if (world instanceof WorldServer) {
            WorldServer serverWorld = (WorldServer) world;
            dataManager.set(SHEARED, true);
            world.playSound(null, posX, posY, posZ, FFDSounds.BOGGED_SHEAR, SoundCategory.PLAYERS, 1.0F, 1.0F);
            LootContext context = new LootContext.Builder(serverWorld).withLootedEntity(this).build();
            for (ItemStack drop : serverWorld.getLootTableManager()
                    .getLootTableFromLocation(FFDEntityLootTables.BOGGED_SHEARING).generateLootForPools(rand, context)) {
                entityDropItem(drop, height);
            }
            FFDVibrations.emit(world, FFDVibrations.Event.SHEAR, getPosition(), player, null);
            tool.damageItem(1, player);
        }
        return true;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setBoolean("sheared", isSheared());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        dataManager.set(SHEARED, tag.getBoolean("sheared"));
    }

    @Override
    protected ResourceLocation getLootTable() {
        return FFDEntityLootTables.BOGGED;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return FFDSounds.BOGGED_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return FFDSounds.BOGGED_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return FFDSounds.BOGGED_DEATH;
    }

    @Override
    protected SoundEvent getStepSound() {
        return FFDSounds.BOGGED_STEP;
    }
}
