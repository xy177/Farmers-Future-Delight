package xy177.farmersfuturedelight.api;

import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.IMerchant;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.world.WorldServer;

@FunctionalInterface
public interface DynamicMerchantTrade<T extends EntityLiving & IMerchant> {
    @Nullable
    MerchantRecipe create(T merchant, WorldServer world, BlockPos position, Random random);
}
