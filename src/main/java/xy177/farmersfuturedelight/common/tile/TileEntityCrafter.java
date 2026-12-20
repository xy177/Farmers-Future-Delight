package xy177.farmersfuturedelight.common.tile;

import net.minecraft.dispenser.BehaviorDefaultDispenseItem;
import net.minecraft.dispenser.PositionImpl;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraft.tileentity.TileEntityLockableLoot;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.VanillaInventoryCodeHooks;
import org.apache.commons.lang3.tuple.Pair;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.advancement.FFDAdvancements;
import xy177.farmersfuturedelight.common.inventory.ContainerCrafter;
import xy177.farmersfuturedelight.common.registry.FFDItems;

public final class TileEntityCrafter extends TileEntityLockableLoot implements ITickable {
    public static final int SLOTS = 9;
    public static final int SUCCESS_EVENT = 0;
    public static final int FAILURE_EVENT = 1;
    private static final int TRIGGERED = 1;
    private static final int CRAFTING = 2;
    private static final Container RECIPE_CONTAINER = new Container() {
        @Override
        public boolean canInteractWith(EntityPlayer player) {
            return false;
        }
    };

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private volatile int visualState;
    private int disabledSlots;
    private int craftingTicks;

    @Override
    public void update() {
        if (!world.isRemote && craftingTicks > 0 && --craftingTicks == 0) {
            updateVisualState(visualState & ~CRAFTING);
        }
    }

    public boolean isTriggered() {
        return (visualState & TRIGGERED) != 0;
    }

    public boolean isCrafting() {
        return (visualState & CRAFTING) != 0;
    }

    public void setTriggered(boolean powered) {
        updateVisualState(powered ? visualState | TRIGGERED : 0);
    }

    public void updateVisualState(int state) {
        if (visualState == state) return;
        visualState = state;
        markDirty();
        world.notifyBlockUpdate(pos, world.getBlockState(pos), world.getBlockState(pos), 2);
    }

    public int disabledSlots() {
        return disabledSlots;
    }

    public boolean setSlotDisabled(int slot, boolean disabled) {
        if (slot < 0 || slot >= SLOTS || !getStackInSlot(slot).isEmpty()) return false;
        int mask = 1 << slot;
        int updated = disabled ? disabledSlots | mask : disabledSlots & ~mask;
        if (updated != disabledSlots) {
            disabledSlots = updated;
            markDirty();
        }
        return true;
    }

