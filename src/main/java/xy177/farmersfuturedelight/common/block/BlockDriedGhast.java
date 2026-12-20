package xy177.farmersfuturedelight.common.block;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Explosion;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.property.ExtendedBlockState;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.IWaterloggableBlock;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.tile.TileEntityDriedGhast;

public final class BlockDriedGhast extends BlockHorizontal implements IWaterloggableBlock {
    public static final PropertyInteger HYDRATION = PropertyInteger.create("hydration", 0, 3);
    private static final AxisAlignedBB SHAPE = new AxisAlignedBB(3 / 16.0, 0, 3 / 16.0,
            13 / 16.0, 10 / 16.0, 13 / 16.0);
    private final boolean wet;

    public BlockDriedGhast(boolean wet) {
        super(Material.ROCK);
        this.wet = wet;
        setRegistryName(FarmerFutureDelight.MODID, wet ? "dried_ghast_waterlogged" : "dried_ghast");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".dried_ghast");
        setHardness(0.5F);
        setResistance(0.5F);
        setSoundType(wet ? FFDSounds.DRIED_GHAST_WET : FFDSounds.DRIED_GHAST);
        setLightOpacity(0);
        setTickRandomly(true);
        if (!wet) setCreativeTab(FFDCreativeTab.INSTANCE);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(HYDRATION, 0));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new ExtendedBlockState(this, new IProperty<?>[] { FACING, HYDRATION },
                WaterloggedBlockApi.extendedProperties());
    }

    @Override
    public IBlockState getExtendedState(IBlockState state, IBlockAccess world, BlockPos pos) {
        return WaterloggedBlockApi.getExtendedState(state, world, pos);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3))
                .withProperty(HYDRATION, (meta >> 2) & 3);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex() | state.getValue(HYDRATION) << 2;
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side,
            float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
        return setWaterloggedState(getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite()),
                WaterloggedBlockApi.isWaterSource(world, pos));
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rotation) {
        return state.withProperty(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirror) {
        return withRotation(state, mirror.toRotation(state.getValue(FACING)));
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return SHAPE;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing side) {
        return BlockFaceShape.UNDEFINED;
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
    public Material getMaterial(IBlockState state) {
        return wet ? Material.WATER : super.getMaterial(state);
    }

    @Override
    public boolean isWaterloggedState(IBlockState state) {
        return wet;
    }

    @Override
    public IBlockState setWaterloggedState(IBlockState state, boolean waterlogged) {
        return (waterlogged ? FFDBlocks.DRIED_GHAST_WATERLOGGED : FFDBlocks.DRIED_GHAST)
                .getStateFromMeta(getMetaFromState(state));
    }

    @Override
    public boolean canRenderInLayer(IBlockState state, BlockRenderLayer layer) {
        return layer == BlockRenderLayer.CUTOUT || wet && layer == BlockRenderLayer.TRANSLUCENT;
    }

    @Override
    public Vec3d modifyAcceleration(World world, BlockPos pos, Entity entity, Vec3d motion) {
        return WaterloggedBlockApi.modifyAcceleration(world, pos, entity, motion);
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        WaterloggedBlockApi.onBlockAdded(world, pos, this);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos source) {
        WaterloggedBlockApi.onNeighborChanged(world, pos, this);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        WaterloggedBlockApi.updateTick(world, pos, state);
    }

    @Override
    public void randomTick(World world, BlockPos pos, IBlockState state, Random random) {
        if ((wet || state.getValue(HYDRATION) > 0) && world.getTileEntity(pos) instanceof TileEntityDriedGhast) {
            ((TileEntityDriedGhast) world.getTileEntity(pos)).scheduleHydration();
        }
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileEntityDriedGhast();
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if (!(world.getBlockState(pos).getBlock() instanceof BlockDriedGhast)) {
            super.breakBlock(world, pos, state);
        }
    }

    @Override
    public Item getItemDropped(IBlockState state, Random random, int fortune) {
        return FFDItems.DRIED_GHAST;
    }

    @Override
    public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
        return new ItemStack(FFDItems.DRIED_GHAST);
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
    @SideOnly(Side.CLIENT)
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random random) {
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.5;
        double z = pos.getZ() + 0.5;
        if (random.nextInt(40) == 0) {
            Block below = world.getBlockState(pos.down()).getBlock();
            if (wet || below == Blocks.SOUL_SAND || below == FFDItems.effectiveBlock(FFDBlocks.SOUL_SOIL)) {
                world.playSound(x, y, z, wet ? FFDSounds.DRIED_GHAST_AMBIENT_WATER : FFDSounds.DRIED_GHAST_AMBIENT,
                        SoundCategory.BLOCKS, 1.0F, 1.0F, false);
            }
        }
        if (random.nextInt(6) != 0) return;
        if (wet) {
            FarmerFutureDelight.proxy.spawnDriedGhastParticle(world, x + (random.nextFloat() * 2 - 1) / 3.0F,
                    y + 0.4, z + (random.nextFloat() * 2 - 1) / 3.0F, true, random.nextFloat());
        } else {
            FarmerFutureDelight.proxy.spawnDriedGhastParticle(world, x, y, z, false, 0.02D);
        }
    }
}
