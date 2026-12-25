package xy177.farmersfuturedelight.common.world.modern;

import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrays;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import xy177.farmersfuturedelight.common.world.FFDGeneratedBlockEntities;
import xy177.farmersfuturedelight.common.world.FFDGeneratedFluidTicks;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeData;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeSampler;
import xy177.farmersfuturedelight.common.world.deep.DeepCaves;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge.Climate;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge.Input;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge.Kernel;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge.ResumeInput;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge.Terrain;
import xy177.farmersfuturedelight.common.world.modern.ModernTerrainPipeline.DecorationTerrain;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernSurfaceRules;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.worldgen.FFDStructureBeard;
import xy177.farmersfuturedelight.common.worldgen.WorldGenModernCarvers;
import xy177.farmersfuturedelight.common.worldgen.WorldGenModernOres;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInput;
import java.io.DataInputStream;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.MessageDigest;
import java.util.BitSet;
import java.util.concurrent.CancellationException;

final class ModernTerrainCheckpoint {
    private static final int LEGACY_VERSION = 4;
    // Version 5 introduced the seed-only density source. Version 6 binds the numeric registries and compact pages.
    private static final int NAMED_BIOMES_VERSION = 5;
    private static final int VERSION = 6;
    // Version 7 authenticates the page against the accompanying frozen climate instead of repeating its data.
    private static final int SHARED_VERSION = 7;
    private static final int CLIMATE = 1, TERRAIN = 2;
    private static final int MIN_Y = FFDModernWorldgenData.MIN_Y;
    private static final int MAX_Y = MIN_Y + FFDModernWorldgenData.HEIGHT;
    private static final int LOCAL_MASK = (1 << 20) - 1;

    private ModernTerrainCheckpoint() {}

    private static int maxY(Kernel kernel) {
        return kernel.deep ? ModernProtoChunk.DEEP_CAVES_TOP + 1 : MAX_Y;
    }

    private static int flags(Kernel kernel) {
        return (kernel.extended ? 1 : 0) | (kernel.deep ? 2 : 0) | (kernel.sky ? 4 : 0) | (kernel.mapFeatures ? 8 : 0);
    }

    private static byte[] beard(FFDStructureBeard confirmed) {
        MessageDigest digest = ModernGenerationRules.digest();
        confirmed.updateFingerprint(digest);
        return digest.digest();
    }

    private static byte[] pageDigest(byte[] data, byte[] climateDigest) {
        MessageDigest digest = ModernGenerationRules.digest();
        if (climateDigest != null) digest.update(climateDigest);
        return digest.digest(data);
    }

    static NBTTagCompound writeClimate(Climate climate, FFDVerticalBiomeData initial) {
        Buffer buffer = climate.kernel.borrowCheckpoint();
        try {
            Writer out = new Writer(buffer, CLIMATE, climate.kernel, climate.chunkX(), climate.chunkZ(), null);
            writeSnapshot(out, climate.snapshot, buffer.cells);
            CompressedStreamTools.write(initial.toNBT(), out);
            return out.finish();
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot save FFD climate", failure);
        } finally {
            buffer.release(climate.kernel);
        }
    }

    static Climate readClimate(Kernel kernel, int x, int z, NBTTagCompound tag) {
        try {
            Reader in = new Reader(CLIMATE, kernel, x, z, tag, null);
            ModernGenerationInput snapshot = readSnapshot(in, kernel, x, z, kernel.climateRadius, FFDStructureBeard.EMPTY);
            FFDVerticalBiomeData initial = readVertical(in, true);
            in.finish();
            Climate result = new Climate(kernel, snapshot, initial);
            result.rememberCheckpoint(tag);
            return result;
        } catch (CancellationException expired) {
            throw expired;
        } catch (IOException | RuntimeException failure) {
            throw new IllegalArgumentException("Invalid FFD climate for " + x + "," + z, failure);
        }
    }

    private static void writeSnapshot(DataOutput out, ModernGenerationInput input, int[] cells) throws IOException {
        out.writeByte(input.capturedRadius());
        TerrainPalette.writeBiomes(out, input, cells);
        if (input.surface != null) {
            input.surface.writeFrozen(out);
            input.surfaceOres.writeFrozen(out);
        }
    }

