package xy177.farmersfuturedelight.common.block;

import java.util.Locale;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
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
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Explosion;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.property.ExtendedBlockState;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.tile.TileEntitySculkSensor;

public class BlockSculkSensor extends BlockSculk {
    public static final PropertyEnum<Phase> PHASE = PropertyEnum.create("sculk_sensor_phase", Phase.class);
    public static final PropertyDirection FACING = BlockHorizontal.FACING;
    private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.5D, 1.0D);

    public BlockSculkSensor() {
        this("sculk_sensor");
    }

    private BlockSculkSensor(String name) {
        super(name, MapColor.CYAN, 1.5F, FFDSounds.SCULK_SENSOR, 5);
        IBlockState state = blockState.getBaseState().withProperty(PHASE, Phase.INACTIVE)
                .withProperty(WaterloggedBlockApi.UNIVERSAL_WATERLOGGED, false);
        setDefaultState(calibrated() ? state.withProperty(FACING, EnumFacing.NORTH) : state);
        setLightOpacity(0);
        useNeighborBrightness = true;
    }

    public boolean calibrated() {
        return false;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        IProperty<?>[] properties = calibrated()
                ? new IProperty<?>[]{FACING, PHASE, WaterloggedBlockApi.UNIVERSAL_WATERLOGGED}
                : new IProperty<?>[]{PHASE, WaterloggedBlockApi.UNIVERSAL_WATERLOGGED};
        return new ExtendedBlockState(this, properties, WaterloggedBlockApi.extendedProperties());
    }

    @Override
    public IBlockState getStateFromMeta(int metadata) {
        IBlockState state = getDefaultState().withProperty(PHASE, Phase.read(metadata & 3));
        return calibrated() ? state.withProperty(FACING, EnumFacing.getHorizontal(metadata >> 2 & 3)) : state;
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(PHASE).ordinal() | (calibrated() ? state.getValue(FACING).getHorizontalIndex() << 2 : 0);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float hitX, float hitY,
                                            float hitZ, int metadata, EntityLivingBase placer, EnumHand hand) {
        IBlockState state = getDefaultState();
        if (calibrated()) state = state.withProperty(FACING, placer.getHorizontalFacing());
        IBlockState wet = WaterloggedBlockApi.containsWater(world, pos) ? WaterloggedBlockApi.withWaterlogged(state, true) : null;
        return wet == null ? state : wet;
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rotation) {
        return calibrated() ? state.withProperty(FACING, rotation.rotate(state.getValue(FACING))) : state;
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirror) {
        return calibrated() ? state.withRotation(mirror.toRotation(state.getValue(FACING))) : state;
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
    public boolean isPassable(IBlockAccess world, BlockPos pos) {
        return false;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return face == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return SHAPE;
    }

    @Override
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    @Override
    public boolean canRenderInLayer(IBlockState state, BlockRenderLayer layer) {
        return layer == BlockRenderLayer.CUTOUT || layer == BlockRenderLayer.TRANSLUCENT && WaterloggedBlockApi.isWaterlogged(state);
    }

    @Override
    public int getLightValue(IBlockState state) {
        return state.getValue(PHASE) == Phase.ACTIVE ? 1 : 0;
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Nullable
    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileEntitySculkSensor();
    }

    @Override
    public boolean canProvidePower(IBlockState state) {
        return true;
    }

    @Override
    public int getWeakPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        return calibrated() && side == state.getValue(FACING) ? 0 : strength(state, world, pos, false);
    }

    @Override
    public int getStrongPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        return side == EnumFacing.UP ? strength(state, world, pos, false) : 0;
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        return strength(state, world, pos, true);
    }

    private static int strength(IBlockState state, IBlockAccess world, BlockPos pos, boolean comparator) {
        if (state.getValue(PHASE) != Phase.ACTIVE) return 0;
        TileEntity tile = world.getTileEntity(pos);
        return tile instanceof TileEntitySculkSensor ? ((TileEntitySculkSensor) tile).strength(comparator) : 0;
    }

    @Override
    public void onEntityWalk(World world, BlockPos pos, Entity entity) {
        if (world.isRemote) return;
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TileEntitySculkSensor) ((TileEntitySculkSensor) tile).onStep(entity);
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
        if (!world.isRemote && state.getValue(PHASE) == Phase.ACTIVE) {
            world.notifyNeighborsOfStateChange(pos.down(), this, false);
        }
        super.breakBlock(world, pos, state);
    }

    public enum Phase implements IStringSerializable {
        INACTIVE, ACTIVE, COOLDOWN;

        @Override
        public String getName() {
            return name().toLowerCase(Locale.ROOT);
        }

        private static Phase read(int metadata) {
            return metadata == 1 ? ACTIVE : metadata == 2 ? COOLDOWN : INACTIVE;
        }
    }

    public static final class Calibrated extends BlockSculkSensor {
        public Calibrated() {
            super("calibrated_sculk_sensor");
        }

        @Override
        public boolean calibrated() {
            return true;
        }
    }
}
