package xy177.farmersfuturedelight.common.block;

import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class BlockFroglight extends BlockRotatedPillar {
    public BlockFroglight(String name, MapColor color) {
        super(Material.GLASS, color);
        setRegistryName(FarmerFutureDelight.MODID, name);
        setUnlocalizedName(FarmerFutureDelight.MODID + "." + name);
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(0.3F);
        setResistance(0.3F);
        setLightLevel(1.0F);
        setSoundType(FFDSounds.FROGLIGHT);
    }
}
