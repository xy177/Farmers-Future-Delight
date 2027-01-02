package xy177.farmersfuturedelight.common.fluid;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMaps;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.ChunkWatchEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDMapIterators;
import xy177.farmersfuturedelight.common.network.FFDNetwork;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

public final class FFDFluidloggedData {
    private static final String NBT_DATA = "FFDFluidloggedFluids";
    private static final String NBT_POS = "Pos";
    private static final Object LOCK = new Object();
    private static final Map<World, Long2ObjectMap<Long2ObjectMap<String>>> WORLD_DATA = new WeakHashMap<>();
    private static final Map<Chunk, Long2ObjectMap<String>> UNLOADED_CHUNK_DATA = new WeakHashMap<>();

    private FFDFluidloggedData() {
    }

    @Nullable
    public static Fluid get(IBlockAccess access, BlockPos pos) {
        if (access instanceof FFDStoredFluidStates.Page) {
            return ((FFDStoredFluidStates.Page) access).getLoggedFluid(pos);
        }
        World world = resolveWorld(access);
        if (world == null) {
            return null;
        }
        String name;
        synchronized (LOCK) {
            Long2ObjectMap<String> data = chunkData(world, pos.getX() >> 4, pos.getZ() >> 4);
            name = data == null ? null : data.get(pos.toLong());
        }
        return name == null ? null : FluidRegistry.getFluid(name);
    }

    public static void set(World world, BlockPos pos, @Nullable Fluid fluid) {
        if (world == null || pos == null) {
            return;
        }
        if (world instanceof FFDStoredFluidStates.Page) {
            ((FFDStoredFluidStates.Page) world).setLoggedFluid(pos.toImmutable(),
                fluid == FluidRegistry.WATER ? null : fluid);
            return;
        }
        String name = fluid == null || fluid == FluidRegistry.WATER ? null : fluid.getName();
        if (!update(world, pos, name)) {
            return;
        }
        Chunk chunk = world.getChunkFromBlockCoords(pos);
        chunk.markDirty();
        if (!world.isRemote) {
            world.checkLight(pos);
            FFDNetwork.sendFluidloggedUpdate(world, pos, name);
        }
    }

    public static Long2ObjectMap<String> snapshot(World world, int chunkX, int chunkZ) {
        synchronized (LOCK) {
            Long2ObjectMap<String> data = chunkData(world, chunkX, chunkZ);
            return data == null || data.isEmpty() ? Long2ObjectMaps.emptyMap()
                    : copy(data);
        }
    }

    /**
     * Visits in snapshot order under the data lock, including begin(0) for an empty column.
     * Do not modify the table, query the world or invoke mod hooks from the visitor.
     */
    public static void visit(World world, int chunkX, int chunkZ, Visitor visitor) {
        synchronized (LOCK) {
            Long2ObjectMap<String> data = chunkData(world, chunkX, chunkZ);
            visitor.begin(data == null ? 0 : data.size());
            if (data == null) return;
            ObjectIterator<Long2ObjectMap.Entry<String>> rows = FFDMapIterators.fastIterator(data);
            while (rows.hasNext()) {
                Long2ObjectMap.Entry<String> row = rows.next();
                visitor.entry(row.getLongKey(), row.getValue());
            }
        }
    }

    /**
     * Compare a validated, position-unique save list independently of its iteration order.
     */
    public static boolean matches(World world, int chunkX, int chunkZ, NBTTagList expected) {
        synchronized (LOCK) {
            Long2ObjectMap<String> data = chunkData(world, chunkX, chunkZ);
            if (data == null) return expected.tagCount() == 0;
            if (data.size() != expected.tagCount()) return false;
            for (int i = 0; i < expected.tagCount(); ++i) {
                NBTTagCompound row = expected.getCompoundTagAt(i);
                Fluid fluid = FFDFluidIds.read(row);
                if (fluid == null || !fluid.getName().equals(data.get(row.getLong(NBT_POS)))) return false;
            }
            return true;
        }
    }

