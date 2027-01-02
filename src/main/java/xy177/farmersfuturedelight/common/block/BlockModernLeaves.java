package xy177.farmersfuturedelight.common.block;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Explosion;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.property.ExtendedBlockState;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.IWaterloggableBlock;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDCreativeTab;

import javax.annotation.Nonnull;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

public class BlockModernLeaves extends BlockLeaves implements IWaterloggableBlock {
    public static final PropertyBool WATERLOGGED = PropertyBool.create("waterlogged");
    public static final int MAX_DISTANCE = 6;
    private static final int[] STICK_DROP_DENOMINATORS = {50, 45, 40, 30, 10};

    private final Supplier<Block> sapling;

    protected BlockModernLeaves(String name, SoundType sound, Supplier<Block> sapling) {
        this.sapling = sapling;
        this.leavesFancy = true;
        setRegistryName(FarmerFutureDelight.MODID, name);
        setUnlocalizedName(FarmerFutureDelight.MODID + "." + name);
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(0.2F);
        setSoundType(sound);
        setDefaultState(blockState.getBaseState()
                .withProperty(DECAYABLE, true)
                .withProperty(CHECK_DECAY, true)
                .withProperty(WATERLOGGED, false));
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        int meta = 0;
        if (!state.getValue(DECAYABLE)) {
            meta |= 1;
        }
        if (!state.getValue(CHECK_DECAY)) {
            meta |= 2;
        }
        if (state.getValue(WATERLOGGED)) {
            meta |= 4;
        }
        return meta;
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState()
                .withProperty(DECAYABLE, (meta & 1) == 0)
                .withProperty(CHECK_DECAY, (meta & 2) == 0)
                .withProperty(WATERLOGGED, (meta & 4) != 0);
    }

    public static boolean hasSupport(World world, BlockPos origin) {
        LongArrayList frontier = new LongArrayList();
        LongOpenHashSet visited = new LongOpenHashSet();
        frontier.add(origin.toLong());
        visited.add(origin.toLong());
        BlockPos.MutableBlockPos adjacent = new BlockPos.MutableBlockPos();
        int head = 0;
        for (int distance = 1; distance <= MAX_DISTANCE && head < frontier.size(); distance++) {
            int end = frontier.size();
            // Appending the next layer may grow the array, but the consumed prefix never changes.
            long[] layer = frontier.elements();
            while (head < end) {
                BlockPos pos = BlockPos.fromLong(layer[head++]);
                for (EnumFacing facing : EnumFacing.VALUES) {
                    adjacent.setPos(pos).move(facing);
                    long cell = adjacent.toLong();
                    if (!visited.add(cell)) continue;
                    IBlockState state = world.getBlockState(adjacent);
                    Block block = state.getBlock();
                    if (block.canSustainLeaves(state, world, adjacent)) return true;
                    if (distance < MAX_DISTANCE && block.isLeaves(state, world, adjacent)) frontier.add(cell);
                }
            }
        }
        return false;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new ExtendedBlockState(this,
            new IProperty<?>[]{
                        DECAYABLE, CHECK_DECAY, WATERLOGGED},
                WaterloggedBlockApi.extendedProperties());
    }

    @Override
    public IBlockState getExtendedState(@Nonnull IBlockState state, @Nonnull IBlockAccess world, @Nonnull BlockPos pos) {
        return WaterloggedBlockApi.getExtendedState(state, world, pos);
    }

    @Override
    public IBlockState getStateForPlacement(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull EnumFacing facing,
                                            float hitX, float hitY, float hitZ, int meta,
                                            @Nonnull EntityLivingBase placer) {
        return getStateFromMeta(meta).withProperty(DECAYABLE, false)
                .withProperty(CHECK_DECAY, false)
                .withProperty(WATERLOGGED, WaterloggedBlockApi.isWaterSource(world, pos));
    }

    @Override
    public boolean isWaterloggedState(IBlockState state) {
        return state.getBlock() == this && state.getValue(WATERLOGGED);
    }

    @Override
    public IBlockState setWaterloggedState(IBlockState state, boolean waterlogged) {
        return state.withProperty(WATERLOGGED, waterlogged);
    }

    @Override
    public Material getMaterial(@Nonnull IBlockState state) {
        return isWaterloggedState(state) ? Material.WATER : super.getMaterial(state);
    }