    private static ModernGenerationInput readSnapshot(Reader in, Kernel kernel, int x, int z, int radius,
                                                       FFDStructureBeard confirmed) throws IOException {
        if (in.readUnsignedByte() != radius) throw new IOException("Changed biome capture radius");
        Biome[] biomes = TerrainPalette.readBiomes(in, radius, in.namedBiomes);
        if (kernel.deep) {
            for (Biome biome : biomes) if (biome != Biomes.PLAINS) throw new IOException("Invalid deep biome");
            return new ModernGenerationInput(x, z, Biomes.PLAINS, confirmed, kernel.mapFeatures);
        }
        FFDModernSurfaceRules.SurfaceInput surface = kernel.extended
                ? FFDModernSurfaceRules.SurfaceInput.readFrozen(in, x, z) : null;
        WorldGenModernOres.SurfacePlan ores = kernel.extended
                ? WorldGenModernOres.SurfacePlan.readFrozen(in, kernel.seed, x, z) : null;
        return new ModernGenerationInput(x, z, radius, kernel.mapFeatures, biomes, surface, ores, kernel.seaLevel);
    }

    private static void writeSharedSnapshot(DataOutput out, ModernGenerationInput snapshot, Climate climate, int[] cells) throws IOException {
        int radius = snapshot.capturedRadius(), center = climate.snapshot.capturedRadius();
        if (center > radius) throw new IOException("Changed shared climate extent");
        if (center < radius) TerrainPalette.writeBiomes(out, snapshot, cells, center);
    }

    private static ModernGenerationInput readSharedSnapshot(Reader in, Kernel kernel, int x, int z, int radius,
                                                            FFDStructureBeard confirmed, Climate climate) throws IOException {
        int center = climate.snapshot.capturedRadius();
        if (center > radius) throw new IOException("Changed shared climate extent");
        if (kernel.deep) return new ModernGenerationInput(x, z, Biomes.PLAINS, confirmed, kernel.mapFeatures);
        if (center == radius) return climate.snapshot;
        Biome[] biomes = TerrainPalette.readBiomes(in, radius, false, climate.snapshot);
        return new ModernGenerationInput(x, z, radius, kernel.mapFeatures, biomes, null, null, kernel.seaLevel);
    }

    private static FFDVerticalBiomeData readVertical(Reader in, boolean initial) throws IOException {
        NBTTagCompound data = CompressedStreamTools.read(in, in.budget);
        if (!data.hasKey("CaveGeneration", 3)
                || data.getInteger("CaveGeneration") != FFDVerticalBiomeSampler.CURRENT_CAVE_GENERATION
                || initial && (data.hasKey("Overrides") || data.hasKey("TrialCaveVinesPending") || data.hasKey("ZoomSeed"))) {
            throw new IOException("Invalid vertical climate");
        }
        try {
            return FFDVerticalBiomeData.fromCheckpointNBT(data);
        } catch (IllegalArgumentException invalid) {
            throw new IOException("Invalid vertical biome record", invalid);
        }
    }

