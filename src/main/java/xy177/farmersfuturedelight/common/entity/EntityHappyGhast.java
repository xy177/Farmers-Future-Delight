package xy177.farmersfuturedelight.common.entity;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EntityTracker;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityLookHelper;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityFlying;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathFinder;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateFlying;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.core.FFDGameplayHooks;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class EntityHappyGhast extends EntityAnimal implements EntityFlying {
    private static final DataParameter<ItemStack> HARNESS = EntityDataManager.createKey(
            EntityHappyGhast.class, DataSerializers.ITEM_STACK);
    private static final DataParameter<Boolean> STILL = EntityDataManager.createKey(
            EntityHappyGhast.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> CARRYING = EntityDataManager.createKey(
            EntityHappyGhast.class, DataSerializers.BOOLEAN);
    private static final double[] SEAT_X = { 0, -1.7, 0, 1.7 };
    private static final double[] SEAT_Z = { 1.7, 0, -1.7, 0 };
    private final AdultLook adultLook = new AdultLook();
    private int stillTicks;
    private int carryingTicks;
    private int ghastlingPanicTicks;

    public EntityHappyGhast(World world) {
        super(world);
        setNoGravity(true);
        moveHelper = new AdultFlight();
        setSize(4.0F, 4.0F);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(HARNESS, ItemStack.EMPTY);
        dataManager.register(STILL, false);
        dataManager.register(CARRYING, false);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getAttributeMap().registerAttribute(SharedMonsterAttributes.FLYING_SPEED).setBaseValue(0.05D);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.05D);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20.0D);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(16.0D);
    }

    @Override
    protected PathNavigate createNavigator(World world) {
        PathNavigateFlying navigation = new PathNavigateFlying(this, world);
        navigation.setCanFloat(true);
        navigation.setCanOpenDoors(false);
        return navigation;
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(3, new FloatGoal());
        tasks.addTask(4, new AdultTemptGoal());
        tasks.addTask(5, new AdultWanderGoal());
        tasks.addTask(4, new GhastlingFlyGoal());
    }

    @Override
    public void setScaleForAge(boolean baby) {
        setScale(baby ? 0.2375F : 1.0F);
        if (baby && !(moveHelper instanceof GhastlingFlight)) {
            navigator.clearPath();
            navigator = new GhastlingNavigation(world);
            moveHelper = new GhastlingFlight();
            stillTicks = 0;
            if (!world.isRemote) dataManager.set(STILL, false);
        } else if (!baby && !(moveHelper instanceof AdultFlight)) {
            navigator.clearPath();
            navigator = createNavigator(world);
            moveHelper = new AdultFlight();
        }
    }

    @Override
    public float getEyeHeight() {
        return isChild() ? 0.46875F : 2.6F;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return isChild();
    }

    @Override
    public void fall(float distance, float multiplier) {
    }

    @Override
    protected void updateFallState(double distance, boolean grounded, IBlockState state, BlockPos pos) {
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.block.Block block) {
    }

    @Override
    public boolean isBreedingItem(ItemStack stack) {
        return isChild() && stack.getItem() == Items.SNOWBALL;
    }

    @Override
    public boolean canMateWith(EntityAnimal mate) {
        return false;
    }

    @Override
    public EntityAgeable createChild(EntityAgeable mate) {
        return new EntityHappyGhast(world);
    }

    public ItemStack getHarness() {
        return dataManager.get(HARNESS);
    }

    public boolean isCarrying() {
        return dataManager.get(CARRYING);
    }

    void refreshCarrying() {
        carryingTicks = 5;
    }

    public boolean tryEquipHarness(ItemStack stack) {
        if (isChild() || !isEntityAlive() || !getHarness().isEmpty() || !isHarness(stack)) return false;
        if (!world.isRemote) {
            ItemStack harness = stack.copy();
            harness.setCount(1);
            dataManager.set(HARNESS, harness);
            playSound(FFDSounds.HAPPY_GHAST_EQUIP, 1.0F, 1.0F);
        }
        return true;
    }

    public static boolean isHarness(ItemStack stack) {
        for (net.minecraft.item.Item harness : FFDItems.HARNESSES) {
            if (stack.getItem() == harness) return true;
        }
        return false;
    }

    @Override
    public boolean processInteract(EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (tryEquipHarness(stack)) {
            if (!world.isRemote && !player.capabilities.isCreativeMode) stack.shrink(1);
            return true;
        }
        if (!isChild() && !getHarness().isEmpty()) {
            if (stack.getItem() == Items.SHEARS && !player.isSneaking() && !isBeingRidden()
                    && FFDMountEquipment.canShear(player, getHarness())) {
                if (!world.isRemote) {
                    ItemStack removed = getHarness();
                    dataManager.set(HARNESS, ItemStack.EMPTY);
                    FFDMountEquipment.finishShearing(this, player, stack, removed, FFDSounds.HAPPY_GHAST_UNEQUIP);
                }
                return true;
            }
            if (!player.isSneaking() && stack.getItem() != Items.SPAWN_EGG && canFitPassenger(player)) {
                if (!world.isRemote) player.startRiding(this);
                return true;
            }
        }
        return super.processInteract(player, hand);
    }

    @Override
    protected boolean canFitPassenger(Entity passenger) {
        return getPassengers().size() < 4;
    }

    @Nullable
    @Override
    public Entity getControllingPassenger() {
        List<Entity> passengers = getPassengers();
        if (getHarness().isEmpty() || dataManager.get(STILL) || passengers.isEmpty()) return null;
        Entity first = passengers.get(0);
        return first instanceof EntityPlayer ? first : null;
    }

    @Override
    public boolean canBeSteered() {
        return getControllingPassenger() != null;
    }

    @Override
    protected void addPassenger(Entity passenger) {
        if (!isBeingRidden()) playSound(FFDSounds.HAPPY_GHAST_GOGGLES_DOWN, 1.0F, 1.0F);
        super.addPassenger(passenger);
        if (!world.isRemote) {
            stillTicks = hasPlayerAbove() ? Math.min(stillTicks, 10) : 0;
            dataManager.set(STILL, stillTicks > 0);
            navigator.clearPath();
        }
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!world.isRemote) {
            stillTicks = 10;
            dataManager.set(STILL, true);
        }
        if (!isBeingRidden()) {
            detachHome();
            playSound(FFDSounds.HAPPY_GHAST_GOGGLES_UP, 1.0F, 1.0F);
        }
    }

    @Override
    public void updatePassenger(Entity passenger) {
        int seat = getPassengers().indexOf(passenger);
        if (seat < 0 || seat >= SEAT_X.length) return;
        float angle = rotationYaw * 0.017453292F;
        double x = SEAT_X[seat];
        double z = SEAT_Z[seat];
        passenger.setPosition(posX + x * MathHelper.cos(angle) - z * MathHelper.sin(angle),
                posY + height + FFDRidingAttachments.riderOffset(passenger),
                posZ + x * MathHelper.sin(angle) + z * MathHelper.cos(angle));
    }

    public boolean hasPlayerAbove() {
        AxisAlignedBB bounds = getEntityBoundingBox();
        AxisAlignedBB area = new AxisAlignedBB(bounds.minX - 1, trackedRoofY(bounds) - 1.0E-5F, bounds.minZ - 1,
                bounds.maxX + 1, bounds.maxY + height / 2, bounds.maxZ + 1);
        for (EntityPlayer player : world.playerEntities) {
            if (player.isSpectator()) continue;
            Entity vehicle = player.getLowestRidingEntity();
            if (!(vehicle instanceof EntityHappyGhast) && area.contains(vehicle.getPositionVector())) return true;
        }
        return false;
    }

    @Nullable
    @Override
    public AxisAlignedBB getCollisionBoundingBox() {
        return isChild() ? null : getEntityBoundingBox();
    }

    @Nullable
    public static AxisAlignedBB collisionBounds(Entity target, Entity mover) {
        if (target instanceof EntityHappyGhast) {
            EntityHappyGhast ghast = (EntityHappyGhast) target;
            if (!ghast.collidesWith(mover)) return null;
            AxisAlignedBB bounds = ghast.getEntityBoundingBox();
            if (mover instanceof EntityPlayer) {
                double feetY = mover.getEntityBoundingBox().minY;
                double roofY = trackedRoofY(bounds);
                if (feetY >= roofY && feetY < bounds.maxY) {
                    return new AxisAlignedBB(bounds.minX, bounds.minY, bounds.minZ, bounds.maxX, roofY, bounds.maxZ);
                }
            }
        }
        return target.getCollisionBoundingBox();
    }

    @Nullable
    public static AxisAlignedBB moverCollisionBounds(Entity mover, Entity target) {
        if (target instanceof EntityHappyGhast && !((EntityHappyGhast) target).collidesWith(mover)) return null;
        return mover.getCollisionBox(target);
    }

    public boolean collidesWith(Entity mover) {
        if (isChild() || !isEntityAlive()) return false;
        return world.isRemote && mover instanceof EntityPlayer && mover.posY >= trackedRoofY(getEntityBoundingBox())
                || isBeingRidden() && mover instanceof EntityHappyGhast
                || dataManager.get(STILL);
    }

    public static double trackedRoofY(AxisAlignedBB bounds) {
        return EntityTracker.getPositionLong(bounds.maxY) / 4096.0D;
    }

    public static boolean hasPlayerSupport(boolean blockSupport, EntityPlayer player) {
        if (blockSupport) return true;
        AxisAlignedBB feet = player.getEntityBoundingBox();
        AxisAlignedBB floor = new AxisAlignedBB(feet.minX, feet.minY - 0.001D, feet.minZ,
                feet.maxX, feet.minY + 0.001D, feet.maxZ);
        for (EntityHappyGhast ghast : player.world.getEntitiesWithinAABB(EntityHappyGhast.class, floor)) {
            if (!ghast.isChild() && ghast.isEntityAlive()
                    && Math.abs(trackedRoofY(ghast.getEntityBoundingBox()) - feet.minY) <= 0.001D) return true;
        }
        return false;
    }

    public static boolean isFlyingMount(Entity mount) {
        return mount instanceof EntityHappyGhast && mount.isEntityAlive() && !((EntityHappyGhast) mount).isChild();
    }

    public static boolean hasVehicleSupport(boolean blockSupport, EntityPlayer player) {
        return blockSupport || isFlyingMount(player.getLowestRidingEntity());
    }

    public static boolean dismountOnRoof(EntityLivingBase passenger, Entity mount) {
        if (!isFlyingMount(mount)) return false;
        passenger.setPositionAndUpdate(mount.posX, mount.getEntityBoundingBox().maxY, mount.posZ);
        return true;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!world.isRemote) {
            if (carryingTicks > 0) carryingTicks--;
            dataManager.set(CARRYING, carryingTicks > 0);
        }
    }

    @Override
    public void onLivingUpdate() {
        if (!world.isRemote) {
            if (ghastlingPanicTicks > 0) ghastlingPanicTicks--;
            if (stillTicks > 0 && ticksExisted > 60) stillTicks--;
            if (!isChild() && hasPlayerAbove()) stillTicks = 10;
            dataManager.set(STILL, stillTicks > 0);
            if (!isBeingRidden() && !getLeashed()) checkHome();
            BlockPos position = getPosition();
            float clouds = FFDGameplayHooks.adjustCloudHeight(world.getWorldType().getCloudHeight(), world);
            boolean inClouds = world.provider.hasSkyLight() && posY + height >= clouds && posY <= clouds + 4;
            int interval = inClouds || world.isRainingAt(position) ? 20 : 600;
            if (isEntityAlive() && getHealth() < getMaxHealth() && ticksExisted % interval == 0) heal(1);
        }
        super.onLivingUpdate();
        if (!world.isRemote && !isChild() && !isAIDisabled()) adultLook.onUpdateLook();
    }

    public static boolean causesGhastlingPanic(DamageSource source) {
        if (source.isFireDamage() || source.isExplosion() || source.isProjectile()) return true;
        switch (source.getDamageType()) {
            case "cactus":
            case "freeze":
            case "lightningBolt":
            case "player":
            case "mob":
            case "thrown":
            case "fireworks":
            case "dragonBreath":
            case "magic":
            case "indirectMagic":
            case "spear":
            case "mace_smash":
            case "bee_sting":
            case "sonic_boom":
            case "wither":
            case "witherSkull":
                return true;
            default:
                return false;
        }
    }

    public int homeRadius() {
        return !isChild() && getHarness().isEmpty() ? 64 : 32;
    }

    public void checkHome() {
        int radius = homeRadius();
        BlockPos pos = getPosition();
        if (!hasHome() || getMaximumHomeDistance() != radius
                || getHomePosition().distanceSq(pos) >= (radius + 16) * (radius + 16)) {
            setHomePosAndDistance(pos, radius);
        }
    }

    @Override
    public void travel(float strafe, float vertical, float forward) {
        if (dataManager.get(STILL)) {
            motionX = motionY = motionZ = 0;
            return;
        }
        double flyingSpeed = getEntityAttribute(SharedMonsterAttributes.FLYING_SPEED).getAttributeValue();
        Vec3d input = new Vec3d(strafe, vertical, forward);
        Entity controller = getControllingPassenger();
        if (controller instanceof EntityPlayer) {
            EntityPlayer rider = (EntityPlayer) controller;
            rotationYaw += MathHelper.wrapDegrees(rider.rotationYaw - rotationYaw) * 0.08F;
            rotationPitch = rider.rotationPitch * 0.5F;
            prevRotationYaw = renderYawOffset = rotationYawHead = rotationYaw;
            if (!canPassengerSteer()) {
                motionX = motionY = motionZ = 0;
                return;
            }
            input = riddenInput(rider, flyingSpeed);
        } else if (world.isRemote || isBeingRidden()) {
            return;
        }
        double lengthSquared = input.lengthSquared();
        if (lengthSquared >= 1.0E-7D) {
            float acceleration = (float) flyingSpeed * 5.0F / 3.0F;
            double scale = lengthSquared > 1.0D ? acceleration / Math.sqrt(lengthSquared) : acceleration;
            Vec3d movement = FFDLeashes.rotateAttachment(input.scale(scale), -rotationYaw * 0.017453292F);
            motionX += movement.x;
            motionY += movement.y;
            motionZ += movement.z;
        }
        float drag = isInWater() ? 0.8F : isInLava() ? 0.5F : 0.91F;
        move(MoverType.SELF, motionX, motionY, motionZ);
        motionX *= drag;
        motionY *= drag;
        motionZ *= drag;
    }

    @Nullable
    public static double[] clipGhastlingHorizontalMovement(Entity entity, List<AxisAlignedBB> collisions,
                                                           double x, double z) {
        if (x == 0.0D || Math.abs(x) >= Math.abs(z) || collisions.isEmpty()
                || !(entity instanceof EntityHappyGhast) || !((EntityHappyGhast) entity).isChild()) {
            return null;
        }
        AxisAlignedBB box = entity.getEntityBoundingBox();
        for (AxisAlignedBB collision : collisions) {
            z = collision.calculateZOffset(box, z);
        }
        box = box.offset(0.0D, 0.0D, z);
        for (AxisAlignedBB collision : collisions) {
            x = collision.calculateXOffset(box, x);
        }
        entity.setEntityBoundingBox(box.offset(x, 0.0D, 0.0D));
        return new double[] {x, z};
    }

    public static Vec3d riddenInput(EntityPlayer rider, double flyingSpeed) {
        return FFDMountFlightInput.fromPlayer(rider, FarmerFutureDelight.proxy.isRiderJumping(rider))
                .scale((double) 3.9F * flyingSpeed);
    }

    @Override
    public int getTalkInterval() {
        return super.getTalkInterval() * (isBeingRidden() ? 6 : 1);
    }

    @Override
    protected float getSoundVolume() {
        return isChild() ? 1.0F : 4.0F;
    }

    @Override
    protected float getSoundPitch() {
        return 1.0F;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return isChild() ? FFDSounds.GHASTLING_AMBIENT : FFDSounds.HAPPY_GHAST_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return isChild() ? FFDSounds.GHASTLING_HURT : FFDSounds.HAPPY_GHAST_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return isChild() ? FFDSounds.GHASTLING_DEATH : FFDSounds.HAPPY_GHAST_DEATH;
    }

    @Override
    protected void dropEquipment(boolean hit, int looting) {
        super.dropEquipment(hit, looting);
        if (!getHarness().isEmpty()) entityDropItem(getHarness(), 0);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        if (!getHarness().isEmpty()) tag.setTag("Harness", getHarness().writeToNBT(new NBTTagCompound()));
        tag.setInteger("StillTicks", stillTicks);
        if (hasHome()) tag.setLong("GhastHome", getHomePosition().toLong());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        ItemStack harness = new ItemStack(tag.getCompoundTag("Harness"));
        if (isHarness(harness)) dataManager.set(HARNESS, harness);
        stillTicks = tag.getInteger("StillTicks");
        dataManager.set(STILL, stillTicks > 0);
        if (tag.hasKey("GhastHome", 99)) {
            setHomePosAndDistance(BlockPos.fromLong(tag.getLong("GhastHome")), homeRadius());
        }
    }

    public boolean canFlyOnOwn() {
        return !isBeingRidden() && !dataManager.get(STILL);
    }

    public boolean tempting(EntityPlayer player) {
        ItemStack main = player.getHeldItemMainhand();
        ItemStack off = player.getHeldItemOffhand();
        return main.getItem() == Items.SNOWBALL || off.getItem() == Items.SNOWBALL
                || !isChild() && getHarness().isEmpty() && (isHarness(main) || isHarness(off));
    }

    private final class AdultLook extends EntityLookHelper {
        private int lookTicks;

        private AdultLook() {
            super(EntityHappyGhast.this);
        }

        @Override
        public void setLookPosition(double x, double y, double z, float yaw, float pitch) {
            super.setLookPosition(x, y, z, yaw, pitch);
            lookTicks = 2;
        }

        @Override
        public void onUpdateLook() {
            if (dataManager.get(STILL)) {
                rotationYawHead = rotationYaw = Math.round(rotationYaw / 90.0F) * 90.0F;
            } else if (!isBeingRidden()) {
                if (lookTicks > 0) {
                    lookTicks--;
                    rotationYaw = -(float) MathHelper.atan2(getLookPosX() - posX, getLookPosZ() - posZ) * 57.295776F;
                    rotationYawHead = rotationYaw;
                } else {
                    rotationYaw = -(float) MathHelper.atan2(motionX, motionZ) * 57.295776F;
                }
                renderYawOffset = rotationYaw;
            }
        }
    }

    private final class FloatGoal extends EntityAIBase {
        private FloatGoal() {
            setMutexBits(4);
        }

        @Override
        public boolean shouldExecute() {
            return canFlyOnOwn() && (isInWater() || isInLava());
        }

        @Override
        public void updateTask() {
            if (rand.nextFloat() < 0.8F) getJumpHelper().setJumping();
        }
    }

    private final class AdultFlight extends EntityMoveHelper {
        private int floatDuration;

        private AdultFlight() {
            super(EntityHappyGhast.this);
        }

        @Override
        public void onUpdateMoveHelper() {
            if (!canFlyOnOwn()) {
                action = Action.WAIT;
                return;
            }
            if (action != Action.MOVE_TO || floatDuration-- > 0) return;
            floatDuration += rand.nextInt(5) + 2;
            Vec3d delta = new Vec3d(getX(), getY(), getZ()).subtract(getPositionVector());
            if (!canReach(delta)) {
                action = Action.WAIT;
                return;
            }
            Vec3d velocity = delta.normalize().scale(
                    getEntityAttribute(SharedMonsterAttributes.FLYING_SPEED).getAttributeValue() * 5.0D / 3.0D);
            motionX += velocity.x;
            motionY += velocity.y;
            motionZ += velocity.z;
        }

        public boolean canReach(Vec3d delta) {
            AxisAlignedBB start = getEntityBoundingBox();
            AxisAlignedBB landing = start.offset(delta.x, delta.y, delta.z).grow(1.0D);
            if (!world.isAreaLoaded(new BlockPos(landing.minX, landing.minY, landing.minZ),
                    new BlockPos(landing.maxX, landing.maxY, landing.maxZ)) || world.collidesWithAnyBlock(landing)) return false;
            for (BlockPos pos : blocksIn(landing)) {
                IBlockState state = world.getBlockState(pos);
                if (avoids(state) || state.getMaterial().isLiquid()) return false;
            }
            AxisAlignedBB sweep = start.expand(delta.x, delta.y, delta.z);
            Vec3d from = getPositionVector().addVector(0.0D, height * 0.5D, 0.0D);
            Vec3d to = from.add(delta);
            for (AxisAlignedBB collision : world.getCollisionBoxes(null, sweep)) {
                if (!collision.intersects(start) && sweptIntersection(collision, from, to)) return false;
            }
            for (BlockPos pos : blocksIn(sweep)) {
                AxisAlignedBB blockBox = new AxisAlignedBB(pos);
                if (start.intersects(blockBox)) continue;
                IBlockState state = world.getBlockState(pos);
                Material material = state.getMaterial();
                if ((avoids(state) || material == Material.WATER && !isInWater() || material == Material.LAVA && !isInLava())
                        && sweptIntersection(blockBox, from, to)) return false;
            }
            return true;
        }

        public Iterable<BlockPos.MutableBlockPos> blocksIn(AxisAlignedBB box) {
            return BlockPos.getAllInBoxMutable(new BlockPos(box.minX, box.minY, box.minZ),
                    new BlockPos(Math.nextDown(box.maxX), Math.nextDown(box.maxY), Math.nextDown(box.maxZ)));
        }

        public boolean sweptIntersection(AxisAlignedBB box, Vec3d from, Vec3d to) {
            AxisAlignedBB expanded = box.grow(width * 0.5D, height * 0.5D, width * 0.5D);
            return expanded.contains(to) || expanded.calculateIntercept(from, to) != null;
        }

        public boolean avoids(IBlockState state) {
            Block block = state.getBlock();
            return block == Blocks.CACTUS || block == Blocks.MAGMA || block == Blocks.FIRE
                    || block == FFDBlocks.SWEET_BERRY_BUSH || block == FFDBlocks.WITHER_ROSE
                    || block == FFDBlocks.POINTED_DRIPSTONE || block == FFDBlocks.DRIPSTONE_BLOCK;
        }
    }

    private final class AdultTemptGoal extends EntityAIBase {
        private EntityPlayer player;
        private int cooldown;

        private AdultTemptGoal() {
            setMutexBits(3);
        }

        @Override
        public boolean shouldExecute() {
            if (isChild() || !canFlyOnOwn()) return false;
            if (cooldown > 0) {
                cooldown--;
                return false;
            }
            return findTemptingPlayer();
        }

        @Override
        public boolean shouldContinueExecuting() {
            return !isChild() && canFlyOnOwn() && findTemptingPlayer();
        }

        public boolean findTemptingPlayer() {
            player = world.getClosestPlayer(posX, posY, posZ, 16.0D, entity -> entity instanceof EntityPlayer
                    && !((EntityPlayer) entity).isSpectator() && tempting((EntityPlayer) entity) && getEntitySenses().canSee(entity));
            return player != null;
        }

        @Override
        public void updateTask() {
            adultLook.setLookPositionWithEntity(player, 30.0F, 30.0F);
            if (getDistanceSq(player) < 49.0D) {
                moveHelper.action = EntityMoveHelper.Action.WAIT;
                return;
            }
            Vec3d destination = getPositionVector().add(player.getPositionEyes(1.0F)
                    .subtract(getPositionVector()).scale(rand.nextDouble()));
            moveHelper.setMoveTo(destination.x, destination.y, destination.z, 1.0D);
        }

        @Override
        public void resetTask() {
            moveHelper.action = EntityMoveHelper.Action.WAIT;
            player = null;
            cooldown = 50;
        }
    }

    private final class AdultWanderGoal extends EntityAIBase {
        private AdultWanderGoal() {
            setMutexBits(1);
        }

        @Override
        public boolean shouldExecute() {
            if (isChild() || !canFlyOnOwn()) return false;
            double distance = getDistanceSq(moveHelper.getX(), moveHelper.getY(), moveHelper.getZ());
            return !moveHelper.isUpdating() || distance < 1.0D || distance > 3600.0D;
        }

        @Override
        public boolean shouldContinueExecuting() {
            return false;
        }

        @Override
        public void startExecuting() {
            Vec3d destination = null;
            for (int attempt = 0; attempt < 64; attempt++) {
                destination = randomDestination();
                if (hasHome() && getHomePosition().distanceSq(destination.x, destination.y, destination.z)
                        >= getMaximumHomeDistance() * getMaximumHomeDistance()) {
                    destination = null;
                    continue;
                }
                if (nearBlock(new BlockPos(destination))) {
                    moveHelper.setMoveTo(destination.x, destination.y, destination.z, 1.0D);
                    return;
                }
            }
            if (destination == null) destination = randomDestination();
            BlockPos pos = new BlockPos(destination);
            if (!world.isBlockLoaded(pos)) return;
            int top = world.getHeight(pos.getX(), pos.getZ());
            if (top > FFDHeightHooks.minY(world) && top < pos.getY()) {
                destination = new Vec3d(destination.x, posY - Math.abs(posY - destination.y), destination.z);
            }
            moveHelper.setMoveTo(destination.x, destination.y, destination.z, 1.0D);
        }

        public Vec3d randomDestination() {
            return getPositionVector().addVector((rand.nextFloat() * 2.0F - 1.0F) * 16.0F,
                    (rand.nextFloat() * 2.0F - 1.0F) * 16.0F, (rand.nextFloat() * 2.0F - 1.0F) * 16.0F);
        }

        public boolean nearBlock(BlockPos pos) {
            if (!world.isBlockLoaded(pos) || !world.isAirBlock(pos)) return false;
            for (EnumFacing direction : EnumFacing.values()) {
                for (int distance = 1; distance < 16; distance++) {
                    BlockPos offset = pos.offset(direction, distance);
                    if (!world.isBlockLoaded(offset)) break;
                    if (!world.isAirBlock(offset)) return true;
                }
            }
            return false;
        }
    }

    private final class GhastlingNavigation extends PathNavigateFlying {
        private GhastlingNavigation(World world) {
            super(EntityHappyGhast.this, world);
            setCanFloat(true);
            setCanOpenDoors(false);
        }

        @Override
        protected PathFinder getPathFinder() {
            nodeProcessor = new GhastlingFlightNodes();
            nodeProcessor.setCanEnterDoors(true);
            return new ModernNodePathFinder(nodeProcessor, 26) {
                @Override
                protected int maxVisitedNodes(EntityLiving mob, float range) {
                    return MathHelper.floor(range * 16.0F);
                }
            };
        }

        @Override
        public float getPathSearchRange() {
            return Math.max(48.0F, super.getPathSearchRange());
        }

        @Override
        public boolean canEntityStandOnPos(BlockPos pos) {
            return world.isAirBlock(pos) || world.getBlockState(pos).getMaterial() == Material.WATER;
        }

        @Override
        protected void pathFollow() {
            Vec3d position = getEntityPosition();
            int index = currentPath.getCurrentPathIndex();
            PathPoint node = currentPath.getPathPointFromIndex(index);
            maxDistanceToWaypoint = width > 0.75F ? width / 2.0F : 0.75F - width / 2.0F;
            Vec3d center = new Vec3d(node.x + 0.5D, node.y, node.z + 0.5D);
            Vec3d delta = center.subtract(position);
            boolean reached = Math.abs(delta.x) < maxDistanceToWaypoint
                    && Math.abs(delta.y) < 1.0D && Math.abs(delta.z) < maxDistanceToWaypoint;
            if (reached || canAdvancePast(node, index, position, center, delta)) currentPath.incrementPathIndex();
            checkForStuck(position);
        }

        public boolean canAdvancePast(PathPoint node, int index, Vec3d position, Vec3d center, Vec3d delta) {
            if (index + 1 >= currentPath.getCurrentPathLength() || delta.lengthSquared() >= 4.0D
                    || node.nodeType == PathNodeType.DANGER_FIRE || node.nodeType == PathNodeType.DANGER_OTHER
                    || node.nodeType == PathNodeType.DOOR_OPEN) return false;
            if (world.rayTraceBlocks(position, center.addVector(0.0D, height * 0.5D, 0.0D), false, true, false) == null) {
                return true;
            }
            PathPoint next = currentPath.getPathPointFromIndex(index + 1);
            Vec3d ahead = new Vec3d(next.x + 0.5D, next.y, next.z + 0.5D).subtract(position);
            double distance = delta.lengthSquared();
            return (ahead.lengthSquared() < distance || distance < 0.5D)
                    && ahead.normalize().dotProduct(delta.normalize()) < 0.0D;
        }
    }

    private final class GhastlingFlight extends EntityMoveHelper {
        private GhastlingFlight() {
            super(EntityHappyGhast.this);
        }

        @Override
        public void onUpdateMoveHelper() {
            if (action != Action.MOVE_TO) {
                setMoveVertical(0.0F);
                setMoveForward(0.0F);
                return;
            }
            action = Action.WAIT;
            Vec3d delta = new Vec3d(getX(), getY(), getZ()).subtract(getPositionVector());
            if (delta.lengthSquared() < 2.500000277905201E-7D) {
                setMoveVertical(0.0F);
                setMoveForward(0.0F);
                return;
            }
            float yaw = (float) (MathHelper.atan2(delta.z, delta.x) * 57.2957763671875D) - 90.0F;
            rotationYaw = limitAngle(rotationYaw, yaw, 90.0F);
            float movement = (float) (speed * getEntityAttribute(onGround ? SharedMonsterAttributes.MOVEMENT_SPEED
                    : SharedMonsterAttributes.FLYING_SPEED).getAttributeValue());
            setAIMoveSpeed(movement);
            setMoveForward(movement / 0.98F);
            double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
            if (Math.abs(delta.y) > 1.0E-5F || horizontal > 1.0E-5F) {
                float pitch = (float) (-(MathHelper.atan2(delta.y, horizontal) * 57.2957763671875D));
                rotationPitch = limitAngle(rotationPitch, pitch, 180.0F);
                setMoveVertical(delta.y > 0.0D ? movement : -movement);
            }
        }
    }

    private final class GhastlingFlyGoal extends EntityAIBase {
        private Entity target;
        private EntityPlayer visiblePlayer;
        private EntityHappyGhast visibleAdult;
        private BlockPos followDestination;
        private boolean tempted;
        private boolean panicking;
        private int temptationCooldown;
        private int nextFollowScan;
        private int nextHurtScan;

        private GhastlingFlyGoal() {
            setMutexBits(3);
        }

        @Override
        public boolean shouldExecute() {
            return isChild() && canFlyOnOwn();
        }

        @Override
        public void startExecuting() {
            nextFollowScan = ticksExisted + rand.nextInt(20);
            nextHurtScan = ticksExisted + rand.nextInt(20);
        }

        @Override
        public void updateTask() {
            if (ticksExisted >= nextHurtScan) {
                nextHurtScan = ticksExisted + 20;
                DamageSource damage = getLastDamageSource();
                if (ghastlingPanicTicks == 0 && damage != null && causesGhastlingPanic(damage)) {
                    ghastlingPanicTicks = 101 + rand.nextInt(21);
                }
            }
            if (ticksExisted >= nextFollowScan) {
                nextFollowScan = ticksExisted + 20;
                scanFollowTargets();
            }
            if (temptationCooldown > 0) temptationCooldown--;
            if (ghastlingPanicTicks > 0) {
                if (!panicking) {
                    clearFollow();
                    panicking = true;
                }
                if (navigator.noPath()) {
                    BlockPos water = isBurning() ? findPanicWater() : null;
                    if (water != null) flyTo(water, 2.0D);
                    else wander(5, 4, 0, 2.0D);
                }
                return;
            }
            panicking = false;
            if (ticksExisted % 10 == 0 && temptationCooldown == 0) {
                EntityPlayer nearby = world.getClosestPlayer(posX, posY, posZ, 16.0D,
                        player -> player instanceof EntityPlayer && !((EntityPlayer) player).isSpectator()
                                && tempting((EntityPlayer) player));
                if (nearby != null) {
                    if (!tempted || nearby != target) {
                        followDestination = null;
                        navigator.clearPath();
                    }
                    target = nearby;
                    tempted = true;
                } else if (tempted) {
                    clearFollow();
                }
            }
            if (target != null) {
                if (!target.isEntityAlive()) {
                    clearFollow();
                } else {
                    follow();
                    if (tempted || !navigator.noPath()) return;
                    target = null;
                    followDestination = null;
                }
            }
            if (!navigator.noPath()) return;
            if (canFollow(visiblePlayer)) target = visiblePlayer;
            else if (canFollow(visibleAdult)) target = visibleAdult;
            if (target != null) follow();
            else wander(10, 7, -2, 1.0D);
        }

        public boolean canFollow(@Nullable Entity candidate) {
            if (candidate == null || !candidate.isEntityAlive()) return false;
            double distance = getDistanceSq(candidate);
            return distance >= 9.0D && distance < 289.0D;
        }

        public void scanFollowTargets() {
            visiblePlayer = world.getClosestPlayer(posX, posY, posZ, 16.0D,
                    player -> player instanceof EntityPlayer && !((EntityPlayer) player).isSpectator()
                            && getEntitySenses().canSee(player));
            visibleAdult = null;
            double nearest = 256.0D;
            for (EntityHappyGhast other : world.getEntitiesWithinAABB(EntityHappyGhast.class,
                    getEntityBoundingBox().grow(16), ghast -> ghast != null && !ghast.isChild() && ghast.isEntityAlive())) {
                double distance = getDistanceSq(other);
                if (distance < nearest && getEntitySenses().canSee(other)) {
                    nearest = distance;
                    visibleAdult = other;
                }
            }
        }

        @Nullable
        public BlockPos findPanicWater() {
            BlockPos origin = getPosition();
            if (world.getBlockState(origin).getCollisionBoundingBox(world, origin) != null) return null;
            BlockPos nearest = null;
            int nearestDistance = Integer.MAX_VALUE;
            for (BlockPos pos : BlockPos.getAllInBox(origin.add(-5, -1, -5), origin.add(5, 1, 5))) {
                int distance = Math.abs(pos.getX() - origin.getX()) + Math.abs(pos.getY() - origin.getY())
                        + Math.abs(pos.getZ() - origin.getZ());
                if (distance < nearestDistance && world.isBlockLoaded(pos)
                        && world.getBlockState(pos).getMaterial() == Material.WATER) {
                    nearest = pos;
                    nearestDistance = distance;
                }
            }
            return nearest;
        }

        public void wander(int horizontalRange, int verticalRange, int verticalOffset, double speed) {
            Vec3d facing = getLook(1.0F);
            double heading = Math.atan2(facing.z, facing.x);
            BlockPos origin = getPosition();
            BlockPos best = null;
            int bestScore = -1;
            for (int attempt = 0; attempt < 10; attempt++) {
                double angle = heading + (rand.nextFloat() * 2.0F - 1.0F) * 1.5707963705062866D;
                double radius = Math.sqrt(rand.nextDouble()) * Math.sqrt(2.0D) * horizontalRange;
                double x = Math.cos(angle) * radius;
                double z = Math.sin(angle) * radius;
                if (Math.abs(x) > horizontalRange || Math.abs(z) > horizontalRange) continue;
                BlockPos point = origin.add(x, rand.nextInt(2 * verticalRange + 1) - verticalRange + verticalOffset, z);
                if (!world.isBlockLoaded(point) || !isWithinHomeDistanceFromPosition(point)
                        || !navigator.canEntityStandOnPos(point)) continue;
                int score = 0;
                if (world.isAirBlock(point)) {
                    score = world.isAirBlock(point.down()) && !world.isAirBlock(point.down(2)) ? 10 : 5;
                }
                if (score > bestScore) {
                    best = point;
                    bestScore = score;
                }
            }
            if (best != null) flyTo(best, speed);
        }

        public void follow() {
            if (getEntitySenses().canSee(target)) getLookHelper().setLookPositionWithEntity(target, 45.0F, 40.0F);
            BlockPos eyes = new BlockPos(target.posX, target.posY + target.getEyeHeight(), target.posZ);
            BlockPos position = getPosition();
            int distance = Math.abs(eyes.getX() - position.getX()) + Math.abs(eyes.getY() - position.getY())
                    + Math.abs(eyes.getZ() - position.getZ());
            if (distance <= 2 || tempted && getDistanceSq(target) < 9.0D) {
                navigator.clearPath();
            } else if (navigator.noPath() || followDestination == null || followDestination.distanceSq(eyes) > 4.0D) {
                if (flyTo(eyes, tempted ? 1.25D : 1.1D)) followDestination = eyes;
            }
        }

        public boolean flyTo(BlockPos point, double speed) {
            return navigator.tryMoveToXYZ(point.getX() + 0.5D, point.getY(), point.getZ() + 0.5D, speed);
        }

        public void clearFollow() {
            if (tempted) temptationCooldown = 100;
            tempted = false;
            target = null;
            followDestination = null;
            navigator.clearPath();
        }

        @Override
        public void resetTask() {
            clearFollow();
            visiblePlayer = null;
            visibleAdult = null;
            panicking = false;
        }

    }
}
