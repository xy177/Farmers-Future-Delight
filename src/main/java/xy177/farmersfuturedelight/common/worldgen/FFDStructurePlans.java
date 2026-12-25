package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrays;
import it.unimi.dsi.fastutil.longs.LongComparator;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.template.Template;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDVillagerTypes;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeSampler;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeZoomer;
import xy177.farmersfuturedelight.common.world.deep.DeepCaves;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.worldgen.FFDJigsawPlacement.FrozenPiece;
import xy177.farmersfuturedelight.common.worldgen.FFDStructureBeard.Adjustment;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import java.util.List;
import java.util.Random;

public final class FFDStructurePlans {
    /** Decoded start associated with one origin column's persisted structure row. */
    public interface PlannedStart {
        String type();
        int chunkX();
        int chunkZ();
        NBTTagCompound save();
    }

    @FunctionalInterface
    public interface SourceConsumer {
        void accept(String type, int chunkX, int chunkZ);
    }

    @FunctionalInterface
    public interface Lookup {
        Start get(String type, int chunkX, int chunkZ);
    }

    @FunctionalInterface
    interface Eligibility {
        boolean matches(FFDStructurePlans plans, int x, int z);
    }

    @FunctionalInterface
    interface Factory {
        FFDJigsawStructureStart create(int x, int z, long randomSeed);
    }

    private static final LongComparator ORDER = new LongComparator() {
        @Override public int compare(long first, long second) {
            int row = Integer.compare((int) (first >> 32), (int) (second >> 32));
            return row != 0 ? row : Integer.compare((int) first, (int) second);
        }
        @Override public int compare(Long first, Long second) {
            return compare(first.longValue(), second.longValue());
        }
    };

    private int managedReferenceRadius = -1;

    private static final class Identity {
        final long seed;
        final int dimension;

        Identity(long seed, int dimension) {
            this.seed = seed;
            this.dimension = dimension;
        }
    }

    private final Identity binding;
    private final Runnable validate;
    private final WorldServer server;
    private final Rule[] rules;
    private final long seed, seedX, seedZ;
    private final int dimension;
    private final boolean deep;
    private final int minimumY, maximumY;
    private FFDVerticalBiomeSampler sampler;
    private FFDJigsawFeatures.Settings settings;
    private long zoomSeed;
    private boolean creating;

    private static Rule[] rules(World level, IChunkGenerator generator, boolean deep) {
        if (!level.getWorldInfo().isMapFeaturesEnabled()) return new Rule[0];
        if (!(level instanceof WorldServer)) throw new IllegalStateException("Structure lookup requires a server world");
        WorldServer world = (WorldServer) level;
        if (world.provider.getDimension() == -1) {
            return FFDNetherStructures.generatesBastions(world) ? new Rule[]{FFDNetherStructures.layout(world)} : new Rule[0];
        }
        ObjectArrayList<Rule> enabled = new ObjectArrayList<>(6);
        if (!deep) {
            if (world.provider.getDimension() != 0) return new Rule[0];
            boolean supported = FFDModernStructures.supported(world, generator);
            FFDModernVillageGenerator village = FFDStructureTerrain.supportsVillageTerrain(generator)
                    ? FFDStructureHooks.villages(generator) : null;
            if (village != null) {
                enabled.add(new FFDModernVillageGenerator().layout(world, village.spacing()));
            }
            if (supported && FFDModernStructures.pillagerType() != null) {
                enabled.add(new MapGenFFDPillagerOutpost().layout(world, Adjustment.THIN, false));
            }
        }
        if (MapGenFFDAncientCity.generator(world) != null) {
            enabled.add(new MapGenFFDAncientCity().layout(world, Adjustment.BOX, false));
        }
        if (MapGenFFDTrialChambers.generator(world) != null) {
            enabled.add(new MapGenFFDTrialChambers().layout(world, Adjustment.ENCAPSULATE, true));
        }
        if (!deep) {
            if (MapGenFFDTrailRuins.generator(world) != null) {
                enabled.add(new MapGenFFDTrailRuins().layout(world, Adjustment.BURY, false));
            }
            if (MapGenFFDAbandonedCamp.generator(world) != null) {
                enabled.add(new MapGenFFDAbandonedCamp().layout(world, Adjustment.THIN, true));
            }
        }
        return enabled.toArray(new Rule[0]);
    }

