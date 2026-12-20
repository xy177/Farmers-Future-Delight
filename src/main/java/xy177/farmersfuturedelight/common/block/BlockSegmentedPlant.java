package xy177.farmersfuturedelight.common.block;

import java.util.Random;

import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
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

public abstract class BlockSegmentedPlant extends BlockBush {
    public static final PropertyDirection FACING = BlockHorizontal.FACING;
    private final AxisAlignedBB[][] shapes;

    protected BlockSegmentedPlant(String name, SoundType sound, double height) {
        setRegistryName(FarmerFutureDelight.MODID, name);
        setUnlocalizedName(FarmerFutureDelight.MODID + "." + name);
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(0.0F);
        setSoundType(sound);
        setTickRandomly(false);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
                .withProperty(getAmountProperty(), 1));
        shapes = makeShapes(height);
    }

    public abstract PropertyInteger getAmountProperty();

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
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return shapes[state.getValue(FACING).getHorizontalIndex()][state.getValue(getAmountProperty()) - 1];
    }

    @Override
    public int quantityDropped(IBlockState state, int fortune, Random random) {
        return state.getValue(getAmountProperty());
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, getAmountProperty());
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
                .withProperty(getAmountProperty(), (meta >> 2 & 3) + 1);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex() | (state.getValue(getAmountProperty()) - 1) << 2;
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rotation) {
        return state.withProperty(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirror) {
        return state.withProperty(FACING, mirror.mirror(state.getValue(FACING)));
    }

    public static AxisAlignedBB[][] makeShapes(double height) {
        AxisAlignedBB[][] shapes = new AxisAlignedBB[4][4];
        for (EnumFacing facing : EnumFacing.Plane.HORIZONTAL) {
            int rotation = (facing.getHorizontalIndex() + 2) & 3;
            AxisAlignedBB box = null;
            for (int segment = 0; segment < 4; segment++) {
                int quadrant = (rotation - segment) & 3;
                double east = quadrant == 1 || quadrant == 2 ? 0.5D : 0.0D;
                double south = quadrant >= 2 ? 0.5D : 0.0D;
                AxisAlignedBB next = new AxisAlignedBB(east, 0, south, east + 0.5D, height, south + 0.5D);
                box = box == null ? next : box.union(next);
                shapes[facing.getHorizontalIndex()][segment] = box;
            }
        }
        return shapes;
    }
}
