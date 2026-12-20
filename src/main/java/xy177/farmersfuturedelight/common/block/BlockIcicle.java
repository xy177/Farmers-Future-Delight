package xy177.farmersfuturedelight.common.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class BlockIcicle extends BlockPointedDripstone {
    public static final PropertyBool ATTACHED = PropertyBool.create("attached");
    private static final float GROWTH_CHANCE = 0.011377778F;
    private static final int MAX_GROWTH_LENGTH = 4;

    public BlockIcicle() {
        super("icicle", FFDSounds.ICICLE);
        setHardness(0.5F);
        setResistance(0.5F);
        setHarvestLevel(null, -1);
        setDefaultState(getDefaultState().withProperty(ATTACHED, false));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, VERTICAL_DIRECTION, THICKNESS, ATTACHED);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        int metadata = super.getMetaFromState(state);
        if (!state.getValue(ATTACHED)) {
            return metadata;
        }
        int direction = metadata & 1;
        switch (state.getValue(THICKNESS)) {
            case TIP: return 10 + direction;
            case BASE: return 12 + direction;
            case FRUSTUM: return 14 + direction;
            default: return metadata;
        }
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        int direction = meta & 1;
        switch (meta & ~1) {
            case 10: return super.getStateFromMeta(2 + direction).withProperty(ATTACHED, true);
            case 12: return super.getStateFromMeta(8 + direction).withProperty(ATTACHED, true);
            case 14: return super.getStateFromMeta(4 + direction).withProperty(ATTACHED, true);
            default: return super.getStateFromMeta(meta).withProperty(ATTACHED, false);
        }
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        Thickness thickness = state.getValue(THICKNESS);
        if (thickness == Thickness.TIP_MERGE || thickness == Thickness.MIDDLE) {
            return state.withProperty(ATTACHED, isStart(state, world, pos));
        }
        return state;
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing,
                                            float hitX, float hitY, float hitZ, int meta,
                                            EntityLivingBase placer, EnumHand hand) {
        EnumFacing direction = placer.rotationPitch < 0.0F ? EnumFacing.DOWN : EnumFacing.UP;
        if (!isValidPlacement(world, pos, direction)) {
            direction = direction.getOpposite();
        }
        IBlockState state = getDefaultState().withProperty(VERTICAL_DIRECTION, direction)
                .withProperty(THICKNESS, calculateThickness(world, pos, direction, !placer.isSneaking()));
        return state.withProperty(ATTACHED, isStart(state, world, pos));
    }

    @Override
    protected boolean connectsThickness(IBlockState state, EnumFacing direction) {
        return isPointedWithDirection(state, direction);
    }

    @Override
    public MapColor getMapColor(IBlockState state, IBlockAccess world, BlockPos pos) {
        return MapColor.ICE;
    }

    @Override
    protected SoundEvent getLandingSound() {
        return FFDSounds.ICICLE_LAND;
    }

    @Override
    protected boolean transfersFluid() {
        return false;
    }

    @Override
    public void randomTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (world.isRemote) {
            return;
        }
        EnumFacing direction = state.getValue(VERTICAL_DIRECTION);
        boolean start = isStart(state, world, pos);
        boolean melts = wouldMelt(world, pos);
        if (!start && melts) {
            Thickness thickness = state.getValue(THICKNESS);
            boolean tip = thickness == Thickness.TIP || thickness == Thickness.TIP_MERGE;
            if (direction == EnumFacing.UP || tip && !world.isAirBlock(pos.down())) {
                world.destroyBlock(pos, true);
            } else {
                spawnFallingStalactite(world, pos);
            }
            return;
        }
        if (random.nextFloat() < GROWTH_CHANCE && start && !melts && direction == EnumFacing.DOWN
                && world.getBlockState(pos.up()).getBlock() == Blocks.PACKED_ICE) {
            BlockPos tip = findTip(world, pos, EnumFacing.DOWN, MAX_GROWTH_LENGTH, false);
            if (tip != null && world.isAirBlock(tip.down())) {
                world.setBlockState(tip.down(), getDefaultState().withProperty(VERTICAL_DIRECTION, EnumFacing.DOWN), 3);
            }
        }
    }

    public boolean isStart(IBlockState state, IBlockAccess world, BlockPos pos) {
        EnumFacing root = state.getValue(VERTICAL_DIRECTION).getOpposite();
        return world.getBlockState(pos.offset(root)).getBlock() != this;
    }

    public static boolean wouldMelt(World world, BlockPos pos) {
        return world.provider.doesWaterVaporize() || world.getLightFor(EnumSkyBlock.BLOCK, pos) > 4
                || world.getBlockState(pos.down()).getBlock() == Blocks.MAGMA
                || world.getBlockState(pos.down(2)).getBlock() == Blocks.MAGMA;
    }

    @Override
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random random) {
        if (isFreeHangingStalactite(state) && random.nextFloat() <= 0.02F) {
            Vec3d offset = getOffset(state, world, pos);
            world.spawnParticle(EnumParticleTypes.FALLING_DUST,
                    pos.getX() + 0.5D + offset.x, pos.getY() + 0.25D, pos.getZ() + 0.5D + offset.z,
                    0.0D, 0.0D, 0.0D, Block.getStateId(Blocks.SNOW.getDefaultState()));
        }
    }
}
