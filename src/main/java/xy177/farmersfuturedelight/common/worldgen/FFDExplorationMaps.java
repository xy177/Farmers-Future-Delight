package xy177.farmersfuturedelight.common.worldgen;

import com.google.gson.JsonObject;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import net.minecraft.world.gen.ChunkGeneratorFlat;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.MapGenBase;
import net.minecraft.world.gen.structure.MapGenScatteredFeature;
import net.minecraft.world.gen.structure.MapGenMineshaft;
import net.minecraft.world.gen.structure.MapGenStructure;
import net.minecraft.world.gen.structure.MapGenVillage;
import net.minecraft.world.gen.structure.StructureOceanMonument;
import net.minecraft.world.gen.structure.StructureStart;
import net.minecraft.world.gen.structure.WoodlandMansion;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDVillagerTypes;

public final class FFDExplorationMaps {
    private FFDExplorationMaps() {
    }

    @Nullable
    public static BlockPos find(WorldServer world, BlockPos origin, JsonObject rule) {
        int radius = rule.has("search_radius") ? rule.get("search_radius").getAsInt() : 50;
        boolean skip = !rule.has("skip_existing_chunks") || rule.get("skip_existing_chunks").getAsBoolean();
        String destination = rule.get("destination").getAsString();
        if (radius < 0 || radius > 100 || !world.getWorldInfo().isMapFeaturesEnabled()) return null;
        String campPrefix = "#minecraft:on_abandoned_camp_";
        if (destination.startsWith(campPrefix)) {
            return MapGenFFDAbandonedCamp.locate(world, "abandoned_camp_"
                    + destination.substring(campPrefix.length()), origin, skip, radius, true);
        }
        if ("#minecraft:on_ancient_city_maps".equals(destination)) {
            return MapGenFFDAncientCity.locate(world, origin, skip, radius);
        }
        if ("#minecraft:on_buried_trial_chambers_maps".equals(destination)) {
            return MapGenFFDTrialChambers.locate(world, origin, skip, radius, true);
        }
        if ("#minecraft:on_ocean_ruin_warm_maps".equals(destination)) {
            return MapGenFFDOceanRuin.locate(world, origin, skip, MapGenFFDOceanRuin.Climate.WARM, radius);
        }
        String villageType = villageType(destination);
        String variant = "";
        String managed;
        switch (destination) {
            case "#minecraft:on_mineshaft_maps": managed = "Mineshaft"; break;
            case "#minecraft:on_woodland_mansion_maps": managed = "Mansion"; break;
            case "#minecraft:on_ocean_monument_maps": managed = "Monument"; break;
            case "#minecraft:on_swamp_hut_maps": managed = "Temple"; variant = "swamp"; break;
            case "#minecraft:on_jungle_pyramid_maps": managed = "Temple"; variant = "jungle"; break;
            case "#minecraft:on_desert_pyramid_maps": managed = "Temple"; variant = "desert"; break;
            default:
                if (villageType == null) return null;
                managed = FFDStructureQueries.VILLAGE;
                variant = villageType;
        }
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(world, managed);
        if (index != null) return index.locate(managed, variant, origin, skip, radius, true);
        IChunkGenerator generator = world.getChunkProvider().chunkGenerator;
        ChunkGeneratorOverworld overworld;
        Map<String, MapGenStructure> flat;
        if (generator instanceof ChunkGeneratorOverworld) {
            overworld = (ChunkGeneratorOverworld) generator;
            if (!overworld.mapFeaturesEnabled) return null;
            flat = null;
        } else if (generator.getClass() == ChunkGeneratorFlat.class) {
            overworld = null;
            flat = ((ChunkGeneratorFlat) generator).structureGenerators;
        } else return null;
        if ("#minecraft:on_mineshaft_maps".equals(destination)) {
            MapGenStructure selected = overworld == null ? flat.get("Mineshaft") : overworld.mineshaftGenerator;
            return selected instanceof MapGenMineshaft ? selected.getNearestStructurePos(world, origin, skip) : null;
        }
        if ("#minecraft:on_woodland_mansion_maps".equals(destination)) {
            MapGenStructure selected = overworld == null ? flat.get("Mansion") : overworld.woodlandMansionGenerator;
            WoodlandMansion mansion = selected instanceof WoodlandMansion ? (WoodlandMansion) selected : null;
            if (mansion == null || mansion.getClass() != WoodlandMansion.class) return null;
            return lookup(world, origin, mansion, 80, 20, 10387319, true, radius, skip, null);
        }
        if ("#minecraft:on_ocean_monument_maps".equals(destination)) {
            MapGenStructure selected = overworld == null ? flat.get("Monument") : overworld.oceanMonumentGenerator;
            StructureOceanMonument monument = selected instanceof StructureOceanMonument ? (StructureOceanMonument) selected : null;
            if (monument == null || monument.getClass() != StructureOceanMonument.class) return null;
            return lookup(world, origin, monument, monument.spacing, monument.separation,
                    10387313, true, radius, skip, null);
        }
        if ("#minecraft:on_swamp_hut_maps".equals(destination) || "#minecraft:on_jungle_pyramid_maps".equals(destination)
                || "#minecraft:on_desert_pyramid_maps".equals(destination)) {
            MapGenStructure selected = overworld == null ? flat.get("Temple") : overworld.scatteredFeatureGenerator;
            MapGenScatteredFeature temple = selected instanceof MapGenScatteredFeature ? (MapGenScatteredFeature) selected : null;
            if (temple == null || temple.getClass() != MapGenScatteredFeature.class
                    && temple.getClass() != FFDModernScatteredFeatureGenerator.class) return null;
            return lookup(world, origin, temple, temple.maxDistanceBetweenScatteredFeatures,
                    8, 14357617, false, radius, skip, variant);
        }
        if (villageType != null) {
            MapGenStructure selected = overworld == null ? flat.get("Village") : overworld.villageGenerator;
            MapGenVillage village = selected instanceof MapGenVillage ? (MapGenVillage) selected : null;
            if (village == null || village.getClass() != MapGenVillage.class
                    && village.getClass() != FFDModernVillageGenerator.class) return null;
            int spacing = village.getClass() == FFDModernVillageGenerator.class
                    ? Math.max(9, FFDConfig.modernVillageSpacing) : village.distance;
            return lookup(world, origin, village, spacing, 8, 10387312, false, radius, skip, villageType);
        }
        return null;
    }

