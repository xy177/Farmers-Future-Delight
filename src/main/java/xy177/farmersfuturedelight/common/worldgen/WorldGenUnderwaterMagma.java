package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeRegistry;
import xy177.farmersfuturedelight.common.block.BlockBubbleColumn;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.world.noise.FFDXoroshiroRandom;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;

import java.util.List;
import java.util.Set;

public final class WorldGenUnderwaterMagma {
    private static final int MIN_Y = FFDModernWorldgenData.MIN_Y;
    private static final int MAX_Y = FFDModernWorldgenData.MIN_Y
            + FFDModernWorldgenData.HEIGHT - 1;
    private static final int FLOOR_SEARCH_RANGE = 5;
    private static final int PLACEMENT_RADIUS = 1;
    private static final float PLACEMENT_PROBABILITY = 0.5F;

    private final long worldSeed;

    public WorldGenUnderwaterMagma(long worldSeed) {
        this.worldSeed = worldSeed;
    }

    public void generateChunk(int chunkX, int chunkZ, Access access) {
        generateChunk(chunkX, chunkZ, access, null);
    }

    private static int belowWater(int x, int y, int z, Access access) {
        for (int i = 1; i < FLOOR_SEARCH_RANGE; i++) {
            if (!isWater(access.getState(x, y - i, z))) return y - i;
        }
        return Integer.MIN_VALUE;
    }

    public static void createBubbleColumn(BlockPos magmaPos, Access access) {
        int x = magmaPos.getX();
        int z = magmaPos.getZ();
        IBlockState columnState = FFDBlocks.BUBBLE_COLUMN.getDefaultState()
                                                         .withProperty(BlockBubbleColumn.DRAG, true);
        for (int y = magmaPos.getY() + 1; y <= MAX_Y; y++) {
            IBlockState state = access.getState(x, y, z);
            if (!isWaterSource(state)) {
                break;
            }
            access.setState(x, y, z, columnState);
        }
    }

    public static boolean isWaterSource(IBlockState state) {
        return (state.getBlock() == Blocks.WATER || state.getBlock() == Blocks.FLOWING_WATER)
            && state.getPropertyKeys().contains(BlockLiquid.LEVEL)
            && state.getValue(BlockLiquid.LEVEL) == 0;
    }

    public void generateChunk(int chunkX, int chunkZ, Access access, WorldGenVerticalCaveBiomes.Access biomes) {
        Access placement = biomes != null && VerticalBiomeRegistry.hasUnderwaterMagmaFilters()
                ? new FilteredPlacement(access, biomes) : access;
        ObjectArrayList<BlockPos> magmaPositions = FFDItems.isBlockRegistered(FFDBlocks.BUBBLE_COLUMN)
            ? new ObjectArrayList<>() : null;
        for (int originChunkX = chunkX - 1; originChunkX <= chunkX + 1; originChunkX++) {
            for (int originChunkZ = chunkZ - 1; originChunkZ <= chunkZ + 1; originChunkZ++) {
                generateFromOrigin(originChunkX, originChunkZ, chunkX, chunkZ, placement, magmaPositions);
            }
        }
        if (magmaPositions != null) {
            Object[] positions = magmaPositions.elements();
            for (int i = 0, size = magmaPositions.size(); i < size; i++) {
                createBubbleColumn((BlockPos) positions[i], access);
            }
        }
    }

    public void generateFromOrigin(int originChunkX, int originChunkZ,
                                    int targetChunkX, int targetChunkZ, Access access,
                                    List<BlockPos> magmaPositions) {
        FFDXoroshiroRandom random = random(originChunkX, originChunkZ);
        int count = 44 + random.nextInt(9);
        int startX = originChunkX << 4;
        int startZ = originChunkZ << 4;
        for (int attempt = 0; attempt < count; attempt++) {
            int x = startX + random.nextInt(16);
            int z = startZ + random.nextInt(16);
            int y = MIN_Y + random.nextInt(MAX_Y - MIN_Y + 1);
            int floorY = candidateFloor(x, y, z, access);
            if (floorY != Integer.MIN_VALUE) {
                placeOnFloor(x, floorY, z, targetChunkX, targetChunkZ, access, random, magmaPositions);
            }
        }
    }

    private int candidateFloor(int x, int y, int z, Access access) {
        return access.isBelowSurface(x, y, z) ? waterFloor(x, y, z, access) : Integer.MIN_VALUE;
    }

    public int waterFloor(int x, int y, int z, Access access) {
        if (!isWater(access.getState(x, y, z))) return Integer.MIN_VALUE;
        int floor = belowWater(x, y, z, access);
        return floor < MIN_Y || floor > MAX_Y ? Integer.MIN_VALUE : floor;
    }

    public void placeAt(int x, int y, int z, int targetChunkX, int targetChunkZ,
                         Access access, FFDXoroshiroRandom random,
                         List<BlockPos> magmaPositions) {
        int floorY = waterFloor(x, y, z, access);
        if (floorY != Integer.MIN_VALUE) {
            placeOnFloor(x, floorY, z, targetChunkX, targetChunkZ, access, random, magmaPositions);
        }
    }

