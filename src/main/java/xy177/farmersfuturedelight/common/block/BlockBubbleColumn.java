package xy177.farmersfuturedelight.common.block;

import com.google.common.base.Optional;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.property.ExtendedBlockState;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.IWaterloggableBlock;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDBubbleColumnEvents;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

import javax.annotation.Nonnull;
import java.util.Random;

public final class BlockBubbleColumn extends Block implements IWaterloggableBlock {
    public static final PropertyBool DRAG = PropertyBool.create("drag");
    private static final PropertyInteger SOURCE_LEVEL = new PropertyInteger(BlockLiquid.LEVEL.getName(), 0, 15) {
        private final IntSet levels = IntSets.singleton(0);

        @Override
        public IntSet getAllowedValues() {
            return levels;
        }

        @Override
        public Optional<Integer> parseValue(@Nonnull String value) {
            Optional<Integer> level = super.parseValue(value);
            return level.isPresent() && level.get() == 0 ? level : Optional.absent();
        }
    };

    public BlockBubbleColumn() {
        super(Material.WATER);
        setRegistryName(FarmerFutureDelight.MODID, "bubble_column");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".bubble_column");
        setHardness(100.0F);
        setResistance(500.0F);
        setDefaultState(blockState.getBaseState().withProperty(DRAG, true));
    }

    public static void refreshFromChange(World world, BlockPos pos) {
        if (world == null || world.isRemote || !FFDItems.isBlockRegistered(FFDBlocks.BUBBLE_COLUMN)
                || !world.isBlockLoaded(pos) || !world.isValid(pos)) {
            return;
        }
        refreshAt(new WorldRefreshAccess(world), pos);
    }

    public static void previewFromChange(RefreshAccess access, BlockPos pos) {
        if (FFDItems.isBlockRegistered(FFDBlocks.BUBBLE_COLUMN) && access.contains(pos)) refreshAt(access, pos);
    }

    private static void refreshAt(RefreshAccess access, BlockPos pos) {
        IBlockState state = access.get(pos);
        if (isActivator(state)) {
            refreshColumn(access, pos.up());
        } else {
            refreshColumn(access, pos);
            refreshColumn(access, pos.up());
        }
    }

    public static void refreshColumn(World world, BlockPos start) {
        if (world == null || world.isRemote) return;
        refreshColumn(new WorldRefreshAccess(world), start);
    }

    private static void refreshColumn(RefreshAccess access, BlockPos start) {
        if (!FFDItems.isBlockRegistered(FFDBlocks.BUBBLE_COLUMN) || !access.contains(start)) return;
        BlockPos below = start.down();
        boolean canReadBelow = access instanceof WorldRefreshAccess
            ? !((WorldRefreshAccess) access).world.isOutsideBuildHeight(below) : access.contains(below);
        Boolean drag = canReadBelow ? directionFromBelow(access.get(below)) : null;
        BlockPos.MutableBlockPos current = new BlockPos.MutableBlockPos(start);
        for (int checked = 0; checked < 1024 && access.contains(current); checked++) {
            IBlockState state = access.get(current);
            if (drag == null) {
                if (state.getBlock() != FFDBlocks.BUBBLE_COLUMN) {
                    break;
                }
                access.set(current, Blocks.WATER.getDefaultState(), 2);
                current.setY(current.getY() + 1);
                continue;
            }
            if (state.getBlock() == FFDBlocks.BUBBLE_COLUMN) {
                if (state.getValue(DRAG) != drag) {
                    access.set(current, state.withProperty(DRAG, drag), 2);
                }
            } else if (isVanillaWaterSource(state)) {
                access.set(current, FFDBlocks.BUBBLE_COLUMN.getDefaultState()
                        .withProperty(DRAG, drag), 2);
            } else {
                break;
            }
            current.setY(current.getY() + 1);
        }
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(DRAG) ? 1 : 0;
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(DRAG, (meta & 1) != 0);
    }

    @Override
    public boolean isWaterloggedState(IBlockState state) {
        return state.getBlock() == this;
    }

    @Override
    public IBlockState setWaterloggedState(IBlockState state, boolean waterlogged) {
        return waterlogged ? state : Blocks.AIR.getDefaultState();
    }

    @Override
    public int getLightOpacity(@Nonnull IBlockState state) {
        return Blocks.WATER.getDefaultState().getLightOpacity();
    }

    @Override
    public int getLightOpacity(@Nonnull IBlockState state, @Nonnull IBlockAccess world, @Nonnull BlockPos pos) {
        return Blocks.WATER.getDefaultState().getLightOpacity(world, pos);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getPackedLightmapCoords(@Nonnull IBlockState state, @Nonnull IBlockAccess world, @Nonnull BlockPos pos) {
        return Blocks.WATER.getDefaultState().getPackedLightmapCoords(world, pos);
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new ExtendedBlockState(this,
            new IProperty<?>[]{DRAG, SOURCE_LEVEL},
                WaterloggedBlockApi.extendedProperties());
    }

    @Override
    public IBlockState getExtendedState(@Nonnull IBlockState state, @Nonnull IBlockAccess world, @Nonnull BlockPos pos) {
        return WaterloggedBlockApi.getExtendedState(state, world, pos);
    }

    @Override
    public void onBlockAdded(World world, @Nonnull BlockPos pos, @Nonnull IBlockState state) {
        if (!world.isRemote) {
            world.scheduleUpdate(pos, this, tickRate(world));
        }
    }

    @Override
    public void neighborChanged(@Nonnull IBlockState state, World world, @Nonnull BlockPos pos,
                                @Nonnull Block blockIn, @Nonnull BlockPos fromPos) {
        if (!world.isRemote) {
            world.scheduleUpdate(pos, this, tickRate(world));
        }
    }

    @Override
    public void updateTick(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull IBlockState state, @Nonnull Random random) {
        refreshColumn(world, pos);
    }

    @Override
    public int tickRate(@Nonnull World world) {
        return 5;
    }

    @Override
    public void onEntityCollidedWithBlock(@Nonnull World world, @Nonnull BlockPos pos, IBlockState state,
                                          @Nonnull Entity entity) {
        boolean drag = state.getValue(DRAG);
        boolean surface = isOpenAbove(world, pos);
        if (entity instanceof EntityBoat && surface) {
            FFDBubbleColumnEvents.touchBoat((EntityBoat) entity, drag);
            return;
        }
        if (surface) {
            entity.motionY = drag ? Math.max(-0.9D, entity.motionY - 0.03D)
                    : Math.min(1.8D, entity.motionY + 0.1D);
            if (world.isRemote) {
                spawnSurfaceParticles(world, pos);
            }
        } else {
            entity.motionY = drag ? Math.max(-0.3D, entity.motionY - 0.03D)
                    : Math.min(0.7D, entity.motionY + 0.06D);
            entity.fallDistance = 0.0F;
        }
    }

    @Override
    public void randomDisplayTick(IBlockState state, @Nonnull World world, BlockPos pos, @Nonnull Random random) {
        double x = pos.getX();
        double y = pos.getY();
        double z = pos.getZ();
        if (state.getValue(DRAG)) {
            FarmerFutureDelight.proxy.spawnBubbleColumnParticle(world,
                    x + 0.5D, y + 0.8D, z, 0.0D, 0.0D, 0.0D, true);
            if (random.nextInt(200) == 0) {
                world.playSound(x, y, z, FFDSounds.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT,
                        SoundCategory.BLOCKS, 0.2F + random.nextFloat() * 0.2F,
                        0.9F + random.nextFloat() * 0.15F, false);
            }
        } else {
            FarmerFutureDelight.proxy.spawnBubbleColumnParticle(world,
                    x + 0.5D, y, z + 0.5D, 0.0D, 0.04D, 0.0D, false);
            FarmerFutureDelight.proxy.spawnBubbleColumnParticle(world,
                    x + random.nextFloat(), y + random.nextFloat(), z + random.nextFloat(),
                    0.0D, 0.04D, 0.0D, false);
            if (random.nextInt(200) == 0) {
                world.playSound(x, y, z, FFDSounds.BUBBLE_COLUMN_UPWARDS_AMBIENT,
                        SoundCategory.BLOCKS, 0.2F + random.nextFloat() * 0.2F,
                        0.9F + random.nextFloat() * 0.15F, false);
            }
        }
    }

    @Override
    public Vec3d modifyAcceleration(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull Entity entity, @Nonnull Vec3d motion) {
        return WaterloggedBlockApi.modifyAcceleration(world, pos, entity, motion);
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBox(@Nonnull IBlockState state, @Nonnull IBlockAccess world,
                                                 @Nonnull BlockPos pos) {
        return NULL_AABB;
    }

    @Override
    public boolean isPassable(@Nonnull IBlockAccess world, @Nonnull BlockPos pos) {
        return true;
    }

    @Override
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.TRANSLUCENT;
    }

    @Override
    public boolean isReplaceable(@Nonnull IBlockAccess world, @Nonnull BlockPos pos) {
        return true;
    }

    @Override
    public boolean canCollideCheck(@Nonnull IBlockState state, boolean hitIfLiquid) {
        return hitIfLiquid;
    }

    @Override
    public boolean isOpaqueCube(@Nonnull IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(@Nonnull IBlockState state) {
        return false;
    }

    @Override
    public EnumBlockRenderType getRenderType(@Nonnull IBlockState state) {
        return EnumBlockRenderType.MODEL;
    }

    @Override
    public boolean canRenderInLayer(@Nonnull IBlockState state, @Nonnull BlockRenderLayer layer) {
        return layer == BlockRenderLayer.TRANSLUCENT;
    }

    @Override
    public int quantityDropped(@Nonnull Random random) {
        return 0;
    }

    @Override
    public Item getItemDropped(@Nonnull IBlockState state, @Nonnull Random random, int fortune) {
        return Item.getItemFromBlock(Blocks.AIR);
    }

    @Override
    public boolean canCreatureSpawn(@Nonnull IBlockState state, @Nonnull IBlockAccess world, @Nonnull BlockPos pos,
                                    @Nonnull EntityLiving.SpawnPlacementType type) {
        return false;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(@Nonnull IBlockAccess world, @Nonnull IBlockState state,
                                            @Nonnull BlockPos pos, @Nonnull EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    public interface RefreshAccess {
        boolean contains(BlockPos pos);

        IBlockState get(BlockPos pos);

        /**
         * The position can be a reused cursor. Copy it if the private page retains it.
         */
        void set(BlockPos pos, IBlockState state, int flags);
    }

    private static final class WorldRefreshAccess implements RefreshAccess {
        final World world;

        WorldRefreshAccess(World world) {
            this.world = world;
        }

        @Override
        public boolean contains(BlockPos pos) {
            return world.isBlockLoaded(pos) && !world.isOutsideBuildHeight(pos);
        }

        @Override
        public IBlockState get(BlockPos pos) {
            return world.getBlockState(pos);
        }

        @Override
        public void set(BlockPos pos, IBlockState state, int flags) {
            world.setBlockState(pos, state, flags);
        }
    }

    public static Boolean directionFromBelow(IBlockState state) {
        if (state.getBlock() == FFDBlocks.BUBBLE_COLUMN) {
            return state.getValue(DRAG);
        }
        if (state.getBlock() == Blocks.SOUL_SAND) {
            return Boolean.FALSE;
        }
        if (state.getBlock() == Blocks.MAGMA) {
            return Boolean.TRUE;
        }
        return null;
    }

    public static boolean isActivator(IBlockState state) {
        return state.getBlock() == Blocks.SOUL_SAND || state.getBlock() == Blocks.MAGMA;
    }

    public static boolean isVanillaWaterSource(IBlockState state) {
        Block block = state.getBlock();
        return (block == Blocks.WATER || block == Blocks.FLOWING_WATER)
                && state.getPropertyKeys().contains(BlockLiquid.LEVEL)
                && state.getValue(BlockLiquid.LEVEL) == 0;
    }

    public static boolean isOpenAbove(World world, BlockPos pos) {
        BlockPos abovePos = pos.up();
        if (world.isOutsideBuildHeight(abovePos)) return true;
        if (!world.isBlockLoaded(abovePos)) return false;
        IBlockState above = world.getBlockState(abovePos);
        return above.getCollisionBoundingBox(world, abovePos) == NULL_AABB
                && !above.getMaterial().isLiquid()
                && !WaterloggedBlockApi.containsWater(above);
    }

    public static void spawnSurfaceParticles(World world, BlockPos pos) {
        for (int i = 0; i < 2; i++) {
            world.spawnParticle(EnumParticleTypes.WATER_SPLASH,
                    pos.getX() + world.rand.nextFloat(), pos.getY() + 1.0D,
                    pos.getZ() + world.rand.nextFloat(), 0.0D, 0.01D, 0.0D);
            world.spawnParticle(EnumParticleTypes.WATER_BUBBLE,
                    pos.getX() + world.rand.nextFloat(), pos.getY() + 1.0D,
                    pos.getZ() + world.rand.nextFloat(), 0.0D, 0.0D, 0.0D);
        }
    }
}
