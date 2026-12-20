package xy177.farmersfuturedelight.common.worldgen;

import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;
import java.util.function.IntBinaryOperator;
import javax.annotation.Nullable;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.structure.MapGenStructure;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureStart;
import xy177.farmersfuturedelight.FarmerFutureDelight;

final class MapGenFFDAbandonedCamp extends MapGenStructure {
    private static final String NAME = "FFDAbandonedCamp";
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
    private final Random placementRandom = new Random();

    private MapGenFFDAbandonedCamp() {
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
        for (String variant : VARIANTS) if (path.equals(variant)) return variant;
        return "";
    }

    @Nullable
    public static String requestedVariant(String name) {
        if (NAME.equals(name)) return "";
        String path = name.startsWith("#") ? name.substring(1) : name;
        if (path.startsWith("minecraft:") || path.startsWith(FarmerFutureDelight.MODID + ":")) {
            path = path.substring(path.indexOf(':') + 1);
        }
        if (ID.equalsIgnoreCase(path)) return "";
        for (String variant : VARIANTS) if ((ID + '_' + variant).equalsIgnoreCase(path)) return variant;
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
        return FFDModernStructures.supported(world) && !FFDStructureTerrain.isSampling()
                ? GENERATORS.computeIfAbsent(world, ignored -> new MapGenFFDAbandonedCamp()) : null;
    }

    static void unload(World world) {
        GENERATORS.remove(world);
    }

    static void populate(World world, int chunkX, int chunkZ) {
        MapGenFFDAbandonedCamp generator = generator(world);
        if (generator == null) return;
        generator.generate(world, chunkX, chunkZ, null);
        generator.generateStructure(world, new Random(world.getSeed() ^ (long) chunkX * 341873128712L
                ^ (long) chunkZ * 132897987541L ^ SALT), new ChunkPos(chunkX, chunkZ));
    }

    static int addTerrain(World world, int chunkX, int chunkZ, FFDStructureBeard.Builder builder) {
        MapGenFFDAbandonedCamp generator = generator(world);
        if (generator == null) return -1;
        generator.generate(world, chunkX, chunkZ, null);
        for (int z = chunkZ - generator.range; z <= chunkZ + generator.range; z++) {
            for (int x = chunkX - generator.range; x <= chunkX + generator.range; x++) {
                StructureStart start = generator.structureMap.get(ChunkPos.asLong(x, z));
                if (start instanceof FFDJigsawStructureStart) ((FFDJigsawStructureStart) start).addTerrain(builder);
            }
        }
        return generator.range;
    }

    @Nullable
    static BlockPos locate(World world, String name, BlockPos origin, boolean unexplored, int radius) {
        MapGenFFDAbandonedCamp generator = generator(world);
        String variant = requestedVariant(name);
        return generator == null || variant == null ? null : generator.find(world, origin, variant, unexplored, radius);
    }

    static boolean inside(World world, String name, BlockPos pos) {
        MapGenFFDAbandonedCamp generator = generator(world);
        String variant = requestedVariant(name);
        if (generator == null || variant == null) return false;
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
    public BlockPos getNearestStructurePos(World world, BlockPos origin, boolean unexplored) {
        return find(world, origin, "", unexplored, 100);
    }

    @Nullable
    public BlockPos find(World world, BlockPos origin, String variant, boolean unexplored, int radius) {
        int regionX = Math.floorDiv(origin.getX() >> 4, SPACING);
        int regionZ = Math.floorDiv(origin.getZ() >> 4, SPACING);
        Random placement = new Random();
        this.world = world;
        FFDStructureMapReferences references = unexplored ? FFDStructureMapReferences.get(world) : null;
        for (int ring = 0; ring <= radius; ring++) {
            BlockPos closest = null;
            StructureStart selected = null;
            for (int z = -ring; z <= ring; z++) {
                for (int x = -ring; x <= ring; x++) {
                    if (Math.abs(x) != ring && Math.abs(z) != ring) continue;
                    ChunkPos candidate = candidate(regionX + x, regionZ + z, placement);
                    String biome = biomeVariant(candidate.x, candidate.z);
                    if (biome.isEmpty() || !variant.isEmpty() && !variant.equals(biome)
                            || references != null && references.contains(NAME, candidate.x, candidate.z)) continue;
                    generate(world, candidate.x, candidate.z, null);
                    StructureStart start = structureMap.get(ChunkPos.asLong(candidate.x, candidate.z));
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

    public ChunkPos candidate(int regionX, int regionZ, Random random) {
        random.setSeed(world.getSeed() + regionX * 341873128712L + regionZ * 132897987541L + SALT);
        return new ChunkPos(regionX * SPACING + random.nextInt(SPACING - SEPARATION),
                regionZ * SPACING + random.nextInt(SPACING - SEPARATION));
    }

    public String biomeVariant(int chunkX, int chunkZ) {
        return variantFor(world.getBiomeProvider().getBiome(new BlockPos(chunkX * 16 + 8, 0, chunkZ * 16 + 8)));
    }

    @Override
    protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
        ChunkPos candidate = candidate(Math.floorDiv(chunkX, SPACING), Math.floorDiv(chunkZ, SPACING), placementRandom);
        return candidate.x == chunkX && candidate.z == chunkZ && !biomeVariant(chunkX, chunkZ).isEmpty();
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
