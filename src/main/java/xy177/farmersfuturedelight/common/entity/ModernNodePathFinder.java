package xy177.farmersfuturedelight.common.entity;

import java.util.Arrays;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.pathfinding.NodeProcessor;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathFinder;
import net.minecraft.pathfinding.PathHeap;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.pathfinding.WalkNodeProcessor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IBlockAccess;

public class ModernNodePathFinder extends PathFinder {
    private final NodeProcessor nodes;
    private final PathHeap open = new PathHeap();
    private final PathPoint[] neighbors;
    private final int reach;

    ModernNodePathFinder(NodeProcessor nodes, int neighborCount) {
        this(nodes, neighborCount, 0);
    }

    public ModernNodePathFinder(NodeProcessor nodes, int neighborCount, int reach) {
        super(nodes);
        if (neighborCount < 1 || reach < 0) throw new IllegalArgumentException("Invalid neighbor capacity or reach");
        if (nodes instanceof AmphibiousNodes && neighborCount < 10) {
            throw new IllegalArgumentException("Amphibious nodes require space for 10 neighbors");
        }
        this.nodes = nodes;
        this.neighbors = new PathPoint[neighborCount];
        this.reach = reach;
    }

    public static WalkNodeProcessor amphibiousNodes(boolean prefersShallowWater) {
        return new AmphibiousNodes(prefersShallowWater);
    }

    @Override
    @Nullable
    public Path findPath(IBlockAccess blocks, EntityLiving mob, Entity target, float range) {
        return findPath(blocks, mob, new BlockPos(target), range);
    }

    @Override
    @Nullable
    public Path findPath(IBlockAccess blocks, EntityLiving mob, BlockPos destination, float range) {
        nodes.init(blocks, mob);
        try {
            PathPoint start = nodes.getStart();
            PathPoint target = new PathPoint(destination.getX(), destination.getY(), destination.getZ());
            int budget = maxVisitedNodes(mob, range);
            return search(start, target, range, budget);
        } finally {
            while (!open.isPathEmpty()) open.dequeue();
            Arrays.fill(neighbors, null);
            nodes.postProcess();
        }
    }

    protected int maxVisitedNodes(EntityLiving mob, float range) {
        return MathHelper.floor(mob.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).getBaseValue() * 16.0D);
    }

    public Path search(PathPoint start, PathPoint target, float range, int budget) {
        PathPoint closest = start;
        float closestDistance = start.distanceTo(target);
        start.distanceToTarget = closestDistance;
        open.addPoint(start);
        for (int visited = 1; visited < budget && !open.isPathEmpty(); visited++) {
            PathPoint current = open.dequeue();
            current.visited = true;
            if (current.distanceManhattan(target) <= reach) break;
            if (current.distanceTo(start) >= range) continue;
            int count = nodes.findPathOptions(neighbors, current, target, range);
            for (int i = 0; i < count; i++) {
                PathPoint next = neighbors[i];
                float step = current.distanceTo(next);
                next.distanceFromOrigin = current.distanceFromOrigin + step;
                float travelCost = current.totalPathDistance + step + next.costMalus;
                if (next.distanceFromOrigin >= range || next.isAssigned() && travelCost >= next.totalPathDistance) {
                    continue;
                }
                next.previous = current;
                next.totalPathDistance = travelCost;
                float distance = next.distanceTo(target);
                if (distance < closestDistance) {
                    closestDistance = distance;
                    closest = next;
                }
                float priority = travelCost + distance * 1.5F;
                if (next.isAssigned()) {
                    open.changeDistance(next, priority);
                } else {
                    next.distanceToTarget = priority;
                    open.addPoint(next);
                }
            }
        }
        int length = 0;
        for (PathPoint point = closest; point != null; point = point.previous) length++;
        PathPoint[] path = new PathPoint[length];
        for (PathPoint point = closest; point != null; point = point.previous) path[--length] = point;
        return new Path(path);
    }

}
