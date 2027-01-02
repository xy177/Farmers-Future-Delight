package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.block.BlockStone;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import xy177.farmersfuturedelight.common.world.noise.FFDXoroshiroRandom;
import xy177.farmersfuturedelight.common.world.terrain.FFDDensityFunction;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;

import javax.annotation.Nullable;
import java.util.function.Consumer;

public final class WorldGenModernOreVeins {
    private static final int MIN_VEIN_Y = -60;
    private static final int MAX_VEIN_Y = 50;
    private static final float VEININESS_THRESHOLD = 0.4F;
    private static final int EDGE_ROUNDOFF_BEGIN = 20;
    private static final double MAX_EDGE_ROUNDOFF = 0.2D;
    private static final double[] EDGE_ROUNDOFF = edgeRoundoff();
    private static final float VEIN_SOLIDNESS = 0.7F;
    private static final float MIN_RICHNESS = 0.1F;
    private static final float MAX_RICHNESS = 0.3F;
    private static final float MAX_RICHNESS_THRESHOLD = 0.6F;
    private static final float RAW_ORE_BLOCK_CHANCE = 0.02F;
    private static final float MIN_GAP_NOISE = -0.3F;

    private final FFDModernWorldgenData.VeinDensityComponents density;
    private final FFDXoroshiroRandom.PositionalFactory oreRandom;
    private final VeinType copper;
    private final VeinType iron;

    public WorldGenModernOreVeins(FFDModernWorldgenData data, FFDModernStoneProvider stones) {
        density = data.veinDensityComponents();
        oreRandom = data.positionalFactory("minecraft:ore");

        IBlockState copperOre = stones.normalCopperOre();
        IBlockState rawCopperBlock = stones.rawCopperBlock();
        copper = new VeinType(copperOre, rawCopperBlock,
                Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT,
                        BlockStone.EnumType.GRANITE), 0, 50);

