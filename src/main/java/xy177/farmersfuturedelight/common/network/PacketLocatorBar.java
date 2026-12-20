package xy177.farmersfuturedelight.common.network;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public final class PacketLocatorBar implements IMessage {
    public static final int BLOCK = 0;
    public static final int CHUNK = 1;
    public static final int AZIMUTH = 2;

    public int dimension;
    public boolean reset;
    public List<Marker> updates;
    public List<UUID> removals;

    public PacketLocatorBar() {
    }

    public PacketLocatorBar(int dimension, boolean reset, List<Marker> updates, List<UUID> removals) {
        this.dimension = dimension;
        this.reset = reset;
        this.updates = updates;
        this.removals = removals;
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        dimension = buffer.readInt();
        reset = buffer.readBoolean();
        int count = ByteBufUtils.readVarInt(buffer, 3);
        updates = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            UUID id = new UUID(buffer.readLong(), buffer.readLong());
            int color = buffer.readInt();
            int mode = buffer.readUnsignedByte();
            if (mode == AZIMUTH) {
                updates.add(new Marker(id, color, mode, 0, 0, 0, buffer.readFloat()));
            } else {
                int x = buffer.readInt();
                int y = mode == BLOCK ? buffer.readInt() : 0;
                int z = buffer.readInt();
                updates.add(new Marker(id, color, mode, x, y, z, 0.0F));
            }
        }
        count = ByteBufUtils.readVarInt(buffer, 3);
        removals = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            removals.add(new UUID(buffer.readLong(), buffer.readLong()));
        }
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        buffer.writeInt(dimension);
        buffer.writeBoolean(reset);
        ByteBufUtils.writeVarInt(buffer, updates.size(), 3);
        for (Marker marker : updates) {
            buffer.writeLong(marker.id.getMostSignificantBits());
            buffer.writeLong(marker.id.getLeastSignificantBits());
            buffer.writeInt(marker.color);
            buffer.writeByte(marker.mode);
            if (marker.mode == AZIMUTH) {
                buffer.writeFloat(marker.azimuth);
            } else {
                buffer.writeInt(marker.x);
                if (marker.mode == BLOCK) buffer.writeInt(marker.y);
                buffer.writeInt(marker.z);
            }
        }
        ByteBufUtils.writeVarInt(buffer, removals.size(), 3);
        for (UUID id : removals) {
            buffer.writeLong(id.getMostSignificantBits());
            buffer.writeLong(id.getLeastSignificantBits());
        }
    }

    public static final class Marker {
        public final UUID id;
        public final int color;
        public final int mode;
        public final int x;
        public final int y;
        public final int z;
        public final float azimuth;

        public Marker(UUID id, int color, int mode, int x, int y, int z, float azimuth) {
            this.id = id;
            this.color = color;
            this.mode = mode;
            this.x = x;
            this.y = y;
            this.z = z;
            this.azimuth = azimuth;
        }

        public boolean matches(Marker previous) {
            return previous != null && mode == previous.mode && color == previous.color
                    && x == previous.x && y == previous.y && z == previous.z
                    && Math.abs(azimuth - previous.azimuth) <= 0.008726646F;
        }
    }

    public static final class Handler implements IMessageHandler<PacketLocatorBar, IMessage> {
        @Override
        public IMessage onMessage(PacketLocatorBar message, MessageContext context) {
            FarmerFutureDelight.proxy.handleLocatorBar(message);
            return null;
        }
    }
}