    public static FFDStructurePlans capture(WorldServer world) {
        return capture(world, null);
    }

    public static FFDStructurePlans capture(WorldServer world, Runnable validate) {
        if (!world.isCallingFromMinecraftThread()) throw new IllegalStateException("Structure capture requires the world thread");
        long epoch = FFDConfig.generationEpoch();
        int revision = FFDConfig.configurationRevision();
        IChunkGenerator owner = world.getChunkProvider().chunkGenerator;
        long seed = world.getSeed();
        int dimension = world.provider.getDimension();
        boolean features = world.getWorldInfo().isMapFeaturesEnabled();
        Runnable current = () -> {
            if (!world.isCallingFromMinecraftThread() || world.getChunkProvider() == null
                    || world.getChunkProvider().chunkGenerator != owner || world.getSeed() != seed
                    || world.provider.getDimension() != dimension || world.getWorldInfo().isMapFeaturesEnabled() != features
                    || FFDConfig.generationEpoch() != epoch || FFDConfig.configurationRevision() != revision) {
                throw new IllegalStateException("Stale FFD structure binding");
            }
            if (validate != null) validate.run();
        };
        current.run();
        try (FFDHeightHooks.WorldgenHeightScope ignored = FFDHeightHooks.enterExtendedWorldgenHeight()) {
            FFDStructurePlans layout = new FFDStructurePlans(world, FFDStructureTerrain.generator(world),
                    DeepCaves.isDeepCaves(world), current);
            current.run();
            return layout;
        }
    }

    public FFDStructurePlans(World world, IChunkGenerator generator, boolean deep, Runnable validate) {
        this(world instanceof WorldServer ? (WorldServer) world : null, world.getSeed(), world.provider.getDimension(),
                deep, validate, rules(world, generator, deep));
    }

    FFDStructurePlans(WorldServer server, long seed, int dimension, boolean deep, Runnable validate, Rule... rules) {
        binding = new Identity(seed, dimension);
        this.validate = validate;
        this.server = server;
        this.deep = deep;
        this.seed = seed;
        this.dimension = dimension;
        this.rules = rules;
        minimumY = deep ? 0 : server == null ? FFDModernWorldgenData.MIN_Y : FFDHeightHooks.minY(server);
        maximumY = deep ? DeepCaves.ROOF : server == null
                ? FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT : FFDHeightHooks.maxYExclusive(server);
        Random random = new Random(seed);
        seedX = random.nextLong();
        seedZ = random.nextLong();
    }

    private static int recordCount(NBTTagCompound tag) {
        int count = FFDStructureRecords.templateCount(tag);
        if (!FFDStructureRecords.compact(tag) && tag.getInteger("Count") != count) {
            throw new IllegalArgumentException("Incomplete FFD structure record");
        }
        return count;
    }

    boolean deepDark(int x, int y, int z) {
        if (deep && (y < 0 || y >= DeepCaves.ROOF)) return false;
        if (server != null && !deep && !FFDHeightHooks.isExtended(server)) {
            return FFDVerticalBiomeManager.isBiome(server, new BlockPos(x, y, z), FFDVerticalBiome.DEEP_DARK);
        }
        if (sampler == null) {
            sampler = new FFDVerticalBiomeSampler(new FFDModernWorldgenData(seed));
            zoomSeed = FFDVerticalBiomeZoomer.obfuscateSeed(seed);
        }
        return FFDVerticalBiomeZoomer.getBiome(zoomSeed, x, deep ? y - DeepCaves.OFFSET : y, z,
                sampler::predictBiome) == FFDVerticalBiome.DEEP_DARK;
    }

    public int ruleCount() { return rules.length; }

    private static String recordVariant(NBTTagCompound tag, Rule rule, int count) {
        String variant = FFDStructureRecords.variant(tag);
        if (variant == null) return null;
        if (count == 0 || variant.isEmpty()
                || !(FFDStructureQueries.CAMP.equals(rule.type) && MapGenFFDAbandonedCamp.isVariant(variant)
                || FFDStructureQueries.VILLAGE.equals(rule.type) && FFDVillagerTypes.isType(variant))) {
            throw new IllegalArgumentException("Invalid structure variant");
        }
        return variant;
    }

