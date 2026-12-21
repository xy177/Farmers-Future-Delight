package xy177.farmersfuturedelight.common;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDCustomRawOres;
import xy177.farmersfuturedelight.common.registry.FFDDeepslateOreCompat;
import xy177.farmersfuturedelight.common.registry.FFDEnchantments;
import xy177.farmersfuturedelight.common.registry.FFDItems;

import java.util.Collections;
import java.util.List;

public final class FFDCreativeTab extends FFDDeferredCreativeTab {
    public static final FFDCreativeTab INSTANCE = new FFDCreativeTab();

    private FFDCreativeTab() {
        super(FarmerFutureDelight.MODID);
    }

    @Override
    public ItemStack getTabIconItem() {
        ItemStack berries = FFDItems.effectiveStack(FFDItems.SWEET_BERRIES);
        return berries.isEmpty() ? new ItemStack(Items.APPLE) : berries;
    }

    @Override
    public void displayAllRelevantItems(NonNullList<ItemStack> items) {
        super.displayAllRelevantItems(items);
        items.removeIf(stack -> !FFDItems.shouldDisplayInCreativeTab(stack));
        addRegisteredTridentEnchantmentBooks(items);
        addRegisteredEnchantmentBooks(items, FFDEnchantments.DENSITY);
        addRegisteredEnchantmentBooks(items, FFDEnchantments.BREACH);
        addRegisteredEnchantmentBooks(items, FFDEnchantments.WIND_BURST);
        regroupDeepslateOres(items);
        regroupRawOres(items);
        regroupWoodItems(items);
    }

    public static void addRegisteredTridentEnchantmentBooks(NonNullList<ItemStack> items) {
        addRegisteredEnchantmentBooks(items, FFDEnchantments.LOYALTY);
        addRegisteredEnchantmentBooks(items, FFDEnchantments.IMPALING);
        addRegisteredEnchantmentBooks(items, FFDEnchantments.RIPTIDE);
        addRegisteredEnchantmentBooks(items, FFDEnchantments.CHANNELING);
    }

    public static void addRegisteredEnchantmentBooks(NonNullList<ItemStack> items,
                                                      Enchantment enchantment) {
        if (enchantment.getRegistryName() == null
                || ForgeRegistries.ENCHANTMENTS.getValue(enchantment.getRegistryName())
                != enchantment) {
            return;
        }
        for (int level = enchantment.getMinLevel(); level <= enchantment.getMaxLevel(); level++) {
            items.add(ItemEnchantedBook.getEnchantedItemStack(
                    new EnchantmentData(enchantment, level)));
        }
    }

    public static void regroupDeepslateOres(NonNullList<ItemStack> items) {
        List<Item> order = new ObjectArrayList<>();
        order.add(FFDItems.COPPER_ORE);
        order.add(FFDItems.DEEPSLATE_COAL_ORE);
        order.add(FFDItems.DEEPSLATE_IRON_ORE);
        order.add(FFDItems.DEEPSLATE_COPPER_ORE);
        order.add(FFDItems.DEEPSLATE_GOLD_ORE);
        order.add(FFDItems.DEEPSLATE_REDSTONE_ORE);
        order.add(FFDItems.DEEPSLATE_LAPIS_ORE);
        order.add(FFDItems.DEEPSLATE_DIAMOND_ORE);
        order.add(FFDItems.DEEPSLATE_EMERALD_ORE);
        order.addAll(FFDDeepslateOreCompat.items());
        regroupItems(items, order);
    }

