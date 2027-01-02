package xy177.farmersfuturedelight.core;

import net.minecraft.world.chunk.BlockStateContainer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import java.util.Arrays;

public final class FFDSectionChanges implements AutoCloseable {
    public interface Access {
        boolean[] ffd$swapColumns(boolean[] columns);
    }

    private final Chunk chunk;
    private final Access[] watched;
    private static final int ALL = 256;
    private final boolean[] valid = new boolean[ALL + 1];
    private boolean attached;

    public FFDSectionChanges(Chunk chunk) {
        this.chunk = chunk;
        ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();
        watched = new Access[sections.length];
        for (int i = 0; i < sections.length; i++) {
            ExtendedBlockStorage section = sections[i];
            if (section == null) continue;
            BlockStateContainer data = section.getData();
            if (section.getClass() != ExtendedBlockStorage.class || data.getClass() != BlockStateContainer.class
                    || !(data instanceof Access)) {
                close();
                return;
            }
            Access access = (Access) data;
            boolean[] previous = access.ffd$swapColumns(valid);
            if (previous != null) {
                access.ffd$swapColumns(previous);
                close();
                return;
            }
            watched[i] = access;
        }
        attached = true;
        valid[ALL] = true;
    }

    public static void changed(boolean[] valid, int index) {
        if (valid != null) {
            if (index < 0) Arrays.fill(valid, false);
            else valid[ALL] = valid[index & 255] = false;
        }
    }

    public boolean unchanged() {
        return valid(ALL);
    }

    public boolean valid(int column) {
        if (!attached || !valid[column]) return false;
        ExtendedBlockStorage[] current = chunk.getBlockStorageArray();
        if (current.length == watched.length && chunk.isLoaded()) {
            int index = 0;
            while (index < watched.length) {
                ExtendedBlockStorage section = current[index];
                if (section == null ? watched[index] != null : section.getData() != watched[index]) break;
                index++;
            }
            if (index == watched.length) return true;
        }
        close();
        return false;
    }

    public void remember(int column) {
        valid[column] = true;
    }

    @Override
    public void close() {
        for (int i = 0; i < watched.length; i++) {
            if (watched[i] != null) {
                watched[i].ffd$swapColumns(null);
                watched[i] = null;
            }
        }
        attached = false;
    }
}
