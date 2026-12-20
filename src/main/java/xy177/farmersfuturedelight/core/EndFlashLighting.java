package xy177.farmersfuturedelight.core;

import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import xy177.farmersfuturedelight.FarmerFutureDelight;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID, value = Side.CLIENT)
public final class EndFlashLighting {
    private static final int RANGE = 14;
    private static final int WIDTH = 16 + 2 * RANGE;
    private static final int PLANE = WIDTH * WIDTH;
    private static final int SIZE = WIDTH * PLANE;
    private static final Map<Long, Column> LOADED = new ConcurrentHashMap<>();
    private static final ThreadLocal<Propagation> WORK = ThreadLocal.withInitial(Propagation::new);

    private EndFlashLighting() {
    }

    @SubscribeEvent
    public static void load(ChunkEvent.Load event) {
        World world = event.getWorld();
        if (!FFDHeightHooks.usesEndFlashLight(world) || world.provider.hasSkyLight()) return;
        Chunk chunk = event.getChunk();
        LOADED.put(ChunkPos.asLong(chunk.x, chunk.z), new Column(chunk));
        invalidate(world, chunk.x << 4, chunk.z << 4, (chunk.x << 4) + 15, (chunk.z << 4) + 15);
    }

    @SubscribeEvent
    public static void unload(ChunkEvent.Unload event) {
        Chunk chunk = event.getChunk();
        if (!event.getWorld().isRemote) return;
        long key = ChunkPos.asLong(chunk.x, chunk.z);
        Column column = LOADED.get(key);
        if (column == null || column.chunk != chunk) return;
        LOADED.remove(key, column);
        invalidate(event.getWorld(), chunk.x << 4, chunk.z << 4, (chunk.x << 4) + 15, (chunk.z << 4) + 15);
    }

    @SubscribeEvent
    public static void unloadWorld(WorldEvent.Unload event) {
        if (event.getWorld().isRemote) LOADED.values().removeIf(column -> column.chunk.getWorld() == event.getWorld());
    }

    public static void blockChanged(World world, BlockPos pos, IBlockState before, IBlockState after) {
        if (before == after || !FFDHeightHooks.usesEndFlashLight(world) || world.provider.hasSkyLight()) return;
        if (before.getLightOpacity(world, pos) == after.getLightOpacity(world, pos)) return;
        world.markBlockRangeForRenderUpdate(pos, pos);
    }

    static void invalidate(World world, int minX, int minZ, int maxX, int maxZ) {
        for (int z = (minZ - RANGE) >> 4; z <= (maxZ + RANGE) >> 4; z++) {
            for (int x = (minX - RANGE) >> 4; x <= (maxX + RANGE) >> 4; x++) {
                Column column = LOADED.get(ChunkPos.asLong(x, z));
                if (column != null && column.chunk.getWorld() == world) column.sections.clear();
            }
        }
    }

    static int sample(Chunk chunk, BlockPos pos) {
        int x = pos.getX() & 15;
        int z = pos.getZ() & 15;
        if (pos.getY() >= chunk.getHeightValue(x, z)) return 15;
        if (chunk.getBlockLightOpacity(pos) >= 15) return 0;
        Column column = LOADED.get(ChunkPos.asLong(chunk.x, chunk.z));
        if (column == null || column.chunk != chunk) return 0;
        byte[] section = column.sections.computeIfAbsent(pos.getY() >> 4,
                sectionY -> WORK.get().calculate(chunk, sectionY << 4));
        return section[(pos.getY() & 15) << 8 | z << 4 | x];
    }

    private static final class Column {
        final Chunk chunk;
        final Map<Integer, byte[]> sections = new ConcurrentHashMap<>();

        Column(Chunk chunk) {
            this.chunk = chunk;
        }
    }

    private static final class Propagation {
        private final byte[] light = new byte[SIZE];
        private final int[] heights = new int[PLANE];
        private final IntArrayFIFOQueue[] queues = new IntArrayFIFOQueue[15];
        private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        Propagation() {
            for (int level = 2; level < queues.length; level++) queues[level] = new IntArrayFIFOQueue();
        }

        byte[] calculate(Chunk chunk, int baseY) {
            int minX = (chunk.x << 4) - RANGE;
            int minZ = (chunk.z << 4) - RANGE;
            int minY = baseY - RANGE;
            for (int level = 2; level < queues.length; level++) queues[level].clear();
            Arrays.fill(light, (byte) 0);
            for (int z = 0; z < WIDTH; z++) {
                for (int x = 0; x < WIDTH; x++) {
                    int wx = minX + x;
                    int wz = minZ + z;
                    Column column = LOADED.get(ChunkPos.asLong(wx >> 4, wz >> 4));
                    int index = z * WIDTH + x;
                    if (column == null || column.chunk.getWorld() != chunk.getWorld()) {
                        heights[index] = WIDTH;
                        continue;
                    }
                    int height = column.chunk.getHeightValue(wx & 15, wz & 15) - minY;
                    heights[index] = height;
                    for (int y = Math.max(0, height); y < WIDTH; y++) light[y * PLANE + index] = 15;
                }
            }
            for (int i = 0; i < PLANE; i++) {
                int height = heights[i];
                int lowest = height - 1;
                if (i % WIDTH > 0) lowest = Math.min(lowest, heights[i - 1]);
                if (i % WIDTH < WIDTH - 1) lowest = Math.min(lowest, heights[i + 1]);
                if (i >= WIDTH) lowest = Math.min(lowest, heights[i - WIDTH]);
                if (i < PLANE - WIDTH) lowest = Math.min(lowest, heights[i + WIDTH]);
                for (int y = Math.max(0, lowest); y < Math.min(height, WIDTH); y++) {
                    offer(i + y * PLANE, 15, minX, minY, minZ, chunk.getWorld());
                }
            }
            for (int level = 14; level > 1; level--) {
                IntArrayFIFOQueue queue = queues[level];
                while (!queue.isEmpty()) {
                    int i = queue.dequeueInt();
                    if (light[i] != level) continue;
                    if (i % WIDTH > 0) offer(i - 1, level, minX, minY, minZ, chunk.getWorld());
                    if (i % WIDTH < WIDTH - 1) offer(i + 1, level, minX, minY, minZ, chunk.getWorld());
                    if (i % PLANE >= WIDTH) offer(i - WIDTH, level, minX, minY, minZ, chunk.getWorld());
                    if (i % PLANE < PLANE - WIDTH) offer(i + WIDTH, level, minX, minY, minZ, chunk.getWorld());
                    if (i >= PLANE) offer(i - PLANE, level, minX, minY, minZ, chunk.getWorld());
                    if (i < SIZE - PLANE) offer(i + PLANE, level, minX, minY, minZ, chunk.getWorld());
                }
            }
            byte[] result = new byte[4096];
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    int start = (y + RANGE) * PLANE + (z + RANGE) * WIDTH + RANGE;
                    System.arraycopy(light, start, result, y * 256 + z * 16, 16);
                }
            }
            return result;
        }

        public void offer(int i, int level, int minX, int minY, int minZ, World world) {
            if (light[i] >= level - 1) return;
            int x = minX + i % WIDTH;
            int z = minZ + i / WIDTH % WIDTH;
            Column column = LOADED.get(ChunkPos.asLong(x >> 4, z >> 4));
            if (column == null || column.chunk.getWorld() != world) return;
            cursor.setPos(x, minY + i / PLANE, z);
            int value = level - Math.max(1, column.chunk.getBlockLightOpacity(cursor));
            if (value <= light[i]) return;
            light[i] = (byte) value;
            if (value > 1) queues[value].enqueue(i);
        }
    }
}
