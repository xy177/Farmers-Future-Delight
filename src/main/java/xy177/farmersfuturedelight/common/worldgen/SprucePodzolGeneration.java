package xy177.farmersfuturedelight.common.worldgen;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDirt;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.oredict.OreDictionary;

public final class SprucePodzolGeneration {
    private static final IBlockState PODZOL = Blocks.DIRT.getDefaultState()
            .withProperty(BlockDirt.VARIANT, BlockDirt.DirtType.PODZOL);

    private SprucePodzolGeneration() {
    }

    public static void decorate(World world, Random random, BlockPos origin) {
        for (int trunkX = 0; trunkX < 2; trunkX++) {
            for (int trunkZ = 0; trunkZ < 2; trunkZ++) {
                BlockPos trunk = origin.add(trunkX, 0, trunkZ);
                placeCircle(world, trunk.west().north());
                placeCircle(world, trunk.east(2).north());
                placeCircle(world, trunk.west().south(2));
                placeCircle(world, trunk.east(2).south(2));
                for (int attempt = 0; attempt < 5; attempt++) {
                    int offset = random.nextInt(64);
                    int offsetX = offset % 8;
                    int offsetZ = offset / 8;
                    if (offsetX == 0 || offsetX == 7 || offsetZ == 0 || offsetZ == 7) {
                        placeCircle(world, trunk.add(-3 + offsetX, 0, -3 + offsetZ));
                    }
                }
            }
        }
    }

    private static void placeCircle(World world, BlockPos center) {
        for (int offsetX = -2; offsetX <= 2; offsetX++) {
            for (int offsetZ = -2; offsetZ <= 2; offsetZ++) {
                if (Math.abs(offsetX) == 2 && Math.abs(offsetZ) == 2) continue;
                BlockPos column = center.add(offsetX, 0, offsetZ);
                for (int offsetY = 2; offsetY >= -3; offsetY--) {
                    BlockPos target = column.up(offsetY);
                    IBlockState state = world.getBlockState(target);
                    if (canReplace(state)) {
                        world.setBlockState(target, PODZOL, 3);
                        break;
                    }
                    if (!world.isAirBlock(target) && offsetY < 0) break;
                }
            }
        }
    }

    private static boolean canReplace(IBlockState state) {
        Block block = state.getBlock();
        FFDLushCaveBlockProvider provider = FFDLushCaveBlockProvider.get();
        if (block == Blocks.GRASS || block == Blocks.DIRT || block == Blocks.MYCELIUM
                || provider.isMossBlock(state) || provider.isRootedDirt(state)) return true;
        ItemStack stack = new ItemStack(block, 1, block.getMetaFromState(state));
        if (stack.isEmpty()) return false;
        for (int ore : OreDictionary.getOreIDs(stack)) {
            if ("dirt".equals(OreDictionary.getOreName(ore))) return true;
        }
        return false;
    }
}
