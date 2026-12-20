package xy177.farmersfuturedelight.common.block;

import java.util.Random;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class BlockIceCrystal extends BlockAmethystCluster {
    public BlockIceCrystal() {
        super("ice_crystal", 7.0F, 10.0F, 0, FFDSounds.ICE_CRYSTAL, true);
    }

    @Override
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random random) {
        if (world.getBlockState(pos.down()).getBlock() == Blocks.PACKED_ICE
                && random.nextInt(250) == 0) {
            world.playSound(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                    FFDSounds.ICE_CRYSTAL_AMBIENT, SoundCategory.AMBIENT, 1.0F, 1.0F, false);
        }
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos,
                         IBlockState state, int fortune) {
        drops.add(new ItemStack(FFDItems.ICE_CRYSTAL));
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        return true;
    }
}
