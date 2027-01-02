package xy177.farmersfuturedelight.common.world.modern;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrays;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;
import java.util.Comparator;

/**
 * Intrinsic property order, bound to registered block IDs by the checkpoint rules digest.
 */
final class TerrainStateCodec {
    private final Reference2ObjectOpenHashMap<Block, BlockSchema> schemas = new Reference2ObjectOpenHashMap<>();

    TerrainStateCodec(DataOutput binding) throws IOException {
        Int2ObjectOpenHashMap<Block> blocks = new Int2ObjectOpenHashMap<>();
        for (Block block : Block.REGISTRY) {
            int id = Block.REGISTRY.getIDForObject(block);
            ResourceLocation name = block.getRegistryName();
            if (id < 0 || name == null || Block.REGISTRY.getObjectById(id) != block
                || Block.REGISTRY.getObject(name) != block || blocks.put(id, block) != null) {
                throw new IOException("Invalid terrain block binding at ID " + id);
            }
        }
        if (blocks.isEmpty()) throw new IOException("Empty terrain block registry binding");
        int[] ids = blocks.keySet().toIntArray();
        IntArrays.quickSort(ids);
        Reference2ObjectOpenHashMap<IProperty<?>, PropertySchema<?>> properties = new Reference2ObjectOpenHashMap<>();
        binding.writeInt(ids.length);
        for (int id : ids) {
            Block block = blocks.get(id);
            binding.writeInt(id);
            binding.writeUTF(block.getRegistryName().toString());
            IProperty<?>[] keys = block.getBlockState().getProperties().toArray(new IProperty<?>[0]);
            Arrays.sort(keys, Comparator.comparing(IProperty::getName));
            binding.writeInt(keys.length);
            if (keys.length == 0) continue;
            PropertySchema<?>[] ordered = new PropertySchema<?>[keys.length];
            for (int i = 0; i < keys.length; i++) {
                PropertySchema<?> schema = properties.get(keys[i]);
                if (schema == null) {
                    schema = new PropertySchema<>(keys[i]);
                    properties.put(keys[i], schema);
                }
                schema.describe(binding);
                ordered[i] = schema;
            }
            schemas.put(block, new BlockSchema(ordered));
        }
    }

    void write(DataOutput out, IBlockState state) throws IOException {
        Block block = state.getBlock();
        int id = Block.REGISTRY.getIDForObject(block);
        if (id < 0 || Block.REGISTRY.getObjectById(id) != block) throw new IOException("Unregistered terrain block");
        TerrainPalette.writeUnsigned(out, id);
        BlockSchema schema = schemas.get(block);
        if (schema == null) {
            if (!state.getProperties().isEmpty()) throw new IOException("Unbound terrain block properties");
        } else schema.write(out, state);
    }

    IBlockState read(DataInput in) throws IOException {
        int id = TerrainPalette.readUnsigned(in);
        Block block = Block.REGISTRY.getObjectById(id);
        if (block == null || Block.REGISTRY.getIDForObject(block) != id)
            throw new IOException("Unknown terrain block ID " + id);
        BlockSchema schema = schemas.get(block);
        if (schema != null) return schema.read(in, block.getDefaultState());
        IBlockState state = block.getDefaultState();
        if (!state.getProperties().isEmpty()) throw new IOException("Unbound terrain block properties");
        return state;
    }

    private static final class BlockSchema {
        final PropertySchema<?>[] properties;
        final boolean compact;

        BlockSchema(PropertySchema<?>[] properties) {
            this.properties = properties;
            int product = 1;
            boolean representable = true;
            for (PropertySchema<?> property : properties) {
                if (product > Integer.MAX_VALUE / property.size()) {
                    representable = false;
                    break;
                }
                product *= property.size();
            }
            compact = representable;
        }

        void write(DataOutput out, IBlockState state) throws IOException {
            if (state.getProperties().size() != properties.length)
                throw new IOException("Changed terrain state properties");
            if (!compact) {
                for (PropertySchema<?> property : properties)
                    TerrainPalette.writeUnsigned(out, property.ordinal(state));
                return;
            }
            int code = 0;
            for (PropertySchema<?> property : properties) code = code * property.size() + property.ordinal(state);
            TerrainPalette.writeUnsigned(out, code);
        }

        IBlockState read(DataInput in, IBlockState state) throws IOException {
            if (!compact) {
                for (PropertySchema<?> property : properties)
                    state = property.with(state, TerrainPalette.readUnsigned(in));
                return state;
            }
            int code = TerrainPalette.readUnsigned(in);
            for (int i = properties.length - 1; i >= 0; i--) {
                PropertySchema<?> property = properties[i];
                state = property.with(state, code % property.size());
                code /= property.size();
            }
            if (code != 0) throw new IOException("Invalid terrain block state code");
            return state;
        }
    }

    private static final class PropertySchema<T extends Comparable<T>> {
        final IProperty<T> property;
        final ObjectArrayList<T> values;
        final Object2IntOpenHashMap<T> ordinals;

        PropertySchema(IProperty<T> property) throws IOException {
            this.property = property;
            values = new ObjectArrayList<>(property.getAllowedValues());
            values.sort(Comparator.comparing(property::getName));
            if (values.isEmpty()) throw new IOException("Empty terrain state property " + property.getName());
            ordinals = new Object2IntOpenHashMap<>(values.size());
            ordinals.defaultReturnValue(-1);
            String previous = null;
            for (int i = 0, count = values.size(); i < count; i++) {
                T value = values.get(i);
                String name = property.getName(value);
                if (name.equals(previous) || ordinals.put(value, i) != -1)
                    throw new IOException("Duplicate terrain property value");
                previous = name;
            }
        }

        int size() {
            return values.size();
        }

        int ordinal(IBlockState state) throws IOException {
            int ordinal = ordinals.getInt(state.getValue(property));
            if (ordinal < 0) throw new IOException("Invalid terrain property value " + property.getName());
            return ordinal;
        }

        IBlockState with(IBlockState state, int ordinal) throws IOException {
            if (ordinal < 0 || ordinal >= values.size())
                throw new IOException("Invalid terrain property index " + property.getName());
            return state.withProperty(property, values.get(ordinal));
        }

        void describe(DataOutput out) throws IOException {
            out.writeUTF(property.getName());
            out.writeInt(values.size());
            for (int i = 0, count = values.size(); i < count; i++) out.writeUTF(property.getName(values.get(i)));
        }
    }
}
