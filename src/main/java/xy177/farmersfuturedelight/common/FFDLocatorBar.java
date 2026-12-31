package xy177.farmersfuturedelight.common;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemSkull;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.network.FFDNetwork;
import xy177.farmersfuturedelight.common.network.PacketLocatorBar;
import xy177.farmersfuturedelight.common.network.PacketLocatorBar.Marker;
import xy177.farmersfuturedelight.common.registry.FFDItems;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDLocatorBar {
    private static final double MAX_RANGE = 60_000_000.0D;
    private static final float AZIMUTH_RANGE = 332.0F;
    private static final int[] TEAM_COLORS = {
        0x303030, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
        0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
    };
    private static final Map<EntityPlayerMP, Tracking> TRACKED = new WeakHashMap<>();

    private FFDLocatorBar() {
    }

    @SubscribeEvent
    public static void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.side != Side.SERVER || event.phase != TickEvent.Phase.END) return;
        WorldServer world = (WorldServer) event.world;
        if (world.playerEntities.isEmpty()) return;
        boolean enabled = FFDConfig.playerLocatorBar
                && world.getGameRules().getBoolean(FFDPortingGameRules.LOCATOR_BAR);
        if (!enabled && TRACKED.isEmpty()) return;
        List<EntityPlayerMP> players = new ArrayList<>(world.playerEntities.size());
        for (EntityPlayer player : world.playerEntities) {
            if (player instanceof EntityPlayerMP && !(player instanceof FakePlayer)
                    && ((EntityPlayerMP) player).connection != null) {
                players.add((EntityPlayerMP) player);
            }
        }
        List<Source> sources = visibleSources(players, enabled && players.size() > 1);
        for (EntityPlayerMP receiver : players) {
            if (enabled || TRACKED.containsKey(receiver)) syncMarkers(world, receiver, sources, enabled);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        TRACKED.remove(event.player);
    }

    public static void sync(WorldServer world, EntityPlayerMP receiver, List<EntityPlayerMP> sources,
                             boolean enabled) {
        syncMarkers(world, receiver, visibleSources(sources, enabled), enabled);
    }

    private static List<Source> visibleSources(List<EntityPlayerMP> players, boolean enabled) {
        if (!enabled) return Collections.emptyList();
        List<Source> sources = new ArrayList<>(players.size());
        for (EntityPlayerMP player : players) {
            if (isVisible(player)) sources.add(new Source(player));
        }
        return sources;
    }

    private static void syncMarkers(WorldServer world, EntityPlayerMP receiver, List<Source> sources,
                                    boolean enabled) {
        Tracking previous = TRACKED.get(receiver);
        boolean reset = previous == null || previous.dimension != receiver.dimension;
        Tracking tracking = reset ? new Tracking(receiver.dimension) : previous;
        if (reset) {
            TRACKED.put(receiver, tracking);
        }
        for (Source source : sources) {
            if (canReceive(source.player, receiver)) tracking.active.put(source.player.getUniqueID(), source);
        }
        List<Marker> updates = new ArrayList<>();
        List<UUID> removals = new ArrayList<>();
        for (Source source : tracking.active.values()) {
            BlockPos position = source.position;
            boolean distant = source.player.getDistance(receiver) > AZIMUTH_RANGE;
            boolean watching = !distant && world.getPlayerChunkMap().isPlayerWatchingChunk(
                    receiver, position.getX() >> 4, position.getZ() >> 4);
            Marker marker = markerFor(source.player, receiver, position, watching, source.color, distant);
            if (!marker.matches(tracking.sent.get(marker.id))) {
                tracking.sent.put(marker.id, marker);
                updates.add(marker);
            }
        }
        tracking.sent.keySet().removeIf(id -> {
            if (tracking.active.containsKey(id)) return false;
            removals.add(id);
            return true;
        });
        tracking.active.clear();
        if (reset || !updates.isEmpty() || !removals.isEmpty()) {
            FFDNetwork.sendLocatorBar(receiver, new PacketLocatorBar(receiver.dimension, reset, updates, removals));
        }
        if (!enabled) TRACKED.remove(receiver);
    }

    static boolean canTrack(EntityPlayerMP source, EntityPlayerMP receiver) {
        return isVisible(source) && canReceive(source, receiver);
    }

    private static boolean isVisible(EntityPlayerMP source) {
        if (!source.isEntityAlive() || source.isSneaking() || source.isPotionActive(MobEffects.INVISIBILITY)) return false;
        Item head = source.getItemStackFromSlot(EntityEquipmentSlot.HEAD).getItem();
        return !(head instanceof ItemSkull) && head != FFDItems.PIGLIN_HEAD
                && head != Item.getItemFromBlock(Blocks.PUMPKIN);
    }

    private static boolean canReceive(EntityPlayerMP source, EntityPlayerMP receiver) {
        if (source == receiver || source.world != receiver.world) return false;
        if (receiver.isSpectator()) return true;
        if (source.isSpectator() || source.getDistanceSq(receiver) >= MAX_RANGE * MAX_RANGE) return false;
        for (Entity vehicle = receiver.getRidingEntity(); vehicle != null; vehicle = vehicle.getRidingEntity()) {
            if (vehicle == source) return false;
        }
        return true;
    }

    static Marker markerFor(EntityPlayerMP source, EntityPlayerMP receiver, BlockPos position,
                            boolean watchingChunk) {
        return markerFor(source, receiver, position, watchingChunk, color(source.getTeam(), source.getUniqueID()),
                source.getDistance(receiver) > AZIMUTH_RANGE);
    }

    private static Marker markerFor(EntityPlayerMP source, EntityPlayerMP receiver, BlockPos position,
                                    boolean watchingChunk, int color, boolean distant) {
        UUID id = source.getUniqueID();
        if (distant) {
            float bearing = (float) MathHelper.atan2(receiver.posX - source.posX, source.posZ - receiver.posZ);
            return new Marker(id, color, PacketLocatorBar.AZIMUTH, 0, 0, 0, bearing);
        }
        if (!watchingChunk) {
            return new Marker(id, color, PacketLocatorBar.CHUNK, position.getX() >> 4, 0,
                    position.getZ() >> 4, 0.0F);
        }
        return new Marker(id, color, PacketLocatorBar.BLOCK, position.getX(), position.getY(), position.getZ(), 0.0F);
    }

    public static int color(Team team, UUID id) {
        if (team instanceof ScorePlayerTeam) {
            int index = ((ScorePlayerTeam) team).getColor().getColorIndex();
            if (index >= 0 && index < TEAM_COLORS.length) return TEAM_COLORS[index];
        }
        int rgb = id.hashCode();
        float[] hsb = Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
        return Color.HSBtoRGB(hsb[0], hsb[1], 0.9F) & 0xFFFFFF;
    }

    private static final class Source {
        final EntityPlayerMP player;
        final BlockPos position;
        final int color;

        Source(EntityPlayerMP player) {
            this.player = player;
            position = player.getPosition();
            color = color(player.getTeam(), player.getUniqueID());
        }
    }

    private static final class Tracking {
        final int dimension;
        final Map<UUID, Marker> sent = new HashMap<>();
        final Map<UUID, Source> active = new HashMap<>();

        Tracking(int dimension) {
            this.dimension = dimension;
        }
    }
}
