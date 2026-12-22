package xy177.farmersfuturedelight.common.world.biome;

import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;

import javax.annotation.Nullable;
import java.util.Arrays;

public final class FFDVerticalBiomeData {
    public static final int CELL_SIZE = 4;
    public static final int CELLS_X = 16 / CELL_SIZE;
    public static final int CELLS_Z = 16 / CELL_SIZE;
    public static final int CELLS_Y = FFDModernWorldgenData.HEIGHT / CELL_SIZE;
    public static final int ENTRY_COUNT = CELLS_X * CELLS_Y * CELLS_Z;
    private static final int MIN_QUART_Y = Math.floorDiv(FFDModernWorldgenData.MIN_Y, CELL_SIZE);

    private FFDVerticalBiome[] palette;
    private String[] names;
    private byte[] biomes;
    private int[] wideBiomes;
    private int[] paletteCounts;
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
        Object2IntLinkedOpenHashMap<FFDVerticalBiome> indices = new Object2IntLinkedOpenHashMap<>();
        indices.defaultReturnValue(-1);
        int[] cells = new int[entries.length];
        for (int index = 0; index < entries.length; index++) {
            FFDVerticalBiome biome = FFDVerticalBiome.byId(entries[index]);
            int paletteIndex = indices.getInt(biome);
            if (paletteIndex == -1) {
                paletteIndex = indices.size();
                indices.put(biome, paletteIndex);
            }
            cells[index] = paletteIndex;
        }
        palette = indices.keySet().toArray(new FFDVerticalBiome[0]);
        names = new String[palette.length];
        for (int index = 0; index < names.length; index++) {
            names[index] = palette[index] == FFDVerticalBiome.NONE ? ""
                    : palette[index].registryName().toString();
        }
        biomes = palette.length <= 256 ? compact(cells) : null;
        wideBiomes = biomes == null ? cells : null;
    }

    private FFDVerticalBiomeData(String[] names, int[] cells, int caveGeneration) {
        this.caveGeneration = caveGeneration;
        naturalBiomes = true;
        this.names = names;
        palette = new FFDVerticalBiome[names.length];
        for (int index = 0; index < names.length; index++) {
            palette[index] = names[index].isEmpty() ? FFDVerticalBiome.NONE
                    : FFDVerticalBiome.byRegistryName(new ResourceLocation(names[index]));
        }
        biomes = names.length <= 256 ? compact(cells) : null;
        wideBiomes = biomes == null ? cells : null;
    }

    private FFDVerticalBiomeData(FFDVerticalBiomeData source) {
        palette = source.palette.clone();
        names = source.names.clone();
        biomes = source.biomes == null ? null : source.biomes.clone();
        wideBiomes = source.wideBiomes == null ? null : source.wideBiomes.clone();
        paletteCounts = source.paletteCounts == null ? null : source.paletteCounts.clone();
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
        biomes = new byte[ENTRY_COUNT];
    }

    FFDVerticalBiomeData copy() {
        return new FFDVerticalBiomeData(this);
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
        return (pos.getY() >> 2) * CELLS_X * CELLS_Z
                + ((pos.getZ() & 15) >> 2) * CELLS_X + ((pos.getX() & 15) >> 2);
    }

    @Nullable
    public ResourceLocation getOverride(BlockPos pos) {
        return overrides == null ? null : overrides.get(overrideIndex(pos));
    }

    public static FFDVerticalBiomeData readNaturalBiomes(NBTTagCompound data) {
        if (data == null || !data.hasKey("Palette", 9)) {
            throw new IllegalArgumentException("Missing vertical biome palette");
        }
        NBTTagList entries = data.getTagList("Palette", 8);
        if (entries.tagCount() < 1 || entries.tagCount() > ENTRY_COUNT) {
            throw new IllegalArgumentException("Invalid vertical biome palette size");
        }
        String[] names = new String[entries.tagCount()];
        ObjectOpenHashSet<String> unique = new ObjectOpenHashSet<>(names.length);
        for (int index = 0; index < names.length; index++) {
            String name = entries.getStringTagAt(index);
            if (name.length() > 256 || !unique.add(name)) {
                throw new IllegalArgumentException("Invalid vertical biome palette entry");
            }
            names[index] = name;
        }
        int[] cells;
        if (data.hasKey("Cells", 7)) {
            cells = expand(data.getByteArray("Cells"));
        } else if (data.hasKey("Cells", 11)) {
            cells = data.getIntArray("Cells").clone();
            checkLength(cells.length);
        } else {
            throw new IllegalArgumentException("Missing vertical biome cells");
        }
        int[] counts = new int[names.length];
        for (int cell : cells) {
            if (cell < 0 || cell >= names.length) {
                throw new IllegalArgumentException("Vertical biome palette index out of range");
            }
            counts[cell]++;
        }
        FFDVerticalBiomeData result = new FFDVerticalBiomeData(names, cells, data.getInteger("CaveGeneration"));
        result.paletteCounts = counts;
        if (data.hasKey("ZoomSeed", 4)) result.zoomSeed = data.getLong("ZoomSeed");
        result.trialCaveVinesPending = data.getBoolean("TrialCaveVinesPending");
        return result;
    }

    public boolean hasOverrides() {
        return overrides != null && !overrides.isEmpty();
    }

    boolean set(int index, FFDVerticalBiome biome) {
        int previous = cell(index);
        if (palette[previous] == biome) return false;
        if (paletteCounts == null) {
            paletteCounts = new int[palette.length];
            for (int cell = 0; cell < ENTRY_COUNT; cell++) paletteCounts[cell(cell)]++;
        }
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
            if (palette[index] == biome) return index;
            if (vacant < 0 && paletteCounts[index] == 0) vacant = index;
        }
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
        names[vacant] = biome.registryName().toString();
        return vacant;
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

    public static FFDVerticalBiomeData fromNBT(NBTTagCompound data) {
        FFDVerticalBiomeData result = data != null && !data.hasKey("Palette") && data.hasKey("Overrides", 10)
            ? new FFDVerticalBiomeData() : readNaturalBiomes(data);
        NBTTagCompound saved = data.getCompoundTag("Overrides");
        for (String name : saved.getKeySet()) {
            ResourceLocation biome = new ResourceLocation(name);
            for (int index : saved.getIntArray(name)) result.setOverride(index, biome);
        }
        return result;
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

    boolean hasMountains() {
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
        if (hasOverrides()) {
            Object2ObjectOpenHashMap<ResourceLocation, IntArrayList> groups = new Object2ObjectOpenHashMap<>();
            for (ObjectIterator<Int2ObjectMap.Entry<ResourceLocation>> it =
                    overrides.int2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
                Int2ObjectMap.Entry<ResourceLocation> entry = it.next();
                groups.computeIfAbsent(entry.getValue(), key -> new IntArrayList()).add(entry.getIntKey());
            }
            NBTTagCompound saved = new NBTTagCompound();
            ObjectIterator<Object2ObjectMap.Entry<ResourceLocation, IntArrayList>> groupsIt =
                    groups.object2ObjectEntrySet().fastIterator();
            while (groupsIt.hasNext()) {
                Object2ObjectMap.Entry<ResourceLocation, IntArrayList> group = groupsIt.next();
                saved.setIntArray(group.getKey().toString(), group.getValue().toIntArray());
            }
            result.setTag("Overrides", saved);
        }
        if (!naturalBiomes) return result;
        if (zoomSeed != null) result.setLong("ZoomSeed", zoomSeed);
        if (caveGeneration > 0) result.setInteger("CaveGeneration", caveGeneration);
        if (trialCaveVinesPending) result.setBoolean("TrialCaveVinesPending", true);
        NBTTagList entries = new NBTTagList();
        for (String name : names) {
            entries.appendTag(new NBTTagString(name));
        }
        result.setTag("Palette", entries);
        if (biomes != null) {
            result.setByteArray("Cells", Arrays.copyOf(biomes, biomes.length));
        } else {
            result.setIntArray("Cells", Arrays.copyOf(wideBiomes, wideBiomes.length));
        }
        return result;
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
