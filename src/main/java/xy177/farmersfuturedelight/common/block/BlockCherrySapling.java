package xy177.farmersfuturedelight.common.block;

import java.util.Random;

import net.minecraft.block.BlockBush;
import net.minecraft.block.IGrowable;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.event.terraingen.TerrainGen;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.worldgen.BeeNestTreeGeneration;
import xy177.farmersfuturedelight.common.worldgen.FFDLushCaveBlockProvider;
import xy177.farmersfuturedelight.common.worldgen.WorldGenCherryTree;

public final class BlockCherrySapling extends BlockBush implements IGrowable {
    public static final PropertyBool READY = PropertyBool.create("ready");
    private static final AxisAlignedBB SHAPE = new AxisAlignedBB(.1D, 0, .1D, .9D, .8D, .9D);

    public BlockCherrySapling() {
        setRegistryName(FarmerFutureDelight.MODID, "cherry_sapling");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".cherry_sapling");
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(0.0F);
        setSoundType(FFDSounds.BAMBOO_SAPLING);
        setDefaultState(blockState.getBaseState().withProperty(READY, false));
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return SHAPE;
    }

    @Override
    protected boolean canSustainBush(IBlockState state) {
        return super.canSustainBush(state) || FFDLushCaveBlockProvider.get().isMossBlock(state)
                || FFDLushCaveBlockProvider.get().isRootedDirt(state);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        super.updateTick(world, pos, state, random);
        if (!world.isRemote && world.getBlockState(pos) == state
                && world.getLightFromNeighbors(pos.up()) >= 9 && random.nextInt(7) == 0) {
            grow(world, random, pos, state);
        }
    }

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
        return true;
    }

    @Override
    public boolean canUseBonemeal(World world, Random random, BlockPos pos, IBlockState state) {
        return random.nextFloat() < 0.45F;
    }

    @Override
    public void grow(World world, Random random, BlockPos pos, IBlockState state) {
        if (!state.getValue(READY)) {
            world.setBlockState(pos, state.withProperty(READY, true), 4);
        } else if (TerrainGen.saplingGrowTree(world, random, pos)) {
            BeeNestTreeGeneration.generateSapling(WorldGenCherryTree.INSTANCE, world, random, pos);
        }
    }

    @Override
    public boolean canBlockStay(World world, BlockPos pos, IBlockState state) {
        return canSustainBush(world.getBlockState(pos.down())) || super.canBlockStay(world, pos, state);
    }

    public boolean canBlockStay(IBlockAccess area, BlockPos pos, IBlockState state) {
        if (area instanceof World) return canBlockStay((World) area, pos, state);
        BlockPos ground = pos.down();
        IBlockState soil = area.getBlockState(ground);
        return canSustainBush(soil) || state.getBlock() == this
                && soil.getBlock().canSustainPlant(soil, area, ground, net.minecraft.util.EnumFacing.UP, this);
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, READY);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(READY, (meta & 1) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(READY) ? 1 : 0;
    }
}
