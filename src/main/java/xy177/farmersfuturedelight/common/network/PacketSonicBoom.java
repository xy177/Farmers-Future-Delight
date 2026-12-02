package xy177.farmersfuturedelight.common.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public final class PacketSonicBoom implements IMessage {
    private int dimension;
    private Vec3d start;
    private Vec3d direction;

    public PacketSonicBoom() {
    }

    public PacketSonicBoom(int dimension, Vec3d start, Vec3d direction) {
        this.dimension = dimension;
        this.start = start;
        this.direction = direction;
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        dimension = buffer.readInt();
        start = new Vec3d(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
        direction = new Vec3d(buffer.readFloat(), buffer.readFloat(), buffer.readFloat());
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        buffer.writeInt(dimension);
        buffer.writeDouble(start.x).writeDouble(start.y).writeDouble(start.z);
        buffer.writeFloat((float) direction.x).writeFloat((float) direction.y).writeFloat((float) direction.z);
    }

    public static final class Handler implements IMessageHandler<PacketSonicBoom, IMessage> {
        @Override
        public IMessage onMessage(PacketSonicBoom message, MessageContext context) {
            if (message.direction.lengthSquared() <= 32.0D * 32.0D) {
                FarmerFutureDelight.proxy.handleSonicBoom(message.dimension, message.start, message.direction);
            }
            return null;
        }
    }
}
