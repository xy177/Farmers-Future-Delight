package xy177.farmersfuturedelight.common.block;

import xy177.farmersfuturedelight.FarmerFutureDelight;

public interface IBlockWoodSign {
    String getWoodName();

    default String getWoodNamespace() {
        return FarmerFutureDelight.MODID;
    }

    default boolean usesBlockModel() {
        return FarmerFutureDelight.MODID.equals(getWoodNamespace()) && "poplar".equals(getWoodName());
    }

    default boolean isNetherWood() {
        return FarmerFutureDelight.MODID.equals(getWoodNamespace())
                && ("crimson".equals(getWoodName()) || "warped".equals(getWoodName()));
    }
}