    public boolean candidate(String type, int x, int z) {
        validate.run();
        checkTarget(x, z);
        for (Rule rule : rules) if (rule.type.equals(type)) return rule.matches(seed, x, z);
        return false;
    }

    public int referenceRadius() {
        validate.run();
        if (managedReferenceRadius >= 0) return managedReferenceRadius;
        int result = 0;
        for (Rule rule : rules) {
            int radius = rule.readRadius();
            if (server != null) {
                switch (rule.type) {
                    case FFDStructureQueries.VILLAGE:
                        radius = FFDModernVillageGenerator.referenceRadius(server);
                        break;
                    case FFDStructureQueries.ANCIENT_CITY:
                        radius = MapGenFFDAncientCity.referenceRadius(server);
                        break;
                    case FFDStructureQueries.TRIAL_CHAMBERS:
                        radius = MapGenFFDTrialChambers.referenceRadius(server);
                        break;
                    case FFDStructureQueries.OUTPOST:
                        radius = MapGenFFDPillagerOutpost.referenceRadius(server);
                        break;
                    case FFDStructureQueries.TRAIL_RUINS:
                        radius = MapGenFFDTrailRuins.referenceRadius(server);
                        break;
                    case FFDStructureQueries.CAMP:
                        radius = MapGenFFDAbandonedCamp.referenceRadius(server);
                        break;
                    case FFDNetherStructures.BASTION_NAME:
                        radius = FFDNetherStructures.referenceRadius(server);
                        break;
                    default:
                        throw new IllegalStateException("Unknown FFD structure layout " + rule.type);
                }
            }
            result = Math.max(result, radius);
        }
        managedReferenceRadius = result;
        return result;
    }
    public String ruleType(int index) { return rules[index].type; }

    boolean belongsTo(WorldServer world) {
        validate.run();
        return server == world;
    }

    Rule searchRule(String type) {
        validate.run();
        for (Rule rule : rules) if (rule.type.equals(type)) return rule;
        return null;
    }

    boolean eligible(Rule rule, int x, int z) {
        validate.run();
        long key = ChunkPos.asLong(x, z);
        Start cached = rule.recent.get(key);
        if (cached != null && !cached.isEmpty()) return true;
        KnownStart preview = rule.previews.get(key);
        if (preview != null && !preview.isEmpty()) return true;
        try (FFDHeightHooks.WorldgenHeightScope ignored = FFDHeightHooks.enterExtendedWorldgenHeight()) {
            return rule.eligibility.matches(this, x, z);
        }
    }

    boolean matches(KnownStart start, String type, int x, int z) {
        return start.binding == binding && type.equals(start.type) && x == start.x && z == start.z;
    }

    void referenceCandidates(int x, int z, SourceConsumer consumer) {
        validate.run();
        checkTarget(x, z);
        int reach = referenceRadius();
        for (Rule rule : rules) rule.candidates(seed, x, z, reach, consumer);
    }

    public int writeRadius(String type) {
        for (Rule rule : rules) if (rule.type.equals(type)) return rule.writeRadius();
        return -1;
    }

    public int readRadius(String type) {
        for (Rule rule : rules) if (rule.type.equals(type)) return rule.readRadius();
        return -1;
    }

    public void candidates(int targetX, int targetZ, SourceConsumer consumer) {
        validate.run();
        checkTarget(targetX, targetZ);
        for (Rule rule : rules) rule.candidates(seed, targetX, targetZ, consumer);
    }

    private static void checkTarget(int x, int z) {
        if (x < -1875000 || x >= 1875000 || z < -1875000 || z >= 1875000) {
            throw new IllegalArgumentException("Invalid structure target");
        }
    }

    private Rule rule(String type, int x, int z) {
        for (Rule rule : rules) if (rule.type.equals(type) && rule.matches(seed, x, z)) return rule;
        throw new IllegalArgumentException("Not a structure candidate " + type + " at " + x + "," + z);
    }

    private FFDJigsawStructureStart create(Rule rule, int x, int z, boolean eligible) {
        return eligible || rule.eligibility.matches(this, x, z)
                ? rule.factory.create(x, z, x * seedX ^ z * seedZ ^ seed) : null;
    }

