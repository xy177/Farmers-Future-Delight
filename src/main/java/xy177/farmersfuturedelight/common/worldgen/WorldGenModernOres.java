package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.block.Block;
import net.minecraft.block.BlockSilverfish;
import net.minecraft.block.BlockStone;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import xy177.farmersfuturedelight.api.IntIntFunction;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDDeepslateOreCompat;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.noise.FFDXoroshiroRandom;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;

import javax.annotation.Nullable;
import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

public final class WorldGenModernOres {
    private static final int MIN_Y = FFDModernWorldgenData.MIN_Y;
    private static final int MAX_Y = FFDModernWorldgenData.MIN_Y
            + FFDModernWorldgenData.HEIGHT - 1;

    private static final ThreadLocal<Int2ObjectOpenHashMap<double[]>> SPHERE_FACTORS =
        ThreadLocal.withInitial(Int2ObjectOpenHashMap::new);
    // A terrain pass reuses its largest vein. Recursive or concurrent calls must never
    // overwrite a caller's spheres while block callbacks are still reading them.
    private final AtomicReference<GeometryScratch> freeGeometry = new AtomicReference<>();

    private final long worldSeed;
    private final FFDModernStoneProvider stones;

    private static double[] sphereFactors(int size) {
        Int2ObjectOpenHashMap<double[]> cache = SPHERE_FACTORS.get();
        double[] factors = cache.get(size);
        if (factors != null) return factors;
        factors = new double[size * 2];
        for (int i = 0; i < size; ++i) {
            float progress = i / (float) size;
            factors[i] = progress;
            factors[size + i] = Math.sin(Math.PI * progress) + 1.0D;
        }
        cache.put(size, factors);
        return factors;
    }

    @Nullable
    private static double[] geometry(int originX, int originY, int originZ, int size,
                                     FFDXoroshiroRandom random, @Nullable double[] spheres,
                                     @Nullable Access target, int minimumY, int maximumY) {
        float angle = random.nextFloat() * (float) Math.PI;
        float horizontalRadius = size / 8.0F;
        double dx = Math.sin(angle) * horizontalRadius;
        double dz = Math.cos(angle) * horizontalRadius;
        double startX = originX + dx, endX = originX - dx;
        double startZ = originZ + dz, endZ = originZ - dz;
        double startY = originY + random.nextInt(3) - 2;
        double endY = originY + random.nextInt(3) - 2;
        double maximumRadius = size / 16.0D + 0.5D;
        if (target != null && (Math.max(startX, endX) + maximumRadius < target.targetMinX()
            || Math.min(startX, endX) - maximumRadius > target.targetMaxX() + 1.0D
            || Math.max(startZ, endZ) + maximumRadius < target.targetMinZ()
            || Math.min(startZ, endZ) - maximumRadius > target.targetMaxZ() + 1.0D
            || Math.max(startY, endY) + maximumRadius < minimumY
            || Math.min(startY, endY) - maximumRadius > maximumY + 1.0D)) {
            // The coarse test has already admitted this attempt. Each unused radius still costs one draw.
            random.consume(size);
            return null;
        }
        if (spheres == null || spheres.length < size * 4) spheres = new double[size * 4];
        double[] factors = sphereFactors(size);
        double smallestRadius = Double.POSITIVE_INFINITY, largestRadius = 0.0D;

        for (int index = 0; index < size; index++) {
            double progress = factors[index];
            double centerX = lerp(progress, startX, endX);
            double centerY = lerp(progress, startY, endY);
            double centerZ = lerp(progress, startZ, endZ);
            double randomScale = random.nextDouble() * size / 16.0D;
            double radius = (factors[size + index] * randomScale + 1.0D) / 2.0D;
            smallestRadius = Math.min(smallestRadius, radius);
            largestRadius = Math.max(largestRadius, radius);
            int offset = index * 4;
            spheres[offset] = centerX;
            spheres[offset + 1] = centerY;
            spheres[offset + 2] = centerZ;
            spheres[offset + 3] = radius;
        }

        removeContainedSpheres(spheres, size, smallestRadius, largestRadius);
        return spheres;
    }

    public static void removeContainedSpheres(double[] spheres, int size) {
        removeContainedSpheres(spheres, size, 0.0D, Double.POSITIVE_INFINITY);
    }

    private static void removeContainedSpheres(double[] spheres, int size, double minimumRadius, double maximumRadius) {
        for (int first = 0; first < (size - 1) * 4; first += 4) {
            double radius = spheres[first + 3];
            if (radius <= 0.0D) continue;
            double x = spheres[first], y = spheres[first + 1], z = spheres[first + 2];
            // Generated centers advance monotonically on every axis. Once even the largest
            // radius difference cannot span the separation, no later sphere can be contained.
            // Callers with unordered centers use the public unbounded overload.
            double limit = Math.max(radius - minimumRadius, maximumRadius - radius);
            double limitSquared = limit * limit;
            for (int second = first + 4; second < size * 4; second += 4) {
                double other = spheres[second + 3];
                if (other <= 0.0D) continue;
                double dx = x - spheres[second];
                double dy = y - spheres[second + 1];
                double dz = z - spheres[second + 2];
                double distance = dx * dx + dy * dy + dz * dz;
                if (distance >= limitSquared && maximumRadius != Double.POSITIVE_INFINITY) break;
                double delta = radius - other;
                if (delta * delta <= distance) continue;
                if (delta > 0.0D) {
                    spheres[second + 3] = -1.0D;
                } else {
                    // A retired first sphere can no longer remove any positive second radius.
                    spheres[first + 3] = -1.0D;
                    break;
                }
            }
        }
    }

    public WorldGenModernOres(long worldSeed, FFDModernStoneProvider stones) {
        this.worldSeed = worldSeed;
        this.stones = stones;
    }

