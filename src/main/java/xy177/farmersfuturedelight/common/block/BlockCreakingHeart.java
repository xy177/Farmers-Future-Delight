package xy177.farmersfuturedelight.common.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.tile.TileEntityCreakingHeart;

public final class BlockCreakingHeart extends BlockRotatedPillar {
    private static final EnumFacing.AxisDirection[] AXIS_DIRECTIONS = EnumFacing.AxisDirection.values();
    private static final Phase[] PHASES = Phase.values();
    public static final PropertyEnum<Phase> PHASE = PropertyEnum.create("creaking_heart_state", Phase.class);
    public static final PropertyEnum<EnumFacing.Axis> AXIS = BlockRotatedPillar.AXIS;

    public BlockCreakingHeart() {
        super(Material.WOOD, MapColor.ADOBE);
        setRegistryName(FarmerFutureDelight.MODID, "creaking_heart");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".creaking_heart");
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(10.0F);
        setResistance(5.0F);
        setHarvestLevel("axe", 0);
        setSoundType(FFDSounds.CREAKING_HEART);
        setDefaultState(blockState.getBaseState().withProperty(AXIS, EnumFacing.Axis.Y)
                .withProperty(PHASE, Phase.UPROOTED));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, AXIS, PHASE);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        EnumFacing.Axis axis = (meta & 3) == 1 ? EnumFacing.Axis.X
                : (meta & 3) == 2 ? EnumFacing.Axis.Z : EnumFacing.Axis.Y;
        int phase = meta >> 2;
        return getDefaultState().withProperty(AXIS, axis)
                .withProperty(PHASE, phase <= 2 ? PHASES[phase] : Phase.UPROOTED);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        EnumFacing.Axis axis = state.getValue(AXIS);
        return (state.getValue(PHASE).ordinal() << 2)
                | (axis == EnumFacing.Axis.X ? 1 : axis == EnumFacing.Axis.Z ? 2 : 0);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing,
                                            float x, float y, float z, int meta,
                                            EntityLivingBase placer, EnumHand hand) {
        IBlockState state = getDefaultState().withProperty(AXIS, facing.getAxis());
        return state.withProperty(PHASE, getPhase(world, pos, state, false));
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileEntityCreakingHeart();
    }

    public static boolean isPaleLog(IBlockState state) {
        Block block = state.getBlock();
        return block == FFDBlocks.PALE_OAK_LOG || block == FFDBlocks.PALE_OAK_WOOD
                || block == FFDBlocks.STRIPPED_PALE_OAK_LOG || block == FFDBlocks.STRIPPED_PALE_OAK_WOOD;
    }

    public Phase getPhase(World world, BlockPos pos, IBlockState state, boolean hasProtector) {
        EnumFacing.Axis axis = state.getValue(AXIS);
        if (!hasProtector) {
            for (EnumFacing.AxisDirection direction : AXIS_DIRECTIONS) {
                BlockPos side = pos.offset(EnumFacing.getFacingFromAxis(direction, axis));
                if (!world.isBlockLoaded(side)) {
                    return state.getValue(PHASE);
                }
                IBlockState log = world.getBlockState(side);
                if (!isPaleLog(log) || log.getValue(AXIS) != axis) {
                    return Phase.UPROOTED;
                }
            }
        }
        return isNight(world) ? Phase.AWAKE : Phase.DORMANT;
    }

    public static boolean isNight(World world) {
        return world.provider.isSurfaceWorld() && !world.isDaytime();
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block neighbor, BlockPos from) {
        if (!world.isRemote) {
            world.scheduleUpdate(pos, this, 1);
        }
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TileEntityCreakingHeart) {
            ((TileEntityCreakingHeart) tile).updatePhase();
        }
    }

    @Override
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random random) {
        if (state.getValue(PHASE) == Phase.UPROOTED || !isNight(world) || random.nextInt(16) != 0) {
            return;
        }
        for (EnumFacing side : EnumFacing.VALUES) {
            if (!isPaleLog(world.getBlockState(pos.offset(side)))) {
                return;
            }
        }
        world.playSound(pos.getX(), pos.getY(), pos.getZ(), FFDSounds.CREAKING_HEART_IDLE,
                SoundCategory.BLOCKS, 1.0F, 1.0F, false);
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote) {
            TileEntity tile = world.getTileEntity(pos);
            if (tile instanceof TileEntityCreakingHeart) {
                ((TileEntityCreakingHeart) tile).removeProtector(true);
            }
        }
        super.breakBlock(world, pos, state);
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);
        return tile instanceof TileEntityCreakingHeart ? ((TileEntityCreakingHeart) tile).getSignal() : 0;
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        return true;
    }

    @Override
    public Item getItemDropped(IBlockState state, Random random, int fortune) {
        return FFDItems.RESIN_CLUMP;
    }

    @Override
    public int quantityDropped(IBlockState state, int fortune, Random random) {
        return Math.min(9, 1 + random.nextInt(3) + random.nextInt(fortune + 1));
    }

    @Override
    public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
        return new ItemStack(this);
    }

    public enum Phase implements IStringSerializable {
        UPROOTED, DORMANT, AWAKE;

        @Override
        public String getName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }
}
