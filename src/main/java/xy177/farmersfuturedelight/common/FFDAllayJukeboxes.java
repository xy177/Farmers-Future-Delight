package xy177.farmersfuturedelight.common;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.block.BlockJukebox;
import net.minecraft.block.BlockJukebox.TileEntityJukebox;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemRecord;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IWorldEventListener;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.JukeboxSongs;
import xy177.farmersfuturedelight.common.block.BlockCopperChest;
import xy177.farmersfuturedelight.common.entity.EntityAllay;
import xy177.farmersfuturedelight.common.network.FFDGuiHandler;
import xy177.farmersfuturedelight.common.registry.FFDEntities;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDAllayJukeboxes implements IWorldEventListener {
    public static final double DANCE_RADIUS_SQUARED = 100.0D;
    private static final int PLAY_EVENT_INTERVAL = 20;
    private static final Map<World, FFDAllayJukeboxes> WORLDS = new WeakHashMap<>();
    private static final Map<String, Integer> SONG_LENGTHS = createSongLengths();
    private static final String REMAINING_TICKS = FarmerFutureDelight.MODID + ":jukebox_song_ticks";
    private static final String PLAYLIST_POSITION = FarmerFutureDelight.MODID + ":jukebox_playlist_position";
    private static final ResourceLocation INVENTORY = new ResourceLocation(FarmerFutureDelight.MODID, "jukebox_inventory");
    // ItemRecord's public sound getter exists only on the client in 1.12.
    private static final Field RECORD_SOUND = ObfuscationReflectionHelper.findField(ItemRecord.class, "field_185076_b");
    private final WorldServer world;
    private final Map<BlockPos, TileEntityJukebox> playing = new HashMap<>();
    private final Set<BlockPos> jukeboxes = new HashSet<>();

    private FFDAllayJukeboxes(WorldServer world) {
        this.world = world;
    }

    public static Map<String, Integer> createSongLengths() {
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

    public static void addLength(Map<String, Integer> lengths, String name, int seconds) {
        lengths.put(name, seconds * 20 + JukeboxSongs.END_PADDING_TICKS);
    }

    @SubscribeEvent
    public static void attachInventory(AttachCapabilitiesEvent<TileEntity> event) {
        if (event.getObject() instanceof TileEntityJukebox) {
            event.addCapability(INVENTORY, new JukeboxInventory((TileEntityJukebox) event.getObject()));
        }
    }

    @SubscribeEvent
    public static void onWorldLoad(WorldEvent.Load event) {
        if (event.getWorld() instanceof WorldServer) {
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
        if (listener != null) {
            for (BlockPos position : event.getChunk().getTileEntityMap().keySet()) {
                listener.playing.remove(position);
                listener.jukeboxes.remove(position);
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
        if (listener != null) {
            listener.tickPlayback();
            listener.tickIdleJukeboxes();
        }
    }

    public static boolean isPlaying(World world, BlockPos position) {
        FFDAllayJukeboxes listener = WORLDS.get(world);
        return listener != null && listener.playing.containsKey(position);
    }

    public static int playbackSignal(IBlockAccess world, BlockPos position) {
        TileEntity tile = world.getTileEntity(position);
        return tile instanceof TileEntityJukebox && tile.getTileData().hasKey(REMAINING_TICKS) ? 15 : 0;
    }

    public static TileEntityChest playlistChest(IBlockAccess world, BlockPos position) {
        BlockPos above = position.up();
        net.minecraft.block.Block block = world.getBlockState(above).getBlock();
        if (block != Blocks.CHEST && block != Blocks.TRAPPED_CHEST && !(block instanceof BlockCopperChest)) {
            return null;
        }
        TileEntity tile = world.getTileEntity(above);
        if (!(tile instanceof TileEntityChest)) return null;
        TileEntityChest chest = (TileEntityChest) tile;
        chest.checkForAdjacentChests();
        return chest.adjacentChestXNeg == null && chest.adjacentChestXPos == null
                && chest.adjacentChestZNeg == null && chest.adjacentChestZPos == null ? chest : null;
    }

    public static int getPlaylistPosition(TileEntityJukebox jukebox) {
        return jukebox.getTileData().hasKey(PLAYLIST_POSITION) ? jukebox.getTileData().getInteger(PLAYLIST_POSITION) : -1;
    }

    public static int findNextPlaylistPosition(IInventory chest, int playlistPosition) {
        int size = chest.getSizeInventory();
        int start = Math.max(-1, Math.min(size, playlistPosition));
        for (int offset = 1; offset <= size; offset++) {
            int slot = (start + offset) % size;
            if (chest.getStackInSlot(slot).getItem() instanceof ItemRecord) return slot;
        }
        return -1;
    }

    public static void openChest(EntityPlayer player, IInventory inventory, World world, BlockPos position) {
        if (inventory instanceof TileEntityChest && !((TileEntityChest) inventory).isLocked()
                && !(player.isSpectator() && ((TileEntityChest) inventory).getLootTable() != null)
                && world.getBlockState(position.down()).getBlock() == Blocks.JUKEBOX
                && inventory == playlistChest(world, position.down())) {
            player.openGui(FarmerFutureDelight.instance, FFDGuiHandler.JUKEBOX_PLAYLIST,
                    world, position.getX(), position.getY(), position.getZ());
        } else {
            player.displayGUIChest(inventory);
        }
    }

    public static boolean ejectPlaylistRecord(World world, BlockPos position) {
        if (world.isRemote || playlistChest(world, position) == null) return false;
        TileEntity tile = world.getTileEntity(position);
        if (!(tile instanceof TileEntityJukebox)) return false;
        TileEntityJukebox jukebox = (TileEntityJukebox) tile;
        ItemStack record = jukebox.getRecord();
        if (record.isEmpty()) return false;
        jukebox.setRecord(ItemStack.EMPTY);
        world.playEvent(1010, position, 0);
        EntityItem entity = new EntityItem(world, position.getX() + 0.5D, position.getY() + 2.2D,
                position.getZ() + 0.5D, record.copy());
        entity.setDefaultPickupDelay();
        world.spawnEntity(entity);
        return true;
    }

    public static void trackJukebox(World world, BlockPos position) {
        FFDAllayJukeboxes listener = WORLDS.get(world);
        if (listener != null) listener.jukeboxes.add(position.toImmutable());
    }

    public void loadChunk(Chunk chunk) {
        for (TileEntity tile : chunk.getTileEntityMap().values()) {
            if (!(tile instanceof TileEntityJukebox)) continue;
            BlockPos position = tile.getPos().toImmutable();
            jukeboxes.add(position);
            TileEntityJukebox jukebox = (TileEntityJukebox) tile;
            if (!tile.getTileData().hasKey(REMAINING_TICKS) || jukebox.getRecord().isEmpty()) continue;
            if (tile.getTileData().getInteger(REMAINING_TICKS) == -1) {
                JukeboxSongs.Song song = JukeboxSongs.get(jukebox.getRecord().getItem());
                if (song != null) {
                    tile.getTileData().setInteger(REMAINING_TICKS, song.playbackTicks());
                    chunk.markDirty();
                }
            }
            playing.put(position, jukebox);
        }
    }

    public void tickPlayback() {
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
                if (jukebox.getRecord().isEmpty() || !advancePlaylist(position, jukebox)) {
                    iterator.remove();
                    clearPlayback(position, jukebox);
                }
                continue;
            }
            if (ticks > 0 ? ticks % PLAY_EVENT_INTERVAL == 0
                    : world.getTotalWorldTime() % PLAY_EVENT_INTERVAL == 0) {
                notifyAllays(position, true);
                double note = world.rand.nextInt(4) / 24.0D;
                double height = playlistChest(world, position) != null ? 2.2D : 1.2D;
                world.spawnParticle(EnumParticleTypes.NOTE, position.getX() + 0.5D, position.getY() + height,
                        position.getZ() + 0.5D, 0, note, 0.0D, 0.0D, 1.0D);
            }
            if (ticks > 0) {
                jukebox.getTileData().setInteger(REMAINING_TICKS, ticks - 1);
                world.markChunkDirty(position, jukebox);
            }
        }
    }

    public void tickIdleJukeboxes() {
        Iterator<BlockPos> positions = jukeboxes.iterator();
        while (positions.hasNext()) {
            BlockPos position = positions.next();
            if (!world.isBlockLoaded(position) || world.getBlockState(position).getBlock() != Blocks.JUKEBOX) {
                positions.remove();
                continue;
            }
            if (playing.containsKey(position)) continue;
            TileEntity tile = world.getTileEntity(position);
            if (tile instanceof TileEntityJukebox) advancePlaylist(position, (TileEntityJukebox) tile);
        }
    }

    public boolean advancePlaylist(BlockPos position, TileEntityJukebox jukebox) {
        TileEntityChest chest = playlistChest(world, position);
        if (chest == null) return false;
        ItemStack current = jukebox.getRecord();
        int previous = getPlaylistPosition(jukebox);
        int slot = findNextPlaylistPosition(chest, previous);
        if (slot != previous) {
            jukebox.getTileData().setInteger(PLAYLIST_POSITION, slot);
            world.markChunkDirty(position, jukebox);
        }
        if (slot < 0 && !(current.getItem() instanceof ItemRecord)) return false;

        ItemStack next = current;
        if (slot >= 0) {
            next = chest.getStackInSlot(slot);
            chest.setInventorySlotContents(slot, current);
        }
        playRecord(world, position, next);
        return true;
    }

    public static void playRecord(World world, BlockPos position, ItemStack record) {
        ((BlockJukebox) Blocks.JUKEBOX).insertRecord(world, position, world.getBlockState(position), record);
        world.playEvent(1010, position, Item.getIdFromItem(record.getItem()));
    }

    public void start(BlockPos position, int itemId) {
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
        jukebox.getTileData().setInteger(REMAINING_TICKS, playbackTicks(item));
        world.markChunkDirty(position, jukebox);
        playing.put(position.toImmutable(), jukebox);
        world.notifyNeighborsOfStateChange(position, Blocks.JUKEBOX, false);
        world.updateComparatorOutputLevel(position, Blocks.JUKEBOX);
    }

    private static int playbackTicks(Item item) {
        JukeboxSongs.Song song = JukeboxSongs.get(item);
        if (song != null) return song.playbackTicks();
        ResourceLocation sound;
        try {
            sound = SoundEvent.REGISTRY.getNameForObject((SoundEvent) RECORD_SOUND.get(item));
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException("Cannot read jukebox record sound", exception);
        }
        String path = sound == null ? "" : sound.getResourcePath();
        String name = path.substring(path.lastIndexOf('.') + 1);
        return SONG_LENGTHS.getOrDefault(name, -1);
    }

    public void stop(BlockPos position) {
        TileEntityJukebox jukebox = playing.remove(position);
        if (jukebox != null) {
            clearPlayback(position, jukebox);
        }
    }

    public void clearPlayback(BlockPos position, TileEntityJukebox jukebox) {
        jukebox.getTileData().removeTag(REMAINING_TICKS);
        world.markChunkDirty(position, jukebox);
        notifyAllays(position, false);
        world.notifyNeighborsOfStateChange(position, Blocks.JUKEBOX, false);
        world.updateComparatorOutputLevel(position, Blocks.JUKEBOX);
    }

    public void notifyAllays(BlockPos position, boolean active) {
        if (!FFDEntities.isLocalAllayEnabled()) return;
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

    private static final class JukeboxInventory implements ICapabilityProvider, IItemHandler {
        private final TileEntityJukebox jukebox;

        private JukeboxInventory(TileEntityJukebox jukebox) {
            this.jukebox = jukebox;
        }

        @Override
        public boolean hasCapability(Capability<?> capability, EnumFacing side) {
            return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY;
        }

        @Override
        public <T> T getCapability(Capability<T> capability, EnumFacing side) {
            return hasCapability(capability, side) ? CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(this) : null;
        }

        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot == 0 ? jukebox.getRecord() : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == 0 ? 1 : 0;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot != 0 || !(stack.getItem() instanceof ItemRecord) || !jukebox.getRecord().isEmpty()) return stack;
            World world = jukebox.getWorld();
            if (world == null || world.isRemote || jukebox.isInvalid()) return stack;
            ItemStack remaining = stack.copy();
            ItemStack record = remaining.splitStack(1);
            if (!simulate) playRecord(world, jukebox.getPos(), record);
            return remaining.isEmpty() ? ItemStack.EMPTY : remaining;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            ItemStack record = getStackInSlot(slot);
            World world = jukebox.getWorld();
            if (amount <= 0 || record.isEmpty() || world == null || world.isRemote || jukebox.isInvalid()) {
                return ItemStack.EMPTY;
            }
            ItemStack taken = record.copy();
            taken.setCount(Math.min(amount, record.getCount()));
            if (!simulate) {
                if (taken.getCount() == record.getCount()) {
                    BlockPos position = jukebox.getPos();
                    jukebox.setRecord(ItemStack.EMPTY);
                    world.setBlockState(position, world.getBlockState(position).withProperty(BlockJukebox.HAS_RECORD, false), 2);
                    world.playEvent(1010, position, 0);
                    world.updateComparatorOutputLevel(position, Blocks.JUKEBOX);
                } else {
                    record.shrink(taken.getCount());
                    jukebox.markDirty();
                }
            }
            return taken;
        }
    }
}
