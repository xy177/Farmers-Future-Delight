package xy177.farmersfuturedelight.common.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public final class PacketSculkParticles implements IMessage {
    public static final int SHRIEK = -2;
    private int dimension;
    private BlockPos pos;
    private int effect;

    public PacketSculkParticles() {
    }

    public PacketSculkParticles(int dimension, BlockPos pos, int effect) {
        this.dimension = dimension;
        this.pos = pos.toImmutable();
        this.effect = effect;
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        dimension = buffer.readInt();
        pos = BlockPos.fromLong(buffer.readLong());
        effect = buffer.readShort();
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        buffer.writeInt(dimension);
        buffer.writeLong(pos.toLong());
        buffer.writeShort(effect);
    }

    public static final class Handler implements IMessageHandler<PacketSculkParticles, IMessage> {
        @Override
        public IMessage onMessage(PacketSculkParticles message, MessageContext context) {
            if (message.effect >= SHRIEK && message.effect < 6 << 6) {
                FarmerFutureDelight.proxy.handleSculkParticles(message.dimension, message.pos, message.effect);
            }
            return null;
        }
    }
}
