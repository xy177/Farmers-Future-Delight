package xy177.farmersfuturedelight.common.entity;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.init.MobEffects;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.FFDEntityLootTables;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class EntityBreeze extends EntityMob {
    public static final byte IDLE = 0;
    public static final byte SHOOTING = 1;
    public static final byte SLIDING = 2;
    public static final byte INHALING = 3;
    public static final byte LONG_JUMPING = 4;
    private static final DataParameter<Byte> POSE =
            EntityDataManager.createKey(EntityBreeze.class, DataSerializers.BYTE);

    private int poseStarted;
    private int idleStarted = -1;
    private int jumpStarted = -1;
    private int slideStarted = -1;
    private int slideBackStarted = -1;
    private int poseEnds;
    private int shootUntil;
    private int nextShot;
    private int nextJump;
    private int lastSeen;
    private int nextStroll;
    private int whirlTicks;
    private boolean shotFired;
    private boolean leavingWater;
    private BlockPos jumpTarget;

    public EntityBreeze(World world) {
        super(world);
        setSize(0.6F, 1.77F);
        experienceValue = 10;
        setPathPriority(PathNodeType.DANGER_FIRE, -1.0F);
        setPathPriority(PathNodeType.DAMAGE_FIRE, -1.0F);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(POSE, IDLE);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(30.0D);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.63F);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24.0D);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3.0D);
    }

    @Override
    public float getEyeHeight() {
        return 1.3452F;
    }

    @Override
    public int getHorizontalFaceSpeed() {
        return 30;
    }

    @Override
    public int getVerticalFaceSpeed() {
        return 25;
    }

    public byte pose() {
        return dataManager.get(POSE);
    }

    public float poseTime(float age) {
        return age - poseStarted;
    }

    public float idleTime(float age) {
        return idleStarted < 0 ? -1.0F : age - idleStarted;
    }

    public float jumpTime(float age) {
        return jumpStarted < 0 ? -1.0F : age - jumpStarted;
    }

    public float slideTime(float age) {
        return slideStarted < 0 ? -1.0F : age - slideStarted;
    }

    public float slideBackTime(float age) {
        return slideBackStarted < 0 ? -1.0F : age - slideBackStarted;
    }

    @Override
    public void notifyDataManagerChange(DataParameter<?> parameter) {
        super.notifyDataManagerChange(parameter);
        if (POSE.equals(parameter) && world.isRemote) {
            poseStarted = ticksExisted;
            idleStarted = -1;
            jumpStarted = -1;
            if (pose() == SLIDING && slideStarted < 0) slideStarted = ticksExisted;
        }
    }

    @Override
    public void onUpdate() {
        if (world.isRemote) {
            byte currentPose = pose();
            if (currentPose == LONG_JUMPING && jumpStarted < 0) jumpStarted = ticksExisted;
            if (idleStarted < 0) idleStarted = ticksExisted;
            if (currentPose != SLIDING && slideStarted >= 0) {
                slideBackStarted = ticksExisted;
                slideStarted = -1;
            }
        }
        super.onUpdate();
    }

    @Override
    protected void updateAITasks() {
        super.updateAITasks();
        EntityLivingBase target = updateTarget();
        byte pose = pose();
        if (pose == SHOOTING) {
            if (target == null || ticksExisted >= poseEnds) {
                shootUntil = 0;
                nextShot = ticksExisted + 10;
                enterPose(IDLE, 0);
            } else {
                getLookHelper().setLookPosition(target.posX, target.posY, target.posZ, 180.0F, 180.0F);
                if (!shotFired && ticksExisted >= poseEnds - 4) {
                    shotFired = true;
                    fireWindCharge(target);
                }
            }
            return;
        }
        if (pose == LONG_JUMPING) {
            leavingWater &= isInWater();
            if (onGround || isInLava() || (isInWater() && !leavingWater)) {
                enterPose(IDLE, 0);
                nextJump = ticksExisted + (getRevengeTarget() == null ? 10 : 2);
                shootUntil = ticksExisted + 100;
                playSound(FFDSounds.BREEZE_LAND, 1.0F, 1.0F);
            }
            return;
        }
        if (pose == INHALING) {
            if (ticksExisted >= poseEnds) {
                Vec3d launch = jumpVelocity(jumpTarget);
                jumpTarget = null;
                if (launch == null) {
                    enterPose(IDLE, 0);
                } else {
                    leavingWater = isInWater();
                    enterPose(LONG_JUMPING, 0);
                    motionX = launch.x;
                    motionY = launch.y;
                    motionZ = launch.z;
                    onGround = false;
                    isAirBorne = true;
                    velocityChanged = true;
                    playSound(FFDSounds.BREEZE_JUMP, 1.0F, 1.0F);
                }
            }
            return;
        }
        if (pose == SLIDING) {
            if (getNavigator().noPath() || ticksExisted >= poseEnds) {
                getNavigator().clearPath();
                enterPose(IDLE, 0);
                if (target != null) shootUntil = ticksExisted + 60;
            }
            return;
        }
        if (isInWater() || isInLava()) {
            if (rand.nextFloat() < 0.8F) getJumpHelper().setJumping();
        }
        if (target == null) {
            if (onGround && ticksExisted >= nextStroll) {
                nextStroll = ticksExisted + 20 + rand.nextInt(81);
                if (rand.nextInt(3) != 0) slideTo(RandomPositionGenerator.findRandomTarget(this, 10, 7));
            }
            return;
        }
        getLookHelper().setLookPositionWithEntity(target, 45.0F, 90.0F);
        if (shootUntil > ticksExisted && ticksExisted >= nextShot) {
            if (getDistanceSq(target) < 256.0D) {
                shotFired = false;
                enterPose(SHOOTING, 19);
                playSound(FFDSounds.BREEZE_INHALE, 1.0F, 1.0F);
                return;
            }
            shootUntil = 0;
        }
        if (isRiding() || isInWater() || isPotionActive(MobEffects.LEVITATION)) {
            if (shootUntil <= ticksExisted) shootUntil = ticksExisted + 60;
            return;
        }
        if (!onGround || shootUntil > ticksExisted || ticksExisted < nextJump) return;
        double distance = getDistanceSq(target);
        if (distance > 16.0D && (jumpTarget = findJumpTarget(target)) != null) {
            getLookHelper().setLookPosition(jumpTarget.getX() + 0.5D, jumpTarget.getY() + 0.5D,
                    jumpTarget.getZ() + 0.5D, 180.0F, 180.0F);
            rotationYaw = rotationYawHead;
            enterPose(INHALING, 10);
            playSound(FFDSounds.BREEZE_CHARGE, 1.0F, 1.0F);
        } else if (!slideTo(slideDestination(target, distance))) {
            nextJump = ticksExisted + 2;
        }
    }

    public void enterPose(byte pose, int duration) {
        dataManager.set(POSE, pose);
        poseEnds = ticksExisted + duration;
    }

    public EntityLivingBase updateTarget() {
        EntityLivingBase target = getAttackTarget();
        double range = getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).getAttributeValue();
        double rangeSquared = range * range;
        if (canAttack(target) && getDistanceSq(target) <= rangeSquared) {
            if (getEntitySenses().canSee(target)) lastSeen = ticksExisted;
            if (ticksExisted - lastSeen <= 100) return target;
        }
        if (target == null && ticksExisted % 20 != 1) return null;
        target = getRevengeTarget();
        if (!canAttack(target) || getDistanceSq(target) > rangeSquared) {
            target = null;
            for (EntityLivingBase candidate : world.getEntitiesWithinAABB(EntityLivingBase.class,
                    getEntityBoundingBox().grow(range), this::canAttack)) {
                double distance = getDistanceSq(candidate);
                if (distance <= rangeSquared && getEntitySenses().canSee(candidate)) {
                    rangeSquared = distance;
                    target = candidate;
                }
            }
        }
        setAttackTarget(target);
        if (target != null) lastSeen = ticksExisted;
        return target;
    }

    public boolean canAttack(EntityLivingBase entity) {
        return (entity instanceof EntityPlayer || entity instanceof EntityIronGolem)
                && entity.isEntityAlive() && !isOnSameTeam(entity)
                && (!(entity instanceof EntityPlayer) || (!((EntityPlayer) entity).capabilities.disableDamage
                && !((EntityPlayer) entity).isSpectator()));
    }

    public void deflect(Entity projectile) {
        projectile.motionX *= -0.5D;
        projectile.motionY *= -0.5D;
        projectile.motionZ *= -0.5D;
        float turn = 170.0F + rand.nextFloat() * 20.0F;
        projectile.rotationYaw += turn;
        projectile.prevRotationYaw += turn;
        projectile.velocityChanged = true;
        if (projectile instanceof EntityFireball) {
            EntityFireball fireball = (EntityFireball) projectile;
            fireball.accelerationX *= -1.0D;
            fireball.accelerationY *= -1.0D;
            fireball.accelerationZ *= -1.0D;
        }
        playSound(FFDSounds.BREEZE_DEFLECT, 1.0F, 1.0F);
    }

    public void fireWindCharge(EntityLivingBase target) {
        EntityWindCharge charge = new EntityWindCharge.BreezeCharge(world);
        charge.setOwner(this);
        charge.setPosition(posX, posY + height / 2.0F + 0.3F, posZ);
        double y = target.posY + target.height * (target.isRiding() ? 0.8D : 0.3D);
        charge.shoot(new Vec3d(target.posX - posX, y - charge.posY, target.posZ - posZ), 0.7F,
                5.0F - world.getDifficulty().getDifficultyId() * 4.0F);
        world.spawnEntity(charge);
        playSound(FFDSounds.BREEZE_SHOOT, 1.5F, 1.0F);
    }

    public Vec3d slideDestination(EntityLivingBase target, double distance) {
        if (distance < 16.0D && Math.abs(target.posY - posY) < 10.0D) {
            Vec3d away = RandomPositionGenerator.findRandomTargetBlockAwayFrom(this, 5, 5, target.getPositionVector());
            if (away != null && target.getPositionVector().squareDistanceTo(away) > distance && canSee(away)) {
                return away;
            }
        }
        if (rand.nextBoolean()) return behind(target);
        Vec3d relative = target.getPositionVector().subtract(getPositionVector());
        return target.getPositionVector().subtract(relative.normalize().scale(8.0D - rand.nextDouble() * 4.0D));
    }

    public boolean slideTo(Vec3d position) {
        if (position == null || !getNavigator().tryMoveToXYZ(position.x, position.y, position.z, 0.6D)) return false;
        enterPose(SLIDING, 20 + rand.nextInt(21));
        playSound(FFDSounds.BREEZE_SLIDE, 1.0F, 1.0F);
        return true;
    }

    public Vec3d behind(EntityLivingBase target) {
        float yaw = target.rotationYawHead + 180.0F + (float) rand.nextGaussian() * 45.0F;
        return target.getPositionVector().add(Vec3d.fromPitchYaw(0.0F, yaw).scale(4.0F + rand.nextFloat() * 4.0F));
    }

    public boolean canSee(Vec3d position) {
        return world.rayTraceBlocks(getPositionVector().addVector(0.0D, 0.01D, 0.0D),
                position, false, true, false) == null;
    }

    public BlockPos findJumpTarget(EntityLivingBase target) {
        BlockPos feet = new BlockPos(this);
        if (world.getBlockState(feet).getBlock() == FFDBlocks.HONEY_BLOCK) return null;
        for (int y = 1; y <= 4; y++) {
            BlockPos above = feet.up(y);
            if (!world.isAirBlock(above) && world.getBlockState(above).getMaterial() != Material.WATER) return null;
        }
        BlockPos destination = new BlockPos(behind(target));
        if (!world.isBlockLoaded(destination)) return null;
        int minimum = Math.max(FFDHeightHooks.minY(world) + 1, destination.getY() - 10);
        int maximum = Math.min(FFDHeightHooks.maxYExclusive(world) - 2, destination.getY() + 10);
        while (destination.getY() < maximum && world.getBlockState(destination).getMaterial().blocksMovement()) {
            destination = destination.up();
        }
        while (destination.getY() > minimum
                && !world.getBlockState(destination.down()).getMaterial().blocksMovement()) {
            destination = destination.down();
        }
        IBlockState floor = world.getBlockState(destination.down());
        if (!floor.getMaterial().blocksMovement() || floor.getBlock() == net.minecraft.init.Blocks.MAGMA
                || floor.getBlock() == net.minecraft.init.Blocks.CACTUS) return null;
        Vec3d landing = new Vec3d(destination).addVector(0.5D, 0.5D, 0.5D);
        return canSee(landing) || canSee(landing.addVector(0.0D, 4.0D, 0.0D)) ? destination : null;
    }

    public Vec3d jumpVelocity(BlockPos target) {
        Vec3d start = getPositionVector();
        Vec3d offset = new Vec3d(target).addVector(0.5D, 0.0D, 0.5D).subtract(start);
        Vec3d horizontal = new Vec3d(offset.x, 0.0D, offset.z);
        double distance = horizontal.lengthVector();
        if (distance < 0.5D) return null;
        horizontal = horizontal.normalize();
        double travel = distance - 0.5D;
        double gravity = 0.08D;
        double maxSpeed = (float) getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).getAttributeValue()
                * 0.058333334F;
        PotionEffect boost = getActivePotionEffect(MobEffects.JUMP_BOOST);
        List<Integer> angles = Arrays.asList(40, 55, 60, 75, 80);
        Collections.shuffle(angles, rand);
        for (int degrees : angles) {
            double angle = Math.toRadians(degrees);
            double cos = Math.cos(angle);
            double denominator = travel * Math.sin(2.0D * angle) - 2.0D * offset.y * cos * cos;
            if (denominator <= 0.0D) continue;
            double speed = Math.sqrt(gravity * travel * travel / denominator);
            if (speed > maxSpeed) continue;
            double horizontalSpeed = speed * cos;
            double verticalSpeed = speed * Math.sin(angle);
            double duration = travel / horizontalSpeed;
            boolean clear = true;
            for (double t = 0.5D; t < duration; t += 0.5D) {
                Vec3d test = horizontal.scale(horizontalSpeed * t);
                if (!world.getCollisionBoxes(this, getEntityBoundingBox().offset(test.x,
                        verticalSpeed * t - 0.5D * gravity * t * t, test.z)).isEmpty()) {
                    clear = false;
                    break;
                }
            }
            if (clear) {
                double boostY = boost == null ? 0.0D : Math.sin(angle) * (boost.getAmplifier() + 1) * 0.1D;
                return new Vec3d(horizontal.x * horizontalSpeed * 0.95F, verticalSpeed * 0.95F + boostY,
                        horizontal.z * horizontalSpeed * 0.95F);
            }
        }
        return null;
    }

    @Override
    public void travel(float strafe, float vertical, float forward) {
        if (pose() != LONG_JUMPING || !isServerWorld() || isInWater() || isInLava()) {
            super.travel(strafe, vertical, forward);
            return;
        }
        move(MoverType.SELF, motionX, motionY, motionZ);
        motionY = (motionY - 0.08D) * 0.98D;
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote) {
            emitParticles();
            if (whirlTicks == 0) whirlTicks = 1 + rand.nextInt(80);
            else if (--whirlTicks == 0) world.playSound(posX, posY, posZ, FFDSounds.BREEZE_WHIRL,
                    getSoundCategory(), 0.7F + 0.4F * rand.nextFloat(), 0.8F + 0.2F * rand.nextFloat(), false);
        }
    }

    public void emitParticles() {
        byte pose = pose();
        boolean trail = pose == LONG_JUMPING;
        if (trail ? ticksExisted - poseStarted > 5 : isRiding()) return;
        BlockPos feet = new BlockPos(this);
        IBlockState ground = world.getBlockState(world.isAirBlock(feet)
                ? new BlockPos(posX, posY - 0.2D, posZ) : feet);
        if (ground.getRenderType() == EnumBlockRenderType.INVISIBLE) return;
        int count = pose == SLIDING ? 20 : trail ? 3 : 1;
        double x = trail ? posX + motionX : posX;
        double y = trail ? posY + motionY + 0.1F : posY;
        double z = trail ? posZ + motionZ : posZ;
        for (int index = 0; index < count; index++) {
            world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, x, y, z, 0.0D, 0.0D, 0.0D, Block.getStateId(ground));
        }
    }

    @Override
    public boolean isEntityInvulnerable(DamageSource source) {
        return source.getTrueSource() instanceof EntityBreeze || super.isEntityInvulnerable(source);
    }

    @Override
    public void fall(float distance, float multiplier) {
        if (distance > 3.0F && pose() != LONG_JUMPING) playSound(FFDSounds.BREEZE_LAND, 1.0F, 1.0F);
        super.fall(distance, multiplier);
    }

    @Override
    protected ResourceLocation getLootTable() {
        return FFDEntityLootTables.BREEZE;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return onGround ? FFDSounds.BREEZE_IDLE_GROUND : FFDSounds.BREEZE_IDLE_AIR;
    }

    @Override
    public void playLivingSound() {
        if (getAttackTarget() == null || !onGround) playSound(getAmbientSound(), 1.0F, 1.0F);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return FFDSounds.BREEZE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return FFDSounds.BREEZE_DEATH;
    }
}
