package xy177.farmersfuturedelight.common.world.biome;

import java.lang.reflect.Method;
import java.util.function.IntUnaryOperator;

import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;

public final class FFDChunkBiomes {
    private static final Method GET_EXTENDED_IDS = findChunkMethod("getIntBiomeArray");
    private static final Method SET_EXTENDED_IDS = findChunkMethod("setIntBiomeArray", int[].class);

    private FFDChunkBiomes() {
    }

    public static boolean containsNearby(World world, int chunkX, int chunkZ, Biome biome) {
        int biomeId = Biome.getIdForBiome(biome);
        if (biomeId < 0) {
            return false;
        }
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                Chunk chunk = world.getChunkProvider().getLoadedChunk(chunkX + dx, chunkZ + dz);
                if (chunk != null && contains(chunk, biomeId)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean contains(Chunk chunk, int biomeId) {
        if (GET_EXTENDED_IDS != null) {
            for (int id : (int[]) invoke(GET_EXTENDED_IDS, chunk)) {
                if (id == biomeId) {
                    return true;
                }
            }
        } else {
            for (byte id : chunk.getBiomeArray()) {
                if ((id & 255) == biomeId) {
                    return true;
                }
            }
        }
        return false;
    }

    public static int[] copyIds(Chunk chunk) {
        if (GET_EXTENDED_IDS != null) {
            return ((int[]) invoke(GET_EXTENDED_IDS, chunk)).clone();
        }
        byte[] legacy = chunk.getBiomeArray();
        int[] ids = new int[legacy.length];
        for (int index = 0; index < ids.length; index++) {
            ids[index] = legacy[index] & 255;
        }
        return ids;
    }

    public static void setIds(Chunk chunk, IntUnaryOperator idAt) {
        if (SET_EXTENDED_IDS != null) {
            int[] ids = new int[256];
            for (int index = 0; index < ids.length; index++) {
                ids[index] = idAt.applyAsInt(index);
            }
            invoke(SET_EXTENDED_IDS, chunk, ids);
        } else {
            byte[] ids = chunk.getBiomeArray();
            for (int index = 0; index < ids.length; index++) {
                ids[index] = (byte) idAt.applyAsInt(index);
            }
        }
    }

    public static Method findChunkMethod(String name, Class<?>... parameterTypes) {
        try {
            return Chunk.class.getMethod(name, parameterTypes);
        } catch (NoSuchMethodException exception) {
            return null;
        }
    }

    public static Object invoke(Method method, Chunk chunk, Object... args) {
        try {
            return method.invoke(chunk, args);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Unable to access extended chunk biome IDs", exception);
        }
    }
}