    KnownStart preview(Rule rule, int x, int z, boolean eligible) {
        validate.run();
        long key = ChunkPos.asLong(x, z);
        Start complete = rule.recent.get(key);
        if (complete != null) return complete.known();
        KnownStart known = rule.previews.getAndMoveToLast(key);
        if (known != null) return known;
        if (creating) throw new IllegalStateException("Recursive FFD structure planning");
        creating = true;
        try (FFDHeightHooks.WorldgenHeightScope ignored = FFDHeightHooks.enterExtendedWorldgenHeight()) {
            FFDJigsawStructureStart start = create(rule, x, z, eligible);
            int count = 0;
            StructureBoundingBox bounds = null, first = null;
            if (start != null && start.isSizeableStructure()) {
                List<StructureComponent> components = start.getComponents();
                count = components.size();
                bounds = new StructureBoundingBox(start.getBoundingBox());
                first = new StructureBoundingBox(components.get(0).getBoundingBox());
            }
            known = new KnownStart(binding, rule.type, x, z, variant(rule, x, z, count), count, bounds, first);
            validate.run();
            rule.previews.put(key, known);
            if (rule.previews.size() > 16) rule.previews.removeFirst();
            return known;
        } finally {
            creating = false;
        }
    }

    public Start start(String type, int x, int z) {
        validate.run();
        checkTarget(x, z);
        Rule rule = rule(type, x, z);
        long key = ChunkPos.asLong(x, z);
        Start cached = rule.recent.getAndMoveToLast(key);
        if (cached != null) return cached;
        if (creating) throw new IllegalStateException("Recursive FFD structure planning");
        creating = true;
        try (FFDHeightHooks.WorldgenHeightScope ignored = FFDHeightHooks.enterExtendedWorldgenHeight()) {
            FFDJigsawStructureStart start = create(rule, x, z, false);
            FrozenPiece[] pieces = new FrozenPiece[0];
            if (start != null && start.isSizeableStructure()) {
                List<StructureComponent> components = start.getComponents();
                pieces = new FrozenPiece[components.size()];
                FFDJigsawPlacement.Freezer freezer = new FFDJigsawPlacement.Freezer();
                int index = 0;
                for (StructureComponent component : components) pieces[index++] = freezer.freeze(component);
            }
            Start result = bind(rule, x, z, pieces, null);
            validate.run();
            rule.previews.remove(key);
            rule.recent.put(key, result);
            if (rule.recent.size() > 16) rule.recent.removeFirst();
            return result;
        } finally {
            creating = false;
        }
    }

    /**
     * A retained start still belongs to the active owner, world and layout, even on a cache hit.
     */
    public void validateStart(Start start, String type, int x, int z) {
        validate.run();
        if (!matches(start.known, type, x, z))
            throw new IllegalArgumentException("Mismatched structure start " + type + " at " + x + "," + z);
    }

    private Rule recordRule(NBTTagCompound tag) {
        validate.run();
        boolean compact = FFDStructureRecords.compact(tag);
        if ((!compact && (!tag.hasKey("Version", 3) || tag.getInteger("Version") != 1
            || !tag.hasKey("Count", 3) || tag.getInteger("Count") < 0))
            || FFDStructureRecords.seed(tag) != seed || FFDStructureRecords.dimension(tag) != dimension) {
            throw new IllegalArgumentException("Mismatched FFD structure record");
        }
        int x = FFDStructureRecords.chunkX(tag), z = FFDStructureRecords.chunkZ(tag);
        checkTarget(x, z);
        return rule(FFDStructureRecords.type(tag), x, z);
    }

    public KnownStart restoreKnown(NBTTagCompound tag) {
        Rule rule = recordRule(tag);
        int count = recordCount(tag);
        String variant = recordVariant(tag, rule, count);
        StructureBoundingBox bounds = null, first = null;
        if (count > 0) {
            if (server != null && variant == null && (FFDStructureQueries.CAMP.equals(rule.type)
                    || FFDStructureQueries.VILLAGE.equals(rule.type))) {
                throw new IllegalArgumentException("Missing FFD structure variant");
            }
            first = new StructureBoundingBox(FFDStructureRecords.pieceBounds(tag, 0));
            bounds = new StructureBoundingBox(first);
            for (int i = 1; i < count; i++)
                bounds.expandTo(new StructureBoundingBox(FFDStructureRecords.pieceBounds(tag, i)));
        }
        return new KnownStart(binding, rule.type, FFDStructureRecords.chunkX(tag), FFDStructureRecords.chunkZ(tag),
                variant == null ? "" : variant, count, bounds, first);
    }