    public static void regroupWoodItems(NonNullList<ItemStack> items) {
        List<Item> order = new ObjectArrayList<>();
        Collections.addAll(order, FFDItems.CHERRY_LOG, FFDItems.CHERRY_WOOD, FFDItems.STRIPPED_CHERRY_LOG,
                FFDItems.STRIPPED_CHERRY_WOOD, FFDItems.CHERRY_PLANKS, FFDItems.CHERRY_STAIRS, FFDItems.CHERRY_SLAB,
                FFDItems.CHERRY_FENCE, FFDItems.CHERRY_FENCE_GATE, FFDItems.CHERRY_DOOR, FFDItems.CHERRY_TRAPDOOR,
                FFDItems.CHERRY_PRESSURE_PLATE, FFDItems.CHERRY_BUTTON, FFDItems.CHERRY_SIGN);
        Collections.addAll(order, FFDItems.PALE_OAK_LOG, FFDItems.PALE_OAK_WOOD, FFDItems.STRIPPED_PALE_OAK_LOG,
                FFDItems.STRIPPED_PALE_OAK_WOOD, FFDItems.PALE_OAK_PLANKS, FFDItems.PALE_OAK_STAIRS, FFDItems.PALE_OAK_SLAB,
                FFDItems.PALE_OAK_FENCE, FFDItems.PALE_OAK_FENCE_GATE, FFDItems.PALE_OAK_DOOR, FFDItems.PALE_OAK_TRAPDOOR,
                FFDItems.PALE_OAK_PRESSURE_PLATE, FFDItems.PALE_OAK_BUTTON, FFDItems.PALE_OAK_SIGN);
        Collections.addAll(order, FFDItems.POPLAR_LOG, FFDItems.POPLAR_WOOD, FFDItems.STRIPPED_POPLAR_LOG,
                FFDItems.STRIPPED_POPLAR_WOOD, FFDItems.POPLAR_PLANKS, FFDItems.POPLAR_STAIRS, FFDItems.POPLAR_SLAB,
                FFDItems.POPLAR_FENCE, FFDItems.POPLAR_FENCE_GATE, FFDItems.POPLAR_DOOR, FFDItems.POPLAR_TRAPDOOR,
                FFDItems.POPLAR_PRESSURE_PLATE, FFDItems.POPLAR_BUTTON, FFDItems.POPLAR_SIGN);
        Collections.addAll(order, FFDItems.MANGROVE_LOG, FFDItems.MANGROVE_WOOD, FFDItems.STRIPPED_MANGROVE_LOG,
                FFDItems.STRIPPED_MANGROVE_WOOD, FFDItems.MANGROVE_PLANKS, FFDItems.MANGROVE_STAIRS, FFDItems.MANGROVE_SLAB,
                FFDItems.MANGROVE_FENCE, FFDItems.MANGROVE_FENCE_GATE, FFDItems.MANGROVE_DOOR, FFDItems.MANGROVE_TRAPDOOR,
                FFDItems.MANGROVE_PRESSURE_PLATE, FFDItems.MANGROVE_BUTTON, FFDItems.MANGROVE_SIGN);
        Collections.addAll(order, FFDItems.BAMBOO_BLOCK, FFDItems.STRIPPED_BAMBOO_BLOCK, FFDItems.BAMBOO_PLANKS,
                FFDItems.BAMBOO_MOSAIC, FFDItems.BAMBOO_STAIRS, FFDItems.BAMBOO_MOSAIC_STAIRS, FFDItems.BAMBOO_SLAB,
                FFDItems.BAMBOO_MOSAIC_SLAB, FFDItems.BAMBOO_FENCE, FFDItems.BAMBOO_FENCE_GATE, FFDItems.BAMBOO_DOOR,
                FFDItems.BAMBOO_TRAPDOOR, FFDItems.BAMBOO_PRESSURE_PLATE, FFDItems.BAMBOO_BUTTON, FFDItems.BAMBOO_SIGN);
        Collections.addAll(order, FFDItems.FUTURE_BOATS);
        Collections.addAll(order, FFDItems.CRIMSON_STEM, FFDItems.WARPED_STEM);
        Collections.addAll(order, FFDItems.STRIPPED_LOG_ITEMS);
        Collections.addAll(order, FFDItems.STRIPPED_CRIMSON_STEM, FFDItems.STRIPPED_WARPED_STEM,
                FFDItems.CRIMSON_HYPHAE, FFDItems.WARPED_HYPHAE);
        Collections.addAll(order, FFDItems.STRIPPED_WOOD_ITEMS);
        Collections.addAll(order, FFDItems.STRIPPED_CRIMSON_HYPHAE, FFDItems.STRIPPED_WARPED_HYPHAE,
                FFDItems.CRIMSON_PLANKS, FFDItems.WARPED_PLANKS,
                FFDItems.CRIMSON_STAIRS, FFDItems.WARPED_STAIRS,
                FFDItems.CRIMSON_SLAB, FFDItems.WARPED_SLAB,
                FFDItems.CRIMSON_FENCE, FFDItems.WARPED_FENCE,
                FFDItems.CRIMSON_FENCE_GATE, FFDItems.WARPED_FENCE_GATE,
                FFDItems.CRIMSON_DOOR, FFDItems.WARPED_DOOR);
        Collections.addAll(order, FFDItems.OVERWORLD_TRAPDOOR_ITEMS);
        Collections.addAll(order, FFDItems.CRIMSON_TRAPDOOR, FFDItems.WARPED_TRAPDOOR);
        Collections.addAll(order, FFDItems.OVERWORLD_BUTTON_ITEMS);
        Collections.addAll(order, FFDItems.CRIMSON_BUTTON, FFDItems.WARPED_BUTTON);
        Collections.addAll(order, FFDItems.OVERWORLD_PRESSURE_PLATE_ITEMS);
        Collections.addAll(order, FFDItems.CRIMSON_PRESSURE_PLATE, FFDItems.WARPED_PRESSURE_PLATE);
        regroupItems(items, order);
    }

