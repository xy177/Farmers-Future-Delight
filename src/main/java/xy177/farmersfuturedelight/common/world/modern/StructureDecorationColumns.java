package xy177.farmersfuturedelight.common.world.modern;

import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;

public final class StructureDecorationColumns extends WorldSavedData {
    private final Map<Integer, NBTTagCompound> columns = new HashMap<>();

    public StructureDecorationColumns(String name) {
        super(name);
    }

    @Nullable
    static IBlockState[] read(WorldServer world, int x, int z) {
        MapStorage storage = world.getPerWorldStorage();
        StructureDecorationColumns region = (StructureDecorationColumns) storage.getOrLoadData(
                StructureDecorationColumns.class, regionName(x, z));
        if (region == null) return null;
        NBTTagCompound column = region.columns.get(columnKey(x, z));
        if (column == null) return null;
        NBTTagList paletteTag = column.getTagList("Palette", Constants.NBT.TAG_COMPOUND);
        IBlockState[] palette = new IBlockState[paletteTag.tagCount()];
        for (int index = 0; index < palette.length; index++) {
            palette[index] = NBTUtil.readBlockState(paletteTag.getCompoundTagAt(index));
        }
        int[] indices = column.getIntArray("Blocks");
        IBlockState[] states = new IBlockState[indices.length];
        for (int index = 0; index < states.length; index++) states[index] = palette[indices[index]];
        return states;
    }

    static void retain(WorldServer world, int x, int z, IBlockState[] states) {
        MapStorage storage = world.getPerWorldStorage();
        String name = regionName(x, z);
        StructureDecorationColumns region = (StructureDecorationColumns) storage.getOrLoadData(
                StructureDecorationColumns.class, name);
        if (region == null) {
            region = new StructureDecorationColumns(name);
            storage.setData(name, region);
        }
        int key = columnKey(x, z);
        Map<IBlockState, Integer> ids = new HashMap<>();
        NBTTagList palette = new NBTTagList();
        int[] indices = new int[states.length];
        for (int index = 0; index < states.length; index++) {
            indices[index] = ids.computeIfAbsent(states[index], state -> {
                int id = palette.tagCount();
                palette.appendTag(NBTUtil.writeBlockState(new NBTTagCompound(), state));
                return id;
            });
        }
        NBTTagCompound entry = new NBTTagCompound();
        entry.setInteger("Column", key);
        entry.setTag("Palette", palette);
        entry.setIntArray("Blocks", indices);
        region.columns.put(key, entry);
        region.markDirty();
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        columns.clear();
        NBTTagList list = nbt.getTagList("Columns", Constants.NBT.TAG_COMPOUND);
        for (int index = 0; index < list.tagCount(); index++) {
            NBTTagCompound entry = list.getCompoundTagAt(index);
            columns.put(entry.getInteger("Column"), entry);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        NBTTagList list = new NBTTagList();
        for (NBTTagCompound column : columns.values()) list.appendTag(column);
        nbt.setTag("Columns", list);
        return nbt;
    }

    private static String regionName(int x, int z) {
        return "ffd_structure_decoration_" + (x >> 9) + "_" + (z >> 9);
    }

    private static int columnKey(int x, int z) {
        return (x & 511) | (z & 511) << 9;
    }
}
