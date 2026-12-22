package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.block.Block;
import net.minecraft.block.BlockSign;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.worldgen.WorldGenVerticalCaveBiomes.Access;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

final class WorldGenIceCrevasse {
    private static final int MIN_Y = FFDModernWorldgenData.MIN_Y;
    private static final int MAX_Y = MIN_Y + FFDModernWorldgenData.HEIGHT - 1;
    private static final int SURFACE_RANGE = 8;
    private static final int BRANCH_LENGTH = 8;
    private static final int HORIZONTAL_REACH = BRANCH_LENGTH + 3;
    private static final IBlockState AIR = Blocks.AIR.getDefaultState();
    private static final IBlockState WATER = Blocks.WATER.getDefaultState();
    private final FFDModernStoneProvider stones;

    WorldGenIceCrevasse(FFDModernStoneProvider stones) {
        this.stones = stones;
    }

    void generate(int sourceX, int sourceZ, int targetX, int targetZ, Access access, Random random) {
        for (int attempt = 0; attempt < 16; attempt++) {
            int x = (sourceX << 4) + random.nextInt(16);
            int z = (sourceZ << 4) + random.nextInt(16);
            int y = MIN_Y + 24 + random.nextInt(MAX_Y - 64 - MIN_Y - 24 + 1);
            long seed = random.nextLong();
            if (x + HORIZONTAL_REACH < (targetX << 4) || x - HORIZONTAL_REACH > (targetX << 4) + 15
                    || z + HORIZONTAL_REACH < (targetZ << 4) || z - HORIZONTAL_REACH > (targetZ << 4) + 15) {
                continue;
            }
            for (int step = 0; step <= SURFACE_RANGE; step++) {
                int surfaceY = y - step;
                IBlockState state = access.getPlanningState(x, surfaceY, z);
                if (carvable(state)) {
                    if (access.getBiome(x, surfaceY, z) == FFDVerticalBiome.ICE_CAVES) {
                        carve(access, new BlockPos(x, surfaceY, z), new Random(seed));
                    }
                    break;
                }
                if (state.getBlock() != Blocks.AIR) {
                    break;
                }
            }
        }
    }

    public static ObjectArrayList<Column> connectedColumns(Long2ObjectMap<Column> columns, BlockPos origin) {
        ObjectArrayList<Column> connected = new ObjectArrayList<>(columns.size());
        long originKey = key(origin.getX(), origin.getZ());
        Column initialColumn = columns.get(originKey);
        if (initialColumn == null || hasSteepNeighbor(columns, initialColumn)) {
            return connected;
        }
        LongOpenHashSet visited = new LongOpenHashSet();
        visited.add(originKey);
        connected.add(initialColumn);
        Object[] queue = connected.elements();
        int tail = 1;
        for (int index = 0; index < tail; index++) {
            BlockPos surface = ((Column) queue[index]).surface;
            for (EnumFacing side : EnumFacing.HORIZONTALS) {
                BlockPos neighbor = surface.offset(side);
                long key = key(neighbor.getX(), neighbor.getZ());
                Column candidate = columns.get(key);
                if (candidate != null && visited.add(key) && !hasSteepNeighbor(columns, candidate)) {
                    connected.add(candidate);
                    tail++;
                }
            }
        }
        return connected;
    }

    public static boolean hasSteepNeighbor(Long2ObjectMap<Column> columns, Column column) {
        for (EnumFacing side : EnumFacing.HORIZONTALS) {
            BlockPos neighbor = column.surface.offset(side);
            Column candidate = columns.get(key(neighbor.getX(), neighbor.getZ()));
            if (candidate != null && Math.abs(candidate.surface.getY() - neighbor.getY()) > 1) {
                return true;
            }
        }
        return false;
    }

    public int findSurface(Access access, int x, int centerY, int z) {
        int startY = Math.min(MAX_Y - 1, centerY + SURFACE_RANGE / 2);
        int bottomY = Math.max(MIN_Y, startY - SURFACE_RANGE);
        boolean airAbove = access.getPlanningState(x, startY + 1, z).getBlock() == Blocks.AIR;
        for (int y = startY; y >= bottomY; y--) {
            IBlockState state = access.getPlanningState(x, y, z);
            if (airAbove && carvable(state)) {
                return y;
            }
            airAbove = state.getBlock() == Blocks.AIR;
        }
        return MIN_Y - 1;
    }

    public void carve(Access access, BlockPos origin, Random random) {
        int depth = 6 + random.nextInt(5);
        if (origin.getY() <= MIN_Y + depth) {
            return;
        }
        float angle = random.nextFloat() * (float) (2 * Math.PI);
        int fillDepth = 4 + random.nextInt(3);
        Long2ObjectOpenHashMap<Column> columns = new Long2ObjectOpenHashMap<>();
        appendBranch(access, columns, origin, angle, depth, random);
        appendBranch(access, columns, origin, angle + (float) Math.PI, depth, random);
        ObjectArrayList<Column> connected = connectedColumns(columns, origin);
        int columnCount = connected.size();
        if (columnCount < 10) {
            return;
        }
        columns.clear();
        int fillY = origin.getY() - fillDepth;
        Object[] columnArray = connected.elements();
        for (int columnIndex = 0; columnIndex < columnCount; columnIndex++) {
            Column column = (Column) columnArray[columnIndex];
            columns.put(key(column.surface.getX(), column.surface.getZ()), column);
            fillY = Math.min(fillY, column.surface.getY() - 1);
        }
        connected.sort(Comparator.comparingInt((Column c) -> c.surface.getX())
                .thenComparingInt(c -> c.surface.getZ()));
        Map<BlockPos, IBlockState> edits = new HashMap<>();
        columnArray = connected.elements();
        for (int columnIndex = 0; columnIndex < columnCount; columnIndex++) {
            Column column = (Column) columnArray[columnIndex];
            carveColumn(access, columns, column, fillY, edits);
        }
        for (Map.Entry<BlockPos, IBlockState> entry : edits.entrySet()) {
            BlockPos pos = entry.getKey();
            IBlockState state = entry.getValue();
            access.setState(pos.getX(), pos.getY(), pos.getZ(), state);
            if (state == WATER) {
                access.markFluidUpdate(pos.getX(), pos.getY(), pos.getZ());
            }
        }
    }

