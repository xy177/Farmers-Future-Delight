package xy177.farmersfuturedelight.common.world.biome;

import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagByte;
import net.minecraft.nbt.NBTTagByteArray;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Objects;

public final class FFDVerticalBiomeData {
    public static final int CELL_SIZE = 4;
    public static final int CELLS_X = 16 / CELL_SIZE;
    public static final int CELLS_Z = 16 / CELL_SIZE;
    public static final int CELLS_Y = FFDModernWorldgenData.HEIGHT / CELL_SIZE;
    public static final int ENTRY_COUNT = CELLS_X * CELLS_Y * CELLS_Z;
    private static final int MIN_QUART_Y = Math.floorDiv(FFDModernWorldgenData.MIN_Y, CELL_SIZE);
    private static final byte[] UNIFORM_CELLS = new byte[ENTRY_COUNT];

    private FFDVerticalBiome[] palette;
    private String[] names;
    private byte[] biomes;
    private int[] wideBiomes;
    private int[] paletteCounts;
    private volatile boolean shared;
    private final int caveGeneration;
    private final boolean naturalBiomes;
    private Int2ObjectLinkedOpenHashMap<ResourceLocation> overrides;
    private Long zoomSeed;
    private boolean trialCaveVinesPending;

    public FFDVerticalBiomeData(byte[] legacyBiomes) {
        this(expand(legacyBiomes));
    }

    public FFDVerticalBiomeData(int[] entries) {
        this(entries, 0);
    }

    FFDVerticalBiomeData(int[] entries, int caveGeneration) {
        this.caveGeneration = caveGeneration;
        naturalBiomes = true;
        checkLength(entries.length);
        int first = entries[0];
        int end = 1;
        while (end < entries.length && entries[end] == first) end++;
        if (end == entries.length) {
            palette = new FFDVerticalBiome[]{FFDVerticalBiome.byId(first)};
            names = new String[]{palette[0].savedName};
            biomes = UNIFORM_CELLS;
            shared = true;
            return;
        }
        Object2IntLinkedOpenHashMap<FFDVerticalBiome> indices = new Object2IntLinkedOpenHashMap<>();
        indices.defaultReturnValue(-1);
        biomes = new byte[entries.length];
        int paletteIndex = -1;
        for (int index = 0; index < entries.length; index++) {
            if (index == 0 || entries[index] != entries[index - 1]) {
                FFDVerticalBiome biome = FFDVerticalBiome.byId(entries[index]);
                paletteIndex = indices.getInt(biome);
                if (paletteIndex == -1) {
                    paletteIndex = indices.size();
                    indices.put(biome, paletteIndex);
                    if (paletteIndex == 256) {
                        wideBiomes = expand(biomes);
                        biomes = null;
                    }
                }
            }
            if (wideBiomes == null) biomes[index] = (byte) paletteIndex;
            else wideBiomes[index] = paletteIndex;
        }
        palette = indices.keySet().toArray(new FFDVerticalBiome[0]);
        names = new String[palette.length];
        for (int index = 0; index < names.length; index++) {
            names[index] = palette[index].savedName;
        }
    }

    private FFDVerticalBiomeData(FFDVerticalBiome[] palette, String[] names, byte[] narrow, int[] wide,
                                 int caveGeneration) {
        this.caveGeneration = caveGeneration;
        naturalBiomes = true;
        this.palette = palette;
        this.names = names;
        biomes = narrow;
        wideBiomes = wide;
        shared = narrow == UNIFORM_CELLS;
    }

    private FFDVerticalBiomeData(FFDVerticalBiomeData source) {
        if (!source.shared) source.shared = true;
        shared = true;
        palette = source.palette;
        names = source.names;
        biomes = source.biomes;
        wideBiomes = source.wideBiomes;
        paletteCounts = source.paletteCounts;
        caveGeneration = source.caveGeneration;
        naturalBiomes = source.naturalBiomes;
        overrides = source.overrides == null ? null : source.overrides.clone();
        zoomSeed = source.zoomSeed;
        trialCaveVinesPending = source.trialCaveVinesPending;
    }

