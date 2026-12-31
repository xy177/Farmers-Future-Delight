package xy177.farmersfuturedelight.common.entity;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.util.Arrays;
import javax.annotation.Nullable;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.pathfinding.WalkNodeProcessor;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

class ModernWalkNodes extends WalkNodeProcessor {
    private static final EnumFacing[] HORIZONTAL = {
            EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.WEST
    };
    private static final MethodHandle SAFE_POINT = resolveSafePoint();
    private final PathPoint[] sides = new PathPoint[HORIZONTAL.length];

    @Override
    public int findPathOptions(PathPoint[] options, PathPoint current, PathPoint target, float range) {
        if (!(entity instanceof EntityCopperGolem) && !FFDZombieSpearGoal.isMountedSpearAttack(entity)) {
            return super.findPathOptions(options, current, target, range);
        }
        return walkNeighbors(options, current);
    }

    final int walkNeighbors(PathPoint[] options, PathPoint current) {
        PathNodeType above = getPathNodeType(blockaccess, current.x, current.y + 1, current.z,
                entity, entitySizeX, entitySizeY, entitySizeZ, getCanOpenDoors(), getCanEnterDoors());
        int step = entity.getPathPriority(above) >= 0.0F ? MathHelper.floor(Math.max(1.0F, entity.stepHeight)) : 0;
        BlockPos below = new BlockPos(current.x, current.y - 1, current.z);
        double floor = below.getY() + blockaccess.getBlockState(below).getBoundingBox(blockaccess, below).maxY;
        int count = 0;
        for (int i = 0; i < HORIZONTAL.length; i++) {
            EnumFacing side = HORIZONTAL[i];
            PathPoint point = safePoint(current.x + side.getFrontOffsetX(), current.y,
                    current.z + side.getFrontOffsetZ(), step, floor, side);
            sides[i] = point;
            if (point != null && !point.visited && (point.costMalus >= 0.0F || current.costMalus < 0.0F)) {
                options[count++] = point;
            }
        }
        for (int i = 0; i < HORIZONTAL.length; i++) {
            int next = (i + 1) % HORIZONTAL.length;
            if (!canPassSide(sides[i], current.y) || !canPassSide(sides[next], current.y)) continue;
            EnumFacing side = HORIZONTAL[i];
            EnumFacing other = HORIZONTAL[next];
            PathPoint point = safePoint(current.x + side.getFrontOffsetX() + other.getFrontOffsetX(), current.y,
                    current.z + side.getFrontOffsetZ() + other.getFrontOffsetZ(), step, floor, side);
            if (point != null && !point.visited && point.costMalus >= 0.0F) options[count++] = point;
        }
        return count;
    }

    public boolean canPassSide(@Nullable PathPoint point, int y) {
        return point != null && point.y <= y && (point.y < y || point.costMalus >= 0.0F)
                && (entity.width <= 1.0F || point.costMalus <= 0.0F);
    }

    @Nullable
    public PathPoint safePoint(int x, int y, int z, int step, double floor, EnumFacing side) {
        try {
            return (PathPoint) SAFE_POINT.invokeExact((WalkNodeProcessor) this, x, y, z, step, floor, side);
        } catch (RuntimeException | Error error) {
            throw error;
        } catch (Throwable error) {
            throw new IllegalStateException("Could not evaluate ground path step", error);
        }
    }

    public static MethodHandle resolveSafePoint() {
        try {
            return MethodHandles.lookup().unreflect(ReflectionHelper.findMethod(WalkNodeProcessor.class,
                    "getSafePoint", "func_186332_a", int.class, int.class, int.class, int.class,
                    double.class, EnumFacing.class));
        } catch (IllegalAccessException error) {
            throw new IllegalStateException("Could not access walk node evaluation", error);
        }
    }

    @Override
    public void postProcess() {
        Arrays.fill(sides, null);
        pointMap.clearMap();
        super.postProcess();
    }
}
