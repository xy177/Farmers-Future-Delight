package xy177.farmersfuturedelight.common.registry;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.Reference2ByteOpenHashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.IWorldEventListener;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.BlockStateContainer;
import net.minecraft.world.chunk.BlockStatePaletteRegistry;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IBlockStatePalette;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDWorkstationIndex implements IWorldEventListener {
    private static final Map<WorldServer, FFDWorkstationIndex> WORLDS = new WeakHashMap<>();
    private final Long2ObjectOpenHashMap<Set<BlockPos>> chunks = new Long2ObjectOpenHashMap<>();
    // A missing identity returns zero. Cache both hits and misses for palette scans.
    private static final Reference2ByteOpenHashMap<IBlockState> MAPPED_STATES = new Reference2ByteOpenHashMap<>();

    private FFDWorkstationIndex() {
    }

    public static Set<BlockPos> getWorkstations(WorldServer world, Chunk chunk) {
        if (!chunk.isPopulated()) return scan(chunk);
        FFDWorkstationIndex index = WORLDS.get(world);
        if (index == null) {
            index = new FFDWorkstationIndex();
            WORLDS.put(world, index);
            world.addEventListener(index);
        }
        long key = ChunkPos.asLong(chunk.x, chunk.z);
        Set<BlockPos> positions = index.chunks.get(key);
        if (positions == null) {
            positions = scan(chunk);
            index.chunks.put(key, positions);
        }
        return positions;
    }

    public static Set<BlockPos> scan(Chunk chunk) {
        Set<BlockPos> positions = new ObjectOpenHashSet<>(0);
        for (ExtendedBlockStorage section : chunk.getBlockStorageArray()) {
            if (section == null || section.isEmpty() || !mayContainWorkstations(section.getData())) continue;
            for (int localY = 0; localY < 16; localY++) {
                for (int localZ = 0; localZ < 16; localZ++) {
                    for (int localX = 0; localX < 16; localX++) {
                        if (isWorkstation(section.get(localX, localY, localZ))) {
                            positions.add(new BlockPos(chunk.x * 16 + localX, section.getYLocation() + localY,
                                    chunk.z * 16 + localZ));
                        }
                    }
                }
            }
        }
        return positions;
    }

    public static boolean mayContainWorkstations(BlockStateContainer states) {
        IBlockStatePalette palette = states.palette;
        if (palette instanceof BlockStatePaletteRegistry) return true;
        for (int index = 0; index < 256; index++) {
            IBlockState state = palette.getBlockState(index);
            if (state == null) return false;
            if (isWorkstation(state)) return true;
        }
        return false;
    }

    public static boolean isWorkstation(IBlockState state) {
        byte cached = MAPPED_STATES.getByte(state);
        if (cached != 0) return cached > 0;
        boolean mapped = FFDProfessionWorkstations.hasMapping(state);
        MAPPED_STATES.put(state, (byte) (mapped ? 1 : -1));
        return mapped;
    }

    @Override
    public void notifyBlockUpdate(World world, BlockPos position, IBlockState before, IBlockState after, int flags) {
        if (before == after || chunks.isEmpty()) return;
        Set<BlockPos> positions = chunks.get(ChunkPos.asLong(position.getX() >> 4, position.getZ() >> 4));
        if (positions == null) return;
        boolean mapped = isWorkstation(after);
        if (mapped == isWorkstation(before)) return;
        if (mapped) positions.add(position.toImmutable());
        else positions.remove(position);
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        FFDWorkstationIndex index = WORLDS.get(event.getWorld());
        if (index != null) index.chunks.remove(ChunkPos.asLong(event.getChunk().x, event.getChunk().z));
    }

    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        FFDWorkstationIndex index = WORLDS.remove(event.getWorld());
        if (index != null) event.getWorld().removeEventListener(index);
    }

    @Override
    public void notifyLightSet(BlockPos position) {
    }

    @Override
    public void markBlockRangeForRenderUpdate(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
    }

    @Override
    public void playSoundToAllNearExcept(EntityPlayer player, SoundEvent sound, SoundCategory category,
                                         double positionX, double positionY, double positionZ,
                                         float volume, float pitch) {
    }

    @Override
    public void playRecord(SoundEvent sound, BlockPos position) {
    }

    @Override
    public void spawnParticle(int particle, boolean ignoreRange, double positionX, double positionY,
                              double positionZ, double speedX, double speedY, double speedZ, int... parameters) {
    }

    @Override
    public void spawnParticle(int particle, boolean ignoreRange, boolean minimiseParticleLevel,
                              double positionX, double positionY, double positionZ, double speedX,
                              double speedY, double speedZ, int... parameters) {
    }

    @Override
    public void onEntityAdded(Entity entity) {
    }

    @Override
    public void onEntityRemoved(Entity entity) {
    }

    @Override
    public void broadcastSound(int sound, BlockPos position, int data) {
    }

    @Override
    public void playEvent(EntityPlayer player, int type, BlockPos position, int data) {
    }

    @Override
    public void sendBlockBreakProgress(int breaker, BlockPos position, int progress) {
    }
}
