package xy177.farmersfuturedelight.common.world.modern;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.NibbleArray;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

final class TerrainPalette {
    private TerrainPalette() {}

    static void writeBiomes(DataOutput out, ModernGenerationInput snapshot, int[] scratch) throws IOException {
        writeBiomes(out, snapshot, scratch, -1);
    }

    static void writeBiomes(DataOutput out, ModernGenerationInput snapshot, int[] scratch, int excludedRadius) throws IOException {
        int radius = snapshot.capturedRadius();
        if (excludedRadius < -1 || excludedRadius >= radius) throw new IOException("Invalid biome halo extent");
        int width = (radius * 2 + 1) << 4;
        int inner = excludedRadius < 0 ? 0 : (excludedRadius * 2 + 1) << 4;
        int first = (width - inner) >>> 1, last = first + inner;
        int length = width * width - inner * inner;
        int minX = (snapshot.chunkX - radius) << 4, minZ = (snapshot.chunkZ - radius) << 4;
        Reference2IntOpenHashMap<Biome> palette = new Reference2IntOpenHashMap<>();
        palette.defaultReturnValue(-1);
        int[] cells = length <= scratch.length ? scratch : new int[length];
        for (int z = 0, pos = 0; z < width; z++) for (int x = 0; x < width; x++) {
            if (z >= first && z < last && x >= first && x < last) continue;
            Biome biome = snapshot.biomeAt(minX + x, minZ + z);
            int entry = palette.getInt(biome);
            if (entry == -1) {
                entry = palette.size();
                palette.put(biome, entry);
            }
            cells[pos++] = entry;
        }
        int count = palette.size();
        int[] ids = new int[count];
        for (ObjectIterator<Reference2IntMap.Entry<Biome>> it = palette.reference2IntEntrySet().fastIterator(); it.hasNext(); ) {
            Reference2IntMap.Entry<Biome> entry = it.next();
            Biome biome = entry.getKey();
            int id = Biome.getIdForBiome(biome);
            if (id < 0 || Biome.getBiome(id) != biome) throw new IOException("Unregistered surface biome");
            ids[entry.getIntValue()] = id;
        }
        writeUnsigned(out, count);
        writeBiomeIds(out, ids);
        writeCells(out, cells, length, count);
    }

    static void writeBiomeIds(DataOutput out, int[] ids) throws IOException {
        int maximum = 0;
        for (int id : ids) {
            if (id < 0) throw new IOException("Invalid surface biome ID " + id);
            maximum = Math.max(maximum, id);
        }
        int bytes = maximum <= 255 ? 1 : maximum <= 65535 ? 2 : 4;
        out.writeByte(bytes);
        switch (bytes) {
            case 1:
                for (int id : ids) out.writeByte(id);
                break;
            case 2:
                for (int id : ids) out.writeShort(id);
                break;
            default:
                for (int id : ids) out.writeInt(id);
        }
    }

    static int readBiomeId(DataInput in, int bytes) throws IOException {
        switch (bytes) {
            case 1:
                return in.readUnsignedByte();
            case 2:
                return in.readUnsignedShort();
            case 4:
                int id = in.readInt();
                if (id < 0) throw new IOException("Invalid surface biome ID " + id);
                return id;
            default:
                throw new IOException("Invalid surface biome ID width " + bytes);
        }
    }

    static Biome[] readBiomes(DataInput in, int radius, boolean legacyNames) throws IOException {
        return readBiomes(in, radius, legacyNames, null);
    }

