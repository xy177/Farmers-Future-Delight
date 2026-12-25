package xy177.farmersfuturedelight.common.world;

import net.minecraft.block.BlockVine;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.common.world.modern.ModernSectionContents;
import xy177.farmersfuturedelight.common.world.modern.ModernSectionContents.Layers;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.worldgen.MapGenLushCaves;
import xy177.farmersfuturedelight.core.FFDHeightHooks;
import xy177.farmersfuturedelight.core.FFDSectionChanges;

final class GeneratedVineSupport {
    private static final int MIN_Y = FFDModernWorldgenData.MIN_Y;
    private static final int SECTION_COUNT = FFDModernWorldgenData.HEIGHT >> 4;
    private static final EnumFacing[] HORIZONTAL = EnumFacing.Plane.HORIZONTAL.facings();

    private GeneratedVineSupport() {
    }

    static void validate(World world, int chunkX, int chunkZ, StateReader reader) {
        int startX = (chunkX << 4) + 8;
        int startZ = (chunkZ << 4) + 8;
        if (!world.isAreaLoaded(new BlockPos(startX - 1, MIN_Y, startZ - 1),
            new BlockPos(startX + 16, MIN_Y, startZ + 16))) return;

        Chunk[] checked = new Chunk[4];
        int[] sections = new int[4];
        Layers[] layers = new Layers[4 * SECTION_COUNT];
        FFDSectionChanges[] changes = new FFDSectionChanges[4];
        try {
            for (int x = startX; x < startX + 16; x++) {
                for (int z = startZ; z < startZ + 16; z++) {
                    int slot = ((x - startX) >> 3) * 2 + ((z - startZ) >> 3);
                    int offset = slot * SECTION_COUNT;
                    int below = -1;
                    while (below != 0) {
                        Chunk chunk = checked[slot];
                        if (chunk == null) {
                            chunk = world.getChunkFromChunkCoords(x >> 4, z >> 4);
                            sections[slot] = candidateSections(chunk, layers, offset);
                            checked[slot] = chunk;
                        }
                        int candidates = sections[slot] & below;
                        if (candidates == 0) break;
                        int logical = 31 - Integer.numberOfLeadingZeros(candidates);
                        below = (1 << logical) - 1;
                        int baseY = MIN_Y + (logical << 4);
                        int remaining = layers[offset + logical].mask(x & 15, z & 15);
                        while (remaining != 0) {
                            int layer = 31 - Integer.numberOfLeadingZeros(remaining);
                            int y = baseY + layer;
                            remaining ^= 1 << layer;
                            IBlockState state = reader.get(chunk, x & 15, y, z & 15);
                            if (state.getBlock() != Blocks.VINE) continue;
                            BlockPos pos = new BlockPos(x, y, z);
                            if (!FFDVerticalBiomeManager.isBiome(world, pos, FFDVerticalBiome.LUSH_CAVES)) continue;
                            if (changes[slot] == null) changes[slot] = new FFDSectionChanges(chunk);
                            IBlockState valid = supportedState(world, pos, state);
                            if (valid != state) world.setBlockState(pos, valid, 2);
                            for (int i = 0; i < checked.length; i++) {
                                if (changes[i] != null && changes[i].unchanged()) continue;
                                if (changes[i] != null) changes[i].close();
                                checked[i] = null;
                                changes[i] = null;
                            }
                            if (checked[slot] == null) remaining = (1 << layer) - 1;
                        }
                    }
                }
            }
        } finally {
            for (FFDSectionChanges watch : changes) if (watch != null) watch.close();
        }
    }

    static int candidateSections(Chunk chunk, Layers[] layers, int offset) {
        int mask = 0;
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        for (int logical = 0; logical < SECTION_COUNT; logical++) {
            int index = FFDHeightHooks.storageIndex(MIN_Y + (logical << 4), chunk.getWorld());
            if (index < 0 || index >= storage.length) continue;
            Layers section = ModernSectionContents.layers(storage[index], Blocks.VINE);
            if (section == Layers.NONE) continue;
            layers[offset + logical] = section;
            mask |= 1 << logical;
        }
        return mask;
    }

    static IBlockState supportedState(World world, BlockPos pos, IBlockState state) {
        IBlockState valid = state;
        IBlockState above = world.getBlockState(pos.up());
        for (EnumFacing face : HORIZONTAL) {
            if (state.getValue(BlockVine.getPropertyFor(face))
                && !MapGenLushCaves.isClassicVineSupport(world, pos.offset(face), face.getOpposite())
                && !(above.getBlock() == Blocks.VINE && above.getValue(BlockVine.getPropertyFor(face)))) {
                valid = valid.withProperty(BlockVine.getPropertyFor(face), false);
            }
        }
        return BlockVine.getNumGrownFaces(valid) == 0 ? Blocks.AIR.getDefaultState() : valid;
    }

    interface StateReader {
        IBlockState get(Chunk chunk, int localX, int y, int localZ);
    }
}
