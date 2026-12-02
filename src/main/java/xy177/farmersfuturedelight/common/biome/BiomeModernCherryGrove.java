package xy177.farmersfuturedelight.common.biome;

import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntityRabbit;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public final class BiomeModernCherryGrove extends Biome implements ModernWaterBiome {
    private static final int WATER_COLOR = 0x5DB7EF;
    private static final int SKY_COLOR = 0x7BA4FF;
    private static final int GRASS_COLOR = 0xB6DB61;

    public BiomeModernCherryGrove() {
        super(new BiomeProperties("Cherry Grove")
                .setTemperature(0.5F)
                .setRainfall(0.8F)
                .setWaterColor(0xFFFFFF)
                .setBaseHeight(0.1F)
                .setHeightVariation(0.2F));
        setRegistryName(FarmerFutureDelight.MODID, "cherry_grove");
        decorator.treesPerChunk = 0;
        decorator.extraTreeChance = 0.0F;
        decorator.flowersPerChunk = 0;
        decorator.grassPerChunk = 4;
        spawnableCreatureList.clear();
        spawnableCreatureList.add(new SpawnListEntry(EntityPig.class, 1, 1, 2));
        spawnableCreatureList.add(new SpawnListEntry(EntityRabbit.class, 2, 2, 6));
        spawnableCreatureList.add(new SpawnListEntry(EntitySheep.class, 2, 2, 4));
    }

    @Override
    public int getModernWaterColor() {
        return WATER_COLOR;
    }

    @Override
    public int getModernWaterFogColor() {
        return WATER_COLOR;
    }

    @Override
    public int getSkyColorByTemp(float currentTemperature) {
        return SKY_COLOR;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public int getGrassColorAtPos(BlockPos pos) {
        return GRASS_COLOR;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public int getFoliageColorAtPos(BlockPos pos) {
        return GRASS_COLOR;
    }
}