    public static void regroupItems(NonNullList<ItemStack> items, List<Item> order) {
        List<ItemStack> grouped = new ObjectArrayList<>();
        int firstIndex = -1;
        int itemCountBeforeGrouping = items.size();
        Object[] itemArray = order instanceof ObjectArrayList ? ((ObjectArrayList<?>) order).elements() : null;
        int itemCount = order.size();
        for (int itemIndex = 0; itemIndex < itemCount; itemIndex++) {
            Item item = itemArray == null ? order.get(itemIndex) : (Item) itemArray[itemIndex];
            for (int index = 0; index < itemCountBeforeGrouping; index++) {
                if (items.get(index).getItem() == item) {
                    if (firstIndex < 0 || index < firstIndex) {
                        firstIndex = index;
                    }
                    grouped.add(items.get(index));
                    break;
                }
            }
        }
        if (firstIndex < 0) {
            return;
        }
        items.removeIf(stack -> order.contains(stack.getItem()));
        items.addAll(firstIndex, grouped);
    }

    public static void regroupRawOres(NonNullList<ItemStack> items) {
        List<ItemStack> rawOres = new ObjectArrayList<>();
        List<ItemStack> rawOreBlocks = new ObjectArrayList<>();
        int firstRawIndex = -1;
        for (int i = 0, count = items.size(); i < count; i++) {
            Item item = items.get(i).getItem();
            if (isRawOre(item)) {
                if (firstRawIndex < 0) {
                    firstRawIndex = i;
                }
                rawOres.add(items.get(i));
            } else if (isRawOreBlock(item)) {
                if (firstRawIndex < 0) {
                    firstRawIndex = i;
                }
                rawOreBlocks.add(items.get(i));
            }
        }
        if (firstRawIndex < 0) {
            return;
        }
        items.removeIf(stack -> isRawOre(stack.getItem()) || isRawOreBlock(stack.getItem()));
        items.addAll(firstRawIndex, rawOres);
        items.addAll(firstRawIndex + rawOres.size(), rawOreBlocks);
    }

    public static boolean isRawOre(Item item) {
        for (Item rawOre : FFDItems.RAW_ORE_ITEMS) {
            if (item == rawOre) {
                return true;
            }
        }
        for (FFDCustomRawOres.Entry entry : FFDCustomRawOres.entries()) {
            if (item == entry.item()) {
                return true;
            }
        }
        return false;
    }

    public static boolean isRawOreBlock(Item item) {
        for (Item rawOreBlock : FFDItems.RAW_ORE_BLOCK_ITEMS) {
            if (item == rawOreBlock) {
                return true;
            }
        }
        for (FFDCustomRawOres.Entry entry : FFDCustomRawOres.entries()) {
            if (item == entry.blockItem()) {
                return true;
            }
        }
        return false;
    }
}
