package xy177.farmersfuturedelight.common.entity;

import java.util.Arrays;
import net.minecraft.pathfinding.FlyingNodeProcessor;
import net.minecraft.pathfinding.PathPoint;

final class GhastlingFlightNodes extends FlyingNodeProcessor {
    private static final int[][] STEPS = {
            {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0},
            {0, 1, 1}, {-1, 1, 0}, {1, 1, 0}, {0, 1, -1},
            {0, -1, 1}, {-1, -1, 0}, {1, -1, 0}, {0, -1, -1},
            {1, 0, -1}, {1, 0, 1}, {-1, 0, -1}, {-1, 0, 1},
            {1, 1, -1}, {1, 1, 1}, {-1, 1, -1}, {-1, 1, 1},
            {1, -1, -1}, {1, -1, 1}, {-1, -1, -1}, {-1, -1, 1}
    };

    private final PathPoint[] adjacent = new PathPoint[27];

    @Override
    public int findPathOptions(PathPoint[] options, PathPoint current, PathPoint target, float range) {
        int count = 0;
        for (int[] step : STEPS) {
            int x = step[0];
            int y = step[1];
            int z = step[2];
            PathPoint node = openPoint(current.x + x, current.y + y, current.z + z);
            adjacent[index(x, y, z)] = node;
            if (node != null && !node.visited && canPassSides(x, y, z)) options[count++] = node;
        }
        return count;
    }

    public boolean canPassSides(int x, int y, int z) {
        int axes = Math.abs(x) + Math.abs(y) + Math.abs(z);
        if (axes == 1) return true;
        if (x != 0 && adjacent[index(x, 0, 0)] == null
                || y != 0 && adjacent[index(0, y, 0)] == null
                || z != 0 && adjacent[index(0, 0, z)] == null) return false;
        return axes == 2 || adjacent[index(x, y, 0)] != null && adjacent[index(x, 0, z)] != null
                && adjacent[index(0, y, z)] != null;
    }

    public static int index(int x, int y, int z) {
        return 13 + 9 * x + 3 * y + z;
    }

    @Override
    public void postProcess() {
        Arrays.fill(adjacent, null);
        pointMap.clearMap();
        super.postProcess();
    }
}
