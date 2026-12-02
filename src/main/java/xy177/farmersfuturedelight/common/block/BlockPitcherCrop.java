package xy177.farmersfuturedelight.common.block;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockDoublePlant.EnumBlockHalf;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.ForgeEventFactory;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.entity.EntityRavager;
import xy177.farmersfuturedelight.common.registry.FFDItems;

public final class BlockPitcherCrop extends BlockCrops {
    public static final PropertyEnum<EnumBlockHalf> HALF = PropertyEnum.create("half", EnumBlockHalf.class);
    private static final PropertyInteger STAGE = PropertyInteger.create("age", 0, 4);
    private static final int TALL_AGE = 3;
    private static final AxisAlignedBB BULB = column(6, -1, 3);
    private static final AxisAlignedBB STEM = column(10, -1, 5);
    private static final AxisAlignedBB[] LOWER_SHAPES = {BULB, column(10, -1, 14), column(10, -1, 16),
            column(10, -1, 16), column(10, -1, 16)};
    private static final AxisAlignedBB[] UPPER_SHAPES = {NULL_AABB, NULL_AABB, NULL_AABB,
            column(10, 0, 11), column(10, 0, 15)};

    public BlockPitcherCrop() {
        setRegistryName(FarmerFutureDelight.MODID, "pitcher_crop");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".pitcher_plant");
        setDefaultState(blockState.getBaseState().withProperty(STAGE, 0).withProperty(HALF, EnumBlockHalf.LOWER));
    }

    static AxisAlignedBB column(int width, int bottom, int top) {
        double inset = (16 - width) / 32.0D;
        return new AxisAlignedBB(inset, bottom / 16.0D, inset, 1 - inset, top / 16.0D, 1 - inset);
    }

    static boolean isHalf(IBlockState state, Block block, EnumBlockHalf half) {
        return state.getBlock() == block && state.getValue(HALF) == half;
    }

    @Override
    protected PropertyInteger getAgeProperty() {
        return STAGE;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, STAGE, HALF);
    }

    @Override
    public int getMaxAge() {
        return 4;
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return withAge(Math.min(meta & 7, getMaxAge())).withProperty(HALF,
                (meta & 8) == 0 ? EnumBlockHalf.LOWER : EnumBlockHalf.UPPER);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return getAge(state) | (state.getValue(HALF) == EnumBlockHalf.UPPER ? 8 : 0);
    }

    @Override
    protected Item getSeed() {
        return FFDItems.PITCHER_POD;
    }

    @Override
    protected Item getCrop() {
        return FFDItems.PITCHER_PLANT;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        AxisAlignedBB shape = (state.getValue(HALF) == EnumBlockHalf.LOWER ? LOWER_SHAPES : UPPER_SHAPES)[getAge(state)];
        return shape == NULL_AABB ? FULL_BLOCK_AABB : shape;
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        if (state.getValue(HALF) == EnumBlockHalf.UPPER) return NULL_AABB;
        return getAge(state) == 0 ? BULB : STEM;
    }

    @Override
    public boolean canBlockStay(World world, BlockPos pos, IBlockState state) {
        if (state.getValue(HALF) == EnumBlockHalf.UPPER) {
            IBlockState below = world.getBlockState(pos.down());
            return isHalf(below, this, EnumBlockHalf.LOWER) && getAge(below) >= TALL_AGE;
        }
        IBlockState soil = world.getBlockState(pos.down());
        return (world.getLight(pos) >= 8 || world.canSeeSky(pos))
                && soil.getBlock().canSustainPlant(soil, world, pos.down(), EnumFacing.UP, this)
                && (getAge(state) < TALL_AGE || isHalf(world.getBlockState(pos.up()), this, EnumBlockHalf.UPPER));
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (state.getValue(HALF) != EnumBlockHalf.LOWER) return;
        if (!canBlockStay(world, pos, state)) {
            world.destroyBlock(pos, true);
            return;
        }
        int age = getAge(state);
        if (!canAdvance(world, pos, age)) return;
        float speed = getGrowthChance(this, world, pos);
        if (ForgeHooks.onCropsGrowPre(world, pos, state, random.nextInt((int) (25.0F / speed) + 1) == 0)
                && advance(world, pos, state)) {
            ForgeHooks.onCropsGrowPost(world, pos, state, world.getBlockState(pos));
        }
    }

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
        if (state.getValue(HALF) == EnumBlockHalf.UPPER) {
            pos = pos.down();
            state = world.getBlockState(pos);
            if (!isHalf(state, this, EnumBlockHalf.LOWER)) return false;
        }
        return canAdvance(world, pos, getAge(state));
    }

    @Override
    public void grow(World world, Random random, BlockPos pos, IBlockState state) {
        if (state.getValue(HALF) == EnumBlockHalf.UPPER) {
            pos = pos.down();
            state = world.getBlockState(pos);
        }
        if (isHalf(state, this, EnumBlockHalf.LOWER) && canAdvance(world, pos, getAge(state))) {
            advance(world, pos, state);
        }
    }

    private boolean canAdvance(World world, BlockPos pos, int age) {
        if (age >= getMaxAge() || pos.getY() + 1 >= world.getHeight()
                || world.getLight(pos) < 8 && !world.canSeeSky(pos)) return false;
        if (age + 1 < TALL_AGE) return true;
        return world.isAirBlock(pos.up()) || isHalf(world.getBlockState(pos.up()), this, EnumBlockHalf.UPPER);
    }

    private boolean advance(World world, BlockPos pos, IBlockState old) {
        int age = getAge(old) + 1;
        IBlockState grown = old.withProperty(STAGE, age);
        if (!world.setBlockState(pos, grown, 2)) return false;
        if (age >= TALL_AGE) {
            world.setBlockState(pos.up(), grown.withProperty(HALF, EnumBlockHalf.UPPER), 3);
        }
        return true;
    }

    @Override
    public void onBlockHarvested(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        if (player.capabilities.isCreativeMode && state.getValue(HALF) == EnumBlockHalf.UPPER
                && isHalf(world.getBlockState(pos.down()), this, EnumBlockHalf.LOWER)) {
            world.setBlockToAir(pos.down());
        }
        super.onBlockHarvested(world, pos, state, player);
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        if (state.getValue(HALF) == EnumBlockHalf.LOWER) {
            drops.add(new ItemStack(isMaxAge(state) ? getCrop() : getSeed()));
        }
    }

    @Override
    public void onEntityCollidedWithBlock(World world, BlockPos pos, IBlockState state, Entity entity) {
        if (!world.isRemote && entity instanceof EntityRavager && ForgeEventFactory.getMobGriefingEvent(world, entity)) {
            world.destroyBlock(pos, true);
        }
    }
}
