package xy177.farmersfuturedelight.common.entity;

import java.util.Collections;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;

public class EntityCamel extends AbstractHorse {
    private static final DataParameter<Integer> POSE = EntityDataManager.createKey(EntityCamel.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> DASHING = EntityDataManager.createKey(EntityCamel.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Integer> DASH_END = EntityDataManager.createKey(EntityCamel.class, DataSerializers.VARINT);
    public static final int SIT_TICKS = 40;
    public static final int STAND_TICKS = 52;
    private static final int DASH_COOLDOWN = 55;
    private static final float ADULT_HEIGHT = 2.375F;
    private static final float SIT_DROP = 1.43F;
    public static final ResourceLocation LOOT = new ResourceLocation(FarmerFutureDelight.MODID, "entities/camel");

    public enum PoseAnimation {
        NONE, SIT_DOWN, SITTING, STAND_UP
    }

    private PoseAnimation poseAnimation = PoseAnimation.NONE;
    private int poseAnimationStart;
    private int predictedDashEnd;
    private int dashAnimationStart;
    private int idleAnimationStart;
    private int idleAnimationDelay;
    private int nextRestAttempt = 400;
    private float queuedDash;
    private float stride;
    private float strideAmount;
    private float previousStrideAmount;

    public EntityCamel(World world) {
        super(world);
        setHorseTamed(true);
        setScaleForAge(false);
        stepHeight = 1.5F;
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(POSE, 0);
        dataManager.register(DASHING, false);
        dataManager.register(DASH_END, 0);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(32.0D);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.09D);
        getEntityAttribute(JUMP_STRENGTH).setBaseValue(0.42D);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new EntityAIPanic(this, 2.0D));
        tasks.addTask(2, new EntityAIMate(this, 1.0D, EntityCamel.class));
        tasks.addTask(3, new EntityAITempt(this, 2.5D, getFoodItem(), false));
        tasks.addTask(4, new EntityAIFollowParent(this, 2.5D));
        tasks.addTask(5, new EntityAIWanderAvoidWater(this, 2.0D));
        tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
        tasks.addTask(7, new EntityAILookIdle(this));
    }

    @Override
    public boolean getCanSpawnHere() {
        return world.getBlockState(new BlockPos(this).down()).getBlock() == Blocks.SAND
                && world.getLight(new BlockPos(this)) > 8;
    }

    @Override
    public boolean canBeSaddled() {
        return !isChild();
    }

    @Override
    public boolean canEatGrass() {
        return false;
    }

    protected Item getFoodItem() { return Item.getItemFromBlock(Blocks.CACTUS); }

    protected boolean canBreedFromFood() { return true; }

    @Override
    public boolean isBreedingItem(ItemStack stack) {
        return stack.getItem() == getFoodItem();
    }

    @Override
    public boolean canMateWith(EntityAnimal mate) {
        return mate instanceof EntityCamel && mate != this && isInLove() && mate.isInLove()
                && !isBeingRidden() && !mate.isBeingRidden();
    }

    @Override
    public EntityAgeable createChild(EntityAgeable mate) {
        return new EntityCamel(world);
    }

    @Override
    public boolean processInteract(EntityPlayer player, EnumHand hand) {
        ItemStack held = player.getHeldItem(hand);
        if (held.getItem() == Items.SPAWN_EGG) return super.processInteract(player, hand);
        if (player.isSneaking() && !isChild()) {
            openGUI(player);
            return true;
        }
        if (isBreedingItem(held)) {
            boolean heal = getHealth() < getMaxHealth();
            boolean breed = canBreedFromFood() && !isChild() && getGrowingAge() == 0 && !isInLove();
            if (!heal && !breed && !isChild()) return false;
            if (!world.isRemote) {
                if (heal) heal(2.0F);
                if (breed) setInLove(player);
                if (isChild()) ageUp((int) (-getGrowingAge() * 0.005F), true);
                playSound(getEatingSound(), 1.0F, getSoundPitch());
                FFDVibrations.emit(world, FFDVibrations.Event.EAT, getPosition(), this, null);
                if (!player.capabilities.isCreativeMode) held.shrink(1);
            }
            return true;
        }
        if (!isChild() && !isHorseSaddled() && held.getItem() == Items.SADDLE) {
            if (!world.isRemote) {
                ItemStack saddle = held.copy();
                saddle.setCount(1);
                horseChest.setInventorySlotContents(0, saddle);
                if (!player.capabilities.isCreativeMode) held.shrink(1);
            }
            return true;
        }
        if (!canFitPassenger()) return false;
        if (!world.isRemote) player.startRiding(this);
        return true;
    }

