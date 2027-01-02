package xy177.farmersfuturedelight.common.world.biome;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.function.IntUnaryOperator;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;

public final class FFDChunkBiomes {
    private static final MethodHandle GET_EXTENDED_IDS = findChunkMethod("getIntBiomeArray", MethodType.methodType(int[].class));
    private static final MethodHandle SET_EXTENDED_IDS = findChunkMethod("setIntBiomeArray", MethodType.methodType(void.class, int[].class));

    private FFDChunkBiomes() {
    }

    public static Biome read(WorldServer world, Chunk chunk, BlockPos pos) {
        if (chunk != null) {
            int index = (pos.getZ() & 15) << 4 | (pos.getX() & 15);
            int id = GET_EXTENDED_IDS == null ? chunk.getBiomeArray()[index] & 255 : getExtendedIds(chunk)[index];
            if (id >= 0 && (GET_EXTENDED_IDS != null || id != 255)) {
                Biome biome = Biome.getBiome(id);
                if (biome != null) return biome;
            }
        }
        return world.getBiomeProvider().getBiome(pos);
    }

    public static Biome read(WorldServer world, BlockPos pos) {
        Chunk chunk = world.getChunkProvider().id2ChunkMap.get(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
        return read(world, chunk, pos);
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
            for (int id : getExtendedIds(chunk)) {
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
            return getExtendedIds(chunk).clone();
        }
        byte[] legacy = chunk.getBiomeArray();
        int[] ids = new int[legacy.length];
        for (int index = 0; index < ids.length; index++) {
            ids[index] = legacy[index] & 255;
        }
        return ids;
    }

    public static void setCheckedIds(Chunk chunk, int[] ids) {
        if (ids.length != 256) throw new IllegalArgumentException("Expected 256 biome IDs");
        boolean extended = SET_EXTENDED_IDS != null && GET_EXTENDED_IDS != null;
        for (int id : ids) {
            if (id < 0 || !extended && id > 254) throw new IllegalArgumentException("Biome ID does not fit: " + id);
        }
        if (extended) {
            setExtendedIds(chunk, ids.clone());
        } else {
            byte[] target = chunk.getBiomeArray();
            if (target.length != 256) throw new IllegalArgumentException("Unsupported biome layout");
            for (int i = 0; i < 256; i++) target[i] = (byte) ids[i];
        }
    }

    public static void setIds(Chunk chunk, IntUnaryOperator idAt) {
        if (SET_EXTENDED_IDS != null) {
            int[] ids = new int[256];
            for (int index = 0; index < ids.length; index++) {
                ids[index] = idAt.applyAsInt(index);
            }
            setExtendedIds(chunk, ids);
        } else {
            byte[] ids = chunk.getBiomeArray();
            for (int index = 0; index < ids.length; index++) {
                ids[index] = (byte) idAt.applyAsInt(index);
            }
        }
    }

    private static MethodHandle findChunkMethod(String name, MethodType type) {
        try {
            return MethodHandles.publicLookup().findVirtual(Chunk.class, name, type);
        } catch (NoSuchMethodException exception) {
            return null;
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException("Unable to resolve extended chunk biome IDs", exception);
        }
    }

    private static int[] getExtendedIds(Chunk chunk) {
        try {
            return (int[]) GET_EXTENDED_IDS.invokeExact(chunk);
        } catch (Throwable failure) {
            throw new IllegalStateException("Unable to read extended chunk biome IDs", failure);
        }
    }

    private static void setExtendedIds(Chunk chunk, int[] ids) {
        try {
            SET_EXTENDED_IDS.invokeExact(chunk, ids);
        } catch (Throwable failure) {
            throw new IllegalStateException("Unable to write extended chunk biome IDs", failure);
        }
    }
}
