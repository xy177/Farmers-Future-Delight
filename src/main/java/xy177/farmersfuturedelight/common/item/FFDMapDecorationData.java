package xy177.farmersfuturedelight.common.item;

import net.minecraft.nbt.NBTTagCompound;

public interface FFDMapDecorationData {
    NBTTagCompound ffd$getDecorations();

    void ffd$setDecorations(NBTTagCompound decorations);

    FFDMapBanners ffd$getBanners();

    void ffd$setBanners(FFDMapBanners banners);
}
