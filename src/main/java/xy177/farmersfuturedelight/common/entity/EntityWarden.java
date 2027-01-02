package xy177.farmersfuturedelight.common.entity;

import net.minecraft.block.Block;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNavigateGround;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.FFDEntityLootTables;
import xy177.farmersfuturedelight.common.network.FFDNetwork;
import xy177.farmersfuturedelight.common.potion.PotionDarkness;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations.Emission;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations.Event;
import xy177.farmersfuturedelight.common.vibration.SculkVibrationQueue;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

public final class EntityWarden extends EntityMob implements FFDVibrations.PersistentReceiver {
    private static final DataParameter<Byte> ACTION = EntityDataManager.createKey(EntityWarden.class, DataSerializers.BYTE);
    private static final DataParameter<Integer> ACTION_START = EntityDataManager.createKey(EntityWarden.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> ANGER = EntityDataManager.createKey(EntityWarden.class, DataSerializers.VARINT);
    private static final int ANGRY = 80;
    private static final int MAX_ANGER = 150;
    private static final int DIG_COOLDOWN = 1200;
    private static final int SONIC_WINDUP = 34;
    private static final double SONIC_HORIZONTAL_RANGE = 15.0D;
    private static final double SONIC_VERTICAL_RANGE = 20.0D;
    private static final float BODY_WIDTH = 0.9F;
    private static final float BODY_HEIGHT = 2.9F;
    private static final int EMERGENCE_HORIZONTAL = 5;
    private static final int EMERGENCE_VERTICAL = 6;
    private final Map<UUID, Integer> anger = new HashMap<>();
    private final SculkVibrationQueue vibrations = new SculkVibrationQueue();
    private BlockPos receiverPosition;
    private BlockPos disturbance;
    private long disturbanceEnds;
    private long vibrationReady;
    private long recentProjectileEnds;
    private long touchReady;
    private long actionEnds;
    private long digReady;
    private long meleeReady;
    private long sonicReady;
    private boolean sonicReleased;
    private UUID attackTargetId;
    private long sniffReady;
    private long nextWalk;
    private int heartAnimation;
    private int previousHeartAnimation;
    private int tendrilAnimation;
    private int previousTendrilAnimation;

    public EntityWarden(World world) {
        super(world);
        setSize(BODY_WIDTH, BODY_HEIGHT);
        stepHeight = 1.0F;
        isImmuneToFire = true;
        experienceValue = 5;
        ((PathNavigateGround) getNavigator()).setCanSwim(true);
        digReady = world.getTotalWorldTime() + DIG_COOLDOWN;
        sniffReady = world.getTotalWorldTime() + 100 + rand.nextInt(81);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(ACTION, (byte) Action.IDLE.ordinal());
        dataManager.register(ACTION_START, 0);
        dataManager.register(ANGER, 0);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(500.0D);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.3D);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0D);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(30.0D);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24.0D);
    }

    public static boolean tryEmerge(WorldServer world, BlockPos origin) {
        if (FFDConfig.wardenMode == FFDConfig.FeatureMode.DISABLED) return false;
        if (hasNearbyWarden(world, origin)) return false;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int attempt = 0; attempt < 20; attempt++) {
            int blockX = origin.getX() + world.rand.nextInt(2 * EMERGENCE_HORIZONTAL + 1) - EMERGENCE_HORIZONTAL;
            int blockZ = origin.getZ() + world.rand.nextInt(2 * EMERGENCE_HORIZONTAL + 1) - EMERGENCE_HORIZONTAL;
            for (int blockY = origin.getY() + EMERGENCE_VERTICAL; blockY >= origin.getY() - EMERGENCE_VERTICAL; blockY--) {
                cursor.setPos(blockX, blockY, blockZ);
                BlockPos below = cursor.down();
                if (!world.isBlockLoaded(cursor, false) || !world.getWorldBorder().contains(cursor)
                        || FFDHeightHooks.isOutsideBuildHeight(world, below)
                        || FFDHeightHooks.isOutsideBuildHeight(world, cursor.up(2))) continue;
                if (world.getBlockState(below).getBlockFaceShape(world, below, EnumFacing.UP) != BlockFaceShape.SOLID) continue;
                AxisAlignedBB bounds = new AxisAlignedBB(blockX + 0.05D, blockY, blockZ + 0.05D,
                        blockX + 0.95D, blockY + BODY_HEIGHT, blockZ + 0.95D);
                if (!world.getCollisionBoxes(null, bounds).isEmpty() || world.containsAnyLiquid(bounds)
                        || !world.checkNoEntityCollision(bounds)) continue;
                EntityWarden warden = new EntityWarden(world);
                warden.setLocationAndAngles(blockX + 0.5D, blockY, blockZ + 0.5D, world.rand.nextFloat() * 360.0F, 0.0F);
                warden.onInitialSpawn(world.getDifficultyForLocation(cursor), null);
                warden.begin(Action.EMERGING, world.getTotalWorldTime());
                if (world.spawnEntity(warden)) {
                    warden.playSound(FFDSounds.WARDEN_EMERGE, 5.0F, 1.0F);
                    return true;
                }
                break;
            }
        }
        return false;
    }

    public static boolean hasNearbyWarden(WorldServer world, BlockPos origin) {
        return hasNearbyWarden(world, origin, bounds -> {
        });
    }

    public static boolean hasNearbyWarden(WorldServer world, BlockPos origin, Consumer<AxisAlignedBB> scan) {
        AxisAlignedBB bounds = new AxisAlignedBB(origin).grow(23.5D);
        scan.accept(bounds);
        return !world.getEntitiesWithinAABB(EntityWarden.class, bounds, Entity::isEntityAlive).isEmpty();
    }

    public static void planEmergence(WorldServer world, BlockPos origin, Consumer<AxisAlignedBB> scan,
                                     Consumer<AxisAlignedBB> collision) {
        if (FFDConfig.wardenMode == FFDConfig.FeatureMode.DISABLED || hasNearbyWarden(world, origin, scan)) return;
        // Vanilla collision scanning samples a one-block border around each candidate body.
        int horizontal = EMERGENCE_HORIZONTAL + 1;
        collision.accept(new AxisAlignedBB(origin.add(-horizontal, -EMERGENCE_VERTICAL - 1, -horizontal),
            origin.add(horizontal + 1, EMERGENCE_VERTICAL + (int) Math.ceil(BODY_HEIGHT) + 1, horizontal + 1)));
    }

    @Override
    public boolean getCanSpawnHere() {
        return false;
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    public static boolean isTargetableSource(World world, @Nullable Entity entity) {
        if (!(entity instanceof EntityLivingBase) || entity.world != world || !entity.isEntityAlive()
                || entity instanceof EntityWarden || entity instanceof EntityArmorStand
            || entity.isEntityInvulnerable(DamageSource.GENERIC)
                || !world.getWorldBorder().contains(entity.getEntityBoundingBox())) return false;
        return !(entity instanceof EntityPlayer) || !((EntityPlayer) entity).isSpectator()
                && !((EntityPlayer) entity).capabilities.disableDamage;
    }

    public boolean canTarget(@Nullable Entity entity) {
        return isTargetableSource(world, entity) && !isOnSameTeam(entity);
    }

    @Override
    protected void updateAITasks() {
        super.updateAITasks();
        if (!(world instanceof WorldServer)) return;
        WorldServer server = (WorldServer) world;
        long now = world.getTotalWorldTime();
        trackReceiver();
        if ((ticksExisted + getEntityId()) % 120 == 0) {
            PotionDarkness.applyAround(server, getPositionVector(), this, 20);
        }
        if (ticksExisted % 20 == 0) decayAnger(server);
        SculkVibrationQueue.Signal signal = vibrations.tick(server, vibrationPosition());
        if (signal != null && !isBurrowing()) hear(server, signal, now);
        Action action = getAction();
        if (action != Action.IDLE) {
            if (action == Action.SONIC && !sonicReleased
                    && now >= actionEnds - (Action.SONIC.duration - SONIC_WINDUP) && now < actionEnds) {
                sonicReleased = true;
                sonicStrike(getAttackTarget());
            }
            if (now < actionEnds) {
                if (action == Action.ROARING || action == Action.SONIC) face(getAttackTarget());
                if (action != Action.MELEE) return;
            } else if (action == Action.DIGGING) {
                setDead();
                return;
            } else {
                begin(Action.IDLE, now);
                if (action == Action.SNIFFING) finishSniff(now);
                if (action == Action.SONIC) sonicReady = now + 40;
            }
        }
        EntityLivingBase target = getAttackTarget();
        if (!validAttackTarget(target)) {
            if (target != null) setAttackTarget(null);
            EntityLivingBase suspect = angryTarget(server);
            if (suspect != null) {
                setAttackTarget(suspect);
                face(suspect);
                begin(Action.ROARING, now);
                playSound(FFDSounds.WARDEN_ROAR, 3.0F, 1.0F);
                return;
            }
            investigate(now);
            return;
        }
        digReady = now + DIG_COOLDOWN;
        fight(target, now);
    }

    public void fight(EntityLivingBase target, long now) {
        face(target);
        double reach = width * 2.0F;
        if (getDistanceSq(target) <= reach * reach + target.width && getEntitySenses().canSee(target)) {
            getNavigator().clearPath();
            if (now >= meleeReady) {
                meleeReady = now + 18;
                sonicReady = now + 200;
                begin(Action.MELEE, now);
                attackEntityAsMob(target);
                playSound(FFDSounds.WARDEN_ATTACK, 1.0F, 1.0F);
            }
        } else if (now >= sonicReady && inSonicRange(target)) {
            begin(Action.SONIC, now);
            playSound(FFDSounds.WARDEN_SONIC_CHARGE, 3.0F, 1.0F);
        } else if (now >= nextWalk) {
            nextWalk = now + 8;
            getNavigator().tryMoveToEntityLiving(target, 1.2D);
        }
    }

    @Override
    public void setAttackTarget(@Nullable EntityLivingBase target) {
        if (target != getAttackTarget()) {
            super.setAttackTarget(target);
            attackTargetId = target == null ? null : target.getUniqueID();
            if (target != null) sonicReady = world.getTotalWorldTime() + 200;
        }
    }

    @Override
    @Nullable
    public EntityLivingBase getAttackTarget() {
        EntityLivingBase target = super.getAttackTarget();
        if (target != null || attackTargetId == null || !(world instanceof WorldServer)) return target;
        Entity resolved = ((WorldServer) world).getEntityFromUuid(attackTargetId);
        if (!(resolved instanceof EntityLivingBase)) return null;
        super.setAttackTarget((EntityLivingBase) resolved);
        return (EntityLivingBase) resolved;
    }

    public void investigate(long now) {
        if (!hasCustomName() && now >= digReady) {
            if (!getNavigator().noPath() || !(onGround || isInWater() || isInLava())) return;
            if (isInWater() || isInLava()) {
                playSound(FFDSounds.WARDEN_AGITATED, 5.0F, 1.0F);
                setDead();
            } else {
                begin(Action.DIGGING, now);
                playSound(FFDSounds.WARDEN_DIG, 5.0F, 1.0F);
            }
            return;
        }
        if (disturbance != null) {
            if (now >= disturbanceEnds || disturbance.distanceSq(posX, posY, posZ) < 2.0D) {
                disturbance = null;
            } else {
                if (now >= nextWalk) {
                    nextWalk = now + 10;
                    getNavigator().tryMoveToXYZ(disturbance.getX() + 0.5D, disturbance.getY(),
                            disturbance.getZ() + 0.5D, 0.7D);
                }
                return;
            }
        }
        if (now >= sniffReady && nearestLiving(24.0D, 24.0D) != null) {
            begin(Action.SNIFFING, now);
            playSound(FFDSounds.WARDEN_SNIFF, 5.0F, 1.0F);
            return;
        }
        if (getNavigator().noPath() && now >= nextWalk) {
            nextWalk = now + 30 + rand.nextInt(41);
            Vec3d destination = RandomPositionGenerator.findRandomTarget(this, 8, 5);
            if (destination != null) getNavigator().tryMoveToXYZ(destination.x, destination.y, destination.z, 0.5D);
        }
    }

    public void finishSniff(long now) {
        sniffReady = now + 100 + rand.nextInt(101);
        EntityLivingBase nearby = nearestLiving(6.0D, 20.0D);
        if (nearby != null) {
            addAnger(nearby, 35);
            remember(nearby.getPosition(), now);
        }
    }

    @Nullable
    public EntityLivingBase nearestLiving(double horizontal, double vertical) {
        AxisAlignedBB search = getEntityBoundingBox().grow(horizontal, vertical, horizontal);
        List<EntityLivingBase> entities = world.getEntitiesWithinAABB(EntityLivingBase.class, search, this::canTarget);
        EntityLivingBase nearest = null;
        double best = Double.MAX_VALUE;
        for (EntityLivingBase entity : entities) {
            double distance = getDistanceSq(entity);
            if (distance < best) {
                best = distance;
                nearest = entity;
            }
        }
        return nearest;
    }

    public void face(@Nullable EntityLivingBase target) {
        if (target != null) getLookHelper().setLookPositionWithEntity(target, 30.0F, 30.0F);
    }

    @Override
    public boolean attackEntityAsMob(@Nonnull Entity target) {
        EntityPlayer player = target instanceof EntityPlayer ? (EntityPlayer) target : null;
        boolean shielded = player != null && player.isActiveItemStackBlocking()
                && player.getActiveItemStack().getItem() == Items.SHIELD
                && new Vec3d(posX - player.posX, 0.0D, posZ - player.posZ).dotProduct(player.getLookVec()) > 0.0D;
        boolean attacked = super.attackEntityAsMob(target);
        if (shielded) {
            player.getCooldownTracker().setCooldown(Items.SHIELD, 100);
            player.resetActiveHand();
            world.setEntityState(player, (byte) 30);
        }
        if (attacked && target instanceof EntityLivingBase) {
            ((EntityLivingBase) target).knockBack(this, 1.5F, posX - target.posX, posZ - target.posZ);
        }
        return attacked;
    }

    public boolean inSonicRange(EntityLivingBase target) {
        double deltaX = target.posX - posX;
        double deltaZ = target.posZ - posZ;
        return deltaX * deltaX + deltaZ * deltaZ <= SONIC_HORIZONTAL_RANGE * SONIC_HORIZONTAL_RANGE
                && Math.abs(target.posY - posY) <= SONIC_VERTICAL_RANGE;
    }

    public void sonicStrike(@Nullable EntityLivingBase target) {
        if (!canTarget(target) || !inSonicRange(target)) return;
        Vec3d start = getPositionVector().addVector(0.0D, 1.6D, 0.0D);
        Vec3d direction = target.getPositionEyes(1.0F).subtract(start);
        FFDNetwork.sendSonicBoom(world, start, direction);
        playSound(FFDSounds.WARDEN_SONIC_BOOM, 3.0F, 1.0F);
        DamageSource hit = new EntityDamageSource("sonic_boom", this).setDamageBypassesArmor()
                .setDamageIsAbsolute().setDifficultyScaled();
        if (target.attackEntityFrom(hit, 10.0F)) {
            Vec3d normal = direction.normalize();
            double factor = 1.0D - target.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).getAttributeValue();
            target.addVelocity(normal.x * 2.5D * factor, normal.y * 0.5D * factor, normal.z * 2.5D * factor);
        }
    }

    @Override
    public boolean attackEntityFrom(@Nonnull DamageSource source, float amount) {
        if (isBurrowing() && !source.canHarmInCreative()) return false;
        boolean attacked = super.attackEntityFrom(source, amount);
        Entity attacker = source.getTrueSource();
        if (!world.isRemote && attacked && isEntityAlive() && !isAIDisabled() && canTarget(attacker)) {
            addAnger(attacker, 100);
            if (getAttackTarget() == null && (attacker == source.getImmediateSource() || getDistanceSq(attacker) < 25.0D)) {
                setAttackTarget((EntityLivingBase) attacker);
            }
        }
        return attacked;
    }

    @Override
    public void applyEntityCollision(@Nonnull Entity other) {
        if (isBurrowing()) return;
        super.applyEntityCollision(other);
        long now = world.getTotalWorldTime();
        if (!world.isRemote && !isAIDisabled() && now >= touchReady && canTarget(other)) {
            touchReady = now + 20;
            addAnger(other, 35);
            if (getAttackTarget() == null) remember(other.getPosition(), now);
        }
    }

    public void addAnger(@Nullable Entity entity, int amount) {
        if (!canTarget(entity)) return;
        UUID id = entity.getUniqueID();
        anger.put(id, Math.min(MAX_ANGER, anger.getOrDefault(id, 0) + amount));
        digReady = world.getTotalWorldTime() + DIG_COOLDOWN;
        syncAnger();
    }

    public void decayAnger(WorldServer world) {
        Iterator<Map.Entry<UUID, Integer>> entries = anger.entrySet().iterator();
        while (entries.hasNext()) {
            Map.Entry<UUID, Integer> entry = entries.next();
            Entity entity = world.getEntityFromUuid(entry.getKey());
            int remaining = entry.getValue() - 1;
            if (remaining <= 0 || entity != null && !canTarget(entity)) entries.remove();
            else entry.setValue(remaining);
        }
        syncAnger();
    }

    public void syncAnger() {
        int maximum = 0;
        for (int value : anger.values()) maximum = Math.max(maximum, value);
        dataManager.set(ANGER, maximum);
    }

    public boolean validAttackTarget(@Nullable EntityLivingBase target) {
        return canTarget(target) && anger.getOrDefault(target.getUniqueID(), 0) >= ANGRY
                && getDistanceSq(target) <= 40.0D * 40.0D;
    }

    @Nullable
    public EntityLivingBase angryTarget(WorldServer world) {
        EntityLivingBase best = null;
        int highest = ANGRY - 1;
        for (Map.Entry<UUID, Integer> entry : anger.entrySet()) {
            if (entry.getValue() < ANGRY) continue;
            Entity entity = world.getEntityFromUuid(entry.getKey());
            if (!canTarget(entity) || getDistanceSq(entity) > 40.0D * 40.0D) continue;
            boolean player = entity instanceof EntityPlayer;
            boolean bestPlayer = best instanceof EntityPlayer;
            if (best == null || player && !bestPlayer || player == bestPlayer && entry.getValue() > highest) {
                highest = entry.getValue();
                best = (EntityLivingBase) entity;
            }
        }
        return best;
    }

    public void hear(WorldServer world, SculkVibrationQueue.Signal signal, long now) {
        vibrationReady = now + 40;
        world.setEntityState(this, (byte) 61);
        playSound(FFDSounds.WARDEN_TENDRIL_CLICKS, 5.0F, getSoundPitch());
        Entity heard = signal.source(world);
        BlockPos suspicious = new BlockPos(signal.origin);
        if (signal.event == Event.PROJECTILE_LAND) {
            if (canTarget(heard) && getDistanceSq(heard) < 900.0D) {
                boolean repeated = now < recentProjectileEnds;
                addAnger(heard, repeated ? 35 : 10);
                if (repeated) suspicious = heard.getPosition();
            }
            recentProjectileEnds = now + 100;
        } else {
            addAnger(heard, 35);
        }
        if (getAttackTarget() == null && getAngerLevel() < ANGRY) remember(suspicious, now);
    }

    public void remember(BlockPos pos, long now) {
        if (!world.getWorldBorder().contains(pos)) return;
        disturbance = pos.toImmutable();
        disturbanceEnds = now + 100;
        digReady = now + DIG_COOLDOWN;
        nextWalk = now;
    }

    @Override
    public BlockPos vibrationPosition() {
        return new BlockPos(posX, posY + getEyeHeight(), posZ);
    }

    @Override
    public int vibrationRadius() {
        return 16;
    }

    @Override
    public boolean canTriggerAvoidVibration() {
        return isEntityAlive() && vibrations.canReceive();
    }

    @Override
    public boolean accepts(Event event, int frequency, BlockPos origin, @Nullable Entity source) {
        return couldAccept(event, frequency, origin, source);
    }

    @Override
    public boolean couldAccept(Event event, int frequency, BlockPos origin, @Nullable Entity source) {
        return listeningFor(event, origin, source, world.getTotalWorldTime());
    }

    @Override
    public boolean acceptsAt(Event event, int frequency, BlockPos origin, @Nullable Entity source, long tick) {
        return listeningFor(event, origin, source, tick);
    }

    @Override
    public boolean couldAcceptAt(Event event, int frequency, BlockPos origin, @Nullable Entity source, long tick) {
        return listeningFor(event, origin, source, tick);
    }

    private boolean listeningFor(Event event, BlockPos origin, @Nullable Entity source, long tick) {
        return isListening(event, origin, tick) && (!(source instanceof EntityLivingBase) || canTarget(source));
    }

    public boolean acceptsPrepared(Emission emission, BlockPos origin) {
        if (!isListening(emission.event, origin, emission.tick)) return false;
        if (!emission.wardenChecksLivingSource) return true;
        if (!emission.wardenSourceEligible) return false;
        Team team = getTeam();
        return team == null || !team.getName().equals(emission.wardenSourceTeam);
    }

    private boolean isListening(Event event, BlockPos origin, long tick) {
        return event != Event.FLAP && isEntityAlive() && !isAIDisabled() && !isBurrowing()
            && tick >= vibrationReady && vibrations.canReceive()
            && world.getWorldBorder().contains(origin);
    }

    @Override
    public void offer(Event event, int frequency, Vec3d origin, @Nullable Entity source, float distance, long tick) {
        vibrations.offer(event, frequency, origin, source, distance, tick);
    }

    @Override
    public void offerPrepared(Emission emission, @Nullable Entity source, float distance) {
        vibrations.offerSource(emission.event, emission.frequency, emission.origin, emission.sourceId, distance, emission.tick);
    }

    @Override
    public NBTTagCompound vibrationState() {
        NBTTagCompound state = new NBTTagCompound();
        state.setLong("VibrationReady", vibrationReady);
        state.setTag("Vibrations", vibrations.write());
        return state;
    }

    @Override
    public void restoreVibrationState(NBTTagCompound state) {
        vibrationReady = state.getLong("VibrationReady");
        vibrations.restore(state.getCompoundTag("Vibrations"));
    }

    public void trackReceiver() {
        BlockPos pos = vibrationPosition();
        if (receiverPosition != null && receiverPosition.getX() >> 4 == pos.getX() >> 4
                && receiverPosition.getZ() >> 4 == pos.getZ() >> 4) return;
        untrackReceiver();
        FFDVibrations.track(world, this);
        receiverPosition = pos;
    }

    public void untrackReceiver() {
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

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!world.isRemote || !isEntityAlive()) return;
        int heartbeatInterval = 40 - MathHelper.floor(30.0F * Math.min(1.0F, getAngerLevel() / (float) ANGRY));
        if (ticksExisted % heartbeatInterval == 0) {
            heartAnimation = 10;
            if (!isSilent()) {
                world.playSound(posX, posY, posZ, FFDSounds.WARDEN_HEARTBEAT, getSoundCategory(),
                        5.0F, getSoundPitch(), false);
            }
        }
        previousHeartAnimation = heartAnimation;
        previousTendrilAnimation = tendrilAnimation;
        if (heartAnimation > 0) --heartAnimation;
        if (tendrilAnimation > 0) --tendrilAnimation;
        if (isBurrowing() && getActionAge(0.0F) < 90.0F) spawnBurrowingParticles();
    }

    public void spawnBurrowingParticles() {
        IBlockState floor = world.getBlockState(new BlockPos(posX, posY - 0.2D, posZ));
        if (floor.getRenderType() == EnumBlockRenderType.INVISIBLE) return;
        int stateId = Block.getStateId(floor);
        for (int index = 0; index < 30; ++index) {
            world.spawnParticle(EnumParticleTypes.BLOCK_CRACK,
                    posX + (rand.nextDouble() - 0.5D) * 1.4D, posY,
                    posZ + (rand.nextDouble() - 0.5D) * 1.4D, 0.0D, 0.0D, 0.0D, stateId);
        }
    }

    @Override
    public void handleStatusUpdate(byte status) {
        if (status == 61) tendrilAnimation = 10;
        else super.handleStatusUpdate(status);
    }

    public float getTendrilAnimation(float partialTicks) {
        return (previousTendrilAnimation + (tendrilAnimation - previousTendrilAnimation) * partialTicks) * 0.1F;
    }

    public int getAngerLevel() {
        return dataManager.get(ANGER);
    }

    public float getHeartAnimation(float partialTicks) {
        return (previousHeartAnimation + (heartAnimation - previousHeartAnimation) * partialTicks) * 0.1F;
    }

    public Action getAction() {
        return Action.VALUES[dataManager.get(ACTION)];
    }

    public float getActionAge(float partialTicks) {
        int elapsed = (int) world.getTotalWorldTime() - dataManager.get(ACTION_START);
        return Math.max(0.0F, elapsed + partialTicks);
    }

    public boolean isBurrowing() {
        Action action = getAction();
        return action == Action.EMERGING || action == Action.DIGGING;
    }

    public void begin(Action action, long now) {
        dataManager.set(ACTION, (byte) action.ordinal());
        dataManager.set(ACTION_START, (int) now);
        actionEnds = action == Action.IDLE ? 0 : now + action.duration;
        if (action == Action.SONIC) sonicReleased = false;
        updateBodySize();
        if (action != Action.IDLE && action != Action.MELEE) getNavigator().clearPath();
    }

    @Override
    public void notifyDataManagerChange(@Nonnull DataParameter<?> parameter) {
        super.notifyDataManagerChange(parameter);
        if (ACTION.equals(parameter)) updateBodySize();
    }

    public void updateBodySize() {
        setSize(BODY_WIDTH, isBurrowing() ? 1.0F : BODY_HEIGHT);
    }

    @Override
    public boolean canBePushed() {
        return !isBurrowing() && super.canBePushed();
    }

    @Override
    public boolean startRiding(@Nonnull Entity vehicle, boolean force) {
        return false;
    }

    @Override
    public float getEyeHeight() {
        return isBurrowing() ? 0.85F : 2.5F;
    }

    @Override
    protected ResourceLocation getLootTable() {
        return FFDEntityLootTables.WARDEN;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        if (getAction() != Action.IDLE) return null;
        return getAngerLevel() >= ANGRY ? FFDSounds.WARDEN_ANGRY
                : getAngerLevel() >= 40 ? FFDSounds.WARDEN_LISTENING_ANGRY : FFDSounds.WARDEN_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(@Nonnull DamageSource source) {
        return FFDSounds.WARDEN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return FFDSounds.WARDEN_DEATH;
    }

    @Override
    protected void playStepSound(@Nonnull BlockPos pos, @Nonnull Block block) {
        if (!isBurrowing()) playSound(FFDSounds.WARDEN_STEP, 1.0F, 1.0F);
    }

    @Override
    public void writeEntityToNBT(@Nonnull NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setLong("DigReady", digReady);
        tag.setLong("SniffReady", sniffReady);
        tag.setLong("VibrationReady", vibrationReady);
        tag.setLong("RecentProjectileEnds", recentProjectileEnds);
        tag.setLong("SonicReady", sonicReady);
        tag.setBoolean("SonicReleased", sonicReleased);
        if (attackTargetId != null) tag.setUniqueId("AttackTarget", attackTargetId);
        tag.setLong("ActionEnds", actionEnds);
        tag.setInteger("ActionStart", dataManager.get(ACTION_START));
        tag.setString("Action", getAction().name());
        if (disturbance != null) {
            tag.setLong("Disturbance", disturbance.toLong());
            tag.setLong("DisturbanceEnds", disturbanceEnds);
        }
        NBTTagList suspects = new NBTTagList();
        for (Map.Entry<UUID, Integer> entry : anger.entrySet()) {
            NBTTagCompound suspect = new NBTTagCompound();
            suspect.setUniqueId("Id", entry.getKey());
            suspect.setInteger("Anger", entry.getValue());
            suspects.appendTag(suspect);
        }
        tag.setTag("Suspects", suspects);
        tag.setTag("Vibrations", vibrations.write());
    }

    @Override
    public void readEntityFromNBT(@Nonnull NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if (tag.hasKey("DigReady")) digReady = tag.getLong("DigReady");
        if (tag.hasKey("SniffReady")) sniffReady = tag.getLong("SniffReady");
        vibrationReady = tag.getLong("VibrationReady");
        recentProjectileEnds = tag.getLong("RecentProjectileEnds");
        sonicReady = tag.getLong("SonicReady");
        sonicReleased = tag.getBoolean("SonicReleased");
        attackTargetId = tag.hasUniqueId("AttackTarget") ? tag.getUniqueId("AttackTarget") : null;
        actionEnds = tag.getLong("ActionEnds");
        dataManager.set(ACTION, (byte) Action.read(tag.getString("Action")).ordinal());
        dataManager.set(ACTION_START, tag.getInteger("ActionStart"));
        updateBodySize();
        disturbance = tag.hasKey("Disturbance") ? BlockPos.fromLong(tag.getLong("Disturbance")) : null;
        disturbanceEnds = tag.getLong("DisturbanceEnds");
        anger.clear();
        NBTTagList suspects = tag.getTagList("Suspects", 10);
        for (int index = 0; index < suspects.tagCount(); index++) {
            NBTTagCompound suspect = suspects.getCompoundTagAt(index);
            if (suspect.hasUniqueId("Id") && suspect.getInteger("Anger") > 0) {
                anger.put(suspect.getUniqueId("Id"), Math.min(MAX_ANGER, suspect.getInteger("Anger")));
            }
        }
        syncAnger();
        vibrations.read(tag.getCompoundTag("Vibrations"));
    }

    public enum Action {
        IDLE(0), EMERGING(134), DIGGING(100), SNIFFING(84), ROARING(84), MELEE(18), SONIC(60);

        private static final Action[] VALUES = values();
        private final int duration;

        Action(int duration) {
            this.duration = duration;
        }

        public static Action read(String name) {
            for (Action action : VALUES) if (action.name().equals(name)) return action;
            return IDLE;
        }
    }
}
