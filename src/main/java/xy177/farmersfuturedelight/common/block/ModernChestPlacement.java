package xy177.farmersfuturedelight.common.block;

import java.util.function.BiConsumer;

import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.Mirror;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;

public final class ModernChestPlacement {
    public enum Type implements IStringSerializable {
        LEGACY("legacy"), SINGLE("single"), LEFT("left"), RIGHT("right");

        private final String name;

        Type(String name) {
            this.name = name;
        }

        @Override
        public String getName() {
            return name;
        }

        Type opposite() {
            return this == LEFT ? RIGHT : LEFT;
        }
    }

    public static final PropertyEnum<Type> TYPE = PropertyEnum.create("type", Type.class);
    private static final Type[] TYPES = Type.values();
    private static final int[] LEGACY_WET_METAS = {0, 1, 6, 7};

    private ModernChestPlacement() {}

    public static boolean manages(Block block) {
        return (block.getClass() == BlockChest.class || block instanceof BlockCopperChest)
                && manages(block.getDefaultState());
    }

    public static BlockStateContainer createStateContainer(BlockStateContainer original, BlockChest block) {
        return block.getClass() == BlockChest.class && original.getProperty(TYPE.getName()) == null
                ? new BlockStateContainer(block, BlockChest.FACING, TYPE) : original;
    }

    public static void registerStateAliases(Block block, Block carrier, BiConsumer<IBlockState, Integer> register) {
        registerStateAliases(block, carrier,
                (state, id, meta) -> register.accept(state, WaterloggedBlockApi.getAliasStateId(id, meta)));
    }

    @FunctionalInterface
    public interface StateAliasRegistrar {
        void accept(IBlockState state, int blockId, int meta);
    }

    public static void registerStateAliases(Block block, Block carrier, StateAliasRegistrar register) {
        if (block instanceof BlockCopperChest) {
            registerCopperStateAliases((BlockCopperChest) block, carrier, register);
            return;
        }
        int blockId = Block.getIdFromBlock(block);
        int carrierId = Block.getIdFromBlock(carrier);
        IBlockState defaultState = block.getDefaultState();
        if (!manages(defaultState)) return;
        boolean waterlogging = WaterloggedBlockApi.hasUniversalWaterloggedProperty(defaultState);
        for (EnumFacing facing : EnumFacing.HORIZONTALS) {
            IBlockState legacy = defaultState.withProperty(BlockChest.FACING, facing).withProperty(TYPE, Type.LEGACY);
            int wetMeta = LEGACY_WET_METAS[facing.getIndex() - 2];
            register.accept(withWater(legacy, waterlogging), blockId, wetMeta);
            if (!waterlogging) register.accept(legacy, blockId, facing.getIndex());
            int direction = facing.getHorizontalIndex();
            for (int index = 1; index < TYPES.length; index++) {
                IBlockState dry = legacy.withProperty(TYPE, TYPES[index]);
                int wetCarrierMeta = (index << 2) | direction;
                register.accept(withWater(dry, waterlogging), carrierId, wetCarrierMeta);
                if (index == Type.SINGLE.ordinal()) {
                    register.accept(dry, carrierId, direction);
                } else if (!waterlogging) {
                    register.accept(dry, blockId, block.getMetaFromState(dry));
                }
            }
        }
    }

    public static void registerCopperStateAliases(BlockCopperChest block, Block carrier,
                                                   BiConsumer<IBlockState, Integer> register) {
        registerCopperStateAliases(block, carrier,
                (state, id, meta) -> register.accept(state, WaterloggedBlockApi.getAliasStateId(id, meta)));
    }

    public static void registerCopperStateAliases(BlockCopperChest block, Block carrier,
                                                   StateAliasRegistrar register) {
        int blockId = Block.getIdFromBlock(block);
        int carrierId = Block.getIdFromBlock(carrier);
        for (EnumFacing facing : EnumFacing.HORIZONTALS) {
            IBlockState base = block.getDefaultState().withProperty(BlockChest.FACING, facing);
            for (boolean wet : new boolean[]{false, true}) {
                IBlockState state = block.setWaterloggedState(base, wet);
                int singleMeta = LEGACY_WET_METAS[facing.getHorizontalIndex()] | (wet ? 8 : 0);
                int pairMeta = facing.getHorizontalIndex() | (wet ? 4 : 0);
                register.accept(state, blockId, facing.getIndex() | (wet ? 8 : 0));
                register.accept(state.withProperty(TYPE, Type.SINGLE), blockId, singleMeta);
                register.accept(state.withProperty(TYPE, Type.LEFT), carrierId, pairMeta);
                register.accept(state.withProperty(TYPE, Type.RIGHT), carrierId, pairMeta | 8);
            }
        }
    }

