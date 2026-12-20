package xy177.farmersfuturedelight.common.inventory;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IContainerListener;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import xy177.farmersfuturedelight.common.tile.TileEntityCrafter;

public final class ContainerCrafter extends Container {
    private static final int PLAYER_END = TileEntityCrafter.SLOTS + 36;
    private static final int DISABLED_FIELD = 0;
    private static final int POWERED_FIELD = 1;

    private final TileEntityCrafter crafter;
    private final boolean client;
    private final InventoryBasic preview = new InventoryBasic("Crafter result", false, 1);
    private int disabled;
    private boolean powered;

    public ContainerCrafter(InventoryPlayer player, TileEntityCrafter crafter) {
        this.crafter = crafter;
        client = player.player.world.isRemote;
        IInventory inputs = client ? new InventoryBasic("Crafter", false, TileEntityCrafter.SLOTS) : crafter;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int index = row * 3 + col;
                addSlotToContainer(new Slot(inputs, index, 26 + col * 18, 17 + row * 18) {
                    @Override
                    public boolean isItemValid(ItemStack stack) {
                        return !isDisabled(index);
                    }
                });
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlotToContainer(new Slot(player, 9 + row * 9 + col, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) addSlotToContainer(new Slot(player, col, 8 + col * 18, 142));
        addSlotToContainer(new Slot(preview, 0, 134, 35) {
            @Override
            public boolean isItemValid(ItemStack stack) {
                return false;
            }

            @Override
            public boolean canTakeStack(EntityPlayer player) {
                return false;
            }
        });
        if (!client) {
            disabled = crafter.disabledSlots();
            powered = crafter.isTriggered();
            updatePreview();
        }
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return crafter.isUsableByPlayer(player);
    }

    public boolean isDisabled(int index) {
        return ((client ? disabled : crafter.disabledSlots()) & 1 << index) != 0;
    }

    public boolean isPowered() {
        return client ? powered : crafter.isTriggered();
    }

    @Override
    public boolean enchantItem(EntityPlayer player, int button) {
        if (button < 0 || button >= 2 * TileEntityCrafter.SLOTS || player.isSpectator()
                || !canInteractWith(player)) return false;
        boolean enable = button >= TileEntityCrafter.SLOTS;
        int index = enable ? button - TileEntityCrafter.SLOTS : button;
        if (!client) return crafter.setSlotDisabled(index, !enable);
        if (getSlot(index).getHasStack()) return false;
        int mask = 1 << index;
        disabled = enable ? disabled & ~mask : disabled | mask;
        return true;
    }

    @Override
    public void addListener(IContainerListener listener) {
        super.addListener(listener);
        listener.sendWindowProperty(this, DISABLED_FIELD, crafter.disabledSlots());
        listener.sendWindowProperty(this, POWERED_FIELD, crafter.isTriggered() ? 1 : 0);
    }

    @Override
    public void detectAndSendChanges() {
        if (!client) {
            for (int i = 0; i < TileEntityCrafter.SLOTS; i++) {
                if (!ItemStack.areItemStacksEqual(inventoryItemStacks.get(i), getSlot(i).getStack())) {
                    updatePreview();
                    break;
                }
            }
            int nextDisabled = crafter.disabledSlots();
            boolean nextPowered = crafter.isTriggered();
            for (IContainerListener listener : listeners) {
                if (nextDisabled != disabled) listener.sendWindowProperty(this, DISABLED_FIELD, nextDisabled);
                if (nextPowered != powered) listener.sendWindowProperty(this, POWERED_FIELD, nextPowered ? 1 : 0);
            }
            disabled = nextDisabled;
            powered = nextPowered;
        }
        super.detectAndSendChanges();
    }

    @Override
    public void updateProgressBar(int id, int value) {
        if (id == DISABLED_FIELD) disabled = value;
        if (id == POWERED_FIELD) powered = value != 0;
    }

    public void updatePreview() {
        preview.setInventorySlotContents(0, crafter.preview());
    }

    @Override
    public boolean canDragIntoSlot(Slot slot) {
        return slot.inventory != preview;
    }

    @Override
    public boolean canMergeSlot(ItemStack stack, Slot slot) {
        return slot.inventory != preview;
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        if (index < 0 || index >= PLAYER_END) return ItemStack.EMPTY;
        Slot slot = getSlot(index);
        if (!slot.getHasStack()) return ItemStack.EMPTY;

        ItemStack stack = slot.getStack();
        ItemStack original = stack.copy();
        boolean fromCrafter = index < TileEntityCrafter.SLOTS;
        boolean moved = fromCrafter ? mergeItemStack(stack, TileEntityCrafter.SLOTS, PLAYER_END, true)
                : mergeItemStack(stack, 0, TileEntityCrafter.SLOTS, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.putStack(ItemStack.EMPTY);
        else slot.onSlotChanged();
        slot.onTake(player, stack);
        return original;
    }
}
