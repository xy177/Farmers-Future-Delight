package xy177.farmersfuturedelight.common.entity;

import java.util.Random;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityZombieHorse;
import net.minecraft.item.Item;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathFinder;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateGround;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.item.ItemSpear;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDZombieSpearGoal extends EntityAIBase {
    private final EntityZombie mob;
    private EntityCreature mover;
    private int engaged;
    private int fleeing;
    private boolean updateThisTick;
    private Vec3d retreat;
    private boolean finished;

    private FFDZombieSpearGoal(EntityZombie mob) {
        this.mob = mob;
        setMutexBits(3);
    }

    @SubscribeEvent
    public static void register(EntityJoinWorldEvent event) {
        if (event.getWorld().isRemote || !(event.getEntity() instanceof EntityZombie)) return;
        EntityZombie zombie = (EntityZombie) event.getEntity();
        if (zombie.tasks.taskEntries.stream().noneMatch(entry -> entry.action instanceof FFDZombieSpearGoal)) {
            zombie.tasks.addTask(1, new FFDZombieSpearGoal(zombie));
        }
    }

    public static boolean shouldTransferRiderNavigation(Entity mount, Entity rider) {
        if (!(mount instanceof EntityLiving)) return false;
        if (mount instanceof EntityZombieNautilus && rider instanceof EntityDrowned) return false;
        if (!isSpearMount(mount)) return true;
        return mount.getControllingPassenger() == rider
                && (!(rider instanceof EntityZombie)
                    || !(((EntityZombie) rider).getHeldItemMainhand().getItem() instanceof ItemSpear));
    }

    public static boolean isSpearMount(Entity mount) {
        return mount instanceof EntityCamelHusk || mount != null && mount.getClass() == EntityZombieHorse.class;
    }

    static boolean isMountedSpearAttack(EntityLiving mount) {
        Entity passenger = mount.getControllingPassenger();
        if (!isSpearMount(mount) || !(passenger instanceof EntityZombie)) return false;
        EntityZombie rider = (EntityZombie) passenger;
        return rider.getAttackTarget() != null && rider.getHeldItemMainhand().getItem() instanceof ItemSpear;
    }

    public EntityCreature movementEntity() {
        Entity mount = mob.getRidingEntity();
        return isSpearMount(mount) && mount.getControllingPassenger() == mob ? (EntityCreature) mount : mob;
    }

    @Override
    public boolean shouldExecute() {
        return !mob.isHandActive() && canAttack();
    }

    @Override
    public boolean shouldContinueExecuting() {
        return !finished && canAttack();
    }

    public boolean canAttack() {
        EntityLivingBase target = mob.getAttackTarget();
        return target != null && target.isEntityAlive() && mob.getHeldItemMainhand().getItem() instanceof ItemSpear;
    }

    @Override
    public void startExecuting() {
        mover = movementEntity();
        engaged = -1;
        fleeing = 0;
        updateThisTick = true;
        retreat = null;
        finished = false;
        mob.setArmsRaised(true);
    }

    @Override
    public void resetTask() {
        mover.getNavigator().clearPath();
        mover = null;
        mob.setArmsRaised(false);
        stopCharging();
    }

    @Override
    public void updateTask() {
        if (!(mob.getRidingEntity() instanceof EntityLiving)
                || !isMountedSpearAttack((EntityLiving) mob.getRidingEntity())) {
            boolean update = updateThisTick;
            updateThisTick = !updateThisTick;
            if (!update) return;
        }
        EntityLivingBase target = mob.getAttackTarget();
        Item held = mob.getHeldItemMainhand().getItem();
        if (target == null || !(held instanceof ItemSpear)) return;
        ItemSpear spear = (ItemSpear) held;
        double distance = mob.getDistanceSq(target);
        EntityCreature currentMover = movementEntity();
        if (mover != currentMover) {
            mover.getNavigator().clearPath();
            mover = currentMover;
        }
        PathNavigate navigation = mover.getNavigator();
        double speed = mover instanceof EntityCamelHusk ? 4.0D : mover instanceof EntityZombieHorse ? 1.4F : 1.0D;
        int reach = mob.isRiding() ? 2 : 0;
        mob.faceEntity(target, 30.0F, 30.0F);
        mob.getLookHelper().setLookPositionWithEntity(target, 30.0F, 30.0F);
        if (engaged < 0) {
            if (distance > 100.0D) {
                moveNear(navigation, navigation.getPathToEntityLiving(target), target.getPosition(), speed);
                return;
            }
            engaged = (spear.damageUseTicks() + 1) / 2;
            mob.setActiveHand(EnumHand.MAIN_HAND);
            spear.beginCharge(mob);
        }
        if (engaged > 0 && --engaged == 0) {
            stopCharging();
            fleeing = 1;
            double blocks = Math.sqrt(distance);
            retreat = awayFrom(target, Math.max(0.0D, 9 + reach - blocks), Math.max(1.0D, 11 + reach - blocks));
        }
        if (fleeing > 0 && ++fleeing > 50) {
            finished = true;
            return;
        }
        if (retreat != null) {
            BlockPos destination = new BlockPos(retreat);
            moveNear(navigation, navigation.getPathToPos(destination), destination, speed);
            if (navigation.noPath()) {
                if (fleeing > 0) finished = true;
                else retreat = null;
            }
            return;
        }
        moveNear(navigation, navigation.getPathToEntityLiving(target), target.getPosition(), speed);
        if (navigation.noPath() || distance < 4.0D) {
            double blocks = Math.sqrt(distance);
            retreat = awayFrom(target, 6 + reach - blocks, 7 + reach - blocks);
        }
    }

    public static void moveNear(PathNavigate navigation, Path path, BlockPos destination, double speed) {
        if (path == null) return;
        if (!(navigation instanceof MountNavigation)) {
            for (int index = path.getCurrentPathIndex(); index < path.getCurrentPathLength(); index++) {
                PathPoint point = path.getPathPointFromIndex(index);
                int distance = Math.abs(point.x - destination.getX()) + Math.abs(point.y - destination.getY())
                        + Math.abs(point.z - destination.getZ());
                if (distance <= 1) {
                    path.setCurrentPathLength(index + 1);
                    break;
                }
            }
        }
        navigation.setPath(path, speed);
    }

    public Vec3d awayFrom(EntityLivingBase target, double minimum, double maximum) {
        if (maximum < 0.0D) return null;
        Random random = mob.getRNG();
        Vec3d direction = mob.getPositionVector().subtract(target.getPositionVector());
        if (direction.lengthSquared() == 0.0D) {
            direction = new Vec3d(random.nextDouble() - 0.5D, 0.0D, random.nextDouble() - 0.5D);
        }
        double centre = MathHelper.atan2(direction.z, direction.x) - (double) ((float) Math.PI / 2.0F);
        BlockPos best = null;
        float bestWeight = Float.NEGATIVE_INFINITY;
        World world = mob.world;
        int top = world.getHeight() - 1;
        BlockPos home = mob.hasHome() ? mob.getHomePosition() : null;
        double limit = mob.getMaximumHomeDistance() + maximum + 1.0D;
        boolean restrict = home != null && home.distanceSqToCenter(mob.posX, mob.posY, mob.posZ) < limit * limit;
        for (int attempt = 0; attempt < 10; attempt++) {
            double angle = centre + (2.0F * random.nextFloat() - 1.0F) * (double) ((float) Math.PI / 2.0F);
            double distance = (minimum + (maximum - minimum) * Math.sqrt(random.nextDouble())) * (double) MathHelper.sqrt(2.0F);
            double x = -distance * Math.sin(angle);
            double z = distance * Math.cos(angle);
            if (Math.abs(x) > maximum || Math.abs(z) > maximum) continue;
            int y = random.nextInt(15) - 7;
            x = MathHelper.floor(x);
            z = MathHelper.floor(z);
            if (home != null && maximum > 1.0D) {
                x += (mob.posX > home.getX() ? -1.0D : 1.0D) * (random.nextDouble() * maximum / 2.0D);
                z += (mob.posZ > home.getZ() ? -1.0D : 1.0D) * (random.nextDouble() * maximum / 2.0D);
            }
            BlockPos position = new BlockPos(mob.posX + x, mob.posY + y, mob.posZ + z);
            if (FFDHeightHooks.isOutsideBuildHeight(world, position) || !world.isBlockLoaded(position)
                    || restrict && !mob.isWithinHomeDistanceFromPosition(position)
                    || !mover.getNavigator().canEntityStandOnPos(position)) continue;
            while (position.getY() < top && world.getBlockState(position).getMaterial().blocksMovement()) {
                position = position.up();
            }
            if (WaterloggedBlockApi.containsWater(world, position)) continue;
            PathNodeType node = mover.getNavigator().getNodeProcessor().getPathNodeType(world,
                    position.getX(), position.getY(), position.getZ());
            if (mover.getPathPriority(node) != 0.0F || node == PathNodeType.WALKABLE && bordersWater(world, position)) continue;
            float weight = mob.getBlockPathWeight(position);
            if (weight > bestWeight) {
                bestWeight = weight;
                best = position;
            }
        }
        return best == null ? null : new Vec3d(best.getX() + 0.5D, best.getY(), best.getZ() + 0.5D);
    }

    public static boolean bordersWater(World world, BlockPos position) {
        BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                for (int dy = -1; dy <= 1; dy++) {
                    neighbor.setPos(position.getX() + dx, position.getY() + dy, position.getZ() + dz);
                    if (world.isBlockLoaded(neighbor) && WaterloggedBlockApi.containsWater(world, neighbor)) return true;
                }
            }
        }
        return false;
    }

    public void stopCharging() {
        if (mob.isHandActive() && mob.getActiveItemStack().getItem() instanceof ItemSpear) mob.stopActiveHand();
    }

    public static final class MountNavigation extends PathNavigateGround {
        private Vec3d lastSpearStuckPosition = Vec3d.ZERO;
        private int lastSpearStuckCheck;
        private PathPoint timedSpearWaypoint;
        private long lastSpearTimeoutCheck;
        private long spearTimeoutTicks;
        private double spearTimeoutLimit;

        public MountNavigation(EntityCreature mount, World world) {
            super(mount, world);
        }

        @Override
        protected PathFinder getPathFinder() {
            nodeProcessor = new ModernWalkNodes();
            nodeProcessor.setCanEnterDoors(true);
            PathFinder legacy = new PathFinder(nodeProcessor);
            return new ModernNodePathFinder(nodeProcessor, 8, 1) {
                @Override
                public Path findPath(IBlockAccess blocks, EntityLiving mount, BlockPos target, float range) {
                    if (!isMountedSpearAttack(mount)) return legacy.findPath(blocks, mount, target, range);
                    Path path = super.findPath(blocks, mount, target, range);
                    if (path != null) resetSpearTimeout();
                    return path;
                }
            };
        }

        @Override
        public boolean setPath(Path path, double speed) {
            boolean changed = isMountedSpearAttack(entity) && path != null && !path.isSamePath(currentPath);
            boolean accepted = super.setPath(path, speed);
            if (changed && accepted && !noPath()) {
                lastSpearStuckPosition = getEntityPosition();
                lastSpearStuckCheck = entity.ticksExisted;
            }
            return accepted;
        }

        @Override
        protected void pathFollow() {
            if (!isMountedSpearAttack(entity)) {
                super.pathFollow();
                return;
            }

            int index = currentPath.getCurrentPathIndex();
            PathPoint point = currentPath.getPathPointFromIndex(index);
            maxDistanceToWaypoint = entity.width > 0.75F ? entity.width / 2.0F : 0.75F - entity.width / 2.0F;
            double dx = entity.posX - (point.x + 0.5D);
            double dz = entity.posZ - (point.z + 0.5D);
            Vec3d position = getEntityPosition();
            boolean reached = Math.abs(dx) < maxDistanceToWaypoint && Math.abs(dz) < maxDistanceToWaypoint
                    && Math.abs(entity.posY - point.y) < 1.0D;
            if (reached || shouldAdvanceInDirection(index, point, position)) {
                currentPath.incrementPathIndex();
            }
            checkSpearPathForStuck(position);
        }

        public void checkSpearPathForStuck(Vec3d position) {
            float speed = entity.getAIMoveSpeed();
            if (entity.ticksExisted - lastSpearStuckCheck > 100) {
                float threshold = (speed >= 1.0F ? speed : speed * speed) * 100.0F * 0.25F;
                if (position.squareDistanceTo(lastSpearStuckPosition) < threshold * threshold) clearPath();
                lastSpearStuckCheck = entity.ticksExisted;
                lastSpearStuckPosition = position;
            }
            if (noPath()) return;
            PathPoint waypoint = currentPath.getPathPointFromIndex(currentPath.getCurrentPathIndex());
            long tick = world.getTotalWorldTime();
            if (waypoint.equals(timedSpearWaypoint)) {
                spearTimeoutTicks += tick - lastSpearTimeoutCheck;
            } else {
                timedSpearWaypoint = waypoint;
                spearTimeoutLimit = speed > 0.0F
                        ? position.distanceTo(new Vec3d(waypoint.x + 0.5D, waypoint.y, waypoint.z + 0.5D)) / speed * 20.0D
                        : 0.0D;
            }
            if (spearTimeoutLimit > 0.0D && spearTimeoutTicks > spearTimeoutLimit * 3.0D) {
                resetSpearTimeout();
                clearPath();
            }
            lastSpearTimeoutCheck = tick;
        }

        public void resetSpearTimeout() {
            timedSpearWaypoint = null;
            spearTimeoutTicks = 0;
            spearTimeoutLimit = 0.0D;
        }

        public boolean shouldAdvanceInDirection(int index, PathPoint point, Vec3d position) {
            if (index + 1 >= currentPath.getCurrentPathLength() || point.nodeType == PathNodeType.DANGER_FIRE
                    || point.nodeType == PathNodeType.DANGER_OTHER || point.nodeType == PathNodeType.DANGER_CACTUS) {
                return false;
            }
            Vec3d waypoint = new Vec3d(point.x + 0.5D, point.y, point.z + 0.5D).subtract(position);
            double distance = waypoint.lengthSquared();
            if (distance >= 4.0D) return false;
            PathPoint next = currentPath.getPathPointFromIndex(index + 1);
            Vec3d nextWaypoint = new Vec3d(next.x + 0.5D, next.y, next.z + 0.5D).subtract(position);
            return (distance < 0.5D || nextWaypoint.lengthSquared() < distance)
                    && waypoint.normalize().dotProduct(nextWaypoint.normalize()) < 0.0D;
        }
    }
}
