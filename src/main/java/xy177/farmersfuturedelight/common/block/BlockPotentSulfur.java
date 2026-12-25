package xy177.farmersfuturedelight.common.block;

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
import net.minecraft.world.WorldServer;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.tile.FFDActiveBlockTicks;
import xy177.farmersfuturedelight.common.tile.FFDActiveBlockTicks.ActivitySink;
import xy177.farmersfuturedelight.common.tile.FFDActiveBlockTicks.SulfurAction;
import xy177.farmersfuturedelight.common.tile.FFDActiveBlockTicks.SulfurSource;
import xy177.farmersfuturedelight.common.tile.TileEntityPotentSulfur;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Locale;
import java.util.Random;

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

    @Nullable
    private static FFDVibrations.Event transitionEvent(SulfurState before, SulfurState after) {
        if (after.launches()) return FFDVibrations.Event.BLOCK_ACTIVATE;
        return before.launches() ? FFDVibrations.Event.BLOCK_DEACTIVATE : null;
    }

    private static void planEmission(BlockPos pos, FFDVibrations.Event event, IBlockState state, ActivitySink sink) {
        sink.emit(event, event.frequency(), FFDVibrations.center(pos), null, state);
    }

    @Override
    public int damageDropped(@Nonnull IBlockState state) {
        return 0;
    }

    @Override
    public IBlockState getStateForPlacement(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull EnumFacing face, float hitX, float hitY,
                                            float hitZ, int meta, @Nonnull EntityLivingBase placer, @Nonnull EnumHand hand) {
        return getDefaultState().withProperty(STATE, applicableState(world, pos, SulfurState.DRY));
    }

    public SulfurState applicableState(IBlockAccess world, BlockPos pos, SulfurState current) {
        return applicableState(world, pos, current, null);
    }

    private SulfurState applicableState(IBlockAccess world, BlockPos pos, SulfurState current,
                                        @Nullable ActivitySink sink) {
        if (sink != null) sink.read(pos.up());
        if (!WaterloggedBlockApi.isWaterSource(world, pos.up())) {
            return SulfurState.DRY;
        }
        if (sink != null) sink.read(pos.down());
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
    public boolean hasTileEntity(@Nonnull IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(@Nonnull World world, @Nonnull IBlockState state) {
        return new TileEntityPotentSulfur();
    }

    @Override
    public void onBlockAdded(World world, @Nonnull BlockPos pos, @Nonnull IBlockState state) {
        if (!world.isRemote && FFDActiveBlockTicks.allowSulfurSource(world, pos, state, SulfurSource.ADDED, null)) {
            refreshAdded(world, pos, state, world.getTotalWorldTime());
        }
    }

    private void refreshAdded(World world, BlockPos pos, IBlockState state, long tick) {
        if (refreshState(world, pos, state, tick) == state.getValue(STATE)
                && state.getValue(STATE).launches()) {
            activate(world, pos, state, tick);
        }
    }

    @Override
    public void neighborChanged(@Nonnull IBlockState state, World world, @Nonnull BlockPos pos, @Nonnull Block block, @Nonnull BlockPos neighbor) {
        if (!world.isRemote && neighbor.getX() == pos.getX() && neighbor.getZ() == pos.getZ()
            && FFDActiveBlockTicks.allowSulfurSource(world, pos, state, SulfurSource.NEIGHBOR, neighbor)) {
            refreshState(world, pos, state);
        }
    }

    public void applySulfurSource(WorldServer world, SulfurAction action) {
        if (action.kind == SulfurSource.ADDED) {
            refreshAdded(world, action.pos, action.state, action.tick);
        } else if (action.kind == SulfurSource.LOAD) {
            TileEntity tile = world.getTileEntity(action.pos);
            if (tile instanceof TileEntityPotentSulfur) {
                ((TileEntityPotentSulfur) tile).startEffects(action.tick);
                refreshState(world, action.pos, action.state, action.tick);
            }
        } else {
            refreshState(world, action.pos, action.state, action.tick);
        }
    }

    public void planSulfurSource(WorldServer world, SulfurAction action, ActivitySink sink) {
        SulfurState current = action.state.getValue(STATE);
        SulfurState next = applicableState(world, action.pos, current, sink);
        if (next != current) {
            if (next == SulfurState.DORMANT) {
                TileEntity tile = world.getTileEntity(action.pos);
                if (tile instanceof TileEntityPotentSulfur) sink.dirty(tile);
            }
            planSulfurState(action.pos, action.state, next, sink);
        } else if (action.kind == SulfurSource.ADDED && current.launches()) {
            planEmission(action.pos, FFDVibrations.Event.BLOCK_ACTIVATE, action.state, sink);
        }
    }

    public SulfurState refreshState(World world, BlockPos pos, IBlockState state) {
        return refreshState(world, pos, state, world.getTotalWorldTime());
    }

    private SulfurState refreshState(World world, BlockPos pos, IBlockState state, long tick) {
        SulfurState current = state.getValue(STATE);
        SulfurState next = applicableState(world, pos, current);
        if (next != current) {
            if (next == SulfurState.DORMANT) {
                TileEntity tile = world.getTileEntity(pos);
                if (tile instanceof TileEntityPotentSulfur) {
                    ((TileEntityPotentSulfur) tile).resetCountdown();
                }
            }
            setSulfurState(world, pos, state, next, tick);
        }
        return next;
    }

    public void setSulfurState(World world, BlockPos pos, IBlockState state, SulfurState next) {
        setSulfurState(world, pos, state, next, world.getTotalWorldTime());
    }

    private void setSulfurState(World world, BlockPos pos, IBlockState state, SulfurState next, long tick) {
        IBlockState updated = state.withProperty(STATE, next);
        if (!world.setBlockState(pos, updated, 3)) {
            return;
        }
        FFDVibrations.Event event = transitionEvent(state.getValue(STATE), next);
        if (event == FFDVibrations.Event.BLOCK_ACTIVATE) {
            activate(world, pos, updated, tick);
        } else if (event != null) {
            FFDVibrations.emitAt(world, event, pos, null, state, tick);
        }
    }

    public void planSulfurState(BlockPos pos, IBlockState state, SulfurState next, ActivitySink sink) {
        IBlockState updated = state.withProperty(STATE, next);
        sink.write(pos, updated, 3);
        FFDVibrations.Event event = transitionEvent(state.getValue(STATE), next);
        if (event != null) planEmission(pos, event, next.launches() ? updated : state, sink);
    }

    public void activate(World world, BlockPos pos, IBlockState state) {
        activate(world, pos, state, world.getTotalWorldTime());
    }

    private void activate(World world, BlockPos pos, IBlockState state, long tick) {
        world.addBlockEvent(pos, this, 0, 0);
        world.playSound(null, pos, state.getValue(STATE) == SulfurState.CONTINUOUS
                ? FFDSounds.GEYSER_CONTINUOUS_START : FFDSounds.GEYSER_ERUPTION_START,
                SoundCategory.BLOCKS, 1.0F, 1.0F);
        FFDVibrations.emitAt(world, FFDVibrations.Event.BLOCK_ACTIVATE, pos, null, state, tick);
    }

    @Override
    public boolean eventReceived(@Nonnull IBlockState state, World world, @Nonnull BlockPos pos, int id, int data) {
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TileEntityPotentSulfur) {
            ((TileEntityPotentSulfur) tile).startEffects();
        }
        return true;
    }

    @Override
    public void randomDisplayTick(IBlockState state, @Nonnull World world, @Nonnull BlockPos pos, @Nonnull Random random) {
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
