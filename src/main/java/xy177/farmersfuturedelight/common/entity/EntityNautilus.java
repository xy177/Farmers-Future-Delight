package xy177.farmersfuturedelight.common.entity;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFishFood;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathFinder;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateSwimmer;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.item.ItemNautilusArmor;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDPotions;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;

public class EntityNautilus extends AbstractHorse {
    public static final ResourceLocation LOOT = new ResourceLocation(FarmerFutureDelight.MODID, "entities/nautilus");
    private static final DataParameter<ItemStack> BODY_ARMOR = EntityDataManager.createKey(
            EntityNautilus.class, DataSerializers.ITEM_STACK);
    private static final DataParameter<Integer> DASH_END = EntityDataManager.createKey(
            EntityNautilus.class, DataSerializers.VARINT);
    private static final DamageSource DRY_OUT = new DamageSource("dryout").setDamageBypassesArmor();
    private static final int DASH_COOLDOWN = 40;
    private int predictedDashEnd;
    private float queuedDash;
    private EntityLivingBase angerTarget;
    private int angerEnd;

    public EntityNautilus(World world) {
        super(world);
        setSize(0.875F, 0.95F);
        setScaleForAge(false);
        setPathPriority(PathNodeType.WATER, 0.0F);
        moveHelper = new SwimMovement(this);
        ObfuscationReflectionHelper.setPrivateValue(EntityLiving.class, this,
                new FFDSwimmingLookHelper(this, 2), "field_70749_g");
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(BODY_ARMOR, ItemStack.EMPTY);
        dataManager.register(DASH_END, 0);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(15.0D);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(1.0D);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(0.3D);
        getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3.0D);
    }

    @Override
    protected void initEntityAI() {
        if (canBreed()) {
            tasks.addTask(1, new EntityAIMate(this, 0.4D, EntityNautilus.class));
        }
        tasks.addTask(2, new ChargeGoal(this));
        tasks.addTask(3, new SwimGoal(this));
        tasks.addTask(4, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
        tasks.addTask(5, new EntityAILookIdle(this));
    }

    @Override
    protected PathNavigate createNavigator(World world) {
        return new SwimNavigation(this, world);
    }

    @Override
    public float getBlockPathWeight(BlockPos pos) {
        return 0.0F;
    }

    @Override
    public void setScaleForAge(boolean child) {
        setScale(child ? 0.5F : 1.0F);
    }

    @Override
    public double getMountedYOffset() {
        return isChild() ? 0.5D : 1.1375D;
    }

    @Override
    public void updatePassenger(Entity passenger) {
        if (!isPassenger(passenger)) return;
        double offset = FFDRidingAttachments.riderOffset(passenger);
        passenger.setPosition(posX, posY + getMountedYOffset() + offset, posZ);
    }

    @Override
    public float getEyeHeight() {
        return isChild() ? 0.13755F : 0.2751F;
    }

    @Override
    public boolean shouldDismountInWater(Entity rider) {
        return false;
    }

    @Override
    public boolean isPushedByWater() {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean canEatGrass() {
        return false;
    }

    @Override
    public boolean isCreatureType(EnumCreatureType type, boolean forSpawnCount) {
        return type == EnumCreatureType.WATER_CREATURE && (!forSpawnCount || !isNoDespawnRequired() && !isTame());
    }

    @Override
    protected boolean canDespawn() {
        return !isTame() && !isBeingRidden();
    }

    protected boolean canBreed() {
        return true;
    }

    @Override
    public boolean getCanSpawnHere() {
        BlockPos pos = getPosition();
        int sea = world.getSeaLevel();
        if (pos.getY() < sea - 25 || pos.getY() > sea - 5
                || world.getBlockState(pos.down()).getMaterial() != Material.WATER) {
            return false;
        }
        Block above = world.getBlockState(pos.up()).getBlock();
        return above == Blocks.WATER || above == Blocks.FLOWING_WATER;
    }

    @Override
    public boolean isNotColliding() {
        return world.getCollisionBoxes(this, getEntityBoundingBox()).isEmpty()
                && world.checkNoEntityCollision(getEntityBoundingBox(), this);
    }

    @Override
    public boolean canBeSaddled() {
        return isTame() && !isChild();
    }

    @Override
    public boolean wearsArmor() {
        return !isChild();
    }

    @Override
    public boolean isArmor(ItemStack stack) {
        return stack.getItem() instanceof ItemNautilusArmor;
    }

    public ItemStack getBodyArmor() {
        return dataManager.get(BODY_ARMOR);
    }

    @Override
    protected void updateHorseSlots() {
        super.updateHorseSlots();
        if (world.isRemote || horseChest == null) return;
        ItemStack equipped = horseChest.getStackInSlot(1);
        ItemStack armor = isArmor(equipped) ? equipped : ItemStack.EMPTY;
        dataManager.set(BODY_ARMOR, armor.copy());
        ItemNautilusArmor material = armor.isEmpty() ? null : (ItemNautilusArmor) armor.getItem();
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(material == null ? 0.0 : material.defense());
        getEntityAttribute(SharedMonsterAttributes.ARMOR_TOUGHNESS).setBaseValue(material == null ? 0.0 : material.toughness());
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE)
                .setBaseValue(0.3D + (material == null ? 0.0D : material.knockbackResistance()));
    }

    @Override
    public void onInventoryChanged(IInventory inventory) {
        boolean saddled = isHorseSaddled();
        ItemStack previous = getBodyArmor();
        updateHorseSlots();
        if (world.isRemote || ticksExisted <= 20) return;
        if (!saddled && isHorseSaddled()) {
            playSound(isInWater() ? FFDSounds.NAUTILUS_SADDLE_UNDERWATER_EQUIP : FFDSounds.NAUTILUS_SADDLE_EQUIP, 1.0F, 1.0F);
        }
        if (!ItemStack.areItemStacksEqual(previous, getBodyArmor())) {
            playSound(getBodyArmor().isEmpty() ? FFDSounds.ARMOR_UNEQUIP_NAUTILUS : FFDSounds.ARMOR_EQUIP_NAUTILUS, 1.0F, 1.0F);
        }
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        if (!getBodyArmor().isEmpty()) tag.setTag("body_armor_item", getBodyArmor().writeToNBT(new NBTTagCompound()));
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        ItemStack armor = new ItemStack(tag.getCompoundTag("body_armor_item"));
        if (isArmor(armor)) horseChest.setInventorySlotContents(1, armor);
    }

    @Override
    public boolean isBreedingItem(ItemStack stack) {
        return acceptsFood(stack, isTame() || isChild());
    }

    public EntityPlayer findTemptingPlayer() {
        return world.getClosestPlayer(posX, posY, posZ, 10.0D, entity -> entity instanceof EntityPlayer
                && !((EntityPlayer) entity).isSpectator()
                && (acceptsFood(((EntityPlayer) entity).getHeldItemMainhand(), true)
                        || acceptsFood(((EntityPlayer) entity).getHeldItemOffhand(), true)));
    }

    public static boolean acceptsFood(ItemStack stack, boolean anyFish) {
        Item item = stack.getItem();
        return isEffectiveItem(item, FFDItems.PUFFERFISH_BUCKET)
                || item == Items.FISH && stack.getMetadata() == ItemFishFood.FishType.PUFFERFISH.getMetadata()
                || anyFish && (item == Items.FISH || item == Items.COOKED_FISH || isBucketFish(item));
    }

    public static boolean isBucketFish(Item item) {
        return isEffectiveItem(item, FFDItems.COD_BUCKET)
                || isEffectiveItem(item, FFDItems.SALMON_BUCKET)
                || isEffectiveItem(item, FFDItems.PUFFERFISH_BUCKET)
                || isEffectiveItem(item, FFDItems.TROPICAL_FISH_BUCKET);
    }

    public static boolean isEffectiveItem(Item item, Item local) {
        ItemStack stack = FFDItems.effectiveStack(local);
        return !stack.isEmpty() && item == stack.getItem();
    }

    @Override
    public boolean canMateWith(EntityAnimal mate) {
        return canBreed() && mate != this && mate.getClass() == getClass() && isTame() && ((EntityNautilus) mate).isTame()
                && isInLove() && mate.isInLove();
    }

    @Override
    public EntityAgeable createChild(EntityAgeable mate) {
        EntityNautilus child = new EntityNautilus(world);
        UUID owner = getOwnerUniqueId();
        child.setOwnerUniqueId(owner);
        child.setHorseTamed(isTame());
        return child;
    }

    @Override
    public boolean processInteract(EntityPlayer player, EnumHand hand) {
        ItemStack held = player.getHeldItem(hand);
        if (!world.isRemote) enablePersistence();
        if (held.getItem() == Items.SPAWN_EGG) return canBreed() && super.processInteract(player, hand);
        if (isTame() && !isChild() && player.isSneaking()) {
            openGUI(player);
            return true;
        }
        if (isBreedingItem(held)) {
            boolean tame = !isTame() && !isChild();
            boolean heal = getHealth() < getMaxHealth();
            boolean breed = canBreed() && isTame() && !isInLove() && getGrowingAge() == 0;
            if (!tame && !heal && !breed && !isChild()) return false;
            if (!world.isRemote) {
                consumeFood(player, hand, held);
                if (tame) {
                    boolean success = rand.nextInt(3) == 0;
                    if (success) {
                        setTamedBy(player);
                        getNavigator().clearPath();
                        angerTarget = null;
                        setAttackTarget(null);
                    } else {
                        world.setEntityState(this, (byte) 6);
                    }
                } else {
                    if (heal) heal(2.0F);
                    else if (breed) setInLove(player);
                    if (isChild()) ageUp((int) (-getGrowingAge() * 0.005F), true);
                }
                playSound(eatSound(), 1.0F, 1.0F);
                FFDVibrations.emit(world, FFDVibrations.Event.EAT, getPosition(), this, null);
            }
            return true;
        }
        if (canBeSaddled()) {
            int slot = held.getItem() == Items.SADDLE ? 0 : isArmor(held) ? 1 : -1;
            if (slot >= 0 && horseChest.getStackInSlot(slot).isEmpty()) {
                if (!world.isRemote) {
                    ItemStack equipment = held.copy();
                    equipment.setCount(1);
                    horseChest.setInventorySlotContents(slot, equipment);
                    if (!player.capabilities.isCreativeMode) held.shrink(1);
                }
                return true;
            }
            if (!isBeingRidden()) {
                if (!world.isRemote) player.startRiding(this);
                return true;
            }
        }
        return false;
    }

    public static void consumeFood(EntityPlayer player, EnumHand hand, ItemStack held) {
        if (player.capabilities.isCreativeMode) return;
        boolean bucket = isBucketFish(held.getItem());
        held.shrink(1);
        if (!bucket) return;
        ItemStack empty = new ItemStack(Items.WATER_BUCKET);
        if (held.isEmpty()) {
            player.setHeldItem(hand, empty);
        } else if (!player.inventory.addItemStackToInventory(empty)) {
            player.dropItem(empty, false);
        }
    }

    @Nullable
    @Override
    public Entity getControllingPassenger() {
        Entity passenger = super.getControllingPassenger();
        return isHorseSaddled() && passenger instanceof EntityPlayer ? passenger : null;
    }

    @Override
    public boolean canBeSteered() {
        return getControllingPassenger() instanceof EntityPlayer;
    }

    @Override
    public boolean canJump() {
        return isHorseSaddled();
    }

    public int getDashCooldown() {
        int end = dataManager.get(DASH_END);
        if (world.isRemote && end == 0) end = predictedDashEnd;
        return end == 0 ? 0 : Math.max(0, end - (int) world.getTotalWorldTime());
    }

    @Override
    public void setJumpPower(int strength) {
        if (world.isRemote && canPassengerSteer() && canJump() && getDashCooldown() == 0) {
            queuedDash = strength >= 90 ? 1.0F : 0.4F + 0.4F * Math.max(0, strength) / 90.0F;
        }
    }

    @Override
    public void handleStartJump(int strength) {
        if (!world.isRemote && canBeSteered() && getDashCooldown() == 0) {
            dataManager.set(DASH_END, (int) world.getTotalWorldTime() + DASH_COOLDOWN);
            playSound(dashSound(), 1.0F, 1.0F);
            FFDVibrations.emit(world, FFDVibrations.Event.ENTITY_ACTION, getPosition(), this, null);
        }
    }

    @Override
    public void handleStopJump() {
    }

    @Override
    public void travel(float strafe, float vertical, float forward) {
        Entity controller = getControllingPassenger();
        if (controller instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) controller;
            rotationYaw += MathHelper.wrapDegrees(player.rotationYaw - rotationYaw) * 0.5F;
            rotationPitch = player.rotationPitch * 0.5F;
            rotationYawHead = renderYawOffset = rotationYaw;
            prevRotationYaw = rotationYaw;
            Vec3d input = FFDMountFlightInput.fromPlayer(player, false);
            strafe = (float) input.x;
            vertical = (float) input.y;
            forward = (float) input.z;
        }
        boolean water = isInWater();
        if (!water && controller == null) {
            super.travel(strafe, vertical, forward);
            return;
        }
        double speed = getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue();
        if (queuedDash > 0.0F && controller != null && canPassengerSteer()) {
            Vec3d thrust = controller.getLookVec().scale((water ? 1.2D : 0.5D) * queuedDash * speed);
            motionX += thrust.x;
            motionY += thrust.y;
            motionZ += thrust.z;
            predictedDashEnd = (int) world.getTotalWorldTime() + DASH_COOLDOWN;
        }
        queuedDash = 0.0F;
        if (controller == null ? !world.isRemote : canPassengerSteer()) {
            if (water) {
                moveRelative(strafe, vertical, forward, controller == null ? getAIMoveSpeed() : (float) speed * 0.0325F);
                move(MoverType.SELF, motionX, motionY, motionZ);
                motionX *= 0.9D;
                motionY *= 0.9D;
                motionZ *= 0.9D;
            } else {
                moveRelative(strafe, 0.0F, forward, (float) speed * 0.02F);
                move(MoverType.SELF, motionX, motionY, motionZ);
                if (!hasNoGravity()) motionY -= 0.08D;
                motionX *= onGround ? 0.546D : 0.91D;
                motionY *= 0.98D;
                motionZ *= onGround ? 0.546D : 0.91D;
            }
        } else if (controller != null) {
            motionX = motionY = motionZ = 0.0D;
        }
        double dx = posX - prevPosX, dy = posY - prevPosY, dz = posZ - prevPosZ;
        prevLimbSwingAmount = limbSwingAmount;
        limbSwingAmount += (Math.min(1.0F, MathHelper.sqrt(dx * dx + dy * dy + dz * dz) * 4.0F)
                - limbSwingAmount) * 0.4F;
        limbSwing += limbSwingAmount;
    }

    @Override
    public void onEntityUpdate() {
        int air = getAir();
        super.onEntityUpdate();
        if (!world.isRemote && !isAIDisabled() && isEntityAlive()) {
            if (isInWater()) {
                setAir(300);
            } else if (air <= -19) {
                setAir(0);
                attackEntityFrom(DRY_OUT, 2.0F);
            } else {
                setAir(air - 1);
            }
        }
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote) {
            if (isInWater()) spawnBubbles();
            return;
        }
        if (isTame() && !getLeashed() && !isBeingRidden()) {
            int homeRadius = !isChild() && !isHorseSaddled() ? 32 : 16;
            BlockPos pos = getPosition();
            if (!hasHome() || getMaximumHomeDistance() != homeRadius
                    || getHomePosition().distanceSq(pos) >= (homeRadius + 8) * (homeRadius + 8)) {
                setHomePosAndDistance(pos, homeRadius);
            }
        }
        if (!getPassengers().isEmpty() && getPassengers().get(0) instanceof EntityPlayer) {
            EntityPlayer rider = (EntityPlayer) getPassengers().get(0);
            if (!rider.isPotionActive(FFDPotions.BREATH_OF_THE_NAUTILUS) || world.getTotalWorldTime() % 40L == 0L) {
                rider.addPotionEffect(new PotionEffect(FFDPotions.BREATH_OF_THE_NAUTILUS, 60, 0, true, true));
            }
        }
        if (getDashCooldown() == 0 && dataManager.get(DASH_END) != 0) {
            dataManager.set(DASH_END, 0);
            playSound(dashReadySound(), 1.0F, 1.0F);
        }
    }

    public void spawnBubbles() {
        double speed = Math.sqrt(motionX * motionX + motionY * motionY + motionZ * motionZ);
        if (rand.nextFloat() >= MathHelper.clamp(speed * 2.0D, 0.15D, 1.0D)) return;
        Vec3d facing = getVectorForRotation(MathHelper.clamp(rotationPitch, -10.0F, 10.0F), rotationYaw);
        double spread = rand.nextDouble() * 0.8D * (1.0D + speed);
        world.spawnParticle(EnumParticleTypes.WATER_BUBBLE,
                posX - facing.x * 1.1D, posY - facing.y + 0.25D, posZ - facing.z * 1.1D,
                (rand.nextFloat() - 0.5D) * spread, (rand.nextFloat() - 0.5D) * spread,
                (rand.nextFloat() - 0.5D) * spread);
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.block.Block block) {
    }

    @Override
    protected SoundEvent getAmbientSound() {
        if (isChild()) return isInWater() ? FFDSounds.BABY_NAUTILUS_AMBIENT : FFDSounds.BABY_NAUTILUS_AMBIENT_LAND;
        return isInWater() ? FFDSounds.NAUTILUS_AMBIENT : FFDSounds.NAUTILUS_AMBIENT_LAND;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        if (isChild()) return isInWater() ? FFDSounds.BABY_NAUTILUS_HURT : FFDSounds.BABY_NAUTILUS_HURT_LAND;
        return isInWater() ? FFDSounds.NAUTILUS_HURT : FFDSounds.NAUTILUS_HURT_LAND;
    }

    @Override
    protected SoundEvent getDeathSound() {
        if (isChild()) return isInWater() ? FFDSounds.BABY_NAUTILUS_DEATH : FFDSounds.BABY_NAUTILUS_DEATH_LAND;
        return isInWater() ? FFDSounds.NAUTILUS_DEATH : FFDSounds.NAUTILUS_DEATH_LAND;
    }

    @Override
    protected SoundEvent getSwimSound() {
        return isChild() ? FFDSounds.BABY_NAUTILUS_SWIM : FFDSounds.NAUTILUS_SWIM;
    }

    protected SoundEvent eatSound() {
        return isChild() ? FFDSounds.BABY_NAUTILUS_EAT : FFDSounds.NAUTILUS_EAT;
    }

    protected SoundEvent dashSound() {
        return isInWater() ? FFDSounds.NAUTILUS_DASH : FFDSounds.NAUTILUS_DASH_LAND;
    }

    protected SoundEvent dashReadySound() {
        return isInWater() ? FFDSounds.NAUTILUS_DASH_READY : FFDSounds.NAUTILUS_DASH_READY_LAND;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float damage) {
        if (!super.attackEntityFrom(source, damage)) return false;
        Entity attacker = source.getTrueSource();
        if (!world.isRemote && attacker instanceof EntityLivingBase && canChargeTarget((EntityLivingBase) attacker)) {
            angerTarget = (EntityLivingBase) attacker;
            angerEnd = ticksExisted + 400;
        }
        return true;
    }

    @Override
    public boolean canBeLeashedTo(EntityPlayer player) {
        return getAttackTarget() == null && (angerTarget == null || ticksExisted >= angerEnd)
                && getPassengers().stream().noneMatch(entity -> entity instanceof net.minecraft.entity.EntityLiving)
                && super.canBeLeashedTo(player);
    }

    public boolean canChargeTarget(EntityLivingBase target) {
        return target.isEntityAlive() && target != this && !getPassengers().contains(target)
                && !isOnSameTeam(target) && world.getWorldBorder().contains(target.getPosition())
                && (!(target instanceof EntityPlayer) || !((EntityPlayer) target).capabilities.disableDamage)
                && (!(target instanceof net.minecraft.entity.item.EntityArmorStand)
                    || world.getGameRules().getBoolean("mobGriefing"));
    }

    protected float chargeSpeed() {
        return 0.6F;
    }

    @Override
    protected ResourceLocation getLootTable() {
        return LOOT;
    }

    private static final class ChargeGoal extends EntityAIBase {
        private final EntityNautilus nautilus;
        private EntityLivingBase target;
        private Vec3d origin;
        private Vec3d velocity;
        private int chargeEnd;
        private int huntEnd = -1;

        private ChargeGoal(EntityNautilus nautilus) {
            this.nautilus = nautilus;
            setMutexBits(3);
        }

        @Override
        public boolean shouldExecute() {
            if (huntEnd < 0) huntEnd = nautilus.ticksExisted + 2400 + nautilus.rand.nextInt(1201);
            if (nautilus.isTame() || nautilus.isChild() || !nautilus.isInWater()
                    || nautilus.isInLove() || nautilus.ticksExisted < chargeEnd
                    || nautilus.findTemptingPlayer() != null) return false;
            if (nautilus.angerTarget != null && nautilus.ticksExisted < nautilus.angerEnd
                    && inChargeRange(nautilus.angerTarget)) {
                target = nautilus.angerTarget;
                return true;
            }
            if (nautilus.ticksExisted < huntEnd) return false;
            huntEnd = nautilus.ticksExisted + 2400 + nautilus.rand.nextInt(1201);
            if (nautilus.rand.nextFloat() < 0.5F) return false;
            double distance = 121.0D;
            target = null;
            for (EntityPufferfish fish : nautilus.world.getEntitiesWithinAABB(EntityPufferfish.class,
                    nautilus.getEntityBoundingBox().grow(11.0D))) {
                double candidateDistance = nautilus.getDistanceSq(fish);
                if (candidateDistance >= distance || !fish.isInWater() || !inChargeRange(fish)) continue;
                distance = candidateDistance;
                target = fish;
            }
            return target != null;
        }

        public boolean inChargeRange(EntityLivingBase candidate) {
            return candidate.isInWater() && nautilus.getDistanceSq(candidate) < 121.0D && nautilus.canChargeTarget(candidate)
                    && nautilus.getEntitySenses().canSee(candidate);
        }

        @Override
        public void startExecuting() {
            origin = nautilus.getPositionVector();
            velocity = target.getPositionVector().subtract(origin).normalize().scale(nautilus.chargeSpeed());
            nautilus.setAttackTarget(target);
            nautilus.getNavigator().clearPath();
            nautilus.playSound(nautilus.dashSound(), 1.0F, 1.0F);
        }

        @Override
        public boolean shouldContinueExecuting() {
            return target != null && !nautilus.isTame() && nautilus.getPositionVector().squareDistanceTo(origin) < 144.0D
                    && inChargeRange(target) && nautilus.findTemptingPlayer() == null;
        }

        @Override
        public void updateTask() {
            nautilus.getLookHelper().setLookPositionWithEntity(target, 360.0F, 360.0F);
            nautilus.motionX = velocity.x;
            nautilus.motionY = velocity.y;
            nautilus.motionZ = velocity.z;
            for (EntityLivingBase hit : nautilus.world.getEntitiesWithinAABB(EntityLivingBase.class,
                    nautilus.getEntityBoundingBox(), nautilus::canChargeTarget)) {
                float damage = (float) nautilus.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue();
                hit.attackEntityFrom(DamageSource.causeMobDamage(nautilus), damage);
                PotionEffect speed = nautilus.getActivePotionEffect(MobEffects.SPEED);
                PotionEffect slow = nautilus.getActivePotionEffect(MobEffects.SLOWNESS);
                float modifier = 0.25F * ((speed == null ? 0 : speed.getAmplifier() + 1)
                        - (slow == null ? 0 : slow.getAmplifier() + 1));
                float force = MathHelper.clamp(nautilus.chargeSpeed() * (float) nautilus
                        .getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue(), 0.2F, 2.0F);
                hit.knockBack(nautilus, (force + modifier) * 2.0F, -velocity.x, -velocity.z);
                resetTask();
                break;
            }
        }

        @Override
        public void resetTask() {
            if (target == null) return;
            chargeEnd = nautilus.ticksExisted + 80;
            target = null;
            nautilus.setAttackTarget(null);
        }
    }

    private static final class SwimNavigation extends PathNavigateSwimmer {
        private SwimNavigation(EntityNautilus nautilus, World world) {
            super(nautilus, world);
        }

        @Override
        protected PathFinder getPathFinder() {
            NautilusSwimPathFinder finder = new NautilusSwimPathFinder();
            nodeProcessor = finder.nodes();
            return finder;
        }

        @Override
        protected void pathFollow() {
            Path path = getPath();
            int index = path.getCurrentPathIndex();
            Vec3d point = waypoint(path.getPathPointFromIndex(index));
            float horizontal = entity.width > 0.75F ? entity.width * 0.5F : 0.75F - entity.width * 0.5F;
            Vec3d position = getEntityPosition();
            boolean reached = Math.abs(entity.posX - point.x) < horizontal
                    && Math.abs(entity.posY - point.y) < 0.5D
                    && Math.abs(entity.posZ - point.z) < horizontal;
            if (reached || index + 1 < path.getCurrentPathLength()
                    && canAdvance(position, point, waypoint(path.getPathPointFromIndex(index + 1)))) {
                path.incrementPathIndex();
            }
            checkForStuck(position);
        }

        public static Vec3d waypoint(PathPoint point) {
            return new Vec3d(point.x + 0.5D, point.y, point.z + 0.5D);
        }

        public boolean canAdvance(Vec3d position, Vec3d point, Vec3d next) {
            Vec3d heading = point.subtract(position);
            double distance = heading.lengthSquared();
            if (distance >= 4.0D) return false;
            if (isDirectPathBetweenPoints(position, point, 0, 0, 0)) return true;
            Vec3d nextHeading = next.subtract(position);
            return (nextHeading.lengthSquared() < distance || distance < 0.5D)
                    && heading.dotProduct(nextHeading) < 0.0D;
        }
    }

    private static final class SwimMovement extends EntityMoveHelper {
        private final EntityNautilus nautilus;

        private SwimMovement(EntityNautilus nautilus) {
            super(nautilus);
            this.nautilus = nautilus;
        }

        @Override
        public void onUpdateMoveHelper() {
            boolean steered = nautilus.getControllingPassenger() != null;
            if (!steered && nautilus.isInWater()) nautilus.motionY += 0.005D;
            if (steered || action != Action.MOVE_TO || nautilus.getNavigator().noPath()) {
                nautilus.setAIMoveSpeed(0.0F);
                nautilus.setMoveStrafing(0.0F);
                nautilus.setMoveVertical(0.0F);
                nautilus.setMoveForward(0.0F);
                return;
            }
            double dx = posX - nautilus.posX, dy = posY - nautilus.posY, dz = posZ - nautilus.posZ;
            if (dx * dx + dy * dy + dz * dz < 2.5E-7D) {
                nautilus.setMoveForward(0.0F);
                return;
            }
            float yaw = (float) (MathHelper.atan2(dz, dx) * 57.2957763671875D) - 90.0F;
            nautilus.rotationYaw = limitAngle(nautilus.rotationYaw, yaw, 10.0F);
            nautilus.rotationYawHead = nautilus.renderYawOffset = nautilus.rotationYaw;
            if (!nautilus.isInWater()) {
                nautilus.setAIMoveSpeed(0.0F);
                nautilus.setMoveForward(0.0F);
                nautilus.setMoveVertical(0.0F);
                return;
            }
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            if (Math.abs(dy) > 1.0E-5D || horizontal > 1.0E-5D) {
                float pitch = -(float) (MathHelper.atan2(dy, horizontal) * 57.2957763671875D);
                float change = MathHelper.wrapDegrees(MathHelper.clamp(pitch, -85.0F, 85.0F) - nautilus.rotationPitch);
                nautilus.rotationPitch += MathHelper.clamp(change, -5.0F, 5.0F);
            }
            float pace = (float) (speed * nautilus.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue());
            nautilus.setAIMoveSpeed(pace * 0.011F);
            float radians = nautilus.rotationPitch * ((float) Math.PI / 180.0F);
            nautilus.setMoveForward(MathHelper.cos(radians) * pace / 0.98F);
            nautilus.setMoveVertical(-MathHelper.sin(radians) * pace);
        }
    }

    private static final class SwimGoal extends EntityAIBase {
        private static final int[][] SWIM_RANGES = {{1, 1}, {3, 3}, {5, 5}, {6, 5}, {7, 7}, {10, 7}};
        private final EntityNautilus nautilus;
        private EntityPlayer temptingPlayer;
        private Vec3d destination;

        private SwimGoal(EntityNautilus nautilus) {
            this.nautilus = nautilus;
            setMutexBits(3);
        }

        @Override
        public boolean shouldExecute() {
            if (nautilus.getControllingPassenger() != null) return false;
            temptingPlayer = nautilus.findTemptingPlayer();
            if (temptingPlayer != null) return true;
            if (!nautilus.isInWater()) return false;
            destination = findSwimDestination();
            return destination != null;
        }

        public Vec3d findSwimDestination() {
            Vec3d origin = nautilus.getPositionVector();
            Vec3d target = null;
            for (int[] range : SWIM_RANGES) {
                Vec3d candidate;
                if (target == null) {
                    candidate = RandomPositionGenerator.findRandomTarget(nautilus, range[0], range[1]);
                    for (int retry = 0; candidate != null && !isWater(candidate) && retry < 10; retry++) {
                        candidate = RandomPositionGenerator.findRandomTarget(nautilus, range[0], range[1]);
                    }
                    if (candidate != null) {
                        BlockPos block = new BlockPos(candidate);
                        candidate = new Vec3d(block.getX() + 0.5D, block.getY(), block.getZ() + 0.5D);
                    }
                } else {
                    Vec3d facing = target.subtract(origin).normalize();
                    candidate = origin.addVector(facing.x * range[0], facing.y * range[1], facing.z * range[0]);
                }
                if (candidate == null || !isWater(candidate)
                        || !nautilus.isWithinHomeDistanceFromPosition(new BlockPos(candidate))) break;
                target = candidate;
            }
            return target;
        }

        public boolean isWater(Vec3d position) {
            BlockPos block = new BlockPos(position);
            return nautilus.world.isBlockLoaded(block)
                    && nautilus.world.getBlockState(block).getMaterial() == Material.WATER;
        }

        @Override
        public void startExecuting() {
            if (temptingPlayer != null) {
                followPlayer();
            } else {
                nautilus.getNavigator().tryMoveToXYZ(destination.x, destination.y, destination.z, 1.0D);
            }
        }

        @Override
        public boolean shouldContinueExecuting() {
            if (nautilus.getControllingPassenger() != null) return false;
            EntityPlayer next = nautilus.findTemptingPlayer();
            if (temptingPlayer != null && next == null) return false;
            temptingPlayer = next;
            return temptingPlayer != null || !nautilus.getNavigator().noPath();
        }

        @Override
        public void updateTask() {
            if (temptingPlayer != null && nautilus.ticksExisted % 10 == 0) followPlayer();
        }

        @Override
        public void resetTask() {
            nautilus.getNavigator().clearPath();
            temptingPlayer = null;
        }

        public void followPlayer() {
            nautilus.getLookHelper().setLookPositionWithEntity(temptingPlayer, 45.0F, 90.0F);
            double stopDistance = nautilus.isChild() ? 2.5D : 3.5D;
            if (nautilus.getDistanceSq(temptingPlayer) < stopDistance * stopDistance) {
                nautilus.getNavigator().clearPath();
            } else {
                nautilus.getNavigator().tryMoveToEntityLiving(temptingPlayer,
                        nautilus instanceof EntityZombieNautilus ? 0.9D : 1.3D);
            }
        }
    }
}
