package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.fluid.FFDFluidIds;

import javax.annotation.Nullable;

/**
 * Fluid overlay rules shared by the two private feature editors.
 */
final class FFDFeatureFluids {
    private FFDFeatureFluids() {
    }

    static boolean retains(IBlockState before, IBlockState after) {
        return before == after || before.getBlock() == after.getBlock()
            && (!WaterloggedBlockApi.isWaterlogged(before) || WaterloggedBlockApi.isWaterlogged(after));
    }

    static boolean clears(NBTTagCompound data) {
        return data.hasKey("Stored", 3) && data.getInteger("Stored") == -1;
    }

    private static IBlockState decode(NBTTagCompound data) {
        return data.hasKey("Stored", 3) ? Block.getStateById(data.getInteger("Stored"))
            : WaterloggedBlockApi.sourceState(FFDFluidIds.read(data));
    }

    static boolean has(FFDFeature.View source, int x, int y, int z, IBlockState host, @Nullable NBTTagCompound data) {
        if (WaterloggedBlockApi.isWaterlogged(host) || WaterloggedBlockApi.getFluidForBlock(host.getBlock()) != null) {
            return true;
        }
        if (data != null) return !clears(data) && WaterloggedBlockApi.getFluidForBlock(decode(data).getBlock()) != null;
        return retains(source.get(x, y, z), host) && source.hasFluid(x, y, z);
    }

    static IBlockState replacement(FFDFeature.View source, int x, int y, int z, IBlockState host,
                                   @Nullable NBTTagCompound data) {
        if (data != null) return clears(data) ? WaterloggedBlockApi.getReplacementState(host) : decode(data);
        IBlockState original = source.get(x, y, z);
        if (retains(original, host)) {
            IBlockState inherited = source.fluidReplacement(x, y, z, original);
            if (inherited != null && WaterloggedBlockApi.getFluidForBlock(inherited.getBlock()) != null)
                return inherited;
        }
        return WaterloggedBlockApi.getReplacementState(host);
    }

    // A -> B -> A can disappear from the net writes. Keep the loss of A's attachment observable.
    static void clearOnReturn(FFDFeature.Editor editor, FFDFeature.View source, int x, int y, int z,
                              IBlockState previous, IBlockState next) {
        IBlockState original = source.get(x, y, z);
        if (!retains(original, next) || retains(original, previous) && retains(previous, next)) return;
        IBlockState inherited = source.fluidReplacement(x, y, z, original);
        if (inherited == null || inherited == WaterloggedBlockApi.getReplacementState(original)
            || WaterloggedBlockApi.getFluidForBlock(inherited.getBlock()) == null) return;
        NBTTagCompound clear = new NBTTagCompound();
        clear.setInteger("Stored", -1);
        editor.effect(FFDFeature.FLUID, new BlockPos(x, y, z), clear);
    }
}
