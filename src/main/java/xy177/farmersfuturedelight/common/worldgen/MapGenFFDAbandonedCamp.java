package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureStart;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.IntBinaryOperator;

final class MapGenFFDAbandonedCamp extends FFDSpacedStructure {
    private static final String NAME = FFDStructureQueries.CAMP;
    private static final String ID = "abandoned_camp";
    private static final int SPACING = 37;
    private static final int SEPARATION = 8;
    private static final int SALT = 91231127;
    private static final String[] VARIANTS = {
        "bamboo_jungle", "birch_forest", "cherry_grove", "dappled_forest", "flower_forest", "forest",
        "meadow", "old_growth_birch_forest", "old_growth_pine_taiga", "old_growth_spruce_taiga",
        "pale_garden", "savanna", "snowy_taiga", "sparse_jungle", "swamp", "taiga", "windswept_forest", "wooded_badlands"
    };
    private static final Map<World, MapGenFFDAbandonedCamp> GENERATORS = new WeakHashMap<>();

    static int referenceRadius(WorldServer world) {
        int radius = 0;
        for (String variant : VARIANTS) {
            ResourceLocation pool = new ResourceLocation("minecraft", ID + "/tent/" + variant);
            radius = Math.max(radius, FFDJigsawPlacement.referenceRadius(world, pool, null, FFDJigsawStructureStart.PROJECTED_MAX_DISTANCE));
        }
        return radius;
    }

    MapGenFFDAbandonedCamp() {
        super(SPACING, SEPARATION, SALT);
        structureMap = FFDStructureStarts.index(structureMap, true);
        range = 6;
    }

    static String variantFor(Biome biome) {
        ResourceLocation id = biome.getRegistryName();
        if (id == null) return "";
        String namespace = id.getResourceDomain();
        String path = id.getResourcePath();
        if ("minecraft".equals(namespace)) {
            switch (path) {
                case "birch_forest_hills": return "birch_forest";
                case "forest_hills": return "forest";
                case "mutated_birch_forest":
                case "mutated_birch_forest_hills": return "old_growth_birch_forest";
                case "redwood_taiga":
                case "redwood_taiga_hills": return "old_growth_pine_taiga";
                case "mutated_redwood_taiga":
                case "mutated_redwood_taiga_hills": return "old_growth_spruce_taiga";
                case "cold_taiga":
                case "taiga_cold":
                case "taiga_cold_hills":
                case "mutated_taiga_cold": return "snowy_taiga";
                case "jungle_edge":
                case "mutated_jungle_edge": return "sparse_jungle";
                case "swampland":
                case "mutated_swampland": return "swamp";
                case "taiga_hills":
                case "mutated_taiga": return "taiga";
                case "extreme_hills_with_trees":
                case "mutated_extreme_hills_with_trees": return "windswept_forest";
                case "mesa_rock":
                case "mutated_mesa_rock": return "wooded_badlands";
                case "mutated_forest": return "flower_forest";
                case "savanna_rock":
                case "mutated_savanna":
                case "mutated_savanna_rock": return "savanna";
                default: break;
            }
        } else if (!FarmerFutureDelight.MODID.equals(namespace)) return "";
        return isVariant(path) ? path : "";
    }

    static boolean isVariant(String name) {
        for (String variant : VARIANTS) if (variant.equals(name)) return true;
        return false;
    }

    @Nullable
    public static String requestedVariant(String name) {
        if (NAME.equals(name)) return "";
        String path = name.startsWith("#") ? name.substring(1) : name;
        if (path.startsWith("minecraft:") || path.startsWith(FarmerFutureDelight.MODID + ":")) {
            path = path.substring(path.indexOf(':') + 1);
        }
        if (ID.equalsIgnoreCase(path)) return "";
        if (!path.regionMatches(true, 0, ID + "_", 0, ID.length() + 1)) return null;
        int offset = ID.length() + 1;
        for (String variant : VARIANTS) {
            if (path.length() == offset + variant.length() && path.regionMatches(true, offset, variant, 0, variant.length())) {
                return variant;
            }
        }
        return null;
    }

    static boolean matches(String name) {
        return requestedVariant(name) != null;
    }

    static String[] locateNames() {
        String[] names = new String[VARIANTS.length + 1];
        names[0] = ID;
        for (int i = 0; i < VARIANTS.length; i++) names[i + 1] = ID + '_' + VARIANTS[i];
        return names;
    }

    public static MapGenFFDAbandonedCamp generator(World world) {
        return FFDConfig.isContentEnabled(ID) && FFDModernStructures.supported(world) && !FFDStructureTerrain.isSampling()
                ? GENERATORS.computeIfAbsent(world, ignored -> new MapGenFFDAbandonedCamp()) : null;
    }

    static void unload(World world) {
        GENERATORS.remove(world);
    }

    static void populate(World world, int chunkX, int chunkZ) {
        if (FFDStructureQueries.binding(world, NAME) != null) return;
        MapGenFFDAbandonedCamp generator = generator(world);
        if (generator == null) return;
        generator.generate(world, chunkX, chunkZ, null);
        generator.populateStarts(world, chunkX, chunkZ);
    }

