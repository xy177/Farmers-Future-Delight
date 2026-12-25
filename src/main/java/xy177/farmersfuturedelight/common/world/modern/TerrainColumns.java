package xy177.farmersfuturedelight.common.world.modern;

import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import xy177.farmersfuturedelight.api.IWaterloggableBlock;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge.Height;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge.Terrain;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.BitSet;

final class TerrainColumns {
    private static final short NO_WATER = Short.MIN_VALUE;
    private final Terrain terrain;
    private final short[] values = new short[8 * 256];
    private final BitSet invalid = new BitSet(256);
    final BitSet dirty = new BitSet(256);
    int faces;

    TerrainColumns(Terrain terrain) {
        this.terrain = terrain;
        for (int column = 0; column < 256; column++) {
            scan(column);
            values[column] = values[512 + column];
            values[256 + column] = values[768 + column];
        }
    }

    TerrainColumns(Terrain terrain, DataInput in, boolean legacy, boolean legacyMasks) throws IOException {
        this.terrain = terrain;
        int min = terrain.minY(), max = terrain.maxYExclusive();
        int absent = max - min + 1;
        int width = 32 - Integer.numberOfLeadingZeros(absent), mask = (1 << width) - 1;
        int bits = 0, value = 0;
        for (int i = 0; i < values.length; i++) {
            int height;
            if (legacy) height = in.readShort();
            else {
                while (bits < width) {
                    value |= in.readUnsignedByte() << bits;
                    bits += 8;
                }
                int cell = value & mask;
                value >>>= width;
                bits -= width;
                height = cell == absent ? NO_WATER : min + cell;
            }
            if (i < 1536 || height != NO_WATER) {
                if (height < min || height > max || i >= 1536 && height == max) {
                    throw new IOException("Invalid terrain column height");
                }
            }
            values[i] = (short) height;
        }
        for (int i = 0; i < 256; i++) {
            int base = values[1536 + i], top = values[1792 + i];
            if (base > top || base == NO_WATER && top != NO_WATER) {
                throw new IOException("Invalid water column");
            }
        }
        invalid.or(ModernTerrainCheckpoint.readBits(in, 256, legacyMasks));
        dirty.or(ModernTerrainCheckpoint.readBits(in, 256, legacyMasks));
        faces = in.readUnsignedByte();
        if (faces >= 64) throw new IOException("Invalid terrain face mask");
        for (int i = invalid.nextSetBit(0); i >= 0; i = invalid.nextSetBit(i + 1)) {
            if (!dirty.get(i)) throw new IOException("Untracked terrain column");
        }
    }

    void writeFrozen(DataOutput out) throws IOException {
        int min = terrain.minY(), absent = terrain.maxYExclusive() - min + 1;
        int width = 32 - Integer.numberOfLeadingZeros(absent);
        int bits = 0, packed = 0;
        for (short height : values) {
            int cell = height == NO_WATER ? absent : height - min;
            packed |= cell << bits;
            bits += width;
            while (bits >= 8) {
                out.writeByte(packed);
                packed >>>= 8;
                bits -= 8;
            }
        }
        ModernTerrainCheckpoint.writeBits(out, invalid);
        ModernTerrainCheckpoint.writeBits(out, dirty);
        out.writeByte(faces);
    }

    void changed(int x, int y, int z) {
        int column = z << 4 | x;
        dirty.set(column);
        invalid.set(column);
        updateHeights(x, y, z, column);
        if (x == 0) faces |= 1 << EnumFacing.WEST.getIndex();
        if (x == 15) faces |= 1 << EnumFacing.EAST.getIndex();
        if (z == 0) faces |= 1 << EnumFacing.NORTH.getIndex();
        if (z == 15) faces |= 1 << EnumFacing.SOUTH.getIndex();
        if (y == terrain.minY()) faces |= 1 << EnumFacing.DOWN.getIndex();
        if (y == terrain.maxYExclusive() - 1) faces |= 1 << EnumFacing.UP.getIndex();
    }

    private int index(int x, int z, int kind) {
        if ((x | z) >>> 4 != 0) throw new IndexOutOfBoundsException("Column " + x + "," + z);
        int column = z << 4 | x;
        if (kind >= 6 && invalid.get(column)) scanWater(column);
        return (kind << 8) + column;
    }

    int height(Height kind, int x, int z) { return values[index(x, z, kind.ordinal())]; }

    int waterBaseY(int x, int z) {
        short value = values[index(x, z, 6)];
        return value == NO_WATER ? Integer.MIN_VALUE : value;
    }

    int waterTopY(int x, int z) {
        short value = values[index(x, z, 7)];
        return value == NO_WATER ? Integer.MIN_VALUE : value;
    }

    void finish() {
        for (int i = invalid.nextSetBit(0); i >= 0; i = invalid.nextSetBit(i + 1)) scanWater(i);
    }

