package xy177.farmersfuturedelight.common.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;

public final class PacketEndBiome implements IMessage {
    private int dimension;
    private int chunkX;
    private int chunkZ;
    private int biomeId;

    public PacketEndBiome() {
    }

    PacketEndBiome(int dimension, int chunkX, int chunkZ, Biome biome) {
        this.dimension = dimension;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        biomeId = Biome.getIdForBiome(biome);
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        dimension = buffer.readInt();
        chunkX = buffer.readInt();
        chunkZ = buffer.readInt();
        biomeId = buffer.readInt();
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        buffer.writeInt(dimension);
        buffer.writeInt(chunkX);
        buffer.writeInt(chunkZ);
        buffer.writeInt(biomeId);
    }

    public static final class Handler implements IMessageHandler<PacketEndBiome, IMessage> {
        @Override
        public IMessage onMessage(PacketEndBiome message, MessageContext context) {
            FMLCommonHandler.instance().getWorldThread(context.netHandler).addScheduledTask(() -> {
                World world = FarmerFutureDelight.proxy.getClientWorld();
                if (world == null || world.provider.getDimension() != message.dimension
                        || world.getChunkProvider().getLoadedChunk(message.chunkX, message.chunkZ) == null) return;
                Biome biome = Biome.getBiome(message.biomeId);
                if (biome != null) {
                    FFDVerticalBiomeManager.receiveEndBiome(world, message.chunkX, message.chunkZ, biome);
                }
            });
            return null;
        }
    }
}
