package xy177.farmersfuturedelight.api;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.item.Item;
import net.minecraft.item.ItemRecord;
import net.minecraft.util.ResourceLocation;

public final class JukeboxSongs {
    public static final int END_PADDING_TICKS = 20;
    private static final Map<ResourceLocation, Song> SONGS = new ConcurrentHashMap<>();

    private JukeboxSongs() {
    }

    public static void register(Item item, int lengthTicks, int comparatorOutput) {
        if (!(item instanceof ItemRecord)) {
            throw new IllegalArgumentException("A jukebox song requires an ItemRecord");
        }
        register(item.getRegistryName(), lengthTicks, comparatorOutput);
    }

    public static void register(ResourceLocation itemId, int lengthTicks, int comparatorOutput) {
        Objects.requireNonNull(itemId, "itemId");
        if (lengthTicks <= 0 || lengthTicks > Integer.MAX_VALUE - END_PADDING_TICKS) {
            throw new IllegalArgumentException("Invalid jukebox song length: " + lengthTicks);
        }
        if (comparatorOutput < 1 || comparatorOutput > 15) {
            throw new IllegalArgumentException("Comparator output must be between 1 and 15");
        }
        SONGS.put(itemId, new Song(lengthTicks, comparatorOutput));
    }

    @Nullable
    public static Song get(Item item) {
        if (!(item instanceof ItemRecord)) return null;
        ResourceLocation id = item.getRegistryName();
        return id == null ? null : SONGS.get(id);
    }

    public static final class Song {
        public final int lengthTicks;
        public final int comparatorOutput;

        private Song(int lengthTicks, int comparatorOutput) {
            this.lengthTicks = lengthTicks;
            this.comparatorOutput = comparatorOutput;
        }

        public int playbackTicks() {
            return lengthTicks + END_PADDING_TICKS;
        }
    }
}