    FFDVerticalBiomeData() {
        caveGeneration = 0;
        naturalBiomes = false;
        palette = new FFDVerticalBiome[] {FFDVerticalBiome.NONE};
        names = new String[] {""};
        biomes = UNIFORM_CELLS;
        shared = true;
    }

    public FFDVerticalBiomeData copy() {
        return new FFDVerticalBiomeData(this);
    }

    public static FFDVerticalBiomeData readNaturalBiomes(NBTTagCompound data) {
        return readNatural(data, Validation.WORLD, true);
    }

    /**
     * Check the saved representation directly without copying the cells or constructing a page.
     */
    public static void validateNBT(NBTTagCompound data, boolean requireRegistered) {
        readNBT(data, requireRegistered ? Validation.REGISTERED : Validation.WORLD, false);
    }

    public FFDVerticalBiome get(BlockPos pos) {
        return get(pos.getX(), pos.getY(), pos.getZ());
    }

    public FFDVerticalBiome get(int blockX, int blockY, int blockZ) {
        if (blockY < FFDModernWorldgenData.MIN_Y
                || blockY >= FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT) {
            return FFDVerticalBiome.NONE;
        }
        return palette[cell(cellIndex(blockX, blockY, blockZ))];
    }

    public FFDVerticalBiome getClampedNoiseBiome(int quartX, int quartY, int quartZ) {
        int cellY = Math.max(MIN_QUART_Y, Math.min(quartY, MIN_QUART_Y + CELLS_Y - 1)) - MIN_QUART_Y;
        return palette[cell(index(Math.floorMod(quartX, CELLS_X), cellY, Math.floorMod(quartZ, CELLS_Z)))];
    }

    static int cellIndex(int blockX, int blockY, int blockZ) {
        return index((blockX & 15) / CELL_SIZE,
                (blockY - FFDModernWorldgenData.MIN_Y) / CELL_SIZE, (blockZ & 15) / CELL_SIZE);
    }

    static int overrideIndex(BlockPos pos) {
        return overrideIndex(pos.getX(), pos.getY(), pos.getZ());
    }

    private static int overrideIndex(int x, int y, int z) {
        return (y >> 2) * CELLS_X * CELLS_Z + ((z & 15) >> 2) * CELLS_X + ((x & 15) >> 2);
    }

    @Nullable
    public ResourceLocation getOverride(BlockPos pos) {
        return getOverride(pos.getX(), pos.getY(), pos.getZ());
    }

    @Nullable
    public ResourceLocation getOverride(int x, int y, int z) {
        return overrides == null ? null : overrides.get(overrideIndex(x, y, z));
    }

    public static FFDVerticalBiomeData fromRegisteredNBT(NBTTagCompound data) {
        return readNBT(data, Validation.REGISTERED, true);
    }

    public static FFDVerticalBiomeData fromCanonicalNBT(NBTTagCompound data) {
        return readNBT(data, Validation.CANONICAL, true);
    }

    public static FFDVerticalBiomeData fromCheckpointNBT(NBTTagCompound data) {
        return readNBT(data, Validation.CHECKPOINT, true);
    }

