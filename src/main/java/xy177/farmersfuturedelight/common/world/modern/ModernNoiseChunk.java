package xy177.farmersfuturedelight.common.world.modern;

import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.concurrent.CancellationException;

public final class ModernNoiseChunk {
    private static final int WIDTH = FFDModernWorldgenData.CELL_WIDTH;
    private static final int HEIGHT = FFDModernWorldgenData.CELL_HEIGHT;
    private static final int GRID_SIDE = 16 / WIDTH + 1;
    static final int GRID_HEIGHT = FFDModernWorldgenData.HEIGHT / HEIGHT + 1;
    static final int UNKNOWN = -1;
    static final int ROCK = 0;
    static final int AIR = 1;
    static final int WATER = 2;
    private final NodeSource neighborSource;
    private final double[][] neighborNodes;
    private final int[] neighborKeys;
    private static final int NEIGHBOR_SLOTS = 128;
    private int neighborCell = -1;
    static final int LAVA = 3;
    public final int chunkX;
    public final int chunkZ;

    ModernNoiseChunk(ModernNoiseContext context, int chunkX, int chunkZ) {
        this(context, chunkX, chunkZ, false);
    }
    private static final int FIELDS = 5;
    // Complete columns are immutable. A sparse neighbor uses four two-node columns
    // for the current cell with the same horizontal indices.
    private final double[][] columns;
    private final int stride;
    // A complete lattice is shared between workers. Publish its natural aquifer
    // decisions only after the whole unadapted column has finished.
    private volatile short[] naturalMaterials;

    private static void checkInterrupted() {
        if (Thread.currentThread().isInterrupted()) {
            throw new CancellationException("Modern noise sampling interrupted");
        }
    }
    private int neighborX, neighborZ;

    boolean isNeighbor() {
        return neighborSource != null;
    }

