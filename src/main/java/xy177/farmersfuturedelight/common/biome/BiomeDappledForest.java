package xy177.farmersfuturedelight.common.biome;

import net.minecraft.entity.passive.EntityRabbit;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public final class BiomeDappledForest extends Biome implements ModernWaterBiome {
    public static final int FOG_COLOR = 0xCCD8E2;

    public BiomeDappledForest() {
        super(new BiomeProperties("Dappled Forest")
                .setTemperature(0.6F)
                .setRainfall(0.6F)
                .setBaseHeight(0.1F)
                .setHeightVariation(0.2F));
        setRegistryName(FarmerFutureDelight.MODID, "dappled_forest");
        decorator.treesPerChunk = 0;
        decorator.extraTreeChance = 0.0F;
        decorator.grassPerChunk = 2;
        decorator.flowersPerChunk = 0;
        decorator.mushroomsPerChunk = 0;
        spawnableCreatureList.add(new SpawnListEntry(EntityRabbit.class, 4, 2, 4));
        spawnableWaterCreatureList.clear();
    }

    @Override
    public int getModernWaterColor() {
        return 0x375154;
    }

    @Override
    public int getModernWaterFogColor() {
        return 0x375154;
    }

    @Override
    public int getSkyColorByTemp(float temperature) {
        return 0x7CA3FF;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getGrassColorAtPos(BlockPos pos) {
        return 0xDF6827;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getFoliageColorAtPos(BlockPos pos) {
        return 0xE68E30;
    }
}
