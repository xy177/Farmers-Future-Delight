package xy177.farmersfuturedelight.common.biome;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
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
    public void decorate(World world, Random random, BlockPos chunkOrigin) {
        int x = chunkOrigin.getX() + random.nextInt(16) + 8;
        int z = chunkOrigin.getZ() + random.nextInt(16) + 8;
        BlockPos center = world.getTopSolidOrLiquidBlock(new BlockPos(x, 0, z)).down();
        if (world.getBiome(center) == this && world.getBlockState(center).getBlock() == FFDBlocks.MUD) {
            generateGrassDisk(world, random, center);
        }
        super.decorate(world, random, chunkOrigin);
    }

    public void generateGrassDisk(World world, Random random, BlockPos center) {
        int radius = 2 + random.nextInt(5);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) continue;
                for (int dy = 2; dy >= -2; dy--) {
                    pos.setPos(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (world.getBiome(pos) != this) break;
                    Block block = world.getBlockState(pos).getBlock();
                    if (block != FFDBlocks.MUD && block != Blocks.DIRT) continue;
                    IBlockState above = world.getBlockState(pos.up());
                    Material material = above.getMaterial();
                    Block replacement = material.isSolid() || material == Material.WATER ? Blocks.DIRT : Blocks.GRASS;
                    world.setBlockState(pos, replacement.getDefaultState(), 2);
                }
            }
        }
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
