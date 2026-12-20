package xy177.farmersfuturedelight.common.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public final class PacketFarmAnimalVariant implements IMessage {
    private int dimension;
    private int entityId;
    private int variant;

    public PacketFarmAnimalVariant() {
    }

    public PacketFarmAnimalVariant(Entity entity, int variant) {
        dimension = entity.dimension;
        entityId = entity.getEntityId();
        this.variant = variant;
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        dimension = buffer.readInt();
        entityId = buffer.readInt();
        variant = buffer.readUnsignedByte();
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        buffer.writeInt(dimension);
        buffer.writeInt(entityId);
        buffer.writeByte(variant);
    }

    public static final class Handler implements IMessageHandler<PacketFarmAnimalVariant, IMessage> {
        @Override
        public IMessage onMessage(PacketFarmAnimalVariant message, MessageContext context) {
            FarmerFutureDelight.proxy.handleFarmAnimalVariant(message.dimension, message.entityId, message.variant);
            return null;
        }
    }
}