    public Start restore(NBTTagCompound tag) {
        Rule rule = recordRule(tag);
        int x = FFDStructureRecords.chunkX(tag), z = FFDStructureRecords.chunkZ(tag);
        int count = recordCount(tag);
        String variant = recordVariant(tag, rule, count);
        boolean compact = FFDStructureRecords.compact(tag);
        if (creating) throw new IllegalStateException("Recursive FFD structure planning");
        creating = true;
        try (FFDHeightHooks.WorldgenHeightScope ignored = FFDHeightHooks.enterExtendedWorldgenHeight()) {
            FrozenPiece[] pieces = new FrozenPiece[count];
            FFDJigsawPlacement.Freezer freezer = new FFDJigsawPlacement.Freezer();
            for (int i = 0; i < count; i++) {
                NBTTagCompound piece = FFDStructureRecords.piece(tag, i);
                pieces[i] = freezer.restore(server, compact ? FFDStructureRecords.legacyJigsawPiece(piece) : piece);
            }
            Start result = bind(rule, x, z, pieces, variant);
            validate.run();
            return result;
        } finally {
            creating = false;
        }
    }

    public Plan plan(int targetX, int targetZ, Lookup lookup) {
        validate.run();
        checkTarget(targetX, targetZ);
        ObjectArrayList<Start> relevant = new ObjectArrayList<>(2);
        FFDStructureBeard.Builder builder = new FFDStructureBeard.Builder(targetX, targetZ, minimumY, maximumY);
        candidates(targetX, targetZ, (type, x, z) -> {
            Start start = lookup.get(type, x, z);
            if (start == null) throw new IllegalStateException("Unresolved " + type + " at " + x + "," + z);
            if (!matches(start.known, type, x, z)) {
                throw new IllegalArgumentException("Mismatched structure lookup");
            }
            if (start.isEmpty()) return;
            if (start.intersects(targetX, targetZ)) relevant.add(start);
            if (start.adjustment != null && Math.abs(x - targetX) <= start.terrainRadius
                    && Math.abs(z - targetZ) <= start.terrainRadius) {
                for (FrozenPiece piece : start.pieces) piece.addTerrain(builder, start.adjustment);
            }
        });
        validate.run();
        return new Plan(relevant.toArray(new Start[0]), builder);
    }

    private Start bind(Rule rule, int x, int z, FrozenPiece[] pieces, String variant) {
        if (pieces.length != 0 && settings == null) settings = FFDJigsawFeatures.capture();
        if (variant == null) variant = variant(rule, x, z, pieces.length);
        return new Start(binding, rule, x, z, variant, pieces, settings, minimumY, maximumY);
    }

    private String variant(Rule rule, int x, int z, int count) {
        if (server == null || count == 0) return "";
        if (FFDStructureQueries.CAMP.equals(rule.type)) {
            return MapGenFFDAbandonedCamp.variantFor(server.getBiomeProvider().getBiome(
                    new BlockPos((x << 4) + 8, 0, (z << 4) + 8)));
        }
        if (FFDStructureQueries.VILLAGE.equals(rule.type)) {
            return FFDVillagerTypes.byBiome(server.getBiomeProvider().getBiome(
                    new BlockPos((x << 4) + 8, 0, (z << 4) + 8)));
        }
        return "";
    }

