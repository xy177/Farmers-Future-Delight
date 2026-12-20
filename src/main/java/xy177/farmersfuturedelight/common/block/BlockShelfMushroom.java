package xy177.farmersfuturedelight.common.block;

import java.util.List;
import java.util.Random;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.IGrowable;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class BlockShelfMushroom extends BlockHorizontal implements IGrowable {
    public static final PropertyInteger AGE = PropertyInteger.create("age", 0, 1);
    private static final AxisAlignedBB[][] SHAPES = {
            {box(3, 9, 9, 13, 11, 16), box(5, 8, 12, 11, 9, 16)},
            {box(1, 8, 6, 15, 11, 16), box(4, 6, 10, 12, 8, 16)}
    };

    public BlockShelfMushroom() {
        super(Material.PLANTS, MapColor.BROWN);
        setRegistryName(FarmerFutureDelight.MODID, "shelf_mushroom");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".shelf_mushroom");
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setSoundType(FFDSounds.SHELF_MUSHROOM);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(AGE, 0));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, AGE);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3)).withProperty(AGE, (meta >> 2) & 1);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex() | (state.getValue(AGE) << 2);
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rotation) {
        return state.withProperty(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirror) {
        return withRotation(state, mirror.toRotation(state.getValue(FACING)));
    }

    public boolean hasSupport(IBlockAccess world, BlockPos pos, EnumFacing facing) {
        BlockPos support = pos.offset(facing.getOpposite());
        return world.getBlockState(support).isSideSolid(world, support, facing);
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        for (EnumFacing face : EnumFacing.Plane.HORIZONTAL) {
            if (hasSupport(world, pos, face)) {
                return super.canPlaceBlockAt(world, pos);
            }
        }
        return false;
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing face, float hitX, float hitY,
                                            float hitZ, int meta, EntityLivingBase placer) {
        if (face.getAxis().isHorizontal() && hasSupport(world, pos, face)) {
            return getDefaultState().withProperty(FACING, face);
        }
        EnumFacing front = placer.getHorizontalFacing().getOpposite();
        for (int offset = 0; offset < 4; offset++) {
            EnumFacing side = EnumFacing.getHorizontal(front.getHorizontalIndex() + offset);
            if (hasSupport(world, pos, side)) {
                return getDefaultState().withProperty(FACING, side);
            }
        }
        return getDefaultState();
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos neighbor) {
        if (!world.isRemote && !hasSupport(world, pos, state.getValue(FACING))) {
            dropBlockAsItem(world, pos, state, 0);
            world.setBlockToAir(pos);
        }
    }

    @Override
    public int quantityDropped(IBlockState state, int fortune, Random random) {
        return 1 + state.getValue(AGE);
    }

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
        return state.getValue(AGE) == 0;
    }

    @Override
    public boolean canUseBonemeal(World world, Random random, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random random, BlockPos pos, IBlockState state) {
        world.setBlockState(pos, state.withProperty(AGE, 1), 3);
    }

    @Override
    public void onFallenUpon(World world, BlockPos pos, Entity entity, float distance) {
        entity.fall(distance, entity.isSneaking() ? 1.0F : 0.0F);
        if (!entity.isSneaking() && !(entity instanceof EntityItem) && !(entity instanceof EntityTNTPrimed)) {
            world.playSound(null, pos, FFDSounds.SHELF_MUSHROOM_BOUNCE, SoundCategory.BLOCKS, 1.0F, 1.0F);
        }
    }

    @Override
    public void onLanded(World world, Entity entity) {
        if (entity.isSneaking()) {
            super.onLanded(world, entity);
        } else if (entity.motionY < 0.0D) {
            entity.motionY = -entity.motionY * (entity instanceof EntityLivingBase ? 1.0D : 0.8D);
        }
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        AxisAlignedBB[] parts = SHAPES[state.getValue(AGE)];
        return rotate(parts[0].union(parts[1]), state.getValue(FACING));
    }

    @Override
    public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos, AxisAlignedBB entityBox,
                                      List<AxisAlignedBB> boxes, @Nullable Entity entity, boolean actual) {
        for (AxisAlignedBB part : SHAPES[state.getValue(AGE)]) {
            addCollisionBoxToList(pos, entityBox, boxes, rotate(part, state.getValue(FACING)));
        }
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    public static AxisAlignedBB rotate(AxisAlignedBB box, EnumFacing facing) {
        switch (facing) {
            case EAST:
                return new AxisAlignedBB(1 - box.maxZ, box.minY, box.minX, 1 - box.minZ, box.maxY, box.maxX);
            case SOUTH:
                return new AxisAlignedBB(1 - box.maxX, box.minY, 1 - box.maxZ, 1 - box.minX, box.maxY, 1 - box.minZ);
            case WEST:
                return new AxisAlignedBB(box.minZ, box.minY, 1 - box.maxX, box.maxZ, box.maxY, 1 - box.minX);
            default:
                return box;
        }
    }

    public static AxisAlignedBB box(int x, int y, int z, int endX, int endY, int endZ) {
        return new AxisAlignedBB(x / 16.0D, y / 16.0D, z / 16.0D, endX / 16.0D, endY / 16.0D, endZ / 16.0D);
    }
}
