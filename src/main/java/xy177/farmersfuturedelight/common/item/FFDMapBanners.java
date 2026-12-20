package xy177.farmersfuturedelight.common.item;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import net.minecraft.block.BlockBanner;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBanner;
import net.minecraft.item.ItemMap;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBanner;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.storage.MapData;
import net.minecraft.world.storage.MapDecoration;
import net.minecraftforge.common.util.Constants.NBT;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDMapBanners {
    public static final String BANNERS_KEY = "Banners";
    private static final int TRACKED_LIMIT = 256;
    private static final int MAX_LABEL_LENGTH = 1024;
    private static final EnumSet<MapDecoration.Type> TRACKED_TYPES = EnumSet.of(MapDecoration.Type.PLAYER,
            MapDecoration.Type.FRAME, MapDecoration.Type.RED_MARKER, MapDecoration.Type.BLUE_MARKER,
            MapDecoration.Type.PLAYER_OFF_MAP, MapDecoration.Type.PLAYER_OFF_LIMITS);
    private final Long2ObjectOpenHashMap<List<Marker>> columns = new Long2ObjectOpenHashMap<>();

    private FFDMapBanners() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onUseMap(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        World world = event.getWorld();
        if (!(stack.getItem() instanceof ItemMap) || event.getEntityPlayer().isSpectator()
                || event.getUseItem() == Event.Result.DENY) {
            return;
        }
        BlockPos pos = event.getPos();
        TileEntity tile = world.getTileEntity(pos);
        if (!(tile instanceof TileEntityBanner) && !(world.getBlockState(pos).getBlock() instanceof BlockBanner)) {
            return;
        }

        EnumActionResult result = EnumActionResult.SUCCESS;
        if (!world.isRemote) {
            MapData data = stack.getItem() == Items.FILLED_MAP
                    ? (MapData) world.loadData(MapData.class, "map_" + stack.getMetadata())
                    : ((ItemMap) stack.getItem()).getMapData(stack, world);
            if (data != null && (!(tile instanceof TileEntityBanner)
                    || !toggle(world, data, pos, (TileEntityBanner) tile))) {
                result = EnumActionResult.FAIL;
            }
        }
        event.setCancellationResult(result);
        event.setCanceled(true);
    }

    public static boolean toggle(World world, MapData data, BlockPos pos, TileEntityBanner banner) {
        if (!(data instanceof FFDMapDecorationData)) {
            return false;
        }
        double scale = 1 << data.scale;
        double mapX = pos.getX() + 0.5D - data.xCenter;
        double mapZ = pos.getZ() + 0.5D - data.zCenter;
        if (Math.abs(mapX) > 63.0D * scale || Math.abs(mapZ) > 63.0D * scale) {
            return false;
        }

        NBTTagCompound decorations = FFDMapDecorations.get(data);
        NBTTagCompound banners = decorations.getCompoundTag(BANNERS_KEY);
        String key = Long.toString(pos.toLong());
        int color = baseColor(banner);
        String name = name(banner);
        if (banners.hasKey(key, NBT.TAG_COMPOUND) && matches(banners.getCompoundTag(key), color, name)) {
            banners.removeTag(key);
            remove(data, pos, key);
        } else {
            if (trackLimitExceeded(data)) {
                return false;
            }
            NBTTagCompound marker = NBTUtil.createPosTag(pos);
            marker.setByte("Color", (byte) color);
            if (!name.isEmpty()) {
                marker.setString("Name", name);
            }
            banners.setTag(key, marker);
            byte heading = 8;
            if (data.dimension == -1) {
                int time = (int) (world.getTotalWorldTime() / 10L);
                heading = (byte) (time * time * 34187121 + time * 121 >> 15 & 15);
            }
            put(data, new Marker(data, pos, key, color, name, 0.5D, heading));
        }

        decorations.setTag(BANNERS_KEY, banners);
        ((FFDMapDecorationData) data).ffd$setDecorations(decorations);
        data.markDirty();
        return true;
    }

    static void restore(MapData data, NBTTagCompound decorations) {
        data.mapDecorations.values().removeIf(marker -> marker instanceof Marker);
        ((FFDMapDecorationData) data).ffd$setBanners(null);
        NBTTagCompound banners = decorations.getCompoundTag(BANNERS_KEY);
        for (String key : banners.getKeySet()) {
            NBTTagCompound marker = banners.getCompoundTag(key);
            BlockPos pos = NBTUtil.getPosFromTag(marker);
            put(data, new Marker(data, pos, key, marker.getByte("Color"), marker.getString("Name"), 0.0D, (byte) 8));
        }
    }

    public static boolean trackLimitExceeded(MapData data) {
        int trackedCount = 0;
        for (MapDecoration decoration : data.mapDecorations.values()) {
            if ((decoration instanceof Marker || TRACKED_TYPES.contains(decoration.getType()))
                    && ++trackedCount > TRACKED_LIMIT) {
                return true;
            }
        }
        return false;
    }

    public static void put(MapData data, Marker marker) {
        FFDMapDecorationData access = (FFDMapDecorationData) data;
        FFDMapBanners banners = access.ffd$getBanners();
        if (banners == null) {
            banners = new FFDMapBanners();
            access.ffd$setBanners(banners);
        }
        long column = ChunkPos.asLong(marker.pos.getX(), marker.pos.getZ());
        List<Marker> markers = banners.columns.get(column);
        if (markers == null) {
            markers = new ArrayList<>(1);
            banners.columns.put(column, markers);
        } else {
            markers.removeIf(previous -> previous.key.equals(marker.key));
        }
        markers.add(marker);
        data.mapDecorations.put(decorationKey(marker.key), marker);
    }

    public static void remove(MapData data, BlockPos pos, String key) {
        data.mapDecorations.remove(decorationKey(key));
        FFDMapBanners banners = ((FFDMapDecorationData) data).ffd$getBanners();
        if (banners != null) {
            long column = ChunkPos.asLong(pos.getX(), pos.getZ());
            List<Marker> markers = banners.columns.get(column);
            if (markers != null) {
                markers.removeIf(marker -> marker.key.equals(key));
                if (markers.isEmpty()) {
                    banners.removeColumn(data, column);
                }
            }
        }
    }

    public static int sampleHeight(Chunk chunk, int localX, int localZ, World world, MapData data) {
        checkSampledColumn(chunk, localX, localZ, world, data);
        return chunk.getHeightValue(localX, localZ);
    }

    public static void checkSampledColumn(Chunk chunk, int localX, int localZ, World world, MapData data) {
        FFDMapBanners banners = ((FFDMapDecorationData) data).ffd$getBanners();
        if (banners != null && !world.isRemote) {
            banners.checkColumn(world, data, (chunk.x << 4) + localX, (chunk.z << 4) + localZ);
        }
    }

    public void checkColumn(World world, MapData data, int worldX, int worldZ) {
        long column = ChunkPos.asLong(worldX, worldZ);
        List<Marker> markers = columns.get(column);
        if (markers == null) {
            return;
        }
        Iterator<Marker> iterator = markers.iterator();
        while (iterator.hasNext()) {
            Marker marker = iterator.next();
            TileEntity tile = world.getTileEntity(marker.pos);
            if (tile instanceof TileEntityBanner) {
                TileEntityBanner banner = (TileEntityBanner) tile;
                if (marker.color == baseColor(banner) && marker.name.equals(name(banner))) {
                    continue;
                }
            }
            iterator.remove();
            data.mapDecorations.remove(decorationKey(marker.key));
            FFDMapDecorations.get(data).getCompoundTag(BANNERS_KEY).removeTag(marker.key);
            data.markDirty();
        }
        if (markers.isEmpty()) {
            removeColumn(data, column);
        }
    }

    public void removeColumn(MapData data, long column) {
        columns.remove(column);
        if (columns.isEmpty()) {
            ((FFDMapDecorationData) data).ffd$setBanners(null);
        }
    }

    static void writeIcons(Iterable<MapDecoration> decorationsOnMap, NBTTagCompound decorations, NBTTagCompound icons) {
        if (!decorations.hasKey(BANNERS_KEY, NBT.TAG_COMPOUND)) {
            return;
        }
        NBTTagList markers = new NBTTagList();
        int index = 0;
        for (MapDecoration decoration : decorationsOnMap) {
            if (decoration instanceof Marker) {
                markers.appendTag(((Marker) decoration).writeIcon(index));
            }
            index++;
        }
        icons.setTag(BANNERS_KEY, markers);
    }

    public static String decorationKey(String key) {
        return "ffd:banner:" + key;
    }

    private static final class Marker extends MapDecoration {
        private final BlockPos pos;
        private final String key;
        private final int color;
        private final String name;

        private Marker(MapData data, BlockPos pos, String key, int color, String name, double anchor, byte heading) {
            super(Type.TARGET_POINT, FFDMapDecorations.coordinate((float) ((pos.getX() + anchor - data.xCenter)
                            / (1 << data.scale))), FFDMapDecorations.coordinate((float) ((pos.getZ() + anchor - data.zCenter)
                            / (1 << data.scale))), heading);
            this.pos = pos.toImmutable();
            this.key = key;
            this.color = color;
            this.name = name;
        }

        public NBTTagCompound writeIcon(int index) {
            NBTTagCompound marker = new NBTTagCompound();
            marker.setInteger("Index", index);
            marker.setByte("X", getX());
            marker.setByte("Y", getY());
            marker.setByte("Color", (byte) color);
            if (!name.isEmpty()) {
                int length = Math.min(name.length(), MAX_LABEL_LENGTH);
                if (length < name.length() && Character.isHighSurrogate(name.charAt(length - 1))) {
                    length--;
                }
                marker.setString("Name", name.substring(0, length));
            }
            return marker;
        }
    }

    public static int baseColor(TileEntityBanner banner) {
        return ItemBanner.getBaseColor(banner.getItem()).getMetadata();
    }

    public static String name(TileEntityBanner banner) {
        return banner.hasCustomName() ? banner.getName() : "";
    }

    public static boolean matches(NBTTagCompound marker, int color, String name) {
        return marker.getByte("Color") == color && marker.getString("Name").equals(name);
    }
}
