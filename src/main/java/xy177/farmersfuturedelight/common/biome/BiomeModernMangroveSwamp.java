package xy177.farmersfuturedelight.common.biome;

import net.minecraft.init.Biomes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;

public final class BiomeModernMangroveSwamp extends Biome implements ModernWaterBiome {
    public BiomeModernMangroveSwamp() {
        super(new BiomeProperties("Mangrove Swamp").setTemperature(0.8F).setRainfall(0.9F)
                .setWaterColor(0xFFFFFF).setBaseHeight(-0.2F).setHeightVariation(0.1F));
        setRegistryName(FarmerFutureDelight.MODID, "mangrove_swamp");
        topBlock = FFDBlocks.MUD.getDefaultState();
        decorator.treesPerChunk = 0;
        decorator.extraTreeChance = 0.0F;
        decorator.flowersPerChunk = 0;
        decorator.grassPerChunk = 5;
        decorator.waterlilyPerChunk = 4;
        decorator.deadBushPerChunk = 1;
        spawnableCreatureList.clear();
        spawnableWaterCreatureList.clear();
    }

    @Override
    public int getModernWaterColor() {
        return 0x3A7A6A;
    }

    @Override
    public int getModernWaterFogColor() {
        return 0x4D7A60;
    }

    @Override
    public int getSkyColorByTemp(float currentTemperature) {
        return 0x78A7FF;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public int getGrassColorAtPos(BlockPos pos) {
        return Biomes.SWAMPLAND.getGrassColorAtPos(pos);
    }

    @SideOnly(Side.CLIENT)
    @Override
    public int getFoliageColorAtPos(BlockPos pos) {
        return 0x8DB127;
    }
}
