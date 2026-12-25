package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;

/**
 * Stable rotation and mirror codes for generated structure records.
 */
public final class FFDTransformIds {
    public static final byte ROTATE_NONE = 0;
    public static final byte CLOCKWISE_90 = 1;
    public static final byte CLOCKWISE_180 = 2;
    public static final byte COUNTERCLOCKWISE_90 = 3;
    public static final byte MIRROR_NONE = 0;
    public static final byte LEFT_RIGHT = 1;
    public static final byte FRONT_BACK = 2;

    private FFDTransformIds() {
    }

    public static byte rotation(Rotation rotation) {
        switch (rotation) {
            case NONE:
                return ROTATE_NONE;
            case CLOCKWISE_90:
                return CLOCKWISE_90;
            case CLOCKWISE_180:
                return CLOCKWISE_180;
            case COUNTERCLOCKWISE_90:
                return COUNTERCLOCKWISE_90;
            default:
                throw new IllegalArgumentException("Unknown rotation " + rotation);
        }
    }

    public static Rotation rotation(byte code) {
        switch (code) {
            case ROTATE_NONE:
                return Rotation.NONE;
            case CLOCKWISE_90:
                return Rotation.CLOCKWISE_90;
            case CLOCKWISE_180:
                return Rotation.CLOCKWISE_180;
            case COUNTERCLOCKWISE_90:
                return Rotation.COUNTERCLOCKWISE_90;
            default:
                throw new IllegalArgumentException("Unknown rotation ID " + code);
        }
    }

    public static byte mirror(Mirror mirror) {
        switch (mirror) {
            case NONE:
                return MIRROR_NONE;
            case LEFT_RIGHT:
                return LEFT_RIGHT;
            case FRONT_BACK:
                return FRONT_BACK;
            default:
                throw new IllegalArgumentException("Unknown mirror " + mirror);
        }
    }

    public static Mirror mirror(byte code) {
        switch (code) {
            case MIRROR_NONE:
                return Mirror.NONE;
            case LEFT_RIGHT:
                return Mirror.LEFT_RIGHT;
            case FRONT_BACK:
                return Mirror.FRONT_BACK;
            default:
                throw new IllegalArgumentException("Unknown mirror ID " + code);
        }
    }

    public static byte rotationCode(NBTTagCompound tag, String key) {
        if (tag.hasKey(key, 1)) {
            byte code = tag.getByte(key);
            rotation(code);
            return code;
        }
        return rotation(rotation(tag, key));
    }

    public static byte mirrorCode(NBTTagCompound tag, String key) {
        if (tag.hasKey(key, 1)) {
            byte code = tag.getByte(key);
            mirror(code);
            return code;
        }
        return mirror(mirror(tag, key));
    }

    public static Rotation rotation(NBTTagCompound tag, String key) {
        if (tag.hasKey(key, 1)) return rotation(tag.getByte(key));
        if (tag.hasKey(key, 8)) return Rotation.valueOf(tag.getString(key));
        throw new IllegalArgumentException("Missing or invalid " + key);
    }

    public static Mirror mirror(NBTTagCompound tag, String key) {
        if (tag.hasKey(key, 1)) return mirror(tag.getByte(key));
        if (tag.hasKey(key, 8)) return Mirror.valueOf(tag.getString(key));
        throw new IllegalArgumentException("Missing or invalid " + key);
    }
}
