package xy177.farmersfuturedelight.common.network;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;

import java.util.Arrays;

public final class PacketStoredFluidChunk implements IMessage {
    static final int BATCH_SIZE = 128;
    private static final byte[] EMPTY_CHUNK = emptyChunk();
    private static EncodedPolicy cachedPolicy;
    private int dimension, x, z;
    private NBTTagCompound data;
    private byte[] encoded;
    private boolean replace;
    public PacketStoredFluidChunk() {}
    public PacketStoredFluidChunk(int dimension, int x, int z, NBTTagCompound data, boolean replace) {
        this.dimension = dimension; this.x = x; this.z = z; this.data = data; this.replace = replace;
    }

    static PacketStoredFluidChunk batch(int dimension, int x, int z, NBTTagList entries, int start) {
        int count = entries.tagCount();
        if (count == 0) {
            PacketStoredFluidChunk packet = new PacketStoredFluidChunk(dimension, x, z, null, true);
            packet.encoded = EMPTY_CHUNK;
            return packet;
        }
        NBTTagCompound batch = new NBTTagCompound();
        NBTTagList part = entries;
        if (count > BATCH_SIZE) {
            part = new NBTTagList();
            int end = Math.min(start + BATCH_SIZE, count);
            for (int i = start; i < end; i++) part.appendTag(entries.getCompoundTagAt(i));
        }
        batch.setTag("Entries", part);
        return new PacketStoredFluidChunk(dimension, x, z, batch, start == 0);
    }

    private static byte[] emptyChunk() {
        NBTTagCompound root = new NBTTagCompound();
        root.setTag("Entries", new NBTTagList());
        return encode(root);
    }

    static EncodedPolicy policy() {
        synchronized (FFDConfig.class) {
            long revision = FFDConfig.refreshWaterloggingBlocks();
            if (cachedPolicy == null || !cachedPolicy.matches(revision)) {
                cachedPolicy = new EncodedPolicy(revision, FFDConfig.fluidPolicy());
            }
            return cachedPolicy;
        }
    }

    @Override public void fromBytes(ByteBuf buf) {
        dimension = buf.readInt(); x = buf.readInt(); z = buf.readInt();
        replace = buf.readBoolean();
        encoded = null;
        data = ByteBufUtils.readTag(buf);
    }

    @Override public void toBytes(ByteBuf buf) {
        buf.writeInt(dimension); buf.writeInt(x); buf.writeInt(z);
        buf.writeBoolean(replace);
        if (encoded == null) ByteBufUtils.writeTag(buf, data);
        else buf.writeBytes(encoded);
    }

    private static byte[] encode(NBTTagCompound root) {
        ByteBuf buffer = Unpooled.buffer();
        try {
            ByteBufUtils.writeTag(buffer, root);
            byte[] result = new byte[buffer.readableBytes()];
            buffer.readBytes(result);
            return result;
        } finally {
            buffer.release();
        }
    }

    static final class EncodedPolicy {
        private final long blockRevision;
        private final boolean enabled;
        private final FFDConfig.FluidloggingScope scope;
        private final String[] fluids;
        private final byte[] policyOnly;

        EncodedPolicy(long blockRevision, NBTTagCompound policy) {
            this.blockRevision = blockRevision;
            enabled = policy.getBoolean("Enabled");
            scope = FFDConfig.FluidloggingScope.parse(policy.getString("Scope"));
            NBTTagList list = policy.getTagList("Fluids", 8);
            fluids = new String[list.tagCount()];
            for (int i = 0; i < fluids.length; i++) fluids[i] = list.getStringTagAt(i);
            NBTTagCompound root = new NBTTagCompound();
            root.setTag("Policy", policy);
            policyOnly = encode(root);
        }

        boolean matches(PacketStoredFluidChunk sent, int dimension) {
            return sent != null && sent.dimension == dimension && sent.encoded == policyOnly;
        }

        PacketStoredFluidChunk packet(int dimension) {
            PacketStoredFluidChunk packet = new PacketStoredFluidChunk(dimension, 0, 0, null, false);
            packet.encoded = policyOnly;
            return packet;
        }

        boolean matches(long revision) {
            FFDConfig.FluidloggingScope current = FFDConfig.fluidloggingScope;
            return blockRevision == revision && enabled == FFDConfig.isWaterloggingEnabled()
                && scope == (current == null ? FFDConfig.FluidloggingScope.WATER : current)
                && Arrays.equals(fluids, FFDConfig.fluidloggingFluidList);
        }
    }

    public static final class Handler implements IMessageHandler<PacketStoredFluidChunk, IMessage> {
        @Override public IMessage onMessage(PacketStoredFluidChunk msg, MessageContext ctx) {
            if (msg.data != null) FarmerFutureDelight.proxy.handleStoredFluidChunk(
                    msg.dimension, msg.x, msg.z, msg.data, msg.replace);
            return null;
        }
    }
}