    private GeometryScratch acquireGeometry() {
        GeometryScratch scratch = freeGeometry.getAndSet(null);
        return scratch == null ? new GeometryScratch() : scratch;
    }

    public void generateChunk(int chunkX, int chunkZ, Access access) {
        generateChunk(chunkX, chunkZ, access, null);
    }

    public void generateChunk(int chunkX, int chunkZ, Access access, @Nullable SurfacePlan plan) {
        int originRadius = originRadius();
        if (plan != null && (plan.chunkX != chunkX || plan.chunkZ != chunkZ || plan.radius != originRadius
                || plan.seed != worldSeed)) throw new IllegalArgumentException("Foreign ore surface plan");
        for (int originChunkX = chunkX - originRadius;
             originChunkX <= chunkX + originRadius; originChunkX++) {
            for (int originChunkZ = chunkZ - originRadius;
                 originChunkZ <= chunkZ + originRadius; originChunkZ++) {
                generateFromOrigin(originChunkX, originChunkZ, access, plan);
            }
        }
    }

    public void generateFromOrigin(int chunkX, int chunkZ, Access access) {
        generateFromOrigin(chunkX, chunkZ, access, null);
    }

    private void generateFromOrigin(int chunkX, int chunkZ, Access access, @Nullable SurfacePlan plan) {
        placeCount(chunkX, chunkZ, 0x01L, FFDConfig.modernDirtCount,
                HeightRange.DIRT, Vein.DIRT, 33, 0.0F, Filter.ANY, access);
        placeCount(chunkX, chunkZ, 0x02L, FFDConfig.modernGravelCount,
                HeightRange.GRAVEL, Vein.GRAVEL, 33, 0.0F, Filter.ANY, access);
        placeCount(chunkX, chunkZ, 0x03L, FFDConfig.modernGraniteLowerCount,
                HeightRange.ROCK_LOWER, Vein.GRANITE, 64, 0.0F, Filter.ANY, access);
        placeRarity(chunkX, chunkZ, 0x04L, FFDConfig.modernGraniteUpperRarity,
                HeightRange.ROCK_UPPER, Vein.GRANITE, 64, 0.0F, Filter.ANY, access);
        placeCount(chunkX, chunkZ, 0x05L, FFDConfig.modernDioriteLowerCount,
                HeightRange.ROCK_LOWER, Vein.DIORITE, 64, 0.0F, Filter.ANY, access);
        placeRarity(chunkX, chunkZ, 0x06L, FFDConfig.modernDioriteUpperRarity,
                HeightRange.ROCK_UPPER, Vein.DIORITE, 64, 0.0F, Filter.ANY, access);
        placeCount(chunkX, chunkZ, 0x07L, FFDConfig.modernAndesiteLowerCount,
                HeightRange.ROCK_LOWER, Vein.ANDESITE, 64, 0.0F, Filter.ANY, access);
        placeRarity(chunkX, chunkZ, 0x08L, FFDConfig.modernAndesiteUpperRarity,
                HeightRange.ROCK_UPPER, Vein.ANDESITE, 64, 0.0F, Filter.ANY, access);
        if (stones.hasTuff()) {
            placeCount(chunkX, chunkZ, 0x09L, FFDConfig.modernTuffCount,
                    HeightRange.TUFF, Vein.TUFF, 64, 0.0F, Filter.ANY, access);
        }

        placeCount(chunkX, chunkZ, 0x11L, FFDConfig.modernCoalUpperCount,
                HeightRange.COAL_UPPER, Vein.COAL, 17, 0.0F, Filter.ANY, access);
        placeCount(chunkX, chunkZ, 0x12L, FFDConfig.modernCoalLowerCount,
                HeightRange.COAL_LOWER, Vein.COAL, 17, 0.5F, Filter.ANY, access);
        placeCount(chunkX, chunkZ, 0x13L, FFDConfig.modernIronUpperCount,
                HeightRange.IRON_UPPER, Vein.IRON, 9, 0.0F, Filter.ANY, access);
        placeCount(chunkX, chunkZ, 0x14L, FFDConfig.modernIronMiddleCount,
                HeightRange.IRON_MIDDLE, Vein.IRON, 9, 0.0F, Filter.ANY, access);
        placeCount(chunkX, chunkZ, 0x15L, FFDConfig.modernIronSmallCount,
                HeightRange.IRON_SMALL, Vein.IRON, 4, 0.0F, Filter.ANY, access);
        placeCount(chunkX, chunkZ, 0x16L, FFDConfig.modernGoldCount,
                HeightRange.GOLD, Vein.GOLD, 9, 0.5F, Filter.ANY, access);
        placeRandomCount(chunkX, chunkZ, 0x17L, FFDConfig.modernGoldLowerMaxCount,
                HeightRange.GOLD_LOWER, Vein.GOLD, 9, 0.5F, Filter.ANY, access);
        placeSurface(chunkX, chunkZ, SurfaceOre.EXTRA_GOLD, access, plan);
        placeCount(chunkX, chunkZ, 0x19L, FFDConfig.modernRedstoneCount,
                HeightRange.REDSTONE, Vein.REDSTONE, 8, 0.0F, Filter.ANY, access);
        placeCount(chunkX, chunkZ, 0x1AL, FFDConfig.modernRedstoneLowerCount,
                HeightRange.REDSTONE_LOWER,
                Vein.REDSTONE, 8, 0.0F, Filter.ANY, access);
        placeCount(chunkX, chunkZ, 0x1BL, FFDConfig.modernDiamondCount,
                HeightRange.DIAMOND,
                Vein.DIAMOND, 4, 0.5F, Filter.ANY, access);
        placeCount(chunkX, chunkZ, 0x1CL, FFDConfig.modernDiamondBuriedCount,
                HeightRange.DIAMOND,
                Vein.DIAMOND, 8, 1.0F, Filter.ANY, access);
        placeRarity(chunkX, chunkZ, 0x1DL, FFDConfig.modernDiamondLargeRarity,
                HeightRange.DIAMOND,
                Vein.DIAMOND, 12, 0.7F, Filter.ANY, access);
        if (FFDConfig.modernDiamondCount > 0) {
            placeCount(chunkX, chunkZ, 0x23L, 2,
                    HeightRange.ICE_DIAMOND, Vein.DIAMOND, 8, 0.5F, Filter.ICE_CAVES, access);
        }
        placeCount(chunkX, chunkZ, 0x1EL, FFDConfig.modernLapisCount,
                HeightRange.LAPIS, Vein.LAPIS, 7, 0.0F, Filter.ANY, access);
        placeCount(chunkX, chunkZ, 0x1FL, FFDConfig.modernLapisBuriedCount,
                HeightRange.LAPIS_BURIED, Vein.LAPIS, 7, 1.0F, Filter.ANY, access);
        if (stones.hasCopperOre()) {
            placeCount(chunkX, chunkZ, 0x20L, FFDConfig.modernCopperCount,
                    HeightRange.COPPER, Vein.COPPER, 10, 0.0F, Filter.ANY, access);
        }
        placeSurface(chunkX, chunkZ, SurfaceOre.EMERALD, access, plan);
        if (stones.hasDeepBase()) {
            placeSurface(chunkX, chunkZ, SurfaceOre.INFESTED, access, plan);
        }
        if (stones.hasDeepBase()) {
            for (FFDDeepslateOreCompat.Generation generation
                    : FFDDeepslateOreCompat.generations()) {
                placeCompatCount(chunkX, chunkZ, generation, access);
            }
        }
    }

