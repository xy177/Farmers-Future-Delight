package xy177.farmersfuturedelight.common.world.modern;

import it.unimi.dsi.fastutil.objects.Reference2ByteOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAir;
import net.minecraft.block.BlockDynamicLiquid;
import net.minecraft.block.BlockStaticLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import xy177.farmersfuturedelight.api.IWaterloggableBlock;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid;
import xy177.farmersfuturedelight.common.fluid.FFDStoredFluidStates;
import xy177.farmersfuturedelight.core.FFDChunkLightingAccess;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class ModernChunkLighting {
    private static final ThreadLocal<Reference2ByteOpenHashMap<IBlockState>> WATERLOGGED_STATES =
        ThreadLocal.withInitial(Reference2ByteOpenHashMap::new);
    private ModernChunkLighting() {
    }

    public static void checkInitial(Chunk chunk) {
        try (ModernLightAccess access = ModernLightAccess.open(chunk)) {
            ((FFDChunkLightingAccess) chunk).ffd$checkLight();
        }
    }

    public static boolean checkColumn(Chunk chunk, int x, int z) {
        if (ModernLightAccess.isOpenFor(chunk.getWorld())) return checkColumnLight(chunk, x, z);
        try (ModernLightAccess access = ModernLightAccess.open(chunk)) {
            return checkColumnLight(chunk, x, z);
        }
    }

    public static boolean checkColumnLight(Chunk chunk, int x, int z) {
        World world = chunk.getWorld();
        ModernLightAccess access = ModernLightAccess.currentFor(world);
        int minimumY = FFDHeightHooks.minY(world);
        int seaLevel = world.getSeaLevel();
        int topY = FFDHeightHooks.getTopFilledSegment(chunk) + 15;
        int localX = x & 15;
        int localZ = z & 15;
        boolean hasSkyLight = world.provider.hasSkyLight();
        boolean simpleLightFastPath = access != null && access.canCheckColumnLight(chunk);
        IBlockState air = Blocks.AIR.getDefaultState();
        IBlockState standardAir = air.getBlock().getClass() == BlockAir.class
                && air.getClass() == BlockStateContainer.StateImplementation.class
                && air.getLightOpacity() == 0 && air.getLightValue() == 0 ? air : null;
        ColumnLightClassifier classifier = simpleLightFastPath ? new ColumnLightClassifier(standardAir) : null;
        boolean waterloggingEnabled = FFDConfig.isWaterloggingEnabled();
        boolean foundOpaque = false;
        boolean foundFullOpaqueBelowSea = false;
        int sectionY = Integer.MIN_VALUE;
        int sectionIndex = -1;
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(
                (chunk.x << 4) + x, minimumY, (chunk.z << 4) + z);
        for (int y = topY; y > seaLevel || y > minimumY && !foundFullOpaqueBelowSea; y--) {
            cursor.setY(y);
            if (sectionY != y >> 4) {
                sectionY = y >> 4;
                sectionIndex = access == null ? FFDHeightHooks.storageIndex(y, world) : access.columnSectionIndex(y);
            }
            ExtendedBlockStorage section = sectionIndex < 0 || sectionIndex >= storage.length
                    ? Chunk.NULL_BLOCK_STORAGE : storage[sectionIndex];
            IBlockState state = section == Chunk.NULL_BLOCK_STORAGE
                    ? air : section.get(localX, y & 15, localZ);
            boolean standard = classifier != null && classifier.isStandard(state, world, cursor);
            int opacity = standard ? state == air ? 0 : state.getLightOpacity() : state.getLightOpacity(world, cursor);
            if (opacity == 255 && y < seaLevel) {
                foundFullOpaqueBelowSea = true;
            }
            if (!foundOpaque && opacity > 0) {
                foundOpaque = true;
            } else if (foundOpaque && (opacity == 0 || (standard ? state != air : state.getMaterial() == Material.WATER)
                    || hasStoredLight(chunk, section, cursor, localX, y & 15, localZ, hasSkyLight)
                    || isWaterlogged(state, waterloggingEnabled))
                    && !(standard && (state == air || y < seaLevel)
                        && access.nonEmittingLightMatches(chunk, section, cursor, opacity, hasSkyLight))
                    && !world.checkLight(cursor)) {
                return false;
            }
        }
        for (int y = cursor.getY(); y > minimumY; y--) {
            cursor.setY(y);
            if (sectionY != y >> 4) {
                sectionY = y >> 4;
                sectionIndex = access == null ? FFDHeightHooks.storageIndex(y, world) : access.columnSectionIndex(y);
            }
            ExtendedBlockStorage section = sectionIndex < 0 || sectionIndex >= storage.length
                    ? Chunk.NULL_BLOCK_STORAGE : storage[sectionIndex];
            IBlockState state = section == Chunk.NULL_BLOCK_STORAGE
                    ? air : section.get(localX, y & 15, localZ);
            boolean standard = classifier != null && classifier.isStandard(state, world, cursor);
            int emission = standard ? 0 : state.getLightValue(world, cursor);
            if ((emission > 0 || (standard ? state != air : state.getMaterial() == Material.WATER)
                    || hasStoredLight(chunk, section, cursor, localX, y & 15, localZ, hasSkyLight)
                    || isWaterlogged(state, waterloggingEnabled))
                    && !(standard && (state == air || y < seaLevel)
                        && access.nonEmittingLightMatches(chunk, section, cursor,
                                state == air ? 0 : state.getLightOpacity(), hasSkyLight))
                    && !world.checkLight(cursor)) {
                return false;
            }
        }
        return true;
    }

    private static final class ColumnLightClassifier {
        private final IBlockState standardAir;
        private IBlockState previousState;
        private boolean previousStandard;

        private ColumnLightClassifier(IBlockState standardAir) {
            this.standardAir = standardAir;
        }

        private boolean isStandard(IBlockState state, World world, BlockPos pos) {
            if (state != previousState) {
                previousStandard = state == standardAir || isStandardWater(state);
                previousState = state;
            }
            return previousStandard && !FFDStoredFluidStates.has(world, pos);
        }
    }

    private static boolean isStandardWater(IBlockState state) {
        Block block = state.getBlock();
        return (block == Blocks.WATER && block.getClass() == BlockStaticLiquid.class
                || block == Blocks.FLOWING_WATER && block.getClass() == BlockDynamicLiquid.class)
                && state.getClass() == BlockStateContainer.StateImplementation.class
                && state.getProperties().size() == 1 && state.getLightValue() == 0;
    }

    public static void clearCache() {
        WATERLOGGED_STATES.remove();
    }

    static boolean isWaterlogged(IBlockState state, boolean enabled) {
        if (!enabled) return false;
        if (state.getClass() != BlockStateContainer.StateImplementation.class
                || state.getBlock() instanceof IWaterloggableBlock
                || WaterloggedPlantFluid.hasRegisteredAdapters()) return WaterloggedBlockApi.isWaterlogged(state);
        Reference2ByteOpenHashMap<IBlockState> cache = WATERLOGGED_STATES.get();
        byte cached = cache.getByte(state);
        if (cached != 0) return cached > 0;
        boolean result = WaterloggedBlockApi.isWaterlogged(state);
        if (cache.size() >= 4096) cache.clear();
        cache.put(state, (byte) (result ? 1 : -1));
        return result;
    }

    public static boolean hasStoredLight(Chunk chunk, ExtendedBlockStorage section,
            BlockPos cursor, int x, int y, int z, boolean hasSkyLight) {
        if (section == Chunk.NULL_BLOCK_STORAGE) {
            return hasSkyLight && chunk.canSeeSky(cursor);
        }
        return section.getBlockLight(x, y, z) > 0
                || hasSkyLight && section.getSkyLight() != null && section.getSkyLight(x, y, z) > 0;
    }
}