    static IBlockState decodeCopper(IBlockState state, int meta) {
        int dryMeta = meta & 7;
        for (int direction = 0; direction < LEGACY_WET_METAS.length; direction++) {
            if (LEGACY_WET_METAS[direction] == dryMeta) {
                return state.withProperty(TYPE, Type.SINGLE)
                        .withProperty(BlockChest.FACING, EnumFacing.getHorizontal(direction));
            }
        }
        return state;
    }

    static int encodeCopper(IBlockState state, int water) {
        EnumFacing facing = state.getValue(BlockChest.FACING);
        return (state.getValue(TYPE) == Type.SINGLE ? LEGACY_WET_METAS[facing.getHorizontalIndex()]
                : facing.getIndex()) | water;
    }

    public static IBlockState withWater(IBlockState state, boolean waterlogging) {
        return waterlogging ? state.withProperty(WaterloggedBlockApi.UNIVERSAL_WATERLOGGED, true) : state;
    }

    public static IBlockState decode(IBlockState state, int meta) {
        if (!manages(state) || state.getBlock() instanceof BlockCopperChest) return state;
        int index = meta & 15;
        if (index >= 2 && index <= 5) return state;
        int packed = index < 2 ? index : index - 4;
        return state.withProperty(TYPE, TYPES[1 + (packed >> 2)])
                .withProperty(BlockChest.FACING, EnumFacing.getHorizontal(packed & 3));
    }

    public static int encode(int meta, IBlockState state) {
        if (!manages(state) || state.getBlock() instanceof BlockCopperChest || state.getValue(TYPE) == Type.LEGACY) return meta;
        int packed = ((state.getValue(TYPE).ordinal() - 1) << 2)
                | state.getValue(BlockChest.FACING).getHorizontalIndex();
        return packed < 2 ? packed : packed + 4;
    }

    public static boolean canPlace(boolean original, BlockChest block) {
        return original || manages(block.getDefaultState());
    }

    public static IBlockState place(IBlockState state, World world, BlockPos pos, EnumFacing face, EntityLivingBase placer) {
        if (!manages(state)) return state;
        EnumFacing facing = placer.getHorizontalFacing().getOpposite();
        Type type = Type.SINGLE;
        if (placer.isSneaking()) {
            if (face.getAxis().isHorizontal()) {
                EnumFacing neighbor = candidateFacing(world, pos.offset(face.getOpposite()), state.getBlock());
                if (neighbor != null && neighbor.getAxis() != face.getAxis()) {
                    facing = neighbor;
                    type = facing.rotateY() == face.getOpposite() ? Type.LEFT : Type.RIGHT;
                }
            }
        } else if (candidateFacing(world, pos.offset(facing.rotateY()), state.getBlock()) == facing) {
            type = Type.LEFT;
        } else if (candidateFacing(world, pos.offset(facing.rotateYCCW()), state.getBlock()) == facing) {
            type = Type.RIGHT;
        }
        return state.withProperty(BlockChest.FACING, facing).withProperty(TYPE, type);
    }

    public static EnumFacing candidateFacing(IBlockAccess world, BlockPos pos, Block block) {
        IBlockState state = world.getBlockState(pos);
        if (!sameChestGroup(block, state.getBlock())) return null;
        Type type = state.getValue(TYPE);
        return type == Type.SINGLE || type == Type.LEGACY && connection(world, pos, state) == null
                ? state.getValue(BlockChest.FACING) : null;
    }

    public static boolean sameChestGroup(Block block, Block other) {
        return block == other || block instanceof BlockCopperChest && other instanceof BlockCopperChest;
    }

    public static boolean onAdded(World world, BlockPos pos, IBlockState state) {
        if (!manages(state)) return false;
        Type type = state.getValue(TYPE);
        if (type == Type.LEGACY) {
            for (EnumFacing direction : EnumFacing.HORIZONTALS) {
                IBlockState neighbor = world.getBlockState(pos.offset(direction));
                if (neighbor.getBlock() == state.getBlock() && neighbor.getValue(TYPE) != Type.LEGACY) return true;
            }
            return false;
        }
        if (!world.isRemote && type != Type.SINGLE) {
            EnumFacing facing = state.getValue(BlockChest.FACING);
            BlockPos neighborPos = pos.offset(connectedSide(state));
            if (candidateFacing(world, neighborPos, state.getBlock()) == facing) {
                IBlockState neighbor = world.getBlockState(neighborPos);
                world.setBlockState(neighborPos, neighbor.withProperty(TYPE, type.opposite()), 3);
            }
        }
        return true;
    }

    public static boolean onPlaced(World world, BlockPos pos, IBlockState state, ItemStack stack) {
        if (!manages(state) || state.getValue(TYPE) == Type.LEGACY) return false;
        if (stack.hasDisplayName()) {
            TileEntity tile = world.getTileEntity(pos);
            if (tile instanceof TileEntityChest) ((TileEntityChest) tile).setCustomName(stack.getDisplayName());
        }
        return true;
    }

