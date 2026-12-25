package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockStone;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.block.BlockVine;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.NoiseGeneratorPerlin;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.api.IntIntFunction;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeDefinition;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeDefinition.Stage;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.block.BlockAmethystCluster;
import xy177.farmersfuturedelight.common.block.BlockCaveVines;
import xy177.farmersfuturedelight.common.block.BlockGlowLichen;
import xy177.farmersfuturedelight.common.block.BlockIcicle;
import xy177.farmersfuturedelight.common.block.BlockPointedDripstone;
import xy177.farmersfuturedelight.common.block.BlockSculkVein;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSulfurContent;
import xy177.farmersfuturedelight.common.vibration.SculkSpread;
import xy177.farmersfuturedelight.common.world.FFDGeneratedBlockEntities;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeData;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeGeneration;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.common.world.deep.DeepCaves;
import xy177.farmersfuturedelight.common.world.modern.DecorationTerrainSnapshots;
import xy177.farmersfuturedelight.common.world.noise.FFDXoroshiroRandom;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Base64;
import java.util.BitSet;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

public final class WorldGenVerticalCaveBiomes {
    private static final Logger LOGGER = LogManager.getLogger("FFD Large Dripstone Trace");
    private static final boolean TRACE_LARGE_DRIPSTONE =
            Boolean.getBoolean("ffd.worldgen.traceLargeDripstone");
    private static final EnumFacing[] LICHEN_DIRECTIONS = createLichenDirections();
    private static final EnumFacing[] SCULK_VEIN_DIRECTIONS = {EnumFacing.UP, EnumFacing.DOWN,
            EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.WEST};
    private static final int MIN_Y = FFDModernWorldgenData.MIN_Y;
    private static final int MAX_Y = FFDModernWorldgenData.MIN_Y
            + FFDModernWorldgenData.HEIGHT - 1;
    private static final int FEATURE_MAX_Y = 256;
    private static final int MIN_SURFACE_DEPTH = 8;
    private static final int LARGE_DRIPSTONE_HORIZONTAL_REACH = 16;
    private static final int DRIPSTONE_CLUSTER_HORIZONTAL_REACH = 8;
    private static final int POINTED_DRIPSTONE_HORIZONTAL_REACH = 13;
    private static final int POINTED_SPREAD = 10;
    private static final int SCULK_PATCH_CURSOR_COUNT = 10;
    private static final int SCULK_PATCH_CHARGE = 32;
    private static final int SCULK_PATCH_ATTEMPTS = 64;
    private static final int SCULK_PATCH_RADIUS = 12;
    private static final int SCULK_FEATURE_REACH = SCULK_PATCH_RADIUS + 3;

    private static final int LOCAL_MODIFICATIONS_STEP = 2;
    private static final int UNDERGROUND_DECORATION_STEP = 7;
    private static final int VEGETAL_DECORATION_STEP = 9;

    private static final int LARGE_DRIPSTONE_INDEX = 3;
    private static final int LARGE_ICICLE_INDEX = 4;
    private static final int DRIPSTONE_CLUSTER_INDEX = 4;
    private static final int POINTED_DRIPSTONE_INDEX = 5;
    private static final int SULFUR_CLUSTER_INDEX = 6;
    private static final int SULFUR_SPIKE_INDEX = 7;
    private static final int ICE_SNOW_INDEX = 37;
    private static final int ICE_CRYSTAL_INDEX = 38;
    private static final int ICICLE_CLUSTER_INDEX = 39;
    private static final int ICE_CREVASSE_INDEX = 40;
    private static final int GLOW_LICHEN_INDEX = 0;
    private static final int LUSH_TALL_GRASS_INDEX = 29;
    private static final int LUSH_CEILING_INDEX = 30;
    private static final int LUSH_VINES_INDEX = 31;
    private static final int LUSH_CLAY_INDEX = 32;
    private static final int LUSH_FLOOR_INDEX = 33;
    private static final int LUSH_AZALEA_INDEX = 34;
    private static final int LUSH_SPORE_INDEX = 35;
    private static final int LUSH_CLASSIC_VINE_INDEX = 36;
    // Later features must see the writes from every source of the preceding feature.
    private static final int[] VEGETATION_FEATURE_ORDER = {
        GLOW_LICHEN_INDEX, LUSH_TALL_GRASS_INDEX, LUSH_CEILING_INDEX, LUSH_VINES_INDEX,
        LUSH_CLAY_INDEX, LUSH_FLOOR_INDEX, LUSH_AZALEA_INDEX, LUSH_SPORE_INDEX, LUSH_CLASSIC_VINE_INDEX
    };

    private final long worldSeed;
    private final FFDModernStoneProvider stones;
    private final WorldGenSulfurWaterFeatures sulfurWaterFeatures;
    private final WorldGenIceCrevasse iceCrevasse;
    private final long decorationXScale;
    private final long decorationZScale;
    private final NoiseGeneratorPerlin biomeInfoNoise;

    public WorldGenVerticalCaveBiomes(long worldSeed, FFDModernStoneProvider stones,
                                      FFDModernWorldgenData worldgenData) {
        this.worldSeed = worldSeed;
        this.stones = stones;
        this.sulfurWaterFeatures = new WorldGenSulfurWaterFeatures(worldSeed, stones, worldgenData);
        this.iceCrevasse = new WorldGenIceCrevasse(stones);
        FFDXoroshiroRandom decorationRandom = new FFDXoroshiroRandom(worldSeed);
        decorationXScale = decorationRandom.nextLong() | 1L;
        decorationZScale = decorationRandom.nextLong() | 1L;
        biomeInfoNoise = new NoiseGeneratorPerlin(new Random(2345L), 1);
    }

    public void generateSulfurWaterFeatures(int chunkX, int chunkZ, Access access) {
        if (FFDConfig.isContentEnabled("sulfur_caves") && FFDConfig.isContentEnabled("sulfur")) {
            sulfurWaterFeatures.generate(chunkX, chunkZ, access);
        }
    }

    public void generatePreCarverSurface(int chunkX, int chunkZ, FFDVerticalBiomeData biomes, Access access,
                                         @Nullable DecorationTerrainSnapshots.Reader preview) {
        FFDVerticalBiomeGeneration.generate(this, worldSeed, chunkX, chunkZ,
                biomes, access, Stage.PRE_CARVER_SURFACE, preview);
    }

    public void generateLocalModifications(int chunkX, int chunkZ,
                                           FFDVerticalBiomeData biomes, Access access) {
        generateLocalModifications(chunkX, chunkZ, biomes, access, null);
    }

    public void generateLocalModifications(int chunkX, int chunkZ, FFDVerticalBiomeData biomes, Access access,
                                           DecorationTerrainSnapshots.Reader terrain) {
        FFDVerticalBiomeGeneration.generate(this, worldSeed, chunkX, chunkZ,
                biomes, access, Stage.LOCAL_MODIFICATIONS, terrain);
        int sourceRadius = sourceChunkRadius(LARGE_DRIPSTONE_HORIZONTAL_REACH);
        for (int sourceChunkX = chunkX - sourceRadius;
             sourceChunkX <= chunkX + sourceRadius; sourceChunkX++) {
            for (int sourceChunkZ = chunkZ - sourceRadius;
                 sourceChunkZ <= chunkZ + sourceRadius; sourceChunkZ++) {
                if (FFDItems.isDripstoneEnabled()) {
                    placeLargeDripstone(sourceChunkX, sourceChunkZ, chunkX, chunkZ, access, false);
                }
                if (FFDConfig.isContentEnabled("ice_caves") && access.containsPlanningBiome(sourceChunkX, sourceChunkZ, FFDVerticalBiome.ICE_CAVES)) {
                    placeLargeDripstone(sourceChunkX, sourceChunkZ, chunkX, chunkZ, access, true);
                }
            }
        }
    }

    public void generateUndergroundDecoration(int chunkX, int chunkZ,
                                               FFDVerticalBiomeData biomes, Access access) {
        generateUndergroundDecoration(chunkX, chunkZ, biomes, access, null);
    }

    public void generateUndergroundDecoration(int chunkX, int chunkZ, FFDVerticalBiomeData biomes,
                                               Access access, DecorationTerrainSnapshots.Reader terrain) {
        FFDVerticalBiomeGeneration.generate(this, worldSeed, chunkX, chunkZ,
                biomes, access, Stage.UNDERGROUND_DECORATION, terrain);
        placeIceCaveDecoration(chunkX, chunkZ, access);
        for (int sourceX = chunkX - 1; sourceX <= chunkX + 1; sourceX++) {
            for (int sourceZ = chunkZ - 1; sourceZ <= chunkZ + 1; sourceZ++) {
                if (!FFDConfig.isContentEnabled("sulfur_caves") || !FFDConfig.isContentEnabled("sulfur")
                        || !FFDConfig.isContentEnabled("sulfur_spike") || !access.containsPlanningBiome(sourceX, sourceZ, FFDVerticalBiome.SULFUR_CAVES)) continue;
                placeDripstoneClusters(sourceX, sourceZ, chunkX, chunkZ, access, true);
                placePointedDripstone(sourceX, sourceZ, chunkX, chunkZ, access, true);
            }
        }
        if (!FFDItems.isDripstoneEnabled()) {
            return;
        }
        int horizontalReach = Math.max(DRIPSTONE_CLUSTER_HORIZONTAL_REACH,
                POINTED_DRIPSTONE_HORIZONTAL_REACH);
        int sourceRadius = sourceChunkRadius(horizontalReach);
        for (int sourceChunkX = chunkX - sourceRadius;
             sourceChunkX <= chunkX + sourceRadius; sourceChunkX++) {
            for (int sourceChunkZ = chunkZ - sourceRadius;
                 sourceChunkZ <= chunkZ + sourceRadius; sourceChunkZ++) {
                placeDripstoneClusters(sourceChunkX, sourceChunkZ, chunkX, chunkZ, access, false);
                placePointedDripstone(sourceChunkX, sourceChunkZ, chunkX, chunkZ, access, false);
            }
        }
    }

    public void generateVegetation(int chunkX, int chunkZ,
                                   FFDVerticalBiomeData biomes, Access access) {
        generateVegetation(chunkX, chunkZ, biomes, access, null);
    }

    public void generateVegetation(int chunkX, int chunkZ, FFDVerticalBiomeData biomes,
                                   Access access, DecorationTerrainSnapshots.Reader terrain) {
        FFDVerticalBiomeGeneration.generate(this, worldSeed, chunkX, chunkZ,
                biomes, access, Stage.VEGETATION, terrain);
    }

    public static BlockPos[] sculkMovementOffsets() {
        BlockPos[] offsets = new BlockPos[18];
        int index = 0;
        for (int z = -1; z <= 1; z++) {
            for (int y = -1; y <= 1; y++) {
                for (int x = -1; x <= 1; x++) {
                    int distance = Math.abs(x) + Math.abs(y) + Math.abs(z);
                    if (distance == 1 || distance == 2) offsets[index++] = new BlockPos(x, y, z);
                }
            }
        }
        return offsets;
    }

    @Nullable
    private static IBlockState mergePlacedSculkVein(Access access, Long2ObjectOpenHashMap<IBlockState> placements,
                                                    int x, int y, int z, IBlockState existing, IBlockState state, boolean wet) {
        if (!canSpreadSculkVeinInto(existing)) return null;
        int mask = BlockSculkVein.mask(state);
        int existingFaces = BlockSculkVein.mask(existing);
        int faces = existingFaces;
        for (EnumFacing face : EnumFacing.VALUES) {
            int bit = BlockSculkVein.bit(face);
            if ((mask & bit) == 0) continue;
            int sx = x + face.getFrontOffsetX(), sy = y + face.getFrontOffsetY(), sz = z + face.getFrontOffsetZ();
            IBlockState neighbor = access.isTargetChunk(sx, sz) ? null : placements.get(sculkKey(sx, sy, sz));
            Block supportBlock = (neighbor == null ? access.getState(sx, sy, sz) : neighbor).getBlock();
            if (supportBlock != FFDBlocks.SCULK && supportBlock != FFDBlocks.SCULK_CATALYST
                && supportBlock != Blocks.PISTON_EXTENSION
                && access.getFaceShape(sx, sy, sz, face.getOpposite()) == BlockFaceShape.SOLID) {
                faces |= bit;
            }
        }
        return faces == existingFaces ? null : BlockSculkVein.stateFor(faces, wet);
    }

    // Keep the 1.12 BlockPos.toLong layout so hash keys and insertion order remain identical.
    private static long sculkKey(int x, int y, int z) {
        return ((long) x & 0x3FFFFFFL) << 38 | ((long) y & 0xFFFL) << 26 | ((long) z & 0x3FFFFFFL);
    }

    private static int sculkX(long key) {
        return (int) (key >> 38);
    }

    private static int sculkY(long key) {
        return (int) (key << 26 >> 52);
    }

    private static int sculkZ(long key) {
        return (int) (key << 38 >> 38);
    }

    private static void collectSculkPlacements(Long2ObjectOpenHashMap<IBlockState> changes,
                                               Long2ObjectOpenHashMap<IBlockState> placements, int minX, int minZ, int maxX, int maxZ) {
        for (ObjectIterator<Long2ObjectMap.Entry<IBlockState>> it =
             changes.long2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
            Long2ObjectMap.Entry<IBlockState> change = it.next();
            IBlockState state = change.getValue();
            if (isPlantSpace(state)) continue;
            long key = change.getLongKey();
            int x = sculkX(key), z = sculkZ(key);
            if (x < minX || x > maxX || z < minZ || z > maxZ) continue;
            IBlockState previous = placements.get(key);
            if (previous == null) {
                placements.put(key, state);
            } else if (previous.getBlock() instanceof BlockSculkVein) {
                int mask = BlockSculkVein.mask(state);
                placements.put(key, mask == 0 ? state : BlockSculkVein.stateFor(
                    BlockSculkVein.mask(previous) | mask, false));
            }
        }
    }

    // Each source and feature has its own random stream. Skip the entire stream only
    // when none of its reachable sample positions could pass the first biome test.
    private static boolean canSample(Access access, FFDVerticalBiome biome, int sourceX, int sourceZ,
                                     int targetX, int targetZ, int reach, int spread) {
        int minX = Math.max(sourceX << 4, (targetX << 4) - reach);
        int maxX = Math.min((sourceX << 4) + 15, (targetX << 4) + 15 + reach);
        int minZ = Math.max(sourceZ << 4, (targetZ << 4) - reach);
        int maxZ = Math.min((sourceZ << 4) + 15, (targetZ << 4) + 15 + reach);
        return minX <= maxX && minZ <= maxZ
            && access.mayContainZoomed(minX - spread, minZ - spread, maxX + spread, maxZ + spread, biome);
    }

    public void applySculkPlacements(Access access, Long2ObjectOpenHashMap<IBlockState> placements) {
        applySculkBlocks(access, placements);
        for (ObjectIterator<Long2ObjectMap.Entry<IBlockState>> it =
                placements.long2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
            Long2ObjectMap.Entry<IBlockState> entry = it.next();
            IBlockState state = entry.getValue();
            Block block = state.getBlock();
            if (block == FFDBlocks.SCULK) continue;
            long key = entry.getLongKey();
            int x = sculkX(key), y = sculkY(key), z = sculkZ(key);
            if (!access.isTargetChunk(x, z)) continue;
            IBlockState existing = access.getState(x, y, z);
            boolean sourceWater = isSourceWater(existing);
            boolean wet = sourceWater || WaterloggedBlockApi.isWaterlogged(existing);
            if (block instanceof BlockSculkVein) {
                state = mergePlacedSculkVein(access, placements, x, y, z, existing, state, wet);
                if (state == null) continue;
            } else {
                if (!canSculkVeinOccupy(existing)) continue;
                if (block == FFDBlocks.SCULK_CATALYST) {
                    if (access.getFaceShape(x, y - 1, z, EnumFacing.UP) != BlockFaceShape.SOLID) continue;
                } else {
                    if (access.getState(x, y - 1, z).getBlock() != FFDBlocks.SCULK) continue;
                    state = state.withProperty(WaterloggedBlockApi.UNIVERSAL_WATERLOGGED, wet);
                }
            }
            access.setState(x, y, z, state);
            if (sourceWater && block != FFDBlocks.SCULK_CATALYST) access.markFluidUpdate(x, y, z);
        }
    }

    public void placeSculkVeinFeature(SculkPlanningAccess access, int originX, int originY, int originZ, Random random) {
        EnumFacing[] searchDirections = SCULK_VEIN_DIRECTIONS.clone();
        shuffle(searchDirections, searchDirections.length, random);
        if (attachSculkVein(access, originX, originY, originZ, searchDirections, random)) return;

        for (EnumFacing search : searchDirections) {
            EnumFacing[] placementDirections = shuffledDirectionsExcept(search.getOpposite(), random);
            int targetX = originX + search.getFrontOffsetX();
            int targetY = originY + search.getFrontOffsetY();
            int targetZ = originZ + search.getFrontOffsetZ();
            if (attachSculkVein(access, targetX, targetY, targetZ, placementDirections, random)) return;
        }
    }

    public boolean attachSculkVein(SculkPlanningAccess access, int blockX, int blockY, int blockZ,
                                   EnumFacing[] directions, Random random) {
        if (!validY(blockY)) return false;
        IBlockState existing = access.getState(blockX, blockY, blockZ);
        if (!canSculkVeinOccupy(existing)) return false;
        for (EnumFacing face : directions) {
            if (!isSculkVeinSupport(access.getState(blockX + face.getFrontOffsetX(),
                    blockY + face.getFrontOffsetY(), blockZ + face.getFrontOffsetZ()))) continue;
            if (!addSculkVeinFace(access, blockX, blockY, blockZ, face, existing)) return false;
            if (random.nextFloat() < 1.0F) {
                int faces = BlockSculkVein.mask(access.getState(blockX, blockY, blockZ));
                EnumFacing[] spreadDirections = EnumFacing.VALUES.clone();
                shuffle(spreadDirections, spreadDirections.length, random);
                for (EnumFacing direction : spreadDirections) {
                    if (spreadSculkVein(access, blockX, blockY, blockZ, face, direction, faces)) break;
                }
            }
            return true;
        }
        return false;
    }

