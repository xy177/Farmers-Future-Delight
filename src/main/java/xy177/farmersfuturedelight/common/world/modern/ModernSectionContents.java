package xy177.farmersfuturedelight.common.world.modern;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BitArray;
import net.minecraft.world.chunk.BlockStateContainer;
import net.minecraft.world.chunk.BlockStatePaletteHashMap;
import net.minecraft.world.chunk.BlockStatePaletteLinear;
import net.minecraft.world.chunk.IBlockStatePalette;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import java.util.function.Predicate;

public final class ModernSectionContents {
    private ModernSectionContents() {
    }

    public static boolean mayContain(ExtendedBlockStorage section, Predicate<IBlockState> predicate) {
        if (section == null) return false;
        if (section.getClass() != ExtendedBlockStorage.class) return true;
        BlockStateContainer data = section.getData();
        if (data.getClass() != BlockStateContainer.class) return true;
        IBlockStatePalette palette;
        try {
            palette = data.palette;
        } catch (NoSuchFieldError unavailable) {
            return true;
        }
        if (palette.getClass() != BlockStatePaletteLinear.class
                && palette.getClass() != BlockStatePaletteHashMap.class) return true;
        for (int index = 0; index < 256; index++) {
            IBlockState state = palette.getBlockState(index);
            if (state == null) return false;
            if (predicate.test(state)) return true;
        }
        return true;
    }

    public static final class Layers {
        public static final Layers NONE = new Layers(null, null);
        public static final Layers UNKNOWN = new Layers(null, null);
        private final BitArray storage;
        private final boolean[] matches;

        private Layers(BitArray storage, boolean[] matches) {
            this.storage = storage;
            this.matches = matches;
        }

        public int mask(int x, int z) {
            if (this == NONE) return 0;
            if (this == UNKNOWN) return 0xffff;
            int column = z << 4 | x;
            int result = 0;
            for (int layer = 0; layer < 16; layer++) {
                if (matches[storage.getAt(layer << 8 | column)]) result |= 1 << layer;
            }
            return result;
        }
    }

    public static Layers layers(ExtendedBlockStorage section, Block block) {
        if (section == null) return Layers.NONE;
        if (section.getClass() != ExtendedBlockStorage.class) return Layers.UNKNOWN;
        BlockStateContainer data = section.getData();
        if (data.getClass() != BlockStateContainer.class) return Layers.UNKNOWN;
        IBlockStatePalette palette;
        BitArray storage;
        try {
            palette = data.palette;
            storage = data.storage;
        } catch (NoSuchFieldError unavailable) {
            return Layers.UNKNOWN;
        }
        if (palette.getClass() != BlockStatePaletteLinear.class
                && palette.getClass() != BlockStatePaletteHashMap.class) return Layers.UNKNOWN;
        if (storage.getClass() != BitArray.class || storage.size() != 4096) return Layers.UNKNOWN;
        int words = storage.getBackingLongArray().length;
        int bits = words >>> 6;
        if (bits < 4 || bits > 8 || words != bits << 6) return Layers.UNKNOWN;
        boolean[] matches = null;
        for (int id = 0, limit = 1 << bits; id < limit; id++) {
            IBlockState state = palette.getBlockState(id);
            if (state == null || state.getBlock() != block) continue;
            if (matches == null) matches = new boolean[limit];
            matches[id] = true;
        }
        return matches == null ? Layers.NONE : new Layers(storage, matches);
    }
}
