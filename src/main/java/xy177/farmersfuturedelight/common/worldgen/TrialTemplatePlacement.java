package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAir;
import net.minecraft.block.BlockStone;
import net.minecraft.block.BlockStoneBrick;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldServerMulti;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.template.ITemplateProcessor;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraftforge.event.ForgeEventFactory;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.block.BlockFutureStone;
import xy177.farmersfuturedelight.common.block.BlockWeatheringCopper;
import xy177.farmersfuturedelight.common.fluid.FFDStoredFluidStates;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import java.util.EnumSet;
import java.util.List;

final class TrialTemplatePlacement {
    private static final ThreadLocal<BlockPos.MutableBlockPos> NOTIFY_CURSOR =
            ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);
    private static final EnumFacing[] NEIGHBORS = {
        EnumFacing.WEST, EnumFacing.EAST, EnumFacing.DOWN, EnumFacing.UP, EnumFacing.NORTH, EnumFacing.SOUTH
    };

    private TrialTemplatePlacement() {
    }

    static void place(World world, List<Template.BlockInfo> blocks, BlockPos origin, ITemplateProcessor processor,
                      PlacementSettings settings, int flags) {
        StructureBoundingBox bounds = settings.getBoundingBox();
        Block replaced = settings.getReplacedBlock();
        int size = blocks.size();
        Object[] entries = blocks instanceof ObjectArrayList ? ((ObjectArrayList<?>) blocks).elements() : null;
        BlockPos[] positions = new BlockPos[size];
        BlockPos xAxis = Template.transformedBlockPos(settings, BlockPos.ORIGIN.east());
        BlockPos zAxis = Template.transformedBlockPos(settings, BlockPos.ORIGIN.south());
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < size; i++) {
            Template.BlockInfo original = entries == null ? blocks.get(i) : (Template.BlockInfo) entries[i];
            int x = original.pos.getX(), z = original.pos.getZ();
            cursor.setPos(origin.getX() + xAxis.getX() * x + zAxis.getX() * z, origin.getY() + original.pos.getY(),
                    origin.getZ() + xAxis.getZ() * x + zAxis.getZ() * z);
            if (bounds != null && !bounds.isVecInside(cursor)) continue;
            BlockPos pos = cursor.toImmutable();
            if (original.blockState.getBlock() != replaced) positions[i] = pos;
            Template.BlockInfo selected = processor.processBlock(world, pos, original);
            if (selected == null) continue;
            Block block = selected.blockState.getBlock();
            if (block == replaced || settings.getIgnoreStructureBlock() && block == Blocks.STRUCTURE_BLOCK) continue;
            IBlockState state = selected.blockState.withMirror(settings.getMirror()).withRotation(settings.getRotation());
            NBTTagCompound data = selected.tileentityData;
            if (data != null) {
                TileEntity old = world.getTileEntity(pos);
                if (old != null) {
                    if (old instanceof IInventory) ((IInventory) old).clear();
                    world.setBlockState(pos, Blocks.BARRIER.getDefaultState(), 4);
                }
            }
            if (!world.setBlockState(pos, state, flags) || data == null) continue;
            TileEntity tile = world.getTileEntity(pos);
            if (tile != null) {
                data.setInteger("x", pos.getX());
                data.setInteger("y", pos.getY());
                data.setInteger("z", pos.getZ());
                tile.readFromNBT(data);
                tile.mirror(settings.getMirror());
                tile.rotate(settings.getRotation());
            }
        }
        boolean standard = standardWorld(world);
        for (int i = 0; i < size; i++) {
            BlockPos pos = positions[i];
            if (pos == null) continue;
            Template.BlockInfo original = entries == null ? blocks.get(i) : (Template.BlockInfo) entries[i];
            Block source = original.blockState.getBlock();
            if (standard && interior(pos)) notifyInterior(world, pos, source, cursor);
            else world.notifyNeighborsRespectDebug(pos, source, false);
            if (original.tileentityData != null) {
                TileEntity tile = world.getTileEntity(pos);
                if (tile != null) tile.markDirty();
            }
        }
    }

    static boolean standardWorld(World world) {
        return (world.getClass() == WorldServer.class || world.getClass() == WorldServerMulti.class)
                && world.getChunkProvider().getClass() == ChunkProviderServer.class
                && world.getWorldInfo().getTerrainType() != WorldType.DEBUG_ALL_BLOCK_STATES;
    }

    static void notifyPlaced(World world, BlockPos pos, Block source) {
        if (interior(pos) && standardWorld(world)) notifyInterior(world, pos, source, NOTIFY_CURSOR.get());
        else world.notifyNeighborsRespectDebug(pos, source, false);
    }

    private static boolean interior(BlockPos pos) {
        int x = pos.getX() & 15, y = pos.getY() & 15, z = pos.getZ() & 15;
        return x > 0 && x < 15 && y > 0 && y < 15 && z > 0 && z < 15;
    }

    private static ExtendedBlockStorage loadedSection(World world, BlockPos pos) {
        Chunk chunk = world.getChunkProvider().getLoadedChunk(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null || chunk.getClass() != Chunk.class || !chunk.isLoaded()) return null;
        int slot = FFDHeightHooks.storageIndexForChunk(pos.getY(), chunk);
        ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();
        if (slot < 0 || slot >= sections.length) return null;
        ExtendedBlockStorage section = sections[slot];
        return section != null && section.getClass() == ExtendedBlockStorage.class ? section : null;
    }

    static boolean needsSupportCheck(World world, BlockPos pos, IBlockState replacement) {
        if (!interior(pos)) return true;
        ExtendedBlockStorage section = loadedSection(world, pos);
        if (section == null) return true;
        int x = pos.getX() & 15, y = pos.getY() & 15, z = pos.getZ() & 15;
        if (section.get(x, y, z).equals(replacement)) return false;
        for (EnumFacing face : NEIGHBORS) {
            IBlockState neighbor = section.get(x + face.getFrontOffsetX(), y + face.getFrontOffsetY(),
                    z + face.getFrontOffsetZ());
            if (FFDJigsawPlacement.isAttachment(neighbor)) return true;
        }
        return false;
    }

    static void notifyInterior(World world, BlockPos pos, Block source, BlockPos.MutableBlockPos cursor) {
        if (ForgeEventFactory.onNeighborNotify(world, pos, world.getBlockState(pos),
                EnumSet.allOf(EnumFacing.class), false).isCanceled()) return;
        ExtendedBlockStorage section = loadedSection(world, pos);
        for (EnumFacing face : NEIGHBORS) {
            if (section != null) {
                cursor.setPos(pos.getX() + face.getFrontOffsetX(), pos.getY() + face.getFrontOffsetY(),
                        pos.getZ() + face.getFrontOffsetZ());
                IBlockState state = section.get(cursor.getX() & 15, cursor.getY() & 15, cursor.getZ() & 15);
                if (passive(state) && !FFDStoredFluidStates.has(world, cursor, state)) continue;
                section = null;
            }
            world.neighborChanged(pos.offset(face), source, pos);
        }
    }

    static boolean passive(IBlockState state) {
        if (state.getClass() != BlockStateContainer.StateImplementation.class) return false;
        Class<?> type = state.getBlock().getClass();
        return (type == Block.class || type == BlockAir.class || type == BlockStone.class
                || type == BlockStoneBrick.class || type == BlockFutureStone.class || type == BlockWeatheringCopper.class)
                && !WaterloggedBlockApi.hasUniversalWaterloggedProperty(state);
    }
}
