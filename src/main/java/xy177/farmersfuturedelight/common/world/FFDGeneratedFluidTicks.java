package xy177.farmersfuturedelight.common.world;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.fluids.IFluidBlock;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDGeneratedFluidTicks {
    public static final int EXPLICIT = 1 << 20;
    private static final String NBT_KEY = "FFDGeneratedFluidTicks";
    private static final Map<Chunk, IntArrayList> PENDING = Collections.synchronizedMap(new WeakHashMap<>());

    private FFDGeneratedFluidTicks() {
    }

    public static void rememberOverworld(Chunk chunk, IntArrayList updates) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int[] packed = updates.elements();
        for (int i = 0, count = updates.size(); i < count; i++) rememberExplicit(chunk, packed[i], pos);
    }

    private static void rememberExplicit(Chunk chunk, int packed, BlockPos.MutableBlockPos pos) {
        if ((packed & EXPLICIT) == 0) return;
        int y = FFDHeightHooks.unpackLocalBlockY(packed);
        if (chunk.getBlockState(position(chunk, packed, y, pos)).getBlock() instanceof IFluidBlock) {
            remember(chunk, packed);
        }
    }

    public static void remember(Chunk chunk, int packed) {
        PENDING.computeIfAbsent(chunk, ignored -> new IntArrayList()).add(packed);
    }

    public static void schedule(Chunk chunk, int yOffset) {
        IntArrayList updates = PENDING.remove(chunk);
        if (updates == null) return;
        World world = chunk.getWorld();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int[] packedPositions = updates.elements();
        for (int index = 0, count = updates.size(); index < count; index++) {
            int packed = packedPositions[index];
            int y = FFDHeightHooks.unpackLocalBlockY(packed) + yOffset;
            Block block = chunk.getBlockState(position(chunk, packed, y, pos)).getBlock();
            if (block instanceof IFluidBlock) {
                world.scheduleUpdate(pos.toImmutable(), block, block.tickRate(world));
            }
        }
        chunk.markDirty();
    }

    private static BlockPos position(Chunk chunk, int packed, int y, BlockPos.MutableBlockPos pos) {
        return pos.setPos((chunk.x << 4) + (packed >> 12 & 15), y, (chunk.z << 4) + (packed >> 8 & 15));
    }

    @SubscribeEvent
    public static void load(ChunkDataEvent.Load event) {
        int[] updates = event.getData().getIntArray(NBT_KEY);
        if (updates.length != 0) PENDING.put(event.getChunk(), IntArrayList.wrap(updates));
    }

    @SubscribeEvent
    public static void save(ChunkDataEvent.Save event) {
        IntArrayList updates = PENDING.get(event.getChunk());
        if (updates != null) event.getData().setIntArray(NBT_KEY, updates.toIntArray());
    }
}
