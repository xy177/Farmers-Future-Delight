package xy177.farmersfuturedelight.common.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public final class PacketWindGust implements IMessage {
    private int dimension;
    private Vec3d center;
    private boolean large;

    public PacketWindGust() {
    }

    public PacketWindGust(int dimension, Vec3d center, boolean large) {
        this.dimension = dimension;
        this.center = center;
        this.large = large;
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        dimension = buffer.readInt();
        center = new Vec3d(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
        large = buffer.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        buffer.writeInt(dimension).writeDouble(center.x).writeDouble(center.y).writeDouble(center.z).writeBoolean(large);
    }

    public static final class Handler implements IMessageHandler<PacketWindGust, IMessage> {
        @Override
        public IMessage onMessage(PacketWindGust message, MessageContext context) {
            FarmerFutureDelight.proxy.handleWindGust(message.dimension, message.center, message.large);
            return null;
        }
    }
}
