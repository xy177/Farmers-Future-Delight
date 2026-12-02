package xy177.farmersfuturedelight.common.world.deep;

import java.util.Arrays;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.gen.IChunkGenerator;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationLifecycle;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationScheduler;
import xy177.farmersfuturedelight.common.world.modern.ModernProtoChunk;
import xy177.farmersfuturedelight.common.worldgen.FFDModernStoneProvider;
import xy177.farmersfuturedelight.common.worldgen.MapGenFFDAncientCity;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

final class ChunkGeneratorDeepCaves implements IChunkGenerator, ModernGenerationLifecycle.ScheduledGenerator {
    private final World world;
    private final ModernGenerationScheduler scheduler;

    ChunkGeneratorDeepCaves(World world) {
        this.world = world;
        scheduler = ModernGenerationScheduler.deepCaves(world.getSeed(), new FFDModernStoneProvider(),
                (chunkX, chunkZ) -> MapGenFFDAncientCity.deepCavesTerrain(world, chunkX, chunkZ));
    }

    @Override
    public ModernGenerationScheduler generationScheduler() {
        return scheduler;
    }

    @Override
    public Chunk generateChunk(int chunkX, int chunkZ) {
        ModernProtoChunk prepared = scheduler.take(chunkX, chunkZ);
        scheduler.prefetch(chunkX, chunkZ);
        Chunk chunk = new Chunk(world, chunkX, chunkZ);
        prepared.commitDeepCaves(chunk);
        FFDVerticalBiomeManager.put(world, chunkX, chunkZ, prepared.verticalBiomes());
        Arrays.fill(chunk.getBiomeArray(), (byte) Biome.getIdForBiome(Biomes.PLAINS));
        if (chunkX == DeepCaves.ENTRANCE.getX() >> 4 && chunkZ == DeepCaves.ENTRANCE.getZ() >> 4) {
            buildEntrance(chunk);
        }
        ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();
        for (int packed : prepared.fluidUpdates()) {
            int targetY = FFDHeightHooks.unpackLocalBlockY(packed) + DeepCaves.OFFSET;
            if (targetY < 0 || targetY >= DeepCaves.ROOF) continue;
            ExtendedBlockStorage section = sections[targetY >> 4];
            if (section == null) continue;
            int localX = packed >> 12 & 15;
            int localZ = packed >> 8 & 15;
            Block fluid = section.get(localX, targetY & 15, localZ).getBlock();
            if (fluid == Blocks.WATER || fluid == Blocks.LAVA) {
                Block flowing = fluid == Blocks.WATER ? Blocks.FLOWING_WATER : Blocks.FLOWING_LAVA;
                section.set(localX, targetY & 15, localZ, flowing.getDefaultState());
            }
        }
        chunk.generateSkylightMap();
        return chunk;
    }

    private static void buildEntrance(Chunk chunk) {
        int feet = DeepCaves.ENTRANCE.getY();
        ExtendedBlockStorage section = chunk.getBlockStorageArray()[feet >> 4];
        for (int localZ = 5; localZ <= 11; localZ++) {
            for (int localX = 5; localX <= 11; localX++) {
                boolean wall = localX == 5 || localX == 11 || localZ == 5 || localZ == 11;
                section.set(localX, (feet - 1) & 15, localZ, Blocks.STONE.getDefaultState());
                section.set(localX, feet & 15, localZ, wall ? Blocks.STONE.getDefaultState() : Blocks.AIR.getDefaultState());
                section.set(localX, (feet + 1) & 15, localZ, wall ? Blocks.STONE.getDefaultState() : Blocks.AIR.getDefaultState());
            }
        }
    }

    @Override
    public void populate(int chunkX, int chunkZ) {
        MapGenFFDAncientCity.populate(world, chunkX, chunkZ);
        Chunk chunk = world.getChunkFromChunkCoords(chunkX, chunkZ);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (ExtendedBlockStorage section : chunk.getBlockStorageArray()) {
            if (section == null || section.isEmpty() || section.getYLocation() >= DeepCaves.ROOF) continue;
            for (int layer = 0; layer < 16; layer++) {
                for (int localZ = 0; localZ < 16; localZ++) {
                    for (int localX = 0; localX < 16; localX++) {
                        Block block = section.get(localX, layer, localZ).getBlock();
                        if (block == Blocks.FLOWING_WATER || block == Blocks.FLOWING_LAVA) {
                            pos.setPos((chunkX << 4) + localX, section.getYLocation() + layer, (chunkZ << 4) + localZ);
                            world.scheduleUpdate(pos.toImmutable(), block, block.tickRate(world));
                        }
                    }
                }
            }
        }
    }

    @Override
    public List<Biome.SpawnListEntry> getPossibleCreatures(EnumCreatureType type, BlockPos pos) {
        return world.getBiome(pos).getSpawnableList(type);
    }

    @Nullable
    @Override
    public BlockPos getNearestStructurePos(World world, String name, BlockPos pos, boolean unexplored) {
        return MapGenFFDAncientCity.matches(name) ? MapGenFFDAncientCity.locate(world, pos, unexplored) : null;
    }

    @Override
    public boolean generateStructures(Chunk chunk, int chunkX, int chunkZ) {
        return false;
    }

    @Override
    public void recreateStructures(Chunk chunk, int chunkX, int chunkZ) { }

    @Override
    public boolean isInsideStructure(World world, String name, BlockPos pos) {
        return MapGenFFDAncientCity.matches(name) && MapGenFFDAncientCity.inside(world, pos);
    }
}
