package xy177.farmersfuturedelight.common.block;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Explosion;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.property.ExtendedBlockState;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.tile.TileEntitySculkShrieker;

public final class BlockSculkShrieker extends BlockSculk {
    public static final PropertyBool SHRIEKING = PropertyBool.create("shrieking");
    public static final PropertyBool CAN_SUMMON = PropertyBool.create("can_summon");
    private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.5D, 1.0D);

    public BlockSculkShrieker() {
        super("sculk_shrieker", MapColor.CYAN, 3.0F, FFDSounds.SCULK_SHRIEKER, 5);
        setDefaultState(blockState.getBaseState().withProperty(SHRIEKING, false).withProperty(CAN_SUMMON, false)
                .withProperty(WaterloggedBlockApi.UNIVERSAL_WATERLOGGED, false));
        setLightOpacity(0);
        useNeighborBrightness = true;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new ExtendedBlockState(this, new net.minecraft.block.properties.IProperty<?>[]{SHRIEKING, CAN_SUMMON,
                WaterloggedBlockApi.UNIVERSAL_WATERLOGGED}, WaterloggedBlockApi.extendedProperties());
    }

    @Override
    public IBlockState getStateFromMeta(int metadata) {
        return getDefaultState().withProperty(SHRIEKING, (metadata & 1) != 0).withProperty(CAN_SUMMON, (metadata & 2) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return (state.getValue(SHRIEKING) ? 1 : 0) | (state.getValue(CAN_SUMMON) ? 2 : 0);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float hitX, float hitY,
                                            float hitZ, int metadata, EntityLivingBase placer, EnumHand hand) {
        return getDefaultState().withProperty(WaterloggedBlockApi.UNIVERSAL_WATERLOGGED,
                WaterloggedBlockApi.containsWater(world, pos));
    }

    @Override
    public IBlockState getExtendedState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return WaterloggedBlockApi.getExtendedState(state, world, pos);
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
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return SHAPE;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return face == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
    }

    @Override
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT_MIPPED;
    }

    @Override
    public boolean canRenderInLayer(IBlockState state, BlockRenderLayer layer) {
        return layer == getBlockLayer() || layer == BlockRenderLayer.TRANSLUCENT && WaterloggedBlockApi.isWaterlogged(state);
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileEntitySculkShrieker();
    }

    @Override
    public void onEntityWalk(World world, BlockPos pos, Entity entity) {
        if (world.isRemote) return;
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TileEntitySculkShrieker) ((TileEntitySculkShrieker) tile).onStep(entity);
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        WaterloggedBlockApi.onBlockAdded(world, pos, this);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos fromPos) {
        WaterloggedBlockApi.onNeighborChanged(world, pos, this);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (WaterloggedBlockApi.isWaterlogged(state)) WaterloggedBlockApi.updateTick(world, pos, state);
    }

    @Override
    public boolean removedByPlayer(IBlockState state, World world, BlockPos pos, EntityPlayer player, boolean willHarvest) {
        onBlockHarvested(world, pos, state, player);
        return WaterloggedBlockApi.restoreFluid(world, pos, state, world.isRemote ? 11 : 3);
    }

    @Override
    public void onBlockExploded(World world, BlockPos pos, Explosion explosion) {
        WaterloggedBlockApi.restoreFluid(world, pos, world.getBlockState(pos), 3);
        onBlockDestroyedByExplosion(world, pos, explosion);
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote && state.getValue(SHRIEKING)) {
            TileEntity tile = world.getTileEntity(pos);
            if (tile instanceof TileEntitySculkShrieker) ((TileEntitySculkShrieker) tile).respond(state);
        }
        super.breakBlock(world, pos, state);
    }
}