    @Nullable
    private static String villageType(String destination) {
        String prefix = "#minecraft:on_", suffix = "_village_maps";
        if (!destination.startsWith(prefix) || !destination.endsWith(suffix)
                || destination.length() <= prefix.length() + suffix.length()) return null;
        String type = destination.substring(prefix.length(), destination.length() - suffix.length());
        switch (type) {
            case "plains": case "desert": case "savanna": case "taiga": case "snow": return type;
            case "snowy": return "snow";
            default: return null;
        }
    }

    @Nullable
    public static BlockPos lookup(WorldServer world, BlockPos origin, MapGenStructure structure,
                                    int spacing, int separation, int salt, boolean triangular,
                                    int radius, boolean skip, @Nullable String type) {
        String name = structure.getStructureName();
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(world, name);
        if (index != null) return index.locate(name, type == null ? "" : type, origin, skip, radius, true);
        if (spacing <= separation || separation < 0) return null;
        Lookup lookup = new Lookup(world, structure, type, skip);
        return lookup.find(origin, spacing, separation, salt, triangular, radius);
    }

    private static final class Lookup extends MapGenStructure {
        private final MapGenStructure source;
        private final String type;
        private final FFDStructureMapReferences references;

        private Lookup(World world, MapGenStructure source, @Nullable String type, boolean skip) {
            this.world = world;
            this.source = source;
            this.type = type;
            this.references = skip ? FFDStructureMapReferences.get(world) : null;
            source.world = world;
            this.rand = source.rand;
        }

        public BlockPos find(BlockPos origin, int spacing, int separation, int salt,
                              boolean triangular, int radius) {
            try {
                source.initializeStructureData(world);
                if (references != null) {
                    for (StructureStart start : source.structureMap.values()) {
                        if (start.isSizeableStructure() && start.getBoundingBox().isVecInside(origin)
                                && matches(start.getChunkPosX(), start.getChunkPosZ()))
                            references.claim(source.getStructureName(), start);
                    }
                }
            } catch (Throwable exception) {
                throw new IllegalStateException("Cannot load exploration-map structure starts", exception);
            }
            BlockPos result = findNearestStructurePosBySpacing(world, this, origin, spacing, separation,
                    salt, triangular, radius, false);
            if (result != null && references != null) {
                references.claim(source.getStructureName(),
                        source.structureMap.get(ChunkPos.asLong(result.getX() >> 4, result.getZ() >> 4)));
            }
            return result;
        }

        public boolean matches(int chunkX, int chunkZ) {
            return type == null || type.equals(FFDVillagerTypes.byBiome(world.getBiomeProvider().getBiome(
                    new BlockPos(chunkX * 16 + 8, 0, chunkZ * 16 + 8))));
        }

        @Override
        public boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
            if (!matches(chunkX, chunkZ) || references != null && references.contains(source.getStructureName(), chunkX, chunkZ))
                return false;
            try {
                MapGenBase.setupChunkSeed(world.getSeed(), rand, chunkX, chunkZ);
                rand.nextInt();
                if (!source.canSpawnStructureAtCoords(chunkX, chunkZ)) return false;
                MapGenBase.setupChunkSeed(world.getSeed(), rand, chunkX, chunkZ);
                source.recursiveGenerate(world, chunkX, chunkZ, chunkX, chunkZ, null);
            } catch (Throwable exception) {
                throw new IllegalStateException("Cannot query structure candidate", exception);
            }
            StructureStart start = source.structureMap.get(ChunkPos.asLong(chunkX, chunkZ));
            return start != null && start.isSizeableStructure();
        }

        @Override
        public String getStructureName() {
            return source.getStructureName();
        }

        @Override
        public BlockPos getNearestStructurePos(World world, BlockPos origin, boolean unexplored) {
            throw new UnsupportedOperationException();
        }

        @Override
        protected StructureStart getStructureStart(int chunkX, int chunkZ) {
            throw new UnsupportedOperationException();
        }
    }
}
