package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDVillagerTypes;
import xy177.farmersfuturedelight.common.world.biome.FFDChunkBiomes;
import xy177.farmersfuturedelight.common.world.nether.ChunkGeneratorNether;

import javax.annotation.Nullable;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDStructureQueries {
    public static final String VILLAGE = "Village";
    public static final String ANCIENT_CITY = "FFDAncientCity";
    public static final String TRIAL_CHAMBERS = "FFDTrialChambers";
    public static final String TRAIL_RUINS = "FFDTrailRuins";
    public static final String CAMP = "FFDAbandonedCamp";
    public static final String OUTPOST = "FFDPillagerOutpost";
    public static final String BASTION = FFDNetherStructures.BASTION_NAME;
    public static final String FORTRESS = "Fortress";
    public static final String PORTAL = "FFDRuinedPortal";
    public static final String SHIPWRECK = "FFDShipwreck";
    public static final String OCEAN_RUIN = "FFDOceanRuin";
    public static final String TREASURE = "FFDBuriedTreasure";
    private static final ConcurrentHashMap<World, Binding> ACTIVE = new ConcurrentHashMap<>();

    private FFDStructureQueries() {}

    public interface Query {
        boolean manages(String type);
        boolean inside(String type, String variant, BlockPos pos, boolean wholeBounds);
        boolean generated(int chunkX, int chunkZ);
        @Nullable default FFDStructurePlans.Start knownStart(String type, int chunkX, int chunkZ) { return null; }
        @Nullable default FFDStructurePlans.KnownStart knownStartMetadata(String type, int chunkX, int chunkZ) {
            FFDStructurePlans.Start start = knownStart(type, chunkX, chunkZ);
            return start == null ? null : start.known();
        }
        @Nullable BlockPos locateNative(String type, String variant, BlockPos origin, boolean unexplored, int radius,
                                        boolean explorationMap);
    }

    @FunctionalInterface
    public interface PieceSink {
        void piece(int index, StructureBoundingBox bounds);
    }

    public static Binding bind(WorldServer world, @Nullable FFDStructurePlans layout, Query query) {
        if (!world.isCallingFromMinecraftThread()) throw new IllegalStateException("Structure binding requires the world thread");
        if (layout != null && !layout.belongsTo(world)) throw new IllegalArgumentException("Foreign structure layout");
        Binding binding = new Binding(world, layout, Objects.requireNonNull(query));
        if (ACTIVE.putIfAbsent(world, binding) != null) throw new IllegalStateException("Structure index already bound");
        return binding;
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        ACTIVE.remove(event.getWorld());
    }

    @Nullable
    public static String type(String name) {
        if (name == null) return null;
        switch (name) {
            case VILLAGE: case "village": case "minecraft:village": return VILLAGE;
            case ANCIENT_CITY: case TRIAL_CHAMBERS: case TRAIL_RUINS: case CAMP: case OUTPOST:
            case BASTION: case FORTRESS: case PORTAL: case SHIPWRECK: case OCEAN_RUIN: case TREASURE:
            case "Mansion": case "Temple": case "Monument": case "Mineshaft": return name;
            case "Shipwreck": case "shipwreck": case "minecraft:shipwreck": case "farmers_future_delight:shipwreck":
                return SHIPWRECK;
            case "Buried_Treasure": case "buried_treasure": case "minecraft:buried_treasure":
            case "farmers_future_delight:buried_treasure": return TREASURE;
            case "pillager_outpost": case "minecraft:pillager_outpost": return OUTPOST;
            default:
                if (MapGenFFDTrialChambers.matches(name)) return TRIAL_CHAMBERS;
                if (MapGenFFDAncientCity.matches(name)) return ANCIENT_CITY;
                if (MapGenFFDTrailRuins.matches(name)) return TRAIL_RUINS;
                if (MapGenFFDRuinedPortal.matches(name)) return PORTAL;
                if (FFDNetherStructures.isBastion(name)) return BASTION;
                if (FFDModernStructures.isOutpost(name)) return OUTPOST;
                if (MapGenFFDOceanRuin.Climate.forName(name) != null) return OCEAN_RUIN;
                return MapGenFFDAbandonedCamp.matches(name) ? CAMP : null;
        }
    }

    public static String variant(String name) {
        if (name == null) return "";
        MapGenFFDOceanRuin.Climate climate = MapGenFFDOceanRuin.Climate.forName(name);
        if (climate == MapGenFFDOceanRuin.Climate.WARM) return "warm";
        if (climate == MapGenFFDOceanRuin.Climate.COLD) return "cold";
        String camp = MapGenFFDAbandonedCamp.requestedVariant(name);
        return camp == null ? "" : camp;
    }

    @Nullable
    static Binding binding(World world, String type) {
        if (world == null || type == null) return null;
        Binding binding = ACTIVE.get(world);
        if (binding == null) return null;
        binding.checkOwner();
        return binding.query.manages(type) ? binding : null;
    }

    public static boolean manages(World world, String name) {
        return world != null && !ACTIVE.isEmpty() && binding(world, type(name)) != null;
    }

    public static boolean inside(World world, String name, BlockPos pos) {
        return inside(world, name, pos, false);
    }

    public static boolean inside(World world, String name, BlockPos pos, boolean wholeBounds) {
        String type = type(name);
        Binding binding = binding(world, type);
        return binding != null && binding.query.inside(type, variant(name), pos, wholeBounds);
    }

    @Nullable
    public static BlockPos locate(World world, String name, BlockPos origin, boolean unexplored, int radius) {
        String type = type(name);
        Binding binding = binding(world, type);
        return binding == null ? null : binding.locate(type, variant(name), origin, unexplored, radius);
    }

    public static final class Binding implements AutoCloseable {
        private final WorldServer world;
        private final FFDStructurePlans layout;
        private final Query query;
        private final long seed;

        private Binding(WorldServer world, FFDStructurePlans layout, Query query) {
            this.world = world;
            this.layout = layout;
            this.query = query;
            seed = world.getSeed();
        }

        private void checkOwner() {
            if (!world.isCallingFromMinecraftThread()) throw new IllegalStateException("Structure query off world thread");
        }

        @Override public void close() {
            checkOwner();
            ACTIVE.remove(world, this);
        }

        boolean inside(String type, String variant, BlockPos pos, boolean whole) {
            return query.inside(type, variant, pos, whole);
        }

        @Nullable
        BlockPos locate(String type, String variant, BlockPos origin, boolean unexplored, int radius) {
            return locate(type, variant, origin, unexplored, radius, false);
        }

        @Nullable
        BlockPos locate(String type, String variant, BlockPos origin, boolean unexplored, int radius,
                        boolean explorationMap) {
            if (radius < 0 || !world.getWorldInfo().isMapFeaturesEnabled()) return null;
            switch (type) {
                case SHIPWRECK:
                    return spaced(type, variant, origin, unexplored, radius, MapGenFFDShipwreck.SPACING,
                            MapGenFFDShipwreck.SEPARATION, MapGenFFDShipwreck.SALT, null, false);
                case OCEAN_RUIN:
                    return spaced(type, variant, origin, unexplored, radius, MapGenFFDOceanRuin.SPACING,
                            MapGenFFDOceanRuin.SEPARATION, MapGenFFDOceanRuin.SALT, null, false);
                case PORTAL:
                    return spaced(type, variant, origin, unexplored, radius, MapGenFFDRuinedPortal.SPACING,
                            MapGenFFDRuinedPortal.SEPARATION, MapGenFFDRuinedPortal.SALT, null, false);
                case TREASURE: return buried(origin, unexplored, radius);
                case FORTRESS:
                    if (world.getChunkProvider().chunkGenerator instanceof ChunkGeneratorNether) {
                        return spaced(type, variant, origin, unexplored, radius, FFDNetherStructures.SPACING,
                                FFDNetherStructures.SEPARATION, FFDNetherStructures.SALT, null, false);
                    }
                    return query.locateNative(type, variant, origin, unexplored, radius, explorationMap);
                case "Mansion": case "Temple": case "Monument": case "Mineshaft":
                    return query.locateNative(type, variant, origin, unexplored, radius, explorationMap);
                default: break;
            }
            FFDStructurePlans.Rule rule = layout == null ? null : layout.searchRule(type);
            if (rule == null) return VILLAGE.equals(type)
                    ? query.locateNative(type, variant, origin, unexplored, radius, explorationMap) : null;
            if (CAMP.equals(type) || TRIAL_CHAMBERS.equals(type)) {
                return nearestInRing(rule, variant, origin, unexplored, radius, explorationMap);
            }
            return spaced(type, variant, origin, unexplored, radius, rule.spacing, rule.spacing - rule.spread,
                    rule.salt, rule, explorationMap && VILLAGE.equals(type));
        }

        @Nullable
        private FFDStructurePlans.KnownStart known(String type, int x, int z) {
            FFDStructurePlans.KnownStart start = query.knownStartMetadata(type, x, z);
            if (start != null && !layout.matches(start, type, x, z)) {
                throw new IllegalArgumentException("Mismatched structure index result");
            }
            return start;
        }

        private Biome centerBiome(int x, int z) {
            return world.getBiomeProvider().getBiome(new BlockPos((x << 4) + 8, 0, (z << 4) + 8));
        }

        private Biome oceanBiome(int x, int z) {
            return FFDChunkBiomes.read(world, new BlockPos((x << 4) + 9, 0, (z << 4) + 9));
        }

        private static boolean valid(int x, int z) {
            return x >= -1875000 && x < 1875000 && z >= -1875000 && z < 1875000;
        }

        @Nullable
        private BlockPos nearestInRing(FFDStructurePlans.Rule rule, String variant, BlockPos origin,
                                       boolean unexplored, int radius, boolean explorationMap) {
            String type = rule.type;
            boolean camp = CAMP.equals(type);
            int rx = Math.floorDiv(origin.getX() >> 4, rule.spacing), rz = Math.floorDiv(origin.getZ() >> 4, rule.spacing);
            boolean skipGenerated = unexplored && !explorationMap;
            FFDStructureMapReferences references = explorationMap && unexplored ? FFDStructureMapReferences.get(world) : null;
            for (int ring = 0; ring <= radius; ring++) {
                BlockPos closest = null;
                int selectedX = 0, selectedZ = 0;
                for (int dz = -ring; dz <= ring; dz++) {
                    int step = Math.abs(dz) == ring ? 1 : ring * 2;
                    for (int dx = -ring; dx <= ring; dx += step) {
                        long candidate = FFDSpacedStructure.placement(seed, rx + dx, rz + dz,
                                rule.spacing, rule.spread, rule.salt);
                        int x = (int) candidate, z = (int) (candidate >> 32);
                        if (!valid(x, z) || references != null && references.contains(type, x, z)
                                || skipGenerated && query.generated(x, z)) continue;
                        FFDStructurePlans.KnownStart start = known(type, x, z);
                        if (start == null) {
                            if (!camp && !skipGenerated && query.generated(x, z)) continue;
                            if (camp && !variant.isEmpty()
                                    && !variant.equals(MapGenFFDAbandonedCamp.variantFor(centerBiome(x, z)))) continue;
                            start = layout.preview(rule, x, z, false);
                        }
                        if (start.isEmpty() || !variant.isEmpty() && !variant.equals(start.variant())) continue;
                        BlockPos position = camp ? start.firstCenter() : new BlockPos(
                                x << 4, MapGenFFDTrialChambers.startY(world, x, z), z << 4);
                        if (closest == null || position.distanceSq(origin) < closest.distanceSq(origin)) {
                            closest = position;
                            selectedX = x;
                            selectedZ = z;
                        }
                    }
                }
                if (closest != null) {
                    if (references != null) references.claim(type, selectedX, selectedZ);
                    return closest;
                }
            }
            return null;
        }

        @Nullable
        private BlockPos spaced(String type, String variant, BlockPos origin, boolean unexplored, int radius,
                                int spacing, int separation, int salt, @Nullable FFDStructurePlans.Rule rule,
                                boolean villageMap) {
            int rx = Math.floorDiv(origin.getX() >> 4, spacing), rz = Math.floorDiv(origin.getZ() >> 4, spacing);
            boolean filterVillage = villageMap && !variant.isEmpty();
            boolean firstEligible = ANCIENT_CITY.equals(type) || TRAIL_RUINS.equals(type);
            FFDStructureMapReferences references = villageMap && unexplored ? FFDStructureMapReferences.get(world) : null;
            if (references != null) claimOrigin(origin, variant, references);
            for (int ring = 0; ring <= radius; ring++) {
                for (int dx = -ring; dx <= ring; dx++) {
                    int step = Math.abs(dx) == ring ? 1 : ring * 2;
                    for (int dz = -ring; dz <= ring; dz += step) {
                        long candidate = FFDSpacedStructure.placement(seed, rx + dx, rz + dz, spacing, spacing - separation, salt);
                        int x = (int) candidate, z = (int) (candidate >> 32);
                        if (!valid(x, z) || references != null && references.contains(type, x, z)) continue;
                        FFDStructurePlans.KnownStart start = null;
                        if (FORTRESS.equals(type)) {
                            if (!FFDNetherStructures.fortressChoice(world, x, z)) continue;
                        } else if (OCEAN_RUIN.equals(type) || SHIPWRECK.equals(type)) {
                            Biome biome = oceanBiome(x, z);
                            if (OCEAN_RUIN.equals(type)) {
                                if (!FFDOceanStructures.isOcean(biome) || !variant.isEmpty()
                                        && ("warm".equals(variant) != FFDOceanStructures.isWarmOcean(biome))) continue;
                            } else if (!FFDOceanStructures.isOcean(biome) && !FFDOceanStructures.isBeach(biome)) continue;
                        } else if (rule != null) {
                            start = known(type, x, z);
                            if (start != null && start.isEmpty()) continue;
                            if (start == null) {
                                if (filterVillage && !variant.equals(FFDVillagerTypes.byBiome(centerBiome(x, z)))) continue;
                                if (!layout.eligible(rule, x, z)) continue;
                            }
                        }
                        if (unexplored && references == null && query.generated(x, z)) continue;
                        if (villageMap || firstEligible) {
                            if (start == null) start = layout.preview(rule, x, z, true);
                            if (start.isEmpty()) {
                                if (villageMap) continue;
                                return null;
                            }
                            if (filterVillage && !variant.equals(start.variant())) continue;
                            if (ANCIENT_CITY.equals(type)) return MapGenFFDAncientCity.anchor(world, x, z);
                            if (TRAIL_RUINS.equals(type)) return start.firstCenter();
                            if (references != null) references.claim(type, x, z);
                        }
                        return new BlockPos((x << 4) + 8, 64, (z << 4) + 8);
                    }
                }
            }
            return null;
        }

        private void claimOrigin(BlockPos origin, String variant, FFDStructureMapReferences references) {
            if (!query.inside(VILLAGE, variant, origin, true)) return;
            layout.referenceCandidates(origin.getX() >> 4, origin.getZ() >> 4, (type, x, z) -> {
                if (!VILLAGE.equals(type)) return;
                FFDStructurePlans.KnownStart start = known(type, x, z);
                if (start != null && start.contains(origin)
                        && (variant.isEmpty() || variant.equals(start.variant()))) references.claim(type, x, z);
            });
        }

        @Nullable
        private BlockPos buried(BlockPos origin, boolean unexplored, int radius) {
            int ox = origin.getX() >> 4, oz = origin.getZ() >> 4;
            Random random = new Random(0);
            for (int ring = 0; ring <= radius; ring++) {
                for (int dx = -ring; dx <= ring; dx++) {
                    int step = Math.abs(dx) == ring ? 1 : ring * 2;
                    for (int dz = -ring; dz <= ring; dz += step) {
                        int x = ox + dx, z = oz + dz;
                        if (valid(x, z) && MapGenFFDBuriedTreasure.candidate(seed, x, z, random)
                                && FFDOceanStructures.isBeach(oceanBiome(x, z)) && (!unexplored || !query.generated(x, z))) {
                            return new BlockPos((x << 4) + 9, 0, (z << 4) + 9);
                        }
                    }
                }
            }
            return null;
        }

    }
}
