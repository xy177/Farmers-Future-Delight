package xy177.farmersfuturedelight.client;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemBucket;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemMonsterPlacer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.fluids.UniversalBucket;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.FFDDeferredCreativeTab;
import xy177.farmersfuturedelight.common.raid.FFDRaidCaptains;
import xy177.farmersfuturedelight.common.worldgen.FFDStructureBanners;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID, value = Side.CLIENT)
public final class FFDCreativeInventory {
    private static final CreativeTabs[] ORIGINALS = {CreativeTabs.BUILDING_BLOCKS, CreativeTabs.DECORATIONS,
            CreativeTabs.REDSTONE, CreativeTabs.TRANSPORTATION, CreativeTabs.MISC, CreativeTabs.TOOLS,
            CreativeTabs.COMBAT, CreativeTabs.FOOD, CreativeTabs.BREWING};
    private static final String[] CATEGORIES = {"building_blocks", "colored_blocks", "natural_blocks",
            "functional_blocks", "redstone_blocks", "tools_and_utilities", "combat", "food_and_drinks",
            "ingredients", "spawn_eggs"};
    private static final CreativeTabs[] MODERN_TABS = {CreativeTabs.BUILDING_BLOCKS, CreativeTabs.DECORATIONS,
            CreativeTabs.TRANSPORTATION, CreativeTabs.MISC, CreativeTabs.REDSTONE, CreativeTabs.TOOLS,
            CreativeTabs.COMBAT, CreativeTabs.FOOD, CreativeTabs.BREWING};
    private static final String[] WOODS = {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak"};
    private static final String[] COLORS = {"white", "orange", "magenta", "light_blue", "yellow", "lime",
            "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"};
    private static final Map<String, Map<String, Integer>> RANKS = indexRanks(loadOrder("creative_inventory_order.json"));
    private static final Map<String, List<String>> GROUPS = indexGroups(RANKS);
    private static final Map<String, Map<String, Integer>> CLASSIC_RANKS =
            indexRanks(loadOrder("classic_creative_inventory_order.json"));
    private static final String[] CLASSIC_NAMES = {"building_blocks", "decorations", "redstone", "transportation",
            "misc", "tools", "combat", "food", "brewing"};
    private static FFDDeferredCreativeTab spawnEggs;
    private static boolean gathering;
    private static boolean initializing;
    private static List<Entry> initializationSource;
    private static List<CreativeTabs> extraTabsSnapshot = Collections.emptyList();
    private static List<CreativeTabs> firstPageSnapshot = Collections.emptyList();
    private static Map<CreativeTabs, Integer> extraTabIndices = Collections.emptyMap();
    private static Map<CreativeTabs, Integer> tabPages = Collections.emptyMap();
    private static CreativeTabs[] creativeTabsSnapshot;
    private static FFDConfig.CreativeInventoryMode snapshotMode;
    private static boolean ffdHasItemsSnapshot;
    private static boolean spawnEggsHasItemsSnapshot;
    private static boolean tabSnapshotReady;
    private static long tabSnapshotGeneration;

    private FFDCreativeInventory() {
    }

    public static boolean modern() {
        return FFDConfig.creativeInventoryMode == FFDConfig.CreativeInventoryMode.MODERN;
    }

    public static void install() {
        if (modern() && spawnEggs == null) {
            spawnEggs = new FFDDeferredCreativeTab("farmers_future_delight.spawn_eggs") {
                @Override
                public ItemStack getTabIconItem() {
                    ItemStack egg = new ItemStack(Items.SPAWN_EGG);
                    ItemMonsterPlacer.applyEntityIdToItemStack(egg, new ResourceLocation("minecraft", "creeper"));
                    return egg;
                }

                @Override
                public void displayAllRelevantItems(NonNullList<ItemStack> items) {
                    afterDisplay(this, items);
                }
            };
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void open(GuiOpenEvent event) {
        if (event.getGui() != null && event.getGui().getClass() == GuiContainerCreative.class) {
            event.setGui(new GuiModernCreativeInventory(Minecraft.getMinecraft().player));
        }
    }

    static void initialize(Runnable initializeGui) {
        initializing = true;
        try {
            refreshTabSnapshot();
            initializeGui.run();
        } finally {
            initializationSource = null;
            initializing = false;
        }
    }

    public static void appendSourceItem(Item item, CreativeTabs tab, NonNullList<ItemStack> items) {
        if (FFDConfig.creativeInventoryMode != FFDConfig.CreativeInventoryMode.MOD_TAB
                && (tab == FFDCreativeTab.INSTANCE || Arrays.asList(ORIGINALS).contains(tab))) {
            FFDCreativeInventoryCache.append(item, tab, items);
        } else {
            item.getSubItems(tab, items);
        }
    }

    @SubscribeEvent
    public static void saveSourceCache(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) FFDCreativeInventoryCache.save();
    }

    public static void afterDisplay(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (gathering || FFDConfig.creativeInventoryMode == FFDConfig.CreativeInventoryMode.MOD_TAB) return;
        if (tab == FFDCreativeTab.INSTANCE) {
            items.removeIf(stack -> managed(stack) && (modern() ? !categories(stack).isEmpty()
                    : classicTab(stack) != FFDCreativeTab.INSTANCE));
            return;
        }
        if (modern()) {
            int category = modernIndex(tab);
            if (category < 0) return;
            List<Entry> selected = new ArrayList<>();
            Map<Item, List<ItemStack>> seen = new IdentityHashMap<>();
            for (Entry entry : modernSource()) {
                if (belongsToModernTab(entry, tab, CATEGORIES[category]) && rememberUnique(seen, entry.stack)) {
                    entry.sortRank = rank(entry.id, CATEGORIES[category]);
                    selected.add(entry);
                }
            }
            selected.sort(Comparator.comparingInt(entry -> entry.sortRank));
            items.clear();
            for (Entry entry : selected) items.add(entry.stack);
        } else if (Arrays.asList(ORIGINALS).contains(tab)) {
            List<ItemStack> additions = new ArrayList<>();
            for (Entry entry : collect(false)) if (managed(entry.stack) && classicTab(entry.stack) == tab) additions.add(entry.stack);
            insertClassic(tab, items, additions);
        }
    }

    public static boolean belongsToModernTab(Entry entry, CreativeTabs tab, String category) {
        if ("minecraft".equals(entry.namespace) || FarmerFutureDelight.MODID.equals(entry.namespace)) {
            List<String> groups = entry.categories();
            return groups.contains(category) || groups.isEmpty() && "minecraft".equals(entry.namespace)
                    && modernDestination(entry.tab) == tab;
        }
        return displayTab(entry.tab, entry.stack) == tab;
    }

    public static List<Entry> modernSource() {
        if (!initializing) return collect(true);
        if (initializationSource == null) initializationSource = collect(true);
        return initializationSource;
    }

    public static boolean calculateHasItems(CreativeTabs tab) {
        if (tab == null) return false;
        NonNullList<ItemStack> items = NonNullList.create();
        tab.displayAllRelevantItems(items);
        for (ItemStack stack : items) if (!stack.isEmpty()) return true;
        return false;
    }

    public static void refreshTabSnapshot() {
        install();
        FFDCreativeInventoryCache.prepare();
        ffdHasItemsSnapshot = calculateHasItems(FFDCreativeTab.INSTANCE);
        spawnEggsHasItemsSnapshot = modern() && !gathering && modernSource().stream()
                .anyMatch(entry -> belongsToModernTab(entry, spawnEggs, "spawn_eggs"));
        CreativeTabs[] previousTabs = CreativeTabs.CREATIVE_TAB_ARRAY;
        FFDCreativeTab.INSTANCE.setRegistered(ffdHasItemsSnapshot);
        if (spawnEggs != null) spawnEggs.setRegistered(spawnEggsHasItemsSnapshot);
        if (previousTabs != CreativeTabs.CREATIVE_TAB_ARRAY) {
            initializationSource = null;
            GuiModernCreativeInventory.restoreSelection(previousTabs);
        }
        List<CreativeTabs> firstPage = new ArrayList<>();
        if (modern()) {
            Collections.addAll(firstPage, MODERN_TABS);
            if (spawnEggsHasItemsSnapshot) firstPage.add(spawnEggs);
            Collections.addAll(firstPage, CreativeTabs.HOTBAR, CreativeTabs.SEARCH, CreativeTabs.INVENTORY);
        } else {
            for (CreativeTabs tab : CreativeTabs.CREATIVE_TAB_ARRAY) {
                if (tab != null && tab.getTabIndex() < 12) firstPage.add(tab);
            }
        }
        List<CreativeTabs> result = new ArrayList<>();
        for (CreativeTabs tab : CreativeTabs.CREATIVE_TAB_ARRAY) if (tab != null && tab != spawnEggs
                && !firstPage.contains(tab)) result.add(tab);
        Map<CreativeTabs, Integer> indices = new IdentityHashMap<>();
        Map<CreativeTabs, Integer> pages = new IdentityHashMap<>();
        for (CreativeTabs tab : firstPage) pages.put(tab, 0);
        for (int index = 0; index < result.size(); index++) {
            CreativeTabs tab = result.get(index);
            indices.put(tab, index);
            pages.put(tab, 1 + index / 10);
        }
        firstPageSnapshot = Collections.unmodifiableList(firstPage);
        extraTabsSnapshot = Collections.unmodifiableList(result);
        extraTabIndices = indices;
        tabPages = pages;
        creativeTabsSnapshot = CreativeTabs.CREATIVE_TAB_ARRAY.clone();
        snapshotMode = FFDConfig.creativeInventoryMode;
        tabSnapshotReady = true;
        tabSnapshotGeneration++;
    }

    public static void ensureTabSnapshot() {
        if (!tabSnapshotReady || snapshotMode != FFDConfig.creativeInventoryMode
                || creativeTabsSnapshot == null || creativeTabsSnapshot.length != CreativeTabs.CREATIVE_TAB_ARRAY.length) {
            refreshTabSnapshot();
            return;
        }
        for (int index = 0; index < creativeTabsSnapshot.length; index++) {
            if (creativeTabsSnapshot[index] != CreativeTabs.CREATIVE_TAB_ARRAY[index]) {
                refreshTabSnapshot();
                return;
            }
        }
    }

    public static boolean managed(ItemStack stack) {
        ResourceLocation id = stack.getItem().getRegistryName();
        return id != null && FarmerFutureDelight.MODID.equals(id.getResourceDomain())
                || stack.getItem() == Items.ENCHANTED_BOOK;
    }

    public static List<Entry> collect(boolean vanilla) {
        List<Entry> result = new ArrayList<>();
        gathering = true;
        try {
            if (vanilla) for (CreativeTabs tab : ORIGINALS) collect(tab, result);
            collect(FFDCreativeTab.INSTANCE, result);
        } finally {
            gathering = false;
        }
        return result;
    }

    public static void collect(CreativeTabs tab, List<Entry> result) {
        NonNullList<ItemStack> stacks = NonNullList.create();
        tab.displayAllRelevantItems(stacks);
        for (ItemStack stack : stacks) if (!stack.isEmpty() && stack.getItem().getRegistryName() != null)
            result.add(new Entry(stack, tab));
    }

    public static void addUnique(List<ItemStack> items, ItemStack stack) {
        for (ItemStack existing : items) if (ItemStack.areItemStacksEqual(existing, stack)) return;
        items.add(stack);
    }

    public static boolean rememberUnique(Map<Item, List<ItemStack>> seen, ItemStack stack) {
        List<ItemStack> matches = seen.computeIfAbsent(stack.getItem(), item -> new ArrayList<>());
        for (ItemStack existing : matches) if (ItemStack.areItemStacksEqual(existing, stack)) return false;
        matches.add(stack);
        return true;
    }

    public static void addOminousBanner(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (tab == CreativeTabs.DECORATIONS || tab == CreativeTabs.SEARCH) {
            addUnique(items, FFDRaidCaptains.createBanner());
        }
    }

    public static void insertClassic(CreativeTabs tab, NonNullList<ItemStack> items, List<ItemStack> additions) {
        Map<String, Integer> order = CLASSIC_RANKS.get(CLASSIC_NAMES[Arrays.asList(ORIGINALS).indexOf(tab)]);
        additions.sort(Comparator.comparingInt(stack -> classicRank(stack, order)));
        Map<Item, List<ItemStack>> seen = new IdentityHashMap<>();
        for (ItemStack stack : items) seen.computeIfAbsent(stack.getItem(), item -> new ArrayList<>()).add(stack);
        for (ItemStack addition : additions) {
            if (!rememberUnique(seen, addition)) continue;
            int wanted = classicRank(addition, order);
            if (wanted == Integer.MAX_VALUE) { items.add(addition); continue; }
            int insertion = -1;
            for (int index = 0; index < items.size(); index++) {
                if (classicRank(items.get(index), order) <= wanted) insertion = index + 1;
            }
            if (insertion < 0) for (int index = 0; index < items.size(); index++) {
                if (classicRank(items.get(index), order) < Integer.MAX_VALUE) { insertion = index; break; }
            }
            if (insertion < 0) insertion = items.size();
            items.add(insertion, addition);
        }
    }

    public static int classicRank(ItemStack stack, Map<String, Integer> order) {
        String id = modernId(stack);
        if (id.equals("iron_chain")) id = "chain";
        int result = order.getOrDefault(id, -1);
        if (result < 0 && id.contains("deepslate") && id.endsWith("_ore")) result = order.getOrDefault("deepslate_iron_ore", -1);
        if (result < 0 && id.startsWith("raw_")) result = order.getOrDefault(id.endsWith("_block") ? "raw_iron_block" : "raw_iron", -1);
        return result < 0 ? Integer.MAX_VALUE : result;
    }

    public static CreativeTabs classicTab(ItemStack stack) {
        String id = modernId(stack);
        Item item = stack.getItem();
        if (item == Items.ENCHANTED_BOOK) return CreativeTabs.COMBAT;
        if (id.equals("ice_ball")) return FFDCreativeTab.INSTANCE;
        String classicId = id.equals("iron_chain") ? "chain" : id;
        for (int index = 0; index < ORIGINALS.length; index++)
            if (CLASSIC_RANKS.get(CLASSIC_NAMES[index]).containsKey(classicId)) return ORIGINALS[index];
        if (item == Items.ENCHANTED_BOOK || item instanceof ItemArmor || item instanceof ItemSword
                || id.equals("trident") || id.equals("crossbow") || id.endsWith("_horse_armor")) return CreativeTabs.COMBAT;
        if (item instanceof ItemFood || categories(stack).contains("food_and_drinks")) return CreativeTabs.FOOD;
        if (item instanceof ItemMonsterPlacer || id.endsWith("_spawn_egg")) return CreativeTabs.MISC;
        if (id.endsWith("_boat") || id.endsWith("_raft")) return CreativeTabs.TRANSPORTATION;
        if (id.endsWith("_door") || id.endsWith("_trapdoor") || id.endsWith("_button")
                || id.endsWith("_pressure_plate") || id.endsWith("_fence_gate") || id.equals("target")
                || id.equals("lightning_rod") || id.equals("lectern")) return CreativeTabs.REDSTONE;
        if (item instanceof ItemTool || id.endsWith("_hoe") || id.equals("spyglass") || id.equals("goat_horn") || id.equals("brush") || id.equals("warped_fungus_on_a_stick")
                || id.endsWith("_bucket") || id.endsWith("_sign") || id.endsWith("_music_disc") || id.startsWith("music_disc_")) return CreativeTabs.TOOLS;
        if (item instanceof ItemBlock) {
            Block block = ((ItemBlock)item).getBlock();
            Material material = block.getDefaultState().getMaterial();
            if (block instanceof BlockBush || material == Material.PLANTS || material == Material.VINE
                    || material == Material.LEAVES || material == Material.CORAL || id.contains("coral")
                    || id.endsWith("_mushroom") || id.endsWith("roots") || id.equals("kelp")
                    || categories(stack).contains("functional_blocks") && !id.equals("tinted_glass")) return CreativeTabs.DECORATIONS;
            if (id.equals("light") || id.equals("jigsaw") || id.startsWith("infested_")) return FFDCreativeTab.INSTANCE;
            return CreativeTabs.BUILDING_BLOCKS;
        }
        if (categories(stack).contains("ingredients")) return CreativeTabs.MISC;
        if (categories(stack).contains("natural_blocks")) return CreativeTabs.DECORATIONS;
        if (categories(stack).contains("building_blocks")) return CreativeTabs.BUILDING_BLOCKS;
        return FFDCreativeTab.INSTANCE;
    }

    public static List<String> categories(ItemStack stack) {
        ResourceLocation name = stack.getItem().getRegistryName();
        return categories(stack, modernId(stack), name == null ? "" : name.getResourceDomain());
    }

    public static List<String> categories(ItemStack stack, String id, String namespace) {
        String shared = sharedCategory(stack);
        if (shared != null) return Collections.singletonList(shared);
        List<String> groups = GROUPS.get(id);
        if (groups != null) return groups;
        if (FarmerFutureDelight.MODID.equals(namespace)) {
            if (id.contains("deepslate") && id.endsWith("_ore") || id.startsWith("raw_") && id.endsWith("_block")) return Collections.singletonList("natural_blocks");
            if (id.startsWith("raw_") || id.endsWith("_banner_pattern")) return Collections.singletonList("ingredients");
            if (id.equals("goat_horn") || id.equals("brush")) return Collections.singletonList("tools_and_utilities");
            if (id.endsWith("_spawn_egg")) return Collections.singletonList("spawn_eggs");
        }
        return Collections.emptyList();
    }

    public static String sharedCategory(ItemStack stack) {
        Item item = stack.getItem();
        if (item instanceof ItemMonsterPlacer) return "spawn_eggs";
        if (item instanceof ItemBucket || item instanceof UniversalBucket) return "tools_and_utilities";
        return null;
    }

    public static int rank(String id, String category) {
        Map<String, Integer> order = RANKS.getOrDefault(category, Collections.emptyMap());
        int result = order.getOrDefault(id, -1);
        if (result >= 0) return result * 2;
        if (id.contains("deepslate") && id.endsWith("_ore")) result = order.getOrDefault("deepslate_iron_ore", -1);
        else if (id.startsWith("raw_")) result = order.getOrDefault(id.endsWith("_block") ? "raw_iron_block" : "raw_iron", -1);
        return result < 0 ? Integer.MAX_VALUE : result * 2 + 1;
    }

    public static String modernId(ItemStack stack) {
        ResourceLocation resource = stack.getItem().getRegistryName();
        if (resource == null) return "";
        String id = resource.getResourcePath();
        if (!"minecraft".equals(resource.getResourceDomain())) {
            if (id.equals("glowing_item_frame")) return "glow_item_frame";
            if (id.endsWith("_raw_ore")) return "raw_" + id.substring(0, id.length() - 8);
            if (id.endsWith("_raw_ore_block")) return "raw_" + id.substring(0, id.length() - 14) + "_block";
            return id;
        }
        int meta = stack.getMetadata();
        switch (id) {
            case "stone": return variant(meta, "stone", "granite", "polished_granite", "diorite", "polished_diorite", "andesite", "polished_andesite");
            case "dirt": return variant(meta, "dirt", "coarse_dirt", "podzol");
            case "planks": case "sapling": return WOODS[Math.floorMod(meta, 6)] + "_" + (id.equals("planks") ? "planks" : "sapling");
            case "log": case "leaves": return WOODS[meta & 3] + "_" + id;
            case "log2": case "leaves2": return WOODS[4 + (meta & 1)] + "_" + (id.equals("log2") ? "log" : "leaves");
            case "wooden_slab": return WOODS[Math.floorMod(meta, 6)] + "_slab";
            case "sand": return meta == 1 ? "red_sand" : "sand";
            case "sponge": return meta == 1 ? "wet_sponge" : "sponge";
            case "sandstone": return variant(meta, "sandstone", "chiseled_sandstone", "cut_sandstone");
            case "red_sandstone": return variant(meta, "red_sandstone", "chiseled_red_sandstone", "cut_red_sandstone");
            case "stonebrick": return variant(meta, "stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks", "chiseled_stone_bricks");
            case "monster_egg": return "infested_" + variant(meta, "stone", "cobblestone", "stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks", "chiseled_stone_bricks");
            case "stone_slab": return variant(meta & 7, "smooth_stone_slab", "sandstone_slab", "petrified_oak_slab", "cobblestone_slab", "brick_slab", "stone_brick_slab", "nether_brick_slab", "quartz_slab");
            case "stone_slab2": return "red_sandstone_slab";
            case "quartz_block": return variant(meta, "quartz_block", "chiseled_quartz_block", "quartz_pillar");
            case "prismarine": return variant(meta, "prismarine", "prismarine_bricks", "dark_prismarine");
            case "cobblestone_wall": return meta == 1 ? "mossy_cobblestone_wall" : "cobblestone_wall";
            case "wool": case "stained_glass": case "stained_glass_pane": case "carpet": case "concrete": case "concrete_powder": case "bed": return COLORS[meta & 15] + "_" + id;
            case "stained_hardened_clay": return COLORS[meta & 15] + "_terracotta";
            case "banner": return FFDStructureBanners.isOminous(stack) ? "ominous_banner" : COLORS[15 - (meta & 15)] + "_banner";
            case "dye": return variant(meta, "ink_sac", "red_dye", "green_dye", "cocoa_beans", "lapis_lazuli", "purple_dye", "cyan_dye", "light_gray_dye", "gray_dye", "pink_dye", "lime_dye", "yellow_dye", "light_blue_dye", "magenta_dye", "orange_dye", "bone_meal");
            case "red_flower": return variant(meta, "poppy", "blue_orchid", "allium", "azure_bluet", "red_tulip", "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy");
            case "double_plant": return variant(meta, "sunflower", "lilac", "tall_grass", "large_fern", "rose_bush", "peony");
            case "tallgrass": return variant(meta, "dead_bush", "short_grass", "fern");
            case "fish": return variant(meta, "cod", "salmon", "tropical_fish", "pufferfish");
            case "cooked_fish": return meta == 1 ? "cooked_salmon" : "cooked_cod";
            case "coal": return meta == 1 ? "charcoal" : "coal";
            case "golden_apple": return meta == 1 ? "enchanted_golden_apple" : "golden_apple";
            case "skull": return variant(meta, "skeleton_skull", "wither_skeleton_skull", "zombie_head", "player_head", "creeper_head", "dragon_head");
            case "spawn_egg":
                ResourceLocation entity = ItemMonsterPlacer.getNamedIdFrom(stack);
                if (entity == null) return "spawn_egg";
                if ("minecraft".equals(entity.getResourceDomain())) {
                    if ("villager_golem".equals(entity.getResourcePath())) return "iron_golem_spawn_egg";
                    if ("snowman".equals(entity.getResourcePath())) return "snow_golem_spawn_egg";
                }
                return entity.getResourcePath().replace("evocation_illager", "evoker")
                        .replace("vindication_illager", "vindicator").replace("zombie_pigman", "zombified_piglin") + "_spawn_egg";
            case "wooden_door": return "oak_door";
            case "trapdoor": return "oak_trapdoor";
            case "wooden_button": return "oak_button";
            case "wooden_pressure_plate": return "oak_pressure_plate";
            case "fence": return "oak_fence";
            case "fence_gate": return "oak_fence_gate";
            case "boat": return "oak_boat";
            case "sign": return "oak_sign";
            case "brick_block": return "bricks";
            case "nether_brick": return "nether_bricks";
            case "red_nether_brick": return "red_nether_bricks";
            case "netherbrick": return "nether_brick";
            case "end_bricks": return "end_stone_bricks";
            case "hardened_clay": return "terracotta";
            case "yellow_flower": return "dandelion";
            case "deadbush": return "dead_bush";
            case "waterlily": return "lily_pad";
            case "reeds": return "sugar_cane";
            case "grass": return "grass_block";
            case "grass_path": return "dirt_path";
            case "snow_layer": return "snow";
            case "snow": return "snow_block";
            case "web": return "cobweb";
            case "slime": return "slime_block";
            case "magma": return "magma_block";
            case "lit_pumpkin": return "jack_o_lantern";
            case "pumpkin": return "carved_pumpkin";
            case "golden_rail": return "powered_rail";
            case "quartz_ore": return "nether_quartz_ore";
            case "noteblock": return "note_block";
            case "silver_shulker_box": return "light_gray_shulker_box";
            case "silver_glazed_terracotta": return "light_gray_glazed_terracotta";
            case "stone_stairs": return "cobblestone_stairs";
            case "stone_brick_stairs": return "stone_brick_stairs";
            case "melon_block": return "melon";
            case "melon": return "melon_slice";
            case "speckled_melon": return "glistering_melon_slice";
            case "fireworks": return "firework_rocket";
            case "firework_charge": return "firework_star";
            case "potion": return "potion";
            case "chorus_fruit_popped": return "popped_chorus_fruit";
            case "slime_ball": return "slime_ball";
            case "record_13": case "record_cat": case "record_blocks": case "record_chirp": case "record_far": case "record_mall": case "record_mellohi": case "record_stal": case "record_strad": case "record_ward": case "record_11": case "record_wait": return "music_disc_" + id.substring(7);
            default: return id;
        }
    }

    public static String variant(int meta, String... values) {
        return values[Math.floorMod(meta, values.length)];
    }

    public static int modernIndex(CreativeTabs tab) {
        if (tab == spawnEggs && tab != null) return 9;
        for (int index = 0; index < MODERN_TABS.length; index++) if (MODERN_TABS[index] == tab) return index;
        return -1;
    }

    public static CreativeTabs modernDestination(CreativeTabs original) {
        if (original == CreativeTabs.DECORATIONS) return CreativeTabs.MISC;
        if (original == CreativeTabs.TRANSPORTATION) return CreativeTabs.TOOLS;
        if (original == CreativeTabs.MISC) return CreativeTabs.BREWING;
        if (original == CreativeTabs.BREWING) return CreativeTabs.FOOD;
        return original;
    }

    public static CreativeTabs displayTab(CreativeTabs original, ItemStack stack) {
        if (FFDConfig.creativeInventoryMode == FFDConfig.CreativeInventoryMode.MOD_TAB) return original;
        ResourceLocation id = stack.getItem().getRegistryName();
        if (id == null) return original;
        if (!modern()) return FarmerFutureDelight.MODID.equals(id.getResourceDomain()) ? classicTab(stack) : original;
        String shared = sharedCategory(stack);
        if (shared != null && Arrays.asList(ORIGINALS).contains(original)) {
            return "spawn_eggs".equals(shared) ? spawnEggs : CreativeTabs.TOOLS;
        }
        if ("minecraft".equals(id.getResourceDomain()) || FarmerFutureDelight.MODID.equals(id.getResourceDomain())) {
            List<String> groups = categories(stack);
            if (!groups.isEmpty()) {
                int index = Arrays.asList(CATEGORIES).indexOf(groups.get(0));
                return index == 9 ? spawnEggs : MODERN_TABS[index];
            }
        }
        return modernDestination(original);
    }

    public static String tabLabel(String original, CreativeTabs tab) {
        int index = modern() ? modernIndex(tab) : -1;
        return index < 0 ? original : "itemGroup.farmers_future_delight." + CATEGORIES[index];
    }

    public static ItemStack tabIcon(ItemStack original, CreativeTabs tab) {
        if (!modern()) return original;
        switch (modernIndex(tab)) {
            case 0: return new ItemStack(Blocks.BRICK_BLOCK);
            case 1: return new ItemStack(Blocks.WOOL, 1, 9);
            case 2: return new ItemStack(Blocks.GRASS);
            case 3: return new ItemStack(Items.SIGN);
            case 4: return new ItemStack(Items.REDSTONE);
            case 5: return new ItemStack(Items.DIAMOND_PICKAXE);
            case 6:
                Item sword = Item.REGISTRY.getObject(new ResourceLocation(FarmerFutureDelight.MODID, "netherite_sword"));
                return new ItemStack(sword == null || sword == Items.AIR ? Items.DIAMOND_SWORD : sword);
            case 7: return new ItemStack(Items.GOLDEN_APPLE);
            case 8: return new ItemStack(Items.IRON_INGOT);
            default: return original;
        }
    }

    public static List<CreativeTabs> extraTabs() {
        ensureTabSnapshot();
        return extraTabsSnapshot;
    }

    public static int tabPage(int original, CreativeTabs tab) {
        return pageOf(tab);
    }

    public static int pageOf(CreativeTabs tab) {
        ensureTabSnapshot();
        Integer page = tabPages.get(tab);
        return page == null ? -1 : page;
    }

    public static int extraIndex(CreativeTabs tab) {
        ensureTabSnapshot();
        Integer index = extraTabIndices.get(tab);
        return index == null ? -1 : index;
    }

    public static int maxPage() {
        ensureTabSnapshot();
        return (extraTabsSnapshot.size() + 9) / 10;
    }

    public static long tabSnapshotGeneration() {
        ensureTabSnapshot();
        return tabSnapshotGeneration;
    }

    public static CreativeTabs firstTab(int page) {
        ensureTabSnapshot();
        int index = (page - 1) * 10;
        return page > 0 && index < extraTabsSnapshot.size()
                ? extraTabsSnapshot.get(index) : CreativeTabs.BUILDING_BLOCKS;
    }

    public static Object[] pageTabs(Object[] original, int from, int to) {
        ensureTabSnapshot();
        int page = Math.max(0, from / 10);
        if (page == 0) return firstPageSnapshot.toArray(new CreativeTabs[0]);
        int start = Math.min(extraTabsSnapshot.size(), (page - 1) * 10);
        return extraTabsSnapshot.subList(start, Math.min(extraTabsSnapshot.size(), start + 10))
                .toArray(new CreativeTabs[0]);
    }

    public static Map<String, List<String>> loadOrder(String file) {
        Map<String, List<String>> result = new LinkedHashMap<>();
        try (InputStreamReader reader = new InputStreamReader(FFDCreativeInventory.class.getResourceAsStream(
                "/assets/farmers_future_delight/" + file), StandardCharsets.UTF_8)) {
            JsonObject data = new JsonParser().parse(reader).getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : data.entrySet()) {
                List<String> items = new ArrayList<>();
                for (JsonElement item : entry.getValue().getAsJsonArray()) items.add(item.getAsString());
                result.put(entry.getKey(), items);
            }
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to load creative inventory ordering", exception);
        }
        return result;
    }

    public static Map<String, Map<String, Integer>> indexRanks(Map<String, List<String>> order) {
        Map<String, Map<String, Integer>> result = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> group : order.entrySet()) {
            Map<String, Integer> ranks = new HashMap<>();
            List<String> ids = group.getValue();
            for (int index = 0; index < ids.size(); index++) ranks.putIfAbsent(ids.get(index), index);
            result.put(group.getKey(), ranks);
        }
        return result;
    }

    public static Map<String, List<String>> indexGroups(Map<String, Map<String, Integer>> ranks) {
        Map<String, List<String>> result = new HashMap<>();
        for (Map.Entry<String, Map<String, Integer>> group : ranks.entrySet()) {
            for (String id : group.getValue().keySet()) {
                result.computeIfAbsent(id, key -> new ArrayList<>()).add(group.getKey());
            }
        }
        result.replaceAll((id, groups) -> Collections.unmodifiableList(groups));
        return result;
    }

    private static final class Entry {
        private final ItemStack stack;
        private final CreativeTabs tab;
        private final String namespace;
        private final String id;
        private List<String> categories;
        private int sortRank;

        private Entry(ItemStack stack, CreativeTabs tab) {
            this.stack = stack;
            this.tab = tab;
            this.namespace = stack.getItem().getRegistryName().getResourceDomain();
            this.id = modernId(stack);
        }

        public List<String> categories() {
            if (categories == null) categories = FFDCreativeInventory.categories(stack, id, namespace);
            return categories;
        }
    }
}