        iron = new VeinType(stones.ironOre(), stones.rawIronBlock(), stones.tuff(), -60, -8);
    }

    public void visitMaterials(Consumer<IBlockState> output) {
        for (VeinType vein : new VeinType[]{copper, iron}) {
            if (vein.ore == null) continue;
            output.accept(vein.ore);
            output.accept(vein.rawOreBlock);
            output.accept(vein.filler);
        }
    }

    @Nullable
    public IBlockState stateAt(int x, int y, int z) {
        if (!inVeinRange(y)) return null;
        double toggle = density.toggleFunction().sample(x, y, z);
        VeinType type = candidate(y, toggle);
        if (type == null || density.ridgedFunction().sample(x, y, z) >= 0.0D) return null;
        return material(x, y, z, toggle, type);
    }

    public Sampler sampler(int startX, int startZ) {
        return new Sampler(startX, startZ);
    }

    @Nullable
    public IBlockState stateAt(int x, int y, int z, double toggle, double ridged) {
        if (!inVeinRange(y) || ridged >= 0.0D) return null;
        VeinType type = candidate(y, toggle);
        return type == null ? null : material(x, y, z, toggle, type);
    }

    private boolean inVeinRange(int y) {
        return y >= MIN_VEIN_Y && y <= MAX_VEIN_Y && (y <= iron.maxY || y >= copper.minY);
    }

    private static double[] edgeRoundoff() {
        double[] offsets = new double[EDGE_ROUNDOFF_BEGIN + 1];
        for (int i = 0; i < offsets.length; i++) {
            offsets[i] = clampedMap(i, 0.0D, EDGE_ROUNDOFF_BEGIN, -MAX_EDGE_ROUNDOFF, 0.0D);
        }
        return offsets;
    }

    @Nullable
    private VeinType candidate(int y, double toggle) {
        // Roundoff is non-positive. Reject weak toggles before touching either ridge lattice.
        if (Math.abs(toggle) < VEININESS_THRESHOLD) return null;
        VeinType type = toggle > 0.0D ? copper : iron;
        int distance = Math.min(type.maxY - y, y - type.minY);
        if (type.ore == null || !passesEdge(toggle, distance)) return null;
        return type;
    }

    static boolean passesEdge(double toggle, int distance) {
        return distance >= 0 && !(Math.abs(toggle) + EDGE_ROUNDOFF[Math.min(distance, EDGE_ROUNDOFF_BEGIN)]
                < VEININESS_THRESHOLD);
    }

    @Nullable
    private IBlockState material(int x, int y, int z, double toggle, VeinType type) {
        FFDXoroshiroRandom random = oreRandom.at(x, y, z);
        if (random.nextFloat() > VEIN_SOLIDNESS) {
            return null;
        }

        double richness = clampedMap(Math.abs(toggle), VEININESS_THRESHOLD,
                MAX_RICHNESS_THRESHOLD, MIN_RICHNESS, MAX_RICHNESS);
        if (random.nextFloat() < richness && density.gap().sample(x, y, z) > MIN_GAP_NOISE) {
            return random.nextFloat() < RAW_ORE_BLOCK_CHANCE && type.rawOreBlock != null
                    ? type.rawOreBlock : type.ore;
        }
        return type.filler;
    }

    public static double clampedMap(double value, double fromMin, double fromMax,
                                     double toMin, double toMax) {
        if (value <= fromMin) {
            return toMin;
        }
        if (value >= fromMax) {
            return toMax;
        }
        return toMin + (value - fromMin) / (fromMax - fromMin) * (toMax - toMin);
    }

    public final class Sampler {
        private static final int WIDTH = FFDModernWorldgenData.CELL_WIDTH;
        private static final int HEIGHT = FFDModernWorldgenData.CELL_HEIGHT;
        private static final int GRID_X = 16 / WIDTH + 1;
        private static final int GRID_Y = (MAX_VEIN_Y - FFDModernWorldgenData.MIN_Y) / HEIGHT + 2;
        private static final int GRID_Z = GRID_X;

        private final int startX;
        private final int startZ;
        private final Grid toggle;
        private final Grid ridgeA;
        private final Grid ridgeB;
        private int columnX;
        private int columnZ;
        private int cellX;
        private int cellZ;
        private double fractionX;
        private double fractionZ;

        private Sampler(int startX, int startZ) {
            this.startX = startX;
            this.startZ = startZ;
            toggle = new Grid(density.toggle());
            ridgeA = new Grid(density.ridgeA());
            ridgeB = new Grid(density.ridgeB());
            moveTo(startX, startZ);
        }

        @Nullable
        public IBlockState stateAt(int x, int y, int z) {
            if (!inVeinRange(y)) return null;
            if (x != columnX || z != columnZ) moveTo(x, z);
            int height = y - FFDModernWorldgenData.MIN_Y;
            int cellY = height / HEIGHT;
            double fractionY = (height - cellY * HEIGHT) / (double) HEIGHT;
            double toggleValue = toggle.interpolate(cellY, fractionY);
            VeinType type = candidate(y, toggleValue);
            if (type == null) return null;
            double ridgedValue = density.combineRidged(ridgeA.interpolate(cellY, fractionY),
                ridgeB.interpolate(cellY, fractionY));
            if (ridgedValue >= 0.0D) return null;
            return material(x, y, z, toggleValue, type);
        }

        private void moveTo(int x, int z) {
            columnX = x;
            columnZ = z;
            int localX = x - startX;
            int localZ = z - startZ;
            cellX = Math.min(localX / WIDTH, GRID_X - 2);
            cellZ = Math.min(localZ / WIDTH, GRID_Z - 2);
            fractionX = (localX - cellX * WIDTH) / (double) WIDTH;
            fractionZ = (localZ - cellZ * WIDTH) / (double) WIDTH;
            toggle.edgeCellY = Integer.MIN_VALUE;
            ridgeA.edgeCellY = Integer.MIN_VALUE;
            ridgeB.edgeCellY = Integer.MIN_VALUE;
        }

        public double lerp(double amount, double first, double second) {
            return first + amount * (second - first);
        }

        private final class Grid {
            private final double[] values = new double[GRID_X * GRID_Y * GRID_Z];
            private final boolean[] sampled = new boolean[values.length];
            private final FFDDensityFunction function;
            private int edgeCellY = Integer.MIN_VALUE;
            private double northLow;
            private double northHigh;
            private double southLow;
            private double southHigh;
            private double northDelta;
            private double southDelta;

            private Grid(FFDDensityFunction function) {
                this.function = function;
            }

            private double interpolate(int cellY, double fractionY) {
                if (cellY != edgeCellY) {
                    // Adjacent cells in this column share two X-interpolated edges.
                    if (cellY == edgeCellY + 1) {
                        northLow = northHigh;
                        southLow = southHigh;
                    } else {
                        if (cellY == edgeCellY - 1) {
                            northHigh = northLow;
                            southHigh = southLow;
                        }
                        northLow = horizontal(cellY, cellZ);
                        southLow = horizontal(cellY, cellZ + 1);
                    }
                    if (cellY != edgeCellY - 1) {
                        northHigh = horizontal(cellY + 1, cellZ);
                        southHigh = horizontal(cellY + 1, cellZ + 1);
                    }
                    northDelta = northHigh - northLow;
                    southDelta = southHigh - southLow;
                    edgeCellY = cellY;
                }
                return lerp(fractionZ, northLow + fractionY * northDelta,
                    southLow + fractionY * southDelta);
            }

            private double horizontal(int y, int z) {
                return lerp(fractionX, value(cellX, y, z), value(cellX + 1, y, z));
            }

            private double value(int cellX, int cellY, int cellZ) {
                int index = (cellY * GRID_Z + cellZ) * GRID_X + cellX;
                if (!sampled[index]) {
                    sampled[index] = true;
                    values[index] = function.sample(
                        startX + cellX * WIDTH,
                        FFDModernWorldgenData.MIN_Y + cellY * HEIGHT,
                        startZ + cellZ * WIDTH);
                }
                return values[index];
            }

        }
    }

    private static final class VeinType {
        @Nullable
        private final IBlockState ore;
        @Nullable
        private final IBlockState rawOreBlock;
        @Nullable
        private final IBlockState filler;
        private final int minY;
        private final int maxY;

        private VeinType(@Nullable IBlockState ore, @Nullable IBlockState rawOreBlock,
                         @Nullable IBlockState filler, int minY, int maxY) {
            this.ore = ore;
            this.rawOreBlock = rawOreBlock;
            this.filler = filler;
            this.minY = minY;
            this.maxY = maxY;
        }
    }
}