    static NBTTagCompound writeTerrain(Terrain terrain, int applied, Int2ObjectLinkedOpenHashMap<IBlockState> stored, Climate climate) {
        Input input = terrain.input;
        Buffer buffer = input.kernel.borrowCheckpoint();
        try {
            ModernProtoChunk proto = terrain.proto;
            DecorationTerrain decoration = proto.decorationTerrain;
            if ((decoration == null) == (terrain.completedLayers() < ModernGenerationBridge.LAYERS)) {
                throw new IllegalStateException("Unexpected pending FFD decoration state");
            }
            Writer out = new Writer(buffer, TERRAIN, input.kernel, input.chunkX, input.chunkZ, climate);
            out.write(beard(input.confirmed));
            out.writeByte(terrain.completedLayers());
            out.writeByte(applied);
            if (climate == null) {
                writeSnapshot(out, input.snapshot, buffer.cells);
                CompressedStreamTools.write(terrain.verticalBiomes().toNBT(), out);
            } else {
                writeSharedSnapshot(out, input.snapshot, climate, buffer.cells);
                boolean changed = !terrain.verticalBiomes().sameFrozenData(climate.checkpointInitial());
                out.writeBoolean(changed);
                if (changed) CompressedStreamTools.write(terrain.verticalBiomes().toNBT(), out);
            }
            if (decoration != null) {
                writeHeights(out, proto.surfaceHeights(), terrain.maxYExclusive());
                writeHeights(out, decoration.oceanFloorY, MAX_Y);
            }
            writeBits(out, terrain.carved);
            TerrainPalette.Writer palette = new TerrainPalette.Writer(out, input.kernel.checkpointStates);
            palette.sections(terrain, buffer.cells);
            int[] ticks = terrain.pendingFluidUpdates();
            TerrainPalette.writeUnsigned(out, ticks.length);
            for (int tick : ticks) TerrainPalette.writeUnsigned(out, tick);
            if (decoration != null) {
                IntSet support = (IntSet) decoration.generatedGlowLichen;
                TerrainPalette.writeUnsigned(out, support.size());
                for (IntIterator it = support.iterator(); it.hasNext(); )
                    TerrainPalette.writeUnsigned(out, it.nextInt());
                long[] overlay = decoration.decorationOverlay.keySet().toLongArray();
                LongArrays.quickSort(overlay);
                TerrainPalette.writeUnsigned(out, overlay.length);
                for (long key : overlay) {
                    out.writeLong(key);
                    palette.state(decoration.decorationOverlay.get(key));
                }
            }
            TerrainPalette.writeUnsigned(out, stored == null ? 0 : stored.size());
            if (stored != null) {
                ObjectIterator<Int2ObjectMap.Entry<IBlockState>> it = stored.int2ObjectEntrySet().fastIterator();
                while (it.hasNext()) {
                    Int2ObjectMap.Entry<IBlockState> entry = it.next();
                    TerrainPalette.writeUnsigned(out, entry.getIntKey());
                    palette.state(entry.getValue());
                }
            }
            proto.blockEntities().visit((x, y, z, state, data) -> {
                try {
                    if (x >> 4 != input.chunkX || z >> 4 != input.chunkZ || y < MIN_Y || y >= terrain.maxYExclusive()) {
                        throw new IOException("Foreign terrain block entity");
                    }
                    out.writeBoolean(true);
                    TerrainPalette.writeUnsigned(out, FFDHeightHooks.packLocalBlockChange(x, y, z));
                    palette.state(state);
                    CompressedStreamTools.write(data, out);
                } catch (IOException failure) {
                    throw new UncheckedIOException(failure);
                }
            });
            out.writeBoolean(false);
            terrain.columns.writeFrozen(out);
            out.writeBoolean(terrain.decorationFinished());
            return out.finish();
        } catch (IOException | UncheckedIOException failure) {
            throw new IllegalStateException("Cannot save FFD terrain", failure);
        } finally {
            buffer.release(input.kernel);
        }
    }

