package xy177.farmersfuturedelight.common.world.terrain;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeData;

public final class SurfaceBiomeWindow {
    private final FFDVerticalBiomeData[] chunks = new FFDVerticalBiomeData[4];
    private int count;

    public void setXZ(int blockX, int blockZ, Long2ObjectOpenHashMap<FFDVerticalBiomeData> loaded) {
        int quartX = (blockX - 2) >> 2;
        int quartZ = (blockZ - 2) >> 2;
        count = 0;
        int known = 0;
        for (int x = quartX >> 2; x <= (quartX + 1) >> 2; x++) {
            for (int z = quartZ >> 2; z <= (quartZ + 1) >> 2; z++) {
                FFDVerticalBiomeData data = loaded.get(FFDModernSurfaceRules.chunkKey(x, z));
                if (data == null) return;
                chunks[known++] = data;
            }
        }
        count = known;
    }

    public boolean isUniformNone() {
        for (int i = 0; i < count; i++) {
            if (!chunks[i].isUniformNone()) return false;
        }
        return count != 0;
    }
}