    public static int originRadius() {
        return Math.max(1, (maximumReach(scaledSize(64)) + 15) / 16);
    }

    private enum SurfaceOre {
        EXTRA_GOLD(0x18L, () -> FFDConfig.modernGoldExtraCount, HeightRange.uniform(32, 256), Vein.GOLD, 9, Filter.BADLANDS),
        EMERALD(0x21L, () -> FFDConfig.modernEmeraldCount, HeightRange.trapezoid(-16, 480), Vein.EMERALD, 3, Filter.MOUNTAIN),
        INFESTED(0x22L, () -> FFDConfig.modernInfestedCount, HeightRange.uniform(MIN_Y, 63), Vein.INFESTED, 9, Filter.MOUNTAIN);

        static final SurfaceOre[] ORDER = values();
        final long salt;
        final IntSupplier count;
        final HeightRange height;
        final Vein vein;
        final int size;
        final Filter filter;

        SurfaceOre(long salt, IntSupplier count, HeightRange height, Vein vein, int size, Filter filter) {
            this.salt = salt;
            this.count = count;
            this.height = height;
            this.vein = vein;
            this.size = size;
            this.filter = filter;
        }
    }

    public static final class SurfacePlan {
        private final long seed;
        private final int chunkX, chunkZ, radius, width;
        private final double[][][] veins;

        private SurfacePlan(long seed, int x, int z, int radius) {
            this.seed = seed;
            chunkX = x;
            chunkZ = z;
            this.radius = radius;
            width = radius * 2 + 1;
            veins = new double[width * width * SurfaceOre.ORDER.length][][];
        }

        private int index(int x, int z, SurfaceOre ore) {
            return ((x - chunkX + radius) * width + z - chunkZ + radius) * SurfaceOre.ORDER.length + ore.ordinal();
        }

        public void writeFrozen(DataOutput out) throws IOException {
            out.writeLong(seed);
            out.writeInt(chunkX);
            out.writeInt(chunkZ);
            out.writeInt(radius);
            for (double[][] group : veins) {
                out.writeInt(group == null ? 0 : group.length);
                if (group != null) {
                    for (double[] geometry : group) for (double value : geometry) out.writeDouble(value);
                }
            }
        }

        public static SurfacePlan readFrozen(DataInput in, long seed, int x, int z) throws IOException {
            int radius = originRadius();
            if (in.readLong() != seed || in.readInt() != x || in.readInt() != z || in.readInt() != radius) {
                throw new IOException("Foreign ore surface plan");
            }
            SurfacePlan plan = new SurfacePlan(seed, x, z, radius);
            for (int i = 0; i < plan.veins.length; i++) {
                int count = in.readInt();
                if (count == 0) continue;
                SurfaceOre ore = SurfaceOre.ORDER[i % SurfaceOre.ORDER.length];
                if (count < 0 || count > ore.count.getAsInt() || i == plan.index(x, z, ore)) {
                    throw new IOException("Invalid frozen ore attempts");
                }
                int origin = i / SurfaceOre.ORDER.length;
                int minX = (x - radius + origin / plan.width) << 4;
                int minZ = (z - radius + origin % plan.width) << 4;
                int size = scaledSize(ore.size), length = size * 4, reach = maximumReach(size);
                double[][] group = plan.veins[i] = new double[count][];
                for (int j = 0; j < count; j++) {
                    double[] geometry = group[j] = new double[length];
                    for (int k = 0; k < length; k += 4) {
                        double sx = geometry[k] = in.readDouble();
                        double sy = geometry[k + 1] = in.readDouble();
                        double sz = geometry[k + 2] = in.readDouble();
                        double r = geometry[k + 3] = in.readDouble();
                        if (!(sx >= minX - reach && sx <= minX + 15 + reach
                                && sz >= minZ - reach && sz <= minZ + 15 + reach
                                && sy >= ore.height.minimum - 2 && sy <= ore.height.maximum
                                && (r == -1.0D || r >= 0.5D && r <= 0.5D + size / 16.0D))) {
                            throw new IOException("Invalid frozen ore geometry");
                        }
                    }
                }
            }
            return plan;
        }
    }

