package xy177.farmersfuturedelight.common.block;

import java.util.Random;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.Item;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.tile.TileEntityPiglinHead;

public final class BlockPiglinHead extends BlockContainer {
    public static final PropertyDirection FACING = PropertyDirection.create("facing", face -> face != EnumFacing.DOWN);
    private static final AxisAlignedBB FLOOR = new AxisAlignedBB(3 / 16.0, 0, 3 / 16.0, 13 / 16.0, 0.5, 13 / 16.0);
    private static final AxisAlignedBB NORTH = new AxisAlignedBB(3 / 16.0, 0.25, 0.5, 13 / 16.0, 0.75, 1);
    private static final AxisAlignedBB SOUTH = new AxisAlignedBB(3 / 16.0, 0.25, 0, 13 / 16.0, 0.75, 0.5);
    private static final AxisAlignedBB WEST = new AxisAlignedBB(0.5, 0.25, 3 / 16.0, 1, 0.75, 13 / 16.0);
    private static final AxisAlignedBB EAST = new AxisAlignedBB(0, 0.25, 3 / 16.0, 0.5, 0.75, 13 / 16.0);

    public BlockPiglinHead() {
        super(Material.CIRCUITS);
        setRegistryName(FarmerFutureDelight.MODID, "piglin_head");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".piglin_head");
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(1.0F);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.UP));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        EnumFacing face = EnumFacing.getFront(meta & 7);
        return getDefaultState().withProperty(FACING, face == EnumFacing.DOWN ? EnumFacing.UP : face);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getIndex();
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing face, float hitX,
                                            float hitY, float hitZ, int meta, EntityLivingBase placer) {
        return getDefaultState().withProperty(FACING, face == EnumFacing.DOWN ? EnumFacing.UP : face);
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rotation) {
        return state.withProperty(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirror) {
        return state.withProperty(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        switch (state.getValue(FACING)) {
            case NORTH: return NORTH;
            case SOUTH: return SOUTH;
            case WEST: return WEST;
            case EAST: return EAST;
            default: return FLOOR;
        }
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        return EnumBlockRenderType.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileEntityPiglinHead();
    }

    @Override
    public Item getItemDropped(IBlockState state, Random random, int fortune) {
        return FFDItems.PIGLIN_HEAD;
    }
}