    private static FFDVerticalBiomeData readNatural(NBTTagCompound data, Validation validation, boolean materialize) {
        if (data == null) throw new IllegalArgumentException("Missing vertical biome palette");
        NBTBase encoded = data.getTag("Palette");
        NBTTagList list = encoded instanceof NBTTagList ? (NBTTagList) encoded : null;
        byte[] codes = encoded instanceof NBTTagByteArray ? ((NBTTagByteArray) encoded).getByteArray() : null;
        int size;
        if (encoded instanceof NBTTagByte) size = 1;
        else if (codes != null) size = codes.length;
        else if (list != null && (list.getTagType() == 8 || list.getTagType() == 10)) size = list.tagCount();
        else throw new IllegalArgumentException("Missing or invalid vertical biome palette");
        boolean mixed = list != null && list.getTagType() == 10;
        if (size < 1 || size > ENTRY_COUNT || validation.canonical && codes != null && size == 1) {
            throw new IllegalArgumentException("Invalid vertical biome palette size");
        }

        FFDVerticalBiome[] palette = materialize ? new FFDVerticalBiome[size] : null;
        String[] names = materialize ? new String[size] : null;
        long seenBuiltins = 0;
        String firstCustom = null;
        ObjectOpenHashSet<String> seenCustom = null;
        for (int index = 0; index < size; index++) {
            FFDVerticalBiome biome;
            String name;
            NBTTagCompound entry = mixed ? list.getCompoundTagAt(index) : null;
            if (encoded instanceof NBTTagByte) {
                biome = FFDVerticalBiomeIds.byCode(((NBTTagByte) encoded).getByte());
                name = biome.savedName;
            } else if (codes != null) {
                biome = FFDVerticalBiomeIds.byCode(codes[index]);
                name = biome.savedName;
            } else if (entry != null && entry.getKeySet().size() == 1 && entry.hasKey("Id", 1)) {
                biome = FFDVerticalBiomeIds.byCode(entry.getByte("Id"));
                name = biome.savedName;
            } else {
                if (entry == null) name = list.getStringTagAt(index);
                else if (entry.getKeySet().size() == 1 && entry.hasKey("Name", 8)) name = entry.getString("Name");
                else throw new IllegalArgumentException("Invalid mixed vertical biome palette entry");
                if (name.length() > 256) throw new IllegalArgumentException("Invalid vertical biome palette entry");
                biome = name.isEmpty() ? FFDVerticalBiome.NONE
                    : FFDVerticalBiome.byRegistryName(resourceName(name, false));
                if (validation.registered && biome == FFDVerticalBiome.NONE && !name.isEmpty()) {
                    throw new IllegalArgumentException("Unknown vertical biome " + name);
                }
                if (biome.savedName.equals(name)) name = biome.savedName;
                if (validation.canonical && mixed && paletteCode(biome, name) != FFDVerticalBiomeIds.CUSTOM) {
                    throw new IllegalArgumentException("Built-in vertical biome must use its numeric code");
                }
            }

            byte code = paletteCode(biome, name);
            if (code != FFDVerticalBiomeIds.CUSTOM) {
                long bit = 1L << code;
                if ((seenBuiltins & bit) != 0)
                    throw new IllegalArgumentException("Duplicate vertical biome palette entry");
                seenBuiltins |= bit;
            } else if (firstCustom == null) {
                firstCustom = name;
            } else {
                if (seenCustom == null) {
                    seenCustom = new ObjectOpenHashSet<>();
                    seenCustom.add(firstCustom);
                }
                if (!seenCustom.add(name)) throw new IllegalArgumentException("Duplicate vertical biome palette entry");
            }
            if (materialize) {
                palette[index] = biome;
                names[index] = name;
            }
        }
        if (validation.canonical && mixed && (seenBuiltins == 0 || firstCustom == null)) {
            throw new IllegalArgumentException("Invalid mixed vertical biome palette");
        }

        byte[] narrow = null;
        int[] wide = null;
        int[] counts = materialize && size > 1 ? new int[size] : null;
        if (data.hasKey("Cells", 1)) {
            if (size != 1 || data.getByte("Cells") != 0) {
                throw new IllegalArgumentException("Invalid constant vertical biome cells");
            }
            if (materialize) narrow = UNIFORM_CELLS;
        } else if (data.hasKey("Cells", 7)) {
            if (validation.canonical && size > 256)
                throw new IllegalArgumentException("Invalid vertical biome cell width");
            byte[] cells = data.getByteArray("Cells");
            if (cells.length == ENTRY_COUNT) {
                for (byte value : cells) {
                    int cell = value & 255;
                    if (cell >= size) throw new IllegalArgumentException("Vertical biome palette index out of range");
                    if (counts != null) counts[cell]++;
                }
                if (materialize) {
                    if (size == 1) narrow = UNIFORM_CELLS;
                    else if (size <= 256) narrow = cells.clone();
                    else wide = expand(cells);
                }
            } else {
                int bits = packedCellBits(size);
                if (bits == 0 || bits == 8 || cells.length != ENTRY_COUNT * bits / Byte.SIZE) {
                    throw new IllegalArgumentException("Invalid vertical biome packed cell length");
                }
                int mask = (1 << bits) - 1;
                if (materialize) narrow = new byte[ENTRY_COUNT];
                int index = 0;
                // Packed cells are ordered from the low bits of each byte.
                for (byte value : cells) {
                    for (int shift = 0; shift < Byte.SIZE; shift += bits) {
                        int cell = value >>> shift & mask;
                        if (cell >= size)
                            throw new IllegalArgumentException("Vertical biome palette index out of range");
                        if (counts != null) counts[cell]++;
                        if (materialize) narrow[index++] = (byte) cell;
                    }
                }
            }
        } else if (data.hasKey("Cells", 11)) {
            if (validation.canonical && size <= 256)
                throw new IllegalArgumentException("Invalid vertical biome cell width");
            int[] cells = data.getIntArray("Cells");
            checkLength(cells.length);
            for (int cell : cells) {
                if (cell < 0 || cell >= size)
                    throw new IllegalArgumentException("Vertical biome palette index out of range");
                if (counts != null) counts[cell]++;
            }
            if (materialize) {
                if (size == 1) narrow = UNIFORM_CELLS;
                else if (size <= 256) narrow = compact(cells);
                else wide = cells.clone();
            }
        } else {
            throw new IllegalArgumentException("Missing vertical biome cells");
        }
        if (!materialize) return null;
        FFDVerticalBiomeData result = new FFDVerticalBiomeData(palette, names, narrow, wide, data.getInteger("CaveGeneration"));
        if (counts != null) {
            for (int count : counts) {
                if (count == 0) {
                    result.paletteCounts = counts;
                    break;
                }
            }
        }
        if (data.hasKey("ZoomSeed", 4)) result.zoomSeed = data.getLong("ZoomSeed");
        result.trialCaveVinesPending = data.getBoolean("TrialCaveVinesPending");
        return result;
    }