    /**
     * Computes density in the original rule and coordinate order from the existing chunk starts.
     */
    public Plan planReferences(int targetX, int targetZ, List<Start> starts) {
        validate.run();
        checkTarget(targetX, targetZ);
        FFDStructureBeard.Builder builder = new FFDStructureBeard.Builder(targetX, targetZ, minimumY, maximumY);
        final int count = starts.size();
        if (count == 0) return new Plan(Plan.EMPTY, builder);
        final Object[] input = starts instanceof ObjectArrayList ? ((ObjectArrayList<?>) starts).elements() : null;
        ObjectArrayList<Start> relevant = new ObjectArrayList<>(count);
        ObjectArrayList<Start> ordered = new ObjectArrayList<>(count);
        for (Rule rule : rules) {
            ordered.clear();
            for (int i = 0; i < count; i++) {
                Start start = input == null ? starts.get(i) : (Start) input[i];
                if (!rule.type.equals(start.type()) || start.isEmpty()) continue;
                if (!matches(start.known, start.type(), start.chunkX(), start.chunkZ()))
                    throw new IllegalArgumentException("Mismatched structure binding");
                ordered.add(start);
            }
            final int size = ordered.size();
            if (size == 0) continue;
            if (size > 1) ordered.sort((a, b) -> {
                int first = rule.zFirst ? Integer.compare(a.chunkZ(), b.chunkZ()) : Integer.compare(a.chunkX(), b.chunkX());
                return first != 0 ? first : rule.zFirst ? Integer.compare(a.chunkX(), b.chunkX()) : Integer.compare(a.chunkZ(), b.chunkZ());
            });
            final Object[] array = ordered.elements();
            for (int i = 0; i < size; i++) {
                Start start = (Start) array[i];
                if (start.intersects(targetX, targetZ)) relevant.add(start);
                if (start.adjustment != null && Math.abs(start.chunkX() - targetX) <= start.terrainRadius
                    && Math.abs(start.chunkZ() - targetZ) <= start.terrainRadius) {
                    for (FrozenPiece piece : start.pieces) piece.addTerrain(builder, start.adjustment);
                }
            }
        }
        validate.run();
        return new Plan(relevant.toArray(new Start[0]), builder);
    }

    static final class Rule {
        final String type;
        final int radius, spacing, spread, salt;
        final boolean zFirst;
        final Adjustment adjustment;
        final Eligibility eligibility;
        final Factory factory;
        final Long2ObjectLinkedOpenHashMap<Start> recent = new Long2ObjectLinkedOpenHashMap<>(16);
        final Long2ObjectLinkedOpenHashMap<KnownStart> previews = new Long2ObjectLinkedOpenHashMap<>(16);

        Rule(String type, int radius, int spacing, int spread, int salt, boolean zFirst,
             Adjustment adjustment, Eligibility eligibility, Factory factory) {
            this.type = type;
            this.radius = radius;
            this.spacing = spacing;
            this.spread = spread;
            this.salt = salt;
            this.zFirst = zFirst;
            this.adjustment = adjustment;
            this.eligibility = eligibility;
            this.factory = factory;
        }

        private long sortKey(long pos) {
            return zFirst ? pos : Long.rotateLeft(pos, 32);
        }

        boolean matches(long seed, int x, int z) {
            return FFDSpacedStructure.placement(seed, Math.floorDiv(x, spacing), Math.floorDiv(z, spacing),
                    spacing, spread, salt) == ChunkPos.asLong(x, z);
        }

        int writeRadius() { return radius + 1; }
        int readRadius() { return writeRadius() + 1; }

        void candidates(long seed, int cx, int cz, SourceConsumer out) {
            candidates(seed, cx, cz, writeRadius(), out);
        }

        void candidates(long seed, int cx, int cz, int reach, SourceConsumer out) {
            int minX = Math.floorDiv(cx - reach, spacing), maxX = Math.floorDiv(cx + reach, spacing);
            int minZ = Math.floorDiv(cz - reach, spacing), maxZ = Math.floorDiv(cz + reach, spacing);
            long[] found = null;
            int count = 0;
            long first = 0;
            for (int rx = minX; rx <= maxX; rx++) for (int rz = minZ; rz <= maxZ; rz++) {
                long pos = FFDSpacedStructure.placement(seed, rx, rz, spacing, spread, salt);
                int x = (int) pos, z = (int) (pos >> 32);
                if (Math.abs(x - cx) > reach || Math.abs(z - cz) > reach
                        || x < -1875000 || x >= 1875000 || z < -1875000 || z >= 1875000) continue;
                if (count == 0) first = pos;
                else {
                    if (found == null) {
                        found = new long[(maxX - minX + 1) * (maxZ - minZ + 1)];
                        found[0] = sortKey(first);
                    }
                    found[count] = sortKey(pos);
                }
                count++;
            }
            if (count == 1) {
                out.accept(type, (int) first, (int) (first >> 32));
            } else if (count > 1) {
                LongArrays.quickSort(found, 0, count, ORDER);
                for (int i = 0; i < count; i++) {
                    long pos = found[i];
                    if (!zFirst) pos = Long.rotateLeft(pos, 32);
                    out.accept(type, (int) pos, (int) (pos >> 32));
                }
            }
        }
    }

