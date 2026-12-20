package xy177.farmersfuturedelight.common.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityPotion;
import net.minecraft.entity.projectile.EntitySmallFireball;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class EntityOminousItemSpawner extends Entity {
    private static final DataParameter<ItemStack> ITEM =
            EntityDataManager.createKey(EntityOminousItemSpawner.class, DataSerializers.ITEM_STACK);
    private int releaseAge = 60;

    public EntityOminousItemSpawner(World world) {
        super(world);
        setSize(0.25F, 0.25F);
        setNoGravity(true);
        noClip = true;
    }

    public EntityOminousItemSpawner(World world, BlockPos pos, ItemStack item) {
        this(world);
        setPosition(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
        ItemStack display = item.copy();
        display.setCount(1);
        dataManager.set(ITEM, display);
        releaseAge += world.rand.nextInt(61);
    }

    @Override protected void entityInit() {
        dataManager.register(ITEM, ItemStack.EMPTY);
    }

    public ItemStack getItem() {
        return dataManager.get(ITEM);
    }

    @Override public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) {
            if (world.getTotalWorldTime() % 5 == 0) {
                FarmerFutureDelight.proxy.spawnOminousItemParticles(this);
            }
            return;
        }
        if (ticksExisted == releaseAge - 36) {
            world.playSound(null, getPosition(), FFDSounds.TRIAL_SPAWNER_ABOUT_TO_SPAWN_ITEM,
                    SoundCategory.NEUTRAL, 1, 1);
        }
        if (ticksExisted >= releaseAge) {
            ItemStack stack = getItem();
            if (!stack.isEmpty()) {
                world.spawnEntity(createRelease(stack));
                world.playEvent(null, 3021, getPosition(), 1);
            }
            setDead();
        }
    }

    public Entity createRelease(ItemStack stack) {
        Item item = stack.getItem();
        if (item == Items.ARROW || item == Items.TIPPED_ARROW) {
            EntityTippedArrow arrow = new EntityTippedArrow(world, posX, posY, posZ);
            arrow.setPotionEffect(stack);
            arrow.pickupStatus = EntityArrow.PickupStatus.ALLOWED;
            arrow.shoot(0, -1, 0, 1.1F, 6);
            return arrow;
        }
        if (item == Items.LINGERING_POTION || item == Items.SPLASH_POTION) {
            EntityPotion potion = new EntityPotion(world, posX, posY, posZ, stack);
            potion.shoot(0, -1, 0, 1.375F, 3);
            return potion;
        }
        if (item == Items.FIRE_CHARGE) {
            double spread = 0.11485000000000001D;
            EntitySmallFireball fireball = new EntitySmallFireball(world, posX, posY, posZ,
                    (rand.nextDouble() - rand.nextDouble()) * spread, -1 + (rand.nextDouble() - rand.nextDouble()) * spread,
                    (rand.nextDouble() - rand.nextDouble()) * spread);
            fireball.motionX = fireball.accelerationX * 10;
            fireball.motionY = fireball.accelerationY * 10;
            fireball.motionZ = fireball.accelerationZ * 10;
            world.playSound(null, posX, posY, posZ, SoundEvents.ENTITY_BLAZE_SHOOT, SoundCategory.NEUTRAL, 2,
                    1 + (rand.nextFloat() - rand.nextFloat()) * 0.2F);
            return fireball;
        }
        if (item == FFDItems.WIND_CHARGE) {
            EntityWindCharge charge = new EntityWindCharge(world);
            charge.setPosition(posX, posY, posZ);
            charge.dispense(EnumFacing.DOWN);
            world.playSound(null, posX, posY, posZ, FFDSounds.WIND_CHARGE_THROW, SoundCategory.NEUTRAL, 0.5F,
                    1.0F / 3.0F + rand.nextFloat() / 6.0F);
            return charge;
        }
        return new EntityItem(world, posX, posY, posZ, stack);
    }

    @Override public int getBrightnessForRender() {
        return 15728880;
    }

    @Override protected void readEntityFromNBT(NBTTagCompound tag) {
        dataManager.set(ITEM, new ItemStack(tag.getCompoundTag("Item")));
        releaseAge = tag.getInteger("ReleaseAge");
        ticksExisted = tag.getInteger("Age");
    }

    @Override protected void writeEntityToNBT(NBTTagCompound tag) {
        tag.setTag("Item", getItem().writeToNBT(new NBTTagCompound()));
        tag.setInteger("ReleaseAge", releaseAge);
        tag.setInteger("Age", ticksExisted);
    }
}