    static int addTerrain(World world, int chunkX, int chunkZ, FFDStructureBeard.Builder builder) {
        if (FFDStructureQueries.binding(world, NAME) != null) return -1;
        MapGenFFDAbandonedCamp generator = generator(world);
        if (generator == null) return -1;
        generator.generate(world, chunkX, chunkZ, null);
        FFDStructureStarts.addTerrain(generator.structureMap, chunkX, chunkZ, generator.range, true,
                builder, FFDStructureBeard.Adjustment.THIN);
        return generator.range;
    }

    @Nullable
    static BlockPos locate(World world, String name, BlockPos origin, boolean unexplored, int radius) {
        return locate(world, name, origin, unexplored, radius, false);
    }

    @Nullable
    static BlockPos locate(World world, String name, BlockPos origin, boolean unexplored, int radius, boolean explorationMap) {
        String variant = requestedVariant(name);
        if (variant == null) return null;
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(world, NAME);
        if (index != null) return index.locate(NAME, variant, origin, unexplored, radius, explorationMap);
        MapGenFFDAbandonedCamp generator = generator(world);
        return generator == null ? null : generator.search(world, origin, variant, unexplored, radius, explorationMap);
    }

    static boolean inside(World world, String name, BlockPos pos) {
        String variant = requestedVariant(name);
        if (variant == null) return false;
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(world, NAME);
        if (index != null) return index.inside(NAME, variant, pos, false);
        MapGenFFDAbandonedCamp generator = generator(world);
        if (generator == null) return false;
        generator.generate(world, pos.getX() >> 4, pos.getZ() >> 4, null);
        StructureStart start = generator.getStructureAt(pos);
        return start != null && (variant.isEmpty() || variant.equals(generator.biomeVariant(
                start.getChunkPosX(), start.getChunkPosZ())));
    }

    @Override
    public String getStructureName() {
        return NAME;
    }

    @Override
    public BlockPos getNearestStructurePos(@Nonnull World world, @Nonnull BlockPos origin, boolean unexplored) {
        return find(world, origin, "", unexplored, 100);
    }

    @Nullable
    public BlockPos find(World world, BlockPos origin, String variant, boolean unexplored, int radius) {
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(world, NAME);
        if (index != null) return index.locate(NAME, variant, origin, unexplored, radius);
        return search(world, origin, variant, unexplored, radius, false);
    }

    @Nullable
    private BlockPos search(World world, BlockPos origin, String variant, boolean unexplored, int radius, boolean explorationMap) {
        int regionX = Math.floorDiv(origin.getX() >> 4, SPACING);
        int regionZ = Math.floorDiv(origin.getZ() >> 4, SPACING);
        this.world = world;
        FFDStructureMapReferences references = explorationMap && unexplored ? FFDStructureMapReferences.get(world) : null;
        for (int ring = 0; ring <= radius; ring++) {
            BlockPos closest = null;
            StructureStart selected = null;
            for (int z = -ring; z <= ring; z++) {
                int step = Math.abs(z) == ring ? 1 : ring * 2;
                for (int x = -ring; x <= ring; x += step) {
                    long candidate = regionCandidate(world.getSeed(), regionX + x, regionZ + z);
                    int candidateX = (int) candidate;
                    int candidateZ = (int) (candidate >> 32);
                    String biome = biomeVariant(candidateX, candidateZ);
                    if (biome.isEmpty() || !variant.isEmpty() && !variant.equals(biome)
                            || references != null && references.contains(NAME, candidateX, candidateZ)
                            || unexplored && !explorationMap && world.isChunkGeneratedAt(candidateX, candidateZ)) continue;
                    generate(world, candidateX, candidateZ, null);
                    StructureStart start = structureMap.get(candidate);
                    if (start == null || !start.isSizeableStructure()) continue;
                    StructureBoundingBox root = start.getComponents().get(0).getBoundingBox();
                    BlockPos position = new BlockPos((root.minX + root.maxX) >> 1, root.minY,
                            (root.minZ + root.maxZ) >> 1);
                    if (closest == null || position.distanceSq(origin) < closest.distanceSq(origin)) {
                        closest = position;
                        selected = start;
                    }
                }
            }
            if (closest != null) {
                if (references != null) references.claim(NAME, selected);
                return closest;
            }
        }
        return null;
    }

    public String biomeVariant(int chunkX, int chunkZ) {
        return variantFor(world.getBiomeProvider().getBiome(new BlockPos(chunkX * 16 + 8, 0, chunkZ * 16 + 8)));
    }

    @Override
    public boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
        return isRegionCandidate(chunkX, chunkZ) && !biomeVariant(chunkX, chunkZ).isEmpty();
    }

    @Override
    protected StructureStart getStructureStart(int chunkX, int chunkZ) {
        WorldServer server = (WorldServer) world;
        IntBinaryOperator heights = FFDStructureTerrain.heights(server);
        if (heights == null) return new FFDJigsawStructureStart();
        ResourceLocation pool = new ResourceLocation("minecraft", ID + "/tent/" + biomeVariant(chunkX, chunkZ));
        return new FFDJigsawStructureStart(server, rand, chunkX, chunkZ, pool, 2, NAME, heights, false);
    }
}
