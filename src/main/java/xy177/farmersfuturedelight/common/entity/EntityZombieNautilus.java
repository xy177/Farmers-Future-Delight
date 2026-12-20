package xy177.farmersfuturedelight.common.entity;

import javax.annotation.Nullable;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.worldgen.WorldGenCoralReefs;

public final class EntityZombieNautilus extends EntityNautilus {
    public static final ResourceLocation LOOT = new ResourceLocation(FarmerFutureDelight.MODID, "entities/zombie_nautilus");
    private static final int TEMPERATE = 0;
    private static final int WARM = 1;
    private static final DataParameter<Integer> VARIANT = EntityDataManager.createKey(
            EntityZombieNautilus.class, DataSerializers.VARINT);

    public EntityZombieNautilus(World world) {
        super(world);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(VARIANT, TEMPERATE);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(1.1F);
    }

    @Override
    public EnumCreatureAttribute getCreatureAttribute() {
        return EnumCreatureAttribute.UNDEAD;
    }

    @Override
    public boolean isCreatureType(EnumCreatureType type, boolean forSpawnCount) {
        return type == EnumCreatureType.MONSTER && (!forSpawnCount || !isNoDespawnRequired() && !isTame());
    }

    @Override
    public void setGrowingAge(int age) {
        super.setGrowingAge(Math.max(0, age));
    }

    @Override
    protected boolean canBreed() {
        return false;
    }

    @Nullable
    @Override
    public EntityAgeable createChild(EntityAgeable mate) {
        return null;
    }

    @Override
    public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData data) {
        dataManager.set(VARIANT, WorldGenCoralReefs.isWarmOceanClimate(world, getPosition().getX(), getPosition().getZ())
                ? WARM : TEMPERATE);
        return super.onInitialSpawn(difficulty, data);
    }

    public boolean isCoralVariant() {
        return dataManager.get(VARIANT) == WARM;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setString("variant", isCoralVariant() ? "minecraft:warm" : "minecraft:temperate");
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        dataManager.set(VARIANT, "minecraft:warm".equals(tag.getString("variant")) ? WARM : TEMPERATE);
        setGrowingAge(getGrowingAge());
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote || !isEntityAlive() || !world.isDaytime() || isWet()
                || !getBodyArmor().isEmpty()) return;
        float brightness = getBrightness();
        if (brightness > 0.5F && rand.nextFloat() * 30.0F < (brightness - 0.4F) * 2.0F
                && world.canSeeSky(new BlockPos(posX, posY + getEyeHeight(), posZ))) {
            setFire(8);
        }
    }

    @Override
    protected float chargeSpeed() {
        return 0.5F;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return isInsideOfMaterial(Material.WATER) ? FFDSounds.ZOMBIE_NAUTILUS_AMBIENT : FFDSounds.ZOMBIE_NAUTILUS_AMBIENT_LAND;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return isInsideOfMaterial(Material.WATER) ? FFDSounds.ZOMBIE_NAUTILUS_HURT : FFDSounds.ZOMBIE_NAUTILUS_HURT_LAND;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return isInsideOfMaterial(Material.WATER) ? FFDSounds.ZOMBIE_NAUTILUS_DEATH : FFDSounds.ZOMBIE_NAUTILUS_DEATH_LAND;
    }

    @Override
    protected SoundEvent getSwimSound() {
        return FFDSounds.ZOMBIE_NAUTILUS_SWIM;
    }

    @Override
    protected SoundEvent eatSound() {
        return FFDSounds.ZOMBIE_NAUTILUS_EAT;
    }

    @Override
    protected SoundEvent dashSound() {
        return isInsideOfMaterial(Material.WATER) ? FFDSounds.ZOMBIE_NAUTILUS_DASH : FFDSounds.ZOMBIE_NAUTILUS_DASH_LAND;
    }

    @Override
    protected SoundEvent dashReadySound() {
        return isInsideOfMaterial(Material.WATER) ? FFDSounds.ZOMBIE_NAUTILUS_DASH_READY : FFDSounds.ZOMBIE_NAUTILUS_DASH_READY_LAND;
    }

    @Override
    protected ResourceLocation getLootTable() {
        return LOOT;
    }
}
