package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.nbt.NBTTagCompound;

/**
 * A plain entry holds only its block ID. A flagged one reserves seven low bits for the actions.
 */
public final class FFDNotification {
    public static final int ADDED = 1;
    public static final int OBSERVERS_ONLY = 1 << 1;
    public static final int BLOCK_UPDATE = 1 << 2;
    public static final int TRIAL = 1 << 3;
    public static final int OBSERVERS = 1 << 4;
    public static final int COMPARATOR = 1 << 5;
    public static final int MARK_TILE_DIRTY = 1 << 6;
    public static final int DIRECT = ADDED | OBSERVERS_ONLY | BLOCK_UPDATE;
    private static final int BITS = 7;
    private static final int MASK = (1 << BITS) - 1;
    private static final String PLAIN = "b", FLAGGED = "n";

    private FFDNotification() {
    }

    public static boolean compact(NBTTagCompound payload) {
        return payload.hasKey(PLAIN) || payload.hasKey(FLAGGED);
    }

    static void write(NBTTagCompound payload, int id, int flags) {
        if ((flags & ~MASK) != 0) throw new IllegalArgumentException("Invalid notification flags");
        String key = flags == 0 ? PLAIN : FLAGGED;
        long value = flags == 0 ? id : (long) id << BITS | flags;
        if (value <= 0xff) payload.setByte(key, (byte) value);
        else if (value <= 0xffff) payload.setShort(key, (short) value);
        else if (value <= 0xffffffffL) payload.setInteger(key, (int) value);
        else payload.setLong(key, value);
    }

    static int blockId(NBTTagCompound payload) {
        boolean flagged = payload.hasKey(FLAGGED);
        if (payload.hasKey("Block")) {
            if (flagged || payload.hasKey(PLAIN)) throw new IllegalArgumentException("Duplicate notification block");
            if (payload.hasKey("Block", 2)) return payload.getShort("Block") & 0xffff;
            if (payload.hasKey("Block", 3)) return payload.getInteger("Block");
            throw new IllegalArgumentException("Invalid legacy notification block");
        }
        if (flagged && payload.hasKey(PLAIN)) throw new IllegalArgumentException("Duplicate notification block");
        String key = flagged ? FLAGGED : PLAIN;
        long value;
        switch (payload.getTagId(key)) {
            case 1:
                value = payload.getByte(key) & 0xff;
                break;
            case 2:
                value = payload.getShort(key) & 0xffff;
                break;
            case 3:
                value = Integer.toUnsignedLong(payload.getInteger(key));
                break;
            case 4:
                value = payload.getLong(key);
                break;
            default:
                throw new IllegalArgumentException("Missing or invalid notification block");
        }
        if (flagged) {
            if ((value & MASK) == 0) throw new IllegalArgumentException("Empty notification flags");
            value >>>= BITS;
        }
        if (value < 0 || value > Integer.MAX_VALUE) throw new IllegalArgumentException("Invalid notification ID");
        return (int) value;
    }

    public static int flags(NBTTagCompound payload) {
        if (payload.hasKey(FLAGGED)) return payload.getByte(FLAGGED) & MASK;
        if (payload.hasKey(PLAIN)) return 0;
        return (payload.getBoolean("Added") ? ADDED : 0)
            | (payload.getBoolean("ObserversOnly") ? OBSERVERS_ONLY : 0)
            | (payload.getBoolean("BlockUpdate") ? BLOCK_UPDATE : 0)
            | (payload.getBoolean("Trial") ? TRIAL : 0)
            | (payload.getBoolean("Observers") ? OBSERVERS : 0)
            | (payload.getBoolean("Comparator") ? COMPARATOR : 0)
            | (payload.getBoolean("MarkTileDirty") ? MARK_TILE_DIRTY : 0);
    }
}