    private void releaseGeometry(GeometryScratch scratch) {
        freeGeometry.lazySet(scratch);
    }

    /**
     * Resolved configurable outputs of enabled veins in the ORE pass.
     */
    public void visitConfiguredMaterials(Consumer<IBlockState> output) {
        if (FFDConfig.modernTuffCount > 0 && stones.hasTuff()) output.accept(stones.tuff());
        boolean copper = FFDConfig.modernCopperCount > 0 && stones.hasCopperOre();
        if (copper) output.accept(stones.normalCopperOre());
        if (!stones.hasDeepBase()) return;
        boolean coal = FFDConfig.modernCoalUpperCount > 0 || FFDConfig.modernCoalLowerCount > 0;
        boolean iron = FFDConfig.modernIronUpperCount > 0 || FFDConfig.modernIronMiddleCount > 0
            || FFDConfig.modernIronSmallCount > 0;
        boolean gold = FFDConfig.modernGoldCount > 0 || FFDConfig.modernGoldLowerMaxCount > 0;
        boolean redstone = FFDConfig.modernRedstoneCount > 0 || FFDConfig.modernRedstoneLowerCount > 0;
        boolean diamond = FFDConfig.modernDiamondCount > 0 || FFDConfig.modernDiamondBuriedCount > 0
            || FFDConfig.modernDiamondLargeRarity > 0;
        boolean lapis = FFDConfig.modernLapisCount > 0 || FFDConfig.modernLapisBuriedCount > 0;
        if (coal) output.accept(stones.coalOre());
        if (iron) output.accept(stones.ironOre());
        if (copper) output.accept(stones.copperOre());
        if (gold || FFDConfig.modernGoldExtraCount > 0) output.accept(stones.goldOre());
        if (redstone) output.accept(stones.redstoneOre());
        if (diamond) output.accept(stones.diamondOre());
        if (lapis) output.accept(stones.lapisOre());
        if (FFDConfig.isContentEnabled("ice_caves") && (coal || iron || copper || gold || redstone || diamond || lapis)) {
            output.accept(stones.deepslate());
        }
        if (FFDConfig.modernEmeraldCount > 0) output.accept(stones.emeraldOre());
        if (FFDConfig.modernInfestedCount > 0) output.accept(stones.infestedDeepslate());
        for (FFDDeepslateOreCompat.Generation generation : FFDDeepslateOreCompat.generations()) {
            if (generation.count() > 0) output.accept(generation.state());
        }
    }

    public void placeCount(int chunkX, int chunkZ, long salt, int count,
                            HeightRange height, Vein vein, int size,
                            float discardChance, Filter filter, Access access) {
        if (count <= 0) return;
        FFDXoroshiroRandom random = random(chunkX, chunkZ, salt);
        placeAttempts(chunkX, chunkZ, count, height, vein, size,
                discardChance, filter, access, random);
    }

    public void placeRandomCount(int chunkX, int chunkZ, long salt, int maximumCount,
                                  HeightRange height, Vein vein, int size,
                                  float discardChance, Filter filter, Access access) {
        if (maximumCount <= 0) return;
        FFDXoroshiroRandom random = random(chunkX, chunkZ, salt);
        int count = random.nextInt(maximumCount + 1);
        placeAttempts(chunkX, chunkZ, count, height, vein, size,
                discardChance, filter, access, random);
    }

    public void placeRarity(int chunkX, int chunkZ, long salt, int rarity,
                             HeightRange height, Vein vein, int size,
                             float discardChance, Filter filter, Access access) {
        if (rarity <= 0) return;
        FFDXoroshiroRandom random = random(chunkX, chunkZ, salt);
        if (random.nextInt(rarity) != 0) {
            return;
        }
        placeAttempts(chunkX, chunkZ, 1, height, vein, size,
                discardChance, filter, access, random);
    }

    public void placeAttempts(int chunkX, int chunkZ, int count, HeightRange height,
                               Vein vein, int size, float discardChance,
                               Filter filter, Access access, FFDXoroshiroRandom random) {
        int scaledSize = scaledSize(size);
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;
        WorldGenVerticalCaveBiomes.Access caves = access.caveBiomes();
        boolean hasIceCaves = count > 0 && filter != Filter.BADLANDS && filter != Filter.MOUNTAIN
                && caves.containsPlanningBiome(chunkX, chunkZ, FFDVerticalBiome.ICE_CAVES);
        if (filter == Filter.ICE_CAVES && !hasIceCaves) return;
        for (int attempt = 0; attempt < count; attempt++) {
            int x = startX + random.nextInt(16);
            int y = height.sample(random);
            int z = startZ + random.nextInt(16);
            boolean iceCave = hasIceCaves && caves.getBiome(x, y, z) == FFDVerticalBiome.ICE_CAVES;
            if (filter == Filter.ICE_CAVES ? !iceCave
                    : filter != Filter.ANY && !filter.matches(access.getBiome(x, z))) continue;
            if (iceCave && (vein == Vein.DIRT || vein == Vein.GRANITE)) continue;
            if (iceCave && vein.clearsIceForOre()) {
                generateVein(x, y, z, scaledSize(20), Vein.ICE_ORE_HOST, 0.0F, access, random, true);
            }
            generateVein(x, y, z, scaledSize, vein, discardChance, access, random, iceCave);
        }
    }

