package xy177.farmersfuturedelight.common.world.terrain;

import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeData;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomePages;

public final class SurfaceBiomeWindow {
    private final FFDVerticalBiomeData[] chunks = new FFDVerticalBiomeData[4];
    private int count;

    public void setXZ(int blockX, int blockZ, FFDVerticalBiomePages pages) {
        int quartX = (blockX - 2) >> 2;
        int quartZ = (blockZ - 2) >> 2;
        count = 0;
        int known = 0;
        for (int x = quartX >> 2; x <= (quartX + 1) >> 2; x++) {
            for (int z = quartZ >> 2; z <= (quartZ + 1) >> 2; z++) {
                FFDVerticalBiomeData data = pages.loaded(x, z);
                if (data == null) return;
                chunks[known++] = data;
            }
        }
        count = known;
    }

    public boolean mayContainCaveBands() {
        if (count == 0) return true;
        for (int i = 0; i < count; i++) {
            if (chunks[i].contains(FFDVerticalBiome.SULFUR_CAVES)
                || chunks[i].contains(FFDVerticalBiome.ICE_CAVES)) return true;
        }
        return false;
    }

    public boolean isUniformNone() {
        for (int i = 0; i < count; i++) {
            if (!chunks[i].isUniformNone()) return false;
        }
        return count != 0;
    }
}
