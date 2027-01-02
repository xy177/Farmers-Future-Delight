package xy177.farmersfuturedelight.common.tile;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import xy177.farmersfuturedelight.common.registry.FFDItems;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;
import java.util.Random;

public final class TileEntityDecoratedPot extends TileEntity {
    public static final int BACK = 0;
    public static final int LEFT = 1;
    public static final int RIGHT = 2;
    public static final int FRONT = 3;
    private static final int WOBBLE_EVENT = 1;
    private static final String DECORATIONS = "Sherds";
    private ResourceLocation lootTable;
    private long lootSeed;
    private final ItemStackHandler inventory = new ItemStackHandler(1) {
        @Override
        public ItemStack getStackInSlot(int slot) {
            unpackLoot();
            return super.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
            unpackLoot();
            return super.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            unpackLoot();
            return super.extractItem(slot, amount, simulate);
        }

        @Override
        protected void onContentsChanged(int slot) {
            markDirty();
        }
    };
    private NonNullList<ItemStack> decorations = NonNullList.withSize(4, ItemStack.EMPTY);
    private long wobbleStart = Long.MIN_VALUE;
    private boolean filled;

    public void unpackLoot() {
        if (lootTable == null) return;
        WorldServer server = world instanceof LootAccess ? ((LootAccess) world).potLootWorld(this)
            : world instanceof WorldServer ? (WorldServer) world : null;
        if (server == null) return;
        ResourceLocation table = lootTable;
        lootTable = null;
        Random random = lootSeed == 0 ? new Random() : new Random(lootSeed);
        List<ItemStack> items = server.getLootTableManager().getLootTableFromLocation(table)
                .generateLootForPools(random, new LootContext.Builder(server).build());
        if (!items.isEmpty()) inventory.setStackInSlot(0, items.get(0));
        markDirty();
    }

    @Override
    public boolean hasCapability(@Nonnull Capability<?> capability, @Nullable EnumFacing side) {
        return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY || super.hasCapability(capability, side);
    }

    public static boolean isDecoration(Item item) {
        return item == Items.BRICK || FFDItems.isPotterySherd(item);
    }

    public static NonNullList<ItemStack> decorationsFromStack(ItemStack stack) {
        return readDecorations(stack.getSubCompound("BlockEntityTag"));
    }

    public static NonNullList<ItemStack> readDecorations(@Nullable NBTTagCompound tag) {
        NonNullList<ItemStack> result = NonNullList.withSize(4, ItemStack.EMPTY);
        if (tag == null) return result;
        NBTTagList entries = tag.getTagList(DECORATIONS, Constants.NBT.TAG_COMPOUND);
        for (int side = 0; side < Math.min(entries.tagCount(), result.size()); ++side) {
            ItemStack stack = new ItemStack(entries.getCompoundTagAt(side));
            if (!stack.isEmpty() && isDecoration(stack.getItem())) {
                stack.setCount(1);
                result.set(side, stack);
            }
        }
        return result;
    }

    public static NBTTagCompound writeDecorations(NBTTagCompound tag, List<ItemStack> sherds) {
        NBTTagList entries = new NBTTagList();
        for (ItemStack sherd : sherds) {
            if (sherd.isEmpty()) {
                entries.appendTag(new NBTTagCompound());
                continue;
            }
            ItemStack single = sherd.copy();
            single.setCount(1);
            entries.appendTag(single.writeToNBT(new NBTTagCompound()));
        }
        tag.setTag(DECORATIONS, entries);
        return tag;
    }

    public static ItemStack createStack(List<ItemStack> sherds) {
        ItemStack stack = new ItemStack(FFDItems.DECORATED_POT);
        if (sherds.stream().anyMatch(sherd -> !sherd.isEmpty())) {
            stack.setTagInfo("BlockEntityTag", writeDecorations(new NBTTagCompound(), sherds));
        }
        return stack;
    }

    public List<ItemStack> getDecorations() {
        return decorations;
    }

    public boolean insert(ItemStack held) {
        if (held.isEmpty()) return false;
        ItemStack single = held.copy();
        single.setCount(1);
        return inventory.insertItem(0, single, false).isEmpty();
    }

    public float fullness() {
        ItemStack stored = inventory.getStackInSlot(0);
        return stored.isEmpty() ? 0.0F : (float) stored.getCount() / Math.min(64, stored.getMaxStackSize());
    }

    public int comparatorPower() {
        return fullness() == 0.0F ? 0 : MathHelper.floor(fullness() * 14.0F) + 1;
    }

    public ItemStack takeContents() {
        return inventory.extractItem(0, inventory.getSlotLimit(0), false);
    }

    public void wobble(boolean inserted) {
        world.addBlockEvent(pos, getBlockType(), WOBBLE_EVENT, inserted ? 1 : 0);
    }

    public float wobbleProgress(float partialTicks) {
        if (wobbleStart == Long.MIN_VALUE) return 1.0F;
        return MathHelper.clamp((world.getTotalWorldTime() - wobbleStart + partialTicks) / (filled ? 7 : 10), 0.0F, 1.0F);
    }

    public boolean lastInsertionSucceeded() {
        return filled;
    }

    @Override
    public boolean receiveClientEvent(int id, int data) {
        if (id != WOBBLE_EVENT) return super.receiveClientEvent(id, data);
        wobbleStart = world.getTotalWorldTime();
        filled = data != 0;
        return true;
    }

    @Override
    public <T> T getCapability(@Nonnull Capability<T> capability, @Nullable EnumFacing side) {
        if (capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY) {
            return CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(inventory);
        }
        return super.getCapability(capability, side);
    }

    @Override
    public NBTTagCompound writeToNBT(@Nonnull NBTTagCompound tag) {
        super.writeToNBT(tag);
        if (lootTable != null) {
            tag.setString("LootTable", lootTable.toString());
            if (lootSeed != 0) tag.setLong("LootTableSeed", lootSeed);
        } else if (!inventory.getStackInSlot(0).isEmpty()) {
            tag.setTag("Item", inventory.getStackInSlot(0).writeToNBT(new NBTTagCompound()));
        }
        return writeDecorations(tag, decorations);
    }

    @Override
    public void readFromNBT(@Nonnull NBTTagCompound tag) {
        super.readFromNBT(tag);
        lootTable = tag.hasKey("LootTable", 8) ? new ResourceLocation(tag.getString("LootTable")) : null;
        lootSeed = tag.getLong("LootTableSeed");
        inventory.setStackInSlot(0, new ItemStack(tag.getCompoundTag("Item")));
        decorations = readDecorations(tag);
    }

    @Override
    public void handleUpdateTag(@Nonnull NBTTagCompound tag) {
        decorations = readDecorations(tag);
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        return writeDecorations(super.writeToNBT(new NBTTagCompound()), decorations);
    }

    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(pos, 0, getUpdateTag());
    }

    @Override
    public void onDataPacket(@Nonnull NetworkManager network, SPacketUpdateTileEntity packet) {
        handleUpdateTag(packet.getNbtCompound());
    }

    public interface LootAccess {
        /**
         * The server whose loot tables and context this private pot uses. Null leaves its loot unopened.
         */
        @Nullable
        WorldServer potLootWorld(TileEntityDecoratedPot pot);
    }
}