    private void placeOnFloor(int x, int floorY, int z, int targetChunkX, int targetChunkZ,
                              Access access, FFDXoroshiroRandom random, List<BlockPos> magmaPositions) {
        if (((x + PLACEMENT_RADIUS) >> 4) < targetChunkX || ((x - PLACEMENT_RADIUS) >> 4) > targetChunkX
            || ((z + PLACEMENT_RADIUS) >> 4) < targetChunkZ || ((z - PLACEMENT_RADIUS) >> 4) > targetChunkZ) {
            int side = PLACEMENT_RADIUS * 2 + 1;
            random.consume(side * side * side);
            return;
        }
        for (int dx = -PLACEMENT_RADIUS; dx <= PLACEMENT_RADIUS; dx++) {
            for (int dy = -PLACEMENT_RADIUS; dy <= PLACEMENT_RADIUS; dy++) {
                for (int dz = -PLACEMENT_RADIUS; dz <= PLACEMENT_RADIUS; dz++) {
                    if (random.nextFloat() >= PLACEMENT_PROBABILITY) {
                        continue;
                    }
                    int targetX = x + dx;
                    int targetY = floorY + dy;
                    int targetZ = z + dz;
                    if ((targetX >> 4) != targetChunkX || (targetZ >> 4) != targetChunkZ
                            || targetY < MIN_Y || targetY > MAX_Y
                            || !isValidPlacement(targetX, targetY, targetZ, access)) {
                        continue;
                    }
                    if (access.placeMagma(targetX, targetY, targetZ) && magmaPositions != null) {
                        magmaPositions.add(new BlockPos(targetX, targetY, targetZ));
                    }
                }
            }
        }
    }

    public int scanFloor(int x, int y, int z, Access access) {
        return isWater(access.getState(x, y, z)) ? belowWater(x, y, z, access) : y;
    }

    public boolean isValidPlacement(int x, int y, int z, Access access) {
        if (isWaterOrAir(access.getState(x, y, z))
                || isVisibleFromOutside(x, y - 1, z, EnumFacing.UP, access)) {
            return false;
        }
        for (EnumFacing direction : EnumFacing.HORIZONTALS) {
            if (isVisibleFromOutside(x + direction.getFrontOffsetX(),
                    y + direction.getFrontOffsetY(),
                    z + direction.getFrontOffsetZ(),
                    direction.getOpposite(), access)) {
                return false;
            }
        }
        return true;
    }

    public boolean isVisibleFromOutside(int x, int y, int z,
                                         EnumFacing coveredDirection, Access access) {
        return access.getFaceShape(x, y, z, coveredDirection) != BlockFaceShape.SOLID;
    }

    public static boolean isWaterOrAir(IBlockState state) {
        return isWater(state) || state.getBlock() == Blocks.AIR;
    }

    public static boolean isWater(IBlockState state) {
        return state != null && state.getBlock() == Blocks.WATER;
    }

    public FFDXoroshiroRandom random(int chunkX, int chunkZ) {
        long mixed = mix64(worldSeed ^ 0x4F1BBCDCBFA54001L
                ^ (long) chunkX * 341873128712L
                ^ (long) chunkZ * 132897987541L);
        return new FFDXoroshiroRandom(mixed);
    }

    public static long mix64(long value) {
        value = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
        value = (value ^ value >>> 27) * 0x94D049BB133111EBL;
        return value ^ value >>> 31;
    }

    public interface Access {
        IBlockState getState(int x, int y, int z);

        void setState(int x, int y, int z, IBlockState state);

        default boolean placeMagma(int x, int y, int z) {
            setState(x, y, z, Blocks.MAGMA.getDefaultState());
            return true;
        }

        int surfaceY(int x, int z);

        default boolean isBelowSurface(int x, int y, int z) {
            return y <= surfaceY(x, z) - 2;
        }

        BlockFaceShape getFaceShape(int x, int y, int z, EnumFacing face);
    }

    private static final class FilteredPlacement implements Access {
        private final Access terrain;
        private final WorldGenVerticalCaveBiomes.Access biomes;
        private final Set<BlockPos> rejectedMagma = new ObjectOpenHashSet<>();

        FilteredPlacement(Access terrain, WorldGenVerticalCaveBiomes.Access biomes) {
            this.terrain = terrain;
            this.biomes = biomes;
        }

        @Override
        public boolean placeMagma(int x, int y, int z) {
            BlockPos pos = new BlockPos(x, y, z);
            if (rejectedMagma.contains(pos)) {
                return false;
            }
            if (VerticalBiomeRegistry.allowsUnderwaterMagma(biomes.getBiome(x, y, z).registryName(), pos)) {
                return Access.super.placeMagma(x, y, z);
            }
            rejectedMagma.add(pos);
            return false;
        }

        @Override
        public IBlockState getState(int x, int y, int z) {
            return terrain.getState(x, y, z);
        }

        @Override
        public void setState(int x, int y, int z, IBlockState state) {
            terrain.setState(x, y, z, state);
        }

        @Override
        public int surfaceY(int x, int z) {
            return terrain.surfaceY(x, z);
        }

        @Override
        public boolean isBelowSurface(int x, int y, int z) {
            return terrain.isBelowSurface(x, y, z);
        }

        @Override
        public BlockFaceShape getFaceShape(int x, int y, int z, EnumFacing face) {
            return !rejectedMagma.isEmpty() && rejectedMagma.contains(new BlockPos(x, y, z))
                    ? BlockFaceShape.SOLID : terrain.getFaceShape(x, y, z, face);
        }
    }
}
