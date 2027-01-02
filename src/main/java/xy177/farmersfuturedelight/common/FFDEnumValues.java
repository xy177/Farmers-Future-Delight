package xy177.farmersfuturedelight.common;

import java.util.Random;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Rotation;

public final class FFDEnumValues {
    private static final EnumDyeColor[] DYES = EnumDyeColor.values();
    private static final EntityEquipmentSlot[] SLOTS = EntityEquipmentSlot.values();
    private static final EnumFacing.Axis[] AXES = EnumFacing.Axis.values();
    private static final Rotation[] ROTATIONS = Rotation.values();

    public static final int DYE_COUNT = DYES.length;
    public static final int SLOT_COUNT = SLOTS.length;
    public static final int ROTATION_COUNT = ROTATIONS.length;

    private FFDEnumValues() {
    }

    public static EnumDyeColor dyeColor(int ordinal) {
        return DYES[ordinal];
    }

    public static EntityEquipmentSlot equipmentSlot(int ordinal) {
        return SLOTS[ordinal];
    }

    public static EnumFacing.Axis axis(int ordinal) {
        return AXES[ordinal];
    }

    public static Rotation rotation(int ordinal) {
        return ROTATIONS[ordinal];
    }

    public static void shuffleRotations(Rotation[] order, Random random) {
        System.arraycopy(ROTATIONS, 0, order, 0, ROTATIONS.length);
        shuffle(order, random);
    }

    public static <E extends Enum<E>> void shuffle(E[] order, Random random) {
        for (int i = order.length; i > 1; i--) {
            int j = random.nextInt(i);
            E last = order[i - 1];
            order[i - 1] = order[j];
            order[j] = last;
        }
    }
}