    ModernNoiseChunk(int chunkX, int chunkZ, DataInput in) throws IOException {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        neighborSource = null;
        neighborNodes = null;
        neighborKeys = null;
        stride = GRID_HEIGHT;
        columns = new double[GRID_SIDE * GRID_SIDE][FIELDS * GRID_HEIGHT];
        for (int i = 0; i < FIELDS * GRID_HEIGHT; ++i) {
            for (double[] column : columns) {
                double value = in.readDouble();
                if (!Double.isFinite(value)) throw new IOException("Non-finite density node");
                column[i] = value;
            }
        }
    }
    ModernNoiseChunk(NodeSource context, int chunkX, int chunkZ, boolean neighbor) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        neighborSource = neighbor ? context : null;
        neighborNodes = neighbor ? new double[NEIGHBOR_SLOTS][] : null;
        neighborKeys = neighbor ? new int[NEIGHBOR_SLOTS] : null;
        stride = neighbor ? 2 : GRID_HEIGHT;
        if (neighbor) {
            checkInterrupted();
            columns = new double[GRID_SIDE + 2][];
            for (int z = 0; z < 2; z++) {
                for (int x = 0; x < 2; x++) columns[z * GRID_SIDE + x] = new double[FIELDS * 2];
            }
            return;
        }
        columns = new double[GRID_SIDE * GRID_SIDE][];
        for (int gridX = 0; gridX < GRID_SIDE; gridX++) {
            checkInterrupted();
            for (int gridZ = 0; gridZ < GRID_SIDE; gridZ++) {
                columns[gridZ * GRID_SIDE + gridX] = context.column((chunkX << 4) + gridX * WIDTH,
                    (chunkZ << 4) + gridZ * WIDTH);
            }
        }
    }

    void writeFrozen(DataOutput out) throws IOException {
        if (isNeighbor()) throw new IllegalStateException("Cannot checkpoint a neighbor sampler");
        // Checkpoints are field-major, then Y, Z, X.
        for (int i = 0; i < FIELDS * GRID_HEIGHT; ++i) {
            for (double[] column : columns) out.writeDouble(column[i]);
        }
    }

    private void sampleNeighbor(int gridX, int gridY, int gridZ, double[] column, int y) {
        int key = index(gridX, gridY, gridZ);
        int slot = key & (NEIGHBOR_SLOTS - 1);
        double[] node = neighborNodes[slot];
        if (node == null || neighborKeys[slot] != key) {
            int x = (chunkX << 4) + gridX * WIDTH;
            int z = (chunkZ << 4) + gridZ * WIDTH;
            node = neighborSource.nodeOrColumn(x, FFDModernWorldgenData.MIN_Y + gridY * HEIGHT, z);
            if (node.length == FIELDS * GRID_HEIGHT) {
                for (int field = 0; field < FIELDS; field++) column[field * 2 + y] = node[field * GRID_HEIGHT + gridY];
                return;
            }
            neighborNodes[slot] = node;
            neighborKeys[slot] = key;
        }
        for (int field = 0; field < FIELDS; field++) column[field * 2 + y] = node[field];
    }

    short[] beginMaterials(int endY) {
        // terrainEndY is on an eight-block density cell boundary. One short
        // holds all eight two-bit decisions for that vertical cell.
        return naturalMaterials == null ? new short[((endY - FFDModernWorldgenData.MIN_Y) / HEIGHT) * 256] : null;
    }

    void publishMaterials(short[] completed) {
        naturalMaterials = completed;
    }

    int naturalMaterial(int localX, int blockY, int localZ) {
        short[] materials = naturalMaterials;
        if (materials == null) return UNKNOWN;
        int y = blockY - FFDModernWorldgenData.MIN_Y;
        int index = ((y >> 3) << 8) | ((localZ & 15) << 4) | (localX & 15);
        if (index >= materials.length) return AIR;
        return (materials[index] >>> ((y & 7) << 1)) & 3;
    }

    int terrainEndY(int dryAirFromY) {
        if (isNeighbor()) throw new IllegalStateException("No complete density lattice");
        int top = FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT;
        // Interpolation of nonpositive main nodes is nonpositive. Both squeeze and
        // the noodle minimum preserve that bound. A positive node affects both cells.
        int gridY = GRID_HEIGHT - 1;
        for (int y = top; y >= dryAirFromY; y -= HEIGHT, --gridY) {
            for (double[] column : columns) {
                if (!(column[gridY] <= 0.0D)) return Math.min(top, y + HEIGHT);
            }
            if (y < dryAirFromY + HEIGHT || gridY == 0) return y;
        }
        return top;
    }

    private int prepareCell(int cellX, int cellY, int cellZ) {
        if (neighborSource == null) return cellZ * GRID_SIDE + cellX;
        int key = index(cellX, cellY, cellZ);
        if (key != neighborCell) fillNeighborCell(cellX, cellY, cellZ, key);
        return 0;
    }

    private void fillNeighborCell(int cellX, int cellY, int cellZ, int first) {
        checkInterrupted();
        int direction = 0;
        if (neighborCell != -1 && cellX == neighborX && cellZ == neighborZ) {
            if (first == neighborCell + GRID_SIDE * GRID_SIDE) direction = 1;
            else if (first == neighborCell - GRID_SIDE * GRID_SIDE) direction = -1;
        }
        neighborCell = -1;
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                double[] column = columns[dz * GRID_SIDE + dx];
                if (direction == 0) {
                    sampleNeighbor(cellX + dx, cellY, cellZ + dz, column, 0);
                    sampleNeighbor(cellX + dx, cellY + 1, cellZ + dz, column, 1);
                } else {
                    // Neighbor cells contain the same immutable nodes on their common face.
                    int shared = direction > 0 ? 0 : 1;
                    int fresh = 1 - shared;
                    for (int field = 0; field < FIELDS; field++) {
                        column[field * 2 + shared] = column[field * 2 + fresh];
                    }
                    sampleNeighbor(cellX + dx, cellY + fresh, cellZ + dz, column, fresh);
                }
            }
        }
        neighborX = cellX;
        neighborZ = cellZ;
        neighborCell = first;
    }

    public double interpolate(int field, int cellX, int cellY, int cellZ,
                               double fractionX, double fractionY, double fractionZ) {
        int first = prepareCell(cellX, cellY, cellZ);
        return interpolateCell(first, field * stride + (neighborSource == null ? cellY : 0),
            fractionX, fractionY, fractionZ);
    }

    private double interpolateCell(int first, int low, double fractionX, double fractionY, double fractionZ) {
        double northLow = horizontal(first, low, fractionX);
        double northHigh = horizontal(first, low + 1, fractionX);
        double southLow = horizontal(first + GRID_SIDE, low, fractionX);
        double southHigh = horizontal(first + GRID_SIDE, low + 1, fractionX);
        return lerp(fractionZ, lerp(fractionY, northLow, northHigh), lerp(fractionY, southLow, southHigh));
    }

    public double sample(int localX, int blockY, int localZ) {
        int cellX = Math.min(localX / WIDTH, GRID_SIDE - 2);
        int cellZ = Math.min(localZ / WIDTH, GRID_SIDE - 2);
        int cellY = Math.min(Math.max(Math.floorDiv(blockY - FFDModernWorldgenData.MIN_Y, HEIGHT), 0), GRID_HEIGHT - 2);
        double fractionX = (localX - cellX * WIDTH) / (double) WIDTH;
        double fractionY = (blockY - FFDModernWorldgenData.MIN_Y - cellY * HEIGHT) / (double) HEIGHT;
        double fractionZ = (localZ - cellZ * WIDTH) / (double) WIDTH;
        int first = prepareCell(cellX, cellY, cellZ);
        int low = neighborSource == null ? cellY : 0;
        double main = interpolateCell(first, low, fractionX, fractionY, fractionZ);
        double toggle = interpolateCell(first, stride + low, fractionX, fractionY, fractionZ);
        if (toggle >= -1000000.0D && toggle < 0.0D) {
            return FFDModernWorldgenData.FinalDensityComponents.combine(main, toggle, 0.0D, 0.0D, 0.0D);
        }
        return FFDModernWorldgenData.FinalDensityComponents.combine(main, toggle,
                interpolateCell(first, 2 * stride + low, fractionX, fractionY, fractionZ),
                interpolateCell(first, 3 * stride + low, fractionX, fractionY, fractionZ),
                interpolateCell(first, 4 * stride + low, fractionX, fractionY, fractionZ));
    }

    public Column column(int localX, int localZ) {
        return new Column(localX, localZ);
    }

    private double horizontal(int xz, int node, double fraction) {
        return lerp(fraction, columns[xz][node], columns[xz + 1][node]);
    }

    @FunctionalInterface
    interface NodeSource {
        double[] node(int blockX, int blockY, int blockZ);

        default double[] cachedColumn(int blockX, int blockZ) {
            return null;
        }

        /** Returns either the five-field point or the complete field-major column. */
        default double[] nodeOrColumn(int blockX, int blockY, int blockZ) {
            double[] column = cachedColumn(blockX, blockZ);
            return column != null ? column : node(blockX, blockY, blockZ);
        }

        default double[] column(int blockX, int blockZ) {
            double[] column = new double[FIELDS * GRID_HEIGHT];
            for (int y = 0; y < GRID_HEIGHT; ++y) {
                double[] point = node(blockX, FFDModernWorldgenData.MIN_Y + y * HEIGHT, blockZ);
                for (int field = 0; field < FIELDS; ++field) column[field * GRID_HEIGHT + y] = point[field];
            }
            return column;
        }
    }

    public static int index(int gridX, int gridY, int gridZ) {
        return (gridY * GRID_SIDE + gridZ) * GRID_SIDE + gridX;
    }

    public static double lerp(double amount, double first, double second) {
        return first + amount * (second - first);
    }

    /**
     * In a complete X/Z sweep the four Z columns of a cell share both X-then-Y
     * interpolated faces. The upper face becomes the next cell's lower face.
     * The generating context owns the scratch arrays, never the shared lattice.
     */
    static final class Sweep {
        private static final int SPAN = FFDModernWorldgenData.HEIGHT;
        // Interleaved fields let a block sample read both of its faces consecutively.
        private double[] low = new double[FIELDS * SPAN];
        private double[] high = new double[FIELDS * SPAN];
        private double fractionZ;

        private static void face(double[][] columns, double[] output, int x, int gridZ, int height) {
            final double fractionX = (x % WIDTH) / (double) WIDTH;
            final int column = gridZ * GRID_SIDE + x / WIDTH;
            double[] left = columns[column];
            double[] right = columns[column + 1];
            for (int field = 0; field < FIELDS; field++) {
                int base = field * GRID_HEIGHT;
                double bottom = lerp(fractionX, left[base], right[base]);
                for (int y = 0; y < height; y += HEIGHT) {
                    ++base;
                    double top = lerp(fractionX, left[base], right[base]);
                    int start = y * FIELDS + field;
                    for (int i = 0; i < HEIGHT; ++i) {
                        output[start + i * FIELDS] = lerp(i / (double) HEIGHT, bottom, top);
                    }
                    bottom = top;
                }
            }
        }

        void column(ModernNoiseChunk noise, int localX, int localZ, int height) {
            int inCell = localZ % WIDTH;
            fractionZ = inCell / (double) WIDTH;
            if (inCell != 0) return;
            if (localZ == 0) {
                if (noise.isNeighbor()) throw new IllegalArgumentException("Sweep requires a complete density grid");
                face(noise.columns, low, localX, 0, height);
            } else {
                double[] reuse = low;
                low = high;
                high = reuse;
            }
            face(noise.columns, high, localX, localZ / WIDTH + 1, height);
        }

        double sample(int y) {
            int i = (y - FFDModernWorldgenData.MIN_Y) * FIELDS;
            double main = lerp(fractionZ, low[i], high[i]);
            double toggle = lerp(fractionZ, low[i + 1], high[i + 1]);
            if (toggle >= -1000000.0D && toggle < 0.0D)
                return FFDModernWorldgenData.FinalDensityComponents.combine(main, toggle, 0.0D, 0.0D, 0.0D);
            return FFDModernWorldgenData.FinalDensityComponents.combine(main, toggle,
                lerp(fractionZ, low[i + 2], high[i + 2]),
                lerp(fractionZ, low[i + 3], high[i + 3]),
                lerp(fractionZ, low[i + 4], high[i + 4]));
        }
    }

    public final class Column {
        private static final int ALL_FIELDS = (1 << 5) - 1;
        private int cellX;
        private int cellZ;
        private double fractionX;
        private double fractionZ;
        private final double[] edges = new double[20];
        private int cellY = Integer.MIN_VALUE;
        private int first;
        private int readyFields;
        private int previousFields;
        private int sharedDirection;

        private Column(int localX, int localZ) {
            moveTo(localX, localZ);
        }

        /**
         * Repositions this exclusively owned column cursor.
         */
        public void moveTo(int localX, int localZ) {
            cellX = Math.min(localX / WIDTH, GRID_SIDE - 2);
            cellZ = Math.min(localZ / WIDTH, GRID_SIDE - 2);
            fractionX = (localX - cellX * WIDTH) / (double) WIDTH;
            fractionZ = (localZ - cellZ * WIDTH) / (double) WIDTH;
            cellY = Integer.MIN_VALUE;
            readyFields = 0;
        }

        public double sample(int blockY) {
            int next = Math.min(Math.max(Math.floorDiv(blockY - FFDModernWorldgenData.MIN_Y, HEIGHT), 0), GRID_HEIGHT - 2);
            if (next != cellY) {
                prepareEdges(next);
            }
            double fractionY = (blockY - FFDModernWorldgenData.MIN_Y - cellY * HEIGHT) / (double) HEIGHT;
            double main = interpolateReady(0, fractionY);
            double toggle = interpolateReady(1, fractionY);
            if (toggle >= -1000000.0D && toggle < 0.0D) {
                return FFDModernWorldgenData.FinalDensityComponents.combine(main, toggle, 0.0D, 0.0D, 0.0D);
            }
            if (readyFields != ALL_FIELDS) {
                for (int field = 2; field < FIELDS; field++) {
                    if ((readyFields & (1 << field)) == 0) prepareField(field);
                }
            }
            return FFDModernWorldgenData.FinalDensityComponents.combine(main, toggle,
                interpolateReady(2, fractionY), interpolateReady(3, fractionY), interpolateReady(4, fractionY));
        }

        private void prepareEdges(int next) {
            first = prepareCell(cellX, next, cellZ);
            previousFields = readyFields;
            sharedDirection = 0;
            if (next == cellY + 1) sharedDirection = 1;
            else if (next == cellY - 1) sharedDirection = -1;
            readyFields = 0;
            cellY = next;
            prepareField(0);
            prepareField(1);
            // Neighbor sampling reuses a scratch lattice. Capture every field before it
            // moves; immutable complete chunks can defer noodle edges until requested.
            if (neighborSource != null) {
                for (int field = 2; field < FIELDS; field++) prepareField(field);
            }
        }

        private void prepareField(int field) {
            int low = field * stride + (neighborSource == null ? cellY : 0);
            int offset = field * 4;
            int previousDirection = (previousFields & (1 << field)) == 0 ? 0 : sharedDirection;
            if (previousDirection == 1) {
                edges[offset] = edges[offset + 1];
                edges[offset + 2] = edges[offset + 3];
            } else {
                if (previousDirection == -1) {
                    edges[offset + 1] = edges[offset];
                    edges[offset + 3] = edges[offset + 2];
                }
                edges[offset] = horizontal(first, low, fractionX);
                edges[offset + 2] = horizontal(first + GRID_SIDE, low, fractionX);
            }
            if (previousDirection != -1) {
                edges[offset + 1] = horizontal(first, low + 1, fractionX);
                edges[offset + 3] = horizontal(first + GRID_SIDE, low + 1, fractionX);
            }
            readyFields |= 1 << field;
        }

        public double interpolateColumn(int field, double fractionY) {
            if (field < 0 || field >= FIELDS) throw new ArrayIndexOutOfBoundsException(field * 4);
            if (cellY == Integer.MIN_VALUE) {
                double edge = lerp(fractionY, 0.0D, 0.0D);
                return lerp(fractionZ, edge, edge);
            }
            if ((readyFields & (1 << field)) == 0) prepareField(field);
            return interpolateReady(field, fractionY);
        }

        private double interpolateReady(int field, double fractionY) {
            int offset = field * 4;
            return lerp(fractionZ, lerp(fractionY, edges[offset], edges[offset + 1]),
                    lerp(fractionY, edges[offset + 2], edges[offset + 3]));
        }
    }
}