    static Terrain readTerrain(ResumeInput binding, NBTTagCompound tag, Climate climate) {
        Kernel kernel = binding.kernel;
        int x = binding.chunkX, z = binding.chunkZ;
        try {
            Reader in = new Reader(TERRAIN, kernel, x, z, tag, climate);
            in.requireDigest(beard(binding.confirmed), "Changed structure outline");
            int next = in.readUnsignedByte(), applied = in.readUnsignedByte();
            if (next > ModernGenerationBridge.LAYERS || applied >>> next != 0) throw new IOException("Invalid layer cursor");
            int radius = kernel.deep || kernel.extended ? 0 : kernel.radius;
            ModernGenerationInput snapshot = in.shared ? readSharedSnapshot(in, kernel, x, z, radius, binding.confirmed, climate)
                : readSnapshot(in, kernel, x, z, radius, binding.confirmed);
            Input input = new Input(binding, snapshot, in.shared ? climate : null).withoutClimate();
            FFDVerticalBiomeData current;
            ModernNoiseChunk noise = null;
            if (in.legacy) {
                FFDVerticalBiomeData initial = readVertical(in, true);
                current = in.flag() ? readVertical(in, false) : initial;
                noise = new ModernNoiseChunk(x, z, in);
            } else if (in.shared && !in.flag()) current = climate.checkpointInitial().copy();
            else current = readVertical(in, false);
            boolean pendingLayers = next < ModernGenerationBridge.LAYERS;
            boolean hasDecoration = pendingLayers || in.legacy;
            int top = maxY(kernel);
            int[] surfaces = hasDecoration ? readHeights(in, top, in.namedBiomes) : null;
            int[] oceanFloor = hasDecoration ? readHeights(in, MAX_Y, in.namedBiomes) : null;
            BitSet carved = readBits(in, WorldGenModernCarvers.maskIndex(0, top, 0), in.namedBiomes);
            TerrainPalette.Reader palette = new TerrainPalette.Reader(in, in.budget, kernel.checkpointStates, in.namedBiomes);
            ExtendedBlockStorage[] sections = palette.sections(kernel, MIN_Y, top);
            int[] ticks = new int[in.count(in.namedBiomes ? 4 : 1, Integer.MAX_VALUE)];
            for (int i = 0; i < ticks.length; i++) {
                int key = in.number();
                checkLocal(key & ~FFDGeneratedFluidTicks.EXPLICIT, MAX_Y);
                ticks[i] = key;
            }
            ModernProtoChunk proto = new ModernProtoChunk(kernel.minimum, kernel.maximum, noise, binding.confirmed,
                    sections, surfaces, IntArrayList.wrap(ticks));
            int volume = (top - MIN_Y) << 8;
            if (hasDecoration) {
                int candidates = in.count(in.namedBiomes ? 4 : 1, FFDModernWorldgenData.HEIGHT << 8);
                IntLinkedOpenHashSet support = new IntLinkedOpenHashSet(candidates);
                for (int i = 0; i < candidates; i++) {
                    int key = in.number();
                    checkLocal(key, MAX_Y);
                    if (!support.add(key)) throw new IOException("Duplicate lichen position");
                }
                int neighbors = in.count(in.namedBiomes ? 12 : 9, Integer.MAX_VALUE);
                Long2ObjectOpenHashMap<IBlockState> overlay = new Long2ObjectOpenHashMap<>(neighbors);
                for (int i = 0; i < neighbors; i++) {
                    long key = in.readLong();
                    int blockX = (int) (key >> 38), blockY = (int) (key << 52 >> 52), blockZ = (int) (key << 26 >> 38);
                    if (blockY < MIN_Y || blockY >= MAX_Y || blockX >> 4 == x && blockZ >> 4 == z
                        || overlay.put(key, palette.state()) != null) {
                        throw new IOException("Invalid neighbor decoration");
                    }
                }
                if (pendingLayers)
                    proto.decorationTerrain = new DecorationTerrain(snapshot, current, oceanFloor, support, overlay, null);
            }
            int fluids = in.count(in.namedBiomes ? 8 : 2, volume);
            Int2ObjectLinkedOpenHashMap<IBlockState> stored = fluids == 0 ? null : new Int2ObjectLinkedOpenHashMap<>(fluids);
            for (int i = 0; i < fluids; i++) {
                int key = in.number();
                IBlockState host = host(sections, key, top), fluid = palette.state();
                if (!Terrain.acceptsStoredFluid(host, fluid) || stored.put(key, fluid) != null) {
                    throw new IOException("Invalid stored terrain fluid");
                }
            }
            IntOpenHashSet entities = null;
            while (in.flag()) {
                if (entities == null) entities = new IntOpenHashSet();
                int key = in.number();
                IBlockState host = host(sections, key, top), expected = palette.state();
                if (!entities.add(key) || host.getBlock() != expected.getBlock() || !FFDGeneratedBlockEntities.hasTileEntity(host)
                        || !proto.blockEntities().stage((x << 4) + (key >> 12 & 15), FFDHeightHooks.unpackLocalBlockY(key),
                                (z << 4) + (key >> 8 & 15), expected, CompressedStreamTools.read(in, in.budget))) {
                    throw new IOException("Invalid terrain block entity");
                }
            }
            Terrain result = new Terrain(input, proto, carved, current, next, applied, stored, in, in.legacy, in.namedBiomes);
            if (in.flag()) result.restoreDecorationFinished();
            in.finish();
            return result;
        } catch (CancellationException expired) {
            throw expired;
        } catch (IOException | RuntimeException failure) {
            throw new IllegalArgumentException("Invalid FFD terrain for " + x + "," + z, failure);
        }
    }