    private static byte paletteCode(FFDVerticalBiome biome, String name) {
        return biome == FFDVerticalBiome.NONE && !name.isEmpty()
            ? FFDVerticalBiomeIds.CUSTOM : FFDVerticalBiomeIds.code(biome);
    }

    private static ResourceLocation resourceName(String name, boolean canonical) {
        final ResourceLocation id;
        try {
            id = new ResourceLocation(name);
        } catch (RuntimeException failure) {
            throw new IllegalArgumentException("Invalid vertical biome name " + name, failure);
        }
        if (canonical && !id.toString().equals(name)) {
            throw new IllegalArgumentException("Noncanonical vertical biome name " + name);
        }
        return id;
    }

    public static FFDVerticalBiomeData fromNBT(NBTTagCompound data) {
        return readNBT(data, Validation.WORLD, true);
    }

    private static FFDVerticalBiomeData readNBT(NBTTagCompound data, Validation validation, boolean materialize) {
        if (data == null) throw new IllegalArgumentException("Missing vertical biome data");
        boolean natural = data.hasKey("Palette");
        if (!natural && (validation.checkpoint || !data.hasKey("Overrides"))) {
            throw new IllegalArgumentException("Missing vertical biome palette");
        }
        if (validation.canonical) {
            for (String key : data.getKeySet()) {
                final boolean valid;
                switch (key) {
                    case "Palette":
                    case "Cells":
                        valid = natural;
                        break;
                    case "CaveGeneration":
                        valid = natural && data.hasKey(key, 3) && data.getInteger(key) > 0;
                        break;
                    case "ZoomSeed":
                        valid = natural && data.hasKey(key, 4);
                        break;
                    case "TrialCaveVinesPending":
                        valid = natural && data.hasKey(key, 1) && data.getByte(key) == 1;
                        break;
                    case "Overrides":
                        valid = data.hasKey(key, 9) || data.hasKey(key, 10);
                        break;
                    default:
                        valid = false;
                }
                if (!valid) throw new IllegalArgumentException("Invalid vertical biome field " + key);
            }
        }
        FFDVerticalBiomeData result = natural ? readNatural(data, validation, materialize)
            : materialize ? new FFDVerticalBiomeData() : null;
        if (data.hasKey("Overrides")) readOverrides(data.getTag("Overrides"), result, validation);
        return result;
    }