    public static void neighborChanged(IBlockState state, World world, BlockPos pos, BlockPos from) {
        if (world.isRemote || !manages(state)) return;
        EnumFacing side = connectedSide(state);
        if (side != null && pos.offset(side).equals(from) && connection(world, pos, state) == null) {
            world.setBlockState(pos, state.withProperty(TYPE, Type.SINGLE), 3);
        }
    }

    public static boolean isDouble(boolean original, World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        return manages(state) ? connection(world, pos, state) != null : original;
    }

    public static AxisAlignedBB bounds(IBlockState state, IBlockAccess world, BlockPos pos) {
        if (!manages(state)) return null;
        EnumFacing side = connection(world, pos, state);
        return new AxisAlignedBB(side == EnumFacing.WEST ? 0 : 0.0625D, 0,
                side == EnumFacing.NORTH ? 0 : 0.0625D,
                side == EnumFacing.EAST ? 1 : 0.9375D, 0.875D,
                side == EnumFacing.SOUTH ? 1 : 0.9375D);
    }

    public static Block inventoryNeighbor(Block neighbor, World world, BlockPos pos, BlockPos neighborPos) {
        IBlockState state = world.getBlockState(pos);
        return manages(state) && !isConnected(world, pos, state, neighborPos) ? Blocks.AIR : neighbor;
    }

    public static boolean allowsAdjacency(TileEntityChest chest, BlockPos neighborPos) {
        World world = chest.getWorld();
        BlockPos pos = chest.getPos();
        IBlockState state = world.getBlockState(pos);
        IBlockState neighbor = world.getBlockState(neighborPos);
        return !manages(state) && !manages(neighbor) || isConnected(world, pos, state, neighborPos);
    }

    public static void clearRemovedChestAdjacency(TileEntityChest removed) {
        World world = removed.getWorld();
        if (world == null || !world.isRemote) return;
        for (EnumFacing side : EnumFacing.HORIZONTALS) {
            BlockPos pos = removed.getPos().offset(side);
            Chunk chunk = world.getChunkProvider().getLoadedChunk(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) continue;
            TileEntity tile = chunk.getTileEntity(pos, Chunk.EnumCreateEntityType.CHECK);
            if (!(tile instanceof TileEntityChest)) continue;
            TileEntityChest chest = (TileEntityChest) tile;
            if (chest.adjacentChestXNeg == removed) chest.adjacentChestXNeg = null;
            else if (chest.adjacentChestXPos == removed) chest.adjacentChestXPos = null;
            else if (chest.adjacentChestZNeg == removed) chest.adjacentChestZNeg = null;
            else if (chest.adjacentChestZPos == removed) chest.adjacentChestZPos = null;
            else continue;
            chest.updateContainingBlockInfo();
        }
    }

    public static int renderFacing(int original, TileEntityChest chest) {
        IBlockState state = chest.getWorld().getBlockState(chest.getPos());
        return manages(state) ? state.getValue(BlockChest.FACING).getIndex() : original;
    }

    public static IBlockState mirror(IBlockState mirrored, IBlockState original, Mirror mirror) {
        if (!manages(original) || mirror == Mirror.NONE || connectedSide(original) == null) return mirrored;
        return mirrored.withProperty(TYPE, original.getValue(TYPE).opposite());
    }

    public static boolean isConnected(IBlockAccess world, BlockPos pos, IBlockState state, BlockPos neighbor) {
        EnumFacing side = connection(world, pos, state);
        return side != null && pos.offset(side).equals(neighbor);
    }

    static EnumFacing connection(IBlockAccess world, BlockPos pos, IBlockState state) {
        if (!manages(state)) return null;
        if (state.getValue(TYPE) == Type.LEGACY) {
            for (EnumFacing side : EnumFacing.HORIZONTALS) {
                IBlockState neighbor = world.getBlockState(pos.offset(side));
                if (neighbor.getBlock() == state.getBlock() && neighbor.getValue(TYPE) == Type.LEGACY) return side;
            }
            return null;
        }
        EnumFacing side = connectedSide(state);
        if (side == null) return null;
        IBlockState neighbor = world.getBlockState(pos.offset(side));
        return sameChestGroup(state.getBlock(), neighbor.getBlock()) && connectedSide(neighbor) == side.getOpposite()
                && neighbor.getValue(BlockChest.FACING) == state.getValue(BlockChest.FACING) ? side : null;
    }

    public static EnumFacing connectedSide(IBlockState state) {
        Type type = state.getValue(TYPE);
        EnumFacing facing = state.getValue(BlockChest.FACING);
        if (type == Type.LEFT) return facing.rotateY();
        if (type == Type.RIGHT) return facing.rotateYCCW();
        return null;
    }

    public static boolean manages(IBlockState state) {
        return state.getPropertyKeys().contains(TYPE);
    }
}
