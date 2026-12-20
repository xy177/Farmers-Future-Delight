package xy177.farmersfuturedelight.common.registry;

import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.function.BiFunction;
import javax.annotation.Nullable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.IMerchant;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraft.world.WorldServer;
import xy177.farmersfuturedelight.api.DynamicMerchantTrade;

final class FFDTradeCandidate<T extends EntityLiving & IMerchant> {
    private final int weight;
    private final BiFunction<T, Random, MerchantRecipe> factory;

    FFDTradeCandidate(int weight, BiFunction<T, Random, MerchantRecipe> factory) {
        this.weight = weight;
        this.factory = factory;
    }

    static <T extends EntityLiving & IMerchant> FFDTradeCandidate<T> dynamic(int weight, DynamicMerchantTrade<T> factory) {
        if (weight <= 0) throw new IllegalArgumentException("Trade weight must be positive");
        Objects.requireNonNull(factory, "factory");
        return new FFDTradeCandidate<T>(weight, (merchant, random) ->
                merchant != null && merchant.world instanceof WorldServer
                        ? factory.create(merchant, (WorldServer) merchant.world, merchant.getPosition(), random) : null);
    }

    static <T extends EntityLiving & IMerchant> MerchantRecipeList draw(List<FFDTradeCandidate<T>> candidates,
            int amount, @Nullable T merchant, Random random) {
        MerchantRecipeList result = new MerchantRecipeList();
        for (FFDTradeCandidate<T> candidate : FFDTradeConfiguration.weightedOrder(candidates, random, entry -> entry.weight)) {
            if (result.size() >= amount) break;
            MerchantRecipe recipe = candidate.factory.apply(merchant, random);
            if (recipe != null) result.add(recipe);
        }
        return result;
    }
}