    public void placeCompatCount(int chunkX, int chunkZ,
                                  FFDDeepslateOreCompat.Generation generation, Access access) {
        FFDXoroshiroRandom random = random(chunkX, chunkZ, generation.salt());
        int count = generation.count();
        int size = scaledSize(generation.size());
        HeightRange height = new HeightRange(generation.minY(), generation.maxY(),
            generation.trapezoid(), generation.plateau());
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;
        for (int attempt = 0; attempt < count; attempt++) {
            int x = startX + random.nextInt(16);
            int y = height.sample(random);
            int z = startZ + random.nextInt(16);
            generateCompatVein(x, y, z, size, generation.state(), MIN_Y,
                    -1, generation.discardChance(), access, random);
        }
    }

    public SurfacePlan captureSurface(int chunkX, int chunkZ, IntIntFunction<Biome> biomeAt) {
        int radius = originRadius();
        SurfacePlan plan = new SurfacePlan(worldSeed, chunkX, chunkZ, radius);
        int minX = chunkX << 4, minZ = chunkZ << 4;
        for (int cx = chunkX - radius; cx <= chunkX + radius; cx++) {
            for (int cz = chunkZ - radius; cz <= chunkZ + radius; cz++) {
                if (cx == chunkX && cz == chunkZ) continue;
                for (SurfaceOre ore : SurfaceOre.ORDER) {
                    if (ore == SurfaceOre.INFESTED && !stones.hasDeepBase()) continue;
                    int count = ore.count.getAsInt();
                    if (count <= 0) continue;
                    FFDXoroshiroRandom random = random(cx, cz, ore.salt);
                    int size = scaledSize(ore.size);
                    ObjectArrayList<double[]> veins = null;
                    for (int attempt = 0; attempt < count; attempt++) {
                        int x = (cx << 4) + random.nextInt(16);
                        int y = ore.height.sample(random);
                        int z = (cz << 4) + random.nextInt(16);
                        if (!ore.filter.matches(biomeAt.apply(x, z))
                                || !reaches(x, y, z, size, minX, minX + 15, minZ, minZ + 15)) continue;
                        if (veins == null) veins = new ObjectArrayList<>(2);
                        veins.add(geometry(x, y, z, size, random, null, null, MIN_Y, MAX_Y));
                    }
                    if (veins != null) plan.veins[plan.index(cx, cz, ore)] = veins.toArray(new double[veins.size()][]);
                }
            }
        }
        return plan;
    }

    private void placeSurface(int x, int z, SurfaceOre ore, Access access, @Nullable SurfacePlan plan) {
        if (plan == null || x == plan.chunkX && z == plan.chunkZ) {
            placeCount(x, z, ore.salt, ore.count.getAsInt(), ore.height, ore.vein, ore.size, 0.0F, ore.filter, access);
            return;
        }
        double[][] veins = plan.veins[plan.index(x, z, ore)];
        if (veins != null) {
            GeometryScratch scratch = acquireGeometry();
            try {
                for (double[] spheres : veins) {
                    placeGeometry(spheres, spheres.length >> 2, ore.vein, 0.0F, access, null, false, scratch);
                }
            } finally {
                releaseGeometry(scratch);
            }
        }
    }

    private static boolean reaches(int x, int y, int z, int size, int minX, int maxX, int minZ, int maxZ) {
        int reach = maximumReach(size);
        return x + reach >= minX && x - reach <= maxX && z + reach >= minZ && z - reach <= maxZ
                && y + reach >= MIN_Y && y - reach <= MAX_Y;
    }

    public void generateCompatVein(int originX, int originY, int originZ, int size,
                                    IBlockState replacement, int minimumY, int maximumY,
                                    float discardChance, Access access,
                                    FFDXoroshiroRandom random) {
        int reach = maximumReach(size);
        if (originX + reach < access.targetMinX() || originX - reach > access.targetMaxX()
                || originZ + reach < access.targetMinZ() || originZ - reach > access.targetMaxZ()
                || originY + reach < minimumY || originY - reach > maximumY) {
            return;
        }
        GeometryScratch scratch = acquireGeometry();
        try {
            double[] spheres = geometry(originX, originY, originZ, size, random, scratch.spheres,
                access, minimumY, maximumY);
            if (spheres == null) return;
            scratch.spheres = spheres;
            int targetMinX = access.targetMinX(), targetMaxX = access.targetMaxX();
            int targetMinZ = access.targetMinZ(), targetMaxZ = access.targetMaxZ();
            IBlockState lastHost = null;
            boolean lastIsDeepslate = false;
            for (int index = 0; index < size; index++) {
                int offset = index * 4;
                double radius = spheres[offset + 3];
                if (radius < 0.0D) {
                    continue;
                }
                double centerX = spheres[offset];
                double centerY = spheres[offset + 1];
                double centerZ = spheres[offset + 2];
                int minX = Math.max(targetMinX, floor(centerX - radius));
                int maxX = Math.min(targetMaxX, floor(centerX + radius));
                int minY = Math.max(minimumY, floor(centerY - radius));
                int maxY = Math.min(maximumY, floor(centerY + radius));
                int minZ = Math.max(targetMinZ, floor(centerZ - radius));
                int maxZ = Math.min(targetMaxZ, floor(centerZ + radius));
                if (minX > maxX || minY > maxY || minZ > maxZ) continue;
                double[] ySquared = scratch.ySquares(minY, maxY, centerY, radius);
                double[] zSquared = scratch.zSquares(minZ, maxZ, centerZ, radius);
                for (int x = minX; x <= maxX; x++) {
                    double normalizedX = (x + 0.5D - centerX) / radius;
                    double xSquared = normalizedX * normalizedX;
                    if (xSquared >= 1.0D) {
                        continue;
                    }
                    for (int y = minY; y <= maxY; y++) {
                        double xySquared = xSquared + ySquared[y - minY];
                        if (xySquared >= 1.0D) {
                            continue;
                        }
                        TargetRow row = access.targetRow(x, y);
                        for (int z = minZ; z <= maxZ; z++) {
                            if (xySquared + zSquared[z - minZ] >= 1.0D) {
                                continue;
                            }
                            IBlockState current = row == null ? access.getState(x, y, z) : row.getState(z);
                            if (current != lastHost) {
                                lastHost = current;
                                lastIsDeepslate = stones.isDeepslateBase(current);
                            }
                            if (lastIsDeepslate
                                && (discardChance <= 0.0F
                                || random.nextFloat() >= discardChance
                                || !isAdjacentToAir(access, x, y, z))) {
                                if (row == null) access.replaceState(x, y, z, current, replacement);
                                else row.replaceState(z, current, replacement);
                            }
                        }
                    }
                }
            }
        } finally {
            releaseGeometry(scratch);
        }
    }

