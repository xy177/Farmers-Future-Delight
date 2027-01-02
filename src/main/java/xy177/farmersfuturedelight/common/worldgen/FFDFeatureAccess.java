package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.IPlantable;
import net.minecraftforge.fluids.FluidRegistry;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.fluid.FFDFluidIds;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

final class FFDFeatureAccess {
    private FFDFeatureAccess() {}

    static int minY(IBlockAccess area) {
        return area instanceof World ? FFDHeightHooks.minY((World) area) : ((FFDFeature.View) area).minY();
    }

    static int maxY(IBlockAccess area) {
        return area instanceof World ? FFDHeightHooks.maxYExclusive((World) area) : ((FFDFeature.View) area).maxYExclusive();
    }

    static Biome biome(IBlockAccess area, BlockPos pos) {
        // Forge strips IBlockAccess.getBiome on dedicated servers.
        return area.getBiome(pos);
    }

    static boolean set(IBlockAccess area, BlockPos pos, IBlockState state, int flags) {
        if (area instanceof World) return ((World) area).setBlockState(pos, state, flags);
        FFDFeature.Editor editor = (FFDFeature.Editor) area;
        if (pos.getY() < editor.minY() || pos.getY() >= editor.maxYExclusive()) return false;
        IBlockState old = editor.getBlockState(pos);
        if (old == state) return false;
        if (editor instanceof FFDFeatureBuffer && ((FFDFeatureBuffer) editor).features != null) {
            TemplateBlockActions.put((FFDFeatureBuffer) editor, pos, old, state, false, flags);
        } else editor.set(pos, state);
        return true;
    }

    static boolean supports(IBlockAccess area, BlockPos pos, IBlockState plant) {
        BlockPos below = pos.down();
        IBlockState soil = area.getBlockState(below);
        return soil.getBlock().canSustainPlant(soil, area, below, EnumFacing.UP, (IPlantable) plant.getBlock());
    }

    static boolean cactus(IBlockAccess area, BlockPos pos) {
        if (area instanceof World) return Blocks.CACTUS.canBlockStay((World) area, pos);
        for (EnumFacing direction : EnumFacing.HORIZONTALS) {
            IBlockState state = area.getBlockState(pos.offset(direction));
            if (state.getMaterial().isSolid() || state.getMaterial() == Material.LAVA) return false;
        }
        Block below = area.getBlockState(pos.down()).getBlock();
        return (below == Blocks.CACTUS || below == Blocks.SAND) && !area.getBlockState(pos.up()).getMaterial().isLiquid();
    }

    static void leaves(IBlockAccess area, BlockPos pos, IBlockState state, int flags) {
        if (area instanceof World) {
            World world = (World) area;
            boolean water = WaterloggedBlockApi.isWaterSource(world, pos);
            world.setBlockState(pos, state, flags);
            if (water) WaterloggedBlockApi.setContainedFluid(world, pos, state, FluidRegistry.WATER, flags);
            return;
        }
        FFDFeature.Editor editor = (FFDFeature.Editor) area;
        if (pos.getY() < editor.minY() || pos.getY() >= editor.maxYExclusive()) return;
        FFDJigsawFeatures.Settings settings = FFDJigsawFeatures.settings(area);
        if (!WorldGenCoralReefs.isSourceWater(area.getBlockState(pos))
                || !(settings == null ? FFDConfig.isFluidAllowed(FluidRegistry.WATER) : settings.fluids.contains(FluidRegistry.WATER))) {
            set(editor, pos, state, flags);
            return;
        }
        IBlockState wet = WaterloggedBlockApi.withWaterlogged(state, true);
        set(editor, pos, wet == null ? state : wet, flags);
        if (wet != null || (settings == null ? FFDConfig.isAdditionalWaterloggingBlock(state.getBlock())
                : settings.additional(state.getBlock()))) {
            NBTTagCompound data = new NBTTagCompound();
            data.setByte("Fluid", FFDFluidIds.WATER);
            editor.effect(FFDFeature.FLUID, pos, data);
        }
    }
}
