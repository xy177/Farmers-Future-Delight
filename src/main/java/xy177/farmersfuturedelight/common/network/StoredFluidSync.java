package xy177.farmersfuturedelight.common.network;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;

public final class StoredFluidSync {
    private final BiConsumer<PacketStoredFluidChunk, EntityPlayerMP> send;
    private final Map<NetHandlerPlayServer, PacketStoredFluidChunk> sent = new WeakHashMap<>();
    private PacketStoredFluidChunk.EncodedPolicy broadcast;

    StoredFluidSync(BiConsumer<PacketStoredFluidChunk, EntityPlayerMP> send) {
        this.send = send;
    }

    @SubscribeEvent
    public void login(PlayerEvent.PlayerLoggedInEvent event) {
        ensurePolicy(event);
    }

    @SubscribeEvent
    public void dimensionChanged(PlayerEvent.PlayerChangedDimensionEvent event) {
        ensurePolicy(event);
    }

    @SubscribeEvent
    public void respawn(PlayerEvent.PlayerRespawnEvent event) {
        // A respawn can replace the client world without changing either the connection or dimension.
        if (event.player instanceof EntityPlayerMP) sent.remove(((EntityPlayerMP) event.player).connection);
        ensurePolicy(event);
    }

    @SubscribeEvent
    public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.player instanceof EntityPlayerMP) sent.remove(((EntityPlayerMP) event.player).connection);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || sent.isEmpty()) return;
        PacketStoredFluidChunk.EncodedPolicy policy = PacketStoredFluidChunk.policy();
        if (policy == broadcast) return;
        for (NetHandlerPlayServer connection : sent.keySet()) {
            if (connection.player.connection == connection) ensurePolicy(connection.player, policy);
        }
        broadcast = policy;
    }

    private void ensurePolicy(PlayerEvent event) {
        if (event.player instanceof EntityPlayerMP) {
            ensurePolicy((EntityPlayerMP) event.player);
        }
    }

    void ensurePolicy(EntityPlayerMP player) {
        ensurePolicy(player, PacketStoredFluidChunk.policy());
    }

    private void ensurePolicy(EntityPlayerMP player, PacketStoredFluidChunk.EncodedPolicy policy) {
        NetHandlerPlayServer connection = player.connection;
        if (connection == null || policy.matches(sent.get(connection), player.dimension)) return;
        PacketStoredFluidChunk packet = policy.packet(player.dimension);
        send.accept(packet, player);
        sent.put(connection, packet);
    }

    void sync(Iterable<EntityPlayerMP> players) {
        PacketStoredFluidChunk.EncodedPolicy policy = PacketStoredFluidChunk.policy();
        for (EntityPlayerMP player : players) ensurePolicy(player, policy);
        broadcast = policy;
    }

    void sendChunk(EntityPlayerMP player, int x, int z, NBTTagCompound data) {
        ensurePolicy(player);
        NBTTagList entries = data.getTagList("Entries", 10);
        int count = entries.tagCount();
        for (int start = 0; start == 0 || start < count; start += PacketStoredFluidChunk.BATCH_SIZE) {
            send.accept(PacketStoredFluidChunk.batch(player.dimension, x, z, entries, start), player);
        }
    }
}