    @Override
    public void onInventoryChanged(IInventory inventory) {
        boolean saddled = isHorseSaddled();
        updateHorseSlots();
        if (!world.isRemote && !saddled && isHorseSaddled()) playSound(getSaddleSound(), 1.0F, 1.0F);
    }

    public boolean canFitPassenger() {
        return !isChild() && getPassengers().size() < 2 && !isInWater();
    }

    @Override
    protected boolean canFitPassenger(Entity passenger) {
        return canFitPassenger();
    }

    public boolean isSitting() {
        return (dataManager.get(POSE) & 1) != 0;
    }

    public int getPoseTicks() {
        int pose = dataManager.get(POSE);
        return pose == 0 ? STAND_TICKS : Math.max(0, poseElapsed(pose));
    }

    public int poseElapsed(int pose) {
        int elapsed = ((int) world.getTotalWorldTime() - (pose >>> 1)) & Integer.MAX_VALUE;
        return elapsed > 0x3FFFFFFF ? elapsed + Integer.MIN_VALUE : elapsed;
    }

    public void updatePoseAnimation() {
        int pose = dataManager.get(POSE);
        PoseAnimation next = PoseAnimation.NONE;
        if (pose != 0) {
            int elapsed = poseElapsed(pose);
            if ((pose & 1) != 0) {
                if (elapsed >= 0) next = elapsed < SIT_TICKS ? PoseAnimation.SIT_DOWN : PoseAnimation.SITTING;
            } else if (elapsed < 0) {
                next = PoseAnimation.SITTING;
            } else if (elapsed < STAND_TICKS) {
                next = PoseAnimation.STAND_UP;
            }
        }
        if (poseAnimation != next) {
            poseAnimation = next;
            poseAnimationStart = ticksExisted;
        }
    }

    public PoseAnimation getPoseAnimation() { return poseAnimation; }

    public float getPoseAnimationTicks(float age) { return age - poseAnimationStart; }

    public boolean isChangingPose() {
        return getPoseTicks() < (isSitting() ? SIT_TICKS : STAND_TICKS);
    }

    public boolean refusesMovement() {
        return isSitting() || isChangingPose();
    }

    public void changePose(boolean sit, boolean instantly) {
        if (sit == isSitting() && !instantly) return;
        int tick = (int) world.getTotalWorldTime();
        dataManager.set(POSE, instantly && !sit ? 0 : (tick << 1) | (sit ? 1 : 0));
        setScaleForAge(isChild());
        if (sit) getNavigator().clearPath();
        if (!world.isRemote) FFDVibrations.emit(world, FFDVibrations.Event.ENTITY_ACTION, getPosition(), this, null);
        if (!instantly) playSound(sit ? getSitSound() : getStandSound(), 1.0F, 1.0F);
    }

    public boolean canStand() {
        return world.getCollisionBoxes(this, getEntityBoundingBox().expand(0.0D,
                standingHeight() - height, 0.0D)).isEmpty();
    }

    @Override
    public void onLivingUpdate() {
        if (world.isRemote) {
            if (idleAnimationDelay-- <= 0) {
                idleAnimationStart = ticksExisted;
                idleAnimationDelay = 80 + rand.nextInt(40);
            }
        } else {
            Entity controller = getControllingPassenger();
            if (isSitting() && isInWater()) {
                changePose(false, true);
            } else if (isSitting() && !isChangingPose() && canStand()
                    && (controller instanceof EntityLivingBase && ((EntityLivingBase) controller).moveForward > 0.0F
                        || getLeashed() || !getNavigator().noPath())) {
                changePose(false, false);
            } else if (!isChangingPose() && onGround && !isInWater() && !getLeashed() && !isBeingRidden()
                    && (!isSitting() || canStand())
                    && getNavigator().noPath() && ticksExisted >= nextRestAttempt) {
                changePose(!isSitting(), false);
                nextRestAttempt = ticksExisted + 400 + rand.nextInt(400);
            }
            int cooldown = getDashCooldown();
            if (isDashing() && cooldown < DASH_COOLDOWN - 5 && (onGround || isInWater() || isRiding())) {
                dataManager.set(DASHING, false);
            }
            if (cooldown == 0 && dataManager.get(DASH_END) != 0) {
                dataManager.set(DASH_END, 0);
                playSound(getDashReadySound(), 1.0F, 1.0F);
            }
        }
        super.onLivingUpdate();
        if (world.isRemote) {
            updatePoseAnimation();
            double deltaX = posX - prevPosX;
            double deltaZ = posZ - prevPosZ;
            float speed = !isSitting() && !isDashing()
                    ? Math.min(1.0F, MathHelper.sqrt(deltaX * deltaX + deltaZ * deltaZ) * 6.0F) : 0.0F;
            previousStrideAmount = strideAmount;
            strideAmount += (speed - strideAmount) * 0.2F;
            stride += strideAmount;
        }
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (!super.attackEntityFrom(source, amount)) return false;
        if (!world.isRemote && isSitting() && canStand()) changePose(false, true);
        return true;
    }

