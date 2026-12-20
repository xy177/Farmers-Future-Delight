package xy177.farmersfuturedelight.common.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDirt;
import net.minecraft.block.material.Material;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.PotionTypes;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.IPlantable;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class BlockMud extends Block {
    private static final AxisAlignedBB COLLISION = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.875D, 1.0D);

    public BlockMud() {
        super(Material.GROUND, MapColor.CYAN);
        setRegistryName(FarmerFutureDelight.MODID, "mud");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".mud");
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(0.5F);
        setResistance(0.5F / 3.0F);
        setSoundType(FFDSounds.MUD);
        setHarvestLevel("shovel", 0);
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return COLLISION;
    }

    @Override
    public boolean causesSuffocation(IBlockState state) {
        return false;
    }

    @Override
    public boolean canSustainPlant(IBlockState state, IBlockAccess world, BlockPos pos,
            EnumFacing direction, IPlantable plantable) {
        return direction == EnumFacing.UP && plantable == Blocks.TALLGRASS
                || super.canSustainPlant(state, world, pos, direction, plantable);
    }

    public static boolean moisten(World world, BlockPos pos, ItemStack stack) {
        if (stack.getItem() != Items.POTIONITEM || PotionUtils.getPotionFromItem(stack) != PotionTypes.WATER) {
            return false;
        }
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        if (!(block == Blocks.DIRT && state.getValue(BlockDirt.VARIANT) != BlockDirt.DirtType.PODZOL)
                && block != FFDItems.effectiveBlock(FFDBlocks.ROOTED_DIRT)) {
            return false;
        }
        if (!world.isRemote) {
            if (!xy177.farmersfuturedelight.common.FFDConfig.isContentEnabled("mud")
                    || !world.setBlockState(pos, FFDBlocks.MUD.getDefaultState(), 3)) {
                return false;
            }
            world.playSound(null, pos, SoundEvents.ITEM_BOTTLE_EMPTY, SoundCategory.BLOCKS, 1.0F, 1.0F);
            if (world instanceof WorldServer) {
                ((WorldServer) world).spawnParticle(EnumParticleTypes.WATER_SPLASH, pos.getX() + 0.5D,
                        pos.getY() + 1.0D, pos.getZ() + 0.5D, 5, 0.3D, 0.0D, 0.3D, 0.0D);
            }
        }
        return true;
    }
}
