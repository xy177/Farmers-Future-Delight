package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.block.material.Material;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.TerrainGen;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.common.world.biome.FFDChunkBiomes;
import xy177.farmersfuturedelight.common.world.modern.ModernLightAccess;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import java.util.Random;

public final class WorldGenMangroveSwamp {
    private WorldGenMangroveSwamp() {
    }

    public static void generate(World world, int chunkX, int chunkZ) {
        if (!FFDConfig.isCategoryEnabled("wild_update.generation")
                || (!FFDConfig.legacyMangroveSwampGeneration && !FFDHeightHooks.isExtended(world))
                || !FFDChunkBiomes.containsNearby(world, chunkX, chunkZ, FFDBiomes.MANGROVE_SWAMP)) {
            return;
        }
        Random random = new Random(world.getSeed() ^ 0x28929A6589DB3CA9L
                ^ (chunkX * 341873128712L) ^ (chunkZ * 132897987541L));
        BlockPos origin = new BlockPos(chunkX << 4, 0, chunkZ << 4);
        if (!TerrainGen.decorate(world, random, origin, DecorateBiomeEvent.Decorate.EventType.TREE)) {
            return;
        }
        trees(world, origin, random);
    }

    static void trees(IBlockAccess area, BlockPos origin, Random random) {
        // The +8 decoration origin is shared by the native and private placement paths.
        int startX = origin.getX() + 8;
        int startZ = origin.getZ() + 8;
        for (int attempt = 0; attempt < 25; attempt++) {
            FFDCanopyFeatures.attempt(area, () -> {
                int x = startX + random.nextInt(16);
                int z = startZ + random.nextInt(16);
                BlockPos base = new BlockPos(x, FFDCanopyFeatures.height(area, x, z), z);
                if (FFDFeatureAccess.biome(area, base) != FFDBiomes.MANGROVE_SWAMP) return;
                int depth = 0;
                while (depth <= 5 && !area.getBlockState(base.down()).getMaterial().blocksMovement()) {
                    if (base.getY() <= FFDFeatureAccess.minY(area)) break;
                    base = base.down();
                    if (area.getBlockState(base).getMaterial() == Material.WATER) depth++;
                }
                if (depth <= 5) {
                    boolean tall = random.nextFloat() < 0.85F;
                    if (area instanceof World) {
                        World world = (World) area;
                        try (ModernLightAccess ignored = ModernLightAccess.openTreeLighting(world, x, z)) {
                            WorldGenMangroveTree.generate(world, random, base, tall);
                        }
                    } else {
                        WorldGenMangroveTree.generatePrivate((FFDFeature.Editor) area, random, base, tall);
                    }
                }
            });
        }
    }
}
