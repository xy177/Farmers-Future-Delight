package xy177.farmersfuturedelight.api;

import java.util.function.BiPredicate;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.entity.EntityFrog;
import xy177.farmersfuturedelight.common.entity.FFDFrogVariants;

public final class FrogVariants {
    private FrogVariants() { }

    public static void register(ResourceLocation id, ResourceLocation texture,
                                BiPredicate<World, BlockPos> matches, BiPredicate<World, BlockPos> spawnAllowed) {
        FFDFrogVariants.register(id, texture, matches, spawnAllowed);
    }

    public static ResourceLocation getId(EntityFrog frog) {
        return frog.getVariantId();
    }
}