    @SubscribeEvent
    public static void loadChunkData(ChunkDataEvent.Load event) {
        NBTTagList list = event.getData().getTagList(NBT_DATA, Constants.NBT.TAG_COMPOUND);
        if (list.tagCount() == 0) {
            putChunk(event.getWorld(), event.getChunk().x, event.getChunk().z, Long2ObjectMaps.emptyMap());
            return;
        }
        Long2ObjectLinkedOpenHashMap<String> loaded = new Long2ObjectLinkedOpenHashMap<>(list.tagCount());
        for (int index = 0; index < list.tagCount(); index++) {
            NBTTagCompound entry = list.getCompoundTagAt(index);
            Fluid fluid = FFDFluidIds.read(entry);
            if (fluid != null) {
                loaded.put(entry.getLong(NBT_POS), fluid.getName());
            }
        }
        putChunk(event.getWorld(), event.getChunk().x, event.getChunk().z, loaded);
    }

    private static Long2ObjectLinkedOpenHashMap<String> copy(Long2ObjectMap<String> data) {
        Long2ObjectLinkedOpenHashMap<String> result = new Long2ObjectLinkedOpenHashMap<>(data.size());
        ObjectIterator<Long2ObjectMap.Entry<String>> entries = FFDMapIterators.fastIterator(data);
        while (entries.hasNext()) {
            Long2ObjectMap.Entry<String> entry = entries.next();
            result.put(entry.getLongKey(), entry.getValue());
        }
        return result;
    }

    @Nullable
    private static Long2ObjectMap<String> chunkData(World world, int chunkX, int chunkZ) {
        Long2ObjectMap<Long2ObjectMap<String>> chunks = WORLD_DATA.get(world);
        return chunks == null ? null : chunks.get(chunkKey(chunkX, chunkZ));
    }

    @SubscribeEvent
    public static void saveChunkData(ChunkDataEvent.Save event) {
        if (event.getWorld().isRemote) {
            return;
        }
        Chunk chunk = event.getChunk();
        Long2ObjectMap<String> source;
        Long2ObjectLinkedOpenHashMap<String> stored;
        synchronized (LOCK) {
            source = UNLOADED_CHUNK_DATA.get(chunk);
            if (source == null) source = chunkData(event.getWorld(), chunk.x, chunk.z);
            if (source == null || source.isEmpty()) {
                event.getData().removeTag(NBT_DATA);
                return;
            }
            stored = copy(source);
        }
        NBTTagList list = new NBTTagList();
        ObjectIterator<Long2ObjectMap.Entry<String>> entries = stored.long2ObjectEntrySet().fastIterator();
        while (entries.hasNext()) {
            Long2ObjectMap.Entry<String> entry = entries.next();
            BlockPos pos = BlockPos.fromLong(entry.getLongKey());
            IBlockState state = chunk.getBlockState(pos);
            Fluid fluid = FluidRegistry.getFluid(entry.getValue());
            if (!WaterloggedBlockApi.isWaterlogged(state) || fluid == null) {
                synchronized (LOCK) {
                    if (entry.getValue().equals(source.get(entry.getLongKey()))) {
                        source.remove(entry.getLongKey());
                        if (source.isEmpty()) {
                            Long2ObjectMap<Long2ObjectMap<String>> chunks = WORLD_DATA.get(chunk.getWorld());
                            long key = chunkKey(chunk.x, chunk.z);
                            if (chunks != null && chunks.get(key) == source) chunks.remove(key);
                        }
                    }
                }
                continue;
            }
            NBTTagCompound tag = new NBTTagCompound();
            tag.setLong(NBT_POS, entry.getLongKey());
            FFDFluidIds.write(tag, fluid);
            list.appendTag(tag);
        }
        if (list.tagCount() > 0) {
            event.getData().setTag(NBT_DATA, list);
        } else {
            event.getData().removeTag(NBT_DATA);
        }
    }

    public static void removeLocal(World world, BlockPos pos) {
        if (world instanceof FFDStoredFluidStates.Page) {
            set(world, pos, null);
            return;
        }
        update(world, pos, null);
    }

    @SubscribeEvent
    public static void watchChunk(ChunkWatchEvent.Watch event) {
        Chunk chunk = event.getChunkInstance();
        if (chunk != null) {
            FFDNetwork.sendFluidloggedChunk(event.getPlayer(), chunk.getWorld(), chunk.x, chunk.z,
                    snapshot(chunk.getWorld(), chunk.x, chunk.z));
        }
    }