    private static void readOverrides(NBTBase tag, FFDVerticalBiomeData result, Validation validation) {
        if (tag instanceof NBTTagList) {
            NBTTagList list = (NBTTagList) tag;
            if (list.tagCount() == 0 || list.getTagType() != 10) {
                throw new IllegalArgumentException("Invalid vertical biome overrides");
            }
            OverrideReader reader = new OverrideReader(result, true, validation.checkpoint);
            for (int i = 0, count = list.tagCount(); i < count; i++) {
                NBTTagCompound group = list.getCompoundTagAt(i);
                if (group.getKeySet().size() != 2 || !group.hasKey("Cells", 11)) {
                    throw new IllegalArgumentException("Invalid vertical biome override group");
                }
                ResourceLocation biome;
                if (group.hasKey("Biome", 1)) {
                    FFDVerticalBiome fixed = FFDVerticalBiomeIds.byCode(group.getByte("Biome"));
                    biome = fixed.registryName();
                    if (biome == null) throw new IllegalArgumentException("NONE cannot be a vertical biome override");
                } else if (group.hasKey("Biome", 8)) {
                    biome = resourceName(group.getString("Biome"), true);
                    FFDVerticalBiome vertical = FFDVerticalBiome.byRegistryName(biome);
                    if (validation.canonical && vertical != FFDVerticalBiome.NONE
                        && FFDVerticalBiomeIds.code(vertical) != FFDVerticalBiomeIds.CUSTOM) {
                        throw new IllegalArgumentException("Built-in vertical biome override must use its numeric code");
                    }
                } else {
                    throw new IllegalArgumentException("Invalid vertical biome override identity");
                }
                reader.add(biome, group.getIntArray("Cells"));
            }
            return;
        }
        if (!(tag instanceof NBTTagCompound)) throw new IllegalArgumentException("Invalid vertical biome overrides");
        NBTTagCompound legacy = (NBTTagCompound) tag;
        if (validation.canonical && legacy.getKeySet().isEmpty()) {
            throw new IllegalArgumentException("Empty vertical biome overrides");
        }
        OverrideReader reader = new OverrideReader(result, validation.canonical, validation.checkpoint);
        for (String name : legacy.getKeySet()) {
            if (validation.canonical && !legacy.hasKey(name, 11)) {
                throw new IllegalArgumentException("Invalid vertical biome override group");
            }
            reader.add(resourceName(name, validation.canonical), legacy.getIntArray(name));
        }
    }

    public boolean hasOverrides() {
        return overrides != null && !overrides.isEmpty();
    }

    private static int packedCellBits(int size) {
        if (size == 1) return 0;
        if (size <= 2) return 1;
        if (size <= 4) return 2;
        if (size <= 16) return 4;
        return 8;
    }

    private static NBTTagCompound writeOverride(ResourceLocation biome, int[] cells) {
        NBTTagCompound group = new NBTTagCompound();
        FFDVerticalBiome vertical = FFDVerticalBiome.byRegistryName(biome);
        byte code = FFDVerticalBiomeIds.code(vertical);
        if (vertical == FFDVerticalBiome.NONE || code == FFDVerticalBiomeIds.CUSTOM) {
            group.setString("Biome", biome.toString());
        } else {
            group.setByte("Biome", code);
        }
        group.setIntArray("Cells", cells);
        return group;
    }

