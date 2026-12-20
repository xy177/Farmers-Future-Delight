package xy177.farmersfuturedelight.common.block;

import xy177.farmersfuturedelight.common.FFDConfig;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.entity.EntitySniffer;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.worldgen.FFDLushCaveBlockProvider;

public final class BlockSnifferEgg extends Block {
    public static final PropertyInteger HATCH = PropertyInteger.create("hatch", 0, 2);
    private static final AxisAlignedBB SHAPE = new AxisAlignedBB(1 / 16.0D, 0, 2 / 16.0D, 15 / 16.0D, 1, 14 / 16.0D);

    public BlockSnifferEgg() {
        super(Material.ROCK);
        setRegistryName(FarmerFutureDelight.MODID, "sniffer_egg");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".sniffer_egg");
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setSoundType(SoundType.METAL);
        setHardness(0.5F);
        setLightOpacity(0);
        setDefaultState(blockState.getBaseState().withProperty(HATCH, 0));
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        if (world.isRemote) return;
        boolean boosted = isBoosted(world, pos);
        if (boosted) {
            ((WorldServer) world).spawnParticle(EnumParticleTypes.VILLAGER_HAPPY,
                    pos.getX() + 0.5D, pos.getY() + 0.6D, pos.getZ() + 0.5D, 10, 0.4D, 0.4D, 0.4D, 0.0D);
        }
        scheduleHatch(world, pos, boosted);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (FFDConfig.snifferMode == FFDConfig.FeatureMode.DISABLED) return;
        if (world.isRemote || state.getBlock() != this) return;
        float pitch = 0.9F + random.nextFloat() * 0.2F;
        int cracks = state.getValue(HATCH);
        if (cracks < 2) {
            world.playSound(null, pos, FFDSounds.SNIFFER_EGG_CRACK, SoundCategory.BLOCKS, 0.7F, pitch);
            if (world.setBlockState(pos, state.withProperty(HATCH, cracks + 1), 2)) {
                scheduleHatch(world, pos, isBoosted(world, pos));
            }
            return;
        }
        world.playSound(null, pos, FFDSounds.SNIFFER_EGG_HATCH, SoundCategory.BLOCKS, 0.7F, pitch);
        world.destroyBlock(pos, false);
        EntitySniffer child = new EntitySniffer(world);
        child.setGrowingAge(EntitySniffer.BABY_AGE);
        child.setLocationAndAngles(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                MathHelper.wrapDegrees(random.nextFloat() * 360.0F), 0.0F);
        world.spawnEntity(child);
    }

    public static boolean isBoosted(World world, BlockPos pos) {
        return FFDLushCaveBlockProvider.get().isMossBlock(world.getBlockState(pos.down()));
    }

    public void scheduleHatch(World world, BlockPos pos, boolean boosted) {
        world.scheduleUpdate(pos, this, (boosted ? 4000 : 8000) + world.rand.nextInt(300));
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return SHAPE;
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
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, HATCH);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(HATCH, Math.min(meta, 2));
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(HATCH);
    }
}