    public void spreadSculkVeins(SculkPlanningAccess access, int blockX, int blockY, int blockZ, int sourceFaces) {
        // This pass can only add vein faces. A tried center face cannot gain a new
        // solid support, but its other start faces must still try the two neighbors.
        int tried = sourceFaces < 0 && !canSpreadSculkVeinInto(access.getState(blockX, blockY, blockZ)) ? -1 : 0;
        for (EnumFacing startingFace : EnumFacing.VALUES) {
            if (sourceFaces >= 0 && (sourceFaces & BlockSculkVein.bit(startingFace)) == 0) continue;
            for (EnumFacing direction : EnumFacing.VALUES) {
                int bit = BlockSculkVein.bit(direction);
                if (direction.getAxis() == startingFace.getAxis() || sourceFaces >= 0 && (sourceFaces & bit) != 0) continue;
                if ((tried & bit) == 0) {
                    tried |= bit;
                    if (spreadAtCenter(access, blockX, blockY, blockZ, direction)) continue;
                }
                spreadToNeighbors(access, blockX, blockY, blockZ, startingFace, direction);
            }
        }
    }

    public boolean spreadSculkVein(SculkPlanningAccess access, int blockX, int blockY, int blockZ,
                                    EnumFacing startingFace, EnumFacing direction, int sourceFaces) {
        if (direction.getAxis() == startingFace.getAxis()
                || sourceFaces >= 0 && (sourceFaces & BlockSculkVein.bit(direction)) != 0) return false;
        if (spreadAtCenter(access, blockX, blockY, blockZ, direction)) return true;

        return spreadToNeighbors(access, blockX, blockY, blockZ, startingFace, direction);
    }

    private static boolean spreadAtCenter(SculkPlanningAccess access, int x, int y, int z, EnumFacing face) {
        if (!validY(y)) return false;
        IBlockState existing = access.getState(x, y, z);
        if (!canSpreadSculkVeinInto(existing)) return false;
        IBlockState backing = access.getState(x + face.getFrontOffsetX(), y + face.getFrontOffsetY(),
                z + face.getFrontOffsetZ());
        return spreadOnto(access, x, y, z, face, existing, backing);
    }

    private static boolean spreadToNeighbors(SculkPlanningAccess access, int x, int y, int z,
                                             EnumFacing startingFace, EnumFacing direction) {
        int nx = x + direction.getFrontOffsetX();
        int ny = y + direction.getFrontOffsetY();
        int nz = z + direction.getFrontOffsetZ();
        int dx = nx + startingFace.getFrontOffsetX();
        int dy = ny + startingFace.getFrontOffsetY();
        int dz = nz + startingFace.getFrontOffsetZ();
        if (!validY(ny) || !validY(dy)) return false;

        // The diagonal cell backs the straight placement. The straight cell is also
        // the obstruction for the turn, so a solid wall rules out both branches.
        IBlockState neighbor = access.getState(nx, ny, nz);
        boolean straight = canSpreadSculkVeinInto(neighbor);
        if (!straight && neighbor.isFullCube()) return false;
        IBlockState diagonal = access.getState(dx, dy, dz);
        if (straight && spreadOnto(access, nx, ny, nz, startingFace, neighbor, diagonal)) return true;
        if (neighbor.isFullCube() || !canSpreadSculkVeinInto(diagonal)) return false;
        IBlockState backing = access.getState(x + startingFace.getFrontOffsetX(), y + startingFace.getFrontOffsetY(),
                z + startingFace.getFrontOffsetZ());
        return spreadOnto(access, dx, dy, dz, direction.getOpposite(), diagonal, backing);
    }

    private static boolean spreadOnto(SculkPlanningAccess access, int x, int y, int z, EnumFacing face,
                                      IBlockState existing, IBlockState backing) {
        Block support = backing.getBlock();
        if (support == FFDBlocks.SCULK || support == FFDBlocks.SCULK_CATALYST
                || support == Blocks.PISTON_EXTENSION || !backing.isFullCube()) return false;
        int faces = BlockSculkVein.mask(existing);
        int nextFace = BlockSculkVein.bit(face);
        if ((faces & nextFace) != 0) return false;
        writeVein(access, x, y, z, existing, faces | nextFace);
        return true;
    }

    public static EnumFacing[] shuffledDirectionsExcept(EnumFacing excluded, Random random) {
        EnumFacing[] directions = new EnumFacing[SCULK_VEIN_DIRECTIONS.length - 1];
        int index = 0;
        for (EnumFacing direction : SCULK_VEIN_DIRECTIONS) {
            if (direction != excluded) directions[index++] = direction;
        }
        shuffle(directions, directions.length, random);
        return directions;
    }

    public boolean addSculkVeinFace(SculkPlanningAccess access, int blockX, int blockY, int blockZ,
                                    EnumFacing face, IBlockState existing) {
        int faces = BlockSculkVein.mask(existing);
        int nextFace = BlockSculkVein.bit(face);
        int supportX = blockX + face.getFrontOffsetX();
        int supportY = blockY + face.getFrontOffsetY();
        int supportZ = blockZ + face.getFrontOffsetZ();
        if ((faces & nextFace) != 0
                || !access.isSolid(supportX, supportY, supportZ)) return false;

        writeVein(access, blockX, blockY, blockZ, existing, faces | nextFace);
        return true;
    }

    private static void writeVein(SculkPlanningAccess access, int x, int y, int z, IBlockState existing, int faces) {
        access.setState(x, y, z, BlockSculkVein.stateFor(faces,
                isSourceWater(existing) || WaterloggedBlockApi.isWaterlogged(existing)));
    }

    public static boolean canSculkVeinOccupy(IBlockState state) {
        return isPlantSpace(state) || state.getBlock() instanceof BlockSculkVein;
    }

    public static boolean canSpreadSculkVeinInto(IBlockState state) {
        Material material = state.getMaterial();
        return canSculkVeinOccupy(state) || material.isReplaceable() && !material.isLiquid()
                && material != Material.FIRE && !WaterloggedBlockApi.isWaterlogged(state);
    }

    static boolean shouldSearchLushColumn(Access access, int x, int z) {
        if (access.isTargetChunk(x, z)) return true;
        int quartX = (x - 2) >> 2;
        int quartZ = (z - 2) >> 2;
        int x0 = quartX >> 2;
        int z0 = quartZ >> 2;
        int x1 = (quartX + 1) >> 2;
        int z1 = (quartZ + 1) >> 2;
        return access.containsPlanningBiome(x0, z0, FFDVerticalBiome.LUSH_CAVES)
            || x0 != x1 && access.containsPlanningBiome(x1, z0, FFDVerticalBiome.LUSH_CAVES)
            || z0 != z1 && access.containsPlanningBiome(x0, z1, FFDVerticalBiome.LUSH_CAVES)
            || x0 != x1 && z0 != z1 && access.containsPlanningBiome(x1, z1, FFDVerticalBiome.LUSH_CAVES);
    }

    public void placeSculkCatalyst(SculkPlanningAccess access, int x, int y, int z, Random random) {
        if (random.nextFloat() < 0.5F && validY(y) && validY(y - 1)
                && access.isSolid(x, y - 1, z)) {
            access.setState(x, y, z, FFDBlocks.SCULK_CATALYST.getDefaultState());
        }
    }

    public boolean canSpreadSculkFrom(SculkPlanningAccess access, int x, int y, int z) {
        IBlockState state = access.getState(x, y, z);
        if (isSculkBehavior(state)) return true;
        if (!isPlantSpace(state)) return false;
        for (EnumFacing direction : EnumFacing.VALUES) {
            int supportX = x + direction.getFrontOffsetX();
            int supportY = y + direction.getFrontOffsetY();
            int supportZ = z + direction.getFrontOffsetZ();
            if (access.isSolid(supportX, supportY, supportZ)) return true;
        }
        return false;
    }

    public static boolean isSculkBehavior(IBlockState state) {
        Block block = state.getBlock();
        return block == FFDBlocks.SCULK || block instanceof BlockSculkVein;
    }

    public static boolean placeAzaleaTree(Access access, int baseX, int baseY,
                                          int baseZ, Random random) {
        int height = 4 + random.nextInt(3);
        EnumFacing bend = EnumFacing.getHorizontal(random.nextInt(4));
        ObjectArrayList<BlockPos> logs = new ObjectArrayList<>(height + 3);
        ObjectArrayList<BlockPos> foliagePoints = new ObjectArrayList<>(height);
        BlockPos cursor = new BlockPos(baseX, baseY, baseZ);
        int logHeight = height - 1;
        for (int index = 0; index <= logHeight; index++) {
            if (index + 1 >= logHeight + random.nextInt(2)) {
                cursor = cursor.offset(bend);
            }
            logs.add(cursor);
            if (index >= 3) {
                foliagePoints.add(cursor);
            }
            cursor = cursor.up();
        }
        int bendLength = 1 + random.nextInt(2);
        for (int index = 0; index <= bendLength; index++) {
            logs.add(cursor);
            foliagePoints.add(cursor);
            cursor = cursor.offset(bend);
        }
        Object[] logArray = logs.elements();
        int logCount = logs.size();
        for (int logIndex = 0; logIndex < logCount; logIndex++) {
            BlockPos log = (BlockPos) logArray[logIndex];
            if (!validY(log.getY())
                || !isTreeReplaceable(access.getState(log.getX(), log.getY(), log.getZ()))) {
                return false;
            }
        }
        if (lushBlocks().hasRootedDirt()) {
            access.setState(baseX, baseY - 1, baseZ, lushBlocks().rootedDirt());
        }
        for (int logIndex = 0; logIndex < logCount; logIndex++) {
            BlockPos log = (BlockPos) logArray[logIndex];
            access.setState(log.getX(), log.getY(), log.getZ(), oakLog());
        }
        Object[] foliageArray = foliagePoints.elements();
        int foliageCount = foliagePoints.size();
        for (int foliageIndex = 0; foliageIndex < foliageCount; foliageIndex++) {
            BlockPos foliage = (BlockPos) foliageArray[foliageIndex];
            placeRandomFoliage(access, random, foliage);
        }
        return true;
    }

    private static final BlockPos[] SCULK_MOVEMENT_OFFSETS = sculkMovementOffsets();

    private void applySculkBlocks(Access access, Long2ObjectOpenHashMap<IBlockState> placements) {
        for (ObjectIterator<Long2ObjectMap.Entry<IBlockState>> it =
             placements.long2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
            Long2ObjectMap.Entry<IBlockState> entry = it.next();
            IBlockState state = entry.getValue();
            if (state.getBlock() != FFDBlocks.SCULK) continue;
            long key = entry.getLongKey();
            int x = sculkX(key), y = sculkY(key), z = sculkZ(key);
            if (access.isTargetChunk(x, z) && isSculkSubstrate(access.getState(x, y, z))) {
                access.setState(x, y, z, state);
            }
        }
    }

    private void placeSculkFeatures(int chunkX, int chunkZ, SculkPlanningAccess access, long veinSeed, long patchSeed) {
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;
        Random veinRandom = new Random(veinSeed);
        Random patchRandom = new Random(patchSeed);
        int veinAttempts = between(veinRandom, 204, 250);
        for (int attempt = 0; attempt < veinAttempts; attempt++) {
            int targetX = startX + veinRandom.nextInt(16);
            int targetZ = startZ + veinRandom.nextInt(16);
            int targetY = sampleFeatureY(veinRandom);
            if (access.getBiome(targetX, targetY, targetZ) == FFDVerticalBiome.DEEP_DARK
                    && isPlantSpace(access.getState(targetX, targetY, targetZ))) {
                placeSculkVeinFeature(access, targetX, targetY, targetZ, veinRandom);
            }
        }

        for (int attempt = 0; attempt < 256; attempt++) {
            int originX = startX + patchRandom.nextInt(16);
            int originZ = startZ + patchRandom.nextInt(16);
            int originY = sampleFeatureY(patchRandom);
            seedSculkPatch(access, originX, originY, originZ, patchRandom);
        }
    }

    public void generateDeepDarkSculk(int chunkX, int chunkZ, Access access,
                                      IntIntFunction<Random> sourceRandom) {
        if (!FFDConfig.isContentEnabled("sculk")) return;
        int sourceRadius = sourceChunkRadius(SCULK_FEATURE_REACH + 1);
        int minX = (chunkX << 4) - 1;
        int minZ = (chunkZ << 4) - 1;
        int maxX = minX + 17;
        int maxZ = minZ + 17;
        SculkPlanningAccess planning = null;
        Long2ObjectOpenHashMap<IBlockState> placements = null;
        try {
            for (int sourceX = chunkX - sourceRadius; sourceX <= chunkX + sourceRadius; sourceX++) {
                for (int sourceZ = chunkZ - sourceRadius; sourceZ <= chunkZ + sourceRadius; sourceZ++) {
                    if (!access.containsPlanningBiome(sourceX, sourceZ, FFDVerticalBiome.DEEP_DARK)) continue;
                    if (planning == null) {
                        planning = new SculkPlanningAccess(access);
                        placements = new Long2ObjectOpenHashMap<>();
                    }
                    Random random = sourceRandom.apply(sourceX, sourceZ);
                    long veinSeed = random.nextLong(), patchSeed = random.nextLong();
                    planSculkSource(sourceX, sourceZ, planning, access.sculkSource(sourceX, sourceZ), veinSeed, patchSeed);
                    collectSculkPlacements(planning.changes, placements, minX, minZ, maxX, maxZ);
                    planning.changes.clear();
                }
            }
        } finally {
            if (planning != null) planning.releaseReads();
        }
        if (placements != null) applySculkPlacements(access, placements);
    }

    private void planSculkSource(int sourceX, int sourceZ, SculkPlanningAccess planning, @Nullable SculkSource source,
                                 long veinSeed, long patchSeed) {
        SculkPlan cached = source == null ? null : source.plan;
        if (cached != null && cached.matches(veinSeed, patchSeed)) {
            cached.apply(planning.changes);
        } else {
            if (source != null && planning.order == null) planning.order = new LongArrayList();
            planning.beginSource();
            placeSculkFeatures(sourceX, sourceZ, planning, veinSeed, patchSeed);
            if (source != null) source.plan = new SculkPlan(veinSeed, patchSeed, planning.order, planning.changes);
            if (planning.order != null) planning.order.clear();
        }
    }

    public void generateLushVegetation(int chunkX, int chunkZ,
                                      FFDVerticalBiomeData biomes, Access access) {
        long profileStageStart = FFDWorldgenFeatureProfiler.ENABLED ? System.nanoTime() : 0L;
        long[] profileStages = FFDWorldgenFeatureProfiler.ENABLED ? new long[VEGETATION_FEATURE_ORDER.length] : null;
        ProfiledAccess profiledAccess = FFDWorldgenFeatureProfiler.ENABLED
                ? new ProfiledAccess(access) : null;
        Access featureAccess = profiledAccess == null ? access : profiledAccess;
        int lushSourceRadius = 0;
        for (int stage = 0; stage < VEGETATION_FEATURE_ORDER.length; stage++) {
            int feature = VEGETATION_FEATURE_ORDER[stage];
            if (feature == LUSH_TALL_GRASS_INDEX && !FFDItems.isLushCaveEnabled()) break;
            if (feature == LUSH_CEILING_INDEX) lushSourceRadius = sourceChunkRadius(lushHorizontalReach());
            placeVegetationStage(chunkX, chunkZ, biomes, featureAccess, profiledAccess, stage, feature, lushSourceRadius);
            if (FFDWorldgenFeatureProfiler.ENABLED) {
                profileStages[stage] = System.nanoTime() - profileStageStart;
                if (stage + 1 < VEGETATION_FEATURE_ORDER.length) profileStageStart = System.nanoTime();
            }
        }
        if (FFDWorldgenFeatureProfiler.ENABLED) {
            FFDWorldgenFeatureProfiler.recordVegetation(
                profileStages, profiledAccess == null ? null : profiledAccess.finish());
        }
    }

    private void placeVegetationStage(int chunkX, int chunkZ, FFDVerticalBiomeData biomes, Access access,
                                      @Nullable ProfiledAccess profiledAccess, int stage, int feature, int lushSourceRadius) {
        int sourceRadius = lushSourceRadius;
        switch (feature) {
            case GLOW_LICHEN_INDEX:
                if (!FFDItems.isGlowLichenEnabled()) return;
                sourceRadius = sourceChunkRadius(FFDConfig.lushCaveGlowLichenSearchRange + 1);
                break;
            case LUSH_TALL_GRASS_INDEX:
                sourceRadius = sourceChunkRadius(FFDConfig.lushCaveTallGrassHorizontalOffset);
                break;
            case LUSH_CEILING_INDEX:
            case LUSH_FLOOR_INDEX:
                if (!lushBlocks().hasMoss()) return;
                break;
            case LUSH_VINES_INDEX:
                if (!lushBlocks().hasCaveVines() || biomes.trialCaveVinesPending()) return;
                break;
            case LUSH_AZALEA_INDEX:
                if (!lushBlocks().hasAzalea()) return;
                break;
            case LUSH_SPORE_INDEX:
                if (!lushBlocks().hasSporeBlossom()) return;
                break;
        }
        if (profiledAccess != null) profiledAccess.stage(stage);
        switch (feature) {
            case LUSH_VINES_INDEX:
                placeCaveVines(chunkX, chunkZ, access,
                    randomForFeature(chunkX, chunkZ, LUSH_VINES_INDEX, VEGETAL_DECORATION_STEP), false);
                break;
            case LUSH_SPORE_INDEX:
                placeSporeBlossoms(chunkX, chunkZ, biomes, access);
                break;
            case LUSH_CLASSIC_VINE_INDEX:
                placeClassicVines(chunkX, chunkZ, biomes, access);
                break;
            default:
                placeVegetationSources(chunkX, chunkZ, sourceRadius, access, feature);
                break;
        }
    }