    public int comparatorPower() {
        int count = Integer.bitCount(disabledSlots);
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) count++;
        }
        return count;
    }

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack offered) {
        if ((disabledSlots & (1 << slot)) != 0) return false;
        ItemStack current = getStackInSlot(slot);
        if (current.isEmpty()) return true;
        int count = current.getCount();
        if (count >= current.getMaxStackSize()) return false;
        for (int later = slot + 1; later < SLOTS; later++) {
            if ((disabledSlots & (1 << later)) != 0) continue;
            ItemStack next = getStackInSlot(later);
            if (next.isEmpty() || next.getCount() < count && ItemHandlerHelper.canItemStacksStack(next, current)) {
                return false;
            }
        }
        return true;
    }

    public ItemStack preview() {
        InventoryCrafting grid = recipeGrid();
        IRecipe recipe = CraftingManager.findMatchingRecipe(grid, world);
        return recipe == null ? ItemStack.EMPTY : recipe.getCraftingResult(grid);
    }

    public void craft(EnumFacing front) {
        InventoryCrafting grid = recipeGrid();
        IRecipe recipe = CraftingManager.findMatchingRecipe(grid, world);
        ItemStack result = recipe == null ? ItemStack.EMPTY : recipe.getCraftingResult(grid);
        if (result.isEmpty()) {
            world.addBlockEvent(pos, getBlockType(), FAILURE_EVENT, 0);
            return;
        }

        craftingTicks = 6;
        updateVisualState(visualState | CRAFTING);
        boolean ejected = eject(result, front);
        for (ItemStack remainder : recipe.getRemainingItems(grid)) {
            if (!remainder.isEmpty()) ejected |= eject(remainder, front);
        }
        if (ejected && result.getItem() == FFDItems.CRAFTER) {
            AxisAlignedBB nearby = new AxisAlignedBB(pos).grow(8.0D);
            for (EntityPlayerMP player : world.getEntitiesWithinAABB(EntityPlayerMP.class, nearby)) {
                FFDAdvancements.CRAFTER_CRAFTED_CRAFTER.trigger(player);
            }
        }
        for (int slot = 0; slot < SLOTS; slot++) {
            ItemStack stack = items.get(slot);
            if (stack.isEmpty()) continue;
            stack.shrink(1);
            if (stack.isEmpty()) items.set(slot, ItemStack.EMPTY);
        }
        markDirty();
    }

    public boolean eject(ItemStack stack, EnumFacing front) {
        BlockPos target = pos.offset(front);
        double x = target.getX() + 0.5D;
        double y = target.getY() + 0.5D;
        double z = target.getZ() + 0.5D;
        EnumFacing side = front.getOpposite();
        ItemStack leftover = stack.copy();
        IInventory inventory = TileEntityHopper.getInventoryAtPosition(world, x, y, z);
        if (inventory instanceof TileEntityCrafter) {
            while (!leftover.isEmpty()) {
                ItemStack one = ItemHandlerHelper.copyStackWithSize(leftover, 1);
                if (!TileEntityHopper.putStackInInventoryAllSlots(this, inventory, one, side).isEmpty()) break;
                leftover.shrink(1);
            }
        } else if (inventory != null) {
            leftover = TileEntityHopper.putStackInInventoryAllSlots(this, inventory, leftover, side);
        } else {
            Pair<IItemHandler, Object> handler = VanillaInventoryCodeHooks.getItemHandler(world, x, y, z, side);
            if (handler != null) leftover = ItemHandlerHelper.insertItemStacked(handler.getLeft(), leftover, false);
        }
        if (leftover.isEmpty()) return false;

        PositionImpl outlet = new PositionImpl(x - 0.3D * front.getFrontOffsetX(),
                y - 0.3D * front.getFrontOffsetY(), z - 0.3D * front.getFrontOffsetZ());
        BehaviorDefaultDispenseItem.doDispense(world, leftover, 6, front, outlet);
        world.addBlockEvent(pos, getBlockType(), SUCCESS_EVENT, front.getIndex());
        return true;
    }

    public InventoryCrafting recipeGrid() {
        InventoryCrafting grid = new InventoryCrafting(RECIPE_CONTAINER, 3, 3);
        for (int slot = 0; slot < SLOTS; slot++) grid.setInventorySlotContents(slot, getStackInSlot(slot));
        return grid;
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    public int getSizeInventory() {
        return SLOTS;
    }

    @Override
    public int getInventoryStackLimit() {
        return 64;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack item : items) {
            if (!item.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public String getName() {
        return hasCustomName() ? customName : "container.farmers_future_delight.crafter";
    }

    @Override
    public String getGuiID() {
        return FarmerFutureDelight.MODID + ":crafter";
    }

    @Override
    public Container createContainer(InventoryPlayer inventory, EntityPlayer player) {
        return new ContainerCrafter(inventory, this);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        if (!checkLootAndWrite(tag)) ItemStackHelper.saveAllItems(tag, items);
        if (hasCustomName()) tag.setString("CustomName", customName);
        tag.setInteger("DisabledSlots", disabledSlots);
        tag.setInteger("VisualState", visualState);
        tag.setInteger("CraftingTicks", craftingTicks);
        return tag;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        items.clear();
        if (!checkLootAndRead(tag)) ItemStackHelper.loadAllItems(tag, items);
        customName = tag.hasKey("CustomName", 8) ? tag.getString("CustomName") : null;
        disabledSlots = tag.getInteger("DisabledSlots") & 511;
        for (int slot = 0; slot < SLOTS; slot++) {
            if (!items.get(slot).isEmpty()) disabledSlots &= ~(1 << slot);
        }
        visualState = tag.getInteger("VisualState") & (TRIGGERED | CRAFTING);
        craftingTicks = tag.getInteger("CraftingTicks");
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        NBTTagCompound tag = super.writeToNBT(new NBTTagCompound());
        tag.setInteger("VisualState", visualState);
        if (hasCustomName()) tag.setString("CustomName", customName);
        return tag;
    }

    @Override
    public void handleUpdateTag(NBTTagCompound tag) {
        super.readFromNBT(tag);
        visualState = tag.getInteger("VisualState");
        customName = tag.hasKey("CustomName", 8) ? tag.getString("CustomName") : null;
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
