package xy177.farmersfuturedelight.common.entity;

import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockRedstoneWire;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;
import net.minecraftforge.common.IShearable;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.items.ItemHandlerHelper;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSulfurContent;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;

public final class EntitySulfurCube extends EntityAgeable implements IShearable {
    private static final DataParameter<ItemStack> CONTENT = EntityDataManager.createKey(EntitySulfurCube.class, DataSerializers.ITEM_STACK);
    private static final DataParameter<Integer> FUSE = EntityDataManager.createKey(EntitySulfurCube.class, DataSerializers.VARINT);
    private static final DamageSource HOT = new DamageSource("sulfurCubeHot").setFireDamage();
    private static final int GROWTH_TICKS = 24000;

    private SulfurCubeArchetype archetype;
    private BlockPos lastColdPosition;
    private int fuse = -1;
    private int pickupDelay;
    private int pushCooldown;
    private int jumpDelay;
    private int directionDelay;
    private float hopDirection;
    private Entity interest;
    private int nextInterestCheck;
    private int lastPlayerPush = -1;
    private boolean fromBucket;
    private boolean wasOnGround;
    private float squishTarget;
    private float squish;
    private float previousSquish;

    public EntitySulfurCube(World world) {
        super(world);
        setSize(0.98F, 0.98F);
        stepHeight = 0.6F;
        setHealth(getMaxHealth());
        moveHelper = new EntityMoveHelper(this) {
            @Override
            public void onUpdateMoveHelper() {
                tickMovement();
            }
        };
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(CONTENT, ItemStack.EMPTY);
        dataManager.register(FUSE, -1);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(8.0D);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.4D);
    }

    @Override
    public void setGrowingAge(int age) {
        boolean child = isChild();
        super.setGrowingAge(age);
        if (!world.isRemote && child != isChild()) {
            getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(isChild() ? 4.0D : 8.0D);
            getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(isChild() ? 0.3D : 0.4D);
            setHealth(getMaxHealth());
        }
    }

    @Override
    public float getEyeHeight() {
        return isChild() ? 0.175F : 0.35F;
    }

    @Override
    public EntitySulfurCube createChild(EntityAgeable other) {
        EntitySulfurCube child = new EntitySulfurCube(world);
        child.setGrowingAge(-GROWTH_TICKS);
        return child;
    }

    @Override
    public boolean getCanSpawnHere() {
        return world.getDifficulty() != EnumDifficulty.PEACEFUL
                && FFDVerticalBiomeManager.isBiome(world, getPosition(), FFDVerticalBiome.SULFUR_CAVES);
    }

    @Override
    public boolean isCreatureType(EnumCreatureType type, boolean forSpawnCount) {
        return type == EnumCreatureType.MONSTER && (!forSpawnCount || !isNoDespawnRequired());
    }

    @Override
    public boolean isNoDespawnRequired() {
        return super.isNoDespawnRequired() || fromBucket || hasContent();
    }

    @Override
    public int getMaxSpawnedInChunk() {
        return 4;
    }

    @Override
    public boolean canBeLeashedTo(EntityPlayer player) {
        return hasContent() && super.canBeLeashedTo(player);
    }

    @Override
    public boolean canBreatheUnderwater() {
        return hasContent();
    }

    public boolean hasContent() {
        return !getContent().isEmpty();
    }

    public ItemStack getContent() {
        return dataManager.get(CONTENT);
    }

    public int getFuseTicks() {
        return fuse;
    }

    public float getSquish(float partialTicks) {
        return previousSquish + (squish - previousSquish) * partialTicks;
    }

    @Override
    public void notifyDataManagerChange(DataParameter<?> key) {
        super.notifyDataManagerChange(key);
        if (CONTENT.equals(key)) {
            archetype = SulfurCubeArchetype.forStack(getContent());
            lastColdPosition = null;
            stepHeight = hasContent() ? 0.0F : 0.6F;
            if (!world.isRemote) {
                getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE)
                        .setBaseValue(archetype == null ? 0.0D : archetype.resistance);
            }
        } else if (FUSE.equals(key)) {
            fuse = dataManager.get(FUSE);
        }
    }

    public void setContent(ItemStack stack) {
        dataManager.set(CONTENT, stack);
    }

    public boolean absorb(ItemStack stack) {
        if (!isEntityAlive() || isChild() || fuse >= 0 || SulfurCubeArchetype.forStack(stack) == null
                || stack.getItem() == getContent().getItem() && stack.getMetadata() == getContent().getMetadata()) {
            return false;
        }
        if (!world.isRemote) {
            if (hasContent()) entityDropItem(getContent(), height - 0.03125F);
            ItemStack single = stack.copy();
            single.setCount(1);
            setContent(single);
            getNavigator().clearPath();
        }
        playSound(FFDSounds.SULFUR_CUBE_ABSORB, 1.0F, 1.0F);
        return true;
    }

    @Override
    public boolean canPickUpLoot() {
        return pickupDelay <= 0 && !isChild() && !hasContent();
    }

    @Override
    protected void updateEquipmentIfNeeded(EntityItem item) {
        if (!canPickUpLoot() || !absorb(item.getItem())) return;
        onItemPickup(item, 1);
        item.getItem().shrink(1);
        if (item.getItem().isEmpty()) item.setDead();
    }

    @Override
    public boolean processInteract(EntityPlayer player, EnumHand hand) {
        ItemStack held = player.getHeldItem(hand);
        Item item = held.getItem();
        if (isChild()) {
            if (item == Items.SLIME_BALL && FFDAgeLock.canGrow(this)) {
                if (!world.isRemote) {
                    if (!player.capabilities.isCreativeMode) held.shrink(1);
                    ageUp((int) ((-getGrowingAge() / 20) * 0.1F), true);
                    playSound(FFDSounds.SMALL_SULFUR_CUBE_EAT, 1.0F, 1.0F);
                }
                return true;
            }
            return super.processInteract(player, hand);
        }
        if (fuse >= 0) return false;
        if (archetype != null && archetype.fuse > 0 && (item == Items.FLINT_AND_STEEL || item == Items.FIRE_CHARGE)) {
            if (!explosionsEnabled()) return false;
            if (!world.isRemote && prime(false) && !player.capabilities.isCreativeMode) {
                if (item == Items.FLINT_AND_STEEL) held.damageItem(1, player);
                else held.shrink(1);
            }
            return true;
        }
        if (item == Items.BUCKET) {
            if (!FFDItems.isItemRegistered(FFDSulfurContent.SULFUR_CUBE_BUCKET)) return false;
            if (!world.isRemote) {
                ItemStack filled = new ItemStack(FFDSulfurContent.SULFUR_CUBE_BUCKET);
                writeBucket(filled);
                playSound(FFDSounds.BUCKET_FILL_SULFUR_CUBE, 1.0F, 1.0F);
                if (!player.capabilities.isCreativeMode) held.shrink(1);
                if (held.isEmpty()) player.setHeldItem(hand, filled);
                else if (!player.capabilities.isCreativeMode || !player.inventory.hasItemStack(filled)) {
                    ItemHandlerHelper.giveItemToPlayer(player, filled);
                }
                if (getLeashed()) clearLeashed(true, true);
                setDead();
            }
            return true;
        }
        if (absorb(held)) {
            if (!world.isRemote && !player.capabilities.isCreativeMode) held.shrink(1);
            return true;
        }
        return super.processInteract(player, hand);
    }

    @Override
    public boolean isShearable(ItemStack tool, net.minecraft.world.IBlockAccess world, BlockPos pos) {
        return isEntityAlive() && fuse < 0 && hasContent();
    }

    @Override
    public List<ItemStack> onSheared(ItemStack tool, net.minecraft.world.IBlockAccess world, BlockPos pos, int fortune) {
        if (!isShearable(tool, world, pos) || this.world.isRemote) return java.util.Collections.emptyList();
        ItemStack released = getContent();
        setContent(ItemStack.EMPTY);
        pickupDelay = 100;
        if (getLeashed()) clearLeashed(true, true);
        playSound(FFDSounds.SULFUR_CUBE_EJECT, 1.0F, 1.0F);
        return java.util.Collections.singletonList(released);
    }

    public void tickMovement() {
        if (hasContent() || isRiding()) {
            if (hasContent()) {
                rotationYaw = Math.round(rotationYaw / 90.0F) * 90.0F;
                rotationYawHead = renderYawOffset = rotationYaw;
            }
            moveForward = moveStrafing = 0.0F;
            return;
        }
        if (ticksExisted >= nextInterestCheck) {
            nextInterestCheck = ticksExisted + 4;
            interest = findInterest();
        }
        boolean following = interest != null && interest.isEntityAlive();
        if (following) {
            hopDirection = (float) Math.toDegrees(Math.atan2(interest.posZ - posZ, interest.posX - posX)) - 90.0F;
        } else if (--directionDelay <= 0 && (onGround || isInWater() || isInLava() || isPotionActive(MobEffects.LEVITATION))) {
            directionDelay = 40 + rand.nextInt(60);
            hopDirection = rand.nextInt(360);
        }
        rotationYaw += MathHelper.clamp(MathHelper.wrapDegrees(hopDirection - rotationYaw), -90.0F, 90.0F);
        rotationYawHead = renderYawOffset = rotationYaw;
        float speed = (float) getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue();
        if (isInWater() || isInLava()) {
            setAIMoveSpeed(speed * 1.2F);
            if (rand.nextFloat() < 0.8F) getJumpHelper().setJumping();
        } else if (onGround) {
            if (--jumpDelay <= 0) {
                jumpDelay = 10 + rand.nextInt(20);
                if (following && getDistanceSq(interest) > 1.0D) jumpDelay /= 3;
                getJumpHelper().setJumping();
                setAIMoveSpeed(speed);
                playSound(isChild() ? FFDSounds.SMALL_SULFUR_CUBE_JUMP : FFDSounds.SULFUR_CUBE_JUMP,
                        getSoundVolume(), getSoundPitch());
            } else {
                setAIMoveSpeed(0.0F);
            }
        } else {
            setAIMoveSpeed(speed);
        }
    }

    public Entity findInterest() {
        EntityPlayer player = world.getClosestPlayer(posX, posY, posZ, 8.0D, false);
        if (player != null && (isTempting(player.getHeldItemMainhand()) || isTempting(player.getHeldItemOffhand()))) {
            return player;
        }
        if (!canPickUpLoot()) return null;
        EntityItem nearest = null;
        double bestDistance = 64.0D;
        for (EntityItem item : world.getEntitiesWithinAABB(EntityItem.class, getEntityBoundingBox().grow(8.0D))) {
            double distance = getDistanceSq(item);
            if (distance < bestDistance && item.isEntityAlive() && !item.cannotPickup()
                    && SulfurCubeArchetype.forStack(item.getItem()) != null) {
                nearest = item;
                bestDistance = distance;
            }
        }
        return nearest;
    }

    public boolean isTempting(ItemStack stack) {
        return isChild() ? stack.getItem() == Items.SLIME_BALL : SulfurCubeArchetype.forStack(stack) != null;
    }

    @Override
    public void onUpdate() {
        if (!world.isRemote && world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            setDead();
            return;
        }
        if (fuse > 0) --fuse;
        if (!world.isRemote && fuse == 0 && archetype != null && archetype.fuse > 0) {
            if (getLeashed()) clearLeashed(true, true);
            if (explosionsEnabled()) {
                world.newExplosion(this, posX, posY + height * 0.0625D, posZ, archetype.explosionPower,
                        archetype.causesFire, ForgeEventFactory.getMobGriefingEvent(world, this));
            }
            setDead();
            return;
        }
        if (!world.isRemote && fuse < 0 && archetype != null && archetype.fuse > 0
                && explosionsEnabled()) {
            BlockPos pos = getPosition();
            IBlockState state = world.getBlockState(pos);
            if (world.isBlockPowered(pos)
                    || state.getBlock() == Blocks.REDSTONE_WIRE && state.getValue(BlockRedstoneWire.POWER) > 0) {
                prime(false);
            }
        }
        if (pickupDelay > 0) --pickupDelay;
        if (pushCooldown > 0) --pushCooldown;
        previousSquish = squish;
        squish += (squishTarget - squish) * 0.5F;
        super.onUpdate();
        if (!world.isRemote && archetype != null && "cold".equals(archetype.name)) {
            freezeWaterOnMovement();
        }
        if (onGround && !wasOnGround) {
            if (world.isRemote) {
                FarmerFutureDelight.proxy.spawnSulfurCubeLanding(this);
            } else {
                SoundEvent sound = isChild() ? FFDSounds.SMALL_SULFUR_CUBE_SQUISH
                        : hasContent() ? FFDSounds.SULFUR_CUBE_BOUNCE : FFDSounds.SULFUR_CUBE_SQUISH;
                playSound(sound, getSoundVolume(), getSoundPitch() / 0.8F);
            }
            squishTarget = -0.5F;
        } else if (!onGround && wasOnGround) {
            squishTarget = 1.0F;
        }
        wasOnGround = onGround;
        squishTarget *= 0.6F;
    }

    public void freezeWaterOnMovement() {
        BlockPos position = getPosition();
        if (position.equals(lastColdPosition)) return;
        lastColdPosition = position;
        if (!onGround || isRiding() || !ForgeEventFactory.getMobGriefingEvent(world, this)) return;

        BlockPos center = position.down();
        IBlockState ice = Blocks.FROSTED_ICE.getDefaultState();
        for (BlockPos candidate : BlockPos.getAllInBoxMutable(center.add(-3, 0, -3), center.add(3, 0, 3))) {
            double dx = candidate.getX() + 0.5D - posX;
            double dz = candidate.getZ() + 0.5D - posZ;
            if (dx * dx + dz * dz >= 9.0D || !world.isBlockLoaded(candidate)) continue;
            IBlockState state = world.getBlockState(candidate);
            Block block = state.getBlock();
            if ((block == Blocks.WATER || block == Blocks.FLOWING_WATER)
                    && state.getValue(BlockLiquid.LEVEL) == 0 && world.isAirBlock(candidate.up())
                    && world.checkNoEntityCollision(new AxisAlignedBB(candidate))
                    && world.setBlockState(candidate, ice, 3)) {
                world.scheduleUpdate(candidate, Blocks.FROSTED_ICE, MathHelper.getInt(rand, 20, 40));
                FFDVibrations.emit(world, FFDVibrations.Event.BLOCK_PLACE, candidate, this, ice);
            }
        }
    }

    @Override
    public void travel(float strafe, float vertical, float forward) {
        if (archetype == null || !isServerWorld() && !canPassengerSteer()) {
            super.travel(strafe, vertical, forward);
            return;
        }
        if (isInWater() || isInLava() || isOnLadder() || isPotionActive(MobEffects.LEVITATION)) {
            super.travel(0.0F, 0.0F, 0.0F);
            if (archetype.buoyant && (isInWater() || isInLava())) {
                Material fluid = isInWater() ? Material.WATER : Material.LAVA;
                BlockPos head = new BlockPos(posX, posY + height * 0.8F, posZ);
                double depth = world.getBlockState(head).getMaterial() == fluid ? height : 0.4D * height;
                motionY += MathHelper.clamp(depth - height * 0.2D + MathHelper.sin(ticksExisted * 0.4F) * 0.2F,
                        0.0D, 1.0D) * 0.04D;
            }
            return;
        }
        BlockPos below = new BlockPos(posX, getEntityBoundingBox().minY - 0.5000001D, posZ);
        IBlockState ground = world.getBlockState(below);
        float friction = onGround ? modifiedFriction(ground.getBlock().getSlipperiness(ground, world, below, this),
                archetype.groundFriction) : 1.0F;
        float drag = modifiedFriction(0.91F, archetype.airDrag);
        double gravity = hasNoGravity() ? 0.0D : 0.08D;
        double x = posX;
        double y = posY;
        double z = posZ;
        double vx = motionX;
        double vy = motionY;
        double vz = motionZ;
        move(MoverType.SELF, vx, vy, vz);
        if (collidedHorizontally) {
            if (Math.abs(posX - x - vx) > 1.0E-7D) motionX = -vx * archetype.bounce;
            if (Math.abs(posZ - z - vz) > 1.0E-7D) motionZ = -vz * archetype.bounce;
        }
        if (onGround && vy < -gravity && !isSneaking() && ground.getBlock() != xy177.farmersfuturedelight.common.registry.FFDBlocks.HONEY_BLOCK) {
            double impactTime = MathHelper.clamp((posY - y) / vy, 0.0D, 1.0D);
            double bounce = ground.getBlock() == Blocks.SLIME_BLOCK ? 1.0D : archetype.bounce;
            motionY = (impactTime * gravity - vy) * (1.0D + impactTime * (drag - 1.0D)) * bounce;
        }
        motionX *= friction * drag;
        motionY = (motionY - gravity) * drag;
        motionZ *= friction * drag;
    }

    public static float modifiedFriction(float original, float modifier) {
        return MathHelper.clamp(1.0F - (1.0F - original) * modifier, 0.0F, 1.0F);
    }

    public boolean explosionsEnabled() {
        GameRules rules = world.getGameRules();
        return rules.hasRule("minecraft:tnt_explodes") ? rules.getBoolean("minecraft:tnt_explodes")
                : !rules.hasRule("tntExplodes") || rules.getBoolean("tntExplodes");
    }

    public boolean prime(boolean chain) {
        if (!explosionsEnabled() || archetype == null || archetype.fuse <= 0 || fuse >= 0) return false;
        int duration = archetype.fuse;
        fuse = chain ? duration / 8 + rand.nextInt(duration / 4) : duration;
        dataManager.set(FUSE, fuse);
        setEntityInvulnerable(true);
        playSound(SoundEvents.ENTITY_TNT_PRIMED, 1.0F, 1.0F);
        return true;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (archetype == null || world.isRemote) return super.attackEntityFrom(source, amount);
        if (isEntityInvulnerable(source)) return false;
        Entity projectile = source.getImmediateSource();
        if (source.isFireDamage() || projectile instanceof EntityArrow && projectile.isBurning()) prime(false);
        else if (source.isExplosion()) prime(true);
        String type = source.getDamageType();
        if (source.isExplosion() || source.isProjectile() || source == DamageSource.FALL
                || source == DamageSource.CACTUS || source == DamageSource.ANVIL || source == DamageSource.FALLING_BLOCK
                || source == DamageSource.HOT_FLOOR || source == HOT || "mob".equals(type) || "player".equals(type)
                || "stalagmite".equals(type) || "fallingStalactite".equals(type)
                || "sweetBerryBush".equals(type) || "freeze".equals(type) || "dryout".equals(type)) {
            Entity attacker = source.getTrueSource();
            if (attacker != null) applyHit(attacker, amount);
            return true;
        }
        return super.attackEntityFrom(source, amount);
    }

    public void applyHit(Entity attacker, float damage) {
        Vec3d center = new Vec3d(posX, posY + height * 0.5D, posZ);
        Vec3d eyes = attacker.getPositionEyes(1.0F);
        Vec3d aim = attacker.getLook(1.0F).normalize();
        Vec3d difference = center.subtract(eyes);
        Vec3d direction = new Vec3d(posX - attacker.posX, 0.0D, posZ - attacker.posZ).normalize();
        double yaw = Math.atan2(aim.x * difference.z - aim.z * difference.x, aim.x * difference.x + aim.z * difference.z);
        direction = direction.rotateYaw((float) (-1.6D * yaw));
        double top = difference.addVector(0.0D, height * 0.5D, 0.0D).normalize().y;
        double bottom = difference.addVector(0.0D, -height * 0.5D, 0.0D).normalize().y;
        double transferred = top == bottom ? 0.0D
                : MathHelper.clamp((aim.y - top) / (bottom - top) * 2.0D - 1.0D, -1.0D, 1.0D) * 0.5D;
        double horizontal = archetype.horizontalPower * (1.0D - transferred);
        double vertical = archetype.verticalPower * (1.0D + transferred);
        double pitch = Math.atan2(posY - attacker.posY,
                Math.hypot(posX - attacker.posX, posZ - attacker.posZ)) * 0.8D;
        double adjustedHorizontal = horizontal * Math.cos(pitch) - vertical * Math.sin(pitch);
        double adjustedVertical = horizontal * Math.sin(pitch) + vertical * Math.cos(pitch);
        double scale = Math.max(1.0D, Math.max(Math.abs(adjustedHorizontal) / archetype.horizontalPower,
                Math.abs(adjustedVertical) / archetype.verticalPower));
        double impulse = MathHelper.sqrt(Math.max(damage, 0.0F)) * (1.0D - knockbackResistance()) / scale;
        addVelocity(direction.x * adjustedHorizontal * impulse * 0.4D, adjustedVertical * impulse * 1.2D,
                direction.z * adjustedHorizontal * impulse * 0.4D);
        playSound(archetype.hitSound, 1.0F, 1.0F);
    }

    public double knockbackResistance() {
        return getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).getAttributeValue();
    }

    @Override
    protected void collideWithEntity(Entity entity) {
        if (!(entity instanceof EntityPlayer)) {
            super.collideWithEntity(entity);
            contact(entity);
        }
    }

    @Override
    public void applyEntityCollision(Entity entity) {
        if (!(entity instanceof EntityPlayer) && !entity.isBeingRidden()) super.applyEntityCollision(entity);
    }

    @Override
    public void onCollideWithPlayer(EntityPlayer player) {
        if (archetype == null || world.isRemote || lastPlayerPush == ticksExisted) return;
        Entity pusher = player.getLowestRidingEntity();
        double dx = posX - pusher.posX;
        double dz = posZ - pusher.posZ;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance >= 1.3D || pusher.posY > posY + height || pusher.posY + pusher.height <= posY) return;
        lastPlayerPush = ticksExisted;
        double movement = Math.sqrt(pusher.getDistanceSq(pusher.prevPosX, pusher.prevPosY, pusher.prevPosZ));
        double impulse = Math.min(0.5D, movement * (player.isRiding() ? 0.32D : 0.6D)) * (1.0D - knockbackResistance());
        Vec3d push = new Vec3d(dx, 0.0D, dz).normalize().addVector(0.0D, onGround ? 0.3D : 0.0D, 0.0D)
                .scale(impulse);
        addVelocity(push.x, push.y, push.z);
        if (push.lengthSquared() > archetype.pushThreshold * archetype.pushThreshold && pushCooldown <= 0) {
            pushCooldown = archetype.pushCooldown;
            playSound(archetype.pushSound, 1.0F, 1.0F);
        }
        contact(player);
    }

    public void contact(Entity entity) {
        if (!world.isRemote && archetype != null && archetype.contactDamage > 0.0F) {
            entity.attackEntityFrom(HOT, archetype.contactDamage);
        }
    }

    @Override
    protected void onDeathUpdate() {
        if (!world.isRemote && deathTime == 19 && !isChild() && fuse < 0) {
            for (int index = 0; index < 2; index++) {
                EntitySulfurCube child = createChild(null);
                child.setLocationAndAngles(posX + (index - 0.5D) * width / 2.0D, posY + 0.5D,
                        posZ - width / 4.0D, rand.nextFloat() * 360.0F, 0.0F);
                if (hasCustomName()) child.setCustomNameTag(getCustomNameTag());
                child.setNoAI(isAIDisabled());
                if (super.isNoDespawnRequired()) child.enablePersistence();
                world.spawnEntity(child);
            }
        }
        super.onDeathUpdate();
    }

    @Override
    protected void dropFewItems(boolean recentlyHit, int looting) {
        if (hasContent()) entityDropItem(getContent(), 0.0F);
    }

    @Override
    protected int getExperiencePoints(EntityPlayer player) {
        return isChild() ? 0 : 1 + rand.nextInt(2);
    }

    @Override
    public SoundCategory getSoundCategory() {
        return SoundCategory.NEUTRAL;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return isChild() ? FFDSounds.SMALL_SULFUR_CUBE_HURT : FFDSounds.SULFUR_CUBE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return isChild() ? FFDSounds.SMALL_SULFUR_CUBE_DEATH : FFDSounds.SULFUR_CUBE_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, Block block) {
        if (!hasContent()) super.playStepSound(pos, block);
    }

    @Override
    protected float getSoundVolume() {
        return isChild() ? 0.4F : 0.8F;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setBoolean("FromBucket", fromBucket);
        tag.setBoolean("wasOnGround", wasOnGround);
        tag.setInteger("Fuse", fuse);
        tag.setInteger("PickupDelay", pickupDelay);
        if (hasContent()) tag.setTag("BodyItem", getContent().writeToNBT(new NBTTagCompound()));
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if (tag.hasKey("Health", 99)) setHealth(tag.getFloat("Health"));
        fromBucket = tag.getBoolean("FromBucket");
        wasOnGround = tag.getBoolean("wasOnGround");
        pickupDelay = tag.getInteger("PickupDelay");
        setContent(new ItemStack(tag.getCompoundTag("BodyItem")));
        fuse = tag.hasKey("Fuse", 99) ? tag.getInteger("Fuse") : -1;
        dataManager.set(FUSE, fuse);
    }

    public void writeBucket(ItemStack bucket) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("Age", getGrowingAge());
        tag.setFloat("Health", getHealth());
        tag.setBoolean("AgeLocked", FFDAgeLock.isLocked(this));
        tag.setBoolean("NoAI", isAIDisabled());
        tag.setBoolean("Silent", isSilent());
        tag.setBoolean("NoGravity", hasNoGravity());
        tag.setBoolean("Glowing", isGlowing());
        tag.setBoolean("Invulnerable", getIsInvulnerable());
        if (hasContent()) tag.setTag("BodyItem", getContent().writeToNBT(new NBTTagCompound()));
        bucket.setTagInfo("BucketEntityTag", tag);
        if (hasCustomName()) bucket.setStackDisplayName(getCustomNameTag());
    }

    public void readBucket(ItemStack bucket) {
        NBTTagCompound root = bucket.getTagCompound();
        if (root != null && root.hasKey("BucketEntityTag", 10)) {
            NBTTagCompound tag = root.getCompoundTag("BucketEntityTag");
            setGrowingAge(tag.getInteger("Age"));
            if (tag.hasKey("Health", 99)) setHealth(tag.getFloat("Health"));
            FFDAgeLock.applyState(this, tag.getBoolean("AgeLocked"), 0);
            setNoAI(tag.getBoolean("NoAI"));
            setSilent(tag.getBoolean("Silent"));
            setNoGravity(tag.getBoolean("NoGravity"));
            setGlowing(tag.getBoolean("Glowing"));
            setEntityInvulnerable(tag.getBoolean("Invulnerable"));
            setContent(new ItemStack(tag.getCompoundTag("BodyItem")));
        }
        if (bucket.hasDisplayName()) setCustomNameTag(bucket.getDisplayName());
        fromBucket = true;
    }
}
