package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.init.Biomes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.ChunkGeneratorFlat;
import net.minecraft.world.gen.FlatGeneratorInfo;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.structure.MapGenVillage;
import net.minecraft.world.gen.structure.StructureStart;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.common.registry.FFDVillagerTypes;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeProvider;

import javax.annotation.Nonnull;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.IntBinaryOperator;

public final class FFDModernVillageGenerator extends MapGenVillage {
    private static final int SEPARATION = 8;
    private static final int SALT = 10387312;
    private int placementSpacing;
    private boolean spacingInitialized;

    public FFDModernVillageGenerator() {
        structureMap = FFDStructureStarts.index(structureMap, false);
        placementSpacing = Math.max(SEPARATION + 1, FFDConfig.modernVillageSpacing);
    }

    FFDModernVillageGenerator(Map<String, String> settings) {
        structureMap = FFDStructureStarts.index(structureMap, false);
        placementSpacing = settings != null && settings.containsKey("distance")
                ? MathHelper.getInt(settings.get("distance"), FFDConfig.modernVillageSpacing, SEPARATION + 1)
                : Math.max(SEPARATION + 1, FFDConfig.modernVillageSpacing);
        spacingInitialized = true;
    }

    static int referenceRadius(WorldServer world) {
        int radius = 0;
        for (String variant : new String[]{"desert", "savanna", "taiga", "snowy", "plains"}) {
            ResourceLocation pool = new ResourceLocation(FarmerFutureDelight.MODID, "village/" + variant + "/town_centers");
            radius = Math.max(radius, FFDJigsawPlacement.referenceRadius(world, pool, null, FFDJigsawStructureStart.PROJECTED_MAX_DISTANCE));
        }
        return radius;
    }

    @Override
    public void generate(@Nonnull World level, int x, int z, @Nonnull ChunkPrimer primer) {
        if (FFDStructureQueries.binding(level, FFDStructureQueries.VILLAGE) != null) {
            world = level;
            return;
        }
        super.generate(level, x, z, primer);
    }