    @Override
    protected boolean isMovementBlocked() {
        return refusesMovement() || super.isMovementBlocked();
    }

    @Nullable
    @Override
    public Entity getControllingPassenger() {
        Entity front = super.getControllingPassenger();
        return isHorseSaddled() && front instanceof EntityPlayer ? front : null;
    }

    @Override
    protected void addPassenger(Entity passenger) {
        boolean keepFront = !world.isRemote && !isHorseSaddled() && passenger instanceof EntityPlayer
                && super.getControllingPassenger() instanceof EntityPlayer;
        super.addPassenger(passenger);
        if (keepFront) {
            List<Entity> passengers = ObfuscationReflectionHelper.getPrivateValue(Entity.class, this, "field_184244_h");
            if (passengers.get(0) == passenger) Collections.swap(passengers, 0, 1);
        }
    }

    @Override
    public boolean canBeSteered() {
        return !refusesMovement() && getControllingPassenger() instanceof EntityPlayer;
    }

    @Override
    public boolean canJump() {
        return !refusesMovement() && isHorseSaddled();
    }

    @Override
    public void setJumpPower(int strength) {
        if (strength > 0 && world.isRemote && canPassengerSteer() && canStartDash()) queuedDash = dashPower(strength);
    }

    @Override
    public void handleStartJump(int strength) {
        if (!world.isRemote && canStartDash()) {
            dataManager.set(DASH_END, (int) world.getTotalWorldTime() + DASH_COOLDOWN);
            dataManager.set(DASHING, true);
            playSound(getDashSound(), 1.0F, 1.0F);
            FFDVibrations.emit(world, FFDVibrations.Event.ENTITY_ACTION, getPosition(), this, null);
        }
    }

    public boolean canStartDash() {
        return canJump() && onGround && getDashCooldown() == 0;
    }

    public static float dashPower(int strength) {
        return strength >= 90 ? 1.0F : 0.4F + 0.4F * Math.max(0, strength) / 90.0F;
    }

    @Override
    public void travel(float strafe, float vertical, float forward) {
        float power = queuedDash;
        queuedDash = 0.0F;
        if (refusesMovement() && onGround) {
            motionX = motionZ = 0.0D;
            super.travel(0.0F, vertical, 0.0F);
            return;
        }
        Entity controller = getControllingPassenger();
        if (power > 0.0F && world.isRemote && canPassengerSteer() && controller instanceof EntityPlayer
                && isHorseSaddled() && onGround) {
            float yaw = controller.rotationYaw * ((float) Math.PI / 180.0F);
            double momentum = power * 22.2222F * getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue();
            motionX -= MathHelper.sin(yaw) * momentum;
            motionY += 1.4285F * power * getHorseJumpStrength();
            motionZ += MathHelper.cos(yaw) * momentum;
            isAirBorne = true;
            predictedDashEnd = (int) world.getTotalWorldTime() + DASH_COOLDOWN;
        }
        super.travel(strafe, vertical, forward);
    }

    @Override
    public void setAIMoveSpeed(float speed) {
        Entity controller = getControllingPassenger();
        super.setAIMoveSpeed(controller instanceof EntityPlayer && isHorseSaddled() && getDashCooldown() == 0
                && controller.isSprinting() ? speed + 0.1F : speed);
    }

