package xy177.farmersfuturedelight.common.entity;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityEgg;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.entity.FFDSpringAnimals.Climate;

public final class EntityColoredEgg extends EntityEgg {
    private static final DataParameter<Byte> VARIANT =
            EntityDataManager.createKey(EntityColoredEgg.class, DataSerializers.BYTE);

    public EntityColoredEgg(World world) {
        super(world);
    }

    public EntityColoredEgg(World world, EntityLivingBase thrower, Climate variant) {
        super(world, thrower);
        setVariant(variant);
    }

    public EntityColoredEgg(World world, double x, double y, double z, Climate variant) {
        super(world, x, y, z);
        setVariant(variant);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(VARIANT, (byte) 0);
    }

    public Climate variant() {
        return Climate.fromId(dataManager.get(VARIANT));
    }

    public void setVariant(Climate variant) {
        dataManager.set(VARIANT, (byte) variant.ordinal());
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound data) {
        super.writeEntityToNBT(data);
        data.setByte("Variant", (byte) variant().ordinal());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound data) {
        super.readEntityFromNBT(data);
        setVariant(Climate.fromId(data.getByte("Variant")));
    }
}