    public void generateVein(int originX, int originY, int originZ, int size,
                              Vein vein, float discardChance, Access access,
                              FFDXoroshiroRandom random, boolean iceCave) {
        if (!reaches(originX, originY, originZ, size, access.targetMinX(), access.targetMaxX(),
                access.targetMinZ(), access.targetMaxZ())) return;
        GeometryScratch scratch = acquireGeometry();
        try {
            double[] spheres = geometry(originX, originY, originZ, size, random,
                scratch.spheres, access, MIN_Y, MAX_Y);
            if (spheres == null) return;
            scratch.spheres = spheres;
            placeGeometry(spheres, size, vein, discardChance, access, random, iceCave, scratch);
        } finally {
            releaseGeometry(scratch);
        }
    }

    private void placeGeometry(double[] spheres, int size, Vein vein, float discardChance, Access access,
                               @Nullable FFDXoroshiroRandom random, boolean iceCave, GeometryScratch scratch) {
        // Exposure checks consume a draw for every eligible visit. Only a fixed
        // replacement in an exclusively owned column can skip sphere overlaps.
        Coverage coverage = discardChance == 0.0F && access.canSkipRepeatedCells() ? scratch.coverage() : null;
        int pass = coverage == null ? 0 : coverage.next();
        int targetMinX = access.targetMinX(), targetMaxX = access.targetMaxX();
        int targetMinZ = access.targetMinZ(), targetMaxZ = access.targetMaxZ();
        IBlockState lastHost = null, lastReplacement = null;
        boolean lastBelowTransition = false;
        for (int index = 0; index < size; index++) {
            int offset = index * 4;
            double radius = spheres[offset + 3];
            if (radius < 0.0D) {
                continue;
            }
            double centerX = spheres[offset];
            double centerY = spheres[offset + 1];
            double centerZ = spheres[offset + 2];
            int minX = Math.max(targetMinX, floor(centerX - radius));
            int maxX = Math.min(targetMaxX, floor(centerX + radius));
            int minY = Math.max(MIN_Y, floor(centerY - radius));
            int maxY = Math.min(MAX_Y, floor(centerY + radius));
            int minZ = Math.max(targetMinZ, floor(centerZ - radius));
            int maxZ = Math.min(targetMaxZ, floor(centerZ + radius));
            if (minX > maxX || minY > maxY || minZ > maxZ) continue;
            double[] ySquared = scratch.ySquares(minY, maxY, centerY, radius);
            double[] zSquared = scratch.zSquares(minZ, maxZ, centerZ, radius);

            for (int x = minX; x <= maxX; x++) {
                double normalizedX = (x + 0.5D - centerX) / radius;
                double xSquared = normalizedX * normalizedX;
                if (xSquared >= 1.0D) {
                    continue;
                }
                for (int y = minY; y <= maxY; y++) {
                    double xySquared = xSquared + ySquared[y - minY];
                    if (xySquared >= 1.0D) {
                        continue;
                    }
                    TargetRow row = access.targetRow(x, y);
                    // The ice-cave host rules use only the Y=4 transition.
                    boolean belowTransition = iceCave && y < 4;
                    int firstZ = minZ, lastZ = maxZ, unseen = 0;
                    if (coverage != null) {
                        firstZ = firstInside(zSquared, minZ, maxZ, xySquared);
                        if (firstZ > maxZ) continue;
                        lastZ = lastInside(zSquared, minZ, firstZ, maxZ, xySquared);
                        unseen = coverage.unseen(pass, x, y, targetMinZ, firstZ, lastZ);
                        if (unseen == 0) continue;
                        firstZ = targetMinZ + Integer.numberOfTrailingZeros(unseen);
                    }
                    for (int z = firstZ; z <= lastZ;
                         z = coverage == null ? z + 1 : targetMinZ + Integer.numberOfTrailingZeros(unseen)) {
                        if (coverage == null) {
                            if (xySquared + zSquared[z - minZ] >= 1.0D) continue;
                        } else {
                            unseen &= unseen - 1;
                        }
                        IBlockState current = row == null ? access.getState(x, y, z) : row.getState(z);
                        if (current != lastHost || belowTransition != lastBelowTransition) {
                            lastHost = current;
                            lastBelowTransition = belowTransition;
                            lastReplacement = replacement(current, vein, y, iceCave);
                        }
                        IBlockState replacement = lastReplacement;
                        if (replacement == null || discardChance > 0.0F
                                && random.nextFloat() < discardChance
                                && isAdjacentToAir(access, x, y, z)) {
                            continue;
                        }
                        if (row == null) access.replaceState(x, y, z, current, replacement);
                        else row.replaceState(z, current, replacement);
                    }
                }
            }
        }
    }

    // The inside cells form a contiguous Z interval. Keep the exact original sum and
    // comparison at the boundaries to preserve sphere membership at floating-point ties.
    private static int firstInside(double[] squares, int minZ, int maxZ, double xySquared) {
        int z = minZ;
        while (z <= maxZ && xySquared + squares[z - minZ] >= 1.0D) ++z;
        return z;
    }

