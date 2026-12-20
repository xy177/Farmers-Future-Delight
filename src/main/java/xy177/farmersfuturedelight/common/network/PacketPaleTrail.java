package xy177.farmersfuturedelight.common.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public final class PacketPaleTrail implements IMessage {
    private int dimension;
    private Vec3d origin;
    private Vec3d target;
    private int color;
    private int duration;

    public PacketPaleTrail() {
    }

    public PacketPaleTrail(int dimension, Vec3d origin, Vec3d target, int color, int duration) {
        this.dimension = dimension;
        this.origin = origin;
        this.target = target;
        this.color = color;
        this.duration = duration;
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        dimension = buffer.readInt();
        origin = new Vec3d(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
        target = origin.addVector(buffer.readFloat(), buffer.readFloat(), buffer.readFloat());
        color = buffer.readInt();
        duration = buffer.readUnsignedByte();
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        buffer.writeInt(dimension);
        buffer.writeDouble(origin.x).writeDouble(origin.y).writeDouble(origin.z);
        buffer.writeFloat((float) (target.x - origin.x)).writeFloat((float) (target.y - origin.y))
                .writeFloat((float) (target.z - origin.z));
        buffer.writeInt(color).writeByte(duration);
    }

    public static final class Handler implements IMessageHandler<PacketPaleTrail, IMessage> {
        @Override
        public IMessage onMessage(PacketPaleTrail message, MessageContext context) {
            FarmerFutureDelight.proxy.handlePaleTrail(message.dimension, message.origin,
                    message.target, message.color, message.duration);
            return null;
        }
    }
}