    boolean sameNoiseCells(FFDVerticalBiomeData other) {
        return this == other || other != null && Arrays.equals(palette, other.palette)
            && Arrays.equals(biomes, other.biomes) && Arrays.equals(wideBiomes, other.wideBiomes);
    }

    public byte[] toByteArray() {
        byte[] result = new byte[ENTRY_COUNT];
        for (int index = 0; index < result.length; index++) {
            int id = palette[cell(index)].id();
            if (id > 255) {
                throw new IllegalStateException("Use paletted NBT for extended vertical biome IDs");
            }
            result[index] = (byte) id;
        }
        return result;
    }

    /**
     * True only when both pages already share the persisted natural backing and matching metadata.
     */
    public boolean sameFrozenData(FFDVerticalBiomeData other) {
        return other != null && naturalBiomes && other.naturalBiomes
            && palette == other.palette && names == other.names
            && biomes == other.biomes && wideBiomes == other.wideBiomes
            && !hasOverrides() && !other.hasOverrides()
            && caveGeneration == other.caveGeneration
            && trialCaveVinesPending == other.trialCaveVinesPending
            && (Objects.equals(zoomSeed, other.zoomSeed));
    }

    // A generated page, its frozen input and a live column can share the same
    // palette until a cave feature actually changes a cell. Overrides stay local.
    private void writableCells() {
        if (shared) {
            palette = palette.clone();
            names = names.clone();
            if (biomes != null) biomes = biomes.clone();
            else wideBiomes = wideBiomes.clone();
            if (paletteCounts != null) paletteCounts = paletteCounts.clone();
            shared = false;
        }
        if (paletteCounts == null) {
            paletteCounts = new int[palette.length];
            for (int cell = 0; cell < ENTRY_COUNT; cell++) paletteCounts[cell(cell)]++;
        }
    }

    boolean set(int index, FFDVerticalBiome biome) {
        int previous = cell(index);
        if (palette[previous] == biome) return false;
        writableCells();
        paletteCounts[previous]--;
        int replacement = paletteIndex(biome);
        paletteCounts[replacement]++;
        if (biomes != null) {
            biomes[index] = (byte) replacement;
        } else {
            wideBiomes[index] = replacement;
        }
        return true;
    }

    public int paletteIndex(FFDVerticalBiome biome) {
        int vacant = -1;
        for (int index = 0; index < palette.length; index++) {
            if (palette[index] == biome && (biome != FFDVerticalBiome.NONE || names[index].isEmpty())) return index;
            if (vacant < 0 && paletteCounts != null && paletteCounts[index] == 0) vacant = index;
        }
        writableCells();
        if (vacant < 0) {
            vacant = palette.length;
            palette = Arrays.copyOf(palette, vacant + 1);
            names = Arrays.copyOf(names, vacant + 1);
            paletteCounts = Arrays.copyOf(paletteCounts, vacant + 1);
            if (vacant == 256) {
                wideBiomes = expand(biomes);
                biomes = null;
            }
        }
        palette[vacant] = biome;
        names[vacant] = biome.savedName;
        return vacant;
    }

    boolean setOverride(int index, ResourceLocation biome) {
        if (overrides == null) overrides = new Int2ObjectLinkedOpenHashMap<>();
        return !biome.equals(overrides.put(index, biome));
    }

    public boolean contains(FFDVerticalBiome biome) {
        for (int index = 0; index < palette.length; index++) {
            if (palette[index] == biome && (paletteCounts == null || paletteCounts[index] > 0)) return true;
        }
        return false;
    }

    public boolean supports(FFDVerticalBiome biome) {
        return caveGeneration >= biome.caveGeneration();
    }

    public boolean isUniformNone() {
        return palette.length == 1 && palette[0] == FFDVerticalBiome.NONE;
    }