    private static void writeHeights(DataOutput out, int[] heights, int top) throws IOException {
        if (heights.length != 256) throw new IOException("Invalid native surface height count");
        int width = 32 - Integer.numberOfLeadingZeros(top - MIN_Y);
        int packed = 0, bits = 0;
        for (int y : heights) {
            if (y < MIN_Y - 1 || y >= top) throw new IOException("Invalid native surface height");
            packed |= (y - MIN_Y + 1) << bits;
            bits += width;
            while (bits >= 8) {
                out.writeByte(packed);
                packed >>>= 8;
                bits -= 8;
            }
        }
    }

    private static int[] readHeights(DataInput in, int top, boolean legacy) throws IOException {
        int[] heights = new int[256];
        int width = 32 - Integer.numberOfLeadingZeros(top - MIN_Y), mask = (1 << width) - 1;
        int bits = 0, packed = 0;
        for (int i = 0; i < heights.length; i++) {
            int y;
            if (legacy) y = in.readShort();
            else {
                while (bits < width) {
                    packed |= in.readUnsignedByte() << bits;
                    bits += 8;
                }
                y = (packed & mask) + MIN_Y - 1;
                packed >>>= width;
                bits -= width;
            }
            if (y < MIN_Y - 1 || y >= top) throw new IOException("Invalid native surface height");
            heights[i] = y;
        }
        return heights;
    }

    static void writeBits(DataOutput out, BitSet bits) throws IOException {
        if (bits.isEmpty()) {
            out.writeByte(0);
            return;
        }
        byte[] bytes = bits.toByteArray();
        TerrainPalette.writeUnsigned(out, bytes.length);
        out.write(bytes);
    }

    private static void checkLocal(int key, int top) throws IOException {
        int y = FFDHeightHooks.unpackLocalBlockY(key);
        if ((key & ~LOCAL_MASK) != 0 || y < MIN_Y || y >= top) throw new IOException("Invalid terrain position");
    }

    private static IBlockState host(ExtendedBlockStorage[] sections, int key, int top) throws IOException {
        checkLocal(key, top);
        int y = FFDHeightHooks.unpackLocalBlockY(key);
        ExtendedBlockStorage section = sections[(y - MIN_Y) >> 4];
        return section == null ? Blocks.AIR.getDefaultState() : section.get(key >> 12 & 15, y & 15, key >> 8 & 15);
    }

    static BitSet readBits(DataInput in, int limit, boolean legacy) throws IOException {
        int length = legacy ? in.readInt() : TerrainPalette.readUnsigned(in);
        if (length < 0 || length > (limit + 7) / 8) throw new IOException("Invalid terrain mask size");
        if (length == 0) return new BitSet();
        byte[] bytes = new byte[length];
        in.readFully(bytes);
        BitSet bits = BitSet.valueOf(bytes);
        if (bits.length() > limit) throw new IOException("Invalid terrain mask index");
        return bits;
    }

    /**
     * Detached NBT owns its exact-sized byte array. No world, palette or oversized spill stays in the pool.
     */
    static final class Buffer extends ByteArrayOutputStream {
        final int[] cells = new int[4096];
        private final byte[] initial;

        Buffer() {
            super(32768);
            initial = buf;
        }

        void release(Kernel kernel) {
            count = 0;
            buf = initial;
            kernel.releaseCheckpoint(this);
        }
    }

    private static final class Writer extends DataOutputStream {
        private final int version;
        private final byte[] climateDigest;

