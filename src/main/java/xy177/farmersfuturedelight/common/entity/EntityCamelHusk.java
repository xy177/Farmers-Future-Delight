package xy177.farmersfuturedelight.common.entity;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.FFDEntityLootTables;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class EntityCamelHusk extends EntityCamel {
    public EntityCamelHusk(World world) {
        super(world);
    }

    @Override
    protected PathNavigate createNavigator(World world) {
        return new FFDZombieSpearGoal.MountNavigation(this, world);
    }

    @Override
    protected float updateDistance(float yaw, float distance) {
        if (world.isRemote && ticksExisted == 1) {
            prevRenderYawOffset = renderYawOffset = rotationYawHead;
            prevRotationYawHead = rotationYawHead;
        }
        return super.updateDistance(yaw, distance);
    }

    @Override
    public EnumCreatureAttribute getCreatureAttribute() { return EnumCreatureAttribute.UNDEAD; }

    @Override
    public SoundCategory getSoundCategory() { return SoundCategory.HOSTILE; }

    @Override
    public boolean isCreatureType(EnumCreatureType type, boolean forSpawnCount) {
        return type == EnumCreatureType.MONSTER && (!forSpawnCount || !isNoDespawnRequired());
    }

    @Override
    protected boolean canDespawn() { return true; }

    @Override
    public void setGrowingAge(int age) { super.setGrowingAge(Math.max(0, age)); }

    @Override
    protected Item getFoodItem() { return Items.RABBIT_FOOT; }

    @Override
    protected boolean canBreedFromFood() { return false; }

    @Override
    public boolean canMateWith(EntityAnimal mate) { return false; }

    @Nullable
    @Override
    public EntityAgeable createChild(EntityAgeable mate) { return null; }

    @Override
    public boolean processInteract(EntityPlayer player, EnumHand hand) {
        if (!world.isRemote) enablePersistence();
        return super.processInteract(player, hand);
    }

    @Nullable
    @Override
    public Entity getControllingPassenger() {
        Entity front = getPassengers().isEmpty() ? null : getPassengers().get(0);
        return front instanceof EntityLiving ? front : super.getControllingPassenger();
    }

    @Override
    public boolean canBeLeashedTo(EntityPlayer player) {
        return !(getControllingPassenger() instanceof EntityLiving) && super.canBeLeashedTo(player);
    }

    @Override
    protected SoundEvent getEatingSound() { return FFDSounds.CAMEL_HUSK_EAT; }
    @Override
    protected SoundEvent getSaddleSound() { return FFDSounds.CAMEL_HUSK_SADDLE; }
    @Override
    protected SoundEvent getSitSound() { return FFDSounds.CAMEL_HUSK_SIT; }
    @Override
    protected SoundEvent getStandSound() { return FFDSounds.CAMEL_HUSK_STAND; }
    @Override
    protected SoundEvent getDashReadySound() { return FFDSounds.CAMEL_HUSK_DASH_READY; }
    @Override
    protected SoundEvent getDashSound() { return FFDSounds.CAMEL_HUSK_DASH; }
    @Override
    protected SoundEvent getAmbientSound() { return FFDSounds.CAMEL_HUSK_AMBIENT; }
    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return FFDSounds.CAMEL_HUSK_HURT; }
    @Override
    protected SoundEvent getDeathSound() { return FFDSounds.CAMEL_HUSK_DEATH; }

    @Override
    protected void playStepSound(BlockPos pos, Block block) {
        playSound(block == Blocks.SAND || block == Blocks.CONCRETE_POWDER
                ? FFDSounds.CAMEL_HUSK_STEP_SAND : FFDSounds.CAMEL_HUSK_STEP, 0.4F, 1.0F);
    }

    @Override
    protected ResourceLocation getLootTable() { return FFDEntityLootTables.CAMEL_HUSK; }
}