    public boolean hasMountains() {
        for (int i = 0; i < palette.length; i++) {
            if (palette[i].isMountain() && (paletteCounts == null || paletteCounts[i] > 0)) return true;
        }
        return false;
    }

    public boolean hasNaturalBiomes() {
        return naturalBiomes;
    }

    public NBTTagCompound toNBT() {
        NBTTagCompound result = new NBTTagCompound();
        if (hasOverrides()) result.setTag("Overrides", writeOverrides());
        if (!naturalBiomes) return result;
        if (zoomSeed != null) result.setLong("ZoomSeed", zoomSeed);
        if (caveGeneration > 0) result.setInteger("CaveGeneration", caveGeneration);
        if (trialCaveVinesPending) result.setBoolean("TrialCaveVinesPending", true);
        result.setTag("Palette", writePalette());
        writeCells(result);
        return result;
    }

    private void writeCells(NBTTagCompound result) {
        int bits = packedCellBits(palette.length);
        if (bits == 0) {
            result.setByte("Cells", (byte) 0);
        } else if (wideBiomes != null) {
            result.setIntArray("Cells", wideBiomes.clone());
        } else if (bits == 8) {
            result.setByteArray("Cells", biomes.clone());
        } else {
            int mask = (1 << bits) - 1;
            byte[] packed = new byte[ENTRY_COUNT * bits / Byte.SIZE];
            int cell = 0;
            for (int i = 0; i < packed.length; i++) {
                int value = 0;
                for (int shift = 0; shift < Byte.SIZE; shift += bits) {
                    value |= (biomes[cell++] & mask) << shift;
                }
                packed[i] = (byte) value;
            }
            result.setByteArray("Cells", packed);
        }
    }

    private NBTBase writePalette() {
        if (palette.length == 1) {
            byte code = paletteCode(palette[0], names[0]);
            if (code != FFDVerticalBiomeIds.CUSTOM) return new NBTTagByte(code);
            NBTTagList entries = new NBTTagList();
            entries.appendTag(new NBTTagString(names[0]));
            return entries;
        }
        int fixed = 0;
        for (int i = 0; i < palette.length; i++) {
            if (paletteCode(palette[i], names[i]) != FFDVerticalBiomeIds.CUSTOM) fixed++;
        }
        if (fixed == palette.length) {
            byte[] codes = new byte[palette.length];
            for (int i = 0; i < palette.length; i++) codes[i] = paletteCode(palette[i], names[i]);
            return new NBTTagByteArray(codes);
        }
        NBTTagList entries = new NBTTagList();
        if (fixed == 0) {
            for (String name : names) entries.appendTag(new NBTTagString(name));
        } else {
            for (int i = 0; i < palette.length; i++) {
                byte code = paletteCode(palette[i], names[i]);
                NBTTagCompound entry = new NBTTagCompound();
                if (code == FFDVerticalBiomeIds.CUSTOM) entry.setString("Name", names[i]);
                else entry.setByte("Id", code);
                entries.appendTag(entry);
            }
        }
        return entries;
    }

    private NBTTagList writeOverrides() {
        NBTTagList result = new NBTTagList();
        ObjectIterator<ResourceLocation> values = overrides.values().iterator();
        ResourceLocation first = values.next();
        boolean single = true;
        while (values.hasNext()) {
            if (!first.equals(values.next())) {
                single = false;
                break;
            }
        }
        if (single) {
            result.appendTag(writeOverride(first, overrides.keySet().toIntArray()));
            return result;
        }
        Object2ObjectOpenHashMap<ResourceLocation, IntArrayList> groups = new Object2ObjectOpenHashMap<>();
        for (ObjectIterator<Int2ObjectMap.Entry<ResourceLocation>> it =
             overrides.int2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
            Int2ObjectMap.Entry<ResourceLocation> entry = it.next();
            groups.computeIfAbsent(entry.getValue(), key -> new IntArrayList()).add(entry.getIntKey());
        }
        ResourceLocation[] keys = groups.keySet().toArray(new ResourceLocation[0]);
        Arrays.sort(keys, Comparator.comparing(ResourceLocation::getResourceDomain).thenComparing(ResourceLocation::getResourcePath));
        for (ResourceLocation key : keys) result.appendTag(writeOverride(key, groups.get(key).toIntArray()));
        return result;
    }

