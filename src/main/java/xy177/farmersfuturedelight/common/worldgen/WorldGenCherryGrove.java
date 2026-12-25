package xy177.farmersfuturedelight.common.worldgen;

import java.util.Random;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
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
        BlockPos chunkOrigin = new BlockPos(chunkX << 4, 0, chunkZ << 4);
        Random random = new Random(world.getSeed() ^ 0x0A33EA7D5919B993L
                ^ (chunkX * 341873128712L) ^ (chunkZ * 132897987541L));
        if (TerrainGen.decorate(world, random, chunkOrigin, DecorateBiomeEvent.Decorate.EventType.FLOWERS)) {
            flowers(world, chunkOrigin, random);
        }
        if (TerrainGen.decorate(world, random, chunkOrigin, DecorateBiomeEvent.Decorate.EventType.TREE)) {
            trees(world, chunkOrigin, random);
        }
    }

    static void flowers(IBlockAccess area, BlockPos origin, Random random) {
        int startX = origin.getX() + 8, startZ = origin.getZ() + 8;
        int patches = FLOWER_PATCH_NOISE.getValue(startX / 200.0D, startZ / 200.0D) < -0.8D ? 5 : 10;
        for (int patch = 0; patch < patches; patch++) {
            BlockPos center = randomSurface(area, random, startX, startZ);
            if (FFDFeatureAccess.biome(area, center) == FFDBiomes.CHERRY_GROVE) placePetals(area, random, center);
        }
    }

    static void trees(IBlockAccess area, BlockPos origin, Random random) {
        int startX = origin.getX() + 8, startZ = origin.getZ() + 8;
        int attempts = random.nextInt(10) == 0 ? 11 : 10;
        for (int attempt = 0; attempt < attempts; attempt++) {
            FFDCanopyFeatures.attempt(area, () -> {
                BlockPos pos = randomSurface(area, random, startX, startZ);
                if (FFDFeatureAccess.biome(area, pos) != FFDBiomes.CHERRY_GROVE) return;
                if (area instanceof World) {
                    BeeNestTreeGeneration.generate(WorldGenCherryTree.INSTANCE, (World) area, random, pos, 0.05F);
                } else {
                    BeeNestTreeGeneration.generatePrivate(WorldGenCherryTree.INSTANCE::generate,
                            (FFDFeature.Editor) area, random, pos, 0.05F);
                }
            });
        }
    }

    public static BlockPos randomSurface(World world, Random random, int startX, int startZ) {
        return randomSurface((IBlockAccess) world, random, startX, startZ);
    }

    private static BlockPos randomSurface(IBlockAccess area, Random random, int startX, int startZ) {
        int x = startX + random.nextInt(16);
        int z = startZ + random.nextInt(16);
        return new BlockPos(x, FFDCanopyFeatures.height(area, x, z), z);
    }

    public static void placePetals(World world, Random random, BlockPos center) {
        placePetals((IBlockAccess) world, random, center);
    }

    private static void placePetals(IBlockAccess area, Random random, BlockPos center) {
        for (int attempt = 0; attempt < 96; attempt++) {
            BlockPos pos = center.add(random.nextInt(7) - random.nextInt(7),
                    random.nextInt(3) - random.nextInt(3), random.nextInt(7) - random.nextInt(7));
            if (!area.isAirBlock(pos) || FFDFeatureAccess.biome(area, pos) != FFDBiomes.CHERRY_GROVE) {
                continue;
            }
            IBlockState state = FFDBlocks.PINK_PETALS.getDefaultState()
                    .withProperty(BlockPinkPetals.FACING, EnumFacing.getHorizontal(random.nextInt(4)))
                    .withProperty(BlockPinkPetals.AMOUNT, 1 + random.nextInt(4));
            boolean supported = area instanceof World ? FFDBlocks.PINK_PETALS.canBlockStay((World) area, pos, state)
                    : FFDFeatureAccess.supports(area, pos, state);
            if (supported && FFDCanopyFeatures.contentEnabled(area, "pink_petals")) {
                FFDFeatureAccess.set(area, pos, state, 2 | 16);
            }
        }
    }
}
