package xy177.farmersfuturedelight.common.entity.ai;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.math.Vec3d;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDVillagerHomes;
import xy177.farmersfuturedelight.common.registry.FFDVillagerRoutines;

public final class EntityAIVillagerFleeAfterHurt extends EntityAIBase {
    private final EntityVillager villager;
    private Path path;
    private long nextAttempt;

    public EntityAIVillagerFleeAfterHurt(EntityVillager villager) {
        this.villager = villager;
        setMutexBits(1);
    }

    @Override
    public boolean shouldExecute() {
        if (!canFlee() || villager.world.getTotalWorldTime() < nextAttempt) return false;
        nextAttempt = villager.world.getTotalWorldTime() + 10L;
        EntityLivingBase attacker = villager.getRevengeTarget();
        boolean hasAttacker = attacker != null && attacker.world == villager.world && attacker.isEntityAlive();
        if ((hasAttacker && villager.getDistanceSq(attacker) > 36.0D)
                || !FFDVillagerHomes.canNavigate(villager, villager.getPosition())) return false;

        Vec3d danger = hasAttacker ? new Vec3d(attacker.posX, attacker.posY, attacker.posZ) : null;
        Vec3d target = hasAttacker
                ? RandomPositionGenerator.findRandomTargetBlockAwayFrom(villager, 16, 7, danger)
                : RandomPositionGenerator.findRandomTarget(villager, 2, 2);
        if (target == null) return false;
        Path candidate = villager.getNavigator().getPathToXYZ(target.x, target.y, target.z);
        PathPoint end = candidate == null ? null : candidate.getFinalPathPoint();
        if (end == null || (hasAttacker && attacker.getDistanceSq(end.x + 0.5D, end.y, end.z + 0.5D)
                <= attacker.getDistanceSq(villager))) return false;
        path = candidate;
        return true;
    }

    @Override
    public void startExecuting() {
        villager.getNavigator().setPath(path, 0.75D);
        path = villager.getNavigator().getPath();
    }

    @Override
    public boolean shouldContinueExecuting() {
        return canFlee() && villager.getNavigator().getPath() == path && !villager.getNavigator().noPath();
    }

    @Override
    public void resetTask() {
        if (villager.getNavigator().getPath() == path) villager.getNavigator().clearPath();
        path = null;
    }

    private boolean canFlee() {
        return FFDConfig.modernVillagerSystem && !villager.isAIDisabled() && !villager.isTrading()
                && !villager.isRiding() && FFDVillagerRoutines.wasRecentlyHurt(villager);
    }
}