    public static boolean movementUnobstructed(SculkPlanningAccess access, int x, int y, int z, BlockPos offset) {
        if (Math.abs(offset.getX()) + Math.abs(offset.getY()) + Math.abs(offset.getZ()) == 1) return true;
        EnumFacing first = offset.getX() == 0 ? null
                : offset.getX() > 0 ? EnumFacing.EAST : EnumFacing.WEST;
        EnumFacing second = offset.getY() == 0 ? null
                : offset.getY() > 0 ? EnumFacing.UP : EnumFacing.DOWN;
        EnumFacing third = offset.getZ() == 0 ? null
                : offset.getZ() > 0 ? EnumFacing.SOUTH : EnumFacing.NORTH;
        return isOpenMovementFace(access, x, y, z, first)
                || isOpenMovementFace(access, x, y, z, second)
                || isOpenMovementFace(access, x, y, z, third);
    }

    public static boolean isOpenMovementFace(SculkPlanningAccess access, int x, int y, int z, EnumFacing direction) {
        if (direction == null) return false;
        int targetX = x + direction.getFrontOffsetX();
        int targetY = y + direction.getFrontOffsetY();
        int targetZ = z + direction.getFrontOffsetZ();
        return !access.isSolid(targetX, targetY, targetZ);
    }

    public boolean hasSculkSubstrateAccess(SculkPlanningAccess access, BlockPos pos) {
        IBlockState state = access.getState(pos.getX(), pos.getY(), pos.getZ());
        int faces = BlockSculkVein.mask(state);
        for (EnumFacing face : EnumFacing.VALUES) {
            if ((faces & BlockSculkVein.bit(face)) == 0) continue;
            int supportX = pos.getX() + face.getFrontOffsetX();
            int supportY = pos.getY() + face.getFrontOffsetY();
            int supportZ = pos.getZ() + face.getFrontOffsetZ();
            IBlockState support = access.getState(supportX, supportY, supportZ);
            if (isSculkVeinSupport(support) || SculkSpread.isReplaceableSubstrate(support)) return true;
        }
        return false;
    }

    public void dischargeSculkVein(SculkPlanningAccess access, int x, int y, int z) {
        if (!validY(y)) return;
        IBlockState state = access.getState(x, y, z);
        int mask = BlockSculkVein.mask(state);
        int remaining = mask;
        for (EnumFacing face : EnumFacing.VALUES) {
            if ((remaining & BlockSculkVein.bit(face)) != 0
                    && access.getState(x + face.getFrontOffsetX(), y + face.getFrontOffsetY(),
                    z + face.getFrontOffsetZ()).getBlock() == FFDBlocks.SCULK) {
                remaining &= ~BlockSculkVein.bit(face);
            }
        }
        if (remaining == mask) return;
        if (remaining == 0) {
            boolean wet = WaterloggedBlockApi.isWaterlogged(state);
            access.setState(x, y, z, wet ? Blocks.WATER.getDefaultState() : Blocks.AIR.getDefaultState());
        } else {
            access.setState(x, y, z, BlockSculkVein.stateFor(remaining, WaterloggedBlockApi.isWaterlogged(state)));
        }
    }

    public boolean isSculkSubstrate(IBlockState state) {
        return isSculkVeinSupport(state) || SculkSpread.isWorldgenSubstrate(state);
    }

    public boolean isSculkVeinSupport(IBlockState state) {
        Block block = state.getBlock();
        return SculkSpread.isNaturalStone(state) || stones.isDeepBase(state) || stones.isDripstoneBlock(state)
                || block == FFDBlocks.DEEPSLATE || block == FFDBlocks.CALCITE || block == FFDBlocks.TUFF
                || block == FFDBlocks.DRIPSTONE_BLOCK;
    }

    private void placeVegetationSources(int chunkX, int chunkZ, int radius, Access access, int feature) {
        for (int sourceChunkX = chunkX - radius; sourceChunkX <= chunkX + radius; sourceChunkX++) {
            for (int sourceChunkZ = chunkZ - radius; sourceChunkZ <= chunkZ + radius; sourceChunkZ++) {
                switch (feature) {
                    case GLOW_LICHEN_INDEX:
                        placeGlowLichen(sourceChunkX, sourceChunkZ, chunkX, chunkZ, access);
                        break;
                    case LUSH_TALL_GRASS_INDEX:
                        placeSurfaceTallGrass(sourceChunkX, sourceChunkZ, chunkX, chunkZ, access);
                        break;
                    case LUSH_CEILING_INDEX:
                        placeCeilingMoss(sourceChunkX, sourceChunkZ, chunkX, chunkZ, access);
                        break;
                    case LUSH_CLAY_INDEX:
                        placeLushClay(sourceChunkX, sourceChunkZ, chunkX, chunkZ, access);
                        break;
                    case LUSH_FLOOR_INDEX:
                        placeFloorMoss(sourceChunkX, sourceChunkZ, chunkX, chunkZ, access);
                        break;
                    case LUSH_AZALEA_INDEX:
                        placeRootedAzaleaTrees(sourceChunkX, sourceChunkZ, chunkX, chunkZ, access);
                        break;
                    default:
                        throw new IllegalArgumentException("Unknown vegetation source feature " + feature);
                }
            }
        }
    }

    public void placeLargeDripstone(int sourceChunkX, int sourceChunkZ,
                                     int targetChunkX, int targetChunkZ, Access access, boolean ice) {
        IBlockState material = ice ? Blocks.PACKED_ICE.getDefaultState() : stones.dripstoneBlock();
        if (material == null) return;
        FFDVerticalBiome biome = ice ? FFDVerticalBiome.ICE_CAVES : FFDVerticalBiome.DRIPSTONE_CAVES;
        if (!canSample(access, biome, sourceChunkX, sourceChunkZ, targetChunkX, targetChunkZ,
            LARGE_DRIPSTONE_HORIZONTAL_REACH, 0)) return;
        Random sourceRandom = randomForFeature(sourceChunkX, sourceChunkZ,
                ice ? LARGE_ICICLE_INDEX : LARGE_DRIPSTONE_INDEX, LOCAL_MODIFICATIONS_STEP);
        int attempts = ice ? between(sourceRandom, 48, 64)
                : between(sourceRandom, FFDConfig.dripstoneLargeMinAttempts, FFDConfig.dripstoneLargeMaxAttempts);
        for (int attempt = 0; attempt < attempts; attempt++) {
            int x = (sourceChunkX << 4) + sourceRandom.nextInt(16);
            int y = sampleFeatureY(sourceRandom);
            int z = (sourceChunkZ << 4) + sourceRandom.nextInt(16);
            long attemptSeed = sourceRandom.nextLong();
            if (!intersectsTargetChunk(x, z, LARGE_DRIPSTONE_HORIZONTAL_REACH, targetChunkX, targetChunkZ)
                || access.getBiome(x, y, z) != biome
                    || !isPlanningUnderground(access, x, y, z)) {
                continue;
            }
            LargeDripstonePlan plan = planLargeDripstone(access, x, y, z,
                    new FeatureRandom(attemptSeed), ice);
            if (plan == null) {
                continue;
            }
            LargeDripstonePlacement placement = plan.place(access, material);
            if (TRACE_LARGE_DRIPSTONE && !ice) {
                LOGGER.info("FFD_LARGE_DRIPSTONE source={},{} attempt={} target={},{} "
                                + "fingerprint={} parameters={} expected={} writes={} bits={} "
                                + "downBits={} upBits={}",
                        sourceChunkX, sourceChunkZ, attempt, targetChunkX, targetChunkZ,
                        Long.toUnsignedString(plan.fingerprint, 16), plan.parameters(),
                        placement.expected.cardinality(), placement.writes,
                        Base64.getEncoder().encodeToString(placement.expected.toByteArray()),
                        encodeTraceBits(placement.stalactiteExpected),
                        encodeTraceBits(placement.stalagmiteExpected));
            }
        }
    }

    public void placeDripstoneClusters(int sourceChunkX, int sourceChunkZ,
                                        int targetChunkX, int targetChunkZ, Access access, boolean sulfur) {
        FFDVerticalBiome biome = sulfur ? FFDVerticalBiome.SULFUR_CAVES : FFDVerticalBiome.DRIPSTONE_CAVES;
        if (!canSample(access, biome, sourceChunkX, sourceChunkZ, targetChunkX, targetChunkZ,
            DRIPSTONE_CLUSTER_HORIZONTAL_REACH, 0)) return;
        Random random = randomForFeature(sourceChunkX, sourceChunkZ,
                sulfur ? SULFUR_CLUSTER_INDEX : DRIPSTONE_CLUSTER_INDEX, UNDERGROUND_DECORATION_STEP);
        int attempts = sulfur ? between(random, 48, 96)
                : between(random, FFDConfig.dripstoneClusterMinAttempts, FFDConfig.dripstoneClusterMaxAttempts);
        for (int attempt = 0; attempt < attempts; attempt++) {
            int x = (sourceChunkX << 4) + random.nextInt(16);
            int y = sampleFeatureY(random);
            int z = (sourceChunkZ << 4) + random.nextInt(16);
            if (!intersectsTargetChunk(x, z, DRIPSTONE_CLUSTER_HORIZONTAL_REACH, targetChunkX, targetChunkZ)
                    || access.getBiome(x, y, z) != biome
                    || !isUnderground(access, x, y, z)
                    || !isEmptyOrWater(access.getState(x, y, z))) {
                continue;
            }
            int clusterHeight = sulfur ? between(random, 1, 4) : between(random, 3, 6);
            float wetness = sulfur ? 0.0F : clampedGaussian(random, 0.1F, 0.3F, 0.1F, 0.9F);
            float density = randomBetween(random, 0.3F, 0.7F);
            int radiusX = between(random, 2, 8);
            int radiusZ = between(random, 2, 8);
            for (int dx = -radiusX; dx <= radiusX; dx++) {
                for (int dz = -radiusZ; dz <= radiusZ; dz++) {
                    int columnX = x + dx;
                    int columnZ = z + dz;
                    double chance = dripstoneChance(radiusX, radiusZ, dx, dz);
                    placeDripstoneClusterColumn(access, columnX, y, columnZ, dx, dz,
                            clusterHeight, density, wetness, chance, random, sulfur);
                }
            }
        }
    }

    public void placePointedDripstone(int sourceChunkX, int sourceChunkZ,
                                       int targetChunkX, int targetChunkZ, Access access, boolean sulfur) {
        FFDVerticalBiome biome = sulfur ? FFDVerticalBiome.SULFUR_CAVES : FFDVerticalBiome.DRIPSTONE_CAVES;
        if (!canSample(access, biome, sourceChunkX, sourceChunkZ, targetChunkX, targetChunkZ,
            POINTED_DRIPSTONE_HORIZONTAL_REACH, POINTED_SPREAD)) return;
        Random random = randomForFeature(sourceChunkX, sourceChunkZ,
                sulfur ? SULFUR_SPIKE_INDEX : POINTED_DRIPSTONE_INDEX, UNDERGROUND_DECORATION_STEP);
        int attempts = sulfur ? between(random, 192, 256)
                : between(random, FFDConfig.dripstonePointedMinAttempts, FFDConfig.dripstonePointedMaxAttempts);
        for (int attempt = 0; attempt < attempts; attempt++) {
            int originX = (sourceChunkX << 4) + random.nextInt(16);
            int originY = sampleFeatureY(random);
            int originZ = (sourceChunkZ << 4) + random.nextInt(16);
            if (!intersectsTargetChunk(originX, originZ, POINTED_DRIPSTONE_HORIZONTAL_REACH, targetChunkX, targetChunkZ)) {
                continue;
            }
            int placements = between(random, 1, 5);
            for (int placement = 0; placement < placements; placement++) {
                int x = originX + clampedGaussianInt(random, 0.0D, 3.0D, -POINTED_SPREAD, POINTED_SPREAD);
                int y = originY + clampedGaussianInt(random, 0.0D, 0.6D, -2, 2);
                int z = originZ + clampedGaussianInt(random, 0.0D, 3.0D, -POINTED_SPREAD, POINTED_SPREAD);
                if (!validY(y)
                        || access.getBiome(x, y, z) != biome
                        || !isUnderground(access, x, y, z)) {
                    continue;
                }
                boolean floor = random.nextBoolean();
                EnumFacing searchDirection = floor ? EnumFacing.DOWN : EnumFacing.UP;
                EnumFacing tipDirection = searchDirection.getOpposite();
                int airY = findAirAtSurface(access, x, y, z, searchDirection, 12, true);
                if (airY == Integer.MIN_VALUE || !isUnderground(access, x, airY, z)) {
                    continue;
                }
                int supportY = airY + searchDirection.getDirectionVec().getY();
                createDripstoneBasePatch(access, x, supportY, z, random, sulfur);
                int height = random.nextFloat() < 0.2F
                        && isEmptyOrWater(access.getState(x,
                        airY + tipDirection.getDirectionVec().getY(), z)) ? 2 : 1;
                growPointedDripstone(access, x, airY, z, tipDirection, height, false, sulfur);
            }
        }
    }

    public boolean placeDripstoneBase(Access access, int x, int y, int z, boolean sulfur) {
        if (!validY(y)) {
            return false;
        }
        IBlockState existing = access.getState(x, y, z);
        if (sulfur ? !isSulfurBase(existing) : !isDripstoneReplaceable(existing)) {
            return false;
        }
        IBlockState material = sulfur ? FFDSulfurContent.SULFUR.getDefaultState() : stones.dripstoneBlock();
        if (material == null) return false;
        access.setState(x, y, z, material);
        return true;
    }

    public LargeDripstonePlan planLargeDripstone(Access access, int x, int y, int z,
                                                   Random random, boolean ice) {
        if (!isEmptyOrWater(access.getPlanningState(x, y, z))) {
            return null;
        }
        Column column = scanPlanningColumn(access, x, y, z, 30, ice);
        if (column == null || column.floor == Integer.MIN_VALUE
                || column.ceiling == Integer.MIN_VALUE || column.height() < 4) {
            return null;
        }
        int maxRadius = clamp((int) (column.height() * 0.33F), 3, 16);
        if (maxRadius < 3) {
            return null;
        }
        int radius = between(random, 3, maxRadius);
        double stalactiteBluntness = randomBetween(random, 0.3D, 0.9D);
        double stalagmiteBluntness = randomBetween(random, 0.4D, 1.0D);
        double stalactiteScale = randomBetween(random, 0.4D, 2.0D);
        double stalagmiteScale = randomBetween(random, 0.4D, 2.0D);
        WindOffset wind = radius >= 4 && stalactiteBluntness >= 0.6D
                && stalagmiteBluntness >= 0.6D
                ? new WindOffset(y, random, radius) : WindOffset.NONE;
        LargeDripstone stalactite = fitLargeDripstone(access, x, column.ceiling - 1, z,
                false, radius, stalactiteBluntness, stalactiteScale, random.nextLong(), wind);
        LargeDripstone stalagmite = fitLargeDripstone(access, x, column.floor + 1, z,
                true, radius, stalagmiteBluntness, stalagmiteScale, random.nextLong(), wind);
        return stalactite == null && stalagmite == null ? null
                : new LargeDripstonePlan(stalactite, stalagmite, wind);
    }

    public LargeDripstone fitLargeDripstone(Access access, int rootX, int rootY, int rootZ,
                                               boolean pointingUp, int originalRadius,
                                               double bluntness, double scale, long placementSeed,
                                               WindOffset wind) {
        int radius = originalRadius;
        while (radius > 1) {
            int candidateY = rootY;
            int tries = Math.min(10, largeDripstoneHeightAt(0.0F, radius, scale, bluntness));
            for (int attempt = 0; attempt < tries; attempt++) {
                int[] offset = wind.offset(rootX, candidateY, rootZ);
                if (isLava(access.getPlanningState(offset[0], offset[1], offset[2]))) {
                    return null;
                }
                if (circleEmbedded(access, offset[0], offset[1], offset[2], radius)) {
                    return new LargeDripstone(rootX, candidateY, rootZ, pointingUp,
                            radius, bluntness, scale, placementSeed);
                }
                candidateY += pointingUp ? -1 : 1;
            }
            radius /= 2;
        }
        return null;
    }

    public void growPointedDripstone(Access access, int x, int y, int z,
                                      EnumFacing direction, int height, boolean mergedTip, boolean sulfur) {
        if (height <= 0) {
            return;
        }
        int stepY = direction.getDirectionVec().getY();
        IBlockState base = access.getState(x, y - stepY, z);
        if (sulfur ? !isSulfurBase(base) : !isDripstoneBase(base)) {
            return;
        }
        for (int index = 0; index < height; index++) {
            int targetY = y + stepY * index;
            if (!validY(targetY)) {
                return;
            }
            IBlockState existing = access.getState(x, targetY, z);
            boolean wet = sulfur && isSourceWater(existing);
            if (!wet && !isAir(existing)) {
                return;
            }
            BlockPointedDripstone.Thickness thickness;
            if (index == height - 1) {
                thickness = mergedTip ? BlockPointedDripstone.Thickness.TIP_MERGE : BlockPointedDripstone.Thickness.TIP;
            } else if (index == height - 2) {
                thickness = BlockPointedDripstone.Thickness.FRUSTUM;
            } else {
                thickness = index == 0 ? BlockPointedDripstone.Thickness.BASE : BlockPointedDripstone.Thickness.MIDDLE;
            }
            IBlockState pointed = sulfur ? FFDSulfurContent.SULFUR_SPIKE.getDefaultState()
                    .withProperty(BlockPointedDripstone.VERTICAL_DIRECTION, direction)
                    .withProperty(BlockPointedDripstone.THICKNESS, thickness)
                    : stones.pointedDripstone(direction, thickness.getName());
            if (wet) {
                pointed = WaterloggedBlockApi.withWaterlogged(pointed, true);
            }
            if (pointed == null) return;
            access.setState(x, targetY, z, pointed);
            if (wet) {
                access.markFluidUpdate(x, targetY, z);
            }
        }
    }

