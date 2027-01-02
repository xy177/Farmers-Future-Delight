package xy177.farmersfuturedelight.common.world.modern;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.common.property.IExtendedBlockState;
import xy177.farmersfuturedelight.common.world.FFDGeneratedBlockEntities;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeResolver;
import xy177.farmersfuturedelight.common.world.terrain.FFDBiomeTerrainBridge;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernSurfaceRules;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.common.worldgen.WorldGenModernOres;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.function.Function;

public final class ModernTerrainBuffer implements IBlockAccess {
    private final ExtendedBlockStorage[] sections;
    private final ModernGenerationInput input;
    private final boolean skylight;
    private final Function<BlockPos, Biome> biomeReader;
    final FFDGeneratedBlockEntities.Pending blockEntities;
    ModernProtoChunk.StructureInputs structureInputs;
    private StateReader neighbors;
    private StateReader blockReader;
    private ModernGenerationBridge.Terrain tracking;

    void track(ModernGenerationBridge.Terrain terrain) {
        tracking = terrain;
    }

    @FunctionalInterface
    public interface StateReader {
        IBlockState get(int blockX, int blockY, int blockZ);
    }

    public ModernTerrainBuffer(ExtendedBlockStorage[] sections, ModernGenerationInput input, boolean skylight) {
        this(sections, input, skylight, new FFDGeneratedBlockEntities.Pending());
    }

    ModernTerrainBuffer(ExtendedBlockStorage[] sections, ModernGenerationInput input, boolean skylight,
                        FFDGeneratedBlockEntities.Pending blockEntities) {
        this.sections = sections;
        this.input = input;
        this.skylight = skylight;
        this.blockEntities = blockEntities;
        biomeReader = null;
    }

    public ModernTerrainBuffer(Function<BlockPos, Biome> biomeReader) {
        sections = new ExtendedBlockStorage[0];
        input = null;
        skylight = false;
        blockEntities = new FFDGeneratedBlockEntities.Pending();
        this.biomeReader = biomeReader;
    }

    public ExtendedBlockStorage[] getBlockStorageArray() {
        return sections;
    }

    public boolean hasSkylight() {
        return skylight;
    }

    boolean isMapFeaturesEnabled() {
        return input == null || input.mapFeaturesEnabled;
    }

    int seaLevel() { return input == null ? FFDModernWorldgenData.SEA_LEVEL : input.seaLevel; }

    @Nullable WorldGenModernOres.SurfacePlan surfaceOres() { return input == null ? null : input.surfaceOres; }

    @Nullable FFDModernSurfaceRules.SurfaceInput extendedSurface() { return input == null ? null : input.surface; }

    FFDModernBiomeResolver.Sample surfaceSample(FFDBiomeTerrainBridge bridge, int x, int z) {
        return input == null ? bridge.sample(x, z) : input.surfaceSample(bridge, x, z);
    }

    public void setNeighborReader(StateReader neighbors) {
        this.neighbors = neighbors;
    }

    public void setBlockReader(StateReader blockReader) {
        this.blockReader = blockReader;
    }

    boolean protectedAt(int localX, int blockY, int localZ) {
        return tracking != null && (blockY >= tracking.maxYExclusive() || blockY < tracking.minY()
                || tracking.protectedAt(localX, blockY, localZ));
    }

    // Exclusive terrain passes already read this voxel to decide its replacement.
    static void replaceKnown(ExtendedBlockStorage section, int x, int y, int z,
                             IBlockState before, IBlockState state) {
        if (state instanceof IExtendedBlockState) state = ((IExtendedBlockState) state).getClean();
        if (before == state) return;
        Block old = before.getBlock();
        Block next = state.getBlock();
        if (old != next) {
            if (old != Blocks.AIR) {
                section.blockRefCount--;
                if (old.getTickRandomly()) section.tickRefCount--;
            }
            if (next != Blocks.AIR) {
                section.blockRefCount++;
                if (next.getTickRandomly()) section.tickRefCount++;
            }
        }
        section.getData().set(x, y, z, state);
    }

    public void setState(int localX, int blockY, int localZ, IBlockState state) {
        replace(localX, blockY, localZ, null, state);
    }

    void replace(int localX, int blockY, int localZ, @Nullable IBlockState before, IBlockState state) {
        int logical = (blockY - FFDModernWorldgenData.MIN_Y) >> 4;
        if (logical < 0 || logical >= sections.length || protectedAt(localX, blockY, localZ)) return;
        replaceSection(logical, sections[logical], localX & 15, blockY, blockY & 15, localZ & 15, before, state);
    }

