package xy177.farmersfuturedelight.common.entity;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.Arrays;
import javax.annotation.Nullable;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.pathfinding.SwimNodeProcessor;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;

final class NautilusSwimPathFinder extends ModernNodePathFinder {
    private final SwimNodes nodes;

    NautilusSwimPathFinder() {
        this(new SwimNodes());
    }

    private NautilusSwimPathFinder(SwimNodes nodes) {
        super(nodes, 10);
        this.nodes = nodes;
    }

    SwimNodeProcessor nodes() {
        return nodes;
    }

    private static final class SwimNodes extends SwimNodeProcessor {
        private static final EnumFacing[] DIRECTIONS = EnumFacing.values();
        private static final EnumFacing[] HORIZONTAL = {
                EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.WEST
        };
        private static final PathPoint BLOCKED = new PathPoint(0, 0, 0);
        private final PathPoint[] adjacent = new PathPoint[DIRECTIONS.length];
        private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        private final Long2ObjectOpenHashMap<PathPoint> waterNodes = new Long2ObjectOpenHashMap<>();

        @Override
        public int findPathOptions(PathPoint[] options, PathPoint current, PathPoint target, float range) {
            int count = 0;
            for (EnumFacing direction : DIRECTIONS) {
                PathPoint node = waterNode(current.x + direction.getFrontOffsetX(),
                        current.y + direction.getFrontOffsetY(), current.z + direction.getFrontOffsetZ());
                adjacent[direction.ordinal()] = node;
                if (node != null && !node.visited) options[count++] = node;
            }
            for (EnumFacing direction : HORIZONTAL) {
                EnumFacing side = direction.rotateY();
                if (adjacent[direction.ordinal()] == null || adjacent[side.ordinal()] == null) continue;
                PathPoint node = waterNode(current.x + direction.getFrontOffsetX() + side.getFrontOffsetX(),
                        current.y, current.z + direction.getFrontOffsetZ() + side.getFrontOffsetZ());
                if (node != null && !node.visited) options[count++] = node;
            }
            return count;
        }

        @Nullable
        public PathPoint waterNode(int x, int y, int z) {
            long key = cursor.setPos(x, y, z).toLong();
            PathPoint node = waterNodes.get(key);
            if (node == null) {
                node = classifyNode(x, y, z);
                waterNodes.put(key, node);
            }
            return node == BLOCKED ? null : node;
        }

        public PathPoint classifyNode(int x, int y, int z) {
            float cost = entity.getPathPriority(PathNodeType.WATER);
            if (cost < 0.0F) return BLOCKED;
            for (int dx = 0; dx < entitySizeX; dx++) {
                for (int dy = 0; dy < entitySizeY; dy++) {
                    for (int dz = 0; dz < entitySizeZ; dz++) {
                        if (!WaterloggedBlockApi.containsWater(blockaccess, cursor.setPos(x + dx, y + dy, z + dz))) {
                            return BLOCKED;
                        }
                    }
                }
            }
            PathPoint node = openPoint(x, y, z);
            node.nodeType = PathNodeType.WATER;
            node.costMalus = Math.max(node.costMalus, cost);
            return node;
        }

        @Override
        public void postProcess() {
            Arrays.fill(adjacent, null);
            waterNodes.clear();
            pointMap.clearMap();
            super.postProcess();
        }
    }
}