    public void placeDripstoneClusterColumn(Access access, int x, int y, int z,
                                             int dx, int dz, int clusterHeight,
                                             float density, float wetness,
                                             double chance, Random random, boolean sulfur) {
        Column column = scanColumn(access, x, y, z, 12, false);
        if (column == null || column.floor == Integer.MIN_VALUE
                && column.ceiling == Integer.MIN_VALUE) {
            return;
        }
        if (column.floor != Integer.MIN_VALUE && random.nextFloat() < wetness
                && canPlaceDripstonePool(access, x, column.floor, z)) {
            access.setState(x, column.floor, z, Blocks.WATER.getDefaultState());
            access.markFluidUpdate(x, column.floor, z);
            column.floor--;
        }

        int stalactiteHeight = 0;
        if (column.ceiling != Integer.MIN_VALUE && random.nextDouble() < chance
                && !isLava(access.getState(x, column.ceiling, z))) {
            replaceWithDripstone(access, x, column.ceiling, z,
                    between(random, 2, 4), EnumFacing.UP, sulfur);
            int maxHeight = column.floor == Integer.MIN_VALUE ? clusterHeight
                    : Math.min(clusterHeight, column.ceiling - column.floor);
            stalactiteHeight = sampleClusterHeight(random, dx, dz, density, maxHeight);
        }

        int stalagmiteHeight = 0;
        if (column.floor != Integer.MIN_VALUE && random.nextDouble() < chance
                && !isLava(access.getState(x, column.floor, z))) {
            replaceWithDripstone(access, x, column.floor, z,
                    between(random, 2, 4), EnumFacing.DOWN, sulfur);
            stalagmiteHeight = column.ceiling == Integer.MIN_VALUE
                    ? sampleClusterHeight(random, dx, dz, density, clusterHeight)
                    : Math.max(0, stalactiteHeight + between(random, -1, 1));
        }

        int actualStalactite = stalactiteHeight;
        int actualStalagmite = stalagmiteHeight;
        if (column.floor != Integer.MIN_VALUE && column.ceiling != Integer.MIN_VALUE
                && column.ceiling - stalactiteHeight <= column.floor + stalagmiteHeight) {
            int lowestBottom = Math.max(column.ceiling - stalactiteHeight, column.floor + 1);
            int highestTop = Math.min(column.floor + stalagmiteHeight, column.ceiling - 1);
            int stalactiteBottom = between(random, lowestBottom, highestTop + 1);
            int stalagmiteTop = stalactiteBottom - 1;
            actualStalactite = column.ceiling - stalactiteBottom;
            actualStalagmite = stalagmiteTop - column.floor;
        }
        boolean merge = random.nextBoolean() && actualStalactite > 0 && actualStalagmite > 0
                && column.height() != Integer.MIN_VALUE
                && actualStalactite + actualStalagmite == column.height();
        if (column.ceiling != Integer.MIN_VALUE) {
            growPointedDripstone(access, x, column.ceiling - 1, z,
                    EnumFacing.DOWN, actualStalactite, merge, sulfur);
        }
        if (column.floor != Integer.MIN_VALUE) {
            growPointedDripstone(access, x, column.floor + 1, z,
                    EnumFacing.UP, actualStalagmite, merge, sulfur);
        }
    }

    public interface Access {
        IBlockState getState(int x, int y, int z);

        @Nullable
        default FFDGeneratedBlockEntities.Pending pendingBlockEntities() {
            return null;
        }

        default boolean isMapFeaturesEnabled() {
            return true;
        }

        default IBlockState getPlanningState(int x, int y, int z) {
            return getState(x, y, z);
        }

        /**
         * Only views whose planning state and zoomed biomes are independent of the target may share.
         */
        @Nullable
        default SculkSource sculkSource(int chunkX, int chunkZ) {
            return null;
        }

        BlockFaceShape getFaceShape(int x, int y, int z, EnumFacing face);

        boolean isTargetChunk(int x, int z);

        default int biomeWriteMaxYExclusive() {
            return FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT;
        }

        FFDVerticalBiome getBiome(int x, int y, int z);

        default boolean mayContainZoomed(int minX, int minZ, int maxX, int maxZ, FFDVerticalBiome biome) {
            return true;
        }

        default boolean containsPlanningBiome(int chunkX, int chunkZ, FFDVerticalBiome biome) {
            return true;
        }

        void setState(int x, int y, int z, IBlockState state);

        default void setCaveVineTipAge(int x, int y, int z, int age) { }

        void markFluidUpdate(int x, int y, int z);

        default void markFluidUpdate(int x, int y, int z, boolean explicit) {
            markFluidUpdate(x, y, z);
        }

        int getOceanFloorY(int x, int z);

        default int getPlanningOceanFloorY(int x, int z) {
            return getOceanFloorY(x, z);
        }
    }

    public void placeGlowLichen(int sourceChunkX, int sourceChunkZ,
                                 int targetChunkX, int targetChunkZ, Access access) {
        Random random = randomForFeature(sourceChunkX, sourceChunkZ,
                GLOW_LICHEN_INDEX, VEGETAL_DECORATION_STEP);
        int attempts = between(random, FFDConfig.lushCaveGlowLichenMinAttempts,
                FFDConfig.lushCaveGlowLichenMaxAttempts);
        for (int attempt = 0; attempt < attempts; attempt++) {
            int x = (sourceChunkX << 4) + random.nextInt(16);
            int y = sampleFeatureY(random);
            int z = (sourceChunkZ << 4) + random.nextInt(16);
            if (!intersectsTargetChunk(x, z, FFDConfig.lushCaveGlowLichenSearchRange + 1,
                    targetChunkX, targetChunkZ)) {
                continue;
            }
            if (y > access.getOceanFloorY(x, z) - FFDConfig.glowLichenSurfaceOffset) {
                continue;
            }
            placeGlowLichenFeature(access, x, y, z, random);
        }
    }

    public void placeGlowLichenFeature(Access access, int originX, int originY,
                                        int originZ, Random random) {
        if (!canLichenOccupy(access.getState(originX, originY, originZ))) {
            return;
        }
        EnumFacing[] searchDirections = shuffledLichenDirections(random);
        if (tryPlaceLichen(access, originX, originY, originZ,
                searchDirections, searchDirections.length, random)) {
            return;
        }
        EnumFacing[] placements = new EnumFacing[LICHEN_DIRECTIONS.length];
        for (EnumFacing search : searchDirections) {
            int placementCount = 0;
            EnumFacing excluded = search.getOpposite();
            for (EnumFacing direction : LICHEN_DIRECTIONS) {
                if (direction != excluded) {
                    placements[placementCount++] = direction;
                }
            }
            shuffle(placements, placementCount, random);
            for (int distance = 1; distance <= FFDConfig.lushCaveGlowLichenSearchRange; distance++) {
                int x = originX + search.getDirectionVec().getX() * distance;
                int y = originY + search.getDirectionVec().getY() * distance;
                int z = originZ + search.getDirectionVec().getZ() * distance;
                if (!validY(y) || !canLichenOccupy(access.getState(x, y, z))) {
                    break;
                }
                if (tryPlaceLichen(access, x, y, z, placements, placementCount, random)) {
                    return;
                }
            }
        }
    }

    public boolean tryPlaceLichen(Access access, int x, int y, int z,
                                   EnumFacing[] directions, int directionCount, Random random) {
        for (int index = 0; index < directionCount; index++) {
            EnumFacing face = directions[index];
            int supportX = x + face.getDirectionVec().getX();
            int supportY = y + face.getDirectionVec().getY();
            int supportZ = z + face.getDirectionVec().getZ();
            if (!validY(supportY) || !isLichenSupport(access.getState(supportX, supportY, supportZ))) {
                continue;
            }
            if (!allowsDefaultGlowLichenGeneration(access, x, y, z)) return false;
            IBlockState oldState = access.getState(x, y, z);
            int mask = BlockGlowLichen.getFaceMask(oldState) | BlockGlowLichen.faceBit(face);
            boolean waterlogged = BlockGlowLichen.isGlowLichen(oldState)
                    ? BlockGlowLichen.isWaterlogged(oldState) : isSourceWater(oldState);
            access.setState(x, y, z, BlockGlowLichen.stateFor(mask, waterlogged));
            if (waterlogged) {
                access.markFluidUpdate(x, y, z);
            }
            if (random.nextFloat() < FFDConfig.lushCaveGlowLichenSpreadChance) {
                spreadLichen(access, x, y, z, face, random);
            }
            return true;
        }
        return false;
    }

    public void spreadLichen(Access access, int x, int y, int z,
                              EnumFacing sourceFace, Random random) {
        EnumFacing[] directions = EnumFacing.VALUES.clone();
        shuffle(directions, directions.length, random);
        for (EnumFacing direction : directions) {
            if (direction.getAxis() == sourceFace.getAxis()) {
                continue;
            }
            if (trySpreadLichen(access, x, y, z, direction)
                    || trySpreadLichen(access, x + direction.getDirectionVec().getX(),
                    y + direction.getDirectionVec().getY(), z + direction.getDirectionVec().getZ(), sourceFace)
                    || trySpreadLichen(access, x + direction.getDirectionVec().getX() + sourceFace.getDirectionVec().getX(),
                    y + direction.getDirectionVec().getY() + sourceFace.getDirectionVec().getY(),
                    z + direction.getDirectionVec().getZ() + sourceFace.getDirectionVec().getZ(), sourceFace.getOpposite())) {
                return;
            }
        }
    }

    public boolean trySpreadLichen(Access access, int x, int y, int z, EnumFacing face) {
        if (!validY(y)) {
            return false;
        }
        IBlockState oldState = access.getState(x, y, z);
        if (!canLichenOccupy(oldState) || BlockGlowLichen.hasFace(oldState, face)) {
            return false;
        }
        int supportX = x + face.getDirectionVec().getX();
        int supportY = y + face.getDirectionVec().getY();
        int supportZ = z + face.getDirectionVec().getZ();
        if (!validY(supportY) || !isLichenSupport(access.getState(supportX, supportY, supportZ))) {
            return false;
        }
        if (!allowsDefaultGlowLichenGeneration(access, x, y, z)) return false;
        boolean waterlogged = BlockGlowLichen.isGlowLichen(oldState)
                ? BlockGlowLichen.isWaterlogged(oldState) : isSourceWater(oldState);
        access.setState(x, y, z, BlockGlowLichen.stateFor(
                BlockGlowLichen.getFaceMask(oldState) | BlockGlowLichen.faceBit(face), waterlogged));
        if (waterlogged) {
            access.markFluidUpdate(x, y, z);
        }
        return true;
    }

    private static boolean allowsDefaultGlowLichenGeneration(Access access, int x, int y, int z) {
        VerticalBiomeDefinition biome = access.getBiome(x, y, z).definition();
        return biome == null || biome.allowsDefaultGlowLichenGeneration();
    }

    public void seedSculkPatch(SculkPlanningAccess access, int originX, int originY, int originZ, Random random) {
        if (access.getBiome(originX, originY, originZ) != FFDVerticalBiome.DEEP_DARK) return;
        if (!canSpreadSculkFrom(access, originX, originY, originZ)) return;

        SculkWorldgenCursor[] cursors = access.cursors;
        if (cursors == null) {
            access.cursors = cursors = new SculkWorldgenCursor[SCULK_PATCH_CURSOR_COUNT];
            for (int i = 0; i < cursors.length; ++i) cursors[i] = new SculkWorldgenCursor();
        }
        for (SculkWorldgenCursor cursor : cursors) cursor.reset(originX, originY, originZ);
        int active = cursors.length;
        for (int attempt = 0; attempt < SCULK_PATCH_ATTEMPTS && active > 0; attempt++) {
            int remaining = 0;
            for (int i = 0; i < active; i++) {
                SculkWorldgenCursor cursor = cursors[i];
                cursor.update(access, originX, originY, originZ, random);
                if (cursor.charge > 0) {
                    // Stable compaction without duplicating a cursor in the reusable tail.
                    cursors[i] = cursors[remaining];
                    cursors[remaining++] = cursor;
                }
            }
            active = remaining;
        }
        placeSculkCatalyst(access, originX, originY, originZ, random);
    }

    public void placeSurfaceTallGrass(int sourceChunkX, int sourceChunkZ,
                                       int targetChunkX, int targetChunkZ, Access access) {
        int sourceX = sourceChunkX << 4;
        int sourceZ = sourceChunkZ << 4;
        double noise = biomeInfoNoise.getValue(sourceX / 200.0D, sourceZ / 200.0D);
        if (noise < FFDConfig.lushCaveTallGrassNoiseThreshold) {
            return;
        }
        Random random = randomForFeature(sourceChunkX, sourceChunkZ,
                LUSH_TALL_GRASS_INDEX, VEGETAL_DECORATION_STEP);
        int offset = FFDConfig.lushCaveTallGrassHorizontalOffset;
        for (int candidate = 0; candidate < FFDConfig.lushCaveTallGrassAboveNoiseCount;
             candidate++) {
            if (random.nextInt(FFDConfig.lushCaveTallGrassRarity) != 0) {
                continue;
            }
            int originX = sourceX + random.nextInt(16);
            int originZ = sourceZ + random.nextInt(16);
            if (!intersectsTargetChunk(originX, originZ, offset,
                    targetChunkX, targetChunkZ)) {
                continue;
            }
            int originY = access.getOceanFloorY(originX, originZ) + 1;
            if (!validY(originY)
                    || !isLushCaveUnderground(access, originX, originY, originZ)) {
                continue;
            }
            for (int attempt = 0; attempt < FFDConfig.lushCaveTallGrassPatchAttempts;
                 attempt++) {
                int x = originX + triangle(random,
                        FFDConfig.lushCaveTallGrassHorizontalOffset);
                int y = originY + triangle(random,
                        FFDConfig.lushCaveTallGrassVerticalOffset);
                int z = originZ + triangle(random,
                        FFDConfig.lushCaveTallGrassHorizontalOffset);
                placeTallGrass(access, x, y, z);
            }
        }
    }

    public void placeCeilingMoss(int sourceChunkX, int sourceChunkZ,
                                 int targetChunkX, int targetChunkZ, Access access) {
        Random random = randomForFeature(sourceChunkX, sourceChunkZ,
            LUSH_CEILING_INDEX, VEGETAL_DECORATION_STEP);
        for (int attempt = 0; attempt < FFDConfig.lushCaveMossCeilingAttempts; attempt++) {
            int x = (sourceChunkX << 4) + random.nextInt(16);
            int z = (sourceChunkZ << 4) + random.nextInt(16);
            int reach = FFDConfig.lushCaveMossPatchMaxRadius + 1;
            if (!intersectsTargetChunk(x, z, reach, targetChunkX, targetChunkZ)) {
                continue;
            }
            int y = sampleFeatureY(random);
            if (!shouldSearchLushColumn(access, x, z)) continue;
            int airY = findAirAtSurface(access, x, y, z, EnumFacing.UP, 12, false);
            if (airY != Integer.MIN_VALUE
                && isLushCaveUnderground(access, x, airY, z)) {
                placeCeilingMossPatch(access, x, airY, z, random);
            }
        }
    }

    public void placeCeilingMossPatch(Access access, int originX, int airY,
                                       int originZ, Random random) {
        int radiusX = between(random, FFDConfig.lushCaveMossPatchMinRadius,
                FFDConfig.lushCaveMossPatchMaxRadius) + 1;
        int radiusZ = between(random, FFDConfig.lushCaveMossPatchMinRadius,
                FFDConfig.lushCaveMossPatchMaxRadius) + 1;
        Set<BlockPos> vegetation = new HashSet<>();
        for (int dx = -radiusX; dx <= radiusX; dx++) {
            for (int dz = -radiusZ; dz <= radiusZ; dz++) {
                if (!usePatchColumn(dx, dz, radiusX, radiusZ, random,
                        FFDConfig.lushCaveMossEdgeColumnChance)) {
                    continue;
                }
                int x = originX + dx;
                int z = originZ + dz;
                int surfaceY = findSurfaceNear(access, x, airY, z,
                        EnumFacing.UP, FFDConfig.lushCaveMossPatchVerticalRange);
                if (surfaceY == Integer.MIN_VALUE
                        || !isUnderground(access, x, surfaceY, z)
                        || !isMossReplaceable(access.getState(x, surfaceY + 1, z))) {
                    continue;
                }
                int depth = between(random, FFDConfig.lushCaveMossCeilingMinDepth,
                        FFDConfig.lushCaveMossCeilingMaxDepth);
                boolean placed = false;
                for (int offset = 1; offset <= depth && surfaceY + offset <= MAX_Y; offset++) {
                    int groundY = surfaceY + offset;
                    if (!isMossReplaceable(access.getState(x, groundY, z))) {
                        break;
                    }
                    access.setState(x, groundY, z, lushBlocks().mossBlock());
                    placed = true;
                }
                if (placed) {
                    vegetation.add(new BlockPos(x, surfaceY, z));
                }
            }
        }
        if (lushBlocks().hasCaveVines()) {
            for (BlockPos pos : vegetation) {
                if (random.nextFloat() < FFDConfig.lushCaveMossCeilingVineChance) {
                    placeCaveVineColumn(access, pos.getX(), pos.getY(), pos.getZ(),
                            random.nextInt(6) < 5 ? random.nextInt(4) : 1 + random.nextInt(7), random, false);
                }
            }
        }
    }

    public void placeFloorMoss(int sourceChunkX, int sourceChunkZ,
                                int targetChunkX, int targetChunkZ, Access access) {
        Random random = randomForFeature(sourceChunkX, sourceChunkZ,
                LUSH_FLOOR_INDEX, VEGETAL_DECORATION_STEP);
        for (int attempt = 0; attempt < FFDConfig.lushCaveMossFloorAttempts; attempt++) {
            int x = (sourceChunkX << 4) + random.nextInt(16);
            int z = (sourceChunkZ << 4) + random.nextInt(16);
            int reach = FFDConfig.lushCaveMossPatchMaxRadius + 1;
            if (!intersectsTargetChunk(x, z, reach, targetChunkX, targetChunkZ)) {
                continue;
            }
            int y = sampleFeatureY(random);
            if (!shouldSearchLushColumn(access, x, z)) continue;
            int airY = findAirAtSurface(access, x, y, z, EnumFacing.DOWN, 12, false);
            if (airY != Integer.MIN_VALUE
                    && isLushCaveUnderground(access, x, airY, z)) {
                placeFloorMossPatch(access, x, airY, z, random);
            }
        }
    }

