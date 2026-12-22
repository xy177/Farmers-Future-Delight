package xy177.farmersfuturedelight.common.world.modern;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.BlockStateContainer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.chunk.storage.RegionFile;
import net.minecraft.world.chunk.storage.RegionFileCache;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeDefinition.Stage;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.worldgen.WorldGenVerticalCaveBiomes.Access;

import javax.annotation.Nullable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class DecorationTerrainSnapshots {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final int MIN_Y = FFDModernWorldgenData.MIN_Y;
    private static final Map<Chunk, Terrain> LOADED = new WeakHashMap<>();
    private static final Map<WorldServer, PreviewCache> LOCAL_PREVIEWS =
            Collections.synchronizedMap(new WeakHashMap<>());

    static final class PreviewCache {
        private static final int CAPACITY = 128;
        private final Long2ObjectLinkedOpenHashMap<Terrain> previews = new Long2ObjectLinkedOpenHashMap<>(CAPACITY);

        synchronized Terrain get(long key) {
            return previews.getAndMoveToLast(key);
        }

        synchronized void put(long key, Terrain terrain) {
            previews.putAndMoveToLast(key, terrain);
            if (previews.size() > CAPACITY) previews.removeFirst();
        }

        synchronized void invalidate(long key) {
            previews.remove(key);
        }
    }

    private DecorationTerrainSnapshots() {
    }

    @FunctionalInterface
    public interface Previewer {
        Terrain prepare(StructureDecorationStage.Selection source, Stage beforeStage);
    }

    static boolean isSnapshotStage(Stage stage) {
        return stage == Stage.LOCAL_MODIFICATIONS || stage == Stage.UNDERGROUND_DECORATION
                || stage == Stage.VEGETATION;
    }

    private static NBTTagList encode(BlockStateContainer[] sections) {
        NBTTagList list = new NBTTagList();
        for (BlockStateContainer section : sections) {
            Palette palette = new Palette();
            int[] blocks = new int[4096];
            for (int index = 0; index < blocks.length; index++) {
                IBlockState state = section.get(index & 15, index >> 8, index >> 4 & 15);
                blocks[index] = palette.id(state);
            }
            NBTTagCompound tag = new NBTTagCompound();
            tag.setTag("Palette", palette.entries);
            if (palette.entries.tagCount() > 1) tag.setIntArray("Blocks", blocks);
            list.appendTag(tag);
        }
        return list;
    }

    static BlockStateContainer[] capture(int chunkX, int chunkZ, Access access, int maxYExclusive) {
        BlockStateContainer[] sections = new BlockStateContainer[(maxYExclusive - MIN_Y + 15) >> 4];
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;
        for (int index = 0; index < sections.length; index++) {
            BlockStateContainer section = new BlockStateContainer();
            sections[index] = section;
            int firstY = MIN_Y + (index << 4);
            for (int y = firstY; y < Math.min(firstY + 16, maxYExclusive); y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        section.set(x, y & 15, z, access.getState(startX + x, y, startZ + z));
                    }
                }
            }
        }
        return sections;
    }

    static void remember(Chunk chunk, Terrain terrain, BlockStateContainer[] vegetation) {
        terrain.vegetation = vegetation;
        LOADED.put(chunk, terrain);
        PreviewCache localPreviews = LOCAL_PREVIEWS.get(chunk.getWorld());
        if (localPreviews != null) localPreviews.invalidate(ChunkPos.asLong(chunk.x, chunk.z));
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        LOCAL_PREVIEWS.remove(event.getWorld());
    }

    @SubscribeEvent
    public static void save(ChunkDataEvent.Save event) {
        if (!(event.getWorld() instanceof WorldServer)) return;
        Chunk chunk = event.getChunk();
        Terrain terrain = LOADED.get(chunk);
        if (terrain == null || terrain.saved) return;
        File storage = storage((WorldServer) event.getWorld());
        if (storage == null) return;
        try (DataOutputStream output = RegionFileCache.getChunkOutputStream(storage, chunk.x, chunk.z)) {
            CompressedStreamTools.write(encodeTerrain(terrain), output);
        } catch (IOException exception) {
            LOGGER.warn("Could not save decoration terrain at {}", chunk.getPos(), exception);
            return;
        }
        terrain.saved = true;
    }

    @Nullable
    private static Terrain read(WorldServer world, int chunkX, int chunkZ) {
        Chunk chunk = world.getChunkProvider().id2ChunkMap.get(ChunkPos.asLong(chunkX, chunkZ));
        Terrain terrain = LOADED.get(chunk);
        if (terrain != null) return terrain;
        File storage = storage(world);
        if (storage == null) return null;
        RegionFile region = RegionFileCache.getRegionFileIfExists(storage, chunkX, chunkZ);
        if (region == null) return null;
        try (DataInputStream input = region.getChunkDataInputStream(chunkX & 31, chunkZ & 31)) {
            if (input == null) return null;
            terrain = decodeTerrain(CompressedStreamTools.read(input));
            terrain.saved = true;
            if (chunk != null) LOADED.put(chunk, terrain);
            return terrain;
        } catch (IOException exception) {
            LOGGER.warn("Could not read decoration terrain at {}, {}", chunkX, chunkZ, exception);
            return null;
        }
    }

    @Nullable
    private static File storage(WorldServer world) {
        if (!(world.getChunkProvider().chunkLoader instanceof AnvilChunkLoader)) return null;
        AnvilChunkLoader loader = (AnvilChunkLoader) world.getChunkProvider().chunkLoader;
        return new File(loader.chunkSaveLocation, "ffd_decoration_terrain");
    }

    private static NBTTagCompound encodeTerrain(Terrain terrain) {
        NBTTagCompound data = new NBTTagCompound();
        data.setInteger("MaxY", terrain.maxYExclusive);
        if (terrain.local != null) data.setTag("Local", encode(terrain.local));
        if (terrain.underground != null) data.setTag("Underground", encode(terrain.underground));
        if (terrain.vegetation != null) data.setTag("Vegetation", encode(terrain.vegetation));
        return data;
    }

    private static Terrain decodeTerrain(NBTTagCompound data) throws IOException {
        return new Terrain(data.getInteger("MaxY"), decode(data, "Local"), decode(data, "Underground"),
                decode(data, "Vegetation"));
    }

    public static final class Reader {
        private final WorldServer world;
        private final long currentChunk;
        private final Long2ObjectOpenHashMap<Neighbor> neighbors = new Long2ObjectOpenHashMap<>();
        Terrain current;
        Previewer previewer;
        boolean preview;
        boolean previewStatusRead;

        Reader(WorldServer world, int chunkX, int chunkZ) {
            this.world = world;
            currentChunk = ChunkPos.asLong(chunkX, chunkZ);
        }

        public boolean isPreview() {
            previewStatusRead = true;
            return preview;
        }

        @Nullable
        public IBlockState get(int x, int y, int z, Stage beforeStage) {
            if (!world.isCallingFromMinecraftThread()) {
                throw new IllegalStateException("Decoration terrain reads require the world thread");
            }
            if (!isSnapshotStage(beforeStage)) return null;
            int chunkX = x >> 4;
            int chunkZ = z >> 4;
            long chunk = ChunkPos.asLong(chunkX, chunkZ);
            boolean own = chunk == currentChunk;
            Terrain terrain = own ? current : neighbor(chunk, chunkX, chunkZ, beforeStage);
            if (terrain == null) return null;
            if (y < MIN_Y || y >= terrain.maxYExclusive) return Blocks.AIR.getDefaultState();
            BlockStateContainer[] sections;
            switch (beforeStage) {
                case LOCAL_MODIFICATIONS:
                    sections = terrain.local;
                    break;
                case UNDERGROUND_DECORATION:
                    sections = terrain.underground;
                    break;
                default:
                    sections = own ? terrain.vegetation : terrain.vegetation();
            }
            if (sections == null) return null;
            return sections[(y - MIN_Y) >> 4].get(x & 15, y & 15, z & 15);
        }

        @Nullable
        private Terrain neighbor(long chunk, int chunkX, int chunkZ, Stage beforeStage) {
            Neighbor entry = neighbors.get(chunk);
            if (entry == null) {
                entry = new Neighbor();
                neighbors.put(chunk, entry);
            }
            if (entry.terrain != null && entry.terrain.hasStage(beforeStage)) return entry.terrain;
            if (entry.attempted.add(beforeStage)) {
                Terrain terrain = readOrPreview(chunk, chunkX, chunkZ, beforeStage);
                if (terrain != null) entry.terrain = terrain;
            }
            return entry.terrain;
        }

        @Nullable
        private Terrain readOrPreview(long chunk, int chunkX, int chunkZ, Stage beforeStage) {
            Terrain terrain = read(world, chunkX, chunkZ);
            if (terrain != null || previewer == null || world.getChunkProvider().isChunkGeneratedAt(chunkX, chunkZ)) {
                return terrain;
            }
            StructureDecorationStage.Selection source = StructureDecorationStage.selectTerrain(world, chunkX, chunkZ);
            if (source == null || !source.capturesTerrain(beforeStage)) return null;
            PreviewCache localPreviews = LOCAL_PREVIEWS.computeIfAbsent(world,
                key -> new PreviewCache());
            if (beforeStage == Stage.LOCAL_MODIFICATIONS) {
                Terrain local = localPreviews.get(chunk);
                if (local != null) return local;
            }
            source.markPreview();
            terrain = previewer.prepare(source, beforeStage);
            if (terrain.local != null) {
                localPreviews.put(chunk, beforeStage == Stage.LOCAL_MODIFICATIONS
                    ? terrain : new Terrain(terrain.maxYExclusive, terrain.local, null));
            }
            return terrain;
        }

        private static final class Neighbor {
            final EnumSet<Stage> attempted = EnumSet.noneOf(Stage.class);
            Terrain terrain;
        }
    }

    static final class Palette {
        final NBTTagList entries = new NBTTagList();
        private final Object2IntOpenHashMap<IBlockState> ids = new Object2IntOpenHashMap<>();

        Palette() {
            ids.defaultReturnValue(-1);
        }

        int id(IBlockState state) {
            int id = ids.getInt(state);
            if (id < 0) {
                id = entries.tagCount();
                entries.appendTag(NBTUtil.writeBlockState(new NBTTagCompound(), state));
                ids.put(state, id);
            }
            return id;
        }
    }

    @Nullable
    private static BlockStateContainer[] decode(NBTTagCompound data, String name) throws IOException {
        if (!data.hasKey(name)) return null;
        NBTTagList list = data.getTagList(name, Constants.NBT.TAG_COMPOUND);
        int height = data.getInteger("MaxY") - MIN_Y;
        if (height <= 0 || height > FFDModernWorldgenData.HEIGHT || list.tagCount() != ((height + 15) >> 4)) {
            throw new IOException("Invalid decoration terrain height");
        }
        BlockStateContainer[] sections = new BlockStateContainer[list.tagCount()];
        for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
            NBTTagCompound tag = list.getCompoundTagAt(sectionIndex);
            NBTTagList paletteTag = tag.getTagList("Palette", Constants.NBT.TAG_COMPOUND);
            IBlockState[] palette = new IBlockState[paletteTag.tagCount()];
            for (int index = 0; index < palette.length; index++) {
                palette[index] = NBTUtil.readBlockState(paletteTag.getCompoundTagAt(index));
            }
            int[] blocks = tag.getIntArray("Blocks");
            if (palette.length != 1 && blocks.length != 4096) throw new IOException("Invalid decoration section");
            BlockStateContainer section = new BlockStateContainer();
            sections[sectionIndex] = section;
            if (palette.length == 1 && palette[0].equals(Blocks.AIR.getDefaultState())) continue;
            for (int index = 0; index < 4096; index++) {
                int id = palette.length == 1 ? 0 : blocks[index];
                if (id < 0 || id >= palette.length) throw new IOException("Invalid decoration palette index");
                section.set(index & 15, index >> 8, index >> 4 & 15, palette[id]);
            }
        }
        return sections;
    }

    public static final class Terrain {
        final int maxYExclusive;
        @Nullable
        final BlockStateContainer[] local;
        @Nullable
        final BlockStateContainer[] underground;
        private BlockStateContainer[] vegetation;
        private Supplier<BlockStateContainer[]> finishPreview;
        boolean saved;

        Terrain(int maxYExclusive, BlockStateContainer[] local, BlockStateContainer[] underground) {
            this(maxYExclusive, local, underground, (BlockStateContainer[]) null);
        }

        Terrain(int maxYExclusive, @Nullable BlockStateContainer[] local, BlockStateContainer[] underground,
                BlockStateContainer[] vegetation) {
            this.maxYExclusive = maxYExclusive;
            this.local = local;
            this.underground = underground;
            this.vegetation = vegetation;
        }

        Terrain(int maxYExclusive, BlockStateContainer[] local, BlockStateContainer[] underground,
                @Nullable Supplier<BlockStateContainer[]> finishPreview) {
            this(maxYExclusive, local, underground);
            this.finishPreview = finishPreview;
        }

        private boolean hasStage(Stage stage) {
            switch (stage) {
                case LOCAL_MODIFICATIONS:
                    return local != null;
                case UNDERGROUND_DECORATION:
                    return underground != null;
                default:
                    return vegetation != null || finishPreview != null;
            }
        }

        BlockStateContainer[] vegetation() {
            if (finishPreview != null) {
                vegetation = finishPreview.get();
                finishPreview = null;
            }
            return vegetation;
        }
    }
}
