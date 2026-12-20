package xy177.farmersfuturedelight.common.worldgen;

import java.util.Random;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.NoiseGeneratorPerlin;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.TerrainGen;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.block.BlockPinkPetals;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.world.biome.FFDChunkBiomes;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class WorldGenCherryGrove {
    private static final NoiseGeneratorPerlin FLOWER_PATCH_NOISE = new NoiseGeneratorPerlin(new Random(2345L), 1);

    private WorldGenCherryGrove() {
    }

    public static void generate(World world, int chunkX, int chunkZ) {
        if (!FFDConfig.isCategoryEnabled("trails_and_tales.generation") || !FFDConfig.legacyCherryGroveGeneration && !FFDHeightHooks.isExtended(world)
                || !FFDChunkBiomes.containsNearby(world, chunkX, chunkZ, FFDBiomes.CHERRY_GROVE)) {
            return;
        }
        int startX = (chunkX << 4) + 8;
        int startZ = (chunkZ << 4) + 8;
        BlockPos chunkOrigin = new BlockPos(chunkX << 4, 0, chunkZ << 4);
        Random random = new Random(world.getSeed() ^ 0x0A33EA7D5919B993L
                ^ (chunkX * 341873128712L) ^ (chunkZ * 132897987541L));
        if (TerrainGen.decorate(world, random, chunkOrigin, DecorateBiomeEvent.Decorate.EventType.FLOWERS)) {
            int patches = FLOWER_PATCH_NOISE.getValue(startX / 200.0D, startZ / 200.0D) < -0.8D ? 5 : 10;
            for (int patch = 0; patch < patches; patch++) {
                BlockPos center = randomSurface(world, random, startX, startZ);
                if (world.getBiome(center) == FFDBiomes.CHERRY_GROVE) {
                    placePetals(world, random, center);
                }
            }
        }
        if (!TerrainGen.decorate(world, random, chunkOrigin, DecorateBiomeEvent.Decorate.EventType.TREE)) {
            return;
        }
        int attempts = random.nextInt(10) == 0 ? 11 : 10;
        for (int attempt = 0; attempt < attempts; attempt++) {
            BlockPos pos = randomSurface(world, random, startX, startZ);
            if (world.getBiome(pos) == FFDBiomes.CHERRY_GROVE) {
                BeeNestTreeGeneration.generate(WorldGenCherryTree.INSTANCE, world, random, pos, 0.05F);
            }
        }
    }

    public static BlockPos randomSurface(World world, Random random, int startX, int startZ) {
        int x = startX + random.nextInt(16);
        int z = startZ + random.nextInt(16);
        return new BlockPos(x, world.getHeight(x, z), z);
    }

    public static void placePetals(World world, Random random, BlockPos center) {
        for (int attempt = 0; attempt < 96; attempt++) {
            BlockPos pos = center.add(random.nextInt(7) - random.nextInt(7),
                    random.nextInt(3) - random.nextInt(3), random.nextInt(7) - random.nextInt(7));
            if (!world.isAirBlock(pos) || world.getBiome(pos) != FFDBiomes.CHERRY_GROVE) {
                continue;
            }
            IBlockState state = FFDBlocks.PINK_PETALS.getDefaultState()
                    .withProperty(BlockPinkPetals.FACING, EnumFacing.getHorizontal(random.nextInt(4)))
                    .withProperty(BlockPinkPetals.AMOUNT, 1 + random.nextInt(4));
            if (FFDBlocks.PINK_PETALS.canBlockStay(world, pos, state)) {
                if (FFDConfig.isContentEnabled("pink_petals")) world.setBlockState(pos, state, 2 | 16);
            }
        }
    }
}
