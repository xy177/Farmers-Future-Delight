package xy177.farmersfuturedelight.common.entity;

import xy177.farmersfuturedelight.common.FFDConfig;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import xy177.farmersfuturedelight.common.FFDEntityLootTables;
import xy177.farmersfuturedelight.common.advancement.FFDAdvancements;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class EntityTadpole extends EntityAbstractFish {
    public static final int GROWTH_TICKS = 24000;
    private int age;

    public EntityTadpole(World world) {
        super(world);
        setSize(0.4F, 0.3F);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(6.0D);
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (!world.isRemote && isEntityAlive() && !FFDAgeLock.isLocked(this)) {
            setAge(age + 1);
            if (age == GROWTH_TICKS) {
                growUp();
            }
        }
    }

    @Override
    public boolean isChild() {
        return true;
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    protected void onBucketCapture(EntityPlayerMP player) {
        FFDAdvancements.TADPOLE_IN_A_BUCKET.trigger(player);
    }

    @Override
    public float getEyeHeight() {
        return 0.195F;
    }

    public int getAge() {
        return age;
    }

    public void setAge(int age) {
        this.age = MathHelper.clamp(age, 0, GROWTH_TICKS);
    }

    public void growUp() {
        if (FFDConfig.frogMode == FFDConfig.FeatureMode.DISABLED) return;
        EntityFrog frog = new EntityFrog(world);
        frog.setLocationAndAngles(posX, posY, posZ, rotationYaw, rotationPitch);
        frog.onInitialSpawn(world.getDifficultyForLocation(frog.getPosition()), null);
        frog.setNoAI(isAIDisabled());
        frog.setSilent(isSilent());
        frog.setNoGravity(hasNoGravity());
        frog.setGlowing(isGlowing());
        frog.setEntityInvulnerable(getIsInvulnerable());
        if (hasCustomName()) {
            frog.setCustomNameTag(getCustomNameTag());
            frog.setAlwaysRenderNameTag(getAlwaysRenderNameTag());
        }
        frog.enablePersistence();
        if (world.spawnEntity(frog)) {
            playSound(FFDSounds.TADPOLE_GROW_UP, 0.15F, 1.0F);
            setDead();
        }
    }

    @Override
    public boolean processInteract(EntityPlayer player, EnumHand hand) {
        ItemStack held = player.getHeldItem(hand);
        if (held.getItem() == Items.SLIME_BALL && !FFDAgeLock.isLocked(this)) {
            if (!world.isRemote) {
                if (!player.capabilities.isCreativeMode) {
                    held.shrink(1);
                }
                setAge(age + 20 * (int) ((GROWTH_TICKS - age) / 20.0F * 0.1F));
                ((WorldServer) world).spawnParticle(EnumParticleTypes.VILLAGER_HAPPY,
                        posX, posY + 0.5D, posZ, 1, 0.2D, 0.1D, 0.2D, 0.0D);
            }
            return true;
        }
        return super.processInteract(player, hand);
    }

    @Override
    protected ItemStack getBucketStack() {
        return new ItemStack(FFDItems.TADPOLE_BUCKET);
    }

    @Override
    protected SoundEvent getBucketPickupSound() {
        return FFDSounds.BUCKET_FILL_TADPOLE;
    }

    @Override
    protected void writeToBucket(ItemStack bucket) {
        super.writeToBucket(bucket);
        NBTTagCompound data = bucket.getOrCreateSubCompound("EntityTag");
        data.setInteger("Age", age);
        data.setBoolean("AgeLocked", FFDAgeLock.isLocked(this));
    }

    @Override
    public void readFromBucket(ItemStack bucket) {
        super.readFromBucket(bucket);
        if (bucket.hasTagCompound()) {
            NBTTagCompound data = bucket.getTagCompound().getCompoundTag("EntityTag");
            setAge(data.getInteger("Age"));
            FFDAgeLock.applyState(this, data.getBoolean("AgeLocked"), 0);
        }
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound data) {
        super.writeEntityToNBT(data);
        data.setInteger("Age", age);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound data) {
        super.readEntityFromNBT(data);
        setAge(data.getInteger("Age"));
    }

    @Override
    protected ResourceLocation getLootTable() {
        return FFDEntityLootTables.TADPOLE;
    }

    @Override
    protected SoundEvent getFlopSound() {
        return FFDSounds.TADPOLE_FLOP;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return FFDSounds.TADPOLE_DEATH;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return FFDSounds.TADPOLE_HURT;
    }
}
