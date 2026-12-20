package xy177.farmersfuturedelight.common.block;

import java.util.Locale;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.tile.TileEntityPotentSulfur;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;

public final class BlockPotentSulfur extends BlockFutureStone {
    public enum SulfurState implements IStringSerializable {
        DRY, WET, DORMANT, ERUPTING, CONTINUOUS;

        @Override
        public String getName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public boolean launches() {
            return this == ERUPTING || this == CONTINUOUS;
        }
    }

    public static final PropertyEnum<SulfurState> STATE =
            PropertyEnum.create("potent_sulfur_state", SulfurState.class);
    private static final SulfurState[] STATES = SulfurState.values();

    public BlockPotentSulfur() {
        super("potent_sulfur", 1.5F, 6.0F, FFDSounds.POTENT_SULFUR);
        setMapColor(MapColor.GOLD);
        setDefaultState(blockState.getBaseState().withProperty(STATE, SulfurState.DRY));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, STATE);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(STATE, meta >= 0 && meta < STATES.length ? STATES[meta] : SulfurState.DRY);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(STATE).ordinal();
    }

    @Override
    public int damageDropped(IBlockState state) {
        return 0;
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing face, float hitX, float hitY,
                                            float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
        return getDefaultState().withProperty(STATE, applicableState(world, pos, SulfurState.DRY));
    }

    public SulfurState applicableState(IBlockAccess world, BlockPos pos, SulfurState current) {
        if (!WaterloggedBlockApi.isWaterSource(world, pos.up())) {
            return SulfurState.DRY;
        }
        IBlockState below = world.getBlockState(pos.down());
        Block block = below.getBlock();
        if ((block == Blocks.LAVA || block == Blocks.FLOWING_LAVA)
                && block.getMetaFromState(below) == 0) {
            return SulfurState.CONTINUOUS;
        }
        if (block == Blocks.MAGMA) {
            return current == SulfurState.ERUPTING ? current : SulfurState.DORMANT;
        }
        return SulfurState.WET;
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileEntityPotentSulfur();
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote && refreshState(world, pos, state) == state.getValue(STATE)
                && state.getValue(STATE).launches()) {
            activate(world, pos, state);
        }
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos neighbor) {
        if (!world.isRemote && neighbor.getX() == pos.getX() && neighbor.getZ() == pos.getZ()) {
            refreshState(world, pos, state);
        }
    }

    public SulfurState refreshState(World world, BlockPos pos, IBlockState state) {
        SulfurState current = state.getValue(STATE);
        SulfurState next = applicableState(world, pos, current);
        if (next != current) {
            if (next == SulfurState.DORMANT) {
                TileEntity tile = world.getTileEntity(pos);
                if (tile instanceof TileEntityPotentSulfur) {
                    ((TileEntityPotentSulfur) tile).resetCountdown();
                }
            }
            setSulfurState(world, pos, state, next);
        }
        return next;
    }

    public void setSulfurState(World world, BlockPos pos, IBlockState state, SulfurState next) {
        IBlockState updated = state.withProperty(STATE, next);
        if (!world.setBlockState(pos, updated, 3)) {
            return;
        }
        if (next.launches()) {
            activate(world, pos, updated);
        } else if (state.getValue(STATE).launches()) {
            FFDVibrations.emit(world, FFDVibrations.Event.BLOCK_DEACTIVATE, pos, null, state);
        }
    }

    public void activate(World world, BlockPos pos, IBlockState state) {
        world.addBlockEvent(pos, this, 0, 0);
        world.playSound(null, pos, state.getValue(STATE) == SulfurState.CONTINUOUS
                ? FFDSounds.GEYSER_CONTINUOUS_START : FFDSounds.GEYSER_ERUPTION_START,
                SoundCategory.BLOCKS, 1.0F, 1.0F);
        FFDVibrations.emit(world, FFDVibrations.Event.BLOCK_ACTIVATE, pos, null, state);
    }

    @Override
    public boolean eventReceived(IBlockState state, World world, BlockPos pos, int id, int data) {
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TileEntityPotentSulfur) {
            ((TileEntityPotentSulfur) tile).startEffects();
        }
        return true;
    }

    @Override
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random random) {
        if (state.getValue(STATE) == SulfurState.DRY || !WaterloggedBlockApi.isWaterSource(world, pos.up())) {
            return;
        }
        for (int bubble = 0; bubble < 2; bubble++) {
            FarmerFutureDelight.proxy.spawnSulfurBubble(world, pos.getX() + random.nextFloat(),
                    pos.getY() + 1.0D + random.nextFloat(), pos.getZ() + random.nextFloat());
        }
        if (random.nextInt(10) == 0) {
            world.playSound(pos.getX(), pos.getY(), pos.getZ(), FFDSounds.SULFUR_NOXIOUS_GAS,
                    SoundCategory.AMBIENT, 1.0F, 1.0F, false);
        }
    }
}