    public void placeFloorMossPatch(Access access, int originX, int airY,
                                     int originZ, Random random) {
        int radiusX = between(random, FFDConfig.lushCaveMossPatchMinRadius,
                FFDConfig.lushCaveMossPatchMaxRadius) + 1;
        int radiusZ = between(random, FFDConfig.lushCaveMossPatchMinRadius,
                FFDConfig.lushCaveMossPatchMaxRadius) + 1;
        Set<BlockPos> vegetation = new HashSet<>();
        for (int dx = -radiusX; dx <= radiusX; dx++) {
            for (int dz = -radiusZ; dz <= radiusZ; dz++) {
                if (!usePatchColumn(dx, dz, radiusX, radiusZ, random,
                        FFDConfig.lushCaveMossEdgeColumnChance)) {
                    continue;
                }
                int x = originX + dx;
                int z = originZ + dz;
                int surfaceY = findSurfaceNear(access, x, airY, z,
                        EnumFacing.DOWN, FFDConfig.lushCaveMossPatchVerticalRange);
                if (surfaceY == Integer.MIN_VALUE
                        || !isUnderground(access, x, surfaceY, z)
                        || !isMossReplaceable(access.getState(x, surfaceY - 1, z))) {
                    continue;
                }
                access.setState(x, surfaceY - 1, z, lushBlocks().mossBlock());
                vegetation.add(new BlockPos(x, surfaceY, z));
            }
        }
        for (BlockPos pos : vegetation) {
            if (random.nextFloat() < FFDConfig.lushCaveMossFloorVegetationChance) {
                placeMossVegetation(access, pos.getX(), pos.getY(), pos.getZ(), random);
            }
        }
    }

    public void placeLushClay(int sourceChunkX, int sourceChunkZ,
                               int targetChunkX, int targetChunkZ, Access access) {
        Random random = randomForFeature(sourceChunkX, sourceChunkZ,
                LUSH_CLAY_INDEX, VEGETAL_DECORATION_STEP);
        for (int attempt = 0; attempt < FFDConfig.lushCaveClayAttempts; attempt++) {
            int x = (sourceChunkX << 4) + random.nextInt(16);
            int z = (sourceChunkZ << 4) + random.nextInt(16);
            int reach = FFDConfig.lushCaveClayPatchMaxRadius + 1;
            if (!intersectsTargetChunk(x, z, reach, targetChunkX, targetChunkZ)) {
                continue;
            }
            int y = sampleFeatureY(random);
            if (!shouldSearchLushColumn(access, x, z)) continue;
            int airY = findAirAtSurface(access, x, y, z, EnumFacing.DOWN, 12, false);
            if (airY != Integer.MIN_VALUE
                    && isLushCaveUnderground(access, x, airY, z)) {
                placeClayPatch(access, x, airY, z, random);
            }
        }
    }

    static void placeTrialCaveVines(World world, Chunk chunk) {
        if (!FFDItems.isLushCaveEnabled() || !lushBlocks().hasCaveVines()) return;
        int offset = DeepCaves.isDeepCaves(world) ? DeepCaves.OFFSET : 0;
        int top = DeepCaves.isDeepCaves(world) ? DeepCaves.ROOF : FFDHeightHooks.maxYExclusive(world);
        Random random = trialVineRandom(world.getSeed(), chunk.x, chunk.z);
        placeCaveVines(chunk.x, chunk.z, new Access() {
            private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

            @Override
            public IBlockState getState(int x, int y, int z) {
                return y + offset >= top ? Blocks.BEDROCK.getDefaultState()
                        : chunk.getBlockState(x, y + offset, z);
            }

            @Override
            public BlockFaceShape getFaceShape(int x, int y, int z, EnumFacing face) {
                return getState(x, y, z).isSideSolid(world, pos.setPos(x, y + offset, z), face)
                        ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
            }

            @Override
            public boolean isTargetChunk(int x, int z) {
                return x >> 4 == chunk.x && z >> 4 == chunk.z;
            }

            @Override
            public FFDVerticalBiome getBiome(int x, int y, int z) {
                return FFDVerticalBiomeManager.getBiome(world, pos.setPos(x, y + offset, z));
            }

            @Override
            public void setState(int x, int y, int z, IBlockState state) {
                world.setBlockState(pos.setPos(x, y + offset, z), state, 2 | 16);
            }

            @Override
            public void setCaveVineTipAge(int x, int y, int z, int age) {
                if (getState(x, y, z).getBlock() instanceof BlockCaveVines) {
                    BlockCaveVines.setAge(world, pos.setPos(x, y + offset, z), age);
                }
            }

            @Override
            public void markFluidUpdate(int x, int y, int z) { }

            @Override
            public int getOceanFloorY(int x, int z) {
                return chunk.getHeightValue(x & 15, z & 15) - offset - 1;
            }
        }, random, true);
    }

    private static Random trialVineRandom(long seed, int x, int z) {
        Random decoration = decorationRandom(seed);
        long origin = (x * 16L * (decoration.nextLong() | 1L) + z * 16L * (decoration.nextLong() | 1L)) ^ seed;
        return decorationRandom(origin + LUSH_VINES_INDEX + 10000L * VEGETAL_DECORATION_STEP);
    }

    public static void placeTrialCaveVines(long seed, int x, int z, Access access) {
        if (FFDItems.isLushCaveEnabled() && lushBlocks().hasCaveVines()) {
            placeCaveVines(x, z, access, trialVineRandom(seed, x, z), true);
        }
    }

    public static Random decorationRandom(long seed) {
        FFDXoroshiroRandom source = new FFDXoroshiroRandom(seed);
        return new Random(0L) {
            @Override
            protected int next(int bits) {
                return (int) (source.nextLong() >>> 64 - bits);
            }
        };
    }

    public static void placeCaveVines(int chunkX, int chunkZ, Access access, Random random, boolean afterStructure) {
        for (int attempt = 0; attempt < FFDConfig.lushCaveVineAttempts; attempt++) {
            int x = (chunkX << 4) + random.nextInt(16);
            int z = (chunkZ << 4) + random.nextInt(16);
            int startY = sampleFeatureY(random);
            int airY = afterStructure ? findCaveVineCeiling(access, x, startY, z)
                    : findAirAtSurface(access, x, startY, z, EnumFacing.UP, 12, false);
            if (airY == Integer.MIN_VALUE || access.getBiome(x, airY, z) != FFDVerticalBiome.LUSH_CAVES
                    || !afterStructure && !isUnderground(access, x, airY, z)) {
                continue;
            }
            int distribution = random.nextInt(15);
            int bodyLength = distribution < 2 ? random.nextInt(20)
                    : distribution < 5 ? random.nextInt(3) : random.nextInt(7);
            placeCaveVineColumn(access, x, airY, z, bodyLength, random, afterStructure);
        }
    }

    public static int findCaveVineCeiling(Access access, int x, int startY, int z) {
        if (!isAir(access.getState(x, startY, z))) return Integer.MIN_VALUE;
        for (int y = startY + 1; y <= startY + 12 && validY(y); y++) {
            if (access.getFaceShape(x, y, z, EnumFacing.DOWN) == BlockFaceShape.SOLID) return y - 1;
            if (!isAir(access.getState(x, y, z))) break;
        }
        return Integer.MIN_VALUE;
    }

    public static void placeCaveVineColumn(Access access, int x, int startY, int z,
                                           int bodyLength, Random random, boolean afterStructure) {
        int length = bodyLength + 1;
        int placed = 0;
        int lookAhead = afterStructure ? 1 : 0;
        for (int offset = 0; offset < length && startY - offset - lookAhead >= MIN_Y; offset++) {
            if (!isAir(access.getState(x, startY - offset - lookAhead, z))) {
                break;
            }
            placed++;
        }
        for (int offset = 0; offset < placed; offset++) {
            boolean tip = offset == placed - 1;
            boolean berries = random.nextInt(5) == (afterStructure ? 4 : 0);
            IBlockState state = lushBlocks().caveVines(tip, berries);
            access.setState(x, startY - offset, z, state);
            if (tip && afterStructure) access.setCaveVineTipAge(x, startY - offset, z, 23 + random.nextInt(3));
        }
    }

    public void placeClayPatch(Access access, int originX, int airY,
                               int originZ, Random random) {
        boolean waterPool = random.nextInt(100) < FFDConfig.lushCaveWaterPoolChance;
        int radiusX = between(random, FFDConfig.lushCaveClayPatchMinRadius,
            FFDConfig.lushCaveClayPatchMaxRadius) + 1;
        int radiusZ = between(random, FFDConfig.lushCaveClayPatchMinRadius,
            FFDConfig.lushCaveClayPatchMaxRadius) + 1;
        int verticalRange = waterPool ? FFDConfig.lushCaveWaterClayVerticalRange
            : FFDConfig.lushCaveDryClayVerticalRange;
        ObjectArrayList<BlockPos> surface = new ObjectArrayList<>();
        for (int dx = -radiusX; dx <= radiusX; dx++) {
            for (int dz = -radiusZ; dz <= radiusZ; dz++) {
                if (!usePatchColumn(dx, dz, radiusX, radiusZ, random,
                    FFDConfig.lushCaveClayEdgeColumnChance)) {
                    continue;
                }
                int x = originX + dx;
                int z = originZ + dz;
                int surfaceY = findSurfaceNear(access, x, airY, z,
                    EnumFacing.DOWN, verticalRange);
                if (surfaceY == Integer.MIN_VALUE
                    || !isUnderground(access, x, surfaceY, z)) {
                    continue;
                }
                int depth = FFDConfig.lushCaveClayPatchDepth
                    + (random.nextFloat() < FFDConfig.lushCaveClayExtraBottomChance ? 1 : 0);
                int groundY = surfaceY - 1;
                if (placeClayGround(access, x, groundY, z, depth)) {
                    surface.add(new BlockPos(x, groundY, z));
                }
            }
        }

        Object[] posArray = surface.elements();
        int posCount = surface.size();
        if (waterPool) {
            int kept = 0;
            for (int i = 0; i < posCount; i++) {
                BlockPos pos = (BlockPos) posArray[i];
                if (!isClaySurfaceExposed(access, pos)) posArray[kept++] = pos;
            }
            posCount = kept;
            for (int posIndex = 0; posIndex < posCount; posIndex++) {
                BlockPos pos = (BlockPos) posArray[posIndex];
                access.setState(pos.getX(), pos.getY(), pos.getZ(), Blocks.WATER.getDefaultState());
                access.markFluidUpdate(pos.getX(), pos.getY(), pos.getZ());
            }
        }

        int chance = waterPool ? FFDConfig.lushCaveWaterDripleafChance
            : FFDConfig.lushCaveDryDripleafChance;
        if (lushBlocks().hasDripleaf() && chance > 0) {
            for (int posIndex = 0; posIndex < posCount; posIndex++) {
                BlockPos pos = (BlockPos) posArray[posIndex];
                if (random.nextInt(100) < chance) {
                    placeDripleaf(access, pos.getX(), waterPool ? pos.getY() : pos.getY() + 1,
                        pos.getZ(), random);
                }
            }
        }
    }

    public void placeRootedAzaleaTree(Access access, int originX, int originY,
                                       int originZ, Random random) {
        if (!isAir(access.getState(originX, originY, originZ))) {
            return;
        }
        int maxY = Math.min(MAX_Y - 1, originY + FFDConfig.lushCaveRootColumnMaxHeight);
        for (int treeY = originY + 1; treeY <= maxY; treeY++) {
            if (!isAllowedTreePosition(access, originX, treeY, originZ)
                    || !hasRequiredTreeSpace(access, originX, treeY, originZ)
                    || !placeAzaleaTree(access, originX, treeY, originZ, random)) {
                continue;
            }
            placeRootedDirtColumn(access, originX, originY, originZ, treeY - 1, random);
            placeHangingRoots(access, originX, originY, originZ, random);
            return;
        }
    }

    public void placeSporeBlossoms(int chunkX, int chunkZ,
                                    FFDVerticalBiomeData biomes, Access access) {
        Random random = randomForFeature(chunkX, chunkZ,
                LUSH_SPORE_INDEX, VEGETAL_DECORATION_STEP);
        for (int attempt = 0; attempt < FFDConfig.lushCaveSporeBlossomAttempts; attempt++) {
            int x = (chunkX << 4) + random.nextInt(16);
            int z = (chunkZ << 4) + random.nextInt(16);
            int airY = findAirAtSurface(access, x, sampleFeatureY(random), z,
                    EnumFacing.UP, 12, false);
            if (airY != Integer.MIN_VALUE && isAir(access.getState(x, airY, z))
                    && isLushCaveUnderground(access, x, airY, z)) {
                access.setState(x, airY, z, lushBlocks().sporeBlossom());
            }
        }
    }

    public void placeClassicVines(int chunkX, int chunkZ,
                                   FFDVerticalBiomeData biomes, Access access) {
        Random random = randomForFeature(chunkX, chunkZ,
                LUSH_CLASSIC_VINE_INDEX, VEGETAL_DECORATION_STEP);
        for (int attempt = 0; attempt < FFDConfig.lushCaveClassicVineAttempts; attempt++) {
            int x = (chunkX << 4) + random.nextInt(16);
            int y = sampleFeatureY(random);
            int z = (chunkZ << 4) + random.nextInt(16);
            if (!isLushCaveUnderground(access, x, y, z)
                    || !isAir(access.getState(x, y, z))) {
                continue;
            }
            for (EnumFacing face : EnumFacing.Plane.HORIZONTAL) {
                int supportX = x + face.getDirectionVec().getX();
                int supportY = y + face.getDirectionVec().getY();
                int supportZ = z + face.getDirectionVec().getZ();
                if (access.getFaceShape(supportX, supportY, supportZ,
                        face.getOpposite()) == BlockFaceShape.SOLID) {
                    access.setState(x, y, z, Blocks.VINE.getDefaultState()
                            .withProperty(BlockVine.getPropertyFor(face), true));
                    break;
                }
            }
        }
    }

    public void placeRootedAzaleaTrees(int sourceChunkX, int sourceChunkZ,
                                       int targetChunkX, int targetChunkZ, Access access) {
        Random random = randomForFeature(sourceChunkX, sourceChunkZ,
            LUSH_AZALEA_INDEX, VEGETAL_DECORATION_STEP);
        int attempts = between(random, FFDConfig.lushCaveAzaleaTreeMin,
            FFDConfig.lushCaveAzaleaTreeMax);
        for (int attempt = 0; attempt < attempts; attempt++) {
            int x = (sourceChunkX << 4) + random.nextInt(16);
            int z = (sourceChunkZ << 4) + random.nextInt(16);
            int reach = Math.max(8, Math.max(FFDConfig.lushCaveRootRadius,
                FFDConfig.lushCaveHangingRootRadius) + 3);
            if (!intersectsTargetChunk(x, z, reach, targetChunkX, targetChunkZ)) {
                continue;
            }
            int y = sampleFeatureY(random);
            if (!shouldSearchLushColumn(access, x, z)) continue;
            int airY = findAirAtSurface(access, x, y, z, EnumFacing.UP, 12, false);
            if (airY != Integer.MIN_VALUE
                && isLushCaveUnderground(access, x, airY, z)) {
                placeRootedAzaleaTree(access, x, airY, z, random);
            }
        }
    }

    public static int findAirAtSurface(Access access, int x, int startY, int z,
                                        EnumFacing searchDirection, int maxSteps,
                                        boolean allowWater) {
        if (!validY(startY) || !isSearchSpace(access.getState(x, startY, z), allowWater)) {
            return Integer.MIN_VALUE;
        }
        int y = startY;
        for (int step = 0; step < maxSteps; step++) {
            int supportY = y + searchDirection.getDirectionVec().getY();
            if (!validY(supportY)) {
                return Integer.MIN_VALUE;
            }
            IBlockState support = access.getState(x, supportY, z);
            if (isSolid(support)) {
                return y;
            }
            if (!isSearchSpace(support, allowWater)) {
                return Integer.MIN_VALUE;
            }
            y = supportY;
        }
        return Integer.MIN_VALUE;
    }

    public static int findSurfaceNear(Access access, int x, int startY, int z,
                                       EnumFacing direction,
                                       int range) {
        int y = clamp(startY, MIN_Y + 1, MAX_Y - 1);
        for (int offset = 0; offset < range && validY(y)
                && isAir(access.getState(x, y, z)); offset++) {
            y += direction.getDirectionVec().getY();
        }
        for (int offset = 0; offset < range && validY(y)
                && !isAir(access.getState(x, y, z)); offset++) {
            y -= direction.getDirectionVec().getY();
        }
        int supportY = y + direction.getDirectionVec().getY();
        return validY(y) && validY(supportY) && isAir(access.getState(x, y, z))
                && isSolid(access.getState(x, supportY, z)) ? y : Integer.MIN_VALUE;
    }

    public Column scanColumn(Access access, int x, int y, int z,
                              int range, boolean requireBaseBoundary) {
        if (!isEmptyOrWater(access.getState(x, y, z))) {
            return null;
        }
        int floor = Integer.MIN_VALUE;
        int ceiling = Integer.MIN_VALUE;
        for (int step = 1; step <= range && y - step >= MIN_Y; step++) {
            IBlockState state = access.getState(x, y - step, z);
            if (isEmptyOrWater(state)) {
                continue;
            }
            if (!requireBaseBoundary || isDripstoneBase(state) || isLava(state)) {
                floor = y - step;
            }
            break;
        }
        for (int step = 1; step <= range && y + step <= MAX_Y; step++) {
            IBlockState state = access.getState(x, y + step, z);
            if (isEmptyOrWater(state)) {
                continue;
            }
            if (!requireBaseBoundary || isDripstoneBase(state) || isLava(state)) {
                ceiling = y + step;
            }
            break;
        }
        return floor == Integer.MIN_VALUE && ceiling == Integer.MIN_VALUE
                ? null : new Column(floor, ceiling);
    }

    public Column scanPlanningColumn(Access access, int x, int y, int z,
                                      int range, boolean ice) {
        if (!isEmptyOrWater(access.getPlanningState(x, y, z))) {
            return null;
        }
        int floor = Integer.MIN_VALUE;
        int ceiling = Integer.MIN_VALUE;
        for (int step = 1; step <= range && y - step >= MIN_Y; step++) {
            IBlockState state = access.getPlanningState(x, y - step, z);
            if (isEmptyOrWater(state)) {
                continue;
            }
            if (isLargeSpeleothemBoundary(state, ice)) {
                floor = y - step;
            }
            break;
        }
        for (int step = 1; step <= range && y + step <= MAX_Y; step++) {
            IBlockState state = access.getPlanningState(x, y + step, z);
            if (isEmptyOrWater(state)) {
                continue;
            }
            if (isLargeSpeleothemBoundary(state, ice)) {
                ceiling = y + step;
            }
            break;
        }
        return floor == Integer.MIN_VALUE && ceiling == Integer.MIN_VALUE
                ? null : new Column(floor, ceiling);
    }

