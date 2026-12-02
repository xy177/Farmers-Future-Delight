package xy177.farmersfuturedelight.common.block;

import java.util.Random;

import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.worldgen.FFDLushCaveBlockProvider;

public final class BlockPinkPetals extends BlockBush implements IGrowable {
    public static final PropertyDirection FACING = BlockHorizontal.FACING;
    public static final PropertyInteger AMOUNT = PropertyInteger.create("flower_amount", 1, 4);
    private static final AxisAlignedBB[][] SHAPES = makeShapes();

    public BlockPinkPetals() {
        setRegistryName(FarmerFutureDelight.MODID, "pink_petals");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".pink_petals");
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(0.0F);
        setSoundType(SoundType.PLANT);
        setTickRandomly(false);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(AMOUNT, 1));
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing face,
                                            float hitX, float hitY, float hitZ, int meta,
                                            EntityLivingBase placer, EnumHand hand) {
        return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
    }

    @Override
    public boolean isReplaceable(IBlockAccess world, BlockPos pos) {
        return false;
    }

    @Override
    protected boolean canSustainBush(IBlockState state) {
        return super.canSustainBush(state) || FFDLushCaveBlockProvider.get().isMossBlock(state)
                || FFDLushCaveBlockProvider.get().isRootedDirt(state);
    }

    @Override
    public boolean canBlockStay(World world, BlockPos pos, IBlockState state) {
        return canSustainBush(world.getBlockState(pos.down())) || super.canBlockStay(world, pos, state);
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return SHAPES[state.getValue(FACING).getHorizontalIndex()][state.getValue(AMOUNT) - 1];
    }

    @Override
    public int quantityDropped(IBlockState state, int fortune, Random random) {
        return state.getValue(AMOUNT);
    }

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
        return true;
    }

    @Override
    public boolean canUseBonemeal(World world, Random random, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random random, BlockPos pos, IBlockState state) {
        int amount = state.getValue(AMOUNT);
        if (amount == 4) {
            spawnAsEntity(world, pos, new ItemStack(this));
        } else {
            world.setBlockState(pos, state.withProperty(AMOUNT, amount + 1), 3);
        }
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, AMOUNT);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
                .withProperty(AMOUNT, (meta >> 2 & 3) + 1);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex() | (state.getValue(AMOUNT) - 1) << 2;
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rotation) {
        return state.withProperty(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirror) {
        return state.withProperty(FACING, mirror.mirror(state.getValue(FACING)));
    }

    private static AxisAlignedBB[][] makeShapes() {
        AxisAlignedBB[][] shapes = new AxisAlignedBB[4][4];
        for (EnumFacing facing : EnumFacing.Plane.HORIZONTAL) {
            int rotation = (facing.getHorizontalIndex() + 2) & 3;
            AxisAlignedBB box = null;
            for (int segment = 0; segment < 4; segment++) {
                int quadrant = (segment + rotation) & 3;
                double east = quadrant == 1 || quadrant == 2 ? 0.5D : 0.0D;
                double south = quadrant >= 2 ? 0.5D : 0.0D;
                AxisAlignedBB next = new AxisAlignedBB(east, 0, south, east + 0.5D, 3.0D / 16.0D, south + 0.5D);
                box = box == null ? next : box.union(next);
                shapes[facing.getHorizontalIndex()][segment] = box;
            }
        }
        return shapes;
    }
}
