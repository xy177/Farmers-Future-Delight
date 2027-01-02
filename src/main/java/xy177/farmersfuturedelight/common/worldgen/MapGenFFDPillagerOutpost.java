package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.init.Biomes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.structure.StructureStart;
import net.minecraftforge.common.BiomeDictionary;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;

import javax.annotation.Nonnull;
import java.util.Random;
import java.util.function.IntBinaryOperator;

public final class MapGenFFDPillagerOutpost extends FFDSpacedStructure {
    private static final ResourceLocation START_POOL = new ResourceLocation(FarmerFutureDelight.MODID, "pillager_outpost/base_plates");
    private static final int SPACING = 32;
    private static final int SEPARATION = 8;
    private static final int SALT = 165745296;

    static int referenceRadius(WorldServer world) {
        return FFDJigsawPlacement.referenceRadius(world, START_POOL, null, FFDJigsawStructureStart.PROJECTED_MAX_DISTANCE);
    }

    public MapGenFFDPillagerOutpost() {
        super(SPACING, SEPARATION, SALT);
        structureMap = FFDStructureStarts.index(structureMap, false);
    }

    @Override
    public String getStructureName() {
        return "FFDPillagerOutpost";
    }

    @Override
    public boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
        if (!isRegionCandidate(chunkX, chunkZ)) return false;
        Random frequency = new Random((long) ((chunkX >> 4) ^ (chunkZ >> 4) << 4) ^ world.getSeed());
        frequency.nextInt();
        if (frequency.nextInt(5) != 0) return false;
        if (FFDModernVillageGenerator.hasPlacementInRange(world.getSeed(), chunkX, chunkZ, 10)) return false;
        Biome biome = world.getBiomeProvider().getBiome(new BlockPos(chunkX * 16 + 8, 0, chunkZ * 16 + 8));
        return biome == Biomes.DESERT || biome == Biomes.PLAINS || biome == Biomes.SAVANNA
                || biome == Biomes.ICE_PLAINS || biome == Biomes.TAIGA || biome == FFDBiomes.GROVE
                || biome == FFDBiomes.MEADOW || BiomeDictionary.hasType(biome, BiomeDictionary.Type.MOUNTAIN);
    }

    @Override
    protected StructureStart getStructureStart(int chunkX, int chunkZ) {
        WorldServer server = (WorldServer) world;
        IntBinaryOperator heights = FFDStructureTerrain.heights(server);
        if (heights == null) throw new IllegalArgumentException("Unsupported outpost terrain generator");
        return new FFDJigsawStructureStart(server, rand, chunkX, chunkZ,
            START_POOL,
                7, getStructureName(), heights, false);
    }

    @Override
    public BlockPos getNearestStructurePos(@Nonnull World level, @Nonnull BlockPos position, boolean unexplored) {
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(level, FFDStructureQueries.OUTPOST);
        if (index != null) return index.locate(FFDStructureQueries.OUTPOST, "", position, unexplored, 100);
        world = level;
        return findNearestStructurePosBySpacing(level, this, position, SPACING, SEPARATION, SALT, false, 100, unexplored);
    }

    int addTerrain(int chunkX, int chunkZ, FFDStructureBeard.Builder builder) {
        FFDStructureStarts.addTerrain(structureMap, chunkX, chunkZ, range, false,
                builder, FFDStructureBeard.Adjustment.THIN);
        return range;
    }
}