    public boolean isLargeSpeleothemBoundary(IBlockState state, boolean ice) {
        if (isLava(state)) {
            return true;
        }
        if (!ice) {
            return isDripstoneBase(state);
        }
        Block block = state.getBlock();
        return block == Blocks.PACKED_ICE || block == FFDBlocks.CALCITE
                || block == Blocks.STONE && state.getValue(BlockStone.VARIANT) == BlockStone.EnumType.STONE
                || stones.isDeepBase(state);
    }

    public void placeIceCaveDecoration(int chunkX, int chunkZ, Access access) {
        if (!FFDConfig.isContentEnabled("ice_caves")) return;
        for (int sourceX = chunkX - 1; sourceX <= chunkX + 1; sourceX++) {
            for (int sourceZ = chunkZ - 1; sourceZ <= chunkZ + 1; sourceZ++) {
                if (!access.containsPlanningBiome(sourceX, sourceZ, FFDVerticalBiome.ICE_CAVES)) {
                    continue;
                }
                scatterIceCaveFloor(sourceX, sourceZ, access, false);
                if (FFDConfig.isContentEnabled("ice_crystal")) scatterIceCaveFloor(sourceX, sourceZ, access, true);
                if (FFDConfig.isContentEnabled("icicle")) placeIcicleClusters(sourceX, sourceZ, chunkX, chunkZ, access);
            }
        }
        if (!FFDConfig.isContentEnabled("ice_crevasse")) return;
        for (int sourceX = chunkX - 1; sourceX <= chunkX + 1; sourceX++) {
            for (int sourceZ = chunkZ - 1; sourceZ <= chunkZ + 1; sourceZ++) {
                if (access.containsPlanningBiome(sourceX, sourceZ, FFDVerticalBiome.ICE_CAVES)) {
                    iceCrevasse.generate(sourceX, sourceZ, chunkX, chunkZ, access,
                            randomForFeature(sourceX, sourceZ, ICE_CREVASSE_INDEX, UNDERGROUND_DECORATION_STEP));
                }
            }
        }
    }

    public void scatterIceCaveFloor(int chunkX, int chunkZ, Access access, boolean crystal) {
        Random random = randomForFeature(chunkX, chunkZ,
                crystal ? ICE_CRYSTAL_INDEX : ICE_SNOW_INDEX, UNDERGROUND_DECORATION_STEP);
        int attempts = crystal ? between(random, 48, 64) : between(random, 16, 24);
        int spread = crystal ? 2 : 4;
        IBlockState decoration = crystal ? FFDBlocks.ICE_CRYSTAL.getDefaultState()
                .withProperty(BlockAmethystCluster.FACING, EnumFacing.UP) : Blocks.SNOW_LAYER.getDefaultState();
        for (int attempt = 0; attempt < attempts; attempt++) {
            int originX = (chunkX << 4) + random.nextInt(16);
            int originZ = (chunkZ << 4) + random.nextInt(16);
            int originY = sampleFeatureY(random);
            for (int sample = 0; sample < (crystal ? 2 : 32); sample++) {
                int x = originX + random.nextInt(spread + 1) - random.nextInt(spread + 1);
                int z = originZ + random.nextInt(spread + 1) - random.nextInt(spread + 1);
                if (!access.isTargetChunk(x, z)) {
                    continue;
                }
                for (int step = 0; step < 32 && originY - step > MIN_Y; step++) {
                    int y = originY - step;
                    if (!isAir(access.getState(x, y, z))) {
                        break;
                    }
                    IBlockState floor = access.getState(x, y - 1, z);
                    if (isAir(floor)) {
                        continue;
                    }
                    boolean supported = crystal ? floor.getBlock() == Blocks.PACKED_ICE
                            : floor.isFullCube() && floor.getMaterial().isSolid()
                            && floor.getBlock() != Blocks.ICE && floor.getBlock() != Blocks.BARRIER;
                    if (supported && access.getBiome(x, y, z) == FFDVerticalBiome.ICE_CAVES) {
                        access.setState(x, y, z, decoration);
                    }
                    break;
                }
            }
        }
    }