    @Override
    public boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
        int spacing = spacing();
        int originalX = chunkX;
        int originalZ = chunkZ;
        if (chunkX < 0) {
            chunkX -= spacing - 1;
        }
        if (chunkZ < 0) {
            chunkZ -= spacing - 1;
        }
        int regionX = chunkX / spacing;
        int regionZ = chunkZ / spacing;
        Random random = world.setRandomSeed(regionX, regionZ, SALT);
        int candidateX = regionX * spacing + random.nextInt(spacing - SEPARATION);
        int candidateZ = regionZ * spacing + random.nextInt(spacing - SEPARATION);
        if (originalX != candidateX || originalZ != candidateZ) {
            return false;
        }
        return isVillageBiome(originalX * 16 + 8, originalZ * 16 + 8);
    }

    public boolean isVillageBiome(int blockX, int blockZ) {
        BiomeProvider provider = world.getBiomeProvider();
        if (provider instanceof FFDModernBiomeProvider) {
            Biome biome = provider.getBiome(new BlockPos(blockX, 0, blockZ));
            ResourceLocation identifier = biome.getRegistryName();
            if (identifier != null && "minecraft".equals(identifier.getResourceDomain())) {
                switch (((FFDModernBiomeProvider) provider).resolver().sampleFuzzy(blockX, blockZ).biome) {
                    case PLAINS:
                    case MEADOW:
                    case DESERT:
                    case SAVANNA:
                    case SNOWY_PLAINS:
                    case TAIGA: return true;
                    default: return false;
                }
            }
        }
        return provider.areBiomesViable(blockX, blockZ, 0, villageBiomes());
    }

    @Override
    public boolean generateStructure(@Nonnull World level, @Nonnull Random random, @Nonnull ChunkPos pos) {
        return FFDStructureQueries.binding(level, FFDStructureQueries.VILLAGE) == null
                && super.generateStructure(level, random, pos);
    }

    @Override
    public BlockPos getNearestStructurePos(@Nonnull World worldIn, @Nonnull BlockPos pos, boolean findUnexplored) {
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(worldIn, FFDStructureQueries.VILLAGE);
        if (index != null) return index.locate(FFDStructureQueries.VILLAGE, "", pos, findUnexplored, 100);
        this.world = worldIn;
        return findNearestStructurePosBySpacing(worldIn, this, pos, spacing(), SEPARATION,
                SALT, false, 100, findUnexplored);
    }

    @Override
    public boolean isInsideStructure(@Nonnull BlockPos pos) {
        FFDStructureQueries.Binding index = world == null ? null : FFDStructureQueries.binding(world, FFDStructureQueries.VILLAGE);
        return index == null ? super.isInsideStructure(pos) : index.inside(FFDStructureQueries.VILLAGE, "", pos, false);
    }

    @Override
    public boolean isPositionInStructure(@Nonnull World level, @Nonnull BlockPos pos) {
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(level, FFDStructureQueries.VILLAGE);
        return index == null ? super.isPositionInStructure(level, pos) : index.inside(FFDStructureQueries.VILLAGE, "", pos, true);
    }

    @Override
    protected StructureStart getStructureStart(int chunkX, int chunkZ) {
        if (world instanceof WorldServer) {
            IntBinaryOperator heights = FFDStructureTerrain.heights((WorldServer) world);
            if (heights != null) {
                String type = FFDVillagerTypes.byBiome(world.getBiomeProvider().getBiome(
                        new BlockPos(chunkX * 16 + 8, 0, chunkZ * 16 + 8)));
                if ("snow".equals(type)) type = "snowy";
                if (!"desert".equals(type) && !"savanna".equals(type) && !"taiga".equals(type) && !"snowy".equals(type)) type = "plains";
                return new FFDJigsawStructureStart((WorldServer) world, rand, chunkX, chunkZ,
                        new ResourceLocation(FarmerFutureDelight.MODID, "village/" + type + "/town_centers"),
                        6, getStructureName(), heights, true);
            }
        }
        return new MapGenVillage.Start(world, rand, chunkX, chunkZ, 0);
    }

    FFDStructurePlans.Rule layout(WorldServer level, int distance) {
        world = level;
        return new FFDStructurePlans.Rule(getStructureName(), range, distance, distance - SEPARATION, SALT,
                false, FFDStructureBeard.Adjustment.THIN,
                (plans, x, z) -> isVillageBiome((x << 4) + 8, (z << 4) + 8), (x, z, seed) -> {
                    rand.setSeed(seed);
                    rand.nextInt();
                    StructureStart start = getStructureStart(x, z);
                    if (!(start instanceof FFDJigsawStructureStart)) {
                        throw new IllegalStateException("Village terrain heights unavailable");
                    }
                    return (FFDJigsawStructureStart) start;
                });
    }

    public int spacing() {
        if (!spacingInitialized && world instanceof WorldServer) {
            IChunkGenerator generator = FFDStructureTerrain.generator((WorldServer) world);
            if (generator instanceof ChunkGeneratorFlat) {
                FlatGeneratorInfo settings = ((ChunkGeneratorFlat) generator).flatWorldGenInfo;
                Map<String, String> village = settings.getWorldFeatures().get("village");
                if (village != null && village.containsKey("distance")) {
                    placementSpacing = MathHelper.getInt(village.get("distance"), placementSpacing, SEPARATION + 1);
                }
            }
            spacingInitialized = true;
        }
        return placementSpacing;
    }

    int addTerrain(int chunkX, int chunkZ, FFDStructureBeard.Builder builder) {
        FFDStructureStarts.addTerrain(structureMap, chunkX, chunkZ, range, false,
                builder, FFDStructureBeard.Adjustment.THIN);
        return range;
    }

    static boolean hasPlacementInRange(long seed, int chunkX, int chunkZ, int radius) {
        int distance = Math.max(SEPARATION + 1, FFDConfig.modernVillageSpacing);
        int minX = chunkX - radius;
        int maxX = chunkX + radius;
        int minZ = chunkZ - radius;
        int maxZ = chunkZ + radius;
        int firstZ = Math.floorDiv(minZ, distance);
        int lastZ = Math.floorDiv(maxZ, distance);
        int lastX = Math.floorDiv(maxX, distance);
        for (int regionX = Math.floorDiv(minX, distance); regionX <= lastX; regionX++) {
            for (int regionZ = firstZ; regionZ <= lastZ; regionZ++) {
                long candidate = FFDSpacedStructure.placement(seed, regionX, regionZ, distance, distance - SEPARATION, SALT);
                int x = (int) candidate;
                int z = (int) (candidate >> 32);
                if (x >= minX && x <= maxX && z >= minZ && z <= maxZ) return true;
            }
        }
        return false;
    }

    public static List<Biome> villageBiomes() {
        List<Biome> biomes = new ObjectArrayList<>(VILLAGE_SPAWN_BIOMES.size() + 1);
        biomes.addAll(VILLAGE_SPAWN_BIOMES);
        if (!biomes.contains(FFDBiomes.MEADOW)) biomes.add(FFDBiomes.MEADOW);
        if (!biomes.contains(Biomes.ICE_PLAINS)) biomes.add(Biomes.ICE_PLAINS);
        return biomes;
    }
}
