package xy177.farmersfuturedelight.common.item;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.block.Block;
import net.minecraft.block.BlockShulkerBox;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;
import net.minecraft.stats.StatList;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class ItemBundle extends Item {
    private static final int CAPACITY = 64;
    private static final int MAX_PREVIEW_STACKS = 12;
    private static final int USE_DURATION = 200;
    private static final double ROUNDING = 1.0E-8;
    private static final String ITEMS = "Items";
    private static final String SELECTION = "SelectedItem";

    public ItemBundle() {
        setMaxStackSize(1);
        setHasSubtypes(true);
    }

    public static boolean isBundle(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof ItemBundle;
    }

    @Override
    public String getUnlocalizedName(ItemStack stack) {
        int color = stack.getMetadata() - 1;
        return color >= 0 && color < 16 ? getUnlocalizedName() + "." + EnumDyeColor.byMetadata(color).getName()
                : getUnlocalizedName();
    }

    @Override
    public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (isInCreativeTab(tab)) {
            for (int color = 0; color <= 16; color++) items.add(new ItemStack(this, 1, color));
        }
    }

    public static List<ItemStack> contents(ItemStack bundle) {
        List<ItemStack> stacks = new ArrayList<>();
        NBTTagCompound tag = bundle.getTagCompound();
        if (tag != null) {
            NBTTagList items = tag.getTagList(ITEMS, 10);
            for (int index = 0; index < items.tagCount(); index++) {
                ItemStack stack = new ItemStack(items.getCompoundTagAt(index));
                if (!stack.isEmpty()) stacks.add(stack);
            }
        }
        return stacks;
    }

    private static void saveContents(ItemStack bundle, List<ItemStack> stacks, int selected) {
        NBTTagCompound tag = bundle.getTagCompound();
        if (stacks.isEmpty()) {
            if (tag != null) {
                tag.removeTag(ITEMS);
                tag.removeTag(SELECTION);
                if (tag.hasNoTags()) bundle.setTagCompound(null);
            }
            return;
        }
        if (tag == null) {
            tag = new NBTTagCompound();
            bundle.setTagCompound(tag);
        }
        NBTTagList items = new NBTTagList();
        for (ItemStack stack : stacks) items.appendTag(stack.writeToNBT(new NBTTagCompound()));
        tag.setTag(ITEMS, items);
        setSelection(tag, selected);
    }

    private static double unitWeight(ItemStack stack) {
        if (isBundle(stack)) return 4.0 + weight(contents(stack));
        NBTTagCompound blockData = stack.getSubCompound("BlockEntityTag");
        if (blockData != null && blockData.getTagList("Bees", 10).tagCount() > 0) return CAPACITY;
        return (double) CAPACITY / MathHelper.clamp(stack.getMaxStackSize(), 1, CAPACITY);
    }

    private static double weight(List<ItemStack> stacks) {
        double total = 0;
        for (ItemStack stack : stacks) total += unitWeight(stack) * stack.getCount();
        return total;
    }

    private static int insertable(List<ItemStack> stacks, ItemStack stack) {
        if (stack.isEmpty() || Block.getBlockFromItem(stack.getItem()) instanceof BlockShulkerBox) return 0;
        return MathHelper.clamp(MathHelper.floor((CAPACITY - weight(stacks) + ROUNDING) / unitWeight(stack)),
                0, stack.getCount());
    }

    private static void insert(ItemStack bundle, List<ItemStack> stacks, ItemStack stack, int count) {
        int selection = selected(bundle, stacks.size());
        for (int index = 0; index < stacks.size(); index++) {
            ItemStack stored = stacks.get(index);
            if (!ItemStack.areItemsEqual(stored, stack) || !ItemStack.areItemStackTagsEqual(stored, stack)) continue;
            if (stored.getCount() + count > stored.getMaxStackSize()) continue;
            stacks.remove(index);
            stored.grow(count);
            stacks.add(0, stored);
            saveContents(bundle, stacks, selection);
            return;
        }
        ItemStack stored = stack.copy();
        stored.setCount(count);
        stacks.add(0, stored);
        saveContents(bundle, stacks, selection);
    }

    private static ItemStack remove(ItemStack bundle, List<ItemStack> stacks, int index, int count) {
        ItemStack stored = stacks.get(index);
        ItemStack extracted = stored.splitStack(count);
        stacks.remove(index);
        if (!stored.isEmpty()) stacks.add(0, stored);
        saveContents(bundle, stacks, -1);
        return extracted;
    }

    public static int previewSize(int size) {
        int limit = size <= MAX_PREVIEW_STACKS ? MAX_PREVIEW_STACKS : MAX_PREVIEW_STACKS - 1;
        return Math.min(size, limit - (4 - size % 4) % 4);
    }

    public static int progressWidth(List<ItemStack> stacks) {
        return MathHelper.clamp(MathHelper.floor((weight(stacks) + ROUNDING) * 94.0D / CAPACITY), 0, 94);
    }

    public static int selected(ItemStack bundle, int size) {
        NBTTagCompound tag = bundle.getTagCompound();
        if (tag == null || !tag.hasKey(SELECTION, 3)) return -1;
        int selected = tag.getInteger(SELECTION);
        return selected >= 0 && selected < previewSize(size) ? selected : -1;
    }

    public static ItemStack selectedStack(ItemStack bundle) {
        if (!isBundle(bundle) || !bundle.hasTagCompound() || !bundle.getTagCompound().hasKey(SELECTION, 3)) {
            return ItemStack.EMPTY;
        }
        List<ItemStack> stacks = contents(bundle);
        int index = selected(bundle, stacks.size());
        return index < 0 ? ItemStack.EMPTY : stacks.get(index);
    }

    public static boolean select(ItemStack bundle, int index) {
        if (!isBundle(bundle)) return false;
        NBTTagCompound tag = bundle.getTagCompound();
        if (tag == null || index < -1) return false;
        if (index < 0) {
            if (!tag.hasKey(SELECTION)) return false;
        } else if (index >= previewSize(contents(bundle).size())
                || (tag.hasKey(SELECTION, 3) && tag.getInteger(SELECTION) == index)) {
            return false;
        }
        setSelection(tag, index);
        return true;
    }

    private static void setSelection(NBTTagCompound tag, int index) {
        if (index < 0) tag.removeTag(SELECTION);
        else tag.setInteger(SELECTION, index);
    }

    private static int selectedOrFirst(ItemStack bundle, int size) {
        int selected = selected(bundle, size);
        return selected < 0 ? 0 : selected;
    }

    @Nullable
    public static ItemStack handleSlotClick(Container container, int slotNumber, int button, ClickType type,
                                            EntityPlayer player) {
        if (player.isSpectator()
                || slotNumber < 0 || slotNumber >= container.inventorySlots.size()) return null;
        Slot slot = container.getSlot(slotNumber);
        ItemStack cursor = player.inventory.getItemStack();
        ItemStack target = slot.getStack();
        if ((type == ClickType.QUICK_MOVE || type == ClickType.SWAP) && select(target, -1)) slot.onSlotChanged();
        if (type != ClickType.PICKUP || (button != 0 && button != 1)) return null;
        if (isBundle(cursor)) {
            List<ItemStack> stacks = contents(cursor);
            if (button == 0 && !target.isEmpty()) {
                int count = insertable(stacks, target);
                if (count > 0 && slot.canTakeStack(player)
                        && (count == target.getCount() || slot.isItemValid(target))) {
                    ItemStack taken = slot.decrStackSize(count);
                    if (!taken.isEmpty()) {
                        insert(cursor, stacks, taken, taken.getCount());
                        slot.onTake(player, taken);
                        playSound(player, FFDSounds.BUNDLE_INSERT);
                    }
                } else {
                    playSound(player, FFDSounds.BUNDLE_INSERT_FAIL);
                }
                return ItemStack.EMPTY;
            }
            if (button == 1 && target.isEmpty()) {
                if (!stacks.isEmpty()) {
                    int index = selectedOrFirst(cursor, stacks.size());
                    ItemStack first = stacks.get(index);
                    int count = slot.isItemValid(first) ? Math.min(first.getCount(), slot.getItemStackLimit(first)) : 0;
                    if (count > 0) {
                        boolean wholeStack = count == first.getCount();
                        slot.putStack(remove(cursor, stacks, index, count));
                        if (wholeStack) playSound(player, FFDSounds.BUNDLE_REMOVE_ONE);
                    } else {
                        select(cursor, -1);
                    }
                }
                return ItemStack.EMPTY;
            }
        }
        if (isBundle(target)) {
            if (button == 0 && cursor.isEmpty() && select(target, -1)) slot.onSlotChanged();
            List<ItemStack> stacks = contents(target);
            if (button == 0 && !cursor.isEmpty()) {
                int count = slot.canTakeStack(player) && slot.isItemValid(target) ? insertable(stacks, cursor) : 0;
                if (count > 0) {
                    insert(target, stacks, cursor, count);
                    cursor.shrink(count);
                    slot.onSlotChanged();
                    playSound(player, FFDSounds.BUNDLE_INSERT);
                } else {
                    playSound(player, FFDSounds.BUNDLE_INSERT_FAIL);
                }
                return ItemStack.EMPTY;
            }
            if (button == 1 && cursor.isEmpty()) {
                if (!stacks.isEmpty() && slot.canTakeStack(player) && slot.isItemValid(target)) {
                    int index = selectedOrFirst(target, stacks.size());
                    player.inventory.setItemStack(remove(target, stacks, index, stacks.get(index).getCount()));
                    slot.onSlotChanged();
                    playSound(player, FFDSounds.BUNDLE_REMOVE_ONE);
                } else if (select(target, -1)) {
                    slot.onSlotChanged();
                }
                return ItemStack.EMPTY;
            }
            if (select(target, -1)) slot.onSlotChanged();
        }
        return null;
    }

    private static void playSound(EntityPlayer player, SoundEvent sound) {
        if (!player.world.isRemote) {
            boolean transfer = sound != FFDSounds.BUNDLE_INSERT_FAIL;
            player.world.playSound(null, player.posX, player.posY, player.posZ, sound, SoundCategory.PLAYERS,
                    transfer ? 0.8F : 1.0F, transfer ? 0.8F + player.world.rand.nextFloat() * 0.4F : 1.0F);
        }
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        player.setActiveHand(hand);
        return new ActionResult<>(EnumActionResult.SUCCESS, player.getHeldItem(hand));
    }

    @Override
    public int getMaxItemUseDuration(ItemStack stack) {
        return USE_DURATION;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem()
                || oldStack.getMetadata() != newStack.getMetadata();
    }

    @Override
    public boolean canContinueUsing(ItemStack oldStack, ItemStack newStack) {
        return ItemStack.areItemsEqual(oldStack, newStack);
    }

    @Override
    public void onUsingTick(ItemStack bundle, EntityLivingBase living, int remaining) {
        if (living.world.isRemote || !(living instanceof EntityPlayer)
                || (remaining != USE_DURATION && (remaining >= USE_DURATION - 10 || remaining % 2 != 0))) return;
        List<ItemStack> stacks = contents(bundle);
        if (stacks.isEmpty()) return;
        EntityPlayer player = (EntityPlayer) living;
        int index = selectedOrFirst(bundle, stacks.size());
        if (player.dropItem(stacks.get(index), true, false) != null) {
            stacks.remove(index);
            saveContents(bundle, stacks, -1);
            playSound(player, FFDSounds.BUNDLE_REMOVE_ONE);
            playSound(player, FFDSounds.BUNDLE_DROP_CONTENTS);
            player.addStat(StatList.getObjectUseStats(this));
        }
    }

    @Override
    public boolean showDurabilityBar(ItemStack stack) {
        return !contents(stack).isEmpty();
    }

    @Override
    public double getDurabilityForDisplay(ItemStack stack) {
        double fullness = MathHelper.clamp(weight(contents(stack)) / CAPACITY, 0.0D, 1.0D);
        return 1.0D - (1 + MathHelper.floor(12.0D * fullness)) / 13.0D;
    }

    @Override
    public int getRGBDurabilityForDisplay(ItemStack stack) {
        return weight(contents(stack)) >= CAPACITY - ROUNDING ? 0xFF5454 : 0x7087FF;
    }

}
