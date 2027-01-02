package xy177.farmersfuturedelight.common.world.nether;

import net.minecraft.block.BlockFalling;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.structure.MapGenNetherBridge;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.InitMapGenEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.event.terraingen.TerrainGen;
import xy177.farmersfuturedelight.common.world.biome.FFDChunkBiomes;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.common.worldgen.FFDNetherStructures;
import xy177.farmersfuturedelight.common.worldgen.FFDStructureBeard;
import xy177.farmersfuturedelight.common.worldgen.FFDStructureQueries;
import xy177.farmersfuturedelight.common.worldgen.MapGenFFDRuinedPortal;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

public final class ChunkGeneratorNether implements IChunkGenerator {
    private final World world;
    private final long seed;
    private final boolean structures;
    private final NetherBiomeSource biomes;
    private final MapGenNetherBridge fortress;
    private final NetherSurface surface;
    private final NetherCarvers carvers;
    private final NetherDecoration decoration;
    private final NetherFossils fossils;

    public ChunkGeneratorNether(World world, boolean structures, long seed, NetherBiomeSource biomes) {
        this.world = world;
        this.structures = structures;
        this.seed = seed;
        this.biomes = biomes;
        surface = new NetherSurface(seed, biomes);
        carvers = new NetherCarvers(seed);
        decoration = new NetherDecoration(world, biomes, false);
        fossils = new NetherFossils(seed, biomes);
        fortress = (MapGenNetherBridge) TerrainGen.getModdedMapGen(
            FFDNetherStructures.fortress(), InitMapGenEvent.EventType.NETHER_BRIDGE);
        world.setSeaLevel(NetherGeneration.SEA_LEVEL);
    }

    public void visitBaseMaterials(WorldServer owner, Consumer<IBlockState> output) {
        checkMaterialOwner(owner);
        output.accept(Blocks.NETHERRACK.getDefaultState());
        output.accept(Blocks.LAVA.getDefaultState());
        output.accept(Blocks.BEDROCK.getDefaultState());
        surface.visitMaterials(output);
        if (structures) fossils.visitMaterials(output);
    }

    public void visitDecorationMaterials(WorldServer owner, Consumer<IBlockState> output, Consumer<String> unresolved) {
        checkMaterialOwner(owner);
        decoration.visitMaterials(output, unresolved);
    }

    private void checkMaterialOwner(WorldServer owner) {
        if (world != owner || !owner.isCallingFromMinecraftThread()) {
            throw new IllegalArgumentException("Nether materials require their world thread");
        }
    }

    @Override
    public Chunk generateChunk(int chunkX, int chunkZ) {
        ChunkPrimer primer = new ChunkPrimer();
        List<NetherFossils.Fossil> fossilPieces = structures ? fossils.prepare(chunkX, chunkZ) : Collections.emptyList();
        FFDStructureBeard fossilTerrain = NetherFossils.terrain(fossilPieces, chunkX, chunkZ);
        float[] density = biomes.noise().lattice(chunkX, chunkZ);
        float[] column = new float[128];
        for (int localZ = 0; localZ < 16; localZ++) {
            for (int localX = 0; localX < 16; localX++) {
                NetherNoise.column(density, localX, localZ, column);
                if (!fossilTerrain.isEmpty()) {
                    for (int blockY = 0; blockY < column.length; blockY++) {
                        column[blockY] += fossilTerrain.sample(chunkX * 16 + localX, blockY, chunkZ * 16 + localZ);
                    }
                }
                for (int blockY = 0; blockY < 128; blockY++) {
                    IBlockState state = column[blockY] > 0 ? Blocks.NETHERRACK.getDefaultState()
                            : blockY < 32 ? Blocks.LAVA.getDefaultState() : Blocks.AIR.getDefaultState();
                    if (state.getBlock() != Blocks.AIR) primer.setBlockState(localX, blockY, localZ, state);
                }
            }
        }
        surface.apply(primer, chunkX, chunkZ);
        carvers.apply(primer, chunkX, chunkZ);
        NetherFossils.apply(fossilPieces, primer, chunkX, chunkZ);
        if (standaloneFortress()) fortress.generate(world, chunkX, chunkZ, primer);
        if (structures) FFDNetherStructures.prepare(world, chunkX, chunkZ);
        Chunk chunk = new Chunk(world, primer, chunkX, chunkZ);
        FFDChunkBiomes.setIds(chunk, index -> {
            int x = (chunkX << 4) + (index & 15);
            int z = (chunkZ << 4) + (index >> 4);
            return Biome.getIdForBiome(NetherBiomeSource.legacy(biomes.get(x, 64, z)));
        });
        FFDVerticalBiomeManager.put(world, chunkX, chunkZ, biomes.sampleChunk(chunkX, chunkZ));
        chunk.generateSkylightMap();
        NetherChunkLighting.initialize(chunk);
        return chunk;
    }

