package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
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
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge;
import xy177.farmersfuturedelight.common.world.modern.ModernSectionContents;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class SculkVeinSupport {
    private static final int SYNC_WITHOUT_NEIGHBOR_UPDATES = 2 | 16;
    private static final BlockPos LOWEST_SIGNED_POSITION = new BlockPos(0, FFDHeightHooks.MIN_Y, 0);
    private static final Map<World, LongSet> DEFERRED = new WeakHashMap<>();

    private SculkVeinSupport() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onChunkLoad(ChunkEvent.Load event) {
        World world = event.getWorld();
        if (world.isRemote || ModernGenerationBridge.managed(world)) return;
        boolean extended = FFDHeightHooks.isExtended(world);
        if (!extended && !DeepCaves.isDeepCaves(world)) return;

        Chunk chunk = event.getChunk();
        if (extended && FFDHeightHooks.isOutsideBuildHeight(world, LOWEST_SIGNED_POSITION)) {
            DEFERRED.computeIfAbsent(world, ignored -> new LongOpenHashSet()).add(ChunkPos.asLong(chunk.x, chunk.z));
            return;
        }
        validateNeighbors(world, chunk);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.world.isRemote || ModernGenerationBridge.managed(event.world)) return;
        LongSet pending = DEFERRED.remove(event.world);
        if (pending == null) return;
        for (LongIterator it = pending.iterator(); it.hasNext(); ) {
            long position = it.nextLong();
            Chunk chunk = event.world.getChunkProvider().getLoadedChunk((int) position, (int) (position >> 32));
            if (chunk != null) validateNeighbors(event.world, chunk);
        }
    }

    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        if (!event.getWorld().isRemote) DEFERRED.remove(event.getWorld());
    }

    public static void validateNeighbors(World world, Chunk chunk) {
        ExtendedBlockStorage[] absent = new ExtendedBlockStorage[chunk.getBlockStorageArray().length];
        for (EnumFacing face : EnumFacing.Plane.HORIZONTAL) {
            Chunk neighbor = world.getChunkProvider().getLoadedChunk(chunk.x + face.getFrontOffsetX(),
                    chunk.z + face.getFrontOffsetZ());
            if (neighbor == null) continue;
            boolean changed = validateEdge(chunk, face, absent);
            changed |= validateEdge(neighbor, face.getOpposite(), null);
            if (changed) Arrays.fill(absent, null);
        }
    }

    public static void validateEdge(Chunk chunk, EnumFacing face) {
        validateEdge(chunk, face, null);
    }

    private static boolean validateEdge(Chunk chunk, EnumFacing face, ExtendedBlockStorage[] absent) {
        World world = chunk.getWorld();
        int boundary = face.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE ? 15 : 0;
        boolean xBoundary = face.getAxis() == EnumFacing.Axis.X;
        int faceBit = BlockSculkVein.bit(face);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean changed = false;
        EdgeMatcher matcher = new EdgeMatcher(faceBit);
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        for (int i = 0; i < storage.length; i++) {
            ExtendedBlockStorage section = storage[i];
            boolean cacheable = absent != null && i < absent.length && !changed;
            if (section == null || section.isEmpty() || cacheable && absent[i] == section) continue;
            matcher.sawVein = false;
            if (!ModernSectionContents.mayContain(section, matcher)) {
                if (cacheable && !matcher.sawVein) absent[i] = section;
                continue;
            }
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
                    changed = true;
                    if (valid == 0) {
                        WaterloggedBlockApi.restoreFluid(world, updatePos, state, SYNC_WITHOUT_NEIGHBOR_UPDATES);
                    } else {
                        world.setBlockState(updatePos, BlockSculkVein.stateFor(valid,
                                WaterloggedBlockApi.isWaterlogged(world, updatePos)), SYNC_WITHOUT_NEIGHBOR_UPDATES);
                    }
                }
            }
        }
        return changed;
    }

    private static final class EdgeMatcher implements Predicate<IBlockState> {
        private final int faceBit;
        private boolean sawVein;

        private EdgeMatcher(int faceBit) {
            this.faceBit = faceBit;
        }

        @Override
        public boolean test(IBlockState state) {
            if (!(state.getBlock() instanceof BlockSculkVein)) return false;
            sawVein = true;
            return (BlockSculkVein.mask(state) & faceBit) != 0;
        }
    }
}
