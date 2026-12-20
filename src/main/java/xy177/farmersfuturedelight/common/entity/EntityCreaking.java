package xy177.farmersfuturedelight.common.entity;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.block.BlockCreakingHeart;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.tile.TileEntityCreakingHeart;

public final class EntityCreaking extends EntityMob {
    private static final DataParameter<Boolean> ACTIVE = EntityDataManager.createKey(EntityCreaking.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> MOVING = EntityDataManager.createKey(EntityCreaking.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> TEARING_DOWN = EntityDataManager.createKey(EntityCreaking.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Integer> ATTACK = EntityDataManager.createKey(EntityCreaking.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> INVULNERABLE = EntityDataManager.createKey(EntityCreaking.class, DataSerializers.VARINT);
    private BlockPos heart;
    private int attackDelay;
    private int stuckTicks;
    private int nextDeathBlink;
    private boolean deathEyes;

    public EntityCreaking(World world) {
        super(world);
        setSize(0.9F, 2.7F);
        stepHeight = 1.0625F;
        experienceValue = 0;
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(ACTIVE, false);
        dataManager.register(MOVING, true);
        dataManager.register(TEARING_DOWN, false);
        dataManager.register(ATTACK, -1);
        dataManager.register(INVULNERABLE, -1);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(1.0D);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.4D);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3.0D);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32.0D);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(8, new EntityAIWanderAvoidWater(this, 0.3D) {
            @Override
            public boolean shouldExecute() {
                return canMove() && getAttackTarget() == null && super.shouldExecute();
            }

            @Override
            public boolean shouldContinueExecuting() {
                return canMove() && getAttackTarget() == null && super.shouldContinueExecuting();
            }
        });
    }

    public boolean canMove() {
        return dataManager.get(MOVING) && !dataManager.get(TEARING_DOWN);
    }

    public boolean isActive() {
        return dataManager.get(ACTIVE);
    }

    public boolean isTearingDown() {
        return dataManager.get(TEARING_DOWN);
    }

    @Nullable
    public BlockPos getHeart() {
        return heart;
    }

    public void bind(BlockPos pos) {
        heart = pos.toImmutable();
        isImmuneToFire = true;
        enablePersistence();
    }

    public static boolean isTargetable(EntityPlayer player) {
        return player.isEntityAlive() && !player.isSpectator() && !player.capabilities.disableDamage;
    }

    public boolean isWatchedBy(EntityPlayer player) {
        Vec3d eye = player.getPositionEyes(1.0F);
        Vec3d look = player.getLook(1.0F).normalize();
        for (double y : new double[]{getEyeHeight(), height * 0.5D, 0.0D}) {
            Vec3d position = new Vec3d(posX, posY + y, posZ);
            Vec3d difference = position.subtract(eye);
            double distance = difference.lengthVector();
            if (distance > 0.0D && look.dotProduct(difference.scale(1.0D / distance)) > 1.0D - 0.5D / distance
                    && world.rayTraceBlocks(eye, position, false, true, false) == null) {
                return true;
            }
        }
        return false;
    }

    public boolean checkMovement() {
        List<EntityPlayer> players = world.getEntitiesWithinAABB(EntityPlayer.class,
                getEntityBoundingBox().grow(32.0D), candidate -> candidate != null && isTargetable(candidate))
                .stream()
                .filter(candidate -> getDistanceSq(candidate) <= 32.0D * 32.0D && canEntityBeSeen(candidate))
                .sorted(Comparator.comparingDouble(this::getDistanceSq))
                .collect(Collectors.toList());
        boolean active = isActive();
        for (EntityPlayer player : players) {
            boolean pumpkin = player.getItemStackFromSlot(EntityEquipmentSlot.HEAD).getItem()
                    == Item.getItemFromBlock(Blocks.PUMPKIN);
            if ((!active || !pumpkin) && isWatchedBy(player)) {
                if (!active && getDistanceSq(player) < 144.0D) {
                    setAttackTarget(player);
                    dataManager.set(ACTIVE, true);
                    playSound(FFDSounds.CREAKING_ACTIVATE, 1.0F, 1.0F);
                    return false;
                }
                if (active) {
                    return false;
                }
            }
        }
        if (active && players.isEmpty()) {
            setAttackTarget(null);
            dataManager.set(ACTIVE, false);
            playSound(FFDSounds.CREAKING_DEACTIVATE, 1.0F, 1.0F);
        } else if (active && !players.contains(getAttackTarget())) {
            setAttackTarget(players.get(0));
        }
        return true;
    }

    @Override
    public void onLivingUpdate() {
        if (!world.isRemote) {
            boolean movable = !isTearingDown() && checkMovement();
            if (movable != dataManager.get(MOVING)) {
                dataManager.set(MOVING, movable);
                playSound(movable ? FFDSounds.CREAKING_UNFREEZE : FFDSounds.CREAKING_FREEZE, 1.0F, 1.0F);
            }
            if (!movable) {
                getNavigator().clearPath();
            }
        }
        if (!canMove()) {
            moveForward = 0.0F;
            moveStrafing = 0.0F;
            motionX = 0.0D;
            motionZ = 0.0D;
        }
        super.onLivingUpdate();
    }

    @Override
    protected void updateAITasks() {
        super.updateAITasks();
        if (attackDelay > 0) {
            attackDelay--;
        }
        EntityLivingBase target = getAttackTarget();
        if (!canMove() || target == null) {
            return;
        }
        if (heart != null && heart.distanceSq(target.posX, target.posY, target.posZ) > 32.0D * 32.0D) {
            getNavigator().clearPath();
            return;
        }
        getLookHelper().setLookPositionWithEntity(target, 30.0F, 30.0F);
        if (ticksExisted % 5 == 0) {
            getNavigator().tryMoveToEntityLiving(target, 1.0D);
        }
        double reach = width * 2.0F;
        if (attackDelay == 0 && getDistanceSq(target) <= reach * reach + target.width) {
            attackDelay = 40;
            attackEntityAsMob(target);
        }
    }

    @Override
    public boolean attackEntityAsMob(Entity target) {
        boolean hit = super.attackEntityAsMob(target);
        if (hit && !world.isRemote) {
            setAnimation(ATTACK, (byte) 4);
            playSound(FFDSounds.CREAKING_ATTACK, 1.0F, 1.0F);
        }
        return hit;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (heart == null || source == DamageSource.OUT_OF_WORLD) {
            return super.attackEntityFrom(source, amount);
        }
        if (world.isRemote || isTearingDown() || isEntityInvulnerable(source) || animationAge(INVULNERABLE) < 8.0F) {
            return false;
        }
        Entity attacker = source.getTrueSource();
        if (!(attacker instanceof EntityLivingBase)) {
            return false;
        }
        setAnimation(INVULNERABLE, (byte) 66);
        if (world.isBlockLoaded(heart)) {
            TileEntity tile = world.getTileEntity(heart);
            if (tile instanceof TileEntityCreakingHeart && ((TileEntityCreakingHeart) tile).owns(this)) {
                if (attacker instanceof EntityPlayer) {
                    ((TileEntityCreakingHeart) tile).onProtectorHurt(this);
                }
                playSound(FFDSounds.CREAKING_SWAY, 1.0F, 1.0F);
            }
        }
        return true;
    }

    public void setAnimation(DataParameter<Integer> animation, byte event) {
        dataManager.set(animation, ticksExisted);
        world.setEntityState(this, event);
    }

    @Override
    public void handleStatusUpdate(byte event) {
        if (event == 4) {
            dataManager.set(ATTACK, ticksExisted);
        } else if (event == 66) {
            dataManager.set(INVULNERABLE, ticksExisted);
        } else {
            super.handleStatusUpdate(event);
        }
    }

    public float animationAge(DataParameter<Integer> animation) {
        int start = dataManager.get(animation);
        return start < 0 ? Float.POSITIVE_INFINITY : ticksExisted - start;
    }

    public float attackAge() {
        return animationAge(ATTACK);
    }

    public float invulnerabilityAge() {
        return animationAge(INVULNERABLE);
    }

    public boolean hasGlowingEyes() {
        return isTearingDown() ? deathEyes : isActive();
    }

    public boolean isPlayerStuck() {
        return stuckTicks > 4;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (world.isRemote || heart == null || isTearingDown() || !isEntityAlive()) {
            return;
        }
        AxisAlignedBB bounds = getEntityBoundingBox().shrink(0.05D);
        boolean occupied = !world.getEntitiesWithinAABB(EntityPlayer.class, bounds,
                player -> player != null && isTargetable(player) && bounds.contains(player.getPositionEyes(1.0F))).isEmpty();
        stuckTicks = occupied ? stuckTicks + 1 : 0;
        if (world.isBlockLoaded(heart)
                && !(world.getTileEntity(heart) instanceof TileEntityCreakingHeart)) {
            tearDown(false);
        }
    }

    public void tearDown(boolean broken) {
        if (broken) {
            dataManager.set(TEARING_DOWN, true);
            dataManager.set(MOVING, false);
            playSound(FFDSounds.CREAKING_TWITCH, 1.0F, 1.0F);
            setHealth(0.0F);
        } else {
            finishTearDown();
        }
    }

    public void finishTearDown() {
        if (world instanceof WorldServer) {
            WorldServer server = (WorldServer) world;
            AxisAlignedBB bounds = getEntityBoundingBox();
            Vec3d center = bounds.getCenter();
            double xSpread = (bounds.maxX - bounds.minX) * 0.3D;
            double ySpread = (bounds.maxY - bounds.minY) * 0.3D;
            double zSpread = (bounds.maxZ - bounds.minZ) * 0.3D;
            server.spawnParticle(EnumParticleTypes.BLOCK_CRACK, center.x, center.y, center.z,
                    100, xSpread, ySpread, zSpread, 0.0D, Block.getStateId(FFDBlocks.PALE_OAK_WOOD.getDefaultState()));
            server.spawnParticle(EnumParticleTypes.BLOCK_CRACK, center.x, center.y, center.z,
                    10, xSpread, ySpread, zSpread, 0.0D, Block.getStateId(FFDBlocks.CREAKING_HEART.getDefaultState()
                            .withProperty(BlockCreakingHeart.PHASE, BlockCreakingHeart.Phase.AWAKE)));
            playSound(FFDSounds.CREAKING_DEATH, 1.0F, 1.0F);
        }
        setDead();
    }

    @Override
    protected void onDeathUpdate() {
        if (isTearingDown()) {
            if (world.isRemote && deathTime > nextDeathBlink) {
                int min = deathEyes ? 2 : deathTime / 4;
                int max = deathEyes ? 8 : deathTime / 2;
                nextDeathBlink = deathTime + min + rand.nextInt(max - min + 1);
                deathEyes = !deathEyes;
            }
            if (++deathTime >= 45) {
                finishTearDown();
            }
        } else {
            super.onDeathUpdate();
        }
    }

    @Override
    public boolean canBePushed() {
        return canMove() && super.canBePushed();
    }

    @Override
    public void knockBack(Entity entity, float strength, double x, double z) {
        if (canMove()) {
            super.knockBack(entity, strength, x, z);
        }
    }

    @Override
    public boolean startRiding(Entity entity, boolean force) {
        return heart == null && super.startRiding(entity, force);
    }

    @Override
    public boolean canBeLeashedTo(EntityPlayer player) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return canMove() && isActive() ? FFDSounds.CREAKING_AMBIENT : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return FFDSounds.CREAKING_SWAY;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return FFDSounds.CREAKING_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.block.Block block) {
        playSound(FFDSounds.CREAKING_STEP, 0.15F, 1.0F);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        if (heart != null) {
            tag.setLong("HomePos", heart.toLong());
        }
        tag.setBoolean("CreakingActive", isActive());
        tag.setBoolean("CreakingTearingDown", isTearingDown());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if (tag.hasKey("HomePos", 4)) {
            bind(BlockPos.fromLong(tag.getLong("HomePos")));
        }
        dataManager.set(ACTIVE, tag.getBoolean("CreakingActive"));
        dataManager.set(TEARING_DOWN, tag.getBoolean("CreakingTearingDown"));
    }
}