    @Override
    public void populate(int chunkX, int chunkZ) {
        Random random = decorationRandom(chunkX, chunkZ);
        boolean previous = BlockFalling.fallInstantly;
        BlockFalling.fallInstantly = true;
        try {
            MinecraftForge.EVENT_BUS.post(new PopulateChunkEvent.Pre(this, world, random, chunkX, chunkZ, false));
            if (standaloneFortress()) fortress.generateStructure(world, random, new ChunkPos(chunkX, chunkZ));
            if (structures) FFDNetherStructures.populate(world, chunkX, chunkZ, random);
            if (structures) MapGenFFDRuinedPortal.generate(world, chunkX, chunkZ);
            ChunkPos chunkPos = new ChunkPos(chunkX, chunkZ);
            MinecraftForge.EVENT_BUS.post(new DecorateBiomeEvent.Pre(world, random, chunkPos));
            decoration.generate(chunkX, chunkZ);
            MinecraftForge.EVENT_BUS.post(new DecorateBiomeEvent.Post(world, random, chunkPos));
            MinecraftForge.EVENT_BUS.post(new PopulateChunkEvent.Post(this, world, random, chunkX, chunkZ, false));
        } finally {
            BlockFalling.fallInstantly = previous;
        }
    }

    public Random decorationRandom(int chunkX, int chunkZ) {
        Random random = new Random(seed);
        long first = random.nextLong() | 1;
        long second = random.nextLong() | 1;
        random.setSeed((chunkX * first + chunkZ * second) ^ seed);
        return random;
    }

    private boolean standaloneFortress() {
        return structures && !FFDStructureQueries.manages(world, FFDStructureQueries.FORTRESS);
    }

    @Override
    public boolean generateStructures(@Nonnull Chunk chunk, int chunkX, int chunkZ) {
        return false;
    }

    @Override
    public void recreateStructures(@Nonnull Chunk chunk, int chunkX, int chunkZ) {
        if (structures) {
            if (standaloneFortress()) fortress.generate(world, chunkX, chunkZ, null);
            FFDNetherStructures.prepare(world, chunkX, chunkZ);
        }
    }

    @Override
    public boolean isInsideStructure(@Nonnull World world, @Nonnull String name, @Nonnull BlockPos pos) {
        if (!structures) return false;
        if (FFDStructureQueries.manages(world, name)) return FFDStructureQueries.inside(world, name, pos);
        if (MapGenFFDRuinedPortal.matches(name)) {
            return MapGenFFDRuinedPortal.inside(world, pos);
        }
        if (FFDNetherStructures.isBastion(name)) {
            return FFDNetherStructures.inside(world, pos);
        }
        return "Fortress".equals(name) && fortress.isInsideStructure(pos);
    }

    @Override
    @Nullable
    public BlockPos getNearestStructurePos(@Nonnull World world, @Nonnull String name, @Nonnull BlockPos pos, boolean unexplored) {
        if (!structures) return null;
        if (FFDStructureQueries.manages(world, name)) return FFDStructureQueries.locate(world, name, pos, unexplored, 100);
        if (MapGenFFDRuinedPortal.matches(name)) {
            return MapGenFFDRuinedPortal.locate(world, pos, unexplored);
        }
        if (FFDNetherStructures.isBastion(name)) {
            return FFDNetherStructures.locate(world, pos, unexplored);
        }
        return "Fortress".equals(name) ? fortress.getNearestStructurePos(world, pos, unexplored) : null;
    }

    @Override
    public List<Biome.SpawnListEntry> getPossibleCreatures(@Nonnull EnumCreatureType type, @Nonnull BlockPos pos) {
        if (type == EnumCreatureType.MONSTER && structures) {
            String name = FFDStructureQueries.FORTRESS;
            boolean indexed = FFDStructureQueries.manages(world, name);
            if (indexed ? FFDStructureQueries.inside(world, name, pos) : fortress.isInsideStructure(pos)) {
                return fortress.getSpawnList();
            }
            if ((indexed ? FFDStructureQueries.inside(world, name, pos, true) : fortress.isPositionInStructure(world, pos))
                    && world.getBlockState(pos.down()).getBlock() == Blocks.NETHER_BRICK) return fortress.getSpawnList();
        }
        return NetherSpawns.get(biomes.get(pos.getX(), pos.getY(), pos.getZ()), type);
    }
}
