package xy177.farmersfuturedelight.common.entity;

import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityFlyHelper;
import net.minecraft.entity.passive.EntityFlying;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionUtils;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.FlyingNodeProcessor;
import net.minecraft.pathfinding.PathFinder;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateFlying;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntitySelectors;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameType;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.items.ItemHandlerHelper;
import xy177.farmersfuturedelight.common.FFDAllayJukeboxes;
import xy177.farmersfuturedelight.common.advancement.FFDAdvancements;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations.Event;
import xy177.farmersfuturedelight.common.vibration.SculkVibrationQueue;

public class EntityAllay extends EntityLiving implements EntityFlying, FFDVibrations.Receiver {
    private static final DataParameter<Boolean> DANCING =
            EntityDataManager.createKey(EntityAllay.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> CAN_DUPLICATE =
            EntityDataManager.createKey(EntityAllay.class, DataSerializers.BOOLEAN);
    private static final String LIKED_PLAYER_TAG = "LikedPlayer";
    private static final String NOTE_BLOCK_TAG = "NoteBlock";
    private static final String NOTE_BLOCK_DIMENSION_TAG = "NoteBlockDimension";
    private static final String NOTE_BLOCK_TICKS_TAG = "NoteBlockTicks";
    private static final String DUPLICATE_COOLDOWN_TAG = "DuplicateCooldown";
    private static final String COLLECTED_ITEMS_TAG = "CollectedItems";
    private static final String PICKUP_COOLDOWN_TAG = "PickupCooldown";
    private static final String VIBRATIONS_TAG = "Vibrations";
    private static final float[] THROW_PITCHES = {0.5625F, 0.625F, 0.75F, 0.9375F, 1.0F, 1.0F,
            1.125F, 1.25F, 1.5F, 1.875F, 2.0F, 2.25F, 2.5F, 3.0F, 3.75F, 4.0F};
    private final SculkVibrationQueue vibrations = new SculkVibrationQueue();
    private ItemStack collectedItems = ItemStack.EMPTY;
    private int duplicateCooldown;
    private int noteBlockDimension;
    private int noteBlockTicks;
    private int pickupCooldown;
    private int panicTicks;
    private int nextHurtScan;
    private boolean hurtByPanicSource;
    private double leashAngularMomentum;
    private int nextItemScan;
    private int nextLookTick;
    private int idleUntil;
    private int nextNavigationRepathTick;
    private int deliveryUntil;
    private boolean followingRecipient;
    private float holdingItemAnimation;
    private float previousHoldingItemAnimation;
    private float dancingAnimationTicks;
    private float spinningAnimationTicks;
    private float previousSpinningAnimationTicks;
    @Nullable
    private UUID likedPlayer;
    @Nullable
    private BlockPos deliveryPosition;
    @Nullable
    private EntityPlayer deliveryPlayer;
    @Nullable
    private BlockPos receiverPosition;
    @Nullable
    private BlockPos noteBlockPos;
    @Nullable
    private BlockPos jukeboxPos;
    @Nullable
    private BlockPos navigationPositionTarget;
    @Nullable
    private Entity navigationEntityTarget;
    @Nullable
    private EntityItem itemTarget;
    @Nullable
    private EntityLivingBase lookTarget;

    public EntityAllay(World world) {
        super(world);
        moveHelper = new EntityFlyHelper(this) {
            @Override
            public void onUpdateMoveHelper() {
                entity.setNoGravity(true);
                if (action != Action.MOVE_TO) {
                    entity.setMoveVertical(0.0F);
                    entity.setMoveForward(0.0F);
                    return;
                }
                action = Action.WAIT;
                double dx = posX - entity.posX;
                double dy = posY - entity.posY;
                double dz = posZ - entity.posZ;
                if (dx * dx + dy * dy + dz * dz < 2.500000277905201E-7D) {
                    entity.setMoveVertical(0.0F);
                    entity.setMoveForward(0.0F);
                    return;
                }
                float yaw = (float) (MathHelper.atan2(dz, dx) * 57.2957763671875D) - 90.0F;
                entity.rotationYaw = limitAngle(entity.rotationYaw, yaw, 90.0F);
                float movementSpeed = (float) (speed * entity.getEntityAttribute(entity.onGround
                        ? SharedMonsterAttributes.MOVEMENT_SPEED : SharedMonsterAttributes.FLYING_SPEED)
                        .getAttributeValue());
                entity.setAIMoveSpeed(movementSpeed);
                double horizontalDistance = Math.sqrt(dx * dx + dz * dz);
                if (Math.abs(dy) > 1.0E-5D || horizontalDistance > 1.0E-5D) {
                    float pitch = (float) -(MathHelper.atan2(dy, horizontalDistance) * 57.2957763671875D);
                    entity.rotationPitch = limitAngle(entity.rotationPitch, pitch, 20.0F);
                    entity.setMoveVertical(dy > 0.0D ? movementSpeed : -movementSpeed);
                }
            }
        };
        setNoGravity(true);
        nextItemScan = rand.nextInt(20) + 1;
        nextHurtScan = rand.nextInt(20) + 1;
        nextLookTick = 30 + rand.nextInt(31);
        setSize(0.35F, 0.6F);
        setDropChance(EntityEquipmentSlot.MAINHAND, 1.0F);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(DANCING, false);
        dataManager.register(CAN_DUPLICATE, true);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
    }

    @Override
    protected PathNavigate createNavigator(World world) {
        PathNavigateFlying navigator = new PathNavigateFlying(this, world) {
            @Override
            protected PathFinder getPathFinder() {
                nodeProcessor = new AllayFlyingNodeProcessor();
                return new PathFinder(nodeProcessor);
            }

            @Override
            protected void pathFollow() {
                Vec3d position = getEntityPosition();
                int index = currentPath.getCurrentPathIndex();
                PathPoint node = currentPath.getPathPointFromIndex(index);
                Vec3d waypoint = currentPath.getVectorFromIndex(entity, index);
                float horizontalReach = 0.75F - entity.width * 0.5F;
                Vec3d offset = waypoint.subtract(position);
                boolean atWaypoint = Math.abs(offset.x) < horizontalReach && Math.abs(offset.y) < 1.0D
                        && Math.abs(offset.z) < horizontalReach;
                if (atWaypoint || canAdvance(node, index, position, waypoint, offset)) {
                    currentPath.incrementPathIndex();
                }
                checkForStuck(position);
            }

            private boolean canAdvance(PathPoint node, int index, Vec3d position, Vec3d waypoint, Vec3d offset) {
                double distance = offset.lengthSquared();
                if (index + 1 >= currentPath.getCurrentPathLength() || distance >= 4.0D
                        || node.nodeType == PathNodeType.DANGER_FIRE || node.nodeType == PathNodeType.DANGER_OTHER
                        || node.nodeType == PathNodeType.DANGER_CACTUS) {
                    return false;
                }
                if (world.rayTraceBlocks(position, waypoint.addVector(0.0D, entity.height * 0.5D, 0.0D),
                        true, false, false) == null) return true;
                Vec3d next = currentPath.getVectorFromIndex(entity, index + 1).subtract(position);
                return (next.lengthSquared() < distance || distance < 0.5D) && next.dotProduct(offset) < 0.0D;
            }
        };
        navigator.setCanOpenDoors(false);
        navigator.setCanEnterDoors(true);
        navigator.setCanFloat(true);
        return navigator;
    }

    private static final class AllayFlyingNodeProcessor extends FlyingNodeProcessor {
        @Override
        public int findPathOptions(PathPoint[] options, PathPoint current, PathPoint target, float range) {
            int count = 0;
            count = addPathOption(options, count, current.x, current.y, current.z + 1, target, range);
            count = addPathOption(options, count, current.x - 1, current.y, current.z, target, range);
            count = addPathOption(options, count, current.x + 1, current.y, current.z, target, range);
            count = addPathOption(options, count, current.x, current.y, current.z - 1, target, range);
            count = addPathOption(options, count, current.x, current.y + 1, current.z, target, range);
            count = addPathOption(options, count, current.x, current.y - 1, current.z, target, range);
            return count;
        }

        private int addPathOption(PathPoint[] options, int count, int x, int y, int z, PathPoint target, float range) {
            PathPoint point = openPoint(x, y, z);
            if (point == null || point.visited || point.distanceTo(target) >= range) return count;
            options[count] = point;
            return count + 1;
        }

        @Override
        public PathPoint getStart() {
            return flightPoint(super.getStart());
        }

        @Override
        public PathPoint getPathPointToCoords(double x, double y, double z) {
            return flightPoint(super.getPathPointToCoords(x, y, z));
        }

        @Override
        protected PathPoint openPoint(int x, int y, int z) {
            return flightPoint(super.openPoint(x, y, z));
        }

        private PathPoint flightPoint(@Nullable PathPoint point) {
            if (point == null || point instanceof FlightPathPoint) return point;
            PathPoint flightPoint = new FlightPathPoint(point.x, point.y, point.z);
            flightPoint.nodeType = point.nodeType;
            flightPoint.costMalus = point.costMalus;
            pointMap.addKey(PathPoint.makeHash(point.x, point.y, point.z), flightPoint);
            return flightPoint;
        }
    }

    private static final class FlightPathPoint extends PathPoint {
        private FlightPathPoint(int x, int y, int z) {
            super(x, y, z);
        }

        @Override
        public float distanceManhattan(PathPoint point) {
            return distanceTo(point);
        }
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getAttributeMap().registerAttribute(SharedMonsterAttributes.FLYING_SPEED);
        getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2.0D);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20.0D);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.1D);
        getEntityAttribute(SharedMonsterAttributes.FLYING_SPEED).setBaseValue(0.1D);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(48.0D);
    }

    @Override
    public void travel(float strafe, float vertical, float forward) {
        if (isServerWorld() || canPassengerSteer()) {
            boolean inFluid = isInWater() || isInLava();
            float drag = isInLava() ? 0.5F : isInWater() ? 0.8F : 0.91F;
            moveRelative(strafe, vertical, forward, inFluid ? 0.02F : getAIMoveSpeed());
            move(MoverType.SELF, motionX, motionY, motionZ);
            motionX *= drag;
            motionY *= drag;
            motionZ *= drag;
        }
        prevLimbSwingAmount = limbSwingAmount;
        double dx = posX - prevPosX;
        double dy = posY - prevPosY;
        double dz = posZ - prevPosZ;
        float swing = Math.min(1.0F, MathHelper.sqrt(dx * dx + dy * dy + dz * dz) * 4.0F);
        limbSwingAmount += (swing - limbSwingAmount) * 0.4F;
        limbSwing += limbSwingAmount;
    }

    @Override
    public void onLivingUpdate() {
        if (!world.isRemote && pickupCooldown > 0) {
            pickupCooldown--;
        }
        super.onLivingUpdate();
        previousHoldingItemAnimation = holdingItemAnimation;
        holdingItemAnimation = MathHelper.clamp(holdingItemAnimation
                + (hasCarriedItem() ? 0.2F : -0.2F), 0.0F, 1.0F);
        if (world.isRemote) {
            updateClientAnimationState();
            return;
        }
        if (ticksExisted % 10 == 0 && isEntityAlive() && getHealth() < getMaxHealth()) {
            heal(1.0F);
        }
        if (duplicateCooldown > 0 && --duplicateCooldown == 0) {
            dataManager.set(CAN_DUPLICATE, true);
        }
        if (noteBlockTicks > 0) {
            noteBlockTicks--;
        }
        if (ticksExisted % 20 == 0) updateDanceState();
        if (!isEntityAlive()) return;
        if (!isAIDisabled()) {
            collectNearbyItems();
            trackReceiver();
        }
        SculkVibrationQueue.Signal signal = vibrations.tick((WorldServer) world, vibrationPosition());
        if (signal != null) hearNoteBlock(new BlockPos(signal.origin));
    }

    @Override
    protected void updateAITasks() {
        if (!isEntityAlive()) return;
        if (noteBlockPos != null && !hasValidNoteBlock()) {
            noteBlockPos = null;
            noteBlockTicks = 0;
        }
        updateItemTarget();
        if (updatePanic()) return;
        EntityPlayer owner = noteBlockPos == null ? getLikedPlayer() : null;
        BlockPos recipient = noteBlockPos == null ? (owner == null ? null : owner.getPosition())
                : noteBlockPos.up();
        Vec3d aim = recipient == null ? null : (owner == null ? FFDVibrations.center(recipient)
                : owner.getPositionEyes(1.0F));
        boolean pursuingItem = itemTarget != null && pickupCooldown == 0 && getDistanceSq(itemTarget) < 1024.0D
                && world.getWorldBorder().contains(itemTarget.getPosition());
        boolean canDeliver = aim != null && !collectedItems.isEmpty();
        boolean startedDelivery = canDeliver && deliveryUntil == 0;
        if (startedDelivery) {
            stopNavigation();
            followingRecipient = false;
            deliveryUntil = ticksExisted + 20;
            deliveryPosition = recipient;
            deliveryPlayer = owner;
        }
        if (!canDeliver || ticksExisted > deliveryUntil) {
            deliveryUntil = 0;
        } else if (vibrationLocation().squareDistanceTo(aim) < 9.0D) {
            throwCollectedItem(aim);
        }
        if (!canDeliver && aim != null && getPositionVector().squareDistanceTo(aim) >= 256.0D
                && followRecipient(recipient, aim)) return;
        if (!startedDelivery && pursuingItem) {
            followingRecipient = false;
            getLookHelper().setLookPositionWithEntity(itemTarget, 45.0F, 90.0F);
            navigateToEntity(itemTarget, 1.75D);
            return;
        }
        if (deliveryPosition != null && (startedDelivery || !getNavigator().noPath())) {
            updateDeliveryPath();
            return;
        }
        if (!canDeliver && aim != null && followingRecipient && followRecipient(recipient, aim)) return;
        if (navigationEntityTarget != null && !getNavigator().noPath()) return;
        followingRecipient = false;
        if (navigationEntityTarget != null || navigationPositionTarget != null) stopNavigation();
        updateIdle();
    }

    @Override
    protected float getSoundVolume() {
        return 0.4F;
    }

    @Override
    protected void playStepSound(BlockPos pos, Block block) {
    }

    @Override
    protected void updateFallState(double y, boolean grounded, IBlockState state, BlockPos pos) {
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return hasCarriedItem() ? FFDSounds.ALLAY_AMBIENT_WITH_ITEM : FFDSounds.ALLAY_AMBIENT_WITHOUT_ITEM;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return FFDSounds.ALLAY_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return FFDSounds.ALLAY_DEATH;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (isLikedPlayer(source.getTrueSource())) {
            return false;
        }
        return super.attackEntityFrom(source, amount);
    }

    @Override
    protected void updateLeashedState() {
        super.updateLeashedState();
        Entity holder = getLeashHolder();
        if (!getLeashed() || holder == null || holder.world != world) {
            leashAngularMomentum = 0.0D;
            return;
        }
        double distance = getDistance(holder);
        if (distance > 12.0D) {
            clearLeashed(true, world.getGameRules().getBoolean("doEntityDrops"));
            return;
        }
        if (distance > 6.0D - holder.width - width) {
            Vec3d attachment = new Vec3d(0.0D, height * 0.5D, width * 0.5D)
                    .rotateYaw(-rotationYaw * ((float) Math.PI / 180.0F));
            Vec3d offset = holder.getPositionVector().addVector(0.0D, holder.height * 0.5D, 0.0D)
                    .subtract(getPositionVector().add(attachment));
            double length = offset.lengthVector();
            if (length >= 6.0D) {
                Vec3d force = offset.scale((length - 6.0D) / length);
                leashAngularMomentum += 10.0D * (attachment.z * force.x - attachment.x * force.z);
                Vec3d velocity = new Vec3d(motionX, motionY, motionZ);
                if (velocity.dotProduct(force) >= 0.0D) force = force.scale(0.3D);
                motionX += force.x * 0.8D + (holder.motionX - motionX) * 0.11D;
                motionY += force.y * 0.2D + (holder.motionY - motionY) * 0.11D;
                motionZ += force.z * 0.8D + (holder.motionZ - motionZ) * 0.11D;
            }
        }
        rotationYaw -= (float) leashAngularMomentum;
        leashAngularMomentum *= onGround ? world.getBlockState(getPosition().down()).getBlock()
                .slipperiness * 0.91F : isInWater() || isInLava() ? 0.8F : 0.91F;
    }

    @Override
    public boolean isOnSameTeam(Entity other) {
        return isLikedPlayer(other) || super.isOnSameTeam(other);
    }

    private boolean isLikedPlayer(@Nullable Entity other) {
        return likedPlayer != null && other instanceof EntityPlayer && likedPlayer.equals(other.getUniqueID());
    }

    @Override
    protected void dropEquipment(boolean recentlyHit, int lootingModifier) {
        ItemStack sample = getHeldItemMainhand();
        setCarriedItem(ItemStack.EMPTY);
        super.dropEquipment(recentlyHit, lootingModifier);
        if (!sample.isEmpty() && !EnchantmentHelper.hasVanishingCurse(sample)) {
            entityDropItem(sample, 0.0F);
        }
        if (!collectedItems.isEmpty()) {
            entityDropItem(collectedItems, 0.0F);
            collectedItems = ItemStack.EMPTY;
        }
    }

    @Override
    public boolean canPickUpLoot() {
        return false;
    }

    @Override
    public boolean processInteract(EntityPlayer player, EnumHand hand) {
        ItemStack held = player.getHeldItem(hand);
        Item amethystShard = FFDItems.isAmethystEnabled() ? FFDItems.effectiveItem(FFDItems.AMETHYST_SHARD) : null;
        if (!held.isEmpty() && amethystShard != null && held.getItem() == amethystShard
                && isDancing() && dataManager.get(CAN_DUPLICATE)) {
            if (!world.isRemote) {
                duplicate(player, held);
            }
            return true;
        }
        ItemStack carried = getHeldItemMainhand();
        if (hand == EnumHand.MAIN_HAND && held.isEmpty() && !carried.isEmpty()) {
            if (!world.isRemote) {
                setCarriedItem(ItemStack.EMPTY);
                swingArm(EnumHand.MAIN_HAND);
                ItemHandlerHelper.giveItemToPlayer(player, carried);
                if (!collectedItems.isEmpty()
                        && spawnDelivery(collectedItems, getPositionVector(), 0.3D, 0.3D, 0.3D, 0.3D)) {
                    collectedItems = ItemStack.EMPTY;
                }
                playSound(FFDSounds.ALLAY_ITEM_TAKEN, 2.0F, 1.0F);
                likedPlayer = null;
                itemTarget = null;
                deliveryUntil = 0;
                stopNavigation();
            }
            return true;
        }
        if (!held.isEmpty() && carried.isEmpty()) {
            if (!world.isRemote) {
                ItemStack given = held.copy();
                given.setCount(1);
                setCarriedItem(given);
                if (!player.capabilities.isCreativeMode) {
                    held.shrink(1);
                }
                likedPlayer = player.getUniqueID();
                itemTarget = null;
                stopNavigation();
                playSound(FFDSounds.ALLAY_ITEM_GIVEN, 2.0F, 1.0F);
            }
            return true;
        }
        return false;
    }

    private boolean isMatchingSample(ItemStack stack) {
        ItemStack sample = getHeldItemMainhand();
        if (sample.isEmpty() || stack.isEmpty() || sample.getItem() != stack.getItem()
                || (sample.getHasSubtypes() && sample.getMetadata() != stack.getMetadata())) {
            return false;
        }
        return (sample.getItem() != Items.POTIONITEM && sample.getItem() != Items.SPLASH_POTION
                && sample.getItem() != Items.LINGERING_POTION && sample.getItem() != Items.TIPPED_ARROW)
                || samePotion(sample, stack);
    }

    public boolean isDancing() {
        return dataManager.get(DANCING);
    }

    public float getHoldingItemAnimation(float partialTicks) {
        return previousHoldingItemAnimation
                + (holdingItemAnimation - previousHoldingItemAnimation) * partialTicks;
    }

    public boolean isSpinning() {
        return dancingAnimationTicks % 55.0F < 15.0F;
    }

    public float getSpinningProgress(float partialTicks) {
        float progress = previousSpinningAnimationTicks
                + (spinningAnimationTicks - previousSpinningAnimationTicks) * partialTicks;
        return MathHelper.clamp(progress / 15.0F, 0.0F, 1.0F);
    }

    private void updateClientAnimationState() {
        if (isDancing()) {
            dancingAnimationTicks++;
            previousSpinningAnimationTicks = spinningAnimationTicks;
            spinningAnimationTicks = MathHelper.clamp(spinningAnimationTicks
                    + (isSpinning() ? 1.0F : -1.0F), 0.0F, 15.0F);
        } else {
            dancingAnimationTicks = 0.0F;
            spinningAnimationTicks = 0.0F;
            previousSpinningAnimationTicks = 0.0F;
        }
    }

    private boolean hasValidNoteBlock() {
        return noteBlockPos != null && noteBlockTicks > 0 && isNearBoundNoteBlock()
                && world.getBlockState(noteBlockPos).getBlock() == Blocks.NOTEBLOCK;
    }

    private boolean isNearBoundNoteBlock() {
        BlockPos pos = getPosition();
        return noteBlockDimension == world.provider.getDimension()
                && Math.abs(pos.getX() - noteBlockPos.getX()) <= 1024
                && Math.abs(pos.getY() - noteBlockPos.getY()) <= 1024
                && Math.abs(pos.getZ() - noteBlockPos.getZ()) <= 1024;
    }

    private void hearNoteBlock(BlockPos position) {
        if (noteBlockPos == null || (noteBlockDimension == world.provider.getDimension()
                && noteBlockPos.equals(position))) {
            noteBlockPos = position.toImmutable();
            noteBlockDimension = world.provider.getDimension();
            noteBlockTicks = 600;
        }
    }

    @Override
    public BlockPos vibrationPosition() {
        return new BlockPos(vibrationLocation());
    }

    @Override
    public Vec3d vibrationLocation() {
        return new Vec3d(posX, posY + getEyeHeight(), posZ);
    }

    @Override
    public int vibrationRadius() {
        return 16;
    }

    @Override
    public boolean accepts(Event event, int frequency, BlockPos origin, @Nullable Entity source) {
        return event == Event.NOTE_BLOCK_PLAY && isEntityAlive() && !isAIDisabled() && vibrations.canReceive()
                && world.getWorldBorder().contains(origin)
                && (noteBlockPos == null || (noteBlockPos.equals(origin) && isNearBoundNoteBlock()));
    }

    @Override
    public void offer(Event event, int frequency, Vec3d origin, @Nullable Entity source, float distance, long tick) {
        vibrations.offer(event, frequency, origin, source, distance, tick);
    }

    private void trackReceiver() {
        BlockPos pos = vibrationPosition();
        if (receiverPosition != null && receiverPosition.getX() >> 4 == pos.getX() >> 4
                && receiverPosition.getZ() >> 4 == pos.getZ() >> 4) return;
        untrackReceiver();
        FFDVibrations.track(world, this);
        receiverPosition = pos;
    }

    private void untrackReceiver() {
        if (receiverPosition != null) {
            FFDVibrations.untrack(world, this, receiverPosition);
            receiverPosition = null;
        }
    }

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        if (!world.isRemote && !isAIDisabled()) trackReceiver();
    }

    @Override
    public void onRemovedFromWorld() {
        untrackReceiver();
        super.onRemovedFromWorld();
    }

    @Override
    public void setDead() {
        untrackReceiver();
        super.setDead();
    }

    public void setJukeboxPlaying(BlockPos position, boolean playing) {
        if (world.isRemote || isAIDisabled() || !isEntityAlive()) return;
        if (playing) {
            if (panicTicks == 0 && !isDancing()) {
                jukeboxPos = position.toImmutable();
                dataManager.set(DANCING, true);
            }
        } else if (position.equals(jukeboxPos)) {
            jukeboxPos = null;
            dataManager.set(DANCING, false);
        }
    }

    private void duplicate(EntityPlayer player, ItemStack shard) {
        EntityAllay copy = new EntityAllay(world);
        copy.setPosition(posX, posY, posZ);
        copy.enablePersistence();
        copy.setDuplicateCooldown(6000);
        if (!world.spawnEntity(copy)) {
            return;
        }
        setDuplicateCooldown(6000);
        if (!player.capabilities.isCreativeMode) {
            shard.shrink(1);
        }
        playSound(FFDSounds.AMETHYST_BLOCK_CHIME, 2.0F, 1.0F);
        world.setEntityState(this, (byte) 18);
    }

    private void setDuplicateCooldown(int ticks) {
        duplicateCooldown = Math.max(0, ticks);
        dataManager.set(CAN_DUPLICATE, duplicateCooldown == 0);
    }

    @Override
    public void handleStatusUpdate(byte id) {
        if (id == 18) {
            for (int index = 0; index < 3; index++) {
                double x = posX + (rand.nextDouble() - 0.5D) * width;
                double y = posY + rand.nextDouble() * height;
                double z = posZ + (rand.nextDouble() - 0.5D) * width;
                world.spawnParticle(EnumParticleTypes.HEART, x, y, z,
                        rand.nextGaussian() * 0.02D, rand.nextGaussian() * 0.02D,
                        rand.nextGaussian() * 0.02D);
            }
            return;
        }
        super.handleStatusUpdate(id);
    }

    private void updateDanceState() {
        if (jukeboxPos != null && (getDistanceSqToCenter(jukeboxPos) >= FFDAllayJukeboxes.DANCE_RADIUS_SQUARED
                || !FFDAllayJukeboxes.isPlaying(world, jukeboxPos))) {
            jukeboxPos = null;
            dataManager.set(DANCING, false);
        }
    }

    private void updateItemTarget() {
        if (ticksExisted >= nextItemScan) {
            itemTarget = hasCarriedItem() && ForgeEventFactory.getMobGriefingEvent(world, this)
                    ? findMatchingItem() : null;
            nextItemScan = ticksExisted + 20;
        }
    }

    private void collectNearbyItems() {
        if (pickupCooldown > 0 || !hasCarriedItem() || !ForgeEventFactory.getMobGriefingEvent(world, this)) return;
        List<EntityItem> nearby = world.getEntitiesWithinAABB(EntityItem.class,
                getEntityBoundingBox().grow(1.0D), item -> !item.cannotPickup() && canCollect(item));
        for (EntityItem item : nearby) {
            collect(item);
        }
    }

    @Nullable
    private EntityItem findMatchingItem() {
        List<EntityItem> items = world.getEntitiesWithinAABB(EntityItem.class,
                getEntityBoundingBox().grow(32.0D, 16.0D, 32.0D), this::canCollect);
        EntityItem closest = null;
        double closestDistance = 1024.0D;
        Vec3d eye = vibrationLocation();
        for (EntityItem item : items) {
            double distance = getDistanceSq(item);
            if (distance < closestDistance && world.rayTraceBlocks(eye, item.getPositionEyes(1.0F),
                    false, true, false) == null) {
                closestDistance = distance;
                closest = item;
            }
        }
        return closest;
    }

    private boolean canCollect(EntityItem item) {
        if (!item.isEntityAlive()) {
            return false;
        }
        ItemStack stack = item.getItem();
        if (!isMatchingSample(stack)) {
            return false;
        }
        return collectedItems.isEmpty() || (collectedItems.getCount() < collectedItems.getMaxStackSize()
                && ItemHandlerHelper.canItemStacksStack(collectedItems, stack));
    }

    private static boolean samePotion(ItemStack sample, ItemStack stack) {
        if (PotionUtils.getPotionFromItem(sample) != PotionUtils.getPotionFromItem(stack)
                || !PotionUtils.getFullEffectsFromItem(sample).equals(PotionUtils.getFullEffectsFromItem(stack))) {
            return false;
        }
        NBTTagCompound sampleTag = sample.getTagCompound();
        NBTTagCompound stackTag = stack.getTagCompound();
        return java.util.Objects.equals(sampleTag == null ? null : sampleTag.getTag("CustomPotionColor"),
                stackTag == null ? null : stackTag.getTag("CustomPotionColor"));
    }

    private void collect(EntityItem item) {
        if (!canCollect(item)) {
            return;
        }
        ItemStack dropped = item.getItem();
        int amount = Math.min(dropped.getMaxStackSize() - collectedItems.getCount(), dropped.getCount());
        onItemPickup(item, amount);
        if (collectedItems.isEmpty()) {
            collectedItems = dropped.splitStack(amount);
        } else {
            collectedItems.grow(amount);
            dropped.shrink(amount);
        }
        if (dropped.isEmpty()) {
            item.setDead();
        } else {
            item.setItem(dropped);
        }
    }

    private void updateDeliveryPath() {
        BlockPos target = deliveryPlayer == null ? deliveryPosition : deliveryPlayer.getPosition();
        lookAt(deliveryPlayer == null ? FFDVibrations.center(target) : deliveryPlayer.getPositionEyes(1.0F));
        navigateToPosition(target, 2.25D, 3);
    }

    private boolean followRecipient(BlockPos recipient, Vec3d aim) {
        if (followingRecipient ? distanceToBlock(recipient) <= 4
                : getPositionVector().squareDistanceTo(aim) < 256.0D) return false;
        if (navigationEntityTarget != null || deliveryPosition != null) stopNavigation();
        followingRecipient = true;
        lookAt(aim);
        navigateToPosition(recipient, 2.25D, 4);
        return true;
    }

    private void lookAt(Vec3d aim) {
        getLookHelper().setLookPosition(aim.x, aim.y, aim.z, 45.0F, 90.0F);
    }

    private void updateIdle() {
        if (lookTarget != null && (!lookTarget.isEntityAlive() || !getEntitySenses().canSee(lookTarget))) {
            lookTarget = null;
        }
        if (ticksExisted >= nextLookTick) {
            nextLookTick = ticksExisted + 30 + rand.nextInt(31);
            lookTarget = null;
            double closest = 36.0D;
            for (EntityLivingBase candidate : world.getEntitiesWithinAABB(EntityLivingBase.class,
                    getEntityBoundingBox().grow(6.0D), entity -> entity != this
                            && entity.isEntityAlive() && EntitySelectors.NOT_SPECTATING.apply(entity))) {
                double distance = getDistanceSq(candidate);
                if (distance <= closest && getEntitySenses().canSee(candidate)) {
                    closest = distance;
                    lookTarget = candidate;
                }
            }
        }
        if (lookTarget != null) lookAt(lookTarget.getPositionEyes(1.0F));
        if (!getNavigator().noPath() || ticksExisted < idleUntil) return;
        int action = rand.nextInt(5);
        if (action >= 2 && action < 4 && lookTarget != null) {
            BlockPos target = lookTarget.getPosition();
            if (distanceToBlock(target) > 3) {
                getNavigator().tryMoveToXYZ(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D, 1.0D);
                return;
            }
        }
        if (action == 4 || (action >= 2 && rand.nextInt(3) == 0)) {
            idleUntil = ticksExisted + 30 + rand.nextInt(31);
            return;
        }
        Vec3d view = getLook(0.0F);
        double facing = Math.atan2(view.z, view.x);
        for (int attempt = 0; attempt < 10; attempt++) {
            double angle = facing + (2.0D * rand.nextDouble() - 1.0D) * Math.PI / 2.0D;
            double distance = Math.sqrt(rand.nextDouble()) * Math.sqrt(2.0D) * 10.0D;
            double x = Math.cos(angle) * distance;
            double z = Math.sin(angle) * distance;
            if (Math.abs(x) > 10.0D || Math.abs(z) > 10.0D) continue;
            BlockPos target = new BlockPos(posX + x, posY + rand.nextInt(15) - 9, posZ + z);
            if (!world.isBlockLoaded(target) || !world.getWorldBorder().contains(target)) continue;
            while (target.getY() < world.getActualHeight() && world.getBlockState(target).getMaterial().isSolid()) {
                target = target.up();
            }
            if (target.getY() >= world.getActualHeight() || distanceToBlock(target) == 0) continue;
            if (getNavigator().tryMoveToXYZ(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D, 1.0D)) return;
        }
    }

    private boolean updatePanic() {
        if (ticksExisted >= nextHurtScan) {
            hurtByPanicSource = causesPanic(getLastDamageSource());
            nextHurtScan = ticksExisted + 20;
        }
        if (panicTicks == 0) {
            if (!hurtByPanicSource) return false;
            panicTicks = 100 + rand.nextInt(21);
            followingRecipient = false;
            stopNavigation();
        }
        panicTicks--;
        dataManager.set(DANCING, false);
        if (getNavigator().noPath()) {
            BlockPos target = isBurning() ? nearestPanicWater() : null;
            if (target == null) target = randomPanicPosition();
            if (target != null) getNavigator().tryMoveToXYZ(target.getX() + 0.5D,
                    target.getY(), target.getZ() + 0.5D, 2.5D);
        }
        return true;
    }

    private static boolean causesPanic(@Nullable DamageSource source) {
        if (source == null) return false;
        if (source.isExplosion() || source.isProjectile()) return true;
        switch (source.getDamageType()) {
            case "inFire": case "onFire": case "lightningBolt": case "lava": case "hotFloor":
            case "cactus": case "freeze": case "dragonBreath": case "fireball": case "thrown":
            case "indirectMagic": case "magic": case "mob": case "player": case "wither":
            case "witherSkull": case "sting": case "sonic_boom": case "trident": case "wind_charge":
            case "mace_smash":
                return true;
            default:
                return false;
        }
    }

    @Nullable
    private BlockPos nearestPanicWater() {
        BlockPos origin = getPosition();
        if (world.getBlockState(origin).getCollisionBoundingBox(world, origin) != null) return null;
        BlockPos nearest = null;
        int distance = 6;
        for (BlockPos candidate : BlockPos.getAllInBoxMutable(origin.add(-5, -1, -5), origin.add(5, 1, 5))) {
            int candidateDistance = distanceToBlock(candidate);
            if (candidateDistance < distance && world.isBlockLoaded(candidate)
                    && world.getBlockState(candidate).getMaterial() == Material.WATER) {
                nearest = candidate.toImmutable();
                distance = candidateDistance;
            }
        }
        return nearest;
    }

    @Nullable
    private BlockPos randomPanicPosition() {
        for (int attempt = 0; attempt < 10; attempt++) {
            BlockPos target = getPosition().add(rand.nextInt(11) - 5, rand.nextInt(9) - 4, rand.nextInt(11) - 5);
            if (!world.isBlockLoaded(target) || !world.getWorldBorder().contains(target)) continue;
            while (target.getY() < world.getActualHeight() && world.getBlockState(target).getMaterial().isSolid()) {
                target = target.up();
            }
            Material material = world.getBlockState(target).getMaterial();
            if (target.getY() < world.getActualHeight() && !material.isLiquid() && material != Material.FIRE) {
                return target;
            }
        }
        return null;
    }

    private void navigateToEntity(Entity target, double speed) {
        if (navigationEntityTarget != target) stopNavigation();
        navigateToPosition(target.getPosition(), speed, 0);
        navigationEntityTarget = target;
    }

    private void navigateToPosition(BlockPos target, double speed, int closeEnough) {
        getNavigator().setSpeed(speed);
        if (distanceToBlock(target) <= closeEnough) {
            stopNavigation();
        } else if (navigationPositionTarget == null || navigationPositionTarget.distanceSq(target) > 4.0D
                || getNavigator().noPath() && ticksExisted >= nextNavigationRepathTick) {
            getNavigator().tryMoveToXYZ(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D, speed);
            navigationPositionTarget = target;
            nextNavigationRepathTick = ticksExisted + 10;
        }
    }

    private int distanceToBlock(BlockPos target) {
        BlockPos pos = getPosition();
        return Math.abs(pos.getX() - target.getX()) + Math.abs(pos.getY() - target.getY())
                + Math.abs(pos.getZ() - target.getZ());
    }

    private void stopNavigation() {
        getNavigator().clearPath();
        clearNavigationTargetCache();
    }

    private void clearNavigationTargetCache() {
        deliveryPosition = null;
        deliveryPlayer = null;
        navigationEntityTarget = null;
        navigationPositionTarget = null;
        nextNavigationRepathTick = ticksExisted;
    }

    private void throwCollectedItem(Vec3d target) {
        ItemStack single = collectedItems.copy();
        single.setCount(1);
        if (spawnDelivery(single, target.addVector(0.0D, 1.0D, 0.0D), 0.2D, 0.3D, 0.2D, 0.2D)) {
            if (single.getItem() == Items.CAKE && world.getBlockState(new BlockPos(target).down()).getBlock() == Blocks.NOTEBLOCK) {
                EntityPlayer owner = getLikedPlayer();
                if (owner instanceof EntityPlayerMP) {
                    FFDAdvancements.ALLAY_DELIVER_CAKE_TO_NOTE_BLOCK.trigger((EntityPlayerMP) owner);
                }
            }
            collectedItems.shrink(1);
            if (collectedItems.isEmpty()) {
                collectedItems = ItemStack.EMPTY;
            }
            pickupCooldown = 60;
            if (world.getTotalWorldTime() % 7L == 0L && rand.nextDouble() < 0.9D) {
                playSound(FFDSounds.ALLAY_ITEM_THROWN, 1.0F, THROW_PITCHES[rand.nextInt(THROW_PITCHES.length)]);
            }
        }
    }

    private boolean spawnDelivery(ItemStack stack, Vec3d target, double velocityX, double velocityY,
                                  double velocityZ, double eyeOffset) {
        Vec3d spawnPosition = new Vec3d(posX, posY + getEyeHeight() - eyeOffset, posZ);
        EntityItem dropped = new EntityItem(world, spawnPosition.x, spawnPosition.y, spawnPosition.z, stack);
        Vec3d direction = target.subtract(getPositionVector()).normalize();
        dropped.motionX = direction.x * velocityX;
        dropped.motionY = direction.y * velocityY;
        dropped.motionZ = direction.z * velocityZ;
        dropped.setThrower(getUniqueID().toString());
        dropped.setDefaultPickupDelay();
        return world.spawnEntity(dropped);
    }

    private void setCarriedItem(ItemStack stack) {
        setItemStackToSlot(EntityEquipmentSlot.MAINHAND, stack);
    }

    private boolean hasCarriedItem() {
        return !getHeldItemMainhand().isEmpty();
    }

    @Nullable
    private EntityPlayer getLikedPlayer() {
        if (likedPlayer == null) {
            return null;
        }
        EntityPlayer player = world.getPlayerEntityByUUID(likedPlayer);
        if (!(player instanceof EntityPlayerMP) || !player.isEntityAlive() || getDistanceSq(player) >= 4096.0D) {
            return null;
        }
        GameType gameType = ((EntityPlayerMP) player).interactionManager.getGameType();
        return gameType.isSurvivalOrAdventure() || gameType.isCreative() ? player : null;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound compound) {
        super.writeEntityToNBT(compound);
        if (likedPlayer != null) {
            compound.setUniqueId(LIKED_PLAYER_TAG, likedPlayer);
        }
        if (noteBlockPos != null) {
            compound.setLong(NOTE_BLOCK_TAG, noteBlockPos.toLong());
            compound.setInteger(NOTE_BLOCK_DIMENSION_TAG, noteBlockDimension);
        }
        compound.setInteger(NOTE_BLOCK_TICKS_TAG, noteBlockTicks);
        compound.setInteger(DUPLICATE_COOLDOWN_TAG, duplicateCooldown);
        compound.setInteger(PICKUP_COOLDOWN_TAG, pickupCooldown);
        compound.setTag(VIBRATIONS_TAG, vibrations.write());
        compound.setTag(COLLECTED_ITEMS_TAG, collectedItems.writeToNBT(new NBTTagCompound()));
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound compound) {
        super.readEntityFromNBT(compound);
        likedPlayer = compound.hasUniqueId(LIKED_PLAYER_TAG) ? compound.getUniqueId(LIKED_PLAYER_TAG) : null;
        noteBlockPos = compound.hasKey(NOTE_BLOCK_TAG, 4) ? BlockPos.fromLong(compound.getLong(NOTE_BLOCK_TAG)) : null;
        noteBlockDimension = compound.hasKey(NOTE_BLOCK_DIMENSION_TAG, 3)
                ? compound.getInteger(NOTE_BLOCK_DIMENSION_TAG) : world.provider.getDimension();
        noteBlockTicks = compound.getInteger(NOTE_BLOCK_TICKS_TAG);
        pickupCooldown = compound.getInteger(PICKUP_COOLDOWN_TAG);
        vibrations.read(compound.getCompoundTag(VIBRATIONS_TAG));
        setDuplicateCooldown(compound.getInteger(DUPLICATE_COOLDOWN_TAG));
        if (compound.hasKey(COLLECTED_ITEMS_TAG, 10)) {
            collectedItems = new ItemStack(compound.getCompoundTag(COLLECTED_ITEMS_TAG));
        } else {
            ItemStack sample = getHeldItemMainhand();
            collectedItems = sample.isEmpty() || sample.getCount() <= 1
                    ? ItemStack.EMPTY : sample.splitStack(sample.getCount() - 1);
        }
    }

}