    private enum Validation {
        WORLD(false, false, false),
        REGISTERED(true, false, false),
        CANONICAL(false, true, false),
        CHECKPOINT(true, true, true);

        final boolean registered;
        final boolean canonical;
        final boolean checkpoint;

        Validation(boolean registered, boolean canonical, boolean checkpoint) {
            this.registered = registered;
            this.canonical = canonical;
            this.checkpoint = checkpoint;
        }
    }

    private static final class OverrideReader {
        final FFDVerticalBiomeData result;
        final boolean strict;
        final boolean checkpoint;
        ResourceLocation firstBiome;
        ObjectOpenHashSet<ResourceLocation> biomes;
        boolean hasIndex;
        int firstIndex;
        IntOpenHashSet indices;

        OverrideReader(FFDVerticalBiomeData result, boolean strict, boolean checkpoint) {
            this.result = result;
            this.strict = strict;
            this.checkpoint = checkpoint;
        }

        void add(ResourceLocation biome, int[] cells) {
            if (strict) {
                if (cells.length == 0) throw new IllegalArgumentException("Empty vertical biome override group");
                if (firstBiome == null) firstBiome = biome;
                else {
                    if (biomes == null) {
                        biomes = new ObjectOpenHashSet<>();
                        biomes.add(firstBiome);
                    }
                    if (!biomes.add(biome))
                        throw new IllegalArgumentException("Duplicate vertical biome override group");
                }
            }
            if (checkpoint && FFDVerticalBiome.byRegistryName(biome) == FFDVerticalBiome.NONE
                && !ForgeRegistries.BIOMES.containsKey(biome)) {
                throw new IllegalArgumentException("Unknown vertical biome override " + biome);
            }
            int lower = MIN_QUART_Y * CELLS_X * CELLS_Z;
            for (int cell : cells) {
                if (checkpoint && (cell < lower || cell >= lower + ENTRY_COUNT)) {
                    throw new IllegalArgumentException("Out-of-range vertical biome override");
                }
                if (strict) {
                    if (!hasIndex) {
                        hasIndex = true;
                        firstIndex = cell;
                    } else {
                        if (indices == null) {
                            indices = new IntOpenHashSet();
                            indices.add(firstIndex);
                        }
                        if (!indices.add(cell))
                            throw new IllegalArgumentException("Duplicate vertical biome override cell");
                    }
                }
                if (result != null) result.setOverride(cell, biome);
            }
        }
    }

    public boolean trialCaveVinesPending() {
        return trialCaveVinesPending;
    }

    public void setTrialCaveVinesPending(boolean pending) {
        trialCaveVinesPending = pending;
    }

    public void setZoomSeed(long seed) { zoomSeed = seed; }

    @Nullable
    public Long getZoomSeed() { return zoomSeed; }

    public int cell(int index) {
        return biomes == null ? wideBiomes[index] : biomes[index] & 255;
    }

    public static int[] expand(byte[] values) {
        checkLength(values.length);
        int[] result = new int[values.length];
        for (int index = 0; index < values.length; index++) {
            result[index] = values[index] & 255;
        }
        return result;
    }

    public static byte[] compact(int[] values) {
        byte[] result = new byte[values.length];
        for (int index = 0; index < values.length; index++) {
            result[index] = (byte) values[index];
        }
        return result;
    }

    public static void checkLength(int length) {
        if (length != ENTRY_COUNT) {
            throw new IllegalArgumentException("Expected " + ENTRY_COUNT
                    + " vertical biome entries, got " + length);
        }
    }

    static int index(int cellX, int cellY, int cellZ) {
        return (cellY * CELLS_Z + cellZ) * CELLS_X + cellX;
    }
}