    public void appendBranch(Access access, Long2ObjectMap<Column> columns, BlockPos origin,
                              float angle, int depth, Random random) {
        double cursorX = origin.getX();
        double cursorZ = origin.getZ();
        int previousY = origin.getY();
        float acceleration = 0.0F;
        for (int step = 0; step < BRANCH_LENGTH; step++) {
            float turn = (float) random.nextGaussian() * random.nextFloat();
            acceleration = acceleration * 0.5F + turn * 4.0F;
            int cursorBlockX = MathHelper.floor(cursorX += Math.cos(angle));
            angle += acceleration * 0.05F;
            int cursorBlockZ = MathHelper.floor(cursorZ += Math.sin(angle));
            int surface = findSurface(access, cursorBlockX, previousY, cursorBlockZ);
            if (surface < MIN_Y) {
                continue;
            }
            float taper = 1.0F - step / (float) BRANCH_LENGTH * 0.6F;
            float radius = Math.max(2.0F * taper, 0.5F);
            int expansion = MathHelper.ceil(radius);
            int maxDepth = Math.max((int) (depth * taper), 1);
            for (int dx = -expansion; dx <= expansion; dx++) {
                for (int dz = -expansion; dz <= expansion; dz++) {
                    int x = cursorBlockX + dx;
                    int z = cursorBlockZ + dz;
                    long key = key(x, z);
                    if (dx * dx + dz * dz > radius * radius || columns.containsKey(key)) {
                        continue;
                    }
                    int y = findSurface(access, x, surface, z);
                    if (y < MIN_Y) {
                        continue;
                    }
                    int bottom = y;
                    while (y - bottom + 1 < maxDepth && bottom > MIN_Y
                            && carvable(access.getPlanningState(x, bottom - 1, z))) {
                        bottom--;
                    }
                    columns.put(key, new Column(new BlockPos(x, y, z), bottom, access.getPlanningState(x, y, z)));
                }
            }
            previousY = surface;
        }
    }

    public void carveColumn(Access access, Long2ObjectMap<Column> columns, Column column,
                             int fillY, Map<BlockPos, IBlockState> edits) {
        boolean carved = false;
        for (BlockPos pos = column.surface; pos.getY() >= column.bottom; pos = pos.down()) {
            boolean filled = pos.getY() <= fillY;
            if (!filled && touchesLiquid(access, edits, pos)) {
                break;
            }
            for (EnumFacing side : EnumFacing.HORIZONTALS) {
                BlockPos neighbor = pos.offset(side);
                Column adjoining = columns.get(key(neighbor.getX(), neighbor.getZ()));
                IBlockState state = state(access, edits, neighbor);
                if (!blocksFluid(state) && (adjoining == null || !adjoining.contains(pos.getY()))
                        && state.getBlock() != (filled ? Blocks.WATER : Blocks.AIR)) {
                    edits.put(neighbor, column.original);
                }
            }
            if (filled && pos.getY() == column.bottom) {
                BlockPos below = pos.down();
                IBlockState state = state(access, edits, below);
                if (!blocksFluid(state) && state.getBlock() != Blocks.WATER) {
                    edits.put(below, column.original);
                }
            }
            edits.put(pos, filled ? WATER : AIR);
            carved = true;
        }
        if (carved) {
            if (FFDConfig.isContentEnabled("brittle_ice")) {
                edits.put(column.surface, FFDBlocks.BRITTLE_ICE.getDefaultState());
            }
        }
    }

    public static boolean touchesLiquid(Access access, Map<BlockPos, IBlockState> edits, BlockPos pos) {
        for (EnumFacing side : EnumFacing.HORIZONTALS) {
            IBlockState state = state(access, edits, pos.offset(side));
            if (state.getMaterial().isLiquid() || WaterloggedBlockApi.isWaterlogged(state)) {
                return true;
            }
        }
        return false;
    }

    public static IBlockState state(Access access, Map<BlockPos, IBlockState> edits, BlockPos pos) {
        IBlockState edited = edits.get(pos);
        return edited != null ? edited : access.getPlanningState(pos.getX(), pos.getY(), pos.getZ());
    }

    public static boolean blocksFluid(IBlockState state) {
        return state.getMaterial().blocksMovement() || state.getBlock() instanceof BlockSign;
    }

    public boolean carvable(IBlockState state) {
        Block block = state.getBlock();
        return block == Blocks.STONE || block == FFDBlocks.CALCITE || block == Blocks.PACKED_ICE
                || stones.isDeepBase(state) || block == stones.tuff().getBlock();
    }

    public static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    private static final class Column {
        final BlockPos surface;
        final int bottom;
        final IBlockState original;

        Column(BlockPos surface, int bottom, IBlockState original) {
            this.surface = surface;
            this.bottom = bottom;
            this.original = original;
        }

        boolean contains(int y) {
            return y >= bottom && y <= surface.getY();
        }
    }
}