    static Biome[] readBiomes(DataInput in, int radius, boolean legacyNames, ModernGenerationInput center) throws IOException {
        int width = (radius * 2 + 1) << 4;
        int inner = center == null ? 0 : (center.capturedRadius() * 2 + 1) << 4;
        if (inner >= width) throw new IOException("Invalid biome halo extent");
        int first = (width - inner) >>> 1, last = first + inner;
        int length = width * width - inner * inner;
        int count = legacyNames ? in.readInt() : readUnsigned(in);
        if (count < 1 || count > length) throw new IOException("Invalid climate palette size");
        Biome[] palette = new Biome[count];
        int bytes = legacyNames ? 4 : in.readUnsignedByte();
        for (int i = 0; i < count; i++) {
            int id = readBiomeId(in, bytes);
            Biome value = Biome.getBiome(id);
            if (value == null || Biome.getIdForBiome(value) != id
                || legacyNames && (value.getRegistryName() == null || !value.getRegistryName().toString().equals(in.readUTF()))) {
                throw new IOException("Surface biome binding changed at ID " + id);
            }
            palette[i] = value;
        }
        Biome[] result = new Biome[width * width];
        if (count == 1 && center == null) {
            Arrays.fill(result, palette[0]);
            return result;
        }
        int bits = 0, packed = 0;
        int cellWidth = 32 - Integer.numberOfLeadingZeros(count - 1), mask = (1 << cellWidth) - 1;
        int minX = center == null ? 0 : (center.chunkX - radius) << 4;
        int minZ = center == null ? 0 : (center.chunkZ - radius) << 4;
        for (int z = 0, pos = 0; z < width; z++)
            for (int x = 0; x < width; x++, pos++) {
                if (z >= first && z < last && x >= first && x < last) {
                    result[pos] = center.biomeAt(minX + x, minZ + z);
                    continue;
                }
                while (bits < cellWidth) {
                    packed |= in.readUnsignedByte() << bits;
                    bits += 8;
                }
                int cell = packed & mask;
                if (cell >= count) throw new IOException("Terrain palette index out of bounds");
                result[pos] = palette[cell];
                packed >>>= cellWidth;
                bits -= cellWidth;
        }
        return result;
    }

    static void writeUnsigned(DataOutput out, int value) throws IOException {
        if (value < 0) throw new IOException("Negative terrain record value");
        while ((value & ~127) != 0) {
            out.writeByte(value & 127 | 128);
            value >>>= 7;
        }
        out.writeByte(value);
    }

    static int readUnsigned(DataInput in) throws IOException {
        int value = 0;
        for (int shift = 0; shift <= 28; shift += 7) {
            int next = in.readUnsignedByte();
            if (shift == 28 && (next & 248) != 0) throw new IOException("Terrain record value exceeds integer range");
            value |= (next & 127) << shift;
            if ((next & 128) == 0) {
                if (shift != 0 && next == 0) throw new IOException("Noncanonical terrain record value");
                return value;
            }
        }
        throw new IOException("Invalid terrain record value");
    }

    private static void writeCells(DataOutput out, int[] cells, int length, int count) throws IOException {
        if (count == 1) return;
        int width = 32 - Integer.numberOfLeadingZeros(count - 1);
        int bits = 0, value = 0;
        for (int i = 0; i < length; i++) {
            value |= cells[i] << bits;
            bits += width;
            while (bits >= 8) {
                out.writeByte(value);
                value >>>= 8;
                bits -= 8;
            }
        }
    }

    private static void readCells(DataInput in, int[] cells, int count) throws IOException {
        int width = 32 - Integer.numberOfLeadingZeros(count - 1);
        int mask = (1 << width) - 1;
        int bits = 0, value = 0;
        for (int i = 0; i < cells.length; i++) {
            while (bits < width) {
                value |= in.readUnsignedByte() << bits;
                bits += 8;
            }
            int cell = value & mask;
            if (cell >= count) throw new IOException("Terrain palette index out of bounds");
            cells[i] = cell;
            value >>>= width;
            bits -= width;
        }
    }

    static final class Writer {
        private final DataOutput out;
        private final TerrainStateCodec codec;
        private final Reference2IntOpenHashMap<IBlockState> states = new Reference2IntOpenHashMap<>();

        Writer(DataOutput out, TerrainStateCodec codec) {
            this.out = out;
            this.codec = codec;
            states.defaultReturnValue(-1);
        }

        void state(IBlockState state) throws IOException {
            int id = states.getInt(state);
            if (id >= 0) {
                writeUnsigned(out, id);
                return;
            }
            id = states.size();
            states.put(state, id);
            writeUnsigned(out, id);
            codec.write(out, state);
        }

