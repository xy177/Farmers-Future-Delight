package xy177.farmersfuturedelight.common.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import xy177.farmersfuturedelight.common.item.ItemBundle;

public final class PacketBundleScroll implements IMessage {
    private int window;
    private int slot;
    private int selection;

    public PacketBundleScroll() { }

    public PacketBundleScroll(int window, int slot, int selection) {
        this.window = window;
        this.slot = slot;
        this.selection = selection;
    }

    @Override
    public void fromBytes(ByteBuf buffer) {
        window = buffer.readUnsignedByte();
        slot = buffer.readShort();
        selection = buffer.readByte();
    }

    @Override
    public void toBytes(ByteBuf buffer) {
        buffer.writeByte(window);
        buffer.writeShort(slot);
        buffer.writeByte(selection);
    }

    public static final class Handler implements IMessageHandler<PacketBundleScroll, IMessage> {
        @Override
        public IMessage onMessage(PacketBundleScroll message, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                Container container = player.openContainer;
                if (player.isSpectator() || container.windowId != message.window
                        || !container.getCanCraft(player) || !container.canInteractWith(player)
                        || message.slot < 0 || message.slot >= container.inventorySlots.size()) return;
                Slot slot = container.getSlot(message.slot);
                if (slot.canTakeStack(player) && slot.isItemValid(slot.getStack())
                        && ItemBundle.select(slot.getStack(), message.selection)) {
                    slot.onSlotChanged();
                    container.detectAndSendChanges();
                }
            });
            return null;
        }
    }
}
