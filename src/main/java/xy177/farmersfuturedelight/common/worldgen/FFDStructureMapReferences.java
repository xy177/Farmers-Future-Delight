package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.StructureStart;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;

public final class FFDStructureMapReferences extends WorldSavedData {
    private static final String DATA_NAME = "ffd_structure_map_references";
    private final Object2ObjectLinkedOpenHashMap<String, LongSet> references = new Object2ObjectLinkedOpenHashMap<>();

    public FFDStructureMapReferences() {
        this(DATA_NAME);
    }

    public FFDStructureMapReferences(String name) {
        super(name);
    }

    static FFDStructureMapReferences get(World world) {
        MapStorage storage = world.getPerWorldStorage();
        FFDStructureMapReferences data = (FFDStructureMapReferences) storage.getOrLoadData(
                FFDStructureMapReferences.class, DATA_NAME);
        if (data == null) {
            data = new FFDStructureMapReferences();
            storage.setData(DATA_NAME, data);
        }
        return data;
    }

    boolean contains(String structure, int chunkX, int chunkZ) {
        LongSet claimed = references.get(structure);
        return claimed != null && claimed.contains(ChunkPos.asLong(chunkX, chunkZ));
    }

    void claim(String structure, StructureStart start) {
        claim(structure, start.getChunkPosX(), start.getChunkPosZ());
    }

    void claim(String structure, int chunkX, int chunkZ) {
        if (references.computeIfAbsent(structure, ignored -> new LongLinkedOpenHashSet())
                .add(ChunkPos.asLong(chunkX, chunkZ))) markDirty();
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        references.clear();
        for (String name : tag.getKeySet()) {
            NBTTagList positions = tag.getTagList(name, 4);
            int count = positions.tagCount();
            LongSet claimed = new LongLinkedOpenHashSet(count);
            for (int index = 0; index < count; index++)
                claimed.add(((NBTTagLong) positions.get(index)).getLong());
            references.put(name, claimed);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        for (ObjectIterator<Object2ObjectMap.Entry<String, LongSet>> entries =
                references.object2ObjectEntrySet().fastIterator(); entries.hasNext(); ) {
            Object2ObjectMap.Entry<String, LongSet> entry = entries.next();
            NBTTagList positions = new NBTTagList();
            for (LongIterator it = entry.getValue().iterator(); it.hasNext(); ) positions.appendTag(new NBTTagLong(it.nextLong()));
            tag.setTag(entry.getKey(), positions);
        }
        return tag;
    }
}