    @Override
    public void onBlockAdded(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull IBlockState state) {
        super.onBlockAdded(world, pos, state);
        WaterloggedBlockApi.onBlockAdded(world, pos, this);
    }

    @Override
    public void neighborChanged(@Nonnull IBlockState state, @Nonnull World world, @Nonnull BlockPos pos,
                                @Nonnull Block blockIn, @Nonnull BlockPos fromPos) {
        super.neighborChanged(state, world, pos, blockIn, fromPos);
        WaterloggedBlockApi.onNeighborChanged(world, pos, this);
    }

    protected void tickDecay(World world, BlockPos pos, IBlockState state, Random random) {
        super.updateTick(world, pos, state, random);
    }

    protected void checkDecayAfterNeighborChange(World world, BlockPos pos) {
        IBlockState current = world.getBlockState(pos);
        if (!world.isRemote && current.getBlock() == this && current.getValue(DECAYABLE)
                && !current.getValue(CHECK_DECAY)) {
            world.setBlockState(pos, current.withProperty(CHECK_DECAY, true), 4);
        }
    }

    protected void tickDecayWithModernDistance(World world, BlockPos pos, IBlockState state) {
        if (world.isRemote || !state.getValue(DECAYABLE) || !state.getValue(CHECK_DECAY)
                || !world.isAreaLoaded(pos.add(-MAX_DISTANCE, 0, -MAX_DISTANCE),
                        pos.add(MAX_DISTANCE, 0, MAX_DISTANCE))) {
            return;
        }
        if (hasSupport(world, pos)) {
            world.setBlockState(pos, state.withProperty(CHECK_DECAY, false), 4);
        } else {
            dropBlockAsItem(world, pos, state, 0);
            WaterloggedBlockApi.restoreFluid(world, pos, state, 3);
        }
    }

    @Override
    public void updateTick(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull IBlockState state, @Nonnull Random random) {
        tickDecay(world, pos, state, random);
        IBlockState current = world.getBlockState(pos);
        if (isWaterloggedState(current)) {
            WaterloggedBlockApi.updateTick(world, pos, current);
        }
    }

    @Override
    public void onBlockExploded(World world, @Nonnull BlockPos pos,
                                @Nonnull Explosion explosion) {
        IBlockState state = world.getBlockState(pos);
        dropBlockAsItem(world, pos, state, 0);
        super.onBlockExploded(world, pos, explosion);
    }

    @Override
    public BlockPlanks.EnumType getWoodType(int meta) {
        return BlockPlanks.EnumType.OAK;
    }

    @Override
    public Item getItemDropped(@Nonnull IBlockState state, @Nonnull Random random, int fortune) {
        return Item.getItemFromBlock(sapling.get());
    }

    @Override
    protected int getSaplingDropChance(@Nonnull IBlockState state) {
        return 20;
    }

    @Override
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT_MIPPED;
    }

    @Override
    public boolean canRenderInLayer(@Nonnull IBlockState state, @Nonnull BlockRenderLayer layer) {
        return layer == BlockRenderLayer.CUTOUT_MIPPED
                || isWaterloggedState(state) && layer == BlockRenderLayer.TRANSLUCENT;
    }

    @Override
    public Vec3d modifyAcceleration(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull Entity entity, @Nonnull Vec3d motion) {
        return WaterloggedBlockApi.modifyAcceleration(world, pos, entity, motion);
    }

    @Override
    public boolean isOpaqueCube(@Nonnull IBlockState state) {
        return false;
    }

    @Override
    public List<ItemStack> onSheared(@Nonnull ItemStack item, IBlockAccess world, BlockPos pos, int fortune) {
        return Collections.singletonList(new ItemStack(this));
    }

    @Override
    public void getDrops(@Nonnull NonNullList<ItemStack> drops, @Nonnull IBlockAccess world, @Nonnull BlockPos pos,
                         @Nonnull IBlockState state, int fortune) {
        super.getDrops(drops, world, pos, state, fortune);
        Random random = world instanceof World
            ? ((World) world).rand : new Random();
        int denominator = STICK_DROP_DENOMINATORS[Math.min(fortune, STICK_DROP_DENOMINATORS.length - 1)];
        if (random.nextInt(denominator) == 0) {
            drops.add(new ItemStack(Items.STICK, 1 + random.nextInt(2)));
        }
    }
}