    @Nullable
    private ExtendedBlockStorage replaceSection(int logical, @Nullable ExtendedBlockStorage section,
                                                int localX, int blockY, int localY, int localZ,
                                                @Nullable IBlockState before, IBlockState state) {
        if (section == null) {
            if (state.getMaterial() == Material.AIR) return null;
            section = new ExtendedBlockStorage(blockY >> 4 << 4, skylight);
            sections[logical] = section;
        }
        if (tracking != null) {
            if (before == null) before = section.get(localX, localY, localZ);
            if (before == state) return section;
            replaceKnown(section, localX, localY, localZ, before, state);
            tracking.written(localX, blockY, localZ, before, state);
            return section;
        }
        if (input != null) {
            blockEntities.blockChanged((input.chunkX << 4) + localX, blockY,
                (input.chunkZ << 4) + localZ, state);
        }
        if (before == null) section.set(localX, localY, localZ, state);
        else replaceKnown(section, localX, localY, localZ, before, state);
        return section;
    }

    public IBlockState stateAt(int localX, int blockY, int localZ) {
        int logical = (blockY - FFDModernWorldgenData.MIN_Y) >> 4;
        ExtendedBlockStorage section = sectionAt(logical);
        return section == null ? Blocks.AIR.getDefaultState() : section.get(localX & 15, blockY & 15, localZ & 15);
    }

    @Nullable
    private ExtendedBlockStorage sectionAt(int logical) {
        return logical < 0 || logical >= sections.length ? null : sections[logical];
    }

    int highestNonEmptySection() {
        int index = Math.min(sections.length, FFDModernWorldgenData.HEIGHT >> 4) - 1;
        while (index >= 0) {
            ExtendedBlockStorage section = sections[index];
            if (section != null && !section.isEmpty()) break;
            --index;
        }
        return index;
    }

    int highestSolidY(int localX, int localZ, int topSection) {
        for (int index = topSection; index >= 0; --index) {
            ExtendedBlockStorage section = sections[index];
            if (section == null || section.isEmpty()) continue;
            for (int y = 15; y >= 0; --y) {
                if (section.get(localX, y, localZ).getMaterial().isSolid()) {
                    return FFDModernWorldgenData.MIN_Y + (index << 4) + y;
                }
            }
        }
        return FFDModernWorldgenData.MIN_Y - 1;
    }

    @Nullable
    @Override
    public TileEntity getTileEntity(@Nonnull BlockPos position) {
        return null;
    }

    @Override
    public int getCombinedLight(@Nonnull BlockPos position, int lightValue) {
        return lightValue << 4;
    }

    @Override
    public IBlockState getBlockState(@Nonnull BlockPos position) {
        if (blockReader != null) return blockReader.get(position.getX(), position.getY(), position.getZ());
        if (position.getX() >> 4 != input.chunkX || position.getZ() >> 4 != input.chunkZ) {
            return neighbors == null ? Blocks.AIR.getDefaultState()
                    : neighbors.get(position.getX(), position.getY(), position.getZ());
        }
        return stateAt(position.getX(), position.getY(), position.getZ());
    }

    @Override
    public boolean isAirBlock(@Nonnull BlockPos position) {
        return getBlockState(position).getMaterial() == Material.AIR;
    }

    @Override
    public Biome getBiome(@Nonnull BlockPos position) {
        return biomeReader == null ? input.biomeAt(position.getX(), position.getZ()) : biomeReader.apply(position);
    }

    Biome biomeAt(int x, int z) {
        return biomeReader == null ? input.biomeAt(x, z) : biomeReader.apply(new BlockPos(x, 0, z));
    }

    @Override
    public int getStrongPower(@Nonnull BlockPos position, @Nonnull EnumFacing direction) {
        return 0;
    }

    @Override
    public boolean isSideSolid(@Nonnull BlockPos position, @Nonnull EnumFacing side, boolean defaultValue) {
        return getBlockState(position).isSideSolid(this, position, side);
    }

    @Override
    public WorldType getWorldType() {
        return WorldType.DEFAULT;
    }

    final class OreRow implements WorldGenModernOres.TargetRow {
        private final boolean deepCaves;
        private int logical = -1;
        private int x;
        private int y;
        private int localY;
        private ExtendedBlockStorage section;

        OreRow(boolean deepCaves) {
            this.deepCaves = deepCaves;
        }

        OreRow bind(int blockX, int blockY) {
            int next = (blockY - FFDModernWorldgenData.MIN_Y) >> 4;
            if (logical != next || section == null) {
                logical = next;
                section = sectionAt(logical);
            }
            x = blockX & 15;
            y = blockY;
            localY = blockY & 15;
            return this;
        }

        @Override
        public IBlockState getState(int z) {
            return section == null ? Blocks.AIR.getDefaultState() : section.get(x, localY, z & 15);
        }

        @Override
        public void replaceState(int z, IBlockState current, IBlockState replacement) {
            if (current == replacement || deepCaves && (y >= ModernProtoChunk.DEEP_CAVES_ROOF
                || current.getBlock() == Blocks.BEDROCK)) return;
            int localZ = z & 15;
            if (logical < 0 || logical >= sections.length || protectedAt(x, y, localZ)) return;
            // The exclusive pass never replaces an installed section. A nested write may have installed an empty slot.
            if (section == null) section = sections[logical];
            section = replaceSection(logical, section, x, y, localY, localZ, current, replacement);
        }
    }
}