    public void placeIcicleClusters(int sourceX, int sourceZ, int targetX, int targetZ, Access access) {
        Random random = randomForFeature(sourceX, sourceZ, ICICLE_CLUSTER_INDEX, UNDERGROUND_DECORATION_STEP);
        int attempts = between(random, 24, 64);
        for (int attempt = 0; attempt < attempts; attempt++) {
            int x = (sourceX << 4) + random.nextInt(16);
            int y = sampleFeatureY(random);
            int z = (sourceZ << 4) + random.nextInt(16);
            long seed = random.nextLong();
            if (!intersectsTargetChunk(x, z, 6, targetX, targetZ) || !validY(y)
                    || access.getBiome(x, y, z) != FFDVerticalBiome.ICE_CAVES
                    || !isEmptyOrWater(access.getPlanningState(x, y, z))) {
                continue;
            }
            Random cluster = new FeatureRandom(seed);
            int maxHeight = between(cluster, 3, 5);
            float density = randomBetween(cluster, 0.3F, 0.7F);
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    int columnX = x + dx;
                    int columnZ = z + dz;
                    Random column = new FeatureRandom(cluster.nextLong());
                    if (access.isTargetChunk(columnX, columnZ)
                            && column.nextDouble() < dripstoneChance(6, 6, dx, dz)) {
                        placeHangingIcicles(access, columnX, y, columnZ, maxHeight, density, dx, dz, column);
                    }
                }
            }
        }
    }

    public void placeHangingIcicles(Access access, int x, int y, int z, int maxHeight,
                                     float density, int dx, int dz, Random random) {
        if (!isAir(access.getState(x, y, z))) {
            return;
        }
        int ceiling = y + 1;
        while (ceiling <= Math.min(y + 32, MAX_Y) && isAir(access.getState(x, ceiling, z))) {
            ceiling++;
        }
        if (ceiling > Math.min(y + 32, MAX_Y)
                || access.getState(x, ceiling, z).getBlock() != Blocks.PACKED_ICE) {
            return;
        }
        int floor = y - 1;
        while (floor >= Math.max(y - 32, MIN_Y) && isAir(access.getState(x, floor, z))) {
            floor--;
        }
        if (floor >= Math.max(y - 32, MIN_Y) && !isSourceWater(access.getState(x, floor, z))) {
            maxHeight = Math.min(maxHeight, ceiling - floor - 1);
        }
        int height = sampleClusterHeight(random, dx, dz, density, maxHeight);
        for (int offset = 1; offset <= height; offset++) {
            if (!validY(ceiling - offset) || !isAir(access.getState(x, ceiling - offset, z))) {
                height = offset - 1;
                break;
            }
        }
        IBlockState ice = FFDBlocks.ICICLE.getDefaultState()
                .withProperty(BlockPointedDripstone.VERTICAL_DIRECTION, EnumFacing.DOWN);
        for (int offset = 1; offset <= height; offset++) {
            BlockPointedDripstone.Thickness shape;
            if (offset == height) {
                shape = BlockPointedDripstone.Thickness.TIP;
            } else if (offset == height - 1) {
                shape = BlockPointedDripstone.Thickness.FRUSTUM;
            } else {
                shape = offset == 1 ? BlockPointedDripstone.Thickness.BASE
                        : BlockPointedDripstone.Thickness.MIDDLE;
            }
            access.setState(x, ceiling - offset, z, ice.withProperty(BlockPointedDripstone.THICKNESS, shape)
                    .withProperty(BlockIcicle.ATTACHED, offset == 1));
        }
    }

    public boolean canPlaceDripstonePool(Access access, int x, int y, int z) {
        IBlockState state = access.getState(x, y, z);
        if (isSourceWater(state) || stones.isDripstoneBlock(state)
                || stones.isPointedDripstone(state)
                || isSourceWater(access.getState(x, y + 1, z))) {
            return false;
        }
        for (EnumFacing facing : EnumFacing.Plane.HORIZONTAL) {
            if (!canBorderWater(access.getState(x + facing.getDirectionVec().getX(), y,
                    z + facing.getDirectionVec().getZ()))) {
                return false;
            }
        }
        return canBorderWater(access.getState(x, y - 1, z));
    }

    public boolean canBorderWater(IBlockState state) {
        return isDripstoneBase(state) || isSourceWater(state);
    }

    public static int sampleClusterHeight(Random random, int dx, int dz,
                                           float density, int maxHeight) {
        if (maxHeight <= 0 || random.nextFloat() > density) {
            return 0;
        }
        int distance = Math.abs(dx) + Math.abs(dz);
        double mean = clampedMap(distance, 0.0D, 8.0D, maxHeight / 2.0D, 0.0D);
        return (int) clampedGaussian(random, (float) mean, 3.0F, 0.0F, maxHeight);
    }

    public static double dripstoneChance(int radiusX, int radiusZ, int dx, int dz) {
        int distance = Math.min(radiusX - Math.abs(dx), radiusZ - Math.abs(dz));
        return clampedMap(distance, 0.0D, 3.0D, 0.1D, 1.0D);
    }

    public void replaceWithDripstone(Access access, int x, int y, int z,
                                      int count, EnumFacing direction, boolean sulfur) {
        for (int offset = 0; offset < count; offset++) {
            int targetY = y + direction.getDirectionVec().getY() * offset;
            if (!placeDripstoneBase(access, x, targetY, z, sulfur)) {
                return;
            }
        }
    }

    public void createDripstoneBasePatch(Access access, int x, int y, int z,
                                           Random random, boolean sulfur) {
        placeDripstoneBase(access, x, y, z, sulfur);
        for (EnumFacing facing : EnumFacing.Plane.HORIZONTAL) {
            if (random.nextFloat() > 0.7F) {
                continue;
            }
            int x2 = x + facing.getDirectionVec().getX();
            int y2 = y + facing.getDirectionVec().getY();
            int z2 = z + facing.getDirectionVec().getZ();
            placeDripstoneBase(access, x2, y2, z2, sulfur);
            if (random.nextFloat() > 0.5F) {
                continue;
            }
            EnumFacing spread2 = EnumFacing.VALUES[random.nextInt(EnumFacing.VALUES.length)];
            int x3 = x2 + spread2.getDirectionVec().getX();
            int y3 = y2 + spread2.getDirectionVec().getY();
            int z3 = z2 + spread2.getDirectionVec().getZ();
            placeDripstoneBase(access, x3, y3, z3, sulfur);
            if (random.nextFloat() <= 0.5F) {
                EnumFacing spread3 = EnumFacing.VALUES[random.nextInt(EnumFacing.VALUES.length)];
                placeDripstoneBase(access, x3 + spread3.getDirectionVec().getX(), y3 + spread3.getDirectionVec().getY(),
                        z3 + spread3.getDirectionVec().getZ(), sulfur);
            }
        }
    }

    /**
     * Owned by the world's bounded natural-terrain cache, never by a published chunk.
     */
    public static final class SculkSource {
        private final long epoch = FFDConfig.generationEpoch();
        private final int revision = FFDConfig.configurationRevision();
        private final FFDVerticalBiome[] entries = FFDVerticalBiome.samplingEntries();
        private volatile SculkPlan plan;

        public boolean current() {
            return epoch == FFDConfig.generationEpoch() && revision == FFDConfig.configurationRevision()
                && entries == FFDVerticalBiome.samplingEntries();
        }
    }

    static final class SculkPlan {
        private final long veinSeed, patchSeed;
        private final long[] positions;
        private final IBlockState[] states;

        SculkPlan(long veinSeed, long patchSeed, LongArrayList order, Long2ObjectOpenHashMap<IBlockState> changes) {
            this.veinSeed = veinSeed;
            this.patchSeed = patchSeed;
            positions = order.toLongArray();
            states = new IBlockState[positions.length];
            for (int i = 0; i < positions.length; ++i) states[i] = changes.get(positions[i]);
        }

        boolean matches(long vein, long patch) {
            return veinSeed == vein && patchSeed == patch;
        }

        void apply(Long2ObjectOpenHashMap<IBlockState> changes) {
            // The target's scratch map may have grown on earlier sources. Replaying first
            // insertion order reproduces its iteration order, including collisions and resizes.
            for (int i = 0; i < positions.length; ++i) changes.put(positions[i], states[i]);
        }
    }

    public static void placeMossVegetation(Access access, int x, int y, int z, Random random) {
        if (!isAir(access.getState(x, y, z))) {
            return;
        }
        int choice = random.nextInt(96);
        if (choice < 4) {
            if (lushBlocks().hasAzalea()) {
                access.setState(x, y, z, lushBlocks().azalea(true));
            }
        } else if (choice < 11) {
            if (lushBlocks().hasAzalea()) {
                access.setState(x, y, z, lushBlocks().azalea(false));
            }
        } else if (choice < 36) {
            access.setState(x, y, z, lushBlocks().mossCarpet());
        } else if (choice < 86) {
            access.setState(x, y, z, Blocks.TALLGRASS.getDefaultState()
                    .withProperty(BlockTallGrass.TYPE, BlockTallGrass.EnumType.GRASS));
        } else if (y + 1 <= MAX_Y && isAir(access.getState(x, y + 1, z))) {
            access.setState(x, y, z, Blocks.DOUBLE_PLANT.getDefaultState()
                    .withProperty(BlockDoublePlant.VARIANT, BlockDoublePlant.EnumPlantType.GRASS)
                    .withProperty(BlockDoublePlant.HALF, BlockDoublePlant.EnumBlockHalf.LOWER));
            access.setState(x, y + 1, z, Blocks.DOUBLE_PLANT.getDefaultState()
                    .withProperty(BlockDoublePlant.VARIANT, BlockDoublePlant.EnumPlantType.GRASS)
                    .withProperty(BlockDoublePlant.HALF, BlockDoublePlant.EnumBlockHalf.UPPER));
        }
    }

    public static void placeTallGrass(Access access, int x, int y, int z) {
        if (!validY(y) || !validY(y + 1)
                || !isAir(access.getState(x, y, z))
                || !isAir(access.getState(x, y + 1, z))
                || !supportsVegetation(access.getState(x, y - 1, z))) {
            return;
        }
        access.setState(x, y, z, Blocks.DOUBLE_PLANT.getDefaultState()
                .withProperty(BlockDoublePlant.VARIANT, BlockDoublePlant.EnumPlantType.GRASS)
                .withProperty(BlockDoublePlant.HALF, BlockDoublePlant.EnumBlockHalf.LOWER));
        access.setState(x, y + 1, z, Blocks.DOUBLE_PLANT.getDefaultState()
                .withProperty(BlockDoublePlant.VARIANT, BlockDoublePlant.EnumPlantType.GRASS)
                .withProperty(BlockDoublePlant.HALF, BlockDoublePlant.EnumBlockHalf.UPPER));
    }

    public static boolean supportsVegetation(IBlockState state) {
        Block block = state.getBlock();
        return block == Blocks.GRASS || block == Blocks.DIRT || block == Blocks.MYCELIUM
                || block == Blocks.FARMLAND || lushBlocks().isMossBlock(state)
                || lushBlocks().isRootedDirt(state);
    }

    public boolean placeClayGround(Access access, int x, int y, int z, int depth) {
        boolean placed = false;
        for (int offset = 0; offset < depth && y - offset >= MIN_Y; offset++) {
            int groundY = y - offset;
            IBlockState state = access.getState(x, groundY, z);
            if (state.getBlock() == Blocks.CLAY) {
                return true;
            }
            if (!isLushGroundReplaceable(state)) {
                return placed;
            }
            access.setState(x, groundY, z, Blocks.CLAY.getDefaultState());
            placed = true;
        }
        return placed;
    }

    public static boolean isClaySurfaceExposed(Access access, BlockPos pos) {
        if (!isSolid(access.getState(pos.getX(), pos.getY() - 1, pos.getZ()))) {
            return true;
        }
        for (EnumFacing face : EnumFacing.Plane.HORIZONTAL) {
            if (!isSolid(access.getState(pos.getX() + face.getDirectionVec().getX(), pos.getY(),
                    pos.getZ() + face.getDirectionVec().getZ()))) {
                return true;
            }
        }
        return false;
    }

    public static void placeDripleaf(Access access, int x, int baseY, int z, Random random) {
        if (!validY(baseY) || !isDripleafGround(access.getState(x, baseY - 1, z))
                || !isPlantSpace(access.getState(x, baseY, z))) {
            return;
        }
        EnumFacing facing = EnumFacing.getHorizontal(random.nextInt(4));
        if (random.nextInt(5) == 0) {
            if (baseY + 1 > MAX_Y || !isPlantSpace(access.getState(x, baseY + 1, z))) {
                return;
            }
            IBlockState lowerOld = access.getState(x, baseY, z);
            IBlockState upperOld = access.getState(x, baseY + 1, z);
            IBlockState lower = lushBlocks().smallDripleaf(facing,
                    BlockDoublePlant.EnumBlockHalf.LOWER, isSourceWater(lowerOld));
            IBlockState upper = lushBlocks().smallDripleaf(facing,
                    BlockDoublePlant.EnumBlockHalf.UPPER, isSourceWater(upperOld));
            access.setState(x, baseY, z, lower);
            access.setState(x, baseY + 1, z, upper);
            if (isSourceWater(lowerOld)) {
                access.markFluidUpdate(x, baseY, z);
            }
            if (isSourceWater(upperOld)) {
                access.markFluidUpdate(x, baseY + 1, z);
            }
            return;
        }

        int stemHeight = random.nextInt(3) < 2 ? random.nextInt(5) : 0;
        if (baseY + stemHeight > MAX_Y) {
            return;
        }
        for (int offset = 0; offset <= stemHeight; offset++) {
            if (!isPlantSpace(access.getState(x, baseY + offset, z))) {
                return;
            }
        }
        for (int offset = 0; offset < stemHeight; offset++) {
            IBlockState oldState = access.getState(x, baseY + offset, z);
            boolean waterlogged = isSourceWater(oldState);
            access.setState(x, baseY + offset, z,
                    lushBlocks().bigDripleafStem(facing, waterlogged));
            if (waterlogged) {
                access.markFluidUpdate(x, baseY + offset, z);
            }
        }
        IBlockState oldHead = access.getState(x, baseY + stemHeight, z);
        boolean waterloggedHead = isSourceWater(oldHead);
        access.setState(x, baseY + stemHeight, z,
                lushBlocks().bigDripleaf(facing, waterloggedHead));
        if (waterloggedHead) {
            access.markFluidUpdate(x, baseY + stemHeight, z);
        }
    }

    public static boolean isAllowedTreePosition(Access access, int x, int y, int z) {
        return validY(y) && isTreeReplaceable(access.getState(x, y, z))
                && supportsVegetation(access.getState(x, y - 1, z));
    }

    public static boolean hasRequiredTreeSpace(Access access, int x, int treeY, int z) {
        for (int offset = 1; offset <= FFDConfig.lushCaveRequiredVerticalSpaceForTree; offset++) {
            int y = treeY + offset;
            if (y > MAX_Y) {
                return false;
            }
            IBlockState state = access.getState(x, y, z);
            if (isAir(state)) {
                continue;
            }
            if (offset + 1 > FFDConfig.lushCaveAllowedVerticalWaterForTree
                    || state.getMaterial() != Material.WATER) {
                return false;
            }
        }
        return true;
    }

    // Only the read table is reusable. The iteration order of changes and placements
    // depends on their growth history and is part of the source merge order.
    private static final class SculkReads {
        static final ThreadLocal<SculkReads> IDLE = new ThreadLocal<>();
        final Long2ObjectOpenHashMap<IBlockState> base = new Long2ObjectOpenHashMap<>();
        final long[] keys = new long[4 * 4 * 4];
        final IBlockState[] recent = new IBlockState[keys.length];

        // The center, axial and diagonal probes of one spread occupy distinct slots.
        static int slot(int x, int y, int z) {
            return (x & 3) | (y & 3) << 2 | (z & 3) << 4;
        }
    }

    private static final class SculkPlanningAccess {
        private final Access terrain;
        private final Long2ObjectOpenHashMap<IBlockState> changes = new Long2ObjectOpenHashMap<>();
        private SculkReads reads;
        private SculkWorldgenCursor[] cursors;
        private final BlockPos[] movementOffsets = new BlockPos[SCULK_MOVEMENT_OFFSETS.length];
        private final EnumFacing[] supportFaces = new EnumFacing[EnumFacing.VALUES.length];
        private final BlockPos.MutableBlockPos movementTarget = new BlockPos.MutableBlockPos();
        private LongArrayList order;

        private SculkPlanningAccess(Access terrain) {
            this.terrain = terrain;
        }

        private void beginSource() {
            if (reads == null) {
                reads = SculkReads.IDLE.get();
                if (reads == null) reads = new SculkReads();
                else SculkReads.IDLE.set(null);
            } else {
                // The original terrain is shared by all sources, their edits are not.
                Arrays.fill(reads.recent, null);
            }
        }

        private void releaseReads() {
            if (reads == null) return;
            reads.base.clear();
            Arrays.fill(reads.recent, null);
            SculkReads.IDLE.set(reads);
            reads = null;
        }

        public IBlockState getState(int x, int y, int z) {
            if (!validY(y)) return Blocks.AIR.getDefaultState();
            long key = sculkKey(x, y, z);
            int slot = SculkReads.slot(x, y, z);
            IBlockState state = reads.recent[slot];
            if (state != null && reads.keys[slot] == key) return state;
            state = changes.get(key);
            if (state == null) {
                state = reads.base.get(key);
                if (state == null) {
                    state = terrain.getPlanningState(x, y, z);
                    reads.base.put(key, state);
                }
            }
            reads.keys[slot] = key;
            reads.recent[slot] = state;
            return state;
        }

        public boolean isSolid(int x, int y, int z) {
            return getState(x, y, z).isFullCube();
        }

        public FFDVerticalBiome getBiome(int x, int y, int z) {
            return terrain.getBiome(x, y, z);
        }

        public void setState(int x, int y, int z, IBlockState state) {
            long key = sculkKey(x, y, z);
            if (changes.put(key, state) == null && order != null) order.add(key);
            int slot = SculkReads.slot(x, y, z);
            reads.keys[slot] = key;
            reads.recent[slot] = state;
        }
    }

    public static void placeRandomFoliage(Access access, Random random, BlockPos origin) {
        for (int attempt = 0; attempt < 50; attempt++) {
            int x = origin.getX() + random.nextInt(3) - random.nextInt(3);
            int y = origin.getY() + random.nextInt(2) - random.nextInt(2);
            int z = origin.getZ() + random.nextInt(3) - random.nextInt(3);
            if (!validY(y) || !isTreeReplaceable(access.getState(x, y, z))) {
                continue;
            }
            access.setState(x, y, z, lushBlocks().azaleaLeaves(random.nextInt(4) == 0));
        }
    }

    public void placeRootedDirtColumn(Access access, int originX, int originY,
                                       int originZ, int targetY, Random random) {
        if (!lushBlocks().hasRootedDirt()) {
            return;
        }
        for (int y = originY; y < targetY; y++) {
            for (int attempt = 0; attempt < FFDConfig.lushCaveRootPlacementAttempts; attempt++) {
                int x = originX + random.nextInt(FFDConfig.lushCaveRootRadius)
                        - random.nextInt(FFDConfig.lushCaveRootRadius);
                int z = originZ + random.nextInt(FFDConfig.lushCaveRootRadius)
                        - random.nextInt(FFDConfig.lushCaveRootRadius);
                if (isRootReplaceable(access.getState(x, y, z))) {
                    access.setState(x, y, z, lushBlocks().rootedDirt());
                }
            }
        }
    }

    public static void placeHangingRoots(Access access, int originX, int originY,
                                          int originZ, Random random) {
        if (!lushBlocks().hasHangingRoots()) {
            return;
        }
        for (int attempt = 0; attempt < FFDConfig.lushCaveHangingRootPlacementAttempts; attempt++) {
            int x = originX + random.nextInt(FFDConfig.lushCaveHangingRootRadius)
                    - random.nextInt(FFDConfig.lushCaveHangingRootRadius);
            int y = originY + random.nextInt(FFDConfig.lushCaveHangingRootsVerticalSpan)
                    - random.nextInt(FFDConfig.lushCaveHangingRootsVerticalSpan);
            int z = originZ + random.nextInt(FFDConfig.lushCaveHangingRootRadius)
                    - random.nextInt(FFDConfig.lushCaveHangingRootRadius);
            if (validY(y) && isAir(access.getState(x, y, z))
                    && isSolid(access.getState(x, y + 1, z))) {
                access.setState(x, y, z, lushBlocks().hangingRoots());
            }
        }
    }

    public static boolean usePatchColumn(int dx, int dz, int radiusX, int radiusZ,
                                          Random random, float edgeChance) {
        boolean xEdge = dx == -radiusX || dx == radiusX;
        boolean zEdge = dz == -radiusZ || dz == radiusZ;
        if (xEdge && zEdge) {
            return false;
        }
        return !xEdge && !zEdge || random.nextFloat() <= edgeChance;
    }

    public static EnumFacing[] createLichenDirections() {
        EnumFacing[] directions = new EnumFacing[5];
        directions[0] = EnumFacing.UP;
        int index = 1;
        for (EnumFacing facing : EnumFacing.Plane.HORIZONTAL) {
            directions[index++] = facing;
        }
        return directions;
    }

    public static EnumFacing[] shuffledLichenDirections(Random random) {
        EnumFacing[] directions = LICHEN_DIRECTIONS.clone();
        shuffle(directions, directions.length, random);
        return directions;
    }

    public static void shuffle(EnumFacing[] directions, int length, Random random) {
        shuffleInPlace(directions, length, random);
    }

    private static <T> void shuffleInPlace(T[] values, int length, Random random) {
        for (int index = length; index > 1; index--) {
            int swap = random.nextInt(index);
            T value = values[index - 1];
            values[index - 1] = values[swap];
            values[swap] = value;
        }
    }

    public static boolean canLichenOccupy(IBlockState state) {
        return isAir(state) || isSourceWater(state) || BlockGlowLichen.isGlowLichen(state);
    }

    public boolean isLichenSupport(IBlockState state) {
        Block block = state.getBlock();
        return isBaseStone(state) || stones.isDripstoneBlock(state)
                || block == FFDBlocks.CALCITE || block == FFDBlocks.TUFF;
    }

    public boolean isMossReplaceable(IBlockState state) {
        Block block = state.getBlock();
        return isBaseStone(state) || block == Blocks.DIRT || block == Blocks.GRASS
                || block == Blocks.MYCELIUM || lushBlocks().isMossBlock(state)
                || lushBlocks().isRootedDirt(state) || lushBlocks().isCaveVine(state);
    }

    public boolean isLushGroundReplaceable(IBlockState state) {
        Block block = state.getBlock();
        return isMossReplaceable(state) || block == Blocks.CLAY
                || block == Blocks.SAND || block == Blocks.GRAVEL;
    }

    public static boolean isDripleafGround(IBlockState state) {
        Block block = state.getBlock();
        return block == Blocks.GRASS || block == Blocks.DIRT || block == Blocks.CLAY
                || block == Blocks.MYCELIUM || block == Blocks.FARMLAND
                || lushBlocks().isMossBlock(state) || lushBlocks().isRootedDirt(state);
    }

    public boolean isRootReplaceable(IBlockState state) {
        Block block = state.getBlock();
        return isBaseStone(state) || block == Blocks.DIRT || block == Blocks.GRASS
                || block == Blocks.SAND || block == Blocks.GRAVEL || block == Blocks.CLAY
                || block == Blocks.HARDENED_CLAY || block == Blocks.STAINED_HARDENED_CLAY
                || block == Blocks.SNOW || block == Blocks.MYCELIUM
                || lushBlocks().isMossBlock(state) || lushBlocks().isRootedDirt(state)
                || block == FFDBlocks.POWDER_SNOW;
    }

    public static boolean isTreeReplaceable(IBlockState state) {
        Material material = state.getMaterial();
        return material == Material.AIR || material == Material.PLANTS || material == Material.VINE
                || material == Material.LEAVES || material == Material.WATER
                || state.getBlock() == Blocks.SNOW_LAYER || lushBlocks().isHangingRoots(state)
                || lushBlocks().isCaveVine(state);
    }

    public boolean isDripstoneReplaceable(IBlockState state) {
        return isBaseStone(state);
    }

    public boolean isDripstoneBase(IBlockState state) {
        return stones.isDripstoneBlock(state) || isDripstoneReplaceable(state);
    }

    public static boolean isSulfurBase(IBlockState state) {
        return state.getBlock() == FFDSulfurContent.SULFUR || state.getBlock() == FFDSulfurContent.CINNABAR;
    }

    public boolean isBaseStone(IBlockState state) {
        Block block = state.getBlock();
        return block == Blocks.STONE || stones.isDeepBase(state);
    }

    public static boolean isPlantSpace(IBlockState state) {
        return isAir(state) || isSourceWater(state);
    }

    public static FFDLushCaveBlockProvider lushBlocks() {
        return FFDLushCaveBlockProvider.get();
    }

    public static boolean isSearchSpace(IBlockState state, boolean allowWater) {
        return isAir(state) || allowWater && isSourceWater(state);
    }

    public static boolean isEmptyOrWater(IBlockState state) {
        return isAir(state) || isSourceWater(state);
    }

    public static boolean isAir(IBlockState state) {
        return state == null || state.getMaterial() == Material.AIR;
    }

    public static boolean isSolid(IBlockState state) {
        return state != null && state.getMaterial().isSolid();
    }

    public static boolean isLava(IBlockState state) {
        Block block = state.getBlock();
        return block == Blocks.LAVA || block == Blocks.FLOWING_LAVA;
    }

    public static boolean isSourceWater(IBlockState state) {
        if (state == null || state.getMaterial() != Material.WATER
                || !state.getPropertyKeys().contains(BlockLiquid.LEVEL)) {
            return false;
        }
        return state.getValue(BlockLiquid.LEVEL) == 0;
    }

    public static boolean validY(int y) {
        return y >= MIN_Y && y <= MAX_Y;
    }

    public static int sampleFeatureY(Random random) {
        return between(random, MIN_Y, FEATURE_MAX_Y);
    }

    public static boolean isUnderground(Access access, int x, int y, int z) {
        return y <= access.getOceanFloorY(x, z) - MIN_SURFACE_DEPTH;
    }

    public static boolean isPlanningUnderground(Access access, int x, int y, int z) {
        return y <= access.getPlanningOceanFloorY(x, z) - MIN_SURFACE_DEPTH;
    }

    public static boolean isLushCaveUnderground(Access access, int x, int y, int z) {
        return access.getBiome(x, y, z) == FFDVerticalBiome.LUSH_CAVES
                && isUnderground(access, x, y, z);
    }

    public static boolean intersectsTargetChunk(int x, int z, int radius,
                                                  int targetChunkX, int targetChunkZ) {
        int minX = targetChunkX << 4;
        int minZ = targetChunkZ << 4;
        int maxX = minX + 15;
        int maxZ = minZ + 15;
        return x + radius >= minX && x - radius <= maxX
                && z + radius >= minZ && z - radius <= maxZ;
    }

    public static int lushHorizontalReach() {
        int mossReach = FFDConfig.lushCaveMossPatchMaxRadius + 1;
        int clayReach = FFDConfig.lushCaveClayPatchMaxRadius + 1;
        int rootReach = Math.max(8, Math.max(FFDConfig.lushCaveRootRadius,
                FFDConfig.lushCaveHangingRootRadius) + 3);
        return Math.max(mossReach, Math.max(clayReach, rootReach));
    }

    public static int sourceChunkRadius(int horizontalReach) {
        return (Math.max(0, horizontalReach) + 15) / 16;
    }

    public Random randomForFeature(int chunkX, int chunkZ, int featureIndex, int decorationStep) {
        long blockX = (long) chunkX << 4;
        long blockZ = (long) chunkZ << 4;
        long decorationSeed = blockX * decorationXScale + blockZ * decorationZScale ^ worldSeed;
        return new FeatureRandom(decorationSeed + featureIndex + 10000L * decorationStep);
    }

    private static final class FeatureRandom extends Random {
        private static final long serialVersionUID = 1L;

        private FFDXoroshiroRandom source;
        private double nextGaussian;
        private boolean hasNextGaussian;

        FeatureRandom(long seed) {
            super(seed);
        }

        @Override
        public synchronized void setSeed(long seed) {
            source = new FFDXoroshiroRandom(seed);
            hasNextGaussian = false;
        }

        @Override
        protected int next(int bits) {
            return (int) (source.nextLong() >>> 64 - bits);
        }

        @Override
        public int nextInt() {
            return source.nextInt();
        }

        @Override
        public int nextInt(int bound) {
            return source.nextInt(bound);
        }

        @Override
        public long nextLong() {
            return source.nextLong();
        }

        @Override
        public boolean nextBoolean() {
            return source.nextBoolean();
        }

        @Override
        public float nextFloat() {
            return source.nextFloat();
        }

        @Override
        public double nextDouble() {
            return source.nextDouble();
        }

        @Override
        public synchronized double nextGaussian() {
            if (hasNextGaussian) {
                hasNextGaussian = false;
                return nextGaussian;
            }
            double x;
            double y;
            double radiusSquared;
            do {
                x = 2.0D * nextDouble() - 1.0D;
                y = 2.0D * nextDouble() - 1.0D;
                radiusSquared = x * x + y * y;
            } while (radiusSquared >= 1.0D || radiusSquared == 0.0D);
            double multiplier = Math.sqrt(-2.0D * Math.log(radiusSquared) / radiusSquared);
            nextGaussian = y * multiplier;
            hasNextGaussian = true;
            return x * multiplier;
        }
    }

    public static int between(Random random, int min, int max) {
        return min + random.nextInt(max - min + 1);
    }

    public static int triangle(Random random, int radius) {
        return radius <= 0 ? 0 : random.nextInt(radius + 1) - random.nextInt(radius + 1);
    }

    public static float randomBetween(Random random, float min, float max) {
        return min + random.nextFloat() * (max - min);
    }

    public static double randomBetween(Random random, double min, double max) {
        return min + random.nextDouble() * (max - min);
    }

    public static float clampedGaussian(Random random, float mean, float deviation,
                                         float min, float max) {
        return (float) clamp(mean + random.nextGaussian() * deviation, min, max);
    }

    public static int clampedGaussianInt(Random random, double mean, double deviation,
                                          int min, int max) {
        return clamp((int) Math.round(mean + random.nextGaussian() * deviation), min, max);
    }

    public static double clampedMap(double value, double fromMin, double fromMax,
                                     double toMin, double toMax) {
        if (fromMin == fromMax) {
            return toMin;
        }
        double amount = clamp((value - fromMin) / (fromMax - fromMin), 0.0D, 1.0D);
        return toMin + amount * (toMax - toMin);
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public static int dripstoneBitIndex(int x, int y, int z) {
        return ((y - MIN_Y) * 16 + (z & 15)) * 16 + (x & 15);
    }

    public static int largeDripstoneHeightAt(float distance, int radius,
                                               double scale, double bluntness) {
        return (int) speleothemHeight(distance, radius, scale, bluntness);
    }

    public static long fingerprint(long hash, long value) {
        hash ^= value;
        return hash * 0x100000001B3L;
    }

    public static long fingerprint(long hash, LargeDripstone dripstone) {
        if (dripstone == null) {
            return fingerprint(hash, 0L);
        }
        hash = fingerprint(hash, 1L);
        hash = fingerprint(hash, dripstone.rootX);
        hash = fingerprint(hash, dripstone.rootY);
        hash = fingerprint(hash, dripstone.rootZ);
        hash = fingerprint(hash, dripstone.pointingUp ? 1L : 0L);
        hash = fingerprint(hash, dripstone.radius);
        hash = fingerprint(hash, Double.doubleToLongBits(dripstone.bluntness));
        hash = fingerprint(hash, Double.doubleToLongBits(dripstone.scale));
        return fingerprint(hash, dripstone.placementSeed);
    }

    public static IBlockState oakLog() {
        return Blocks.LOG.getDefaultState()
                .withProperty(BlockOldLog.VARIANT, BlockPlanks.EnumType.OAK)
                .withProperty(BlockLog.LOG_AXIS, BlockLog.EnumAxis.Y);
    }

    private final class SculkWorldgenCursor {
        private int x;
        private int y;
        private int z;
        private int charge;
        private int delay;
        private int previousFaces;

        private void reset(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
            charge = SCULK_PATCH_CHARGE;
            delay = 0;
            previousFaces = -1;
        }

        public void update(SculkPlanningAccess access, int originX, int originY, int originZ, Random random) {
            if (charge <= 0) return;
            if (delay > 0) {
                delay--;
                return;
            }

            IBlockState state = access.getState(x, y, z);
            if (state.getBlock() instanceof BlockSculkVein) {
                spreadSculkVeins(access, x, y, z, BlockSculkVein.mask(state));
            } else if (state.getBlock() == FFDBlocks.SCULK || previousFaces == 0) {
                spreadSculkVeins(access, x, y, z, -1);
            } else if (isPlantSpace(state)) {
                for (EnumFacing face : EnumFacing.VALUES) {
                    if (previousFaces < 0) {
                        spreadAtCenter(access, x, y, z, face);
                    } else if ((previousFaces & BlockSculkVein.bit(face)) != 0) {
                        addSculkVeinFace(access, x, y, z, face, access.getState(x, y, z));
                    }
                }
            }

            state = access.getState(x, y, z);
            if (state.getBlock() instanceof BlockSculkVein) {
                if (replaceSculkSubstrate(access, x, y, z, BlockSculkVein.mask(state), random)) charge--;
                else if (random.nextInt(5) == 0) charge /= 2;
            } else if (state.getBlock() == FFDBlocks.SCULK) {
                useSculkCharge(access, originX, originY, originZ, random);
            }
            if (charge <= 0) {
                dischargeSculkVein(access, x, y, z);
                return;
            }

            BlockPos target = movementTarget(access, originX, originZ, random);
            if (target == null) {
                dischargeSculkVein(access, x, y, z);
                charge = 0;
                return;
            }
            dischargeSculkVein(access, x, y, z);
            x = target.getX();
            y = target.getY();
            z = target.getZ();
            previousFaces = BlockSculkVein.mask(access.getState(x, y, z));
            delay = 1;
        }

        public boolean replaceSculkSubstrate(SculkPlanningAccess access, int veinX, int veinY, int veinZ,
                                             int faces, Random random) {
            EnumFacing[] supportFaces = access.supportFaces;
            System.arraycopy(EnumFacing.VALUES, 0, supportFaces, 0, supportFaces.length);
            shuffleInPlace(supportFaces, supportFaces.length, random);
            for (EnumFacing face : supportFaces) {
                if ((faces & BlockSculkVein.bit(face)) == 0) continue;
                int supportX = veinX + face.getFrontOffsetX();
                int supportY = veinY + face.getFrontOffsetY();
                int supportZ = veinZ + face.getFrontOffsetZ();
                if (!validY(supportY)
                    || !isSculkSubstrate(access.getState(supportX, supportY, supportZ))) continue;
                access.setState(supportX, supportY, supportZ, FFDBlocks.SCULK.getDefaultState());
                spreadSculkVeins(access, supportX, supportY, supportZ, -1);
                for (EnumFacing adjacent : EnumFacing.VALUES) {
                    if (adjacent != face.getOpposite()) {
                        dischargeSculkVein(access, supportX + adjacent.getFrontOffsetX(),
                            supportY + adjacent.getFrontOffsetY(), supportZ + adjacent.getFrontOffsetZ());
                    }
                }
                return true;
            }
            return false;
        }

        public void useSculkCharge(SculkPlanningAccess access, int originX, int originY, int originZ, Random random) {
            if (random.nextInt(5) != 0) return;
            int dx = x - originX;
            int dy = y - originY;
            int dz = z - originZ;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance < 1.0D || !canPlaceSculkGrowth(access, x, y, z)) {
                if (random.nextInt(10) != 0) return;
                if (distance < 1.0D) {
                    charge--;
                } else {
                    double falloff = (distance - 1.0D) / 23.0D;
                    double factor = Math.min(1.0D, falloff * falloff);
                    charge -= Math.max(1, (int) (charge * factor * 0.5D));
                }
                return;
            }
            if (random.nextInt(50) < charge) {
                int growthY = y + 1;
                if (!validY(growthY)) {
                    charge = Math.max(0, charge - 50);
                    return;
                }
                IBlockState above = access.getState(x, growthY, z);
                boolean waterlogged = isSourceWater(above);
                IBlockState growth = SculkSpread.growth(random, true, waterlogged);
                access.setState(x, growthY, z, growth);
            }
            charge = Math.max(0, charge - 50);
        }

        public boolean canPlaceSculkGrowth(SculkPlanningAccess access, int blockX, int blockY, int blockZ) {
            if (!isPlantSpace(access.getState(blockX, blockY + 1, blockZ))) return false;
            int inhibitors = 0;
            for (int xOffset = -4; xOffset <= 4; xOffset++) {
                for (int yOffset = 0; yOffset <= 2; yOffset++) {
                    for (int zOffset = -4; zOffset <= 4; zOffset++) {
                        Block block = access.getState(blockX + xOffset, blockY + yOffset, blockZ + zOffset).getBlock();
                        if (block == FFDBlocks.SCULK_SENSOR || block == FFDBlocks.SCULK_SHRIEKER) {
                            if (++inhibitors > 2) return false;
                        }
                    }
                }
            }
            return true;
        }

        public BlockPos movementTarget(SculkPlanningAccess access, int originX, int originZ, Random random) {
            BlockPos[] offsets = access.movementOffsets;
            System.arraycopy(SCULK_MOVEMENT_OFFSETS, 0, offsets, 0, offsets.length);
            shuffleInPlace(offsets, offsets.length, random);
            BlockPos result = null;
            for (BlockPos offset : offsets) {
                int targetX = x + offset.getX();
                int targetY = y + offset.getY();
                int targetZ = z + offset.getZ();
                int dx = targetX - originX;
                int dz = targetZ - originZ;
                if (!validY(targetY)
                    || dx * dx + dz * dz > SCULK_PATCH_RADIUS * SCULK_PATCH_RADIUS
                    || !isSculkBehavior(access.getState(targetX, targetY, targetZ))
                    || !movementUnobstructed(access, x, y, z, offset)) continue;
                result = access.movementTarget.setPos(targetX, targetY, targetZ);
                if (hasSculkSubstrateAccess(access, result)) break;
            }
            return result;
        }
    }

    private static final class ProfiledAccess implements Access {
        private static final int COUNTERS_PER_STAGE = 8;

        private final Access delegate;
        private final long[] counts = new long[9 * COUNTERS_PER_STAGE];
        private final LongOpenHashSet uniqueNeighborReads = new LongOpenHashSet();
        private final LongOpenHashSet uniqueFloorQueries = new LongOpenHashSet();
        private int offset;

        private ProfiledAccess(Access delegate) {
            this.delegate = delegate;
        }

        public static long profileBlockKey(int x, int y, int z) {
            return ((long) x & 0x3FFFFFFL) << 38
                | ((long) z & 0x3FFFFFFL) << 12
                | (long) y & 0xFFFL;
        }

        public void stage(int stage) {
            flushUniqueCounts();
            offset = stage * COUNTERS_PER_STAGE;
        }

        public long[] finish() {
            flushUniqueCounts();
            return counts;
        }

        public void flushUniqueCounts() {
            counts[offset + 6] += uniqueNeighborReads.size();
            counts[offset + 7] += uniqueFloorQueries.size();
            uniqueNeighborReads.clear();
            uniqueFloorQueries.clear();
        }

        @Override
        public IBlockState getState(int x, int y, int z) {
            boolean target = delegate.isTargetChunk(x, z);
            counts[offset + (target ? 0 : 1)]++;
            if (!target && (offset == 0 || offset == 2 * COUNTERS_PER_STAGE)) {
                uniqueNeighborReads.add(profileBlockKey(x, y, z));
            }
            return delegate.getState(x, y, z);
        }

        @Override
        public IBlockState getPlanningState(int x, int y, int z) {
            return delegate.getPlanningState(x, y, z);
        }

        @Override
        public BlockFaceShape getFaceShape(int x, int y, int z, EnumFacing face) {
            counts[offset + 2]++;
            return delegate.getFaceShape(x, y, z, face);
        }

        @Override
        public boolean isTargetChunk(int x, int z) {
            return delegate.isTargetChunk(x, z);
        }

        @Override
        public FFDVerticalBiome getBiome(int x, int y, int z) {
            counts[offset + 3]++;
            return delegate.getBiome(x, y, z);
        }

        @Override
        public boolean mayContainZoomed(int minX, int minZ, int maxX, int maxZ, FFDVerticalBiome biome) {
            return delegate.mayContainZoomed(minX, minZ, maxX, maxZ, biome);
        }

        @Override
        public boolean containsPlanningBiome(int chunkX, int chunkZ, FFDVerticalBiome biome) {
            return delegate.containsPlanningBiome(chunkX, chunkZ, biome);
        }

        @Override
        public void setState(int x, int y, int z, IBlockState state) {
            counts[offset + 5]++;
            delegate.setState(x, y, z, state);
        }

        @Override
        public void markFluidUpdate(int x, int y, int z) {
            delegate.markFluidUpdate(x, y, z);
        }

        @Override
        public int getOceanFloorY(int x, int z) {
            counts[offset + 4]++;
            if (offset == 0 || offset == 2 * COUNTERS_PER_STAGE) {
                uniqueFloorQueries.add((x & 0xFFFFFFFFL) | (long) z << 32);
            }
            return delegate.getOceanFloorY(x, z);
        }

        @Override
        public int getPlanningOceanFloorY(int x, int z) {
            return delegate.getPlanningOceanFloorY(x, z);
        }
    }

    private static final class Column {
        int floor;
        final int ceiling;

        Column(int floor, int ceiling) {
            this.floor = floor;
            this.ceiling = ceiling;
        }

        int height() {
            return floor == Integer.MIN_VALUE || ceiling == Integer.MIN_VALUE
                    ? Integer.MIN_VALUE : ceiling - floor - 1;
        }
    }

    private final class LargeDripstonePlan {
        private final LargeDripstone stalactite;
        private final LargeDripstone stalagmite;
        private final WindOffset wind;
        private final long fingerprint;

        private LargeDripstonePlan(LargeDripstone stalactite, LargeDripstone stalagmite,
                                   WindOffset wind) {
            this.stalactite = stalactite;
            this.stalagmite = stalagmite;
            this.wind = wind;
            long hash = 0xCBF29CE484222325L;
            hash = fingerprint(hash, stalactite);
            hash = fingerprint(hash, stalagmite);
            hash = fingerprint(hash, wind.originY);
            hash = fingerprint(hash, Double.doubleToLongBits(wind.speedX));
            hash = fingerprint(hash, Double.doubleToLongBits(wind.speedZ));
            hash = fingerprint(hash, wind.maxOffset);
            fingerprint = hash;
        }

        public LargeDripstonePlacement place(Access access, IBlockState material) {
            LargeDripstonePlacement result = new LargeDripstonePlacement();
            if (stalactite != null) {
                stalactite.place(access, wind, result, result.stalactiteExpected, material);
            }
            if (stalagmite != null) {
                stalagmite.place(access, wind, result, result.stalagmiteExpected, material);
            }
            return result;
        }

        public String parameters() {
            return "wind:" + wind.describe() + ";down:"
                    + describe(stalactite) + ";up:" + describe(stalagmite);
        }

        public String describe(LargeDripstone dripstone) {
            return dripstone == null ? "none" : dripstone.describe();
        }
    }

    private static final class LargeDripstonePlacement {
        private final BitSet expected = new BitSet(16 * 16 * (MAX_Y - MIN_Y + 1));
        private final BitSet stalactiteExpected = TRACE_LARGE_DRIPSTONE
                ? new BitSet(16 * 16 * (MAX_Y - MIN_Y + 1)) : null;
        private final BitSet stalagmiteExpected = TRACE_LARGE_DRIPSTONE
                ? new BitSet(16 * 16 * (MAX_Y - MIN_Y + 1)) : null;
        private int writes;
    }

    private final class LargeDripstone {
        private final int rootX;
        private final int rootY;
        private final int rootZ;
        private final boolean pointingUp;
        private final int radius;
        private final double bluntness;
        private final double scale;
        private final long placementSeed;

        LargeDripstone(int rootX, int rootY, int rootZ, boolean pointingUp,
                       int radius, double bluntness, double scale, long placementSeed) {
            this.rootX = rootX;
            this.rootY = rootY;
            this.rootZ = rootZ;
            this.pointingUp = pointingUp;
            this.radius = radius;
            this.bluntness = bluntness;
            this.scale = scale;
            this.placementSeed = placementSeed;
        }

        void place(Access access, WindOffset wind, LargeDripstonePlacement result,
                   BitSet traceExpected, IBlockState material) {
            Random random = new FeatureRandom(placementSeed);
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    float currentRadius = (float) Math.sqrt(dx * dx + dz * dz);
                    int height = heightAt(currentRadius);
                    if (currentRadius > radius || height <= 0) {
                        continue;
                    }
                    if (random.nextFloat() < 0.2F) {
                        height = (int) (height * randomBetween(random, 0.8F, 1.0F));
                    }
                    int x = rootX + dx;
                    int y = rootY;
                    int z = rootZ + dz;
                    boolean leftStone = false;
                    int surfaceY = access.getPlanningOceanFloorY(x, z);
                    for (int step = 0; step < height && validY(y)
                            && (!pointingUp || y < surfaceY); step++) {
                        int[] offset = wind.offset(x, y, z);
                        IBlockState state = access.getPlanningState(offset[0], offset[1], offset[2]);
                        if (isAir(state) || isSourceWater(state) || isLava(state)) {
                            leftStone = true;
                            if (access.isTargetChunk(offset[0], offset[2])) {
                                int bitIndex = dripstoneBitIndex(
                                        offset[0], offset[1], offset[2]);
                                result.expected.set(bitIndex);
                                if (traceExpected != null) {
                                    traceExpected.set(bitIndex);
                                }
                                IBlockState actual = access.getState(offset[0], offset[1], offset[2]);
                                if (isAir(actual) || isSourceWater(actual) || isLava(actual)) {
                                    access.setState(offset[0], offset[1], offset[2],
                                            material);
                                    result.writes++;
                                }
                            }
                        } else if (leftStone && isBaseStone(state)) {
                            break;
                        }
                        y += pointingUp ? 1 : -1;
                    }
                }
            }
        }

        public int heightAt(float distance) {
            return largeDripstoneHeightAt(distance, radius, scale, bluntness);
        }

        public String describe() {
            return rootX + "," + rootY + "," + rootZ + ","
                    + (pointingUp ? "up" : "down") + "," + radius + ","
                    + Long.toUnsignedString(Double.doubleToLongBits(bluntness), 16) + ","
                    + Long.toUnsignedString(Double.doubleToLongBits(scale), 16) + ","
                    + Long.toUnsignedString(placementSeed, 16);
        }
    }

    public static String encodeTraceBits(BitSet bits) {
        return bits == null ? "" : Base64.getEncoder().encodeToString(bits.toByteArray());
    }

    private static final class WindOffset {
        static final WindOffset NONE = new WindOffset();

        private final int originY;
        private final double speedX;
        private final double speedZ;
        private final int maxOffset;
        private final boolean enabled;

        WindOffset(int originY, Random random, int radius) {
            this.originY = originY;
            float speed = randomBetween(random, 0.0F, 0.3F);
            float angle = randomBetween(random, 0.0F, (float) Math.PI);
            speedX = Math.cos(angle) * speed;
            speedZ = Math.sin(angle) * speed;
            maxOffset = 16 - radius;
            enabled = true;
        }

        private WindOffset() {
            originY = 0;
            speedX = 0.0D;
            speedZ = 0.0D;
            maxOffset = 0;
            enabled = false;
        }

        int[] offset(int x, int y, int z) {
            if (!enabled) {
                return new int[] {x, y, z};
            }
            int dy = originY - y;
            int dx = clamp((int) Math.floor(speedX * dy), -maxOffset, maxOffset);
            int dz = clamp((int) Math.floor(speedZ * dy), -maxOffset, maxOffset);
            return new int[] {x + dx, y, z + dz};
        }

        String describe() {
            return originY + "," + Long.toUnsignedString(Double.doubleToLongBits(speedX), 16)
                    + "," + Long.toUnsignedString(Double.doubleToLongBits(speedZ), 16)
                    + "," + maxOffset;
        }
    }

    public static boolean circleEmbedded(Access access, int centerX, int centerY,
                                          int centerZ, int radius) {
        if (isAir(access.getPlanningState(centerX, centerY, centerZ))
                || isSourceWater(access.getPlanningState(centerX, centerY, centerZ))
                || isLava(access.getPlanningState(centerX, centerY, centerZ))) {
            return false;
        }
        float increment = 6.0F / radius;
        for (float angle = 0.0F; angle < Math.PI * 2.0F; angle += increment) {
            int x = centerX + (int) (Math.cos(angle) * radius);
            int z = centerZ + (int) (Math.sin(angle) * radius);
            IBlockState state = access.getPlanningState(x, centerY, z);
            if (isAir(state) || isSourceWater(state) || isLava(state)) {
                return false;
            }
        }
        return true;
    }

    public static double speleothemHeight(double distance, double radius,
                                           double scale, double bluntness) {
        distance = Math.max(distance, bluntness);
        double ratio = distance / radius * 0.384D;
        double part1 = 0.75D * Math.pow(ratio, 4.0D / 3.0D);
        double part2 = Math.pow(ratio, 2.0D / 3.0D);
        double part3 = Math.log(ratio) / 3.0D;
        double relative = Math.max(scale * (part1 - part2 - part3), 0.0D);
        return relative / 0.384D * radius;
    }
}
