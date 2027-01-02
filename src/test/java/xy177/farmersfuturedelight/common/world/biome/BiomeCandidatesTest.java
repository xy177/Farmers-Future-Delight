package xy177.farmersfuturedelight.common.world.biome;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import xy177.farmersfuturedelight.common.world.biome.FFDBiomeCandidateSelector.Entry;
import xy177.farmersfuturedelight.common.world.biome.FFDBiomeCandidateSelector.Family;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeResolver.ModernBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeResolver.Sample;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeResolver.TerrainRole;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

public final class BiomeCandidatesTest {
    public static void main(String[] args) throws Exception {
        Bootstrap.register();
        Constructor<Entry> create = Entry.class.getDeclaredConstructor(Biome.class, int.class);
        create.setAccessible(true);
        Constructor<Sample> sample = Sample.class.getDeclaredConstructor(double.class, double.class, double.class,
                double.class, double.class, ModernBiome.class, TerrainRole.class, int.class, int.class);
        sample.setAccessible(true);
        Method matches = Entry.class.getDeclaredMethod("matchesIndexed", Sample.class, Family.class, int.class, boolean.class);
        matches.setAccessible(true);
        Biome glacier = new Biome(new Biome.BiomeProperties("Test glacier")) {};
        glacier.setRegistryName("iceandfire", "glacier");
        ForgeRegistries.BIOMES.register(glacier);
        BiomeDictionary.addTypes(glacier, BiomeDictionary.Type.SNOWY);
        int checked = 0;
        for (Biome biome : ForgeRegistries.BIOMES) {
            Entry entry = create.newInstance(biome, 5);
            Family family = FFDBiomeCandidateSelector.familyOf(biome);
            IBlockState original = biome.topBlock;
            for (int pass = 0; pass < 3; pass++) {
                if (pass == 1) biome.topBlock = Blocks.GRAVEL.getDefaultState();
                if (pass == 2) {
                    biome.topBlock = original;
                    if (biome != Biomes.PLAINS) break;
                    BiomeDictionary.addTypes(biome, BiomeDictionary.Type.SNOWY, BiomeDictionary.Type.RIVER);
                }
                for (ModernBiome modern : ModernBiome.values()) {
                    Family target = FFDBiomeCandidateSelector.familyOf(modern);
                    if (!target.accepts(family) && biome != glacier) continue;
                    for (double t : new double[]{-1, -0.45, -0.15, 0, 0.2, 0.55, 1}) {
                        Sample s = sample.newInstance(t, 0, 0, 0, 0, modern, FFDModernBiomeResolver.roleFor(modern), -1, 4);
                        Biome fallback = s.fallbackBiome();
                        boolean snowy = fallback.isSnowyBiome() || BiomeDictionary.hasType(fallback, BiomeDictionary.Type.SNOWY);
                        boolean actual = (Boolean) matches.invoke(entry, s, target, FFDModernBiomeResolver.temperatureBand(t), snowy);
                        if (actual != FFDModernBiomeResolver.isCompatible(s, biome))
                            throw new AssertionError(modern + " " + biome.getRegistryName() + " " + t);
                        checked++;
                    }
                }
            }
        }
        System.out.println("Indexed candidate comparisons: " + checked);
    }
}
