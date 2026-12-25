package xy177.farmersfuturedelight.common.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.IGrowable;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.worldgen.FFDFeature;

public final class BlockPaleMossCarpet extends Block implements IGrowable {
    public static final PropertyBool BOTTOM = PropertyBool.create("bottom");
    public static final PropertyEnum<Edge> NORTH = PropertyEnum.create("north", Edge.class);
    public static final PropertyEnum<Edge> SOUTH = PropertyEnum.create("south", Edge.class);
    public static final PropertyEnum<Edge> WEST = PropertyEnum.create("west", Edge.class);
    public static final PropertyEnum<Edge> EAST = PropertyEnum.create("east", Edge.class);
    private static final AxisAlignedBB FLOOR = new AxisAlignedBB(0, 0, 0, 1, 1.0D / 16.0D, 1);

    public BlockPaleMossCarpet() {
        super(Material.CARPET, MapColor.SILVER);
        setRegistryName(FarmerFutureDelight.MODID, "pale_moss_carpet");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".pale_moss_carpet");
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(0.1F);
        setHarvestLevel("hoe", 0);
        setSoundType(FFDSounds.MOSS_CARPET);
        setDefaultState(blockState.getBaseState().withProperty(BOTTOM, true)
                .withProperty(NORTH, Edge.NONE).withProperty(SOUTH, Edge.NONE)
                .withProperty(WEST, Edge.NONE).withProperty(EAST, Edge.NONE));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, BOTTOM, NORTH, SOUTH, WEST, EAST);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(BOTTOM, (meta & 1) == 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(BOTTOM) ? 0 : 1;
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        boolean bottom = state.getValue(BOTTOM);
        IBlockState above = bottom ? world.getBlockState(pos.up()) : null;
        for (EnumFacing face : EnumFacing.Plane.HORIZONTAL) {
            boolean support = canAttach(world, pos, face);
            if (!bottom) {
                support &= canAttach(world, pos.down(), face);
            }
            Edge edge = !support ? Edge.NONE
                    : !bottom || above.getBlock() == this && !above.getValue(BOTTOM)
                            && canAttach(world, pos.up(), face) ? Edge.TALL : Edge.LOW;
            state = state.withProperty(property(face), edge);
        }
        return state;
    }

    public static boolean canAttach(IBlockAccess world, BlockPos pos, EnumFacing face) {
        BlockPos side = pos.offset(face);
        IBlockState support = world.getBlockState(side);
        return support.getBlockFaceShape(world, side, face.getOpposite()) == BlockFaceShape.SOLID;
    }

    public static PropertyEnum<Edge> property(EnumFacing face) {
        switch (face) {
            case NORTH: return NORTH;
            case SOUTH: return SOUTH;
            case WEST: return WEST;
            default: return EAST;
        }
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return hasGround(world, pos);
    }

    private boolean hasGround(IBlockAccess world, BlockPos pos) {
        return !world.isAirBlock(pos.down()) && world.getBlockState(pos.down()).getBlock() != this;
    }

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state,
                                EntityLivingBase placer, ItemStack stack) {
        if (!world.isRemote) {
            addTopper(world, pos, world.rand, 3, false);
        }
    }

    public void place(World world, BlockPos pos, Random random, int flags) {
        place((IBlockAccess) world, pos, random, flags);
    }

    public void place(FFDFeature.Editor area, BlockPos pos, Random random, int flags) {
        place((IBlockAccess) area, pos, random, flags);
    }

    private void place(IBlockAccess area, BlockPos pos, Random random, int flags) {
        if (area.isAirBlock(pos) && hasGround(area, pos)) {
            BlockPaleMoss.set(area, pos, getDefaultState(), flags);
            addTopper(area, pos, random, flags, false);
        }
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        if (world.isRemote) {
            return;
        }
        IBlockState below = world.getBlockState(pos.down());
        boolean bottom = state.getValue(BOTTOM);
        if (bottom ? world.isAirBlock(pos.down())
                : below.getBlock() != this || !below.getValue(BOTTOM) || !hasFace(world, pos)) {
            world.destroyBlock(pos, bottom);
        } else {
            world.markBlockRangeForRenderUpdate(pos.down(), pos.up());
        }
    }

    public boolean hasFace(World world, BlockPos pos) {
        return hasFace((IBlockAccess) world, pos);
    }

    private boolean hasFace(IBlockAccess area, BlockPos pos) {
        for (EnumFacing side : EnumFacing.Plane.HORIZONTAL) {
            if ((!(area instanceof World) || ((World) area).isBlockLoaded(pos.offset(side)))
                    && canAttach(area, pos, side) && canAttach(area, pos.down(), side)) {
                return true;
            }
        }
        return false;
    }

    public void addTopper(World world, BlockPos pos, Random random, int flags, boolean fertilized) {
        addTopper((IBlockAccess) world, pos, random, flags, fertilized);
    }

    private void addTopper(IBlockAccess area, BlockPos pos, Random random, int flags, boolean fertilized) {
        BlockPos above = pos.up();
        if (area.isAirBlock(above) && hasFace(area, above) && (fertilized || random.nextBoolean())) {
            BlockPaleMoss.set(area, above, getDefaultState().withProperty(BOTTOM, false), flags);
        }
    }

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
        return state.getValue(BOTTOM) && world.isAirBlock(pos.up()) && hasFace(world, pos.up());
    }

    @Override
    public boolean canUseBonemeal(World world, Random random, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random random, BlockPos pos, IBlockState state) {
        if (state.getValue(BOTTOM)) {
            addTopper(world, pos, random, 3, true);
        }
    }

    @Override
    public Item getItemDropped(IBlockState state, Random random, int fortune) {
        return state.getValue(BOTTOM) ? Item.getItemFromBlock(this) : net.minecraft.init.Items.AIR;
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        return state.getValue(BOTTOM);
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        IBlockState actual = getActualState(state, world, pos);
        AxisAlignedBB box = actual.getValue(BOTTOM) ? FLOOR : null;
        for (EnumFacing side : EnumFacing.Plane.HORIZONTAL) {
            Edge edge = actual.getValue(property(side));
            if (edge == Edge.NONE) {
                continue;
            }
            double height = edge == Edge.TALL ? 1.0D : 0.625D;
            AxisAlignedBB wall;
            switch (side) {
                case NORTH: wall = new AxisAlignedBB(0, 0, 0, 1, height, 0.0625D); break;
                case SOUTH: wall = new AxisAlignedBB(0, 0, 0.9375D, 1, height, 1); break;
                case WEST: wall = new AxisAlignedBB(0, 0, 0, 0.0625D, height, 1); break;
                default: wall = new AxisAlignedBB(0.9375D, 0, 0, 1, height, 1); break;
            }
            box = box == null ? wall : box.union(wall);
        }
        return box == null ? FLOOR : box;
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return state.getValue(BOTTOM) ? FLOOR : NULL_AABB;
    }

    @Override
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    public EnumPushReaction getMobilityFlag(IBlockState state) {
        return EnumPushReaction.DESTROY;
    }

    public enum Edge implements IStringSerializable {
        NONE("none"), LOW("low"), TALL("tall");

        private final String name;

        Edge(String name) {
            this.name = name;
        }

        @Override
        public String getName() {
            return name;
        }
    }
}