    private int matches(IBlockState state, int x, int y, int z) {
        Material material = state.getMaterial();
        if (material == Material.AIR) return 0;
        boolean solid = material.blocksMovement();
        boolean motion = solid || material.isLiquid() || state.getBlock() instanceof IWaterloggableBlock
            && ((IWaterloggableBlock) state.getBlock()).isWaterloggedState(state)
            || terrain.storedFluid(x, y, z) != null;
        return 1 | (solid ? 2 : 0) | (motion ? 4 | (material != Material.LEAVES ? 8 : 0) : 0);
    }

    private void updateHeights(int x, int y, int z, int column) {
        int top = y + 1;
        if (top < Math.min(values[768 + column], values[1280 + column])) return;
        int matches = matches(terrain.stateAt(x, y, z), x, y, z);
        int missing = 0;
        for (int kind = 0; kind < 4; kind++) {
            int at = (kind + 2) * 256 + column;
            if (top < values[at]) continue;
            if ((matches & 1 << kind) != 0) values[at] = (short) top;
            else if (top == values[at]) {
                values[at] = (short) terrain.minY();
                missing |= 1 << kind;
            }
        }
        if (missing == 0) return;
        ExtendedBlockStorage[] sections = terrain.sections();
        int min = terrain.minY();
        for (int scanY = y - 1; scanY >= min && missing != 0; ) {
            int slot = (scanY - min) >> 4;
            int base = min + (slot << 4);
            ExtendedBlockStorage section = sections[slot];
            if (section == null || section.isEmpty()) {
                scanY = base - 1;
                continue;
            }
            int found = matches(section.get(x, scanY & 15, z), x, scanY, z) & missing;
            for (int bits = found; bits != 0; bits &= bits - 1) {
                int kind = Integer.numberOfTrailingZeros(bits);
                values[(kind + 2) * 256 + column] = (short) (scanY + 1);
            }
            missing &= ~found;
            scanY--;
        }
    }

    private void scanWater(int column) {
        int x = column & 15, z = column >>> 4;
        int min = terrain.minY(), base = NO_WATER, top = NO_WATER;
        ExtendedBlockStorage[] sections = terrain.sections();
        for (int y = values[512 + column] - 1; y >= min; ) {
            int slot = (y - min) >> 4;
            ExtendedBlockStorage section = sections[slot];
            if (section == null || section.isEmpty()) {
                base = top = NO_WATER;
                y = min + (slot << 4) - 1;
                continue;
            }
            IBlockState state = section.get(x, y & 15, z);
            Material material = state.getMaterial();
            if (material.blocksMovement() && material != Material.LEAVES) break;
            if ((state.getBlock() == Blocks.WATER || state.getBlock() == Blocks.FLOWING_WATER)
                && state.getValue(BlockLiquid.LEVEL) == 0) {
                if (base == NO_WATER) top = y;
                base = y;
            } else base = top = NO_WATER;
            y--;
        }
        values[1536 + column] = (short) base;
        values[1792 + column] = (short) top;
        invalid.clear(column);
    }

    private void scan(int column) {
        int x = column & 15, z = column >>> 4;
        int min = terrain.minY();
        int surface = min, floor = min, motion = min, noLeaves = min;
        int waterBase = NO_WATER, waterTop = NO_WATER;
        ExtendedBlockStorage[] sections = terrain.sections();
        outer:
        for (int i = sections.length - 1; i >= 0; i--) {
            ExtendedBlockStorage section = sections[i];
            if (section == null || section.isEmpty()) {
                waterBase = waterTop = NO_WATER;
                continue;
            }
            int low = min + (i << 4);
            for (int y = Math.min(low + 15, terrain.maxYExclusive() - 1); y >= low; y--) {
                IBlockState state = section.get(x, y & 15, z);
                Material material = state.getMaterial();
                if (material == Material.AIR) {
                    waterBase = waterTop = NO_WATER;
                    continue;
                }
                if (surface == min) surface = y + 1;
                boolean solid = material.blocksMovement();
                boolean fluid = !solid && (material.isLiquid() || state.getBlock() instanceof IWaterloggableBlock
                        && ((IWaterloggableBlock) state.getBlock()).isWaterloggedState(state)
                        || terrain.storedFluid(x, y, z) != null);
                if (solid && floor == min) floor = y + 1;
                if (solid || fluid) {
                    if (motion == min) motion = y + 1;
                    if (noLeaves == min && material != Material.LEAVES) noLeaves = y + 1;
                }
                if (solid && material != Material.LEAVES) break outer;
                if ((state.getBlock() == Blocks.WATER || state.getBlock() == Blocks.FLOWING_WATER)
                        && state.getValue(BlockLiquid.LEVEL) == 0) {
                    if (waterBase == NO_WATER) waterTop = y;
                    waterBase = y;
                } else {
                    waterBase = waterTop = NO_WATER;
                }
            }
        }
        values[512 + column] = (short) surface;
        values[768 + column] = (short) floor;
        values[1024 + column] = (short) motion;
        values[1280 + column] = (short) noLeaves;
        values[1536 + column] = (short) waterBase;
        values[1792 + column] = (short) waterTop;
        invalid.clear(column);
    }
}
