package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import xy177.farmersfuturedelight.common.block.BlockBamboo;
import xy177.farmersfuturedelight.common.block.BlockFlowerBed;
import xy177.farmersfuturedelight.common.block.BlockFutureFlower;
import xy177.farmersfuturedelight.common.block.BlockLeafLitter;
import xy177.farmersfuturedelight.common.block.BlockSpringVegetation;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;

final class SurfacePlantAccess {
    final IBlockAccess blocks;
    final World world;
    final FFDFeature.Editor editor;
    private final FFDSurfacePlants.ExternalPlacement external;

    SurfacePlantAccess(World world) {
        this.blocks = this.world = world;
        editor = null;
        external = null;
    }

    SurfacePlantAccess(FFDFeature.Editor editor, FFDSurfacePlants.ExternalPlacement external) {
        this.blocks = this.editor = editor;
        this.external = external;
        world = null;
    }

    Biome biome(BlockPos pos) { return FFDFeatureAccess.biome(blocks, pos); }
    boolean air(BlockPos pos) { return blocks.isAirBlock(pos); }
    IBlockState state(BlockPos pos) { return blocks.getBlockState(pos); }
    boolean loaded(BlockPos pos) {
        return world != null ? world.isBlockLoaded(pos) : editor.containsColumn(pos.getX() >> 4, pos.getZ() >> 4);
    }

    int height(int x, int z) {
        return world == null ? editor.legacyHeight(x, z) : world.getHeight(x, z);
    }

    boolean set(BlockPos pos, IBlockState state, int flags) {
        return FFDFeatureAccess.set(blocks, pos, state, flags);
    }

    boolean fireflySupport(BlockPos pos) {
        return world == null
                ? FFDBlocks.FIREFLY_BUSH.canStayForGeneration(editor, pos)
                : FFDBlocks.FIREFLY_BUSH.canBlockStay(world, pos, FFDBlocks.FIREFLY_BUSH.getDefaultState());
    }

    boolean lushCaves(BlockPos pos) {
        return world != null ? FFDVerticalBiomeManager.isBiome(world, pos, FFDVerticalBiome.LUSH_CAVES)
                : editor.verticalBiomeId(pos.getX(), pos.getY(), pos.getZ()) == FFDVerticalBiome.LUSH_CAVES.id();
    }

    boolean canPlace(Block block, BlockPos pos) {
        if (world != null) return block.canPlaceBlockAt(world, pos);
        if (block.getClass() == BlockFutureFlower.class) return ((BlockFutureFlower) block).canPlaceForGeneration(editor, pos);
        if (block instanceof BlockSpringVegetation) return ((BlockSpringVegetation) block).canPlaceForGeneration(editor, pos);
        if (block.getClass() == BlockFlowerBed.class) return ((BlockFlowerBed) block).canPlaceForGeneration(editor, pos);
        if (block.getClass() == BlockLeafLitter.class) return ((BlockLeafLitter) block).canPlaceForGeneration(editor, pos);
        return canPlaceExternal(block, pos);
    }

    boolean canPlaceBamboo(Block block, BlockPos pos) {
        if (world != null) return block.canPlaceBlockAt(world, pos);
        if (block == FFDBlocks.BAMBOO) {
            IBlockState at = state(pos);
            return at.getBlock().isReplaceable(editor, pos)
                    && !editor.hasFluid(pos.getX(), pos.getY(), pos.getZ())
                    && BlockBamboo.supportsBamboo(state(pos.down()));
        }
        return canPlaceExternal(block, pos);
    }

    private boolean canPlaceExternal(Block block, BlockPos pos) {
        if (external == null) throw new IllegalStateException("Missing private placement rule for " + block.getRegistryName());
        return external.canPlace(editor, block, pos);
    }
}
