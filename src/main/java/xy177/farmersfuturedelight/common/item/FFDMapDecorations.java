package xy177.farmersfuturedelight.common.item;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemMap;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.Packet;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapData;
import net.minecraft.world.storage.MapDecoration;
import xy177.farmersfuturedelight.common.network.FFDNetwork;

public final class FFDMapDecorations {
    private static final String DATA_KEY = "FFDMapDecorations";
    private static final Map<ResourceLocation, ResourceLocation> CUSTOM_ICONS = new ConcurrentHashMap<>();

    private FFDMapDecorations() {
    }

    public static void registerIcon(ResourceLocation decoration, ResourceLocation texture) {
        if ("minecraft".equals(decoration.getResourceDomain())) {
            throw new IllegalArgumentException("Use your mod namespace for map decorations");
        }
        CUSTOM_ICONS.put(decoration, texture);
    }

    public static void addTarget(ItemStack stack, World world, BlockPos position, ResourceLocation decoration) {
        addTarget(stack, world, position, decoration.toString());
    }

    @Nullable
    public static ResourceLocation texture(String decoration) {
        ResourceLocation id = decorationId(decoration);
        return id == null ? null : texture(id);
    }

    @Nullable
    public static ResourceLocation decorationId(String decoration) {
        try {
            return new ResourceLocation(decoration);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    @Nullable
    public static ResourceLocation texture(ResourceLocation id) {
        if (!"minecraft".equals(id.getResourceDomain())) return CUSTOM_ICONS.get(id);
        String asset;
        switch (id.getResourcePath()) {
            case "abandoned_camp":
            case "ancient_city":
            case "trial_chambers":
            case "desert_pyramid":
            case "mineshaft": asset = id.getResourcePath(); break;
            case "ocean_ruin_warm": asset = "warm_ocean_ruins"; break;
            case "village_desert": asset = "desert_village"; break;
            case "village_plains": asset = "plains_village"; break;
            case "village_savanna": asset = "savanna_village"; break;
            case "village_snowy": asset = "snowy_village"; break;
            case "village_taiga": asset = "taiga_village"; break;
            case "jungle_temple": asset = "jungle_temple"; break;
            case "swamp_hut": asset = "swamp_hut"; break;
            default: return null;
        }
        return new ResourceLocation("farmers_future_delight", "textures/map/decorations/" + asset + ".png");
    }

    public static void addTarget(ItemStack stack, World world, BlockPos position, String decoration) {
        MapDecoration.Type fallback = "minecraft:mansion".equals(decoration) ? MapDecoration.Type.MANSION
                : "minecraft:monument".equals(decoration) ? MapDecoration.Type.MONUMENT : MapDecoration.Type.TARGET_X;
        MapData.addTargetDecoration(stack, position, "+", fallback);
        if (texture(decoration) == null) return;
        MapData data = ((ItemMap) stack.getItem()).getMapData(stack, world);
        if (data instanceof FFDMapDecorationData) {
            NBTTagCompound decorations = get(data).copy();
            decorations.setString("+", decoration);
            ((FFDMapDecorationData) data).ffd$setDecorations(decorations);
            data.markDirty();
        }
    }

    public static NBTTagCompound get(MapData data) {
        NBTTagCompound decorations = data instanceof FFDMapDecorationData
                ? ((FFDMapDecorationData) data).ffd$getDecorations() : null;
        return decorations == null ? new NBTTagCompound() : decorations;
    }

    public static boolean isExplorationMap(MapData data) {
        if (get(data).hasKey("+", 8)) return true;
        for (MapDecoration marker : data.mapDecorations.values()) {
            if (marker.getType() == MapDecoration.Type.TARGET_X) return true;
        }
        return false;
    }

    public static void read(MapData data, NBTTagCompound tag) {
        NBTTagCompound decorations = tag.getCompoundTag(DATA_KEY).copy();
        ((FFDMapDecorationData) data).ffd$setDecorations(decorations);
        FFDMapBanners.restore(data, decorations);
    }

    public static NBTTagCompound write(NBTTagCompound tag, MapData data) {
        NBTTagCompound decorations = get(data);
        if (!decorations.hasNoTags()) tag.setTag(DATA_KEY, decorations.copy());
        return tag;
    }

    public static boolean updateTarget(MapData data, World world, String name,
                                    double targetX, double targetZ, double rotation) {
        if (!(data instanceof FFDMapDecorationData)) return false;
        NBTTagCompound decorations = ((FFDMapDecorationData) data).ffd$getDecorations();
        if (decorations == null || !decorations.hasKey(name, 8)) return false;
        ResourceLocation id = decorationId(decorations.getString(name));
        if (id == null || texture(id) == null) return false;
        boolean custom = !"minecraft".equals(id.getResourceDomain());
        int factor = 1 << data.scale;
        float horizontal = (float) (targetX - data.xCenter) / factor;
        float vertical = (float) (targetZ - data.zCenter) / factor;
        if ((custom || !data.unlimitedTracking) && (horizontal < -63.0F || horizontal > 63.0F
                || vertical < -63.0F || vertical > 63.0F)) {
            data.mapDecorations.remove(name);
            return true;
        }
        byte heading;
        if (data.dimension == -1 && world != null) {
            int time = (int) (world.getTotalWorldTime() / 10L);
            heading = (byte) (time * time * 34187121 + time * 121 >> 15 & 15);
        } else {
            rotation += rotation < 0.0D ? -8.0D : 8.0D;
            heading = (byte) (rotation * 16.0D / 360.0D);
        }
        data.mapDecorations.put(name, new MapDecoration(MapDecoration.Type.TARGET_X,
                custom ? iconCoordinate(horizontal) : coordinate(horizontal),
                custom ? iconCoordinate(vertical) : coordinate(vertical), heading));
        return true;
    }

    static byte coordinate(float position) {
        if (position <= -63.0F) return -128;
        if (position >= 63.0F) return 127;
        return iconCoordinate(position);
    }

    public static byte iconCoordinate(float position) {
        return (byte) (position * 2.0F + 0.5D);
    }

    public static Packet<?> sync(@Nullable Packet<?> packet, MapData data, EntityPlayer player) {
        NBTTagCompound decorations = get(data);
        if (packet == null || decorations.hasNoTags() || !(player instanceof EntityPlayerMP)) return packet;
        FFDNetwork.sendMapDecorations((EntityPlayerMP) player, data.mapName,
                icons(visibleMarkers(data, player), decorations));
        return packet;
    }

    public static Collection<MapDecoration> visibleDecorations(MapData data, EntityPlayer player) {
        return visibleMarkers(data, player).values();
    }

    public static Map<String, MapDecoration> visibleMarkers(MapData data, EntityPlayer viewer) {
        Map<String, MapDecoration> result = new LinkedHashMap<>(data.mapDecorations);
        for (EntityPlayer other : viewer.world.playerEntities) {
            if (other == viewer || other.getItemStackFromSlot(EntityEquipmentSlot.HEAD).getItem()
                    != Item.getItemFromBlock(Blocks.PUMPKIN)) continue;
            result.remove(other.getName());
        }
        return result;
    }

    public static NBTTagCompound icons(Map<String, MapDecoration> markers, NBTTagCompound decorations) {
        NBTTagCompound icons = new NBTTagCompound();
        int index = 0;
        for (Map.Entry<String, MapDecoration> entry : markers.entrySet()) {
            String decoration = decorations.getString(entry.getKey());
            if (texture(decoration) != null) icons.setString("icon-" + index, decoration);
            index++;
        }
        FFDMapBanners.writeIcons(markers.values(), decorations, icons);
        return icons;
    }
}
