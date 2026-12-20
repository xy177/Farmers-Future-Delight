package xy177.farmersfuturedelight.common.tile;

import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import xy177.farmersfuturedelight.common.block.BlockDisplayShelf.Part;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;

public final class TileEntityDisplayShelf extends TileEntity {
    public static final int SLOTS = 3;

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private final ItemStackHandler inventory = new ItemStackHandler(items) {
        @Override
        protected void onContentsChanged(int slot) {
            contentsChanged(null);
        }
    };

    private volatile Part part = Part.UNCONNECTED;
    private boolean alignItemsToBottom;

    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    public ItemStack swapItem(int slot, ItemStack replacement) {
        return items.set(slot, replacement);
    }

    public void contentsChanged(@Nullable FFDVibrations.Event event) {
        markDirty();
        if (world != null && !world.isRemote) {
            IBlockState state = world.getBlockState(pos);
            world.notifyBlockUpdate(pos, state, state, 2);
            if (event != null) FFDVibrations.emit(world, event, pos, null, state);
        }
    }

    public int comparatorPower() {
        int power = 0;
        for (int slot = 0; slot < SLOTS; slot++) {
            if (!items.get(slot).isEmpty()) power |= 1 << slot;
        }
        return power;
    }

    public Part getPart() {
        return part;
    }

    public void setPart(Part value) {
        if (part == value) return;
        part = value;
        markDirty();
        IBlockState state = world.getBlockState(pos);
        world.notifyBlockUpdate(pos, state, state, 2);
    }

    public boolean alignsItemsToBottom() {
        return alignItemsToBottom;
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
        ItemStackHelper.saveAllItems(tag, items);
        tag.setBoolean("align_items_to_bottom", alignItemsToBottom);
        tag.setString("side_chain", part.getName());
        return tag;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        items.clear();
        ItemStackHelper.loadAllItems(tag, items);
        alignItemsToBottom = tag.getBoolean("align_items_to_bottom");
        part = Part.PROPERTY.parseValue(tag.getString("side_chain")).or(Part.UNCONNECTED);
    }

    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        return writeToNBT(new NBTTagCompound());
    }

    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(pos, 0, getUpdateTag());
    }

    @Override
    public void onDataPacket(NetworkManager network, SPacketUpdateTileEntity packet) {
        handleUpdateTag(packet.getNbtCompound());
    }

    @Override
    public void handleUpdateTag(NBTTagCompound tag) {
        Part previous = part;
        readFromNBT(tag);
        if (world != null && previous != part) world.markBlockRangeForRenderUpdate(pos, pos);
    }
}