        void sections(ModernGenerationBridge.Terrain terrain, int[] cells) throws IOException {
            ExtendedBlockStorage[] sections = terrain.sections();
            if (sections.length > 31) throw new IOException("Invalid native terrain section layout");
            int present = 0;
            for (int i = 0; i < sections.length; i++) if (sections[i] != null) present |= 1 << i;
            writeUnsigned(out, present);
            ObjectArrayList<IBlockState> entries = new ObjectArrayList<>();
            Reference2IntOpenHashMap<IBlockState> local = new Reference2IntOpenHashMap<>();
            local.defaultReturnValue(-1);
            for (int i = 0; i < sections.length; i++) {
                terrain.input.kernel.check();
                ExtendedBlockStorage section = sections[i];
                if (section == null) continue;
                if (section.getYLocation() != terrain.minY() + (i << 4)
                    || terrain.hasSkyLight() == (section.getSkyLight() == null)) {
                    throw new IOException("Changed section layout at " + i);
                }
                local.clear();
                entries.clear();
                for (int pos = 0; pos < 4096; pos++) {
                    IBlockState value = section.get(pos & 15, pos >> 8, pos >> 4 & 15);
                    int id = local.getInt(value);
                    if (id == -1) {
                        id = entries.size();
                        local.put(value, id);
                        entries.add(value);
                    }
                    cells[pos] = id;
                }
                final int count = entries.size();
                final Object[] states = entries.elements();
                writeUnsigned(out, count);
                for (int index = 0; index < count; index++) state((IBlockState) states[index]);
                writeCells(out, cells, 4096, count);
                writeLight(section.getBlockLight());
                if (terrain.hasSkyLight()) writeLight(section.getSkyLight());
            }
        }

        private void writeLight(NibbleArray light) throws IOException {
            byte[] data = light.getData();
            if (data.length != 2048) throw new IOException("Invalid light array length");
            byte first = data[0];
            for (int i = 1; i < data.length; i++) {
                if (data[i] != first) {
                    out.writeByte(1);
                    out.write(data);
                    return;
                }
            }
            if (first == 0) out.writeByte(0);
            else {
                out.writeByte(2);
                out.writeByte(first);
            }
        }
    }

    static final class Reader {
        private final DataInput in;
        private final NBTSizeTracker size;
        private final TerrainStateCodec codec;
        private final boolean legacy;
        private final ObjectArrayList<IBlockState> states = new ObjectArrayList<>();

        Reader(DataInput in, NBTSizeTracker size, TerrainStateCodec codec, boolean legacy) {
            this.in = in;
            this.size = size;
            this.codec = codec;
            this.legacy = legacy;
        }

        IBlockState state() throws IOException {
            int id = legacy ? in.readInt() : readUnsigned(in);
            int count = states.size();
            if (id < 0 || id > count) throw new IOException("Unknown terrain state");
            if (id < count) return states.get(id);
            IBlockState value;
            if (legacy) {
                NBTTagCompound tag = CompressedStreamTools.read(in, size);
                value = NBTUtil.readBlockState(tag);
                if (!tag.equals(NBTUtil.writeBlockState(new NBTTagCompound(), value))) {
                    throw new IOException("Missing or changed block state " + tag.getString("Name"));
                }
            } else {
                value = codec.read(in);
            }
            states.add(value);
            return value;
        }

        ExtendedBlockStorage[] sections(ModernGenerationBridge.Kernel kernel, int minY, int maxY) throws IOException {
            ExtendedBlockStorage[] result = new ExtendedBlockStorage[(maxY - minY + 15) >> 4];
            int present = legacy ? 0 : readUnsigned(in);
            if (!legacy && (present >>> result.length) != 0) throw new IOException("Invalid terrain section mask");
            int[] cells = null;
            IBlockState[] palette = null;
            for (int i = 0; i < result.length; i++) {
                kernel.check();
                if (!legacy && (present & 1 << i) == 0) continue;
                int count = legacy ? in.readUnsignedShort() : readUnsigned(in);
                if (count == 0 && legacy) continue;
                if (count < 1 || count > 4096) throw new IOException("Invalid section palette size");
                if (palette == null || palette.length < count) palette = new IBlockState[count];
                for (int index = 0; index < count; index++) palette[index] = state();
                ExtendedBlockStorage section = new ExtendedBlockStorage(minY + (i << 4), kernel.sky);
                if (count > 1) {
                    if (cells == null) cells = new int[4096];
                    readCells(in, cells, count);
                }
                for (int pos = 0; pos < 4096; pos++) {
                    IBlockState value = palette[count == 1 ? 0 : cells[pos]];
                    if (value != Blocks.AIR.getDefaultState()) section.set(pos & 15, pos >> 8, pos >> 4 & 15, value);
                }
                readLight(section.getBlockLight());
                if (kernel.sky) readLight(section.getSkyLight());
                result[i] = section;
            }
            return result;
        }

        private void readLight(NibbleArray light) throws IOException {
            int flag = in.readUnsignedByte();
            if (flag == 1) in.readFully(light.getData());
            else if (!legacy && flag == 2) {
                byte value = in.readByte();
                if (value == 0) throw new IOException("Noncanonical light array marker");
                Arrays.fill(light.getData(), value);
            }
            else if (flag != 0) throw new IOException("Invalid light array marker");
        }
    }
}
