package xy177.farmersfuturedelight.common.worldgen;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.block.BlockSculkVein;
import xy177.farmersfuturedelight.common.world.deep.DeepCaves;
import xy177.farmersfuturedelight.common.world.modern.ModernSectionContents;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class SculkVeinSupport {
    private static final int SYNC_WITHOUT_NEIGHBOR_UPDATES = 2 | 16;
    private static final BlockPos LOWEST_SIGNED_POSITION = new BlockPos(0, FFDHeightHooks.MIN_Y, 0);
    private static final Map<World, Set<ChunkPos>> DEFERRED = new WeakHashMap<>();

    private SculkVeinSupport() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onChunkLoad(ChunkEvent.Load event) {
        World world = event.getWorld();
        if (world.isRemote || !FFDHeightHooks.isExtended(world) && !DeepCaves.isDeepCaves(world)) return;

        Chunk chunk = event.getChunk();
        if (FFDHeightHooks.isExtended(world) && FFDHeightHooks.isOutsideBuildHeight(world, LOWEST_SIGNED_POSITION)) {
            DEFERRED.computeIfAbsent(world, ignored -> new HashSet<>()).add(new ChunkPos(chunk.x, chunk.z));
            return;
        }
        validateNeighbors(world, chunk);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.world.isRemote) return;
        Set<ChunkPos> pending = DEFERRED.remove(event.world);
        if (pending == null) return;
        for (ChunkPos position : pending) {
            Chunk chunk = event.world.getChunkProvider().getLoadedChunk(position.x, position.z);
            if (chunk != null) validateNeighbors(event.world, chunk);
        }
    }

    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        if (!event.getWorld().isRemote) DEFERRED.remove(event.getWorld());
    }

    private static void validateNeighbors(World world, Chunk chunk) {
        for (EnumFacing face : EnumFacing.Plane.HORIZONTAL) {
            Chunk neighbor = world.getChunkProvider().getLoadedChunk(chunk.x + face.getFrontOffsetX(),
                    chunk.z + face.getFrontOffsetZ());
            if (neighbor == null) continue;
            validateEdge(chunk, face);
            validateEdge(neighbor, face.getOpposite());
        }
    }

    private static void validateEdge(Chunk chunk, EnumFacing face) {
        World world = chunk.getWorld();
        int boundary = face.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE ? 15 : 0;
        boolean xBoundary = face.getAxis() == EnumFacing.Axis.X;
        int faceBit = BlockSculkVein.bit(face);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (ExtendedBlockStorage section : chunk.getBlockStorageArray()) {
            if (section == null || section.isEmpty() || !ModernSectionContents.mayContain(section,
                    state -> (BlockSculkVein.mask(state) & faceBit) != 0)) continue;
            for (int offset = 0; offset < 16; offset++) {
                int localX = xBoundary ? boundary : offset;
                int localZ = xBoundary ? offset : boundary;
                for (int localY = 0; localY < 16; localY++) {
                    IBlockState state = section.get(localX, localY, localZ);
                    int mask = BlockSculkVein.mask(state);
                    if ((mask & faceBit) == 0) continue;
                    pos.setPos((chunk.x << 4) + localX, section.getYLocation() + localY, (chunk.z << 4) + localZ);
                    if (BlockSculkVein.hasSupport(world, pos, face)) continue;
                    int valid = mask & ~faceBit;
                    BlockPos updatePos = pos.toImmutable();
                    if (valid == 0) {
                        WaterloggedBlockApi.restoreFluid(world, updatePos, state, SYNC_WITHOUT_NEIGHBOR_UPDATES);
                    } else {
                        world.setBlockState(updatePos, BlockSculkVein.stateFor(valid,
                                WaterloggedBlockApi.isWaterlogged(world, updatePos)), SYNC_WITHOUT_NEIGHBOR_UPDATES);
                    }
                }
            }
        }
    }
}
