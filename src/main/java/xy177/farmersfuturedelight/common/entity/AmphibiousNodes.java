package xy177.farmersfuturedelight.common.entity;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.entity.EntityLiving;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;

final class AmphibiousNodes extends ModernWalkNodes {
    private final boolean prefersShallowWater;
    private final Long2ObjectOpenHashMap<PathNodeType> terrain = new Long2ObjectOpenHashMap<>();
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    private float walkCost;

    AmphibiousNodes(boolean prefersShallowWater) {
        this.prefersShallowWater = prefersShallowWater;
    }

    @Override
    public void init(IBlockAccess blocks, EntityLiving mob) {
        super.init(blocks, mob);
        walkCost = mob.getPathPriority(PathNodeType.WALKABLE);
        mob.setPathPriority(PathNodeType.WALKABLE, 6.0F);
        mob.setPathPriority(PathNodeType.WATER, 0.0F);
    }

    @Override
    public void postProcess() {
        terrain.clear();
        entity.setPathPriority(PathNodeType.WALKABLE, walkCost);
        super.postProcess();
    }

    @Override
    public PathPoint getStart() {
        AxisAlignedBB box = entity.getEntityBoundingBox();
        PathPoint start = entity.isInWater() ? getPathPointToCoords(box.minX, box.minY + 0.5D, box.minZ)
                : super.getStart();
        start.nodeType = typeAt(start.x, start.y, start.z);
        start.costMalus = start.nodeType == PathNodeType.WATER && isWaterBorder(start)
                ? 4.0F : entity.getPathPriority(start.nodeType);
        return start;
    }

    @Override
    protected PathNodeType getPathNodeTypeRaw(IBlockAccess blocks, int x, int y, int z) {
        if (blocks != blockaccess) return super.getPathNodeTypeRaw(blocks, x, y, z);
        long key = cursor.setPos(x, y, z).toLong();
        PathNodeType type = terrain.get(key);
        if (type == null) {
            type = super.getPathNodeTypeRaw(blocks, x, y, z);
            if (type == PathNodeType.OPEN && WaterloggedBlockApi.containsWater(blocks, cursor)) {
                type = PathNodeType.WATER;
            }
            terrain.put(key, type);
        }
        return type;
    }

    @Override
    public int findPathOptions(PathPoint[] options, PathPoint current, PathPoint target, float range) {
        int horizontal = walkNeighbors(options, current);
        int count = addVertical(options, horizontal, current, current.y + 1);
        if (current.nodeType != PathNodeType.TRAPDOOR) {
            count = addVertical(options, count, current, current.y - 1);
        }
        for (int i = 0; i < count; i++) {
            PathPoint point = options[i];
            if (point.nodeType != PathNodeType.WATER) continue;
            if (i < horizontal && isWaterBorder(point)) {
                point.costMalus = 4.0F;
            } else if (prefersShallowWater && point.y < entity.world.getSeaLevel() - 10) {
                point.costMalus += 1.0F;
            }
        }
        return count;
    }

    @Override
    public boolean canPassSide(PathPoint point, int y) {
        return point != null && point.y <= y && (point.y < y || point.costMalus >= 0.0F);
    }

    private PathNodeType typeAt(int x, int y, int z) {
        return getPathNodeType(blockaccess, x, y, z, entity, entitySizeX, entitySizeY, entitySizeZ,
                getCanOpenDoors(), getCanEnterDoors());
    }

    private int addVertical(PathPoint[] options, int count, PathPoint current, int y) {
        if (typeAt(current.x, y, current.z) != PathNodeType.WATER) return count;
        PathPoint point = openPoint(current.x, y, current.z);
        if (!point.visited && !isWaterBorder(point)) {
            point.nodeType = PathNodeType.WATER;
            options[count++] = point;
        }
        return count;
    }

    private boolean isWaterBorder(PathPoint point) {
        for (int x = point.x; x < point.x + entitySizeX; x++) {
            for (int y = point.y; y < point.y + entitySizeY; y++) {
                for (int z = point.z; z < point.z + entitySizeZ; z++) {
                    if (getPathNodeTypeRaw(blockaccess, x, y, z) != PathNodeType.WATER) continue;
                    for (EnumFacing face : EnumFacing.VALUES) {
                        if (getPathNodeTypeRaw(blockaccess, x + face.getFrontOffsetX(), y + face.getFrontOffsetY(),
                                z + face.getFrontOffsetZ()) == PathNodeType.BLOCKED) return true;
                    }
                }
            }
        }
        return false;
    }
}