    private static int lastInside(double[] squares, int minZ, int firstZ, int maxZ, double xySquared) {
        int z = maxZ;
        while (z >= firstZ && xySquared + squares[z - minZ] >= 1.0D) --z;
        return z;
    }

    public IBlockState replacement(IBlockState current, Vein vein, int y, boolean iceCave) {
        Block block = current.getBlock();
        boolean deep = stones.isDeepBase(current);
        boolean baseStone = block == Blocks.STONE || deep;
        boolean iceHost = iceCave && (block == Blocks.PACKED_ICE || block == FFDBlocks.CALCITE);
        boolean tuff = iceCave && stones.hasTuff() && block == stones.tuff().getBlock();
        if (vein == Vein.ICE_ORE_HOST) {
            if (!iceHost && !tuff) return null;
            return y < 4 && stones.hasDeepBase() ? stones.deepslate() : Blocks.STONE.getDefaultState();
        }
        if (iceHost && (vein == Vein.GRAVEL || vein == Vein.ANDESITE || vein == Vein.DIORITE)) {
            baseStone = true;
        }
        if (tuff) {
            baseStone = true;
            deep = y < 4 && stones.hasDeepBase();
        }
        if (!baseStone) {
            return null;
        }
        switch (vein) {
            case DIRT:
                return Blocks.DIRT.getDefaultState();
            case GRAVEL:
                return Blocks.GRAVEL.getDefaultState();
            case GRANITE:
                return HostStates.GRANITE;
            case DIORITE:
                return HostStates.DIORITE;
            case ANDESITE:
                return HostStates.ANDESITE;
            case TUFF:
                return stones.tuff();
            case COAL:
                return deep ? stones.coalOre()
                        : Blocks.COAL_ORE.getDefaultState();
            case IRON:
                return deep ? stones.ironOre()
                        : Blocks.IRON_ORE.getDefaultState();
            case COPPER:
                IBlockState copper = stones.normalCopperOre();
                if (copper == null) {
                    return null;
                }
                return deep ? stones.copperOre() : copper;
            case GOLD:
                return deep ? stones.goldOre()
                        : Blocks.GOLD_ORE.getDefaultState();
            case REDSTONE:
                return deep ? stones.redstoneOre()
                        : Blocks.REDSTONE_ORE.getDefaultState();
            case LAPIS:
                return deep ? stones.lapisOre()
                        : Blocks.LAPIS_ORE.getDefaultState();
            case DIAMOND:
                return deep ? stones.diamondOre()
                        : Blocks.DIAMOND_ORE.getDefaultState();
            case EMERALD:
                return deep ? stones.emeraldOre()
                        : Blocks.EMERALD_ORE.getDefaultState();
            case INFESTED:
                return deep ? stones.infestedDeepslate()
                    : HostStates.INFESTED;
            default:
                return null;
        }
    }

    public interface Access {
        /**
         * One 16 x 16 target column, with no externally observable repeated writes.
         */
        default boolean canSkipRepeatedCells() {
            return false;
        }

        /**
         * A reusable cursor for an exclusively owned target row, valid until the next bind. All coordinates are absolute.
         */
        @Nullable
        default TargetRow targetRow(int x, int y) {
            return null; }

        IBlockState getState(int x, int y, int z);

        void setState(int x, int y, int z, IBlockState state);

        default void replaceState(int x, int y, int z, IBlockState current, IBlockState replacement) {
            setState(x, y, z, replacement);
        }

        Biome getBiome(int x, int z);
        WorldGenVerticalCaveBiomes.Access caveBiomes();

        int targetMinX();

        int targetMaxX();

        int targetMinZ();

        int targetMaxZ();
    }

    public interface TargetRow {
        IBlockState getState(int z);

        void replaceState(int z, IBlockState current, IBlockState replacement);
    }

    public static boolean isAdjacentToAir(Access access, int x, int y, int z) {
        return access.getState(x - 1, y, z).getBlock() == Blocks.AIR
                || access.getState(x + 1, y, z).getBlock() == Blocks.AIR
                || access.getState(x, y - 1, z).getBlock() == Blocks.AIR
                || access.getState(x, y + 1, z).getBlock() == Blocks.AIR
                || access.getState(x, y, z - 1).getBlock() == Blocks.AIR
                || access.getState(x, y, z + 1).getBlock() == Blocks.AIR;
    }

    public FFDXoroshiroRandom random(int chunkX, int chunkZ, long salt) {
        long mixed = mix64(worldSeed ^ salt * 0x9E3779B97F4A7C15L
                ^ (long) chunkX * 341873128712L ^ (long) chunkZ * 132897987541L);
        return new FFDXoroshiroRandom(mixed);
    }

    public static int scaledSize(int size) {
        return Math.max(1, Math.round(size * FFDConfig.modernOreVeinSizePercent / 100.0F));
    }

    public static int maximumReach(int size) {
        return (int) Math.ceil(size / 8.0D + size / 16.0D + 1.0D);
    }

    public static double lerp(double amount, double start, double end) {
        return start + amount * (end - start);
    }

    public static int floor(double value) {
        int integer = (int) value;
        return value < integer ? integer - 1 : integer;
    }

    public static long mix64(long value) {
        value = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
        value = (value ^ value >>> 27) * 0x94D049BB133111EBL;
        return value ^ value >>> 31;
    }

