package xy177.farmersfuturedelight.common.fluid;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;

import javax.annotation.Nullable;

/**
 * Builtins have fixed byte codes. Other sources use the world's block mapping when it is one-to-one.
 */
public final class FFDFluidIds {
    public static final byte WATER = 1;
    public static final byte LAVA = 2;

    private FFDFluidIds() {
    }

    public static void write(NBTTagCompound tag, Fluid fluid) {
        if (fluid == FluidRegistry.WATER) tag.setByte("Fluid", WATER);
        else if (fluid == FluidRegistry.LAVA) tag.setByte("Fluid", LAVA);
        else {
            Block source = fluid.getBlock();
            int id = source == null ? -1 : Block.getIdFromBlock(source);
            if (id < 0 || Block.REGISTRY.getObjectById(id) != source || WaterloggedBlockApi.getFluidForBlock(source) != fluid) {
                tag.setString("Fluid", fluid.getName());
            } else if (id <= 0xffff) tag.setShort("Fluid", (short) id);
            else tag.setInteger("Fluid", id);
        }
    }

    @Nullable
    public static Fluid read(NBTTagCompound tag) {
        if (tag.hasKey("Fluid", 1)) {
            switch (tag.getByte("Fluid")) {
                case WATER:
                    return FluidRegistry.WATER;
                case LAVA:
                    return FluidRegistry.LAVA;
                default:
                    return null;
            }
        }
        if (tag.hasKey("Fluid", 8)) return FluidRegistry.getFluid(tag.getString("Fluid"));
        int id;
        if (tag.hasKey("Fluid", 2)) id = tag.getShort("Fluid") & 0xffff;
        else if (tag.hasKey("Fluid", 3)) id = tag.getInteger("Fluid");
        else return null;
        if (id < 0) return null;
        Block block = Block.REGISTRY.getObjectById(id);
        if (block == null || Block.getIdFromBlock(block) != id) return null;
        Fluid fluid = WaterloggedBlockApi.getFluidForBlock(block);
        return fluid != null && fluid.getBlock() == block ? fluid : null;
    }

    public static String name(NBTTagCompound tag) {
        Fluid fluid = read(tag);
        if (fluid == null) throw new IllegalArgumentException("Unknown stored fluid");
        return fluid.getName();
    }
}