    @Override
    public void updatePassenger(Entity passenger) {
        if (!isPassenger(passenger)) return;
        boolean front = getPassengers().get(0) == passenger;
        double offset = front ? 0.5D : -0.7D;
        if (getPassengers().size() > 1 && passenger instanceof EntityAnimal) offset += 0.2D;
        float yaw = rotationYaw * ((float) Math.PI / 180.0F);
        double riderOffset = getRiderOffset(passenger);
        passenger.setPosition(posX - MathHelper.sin(yaw) * offset,
                posY + passengerHeight(front) + riderOffset, posZ + MathHelper.cos(yaw) * offset);
    }

    protected double getRiderOffset(Entity passenger) {
        return FFDRidingAttachments.riderOffset(passenger);
    }

    public double passengerHeight(boolean front) {
        double standing = standingHeight() - 0.375D;
        boolean sitting = isSitting();
        int elapsed = getPoseTicks();
        int duration = sitting ? SIT_TICKS : STAND_TICKS;
        float flex = sitting ? front ? 0.5F : 0.1F : front ? 0.6F : 0.35F;
        int halfway = sitting ? 28 : front ? 24 : 32;
        double floor = standing - (SIT_DROP - 0.2D);
        double middle = standing - (SIT_DROP - 0.2D) * flex;
        if (elapsed >= duration) return sitting ? floor : standing;
        double start = sitting ? standing : floor;
        double end = sitting ? floor : standing;
        return elapsed < halfway ? start + (middle - start) * elapsed / halfway
                : middle + (end - middle) * (elapsed - halfway) / (duration - halfway);
    }

    public float standingHeight() {
        return isChild() ? 1.4F : ADULT_HEIGHT;
    }

    @Override
    public void setScaleForAge(boolean child) {
        float standing = child ? 1.4F : ADULT_HEIGHT;
        setSize(child ? 0.95F : 1.7F, isSitting() ? child ? 0.425F : standing - SIT_DROP : standing);
    }

    @Override
    public float getEyeHeight() {
        return isSitting() ? isChild() ? 0.41F : 0.845F : isChild() ? 1.38F : 2.275F;
    }

    @Override
    public void notifyDataManagerChange(DataParameter<?> key) {
        super.notifyDataManagerChange(key);
        if (POSE.equals(key)) setScaleForAge(isChild());
        if (DASHING.equals(key) && isDashing()) dashAnimationStart = ticksExisted;
        if (DASH_END.equals(key)) predictedDashEnd = 0;
    }

    public boolean isDashing() { return dataManager.get(DASHING); }
    public int dashAnimationStart() { return dashAnimationStart; }
    public int idleAnimationStart() { return idleAnimationStart; }
    public int getDashCooldown() {
        int tick = (int) world.getTotalWorldTime();
        int end = dataManager.get(DASH_END);
        int actual = end == 0 ? 0 : end - tick;
        int predicted = predictedDashEnd == 0 ? 0 : predictedDashEnd - tick;
        return MathHelper.clamp(Math.max(actual, predicted), 0, DASH_COOLDOWN);
    }
    public float getStride(float partial) {
        return (stride - strideAmount * (1.0F - partial)) * (isChild() ? 3.0F : 1.0F);
    }
    public float getStrideAmount(float partial) {
        return previousStrideAmount + (strideAmount - previousStrideAmount) * partial;
    }

    protected SoundEvent getEatingSound() { return FFDSounds.CAMEL_EAT; }
    protected SoundEvent getSaddleSound() { return FFDSounds.CAMEL_SADDLE; }
    protected SoundEvent getSitSound() { return FFDSounds.CAMEL_SIT; }
    protected SoundEvent getStandSound() { return FFDSounds.CAMEL_STAND; }
    protected SoundEvent getDashReadySound() { return FFDSounds.CAMEL_DASH_READY; }
    protected SoundEvent getDashSound() { return FFDSounds.CAMEL_DASH; }

    @Override
    protected SoundEvent getAmbientSound() { return FFDSounds.CAMEL_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return FFDSounds.CAMEL_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return FFDSounds.CAMEL_DEATH; }

    @Override
    protected void playStepSound(BlockPos pos, Block block) {
        playSound(block == Blocks.SAND || block == Blocks.CONCRETE_POWDER
                ? FFDSounds.CAMEL_STEP_SAND : FFDSounds.CAMEL_STEP, 1.0F, 1.0F);
    }

    @Nullable
    @Override
    protected ResourceLocation getLootTable() { return LOOT; }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setInteger("CamelPose", dataManager.get(POSE));
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        setHorseTamed(true);
        dataManager.set(POSE, tag.getInteger("CamelPose"));
        setScaleForAge(isChild());
    }
}
