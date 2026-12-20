package xy177.farmersfuturedelight.common.biome;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public final class BiomePaleGarden extends Biome implements ModernWaterBiome {
    public static final int FOG_COLOR = 8484720;

    public BiomePaleGarden() {
        super(new BiomeProperties("Pale Garden")
                .setTemperature(0.7F)
                .setRainfall(0.8F)
                .setBaseHeight(0.1F)
                .setHeightVariation(0.2F));
        setRegistryName(FarmerFutureDelight.MODID, "pale_garden");
        decorator.treesPerChunk = 0;
        decorator.extraTreeChance = 0.0F;
        decorator.flowersPerChunk = 0;
        decorator.grassPerChunk = 2;
        spawnableCreatureList.clear();
        spawnableWaterCreatureList.clear();
    }

    @Override
    public int getModernWaterColor() {
        return 7768221;
    }

    @Override
    public int getModernWaterFogColor() {
        return 5597568;
    }

    @Override
    public int getSkyColorByTemp(float temperature) {
        return 12171705;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getGrassColorAtPos(BlockPos pos) {
        return 7832178;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getFoliageColorAtPos(BlockPos pos) {
        return 8883574;
    }
}