    @SubscribeEvent
    public static void unloadChunk(ChunkEvent.Unload event) {
        synchronized (LOCK) {
            Long2ObjectMap<Long2ObjectMap<String>> worldData = WORLD_DATA.get(event.getWorld());
            if (worldData != null) {
                Long2ObjectMap<String> removed = worldData.remove(
                        chunkKey(event.getChunk().x, event.getChunk().z));
                if (!event.getWorld().isRemote && removed != null) {
                    UNLOADED_CHUNK_DATA.put(event.getChunk(), removed);
                }
            }
        }
    }

    @SubscribeEvent
    public static void loadChunk(ChunkEvent.Load event) {
        synchronized (LOCK) {
            Long2ObjectMap<String> retained = UNLOADED_CHUNK_DATA.remove(event.getChunk());
            if (retained != null) {
                putChunk(event.getWorld(), event.getChunk().x, event.getChunk().z, retained);
            }
        }
    }

    @SubscribeEvent
    public static void unloadWorld(WorldEvent.Unload event) {
        synchronized (LOCK) {
            WORLD_DATA.remove(event.getWorld());
            UNLOADED_CHUNK_DATA.keySet().removeIf(chunk -> chunk.getWorld() == event.getWorld());
        }
    }

    public static void receiveChunk(World world, int chunkX, int chunkZ,
                                    Long2ObjectMap<String> fluids) {
        putChunk(world, chunkX, chunkZ, fluids);
        world.markBlockRangeForRenderUpdate(chunkX << 4, -64, chunkZ << 4,
                (chunkX << 4) + 15, 319, (chunkZ << 4) + 15);
    }

    public static void receiveUpdate(World world, BlockPos pos, @Nullable String fluidName) {
        Fluid fluid = fluidName == null || fluidName.isEmpty()
                ? null : FluidRegistry.getFluid(fluidName);
        update(world, pos, fluid == null ? null : fluid.getName());
        world.markBlockRangeForRenderUpdate(pos, pos);
    }

    public static void putChunk(World world, int chunkX, int chunkZ, Long2ObjectMap<String> data) {
        synchronized (LOCK) {
            Long2ObjectMap<Long2ObjectMap<String>> worldData = chunks(world, !data.isEmpty());
            if (worldData == null) {
                return;
            }
            long key = chunkKey(chunkX, chunkZ);
            if (data.isEmpty()) {
                worldData.remove(key);
            } else {
                worldData.put(key, data);
            }
        }
    }

    @FunctionalInterface
    public interface Visitor {
        default void begin(int size) {
        }

        void entry(long pos, String name);
    }

    static boolean update(World world, BlockPos pos, @Nullable String name) {
        synchronized (LOCK) {
            Long2ObjectMap<Long2ObjectMap<String>> chunks = chunks(world, name != null);
            if (chunks == null) return false;
            long key = chunkKey(pos.getX() >> 4, pos.getZ() >> 4);
            Long2ObjectMap<String> data = chunks.get(key);
            if (data == null) {
                if (name == null) return false;
                data = new Long2ObjectLinkedOpenHashMap<>();
                chunks.put(key, data);
            }
            String previous = name == null ? data.remove(pos.toLong()) : data.put(pos.toLong(), name);
            if (data.isEmpty()) chunks.remove(key);
            return !Objects.equals(previous, name);
        }
    }

    @Nullable
    public static World resolveWorld(IBlockAccess access) {
        if (access instanceof World) {
            return (World) access;
        }
        World clientWorld = FarmerFutureDelight.proxy.getClientWorld();
        return clientWorld != null && clientWorld.provider != null ? clientWorld : null;
    }

    @Nullable
    public static Long2ObjectMap<Long2ObjectMap<String>> dataFor(World world, boolean create) {
        synchronized (LOCK) {
            return chunks(world, create);
        }
    }

    @Nullable
    private static Long2ObjectMap<Long2ObjectMap<String>> chunks(World world, boolean create) {
        return create ? WORLD_DATA.computeIfAbsent(world, ignored -> new Long2ObjectOpenHashMap<>())
                : WORLD_DATA.get(world);
    }

    public static long chunkKey(int chunkX, int chunkZ) {
        return chunkX & 0xFFFFFFFFL | (long) chunkZ << 32;
    }
}