    private static final class HostStates {
        static final IBlockState GRANITE = Blocks.STONE.getDefaultState()
                                                       .withProperty(BlockStone.VARIANT, BlockStone.EnumType.GRANITE);
        static final IBlockState DIORITE = Blocks.STONE.getDefaultState()
                                                       .withProperty(BlockStone.VARIANT, BlockStone.EnumType.DIORITE);
        static final IBlockState ANDESITE = Blocks.STONE.getDefaultState()
                                                        .withProperty(BlockStone.VARIANT, BlockStone.EnumType.ANDESITE);
        static final IBlockState INFESTED = Blocks.MONSTER_EGG.getDefaultState()
                                                              .withProperty(BlockSilverfish.VARIANT, BlockSilverfish.EnumType.STONE);
    }

    private static final class GeometryScratch {
        double[] spheres;
        private double[] ys = new double[16];
        private double[] zs = new double[16];
        private Coverage coverage;

        private static double[] fillSquares(double[] squares, int first, int last, double center, double radius) {
            int length = last - first + 1;
            if (squares.length < length) squares = new double[length];
            for (int i = 0; i < length; ++i) {
                double normalized = (first + i + 0.5D - center) / radius;
                squares[i] = normalized * normalized;
            }
            return squares;
        }

        Coverage coverage() {
            if (coverage == null) coverage = new Coverage();
            return coverage;
        }

        double[] ySquares(int first, int last, double center, double radius) {
            return ys = fillSquares(ys, first, last, center, radius);
        }

        double[] zSquares(int first, int last, double center, double radius) {
            return zs = fillSquares(zs, first, last, center, radius);
        }
    }

    private static final class Coverage {
        // Each 16-cell row has a 16-bit visit mask and a 16-bit vein generation stamp.
        private final int[] rows = new int[(MAX_Y - MIN_Y + 1) * 16];
        private int sequence;

        int next() {
            if (++sequence == 0x10000) {
                Arrays.fill(rows, 0);
                sequence = 1;
            }
            return sequence << 16;
        }

        int unseen(int pass, int x, int y, int originZ, int firstZ, int lastZ) {
            int index = (y - MIN_Y) << 4 | (x & 15);
            int mask = ((1 << (lastZ - firstZ + 1)) - 1) << (firstZ - originZ);
            int entry = rows[index];
            int seen = (entry & 0xFFFF0000) == pass ? entry & 0xFFFF : 0;
            rows[index] = pass | seen | mask;
            return mask & ~seen;
        }
    }

    private enum Vein {
        DIRT,
        GRAVEL,
        GRANITE,
        DIORITE,
        ANDESITE,
        TUFF,
        COAL,
        IRON,
        COPPER,
        GOLD,
        REDSTONE,
        LAPIS,
        DIAMOND,
        EMERALD,
        INFESTED,
        ICE_ORE_HOST;

        boolean clearsIceForOre() {
            return this == COAL || this == IRON || this == COPPER || this == GOLD
                    || this == REDSTONE || this == LAPIS || this == DIAMOND;
        }
    }

    private enum Filter {
        ANY {
            @Override
            boolean matches(Biome biome) {
                return true;
            }
        },
        BADLANDS {
            @Override
            boolean matches(Biome biome) {
                return BiomeDictionary.hasType(biome, BiomeDictionary.Type.MESA);
            }
        },
        MOUNTAIN {
            @Override
            boolean matches(Biome biome) {
                return BiomeDictionary.hasType(biome, BiomeDictionary.Type.MOUNTAIN);
            }
        },
        ICE_CAVES {
            @Override
            boolean matches(Biome biome) {
                return false;
            }
        };

        abstract boolean matches(Biome biome);
    }

    private static final class HeightRange {
        static final HeightRange DIRT = uniform(0, 160);
        static final HeightRange GRAVEL = uniform(MIN_Y, MAX_Y);
        static final HeightRange ROCK_LOWER = uniform(0, 60);
        static final HeightRange ROCK_UPPER = uniform(64, 128);
        static final HeightRange TUFF = uniform(MIN_Y, 0);
        static final HeightRange COAL_UPPER = uniform(136, MAX_Y);
        static final HeightRange COAL_LOWER = trapezoid(0, 192);
        static final HeightRange IRON_UPPER = trapezoid(80, 384);
        static final HeightRange IRON_MIDDLE = trapezoid(-24, 56);
        static final HeightRange IRON_SMALL = uniform(MIN_Y, 72);
        static final HeightRange GOLD = trapezoid(-64, 32);
        static final HeightRange GOLD_LOWER = uniform(-64, -48);
        static final HeightRange REDSTONE = uniform(MIN_Y, 15);
        static final HeightRange REDSTONE_LOWER = trapezoid(MIN_Y - 32, MIN_Y + 32);
        static final HeightRange DIAMOND = trapezoid(MIN_Y - 80, MIN_Y + 80);
        static final HeightRange ICE_DIAMOND = uniform(MIN_Y, -4);
        static final HeightRange LAPIS = trapezoid(-32, 32);
        static final HeightRange LAPIS_BURIED = uniform(MIN_Y, 64);
        static final HeightRange COPPER = trapezoid(-16, 112);

        private final int minimum;
        private final int maximum;
        private final boolean trapezoid;
        private final int plateau;

        private HeightRange(int minimum, int maximum, boolean trapezoid, int plateau) {
            this.minimum = minimum;
            this.maximum = maximum;
            this.trapezoid = trapezoid;
            this.plateau = plateau;
        }

        static HeightRange uniform(int minimum, int maximum) {
            return new HeightRange(minimum, maximum, false, 0);
        }

        static HeightRange trapezoid(int minimum, int maximum) {
            return new HeightRange(minimum, maximum, true, 0);
        }

        int sample(FFDXoroshiroRandom random) {
            int range = maximum - minimum;
            if (!trapezoid || range <= 0 || plateau >= range) {
                return minimum + (range <= 0 ? 0 : random.nextInt(range + 1));
            }
            int middle = (range - plateau) / 2;
            return minimum + random.nextInt(range - middle + 1) + random.nextInt(middle + 1);
        }
    }
}
