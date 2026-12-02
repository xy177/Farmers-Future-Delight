package xy177.farmersfuturedelight.common.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import xy177.farmersfuturedelight.common.entity.EntityChestBoat;

public final class PacketChestBoatInventory implements IMessage {
    @Override public void fromBytes(ByteBuf buffer) { }
    @Override public void toBytes(ByteBuf buffer) { }

    public static final class Handler implements IMessageHandler<PacketChestBoatInventory, IMessage> {
        @Override
        public IMessage onMessage(PacketChestBoatInventory message, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                Entity vehicle = player.getRidingEntity();
                if (player.isEntityAlive() && player.openContainer == player.inventoryContainer
                        && vehicle instanceof EntityChestBoat) {
                    ((EntityChestBoat) vehicle).openStorage(player);
                }
            });
            return null;
        }
    }
}
