package xy177.farmersfuturedelight.common.tile;

import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.NonNullList;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;

public final class TileEntityChiseledBookshelf extends TileEntity {
    private static final int SLOTS = 6;
    private int lastSlot = -1;
    private volatile int clientOccupied;

    private final NonNullList<ItemStack> books = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private final ItemStackHandler inventory = new ItemStackHandler(books) {
        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return isBook(stack) ? super.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        protected void onContentsChanged(int slot) {
            lastSlot = slot;
            markDirty();
            if (world != null && !world.isRemote) {
                IBlockState state = world.getBlockState(pos);
                world.notifyBlockUpdate(pos, state, state, 2);
                FFDVibrations.emit(world, FFDVibrations.Event.BLOCK_CHANGE, pos, null, state);
            }
        }
    };

    public static boolean isBook(ItemStack stack) {
        Item item = stack.getItem();
        return item == Items.BOOK || item == Items.WRITABLE_BOOK || item == Items.WRITTEN_BOOK
                || item == Items.ENCHANTED_BOOK || item == Items.KNOWLEDGE_BOOK;
    }

    public boolean insert(int slot, ItemStack stack) {
        if (!isBook(stack)) return false;
        ItemStack book = stack.copy();
        book.setCount(1);
        return inventory.insertItem(slot, book, false).isEmpty();
    }

    public ItemStack take(int slot) {
        return inventory.extractItem(slot, 1, false);
    }

    public boolean isOccupied(int slot) {
        return world != null && world.isRemote ? (clientOccupied & (1 << slot)) != 0 : !books.get(slot).isEmpty();
    }

    public int comparatorPower() {
        return lastSlot + 1;
    }

    @Override
    public boolean hasCapability(Capability<?> capability, @Nullable EnumFacing side) {
        return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY || super.hasCapability(capability, side);
    }

    @Override
    public <T> T getCapability(Capability<T> capability, @Nullable EnumFacing side) {
        return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY
                ? CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(inventory) : super.getCapability(capability, side);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        ItemStackHelper.saveAllItems(tag, books);
        tag.setInteger("LastSlot", lastSlot);
        return tag;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        books.clear();
        ItemStackHelper.loadAllItems(tag, books);
        for (int slot = 0; slot < SLOTS; slot++) {
            ItemStack stack = books.get(slot);
            if (!isBook(stack)) books.set(slot, ItemStack.EMPTY);
            else stack.setCount(1);
        }
        int slot = tag.hasKey("LastSlot", 99) ? tag.getInteger("LastSlot") : -1;
        lastSlot = slot >= 0 && slot < SLOTS ? slot : -1;
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        NBTTagCompound tag = super.writeToNBT(new NBTTagCompound());
        int occupied = 0;
        for (int slot = 0; slot < SLOTS; slot++) {
            if (!books.get(slot).isEmpty()) occupied |= 1 << slot;
        }
        tag.setInteger("Occupied", occupied);
        return tag;
    }

    @Override
    public void handleUpdateTag(NBTTagCompound tag) {
        super.readFromNBT(tag);
        clientOccupied = tag.getInteger("Occupied");
        if (world != null) world.markBlockRangeForRenderUpdate(pos, pos);
    }

    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(pos, 0, getUpdateTag());
    }

    @Override
    public void onDataPacket(NetworkManager network, SPacketUpdateTileEntity packet) {
        handleUpdateTag(packet.getNbtCompound());
    }
}
