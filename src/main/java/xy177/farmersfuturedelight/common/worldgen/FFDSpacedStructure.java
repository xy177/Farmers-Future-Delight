package xy177.farmersfuturedelight.common.worldgen;

import java.util.Random;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.structure.MapGenStructure;
import net.minecraft.world.gen.structure.StructureStart;

public abstract class FFDSpacedStructure extends MapGenStructure {
    private final int spacing;
    private final int spread;
    private final int salt;
    private final Region[] regions = new Region[4];
    private boolean initialized;
    boolean planning;

    final FFDStructurePlans.Rule layout(World level, FFDStructureBeard.Adjustment adjustment, boolean zFirst) {
        world = level;
        planning = true;
        return new FFDStructurePlans.Rule(getStructureName(), range, spacing, spread, salt, zFirst, adjustment,
                this::eligible, (x, z, seed) -> {
                    rand.setSeed(seed);
                    rand.nextInt();
                    StructureStart start = getStructureStart(x, z);
                    if (!(start instanceof FFDJigsawStructureStart)) {
                        throw new IllegalStateException("Unsupported structure start " + getStructureName());
                    }
                    return (FFDJigsawStructureStart) start;
                });
    }

    boolean eligible(FFDStructurePlans plans, int x, int z) {
        return canSpawnStructureAtCoords(x, z);
    }

    @Override public boolean isInsideStructure(BlockPos pos) {
        String type = getStructureName();
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(world, type);
        return index == null ? super.isInsideStructure(pos) : index.inside(type, "", pos, false);
    }

    @Override public boolean isPositionInStructure(World level, BlockPos pos) {
        String type = getStructureName();
        FFDStructureQueries.Binding index = FFDStructureQueries.binding(level, type);
        return index == null ? super.isPositionInStructure(level, pos) : index.inside(type, "", pos, true);
    }

    FFDSpacedStructure(int spacing, int separation, int salt) {
        this.spacing = spacing;
        this.spread = spacing - separation;
        this.salt = salt;
    }

    final boolean populateStarts(World level, int chunkX, int chunkZ) {
        return FFDStructureStarts.mayPopulate(structureMap, chunkX, chunkZ)
                && generateStructure(level, new Random(level.getSeed() ^ (long) chunkX * 341873128712L
                        ^ (long) chunkZ * 132897987541L ^ salt), new ChunkPos(chunkX, chunkZ));
    }

    static long placement(long seed, int regionX, int regionZ, int spacing, int spread, int salt) {
        Random random = new Random(seed + regionX * 341873128712L + regionZ * 132897987541L + salt);
        return ChunkPos.asLong(regionX * spacing + random.nextInt(spread),
                regionZ * spacing + random.nextInt(spread));
    }

    final long regionCandidate(long seed, int regionX, int regionZ) {
        int index = (regionX & 1) | (regionZ & 1) << 1;
        long key = ChunkPos.asLong(regionX, regionZ);
        Region cached = regions[index];
        if (cached == null || cached.seed != seed || cached.key != key) {
            cached = new Region(seed, key, placement(seed, regionX, regionZ, spacing, spread, salt));
            regions[index] = cached;
        }
        return cached.position;
    }

    final boolean isRegionCandidate(int chunkX, int chunkZ) {
        return regionCandidate(world.getSeed(), Math.floorDiv(chunkX, spacing), Math.floorDiv(chunkZ, spacing))
                == ChunkPos.asLong(chunkX, chunkZ);
    }

    @Override
    public final void generate(World level, int chunkX, int chunkZ, ChunkPrimer primer) {
        int radius = range;
        if (radius <= 0 || radius * 2L >= spacing || rand.getClass() != Random.class) {
            super.generate(level, chunkX, chunkZ, primer);
            return;
        }
        world = level;
        long seed = level.getSeed();
        rand.setSeed(seed);
        long xSeed = rand.nextLong();
        long zSeed = rand.nextLong();
        int minX = chunkX - radius;
        int minZ = chunkZ - radius;
        int maxX = chunkX + radius;
        int maxZ = chunkZ + radius;
        if (minX > maxX || minZ > maxZ) return;
        boolean indexed = structureMap instanceof FFDStructureStarts;
        if (!initialized || !indexed || isRegionCandidate(minX, minZ)) {
            rand.setSeed(minX * xSeed ^ minZ * zSeed ^ seed);
            recursiveGenerate(level, minX, minZ, chunkX, chunkZ, primer);
            initialized = true;
        }
        int firstZ = Math.floorDiv(minZ, spacing);
        int lastZ = Math.floorDiv(maxZ, spacing);
        int lastX = Math.floorDiv(maxX, spacing);
        for (int regionX = Math.floorDiv(minX, spacing); regionX <= lastX; regionX++) {
            long first = regionCandidate(seed, regionX, firstZ);
            if (firstZ != lastZ) {
                long second = regionCandidate(seed, regionX, lastZ);
                if ((int) first > (int) second) {
                    long swap = first;
                    first = second;
                    second = swap;
                }
                generateCandidate(level, first, chunkX, chunkZ, radius, primer, seed, xSeed, zSeed);
                first = second;
            }
            generateCandidate(level, first, chunkX, chunkZ, radius, primer, seed, xSeed, zSeed);
        }
        rand.setSeed(maxX * xSeed ^ maxZ * zSeed ^ seed);
        if (!indexed || isRegionCandidate(maxX, maxZ)) {
            recursiveGenerate(level, maxX, maxZ, chunkX, chunkZ, primer);
        } else if (!structureMap.containsKey(ChunkPos.asLong(maxX, maxZ))) {
            rand.nextInt();
        }
    }

    private void generateCandidate(World level, long position, int chunkX, int chunkZ, int radius,
                                   ChunkPrimer primer, long seed, long xSeed, long zSeed) {
        int x = (int) position;
        int z = (int) (position >> 32);
        if (x < chunkX - radius || x > chunkX + radius || z < chunkZ - radius || z > chunkZ + radius
                || x == chunkX - radius && z == chunkZ - radius
                || x == chunkX + radius && z == chunkZ + radius || structureMap.containsKey(position)) return;
        rand.setSeed(x * xSeed ^ z * zSeed ^ seed);
        recursiveGenerate(level, x, z, chunkX, chunkZ, primer);
    }

    private static final class Region {
        final long seed;
        final long key;
        final long position;

        Region(long seed, long key, long position) {
            this.seed = seed;
            this.key = key;
            this.position = position;
        }
    }
}
