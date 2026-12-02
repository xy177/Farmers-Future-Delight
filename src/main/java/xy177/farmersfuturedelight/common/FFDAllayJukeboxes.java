package xy177.farmersfuturedelight.common;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.block.BlockJukebox;
import net.minecraft.block.BlockJukebox.TileEntityJukebox;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemRecord;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IWorldEventListener;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.entity.EntityAllay;
import xy177.farmersfuturedelight.common.registry.FFDEntities;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDAllayJukeboxes implements IWorldEventListener {
    public static final double DANCE_RADIUS_SQUARED = 100.0D;
    private static final int PLAY_EVENT_INTERVAL = 20;
    private static final Map<World, FFDAllayJukeboxes> WORLDS = new WeakHashMap<>();
    private static final Map<String, Integer> SONG_LENGTHS = createSongLengths();
    private static final String REMAINING_TICKS = FarmerFutureDelight.MODID + ":jukebox_song_ticks";
    // ItemRecord's public sound getter exists only on the client in 1.12.
    private static final Field RECORD_SOUND = ObfuscationReflectionHelper.findField(ItemRecord.class, "field_185076_b");
    private final WorldServer world;
    private final Map<BlockPos, TileEntityJukebox> playing = new HashMap<>();

    private FFDAllayJukeboxes(WorldServer world) {
        this.world = world;
    }

    private static Map<String, Integer> createSongLengths() {
        Map<String, Integer> lengths = new HashMap<>();
        addLength(lengths, "11", 71);
        addLength(lengths, "13", 178);
        addLength(lengths, "5", 178);
        addLength(lengths, "blocks", 345);
        addLength(lengths, "cat", 185);
        addLength(lengths, "chirp", 185);
        addLength(lengths, "far", 174);
        addLength(lengths, "mall", 197);
        addLength(lengths, "mellohi", 96);
        addLength(lengths, "stal", 150);
        addLength(lengths, "strad", 188);
        addLength(lengths, "wait", 238);
        addLength(lengths, "ward", 251);
        addLength(lengths, "otherside", 195);
        addLength(lengths, "pigstep", 149);
        addLength(lengths, "relic", 218);
        addLength(lengths, "creator", 176);
        addLength(lengths, "creator_music_box", 73);
        addLength(lengths, "lava_chicken", 134);
        addLength(lengths, "flurry", 154);
        addLength(lengths, "bounce", 234);
        addLength(lengths, "precipice", 299);
        addLength(lengths, "tears", 175);
        return Collections.unmodifiableMap(lengths);
    }

    private static void addLength(Map<String, Integer> lengths, String name, int seconds) {
        lengths.put(name, seconds * 20 + 20);
    }

    @SubscribeEvent
    public static void onWorldLoad(WorldEvent.Load event) {
        if (event.getWorld() instanceof WorldServer && FFDEntities.isLocalAllayEnabled()) {
            WorldServer world = (WorldServer) event.getWorld();
            if (!WORLDS.containsKey(world)) {
                FFDAllayJukeboxes listener = new FFDAllayJukeboxes(world);
                WORLDS.put(world, listener);
                world.addEventListener(listener);
            }
        }
    }

    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        FFDAllayJukeboxes listener = WORLDS.remove(event.getWorld());
        if (listener != null) {
            event.getWorld().removeEventListener(listener);
        }
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        FFDAllayJukeboxes listener = WORLDS.get(event.getWorld());
        if (listener != null && !listener.playing.isEmpty()) {
            for (BlockPos position : event.getChunk().getTileEntityMap().keySet()) {
                listener.playing.remove(position);
            }
        }
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        FFDAllayJukeboxes listener = WORLDS.get(event.getWorld());
        if (listener != null) {
            listener.loadChunk(event.getChunk());
        }
    }

    @SubscribeEvent
    public static void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)) {
            return;
        }
        FFDAllayJukeboxes listener = WORLDS.get(event.world);
        if (listener != null && !listener.playing.isEmpty()) {
            listener.tickPlayback();
        }
    }

    public static boolean isPlaying(World world, BlockPos position) {
        FFDAllayJukeboxes listener = WORLDS.get(world);
        return listener != null && listener.playing.containsKey(position);
    }

    private void loadChunk(Chunk chunk) {
        for (TileEntity tile : chunk.getTileEntityMap().values()) {
            if (tile instanceof TileEntityJukebox && tile.getTileData().hasKey(REMAINING_TICKS)
                    && !((TileEntityJukebox) tile).getRecord().isEmpty()) {
                playing.put(tile.getPos().toImmutable(), (TileEntityJukebox) tile);
            }
        }
    }

    private void tickPlayback() {
        Iterator<Map.Entry<BlockPos, TileEntityJukebox>> iterator = playing.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockPos, TileEntityJukebox> entry = iterator.next();
            BlockPos position = entry.getKey();
            TileEntityJukebox jukebox = entry.getValue();
            int ticks = jukebox.getTileData().getInteger(REMAINING_TICKS);
            if (jukebox.isInvalid() || !world.isBlockLoaded(position)) {
                iterator.remove();
                continue;
            }
            if (ticks == 0 || jukebox.getRecord().isEmpty()) {
                iterator.remove();
                clearPlayback(position, jukebox);
                continue;
            }
            if (ticks > 0 ? ticks % PLAY_EVENT_INTERVAL == 0
                    : world.getTotalWorldTime() % PLAY_EVENT_INTERVAL == 0) {
                notifyAllays(position, true);
            }
            if (ticks > 0) {
                jukebox.getTileData().setInteger(REMAINING_TICKS, ticks - 1);
                world.markChunkDirty(position, jukebox);
            }
        }
    }

    private void start(BlockPos position, int itemId) {
        Item item = Item.getItemById(itemId);
        if (!(item instanceof ItemRecord) || !world.isBlockLoaded(position)) {
            return;
        }
        TileEntity tile = world.getTileEntity(position);
        if (!(tile instanceof TileEntityJukebox)) {
            return;
        }
        TileEntityJukebox jukebox = (TileEntityJukebox) tile;
        ItemStack record = jukebox.getRecord();
        if (record.isEmpty() || record.getItem() != item) {
            return;
        }
        ResourceLocation sound;
        try {
            sound = SoundEvent.REGISTRY.getNameForObject((SoundEvent) RECORD_SOUND.get(item));
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException("Cannot read jukebox record sound", exception);
        }
        String path = sound == null ? "" : sound.getResourcePath();
        String name = path.substring(path.lastIndexOf('.') + 1);
        jukebox.getTileData().setInteger(REMAINING_TICKS, SONG_LENGTHS.getOrDefault(name, -1));
        world.markChunkDirty(position, jukebox);
        playing.put(position.toImmutable(), jukebox);
    }

    private void stop(BlockPos position) {
        TileEntityJukebox jukebox = playing.remove(position);
        if (jukebox != null) {
            clearPlayback(position, jukebox);
        }
    }

    private void clearPlayback(BlockPos position, TileEntityJukebox jukebox) {
        jukebox.getTileData().removeTag(REMAINING_TICKS);
        world.markChunkDirty(position, jukebox);
        notifyAllays(position, false);
    }

    private void notifyAllays(BlockPos position, boolean active) {
        AxisAlignedBB bounds = new AxisAlignedBB(position).grow(10.0D);
        for (EntityAllay allay : world.getEntitiesWithinAABB(EntityAllay.class, bounds)) {
            if (allay.getDistanceSqToCenter(position) < DANCE_RADIUS_SQUARED) {
                allay.setJukeboxPlaying(position, active);
            }
        }
    }

    @Override
    public void notifyBlockUpdate(World world, BlockPos position, IBlockState before,
                                  IBlockState after, int flags) {
        if (before.getBlock() == Blocks.JUKEBOX
                && (after.getBlock() != Blocks.JUKEBOX
                || !after.getValue(BlockJukebox.HAS_RECORD))) {
            stop(position);
        }
    }

    @Override
    public void notifyLightSet(BlockPos position) {
    }

    @Override
    public void markBlockRangeForRenderUpdate(int minX, int minY, int minZ,
                                               int maxX, int maxY, int maxZ) {
    }

    @Override
    public void playSoundToAllNearExcept(EntityPlayer player, SoundEvent sound,
                                         SoundCategory category, double positionX, double positionY,
                                         double positionZ, float volume, float pitch) {
    }

    @Override
    public void playRecord(SoundEvent sound, BlockPos position) {
    }

    @Override
    public void spawnParticle(int particle, boolean ignoreRange, double positionX, double positionY,
                              double positionZ, double speedX, double speedY, double speedZ,
                              int... parameters) {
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
        if (type != 1010) {
            return;
        }
        if (data == 0) {
            stop(position);
        } else {
            start(position, data);
        }
    }

    @Override
    public void sendBlockBreakProgress(int breaker, BlockPos position, int progress) {
    }
}
