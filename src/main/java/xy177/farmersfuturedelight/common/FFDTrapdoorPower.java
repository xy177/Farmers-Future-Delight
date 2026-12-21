package xy177.farmersfuturedelight.common;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.block.Block;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.block.BlockCopperTrapDoor;
import xy177.farmersfuturedelight.common.block.BlockNetherTrapDoor;
import xy177.farmersfuturedelight.common.block.BlockOverworldTrapDoor;
import xy177.farmersfuturedelight.core.FFDGameplayHooks;

import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDTrapdoorPower {
    private static final String TAG = "FFDPoweredTrapdoors";
    private static final Map<Chunk, LongSet> POWERED = new WeakHashMap<>();

    private FFDTrapdoorPower() {}

    public static int onNeighborChanged(IBlockState state, World world, BlockPos pos) {
        if (world.isRemote) return -1;
        boolean signal = world.isBlockPowered(pos);
        if (!setPowered(world.getChunkFromBlockCoords(pos), pos, signal)
                || signal == state.getValue(BlockTrapDoor.OPEN)) return -1;
        int flags = FFDCompat.isFluidloggedApiLoaded() ? 6 : 2;
        boolean changed = world.setBlockState(pos, state.withProperty(BlockTrapDoor.OPEN, signal), flags);
        FFDGameplayHooks.updateWaterloggedTrapdoor(changed, world, pos);
        return changed ? (signal ? 1 : 0) : -1;
    }

    public static void onPlaced(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote && !(state.getBlock() instanceof BlockCopperTrapDoor)) {
            setPowered(world.getChunkFromBlockCoords(pos), pos, world.isBlockPowered(pos));
        }
    }

    public static void onBlockChanged(IBlockState old, Chunk chunk, BlockPos pos, IBlockState next) {
        if (old == null || old.getBlock() == next.getBlock() || !(old.getBlock() instanceof BlockTrapDoor)
                || chunk.getWorld().isRemote) return;
        if (!isWaterloggingChange(old, next.getBlock()) && !isWaterloggingChange(next, old.getBlock())) {
            setPowered(chunk, pos, false);
        }
    }

    public static boolean isWaterloggingChange(IBlockState state, Block other) {
        Block block = state.getBlock();
        if (block instanceof BlockCopperTrapDoor) return false;
        if (block instanceof BlockOverworldTrapDoor) {
            BlockOverworldTrapDoor door = (BlockOverworldTrapDoor) block;
            return door.isWaterloggedState(state) && door.setWaterloggedState(state, false).getBlock() == other;
        }
        if (block instanceof BlockNetherTrapDoor) {
            BlockNetherTrapDoor door = (BlockNetherTrapDoor) block;
            return door.isWaterloggedState(state) && door.setWaterloggedState(state, false).getBlock() == other;
        }
        return false;
    }

    public static synchronized boolean setPowered(Chunk chunk, BlockPos pos, boolean signal) {
        LongSet positions = POWERED.get(chunk);
        if (signal && positions == null) {
            positions = new LongLinkedOpenHashSet();
            POWERED.put(chunk, positions);
        }
        if (positions == null) return false;
        boolean changed = signal ? positions.add(pos.toLong()) : positions.remove(pos.toLong());
        if (positions.isEmpty()) POWERED.remove(chunk);
        if (changed) chunk.markDirty();
        return changed;
    }

    @SubscribeEvent
    public static synchronized void load(ChunkDataEvent.Load event) {
        if (event.getWorld().isRemote) return;
        NBTTagList list = event.getData().getTagList(TAG, Constants.NBT.TAG_LONG);
        if (list.hasNoTags()) return;
        LongSet positions = new LongLinkedOpenHashSet();
        for (int index = 0; index < list.tagCount(); index++) {
            positions.add(((NBTTagLong) list.get(index)).getLong());
        }
        POWERED.put(event.getChunk(), positions);
    }

    @SubscribeEvent
    public static synchronized void save(ChunkDataEvent.Save event) {
        if (event.getWorld().isRemote) return;
        LongSet positions = POWERED.get(event.getChunk());
        if (positions == null) {
            event.getData().removeTag(TAG);
            return;
        }
        NBTTagList list = new NBTTagList();
        for (LongIterator iterator = positions.iterator(); iterator.hasNext(); ) {
            list.appendTag(new NBTTagLong(iterator.nextLong()));
        }
        event.getData().setTag(TAG, list);
    }
}
