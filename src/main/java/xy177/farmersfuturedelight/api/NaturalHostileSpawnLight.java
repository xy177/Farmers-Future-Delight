package xy177.farmersfuturedelight.api;

import java.util.Objects;
import java.util.function.BiPredicate;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.BlockPos;

public final class NaturalHostileSpawnLight {
    private static volatile BiPredicate<EntityLivingBase, BlockPos> exemptions;

    private NaturalHostileSpawnLight() {
    }

    public static synchronized void registerExemption(BiPredicate<EntityLivingBase, BlockPos> exemption) {
        Objects.requireNonNull(exemption, "exemption");
        exemptions = exemptions == null ? exemption : exemptions.or(exemption);
    }

    public static boolean isExempt(EntityLivingBase entity, BlockPos pos) {
        BiPredicate<EntityLivingBase, BlockPos> current = exemptions;
        return current != null && current.test(entity, pos);
    }
}
