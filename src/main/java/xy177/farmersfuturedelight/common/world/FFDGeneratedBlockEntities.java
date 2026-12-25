package xy177.farmersfuturedelight.common.world;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.Collections;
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
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge;
import xy177.farmersfuturedelight.common.world.modern.ModernSectionContents;
import xy177.farmersfuturedelight.common.world.modern.ModernTerrainPipeline;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDGeneratedBlockEntities {
    private static final Map<Chunk, Batch> PENDING = Collections.synchronizedMap(new WeakHashMap<>());

    private FFDGeneratedBlockEntities() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getWorld() instanceof WorldServer) || ModernGenerationBridge.managed(event.getWorld())) return;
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
        Batch batch = PENDING.remove(chunk);
        if (batch == null) return false;
        boolean applied = false;
        for (ObjectIterator<Long2ObjectMap.Entry<Entry>> it = batch.entries.long2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
            Long2ObjectMap.Entry<Entry> pending = it.next();
            long key = pending.getLongKey();
            BlockPos pos = new BlockPos((int) (key >> 38), (int) (key << 52 >> 52) + batch.yOffset,
                    (int) (key << 26 >> 38));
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

    @FunctionalInterface
    public interface Visitor {
        void accept(int x, int y, int z, IBlockState state, NBTTagCompound data);
    }

    public static final class Pending {
        private Long2ObjectLinkedOpenHashMap<Entry> entries;
        private ModernGenerationBridge.Protection protection;

        public void protect(ModernGenerationBridge.Protection protection) {
            this.protection = protection;
        }

        public boolean stage(int x, int y, int z, IBlockState state, NBTTagCompound data) {
            if (!hasTileEntity(state) || protection != null && protection.protectedAt(x & 15, y, z & 15)) return false;
            if (entries == null) entries = new Long2ObjectLinkedOpenHashMap<>();
            entries.put(ModernTerrainPipeline.blockKey(x, y, z), new Entry(state, data.copy()));
            return true;
        }

        public void blockChanged(int x, int y, int z, IBlockState state) {
            if (entries == null || entries.isEmpty()) return;
            long pos = ModernTerrainPipeline.blockKey(x, y, z);
            Entry entry = entries.get(pos);
            if (entry != null && (entry.state.getBlock() != state.getBlock() || !hasTileEntity(state))) entries.remove(pos);
        }

        public void remove(int x, int y, int z) {
            if (entries != null && (protection == null || !protection.protectedAt(x & 15, y, z & 15))) {
                entries.remove(ModernTerrainPipeline.blockKey(x, y, z));
            }
        }

        public void visit(Visitor visitor) {
            if (entries == null) return;
            for (ObjectIterator<Long2ObjectMap.Entry<Entry>> it = entries.long2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
                Long2ObjectMap.Entry<Entry> pair = it.next();
                long key = pair.getLongKey();
                Entry entry = pair.getValue();
                visitor.accept((int) (key >> 38), (int) (key << 52 >> 52), (int) (key << 26 >> 38),
                        entry.state, entry.data.copy());
            }
        }

        public void remember(Chunk chunk, int yOffset) {
            if (entries == null || entries.isEmpty()) return;
            PENDING.put(chunk, new Batch(entries, yOffset));
            entries = null;
        }
    }

    private static final class Batch {
        final Long2ObjectLinkedOpenHashMap<Entry> entries;
        final int yOffset;

        Batch(Long2ObjectLinkedOpenHashMap<Entry> entries, int yOffset) {
            this.entries = entries;
            this.yOffset = yOffset;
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
