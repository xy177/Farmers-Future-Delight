package xy177.farmersfuturedelight.common.worldgen;

import java.util.Random;

import net.minecraft.block.material.Material;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.TerrainGen;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class WorldGenMangroveSwamp {
    private WorldGenMangroveSwamp() {
    }

    public static void generate(World world, int chunkX, int chunkZ) {
        if ((!FFDConfig.legacyMangroveSwampGeneration && !FFDHeightHooks.isExtended(world))
                || !containsSwamp(world, chunkX, chunkZ)) {
            return;
        }
        Random random = new Random(world.getSeed() ^ 0x28929A6589DB3CA9L
                ^ (chunkX * 341873128712L) ^ (chunkZ * 132897987541L));
        BlockPos origin = new BlockPos(chunkX << 4, 0, chunkZ << 4);
        if (!TerrainGen.decorate(world, random, origin, DecorateBiomeEvent.Decorate.EventType.TREE)) {
            return;
        }
        int startX = origin.getX() + 8;
        int startZ = origin.getZ() + 8;
        for (int attempt = 0; attempt < 25; attempt++) {
            int x = startX + random.nextInt(16);
            int z = startZ + random.nextInt(16);
            BlockPos base = new BlockPos(x, world.getHeight(x, z), z);
            if (world.getBiome(base) != FFDBiomes.MANGROVE_SWAMP) {
                continue;
            }
            int depth = 0;
            while (depth <= 5 && !world.getBlockState(base.down()).getMaterial().blocksMovement()) {
                if (base.getY() <= FFDHeightHooks.minY(world)) {
                    break;
                }
                base = base.down();
                if (world.getBlockState(base).getMaterial() == Material.WATER) {
                    depth++;
                }
            }
            if (depth <= 5) {
                WorldGenMangroveTree.generate(world, random, base, random.nextFloat() < 0.85F);
            }
        }
    }

    private static boolean containsSwamp(World world, int chunkX, int chunkZ) {
        int mangroveId = Biome.getIdForBiome(FFDBiomes.MANGROVE_SWAMP);
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                Chunk chunk = world.getChunkProvider().getLoadedChunk(chunkX + dx, chunkZ + dz);
                if (chunk == null) {
                    continue;
                }
                for (byte id : chunk.getBiomeArray()) {
                    if ((id & 255) == mangroveId) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