    public static final class Plan {
        private static final Start[] EMPTY = new Start[0];
        private final Start[] references;
        private FFDStructureBeard.Builder builder;
        private FFDStructureBeard beard;

        private Plan(Start[] references, FFDStructureBeard.Builder builder) {
            this.references = references;
            this.builder = builder;
        }

        public int size() { return references.length; }
        public Start reference(int index) { return references[index]; }
        public synchronized FFDStructureBeard beard() {
            if (builder != null) {
                beard = builder.build();
                builder = null;
            }
            return beard;
        }
    }

    public static final class KnownStart {
        private final Identity binding;
        private final String type, variant;
        private final int x, z, count;
        private final StructureBoundingBox bounds, first;

        private KnownStart(Identity binding, String type, int x, int z, String variant,
                           int count, StructureBoundingBox bounds, StructureBoundingBox first) {
            this.binding = binding;
            this.type = type;
            this.x = x;
            this.z = z;
            this.variant = variant;
            this.count = count;
            this.bounds = bounds;
            this.first = first;
        }

        public String type() { return type; }
        public String variant() { return variant; }
        public long seed() { return binding.seed; }
        public int dimension() { return binding.dimension; }
        public int chunkX() { return x; }
        public int chunkZ() { return z; }
        public int size() { return count; }
        public boolean isEmpty() { return count == 0; }
        public boolean intersects(int cx, int cz) {
            return !isEmpty() && bounds.intersectsWith(cx << 4, cz << 4, (cx << 4) + 15, (cz << 4) + 15);
        }
        public StructureBoundingBox bounds() {
            if (isEmpty()) throw new IllegalStateException("Empty structure has no bounds");
            return new StructureBoundingBox(bounds);
        }
        public StructureBoundingBox firstBounds() {
            if (isEmpty()) throw new IllegalStateException("Empty structure has no first piece");
            return new StructureBoundingBox(first);
        }

        public boolean contains(BlockPos pos) {
            return !isEmpty() && bounds.isVecInside(pos); }

        BlockPos firstCenter() {
            if (isEmpty()) throw new IllegalStateException("Empty structure has no first piece");
            return new BlockPos((first.minX + first.maxX) >> 1, first.minY, (first.minZ + first.maxZ) >> 1);
        }

        private NBTTagCompound header() {
            NBTTagCompound result = FFDStructureRecords.header(binding.seed, x, z);
            result.setInteger("D", binding.dimension);
            FFDStructureRecords.writeType(result, type);
            FFDStructureRecords.writeVariant(result, variant);
            return result;
        }


    }

    public static final class Start implements PlannedStart {
        private final KnownStart known;
        private final int terrainRadius;
        private final Adjustment adjustment;
        private final FrozenPiece[] pieces;
        private final FFDJigsawFeatures.Settings settings;
        private final StructureBoundingBox reads, writes;

        private Start(Identity binding, Rule rule, int x, int z, String variant, FrozenPiece[] pieces,
                      FFDJigsawFeatures.Settings settings, int minimumY, int maximumY) {
            adjustment = rule.adjustment;
            terrainRadius = rule.radius;
            this.pieces = pieces;
            this.settings = settings;
            StructureBoundingBox bounds = pieces.length == 0 ? null : StructureBoundingBox.getNewBoundingBox();
            for (FrozenPiece piece : pieces) bounds.expandTo(piece.bounds);
            known = new KnownStart(binding, rule.type, x, z, variant, pieces.length, bounds,
                    pieces.length == 0 ? null : pieces[0].bounds);
            reads = featureBounds(true, minimumY, maximumY);
            writes = featureBounds(false, minimumY, maximumY);
        }

        public KnownStart known() { return known; }
        public String type() { return known.type; }
        public String variant() { return known.variant; }
        public StructureBoundingBox pieceBounds(int index) { return new StructureBoundingBox(pieces[index].bounds); }
        public int chunkX() { return known.x; }
        public int chunkZ() { return known.z; }
        public int size() { return pieces.length; }
        public boolean isEmpty() { return pieces.length == 0; }
        public boolean intersects(int cx, int cz) { return known.intersects(cx, cz); }
        public StructureBoundingBox bounds() { return known.bounds(); }
        public NBTTagCompound piece(int index) { return pieces[index].save(); }

