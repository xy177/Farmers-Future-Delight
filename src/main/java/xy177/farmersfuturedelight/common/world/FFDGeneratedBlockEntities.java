package xy177.farmersfuturedelight.common.world;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.world.deep.DeepCaves;
import xy177.farmersfuturedelight.common.world.modern.ModernSectionContents;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDGeneratedBlockEntities {
    private static final Map<Chunk, Map<BlockPos, Entry>> PENDING = Collections.synchronizedMap(new WeakHashMap<>());

    private FFDGeneratedBlockEntities() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getWorld() instanceof WorldServer)) return;
        WorldServer world = (WorldServer) event.getWorld();
        Chunk chunk = event.getChunk();
        if (world.isCallingFromMinecraftThread()) {
            restoreMissingTiles(world, chunk);
        } else {
            world.addScheduledTask(() -> restoreMissingTiles(world, chunk));
        }
    }

    public static void restoreMissingTiles(WorldServer world, Chunk chunk) {
        if (!(world.provider.getDimension() == 0 && FFDHeightHooks.isExtended(world))
                && !DeepCaves.isDeepCaves(world)) return;
        if (world.getChunkProvider().getLoadedChunk(chunk.x, chunk.z) != chunk) return;

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean repaired = applyPending(world, chunk);
        for (ExtendedBlockStorage section : chunk.getBlockStorageArray()) {
            if (section == null || section.isEmpty()
                    || !ModernSectionContents.mayContain(section, FFDGeneratedBlockEntities::hasTileEntity)) {
                continue;
            }
            for (int localY = 0; localY < 16; localY++) {
                for (int localZ = 0; localZ < 16; localZ++) {
                    for (int localX = 0; localX < 16; localX++) {
                        IBlockState state = section.get(localX, localY, localZ);
                        if (!hasTileEntity(state)) continue;
                        pos.setPos((chunk.x << 4) + localX, section.getYLocation() + localY, (chunk.z << 4) + localZ);
                        if (chunk.getTileEntity(pos, Chunk.EnumCreateEntityType.CHECK) != null) continue;
                        TileEntity tile = state.getBlock().createTileEntity(world, state);
                        if (tile == null) continue;
                        tile.setPos(pos.toImmutable());
                        chunk.addTileEntity(tile);
                        repaired = true;
                    }
                }
            }
        }
        if (repaired) chunk.markDirty();
    }

    public static boolean hasTileEntity(IBlockState state) {
        return state.getBlock().hasTileEntity(state);
    }

    private static boolean applyPending(WorldServer world, Chunk chunk) {
        Map<BlockPos, Entry> entries = PENDING.remove(chunk);
        if (entries == null) return false;
        boolean applied = false;
        for (Map.Entry<BlockPos, Entry> pending : entries.entrySet()) {
            BlockPos pos = pending.getKey();
            Entry entry = pending.getValue();
            IBlockState state = chunk.getBlockState(pos);
            if (state.getBlock() != entry.state.getBlock() || !hasTileEntity(state)
                    || chunk.getTileEntity(pos, Chunk.EnumCreateEntityType.CHECK) != null) continue;

            TileEntity tile = state.getBlock().createTileEntity(world, state);
            if (tile == null || (state != entry.state && tile.shouldRefresh(world, pos, entry.state, state))) continue;
            if (tile.getWorld() != world) tile.setWorld(world);
            tile.setPos(pos);
            NBTTagCompound data = entry.data;
            data.setInteger("x", pos.getX());
            data.setInteger("y", pos.getY());
            data.setInteger("z", pos.getZ());
            ResourceLocation id = TileEntity.getKey(tile.getClass());
            if (id != null) data.setString("id", id.toString());
            tile.readFromNBT(data);
            chunk.addTileEntity(tile);
            applied = true;
        }
        return applied;
    }

    public static final class Pending {
        private Map<BlockPos, Entry> entries;

        public boolean stage(int x, int y, int z, IBlockState state, NBTTagCompound data) {
            if (!hasTileEntity(state)) return false;
            if (entries == null) entries = new HashMap<>();
            entries.put(new BlockPos(x, y, z), new Entry(state, data.copy()));
            return true;
        }

        public void blockChanged(int x, int y, int z, IBlockState state) {
            if (entries == null || entries.isEmpty()) return;
            BlockPos pos = new BlockPos(x, y, z);
            Entry entry = entries.get(pos);
            if (entry != null && (entry.state.getBlock() != state.getBlock() || !hasTileEntity(state))) entries.remove(pos);
        }

        public void remember(Chunk chunk, int yOffset) {
            if (entries == null || entries.isEmpty()) return;
            if (yOffset == 0) {
                PENDING.put(chunk, entries);
            } else {
                Map<BlockPos, Entry> actual = new HashMap<>();
                entries.forEach((pos, entry) -> actual.put(pos.up(yOffset), entry));
                PENDING.put(chunk, actual);
            }
            entries = null;
        }
    }

    private static final class Entry {
        private final IBlockState state;
        private final NBTTagCompound data;

        private Entry(IBlockState state, NBTTagCompound data) {
            this.state = state;
            this.data = data;
        }
    }
}
