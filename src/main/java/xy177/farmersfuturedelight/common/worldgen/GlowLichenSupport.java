package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.objects.Reference2ObjectLinkedOpenHashMap;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.block.BlockGlowLichen;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nullable;
import java.util.function.LongPredicate;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class GlowLichenSupport {
    private static final EnumFacing[] HORIZONTAL = EnumFacing.Plane.HORIZONTAL.facings();
    private static final ThreadLocal<Reference2ObjectLinkedOpenHashMap<ExtendedBlockStorage, GlowLichenCandidates>>
            RECENT = ThreadLocal.withInitial(() -> new Reference2ObjectLinkedOpenHashMap<>(64));

    private GlowLichenSupport() {
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        RECENT.remove();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void afterPopulate(PopulateChunkEvent.Post event) {
        if (!FFDHeightHooks.isExtended(event.getWorld())) {
            validatePopulatedRegion(event.getWorld(), event.getChunkX(), event.getChunkZ());
        }
    }

    public static void validatePopulatedRegion(World world, int chunkX, int chunkZ) {
        if (!world.isRemote && world.provider.getDimension() == 0) {
            validateLoadedRegion(world, chunkX, chunkZ, null);
        }
    }

    public static void validateDeepCavesRegion(World world, int chunkX, int chunkZ, LongPredicate isPopulating) {
        validateLoadedRegion(world, chunkX, chunkZ, isPopulating);
    }

    public static void validateLoadedRegion(World world, int chunkX, int chunkZ,
                                             @Nullable LongPredicate isPopulating) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        Reference2ObjectLinkedOpenHashMap<ExtendedBlockStorage, GlowLichenCandidates> recent = RECENT.get();
        GlowLichenCandidates scratch = null;
        Decoration decoration = isPopulating == null ? null : (x, z) -> isDecorated(world, x, z, isPopulating);
        for (int cx = chunkX; cx <= chunkX + 1; cx++) {
            for (int cz = chunkZ; cz <= chunkZ + 1; cz++) {
                Chunk chunk = world.getChunkProvider().getLoadedChunk(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (int slot = 0, slots = chunk.getBlockStorageArray().length; slot < slots; slot++) {
                    ExtendedBlockStorage section = chunk.getBlockStorageArray()[slot];
                    if (section == null) continue;
                    GlowLichenCandidates candidates = recent.remove(section);
                    if (candidates == null) {
                        candidates = scratch == null ? new GlowLichenCandidates() : scratch;
                        scratch = null;
                    }
                    boolean indexed = true;
                    for (int next = 0; section != null && next < 4096; ) {
                        if (indexed) {
                            int candidate = candidates.next(section, next);
                            if (candidate == 4096) break;
                            if (candidate < 0) indexed = false;
                            else next = candidate;
                        }
                        int x = next >>> 8;
                        int z = next >>> 4 & 15;
                        int y = next & 15;
                        next++;
                        IBlockState state = section.get(x, y, z);
                        if (!BlockGlowLichen.isGlowLichen(state)) continue;
                        pos.setPos((cx << 4) + x, section.getYLocation() + y, (cz << 4) + z);
                        int faces = BlockGlowLichen.getFaceMask(state);
                        if (decoration != null) faces = decoratedFaces(pos.getX(), pos.getZ(), faces, decoration);
                        if (decoration == null || faces != 0) {
                            BlockGlowLichen.refreshGeneratedSupport(world, pos, faces, chunk);
                        }
                        section = chunk.getBlockStorageArray()[slot];
                    }
                    if (section != null && candidates.hasPositions()) {
                        recent.putAndMoveToLast(section, candidates);
                        if (recent.size() > 64) scratch = recent.removeFirst();
                    } else {
                        scratch = candidates;
                    }
                }
            }
        }
    }

    static int decoratedFaces(int x, int z, int faces, Decoration decoration) {
        if (!decoration.test(x, z)) return 0;
        int ownerX = (x - 8) >> 4;
        int ownerZ = (z - 8) >> 4;
        for (EnumFacing face : HORIZONTAL) {
            int bit = 1 << face.getIndex();
            if ((faces & bit) == 0) continue;
            int supportX = x + face.getFrontOffsetX();
            int supportZ = z + face.getFrontOffsetZ();
            if (((supportX - 8) >> 4 != ownerX || (supportZ - 8) >> 4 != ownerZ)
                && !decoration.test(supportX, supportZ)) faces &= ~bit;
        }
        return faces;
    }

    interface Decoration {
        boolean test(int blockX, int blockZ);
    }

    public static boolean isDecorated(World world, int blockX, int blockZ, LongPredicate isPopulating) {
        int chunkX = (blockX - 8) >> 4;
        int chunkZ = (blockZ - 8) >> 4;
        Chunk chunk = world.getChunkProvider().getLoadedChunk(chunkX, chunkZ);
        return chunk != null && chunk.isTerrainPopulated()
                && !isPopulating.test(ChunkPos.asLong(chunkX, chunkZ));
    }
}
