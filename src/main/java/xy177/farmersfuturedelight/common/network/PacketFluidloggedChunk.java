package xy177.farmersfuturedelight.common.network;

import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMaps;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDMapIterators;

public final class PacketFluidloggedChunk implements IMessage {
    private int dimension;
    private int chunkX;
    private int chunkZ;
    private Long2ObjectMap<String> fluids = Long2ObjectMaps.emptyMap();

    public PacketFluidloggedChunk() {
    }

    public PacketFluidloggedChunk(int dimension, int chunkX, int chunkZ,
                                  Long2ObjectMap<String> fluids) {
        this.dimension = dimension;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.fluids = fluids;
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        dimension = buffer.readInt();
        chunkX = buffer.readInt();
        chunkZ = buffer.readInt();
        int count = ByteBufUtils.readVarInt(buffer, 3);
        if (count < 0 || count > 65536) {
            throw new IllegalArgumentException("Invalid fluidlogged entry count: " + count);
        }
        fluids = count == 0 ? Long2ObjectMaps.emptyMap() : new Long2ObjectLinkedOpenHashMap<>(count);
        for (int index = 0; index < count; index++) {
            fluids.put(buffer.readLong(), ByteBufUtils.readUTF8String(buffer));
        }
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        buffer.writeInt(dimension);
        buffer.writeInt(chunkX);
        buffer.writeInt(chunkZ);
        ByteBufUtils.writeVarInt(buffer, fluids.size(), 3);
        for (ObjectIterator<Long2ObjectMap.Entry<String>> it = FFDMapIterators.fastIterator(fluids); it.hasNext(); ) {
            Long2ObjectMap.Entry<String> entry = it.next();
            buffer.writeLong(entry.getLongKey());
            ByteBufUtils.writeUTF8String(buffer, entry.getValue());
        }
    }

    public static final class Handler implements IMessageHandler<PacketFluidloggedChunk, IMessage> {
        @Override
        public IMessage onMessage(PacketFluidloggedChunk message, MessageContext context) {
            FarmerFutureDelight.proxy.handleFluidloggedChunk(message.dimension, message.chunkX,
                    message.chunkZ, message.fluids);
            return null;
        }
    }
}