        Writer(Buffer buffer, int type, Kernel kernel, int x, int z, Climate shared) throws IOException {
            super(buffer);
            version = shared == null ? VERSION : SHARED_VERSION;
            climateDigest = shared == null ? null : shared.checkpointDigest();
            writeInt(version);
            writeByte(type);
            writeLong(kernel.seed);
            writeInt(kernel.dimension);
            writeInt(x);
            writeInt(z);
            writeByte(flags(kernel));
            writeInt(kernel.seaLevel);
            writeInt(MIN_Y);
            writeInt(maxY(kernel));
            writeInt(kernel.deep ? DeepCaves.OFFSET : 0);
            write(kernel.checkpointRules);
        }

        NBTTagCompound finish() {
            byte[] data = ((ByteArrayOutputStream) out).toByteArray();
            NBTTagCompound result = new NBTTagCompound();
            result.setInteger("Version", version);
            result.setByteArray("Data", data);
            result.setByteArray("Digest", pageDigest(data, climateDigest));
            return result;
        }
    }

    private static final class Reader extends DataInputStream {
        final NBTSizeTracker budget;
        final boolean legacy;
        final boolean namedBiomes;
        final boolean shared;

        Reader(int type, Kernel kernel, int x, int z, NBTTagCompound tag, Climate climate) throws IOException {
            super(new ByteArrayInputStream(payload(tag, type, kernel, x, z, climate)));
            budget = new NBTSizeTracker(Math.max(2097152L, available() * 32L));
            int version = readInt();
            legacy = version == LEGACY_VERSION;
            namedBiomes = version <= NAMED_BIOMES_VERSION;
            shared = version == SHARED_VERSION;
            if (version != tag.getInteger("Version") || readUnsignedByte() != type || readLong() != kernel.seed
                    || readInt() != kernel.dimension || readInt() != x || readInt() != z
                    || readUnsignedByte() != flags(kernel) || readInt() != kernel.seaLevel
                    || readInt() != MIN_Y || readInt() != maxY(kernel) || readInt() != (kernel.deep ? DeepCaves.OFFSET : 0)) {
                throw new IOException("Foreign FFD generation page");
            }
            requireDigest(namedBiomes ? kernel.rules : kernel.checkpointRules,
                namedBiomes ? "Changed FFD generation rules" : "Changed FFD generation rules or surface biome binding");
        }

        private static byte[] payload(NBTTagCompound tag, int type, Kernel kernel, int x, int z, Climate climate) throws IOException {
            if (tag == null || !tag.hasKey("Version", 3)
                    || !tag.hasKey("Data", 7) || !tag.hasKey("Digest", 7)) {
                throw new IOException("Unsupported FFD page format");
            }
            int version = tag.getInteger("Version");
            if (version != VERSION && version != SHARED_VERSION && version != NAMED_BIOMES_VERSION && version != LEGACY_VERSION) {
                throw new IOException("Unsupported FFD page format");
            }
            byte[] climateDigest = null;
            if (version == SHARED_VERSION) {
                if (type != TERRAIN || climate == null || climate.kernel != kernel || climate.chunkX() != x || climate.chunkZ() != z) {
                    throw new IOException("Missing or foreign shared FFD climate");
                }
                climateDigest = climate.checkpointDigest();
            }
            byte[] data = tag.getByteArray("Data");
            if (!MessageDigest.isEqual(pageDigest(data, climateDigest), tag.getByteArray("Digest"))) {
                throw new IOException("Damaged FFD generation page");
            }
            return data;
        }

        void requireDigest(byte[] expected, String message) throws IOException {
            byte[] actual = new byte[expected.length];
            readFully(actual);
            if (!MessageDigest.isEqual(expected, actual)) throw new IOException(message);
        }

        int count(int bytesPerEntry, int maximum) throws IOException {
            int count = number();
            if (count < 0 || count > maximum || count > available() / bytesPerEntry) {
                throw new IOException("Invalid terrain record count");
            }
            return count;
        }

        int number() throws IOException {
            return namedBiomes ? readInt() : TerrainPalette.readUnsigned(this);
        }

        boolean flag() throws IOException {
            int flag = readUnsignedByte();
            if (flag > 1) throw new IOException("Invalid terrain record flag");
            return flag != 0;
        }

        void finish() throws IOException {
            if (available() != 0) throw new IOException("Unexpected trailing terrain data");
        }
    }
}