        public StructureBoundingBox writeBounds() {
            if (isEmpty()) throw new IllegalStateException("Empty structure has no write bounds");
            return new StructureBoundingBox(writes);
        }

        public StructureBoundingBox readBounds() {
            if (isEmpty()) throw new IllegalStateException("Empty structure has no read bounds");
            return new StructureBoundingBox(reads);
        }

        private StructureBoundingBox featureBounds(boolean reads, int minimumY, int maximumY) {
            if (isEmpty()) return null;
            StructureBoundingBox result = bounds();
            int margin = reads ? 2 : 1;
            result.minX -= margin;
            result.minZ -= margin;
            result.maxX += margin;
            result.maxZ += margin;
            result.minY = minimumY;
            result.maxY = maximumY - 1;
            for (FrozenPiece piece : pieces) {
                if (piece.layers == null) continue;
                for (FFDJigsawPlacement.FrozenLayer layer : piece.layers) {
                    if (layer.feature == null) {
                        int reach = reads ? 2 : 0;
                        for (Template.EntityInfo entity : layer.entities) {
                            BlockPos pos = new BlockPos(FFDTemplatePlacement.entityPosition(piece, entity));
                            if (pos.getY() < minimumY || pos.getY() >= maximumY) continue;
                            result.minX = Math.min(result.minX, pos.getX() - reach);
                            result.maxX = Math.max(result.maxX, pos.getX() + reach);
                            result.minZ = Math.min(result.minZ, pos.getZ() - reach);
                            result.maxZ = Math.max(result.maxZ, pos.getZ() + reach);
                        }
                        continue;
                    }
                    int radius = reads ? FFDJigsawFeatures.readRadius(layer.feature) : FFDJigsawFeatures.writeRadius(layer.feature);
                    result.minX = Math.min(result.minX, piece.origin.getX() - radius);
                    result.maxX = Math.max(result.maxX, piece.origin.getX() + radius);
                    result.minZ = Math.min(result.minZ, piece.origin.getZ() - radius);
                    result.maxZ = Math.max(result.maxZ, piece.origin.getZ() + radius);
                }
            }
            return result;
        }

        public void place(FFDFeature.View source, FFDFeature.Plan plan, int ordinal, FFDFeature.Extensions extensions) {
            if (source.seed() != known.seed() || source.chunkX() != known.x || source.chunkZ() != known.z || ordinal < 0) {
                throw new IllegalArgumentException("Invalid structure source");
            }
            if (!isEmpty()) new FFDTemplatePlacement(source, extensions, settings).place(pieces, plan, ordinal);
        }

        /**
         * Actual placement bounds plus the junction and density influence.
         */
        public StructureBoundingBox referenceBounds() {
            StructureBoundingBox result = writeBounds();
            if (adjustment != null) {
                for (FrozenPiece piece : pieces) piece.addTerrainReference(result, adjustment);
            }
            return result;
        }

        /** An external component or substituted plant is evaluated only in its origin column. */
        public boolean needsExtensions(int targetX, int targetZ) {
            for (FrozenPiece piece : pieces) {
                if ((piece.origin.getX() >> 4) != targetX || (piece.origin.getZ() >> 4) != targetZ) continue;
                if (piece.external != null) return true;
                for (FFDJigsawPlacement.FrozenLayer layer : piece.layers) {
                    if (layer.feature != null && settings.requiresExtension(layer.feature)) return true;
                }
            }
            return false;
        }

        public void placeChunk(FFDFeature.View source, FFDFeature.Plan plan, int ordinal,
                               FFDFeature.Extensions extensions, int targetX, int targetZ) {
            if (source.seed() != known.seed() || source.chunkX() != known.x || source.chunkZ() != known.z || ordinal < 0) {
                throw new IllegalArgumentException("Invalid structure source");
            }
            if (!isEmpty()) new FFDTemplatePlacement(source, extensions, settings)
                .placeChunk(pieces, plan, ordinal, targetX, targetZ);
        }

        public NBTTagCompound save() {
            NBTTagCompound result = known.header();
            if (isEmpty()) {
                result.setByte("P", (byte) 0);
            } else {
                NBTTagList entries = new NBTTagList();
                for (FrozenPiece piece : pieces)
                    entries.appendTag(FFDStructureRecords.compactJigsawPiece(piece.save()));
                FFDStructureRecords.writePieces(result, entries);
            }
            return result;
        }
    }
}
