package xy177.farmersfuturedelight.common;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.storage.loot.LootEntry;
import net.minecraft.world.storage.loot.LootEntryEmpty;
import net.minecraft.world.storage.loot.LootEntryItem;
import net.minecraft.world.storage.loot.LootPool;
import net.minecraft.world.storage.loot.LootTableList;
import net.minecraft.world.storage.loot.RandomValueRange;
import net.minecraft.world.storage.loot.conditions.LootCondition;
import net.minecraft.world.storage.loot.conditions.RandomChance;
import net.minecraft.world.storage.loot.functions.EnchantWithLevels;
import net.minecraft.world.storage.loot.functions.LootFunction;
import net.minecraft.world.storage.loot.functions.SetCount;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDArmorTrims;
import xy177.farmersfuturedelight.common.registry.FFDCopperEquipment;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSulfurContent;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.common.worldgen.FFDModernLootTable;
import xy177.farmersfuturedelight.common.worldgen.FFDAbandonedCampLoot;
import xy177.farmersfuturedelight.common.worldgen.FFDNetherStructures;
import xy177.farmersfuturedelight.common.worldgen.FFDOceanStructures;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDLootEvents {
    private static final String RESIN_CLUMP_ENTRY = FarmerFutureDelight.MODID + ":resin_clump";
    private static final String BOUNCE_MINESHAFT_ENTRY = FarmerFutureDelight.MODID + ":bounce_mineshaft";
    private static final String FLURRY_IGLOO_POOL = FarmerFutureDelight.MODID + ":flurry_igloo";
    private static final String GLOW_BERRIES_ENTRY =
            FarmerFutureDelight.MODID + ":glow_berries";
    private static final String OTHERSIDE_DUNGEON_ENTRY =
            FarmerFutureDelight.MODID + ":otherside_simple_dungeon";
    private static final String OTHERSIDE_STRONGHOLD_ENTRY =
            FarmerFutureDelight.MODID + ":otherside_stronghold_corridor";
    private static final String NAUTILUS_SHELL_ENTRY =
            FarmerFutureDelight.MODID + ":nautilus_shell_fishing_treasure";
    private static final String SUSPICIOUS_STEW_ENTRY =
            FarmerFutureDelight.MODID + ":suspicious_stew";
    private static final String NETHERITE_TEMPLATE_ENTRY =
            FarmerFutureDelight.MODID + ":netherite_upgrade_template";
    private static final net.minecraft.util.ResourceLocation NETHER_BRIDGE_LOOT =
            new net.minecraft.util.ResourceLocation("minecraft", "chests/nether_bridge");
    private static final ResourceLocation ANCIENT_CITY_LOOT =
            new ResourceLocation(FarmerFutureDelight.MODID, "chests/ancient_city");
    private static final ResourceLocation END_CITY_LOOT = new ResourceLocation("minecraft", "chests/end_city_treasure");
    private static final ResourceLocation DIAMOND_SPEAR = new ResourceLocation(FarmerFutureDelight.MODID, "diamond_spear");
    private static final String NAUTILUS_ARMOR_POOL = FarmerFutureDelight.MODID + ":nautilus_armor";

    private FFDLootEvents() {
    }

    @SubscribeEvent
    public static void onLootTableLoad(LootTableLoadEvent event) {
        FFDArmorTrims.addLoot(event);
        FFDCopperEquipment.addLoot(event);
        if (END_CITY_LOOT.equals(event.getName())) {
            addEndCitySpear(event);
        }
        FFDFishing.adjust(event);
        if (FFDConfig.modernSaddleCrafting) replaceSaddleLoot(event);
        if (LootTableList.CHESTS_WOODLAND_MANSION.equals(event.getName())) {
            LootPool pool = event.getTable().getPool("main");
            if (pool != null && pool.getEntry(RESIN_CLUMP_ENTRY) == null) {
                LootCondition[] conditions = new LootCondition[0];
                LootFunction[] functions = {new SetCount(conditions, new RandomValueRange(2.0F, 4.0F))};
                pool.addEntry(new LootEntryItem(FFDItems.RESIN_CLUMP, 50, 0, functions, conditions, RESIN_CLUMP_ENTRY));
            }
        }
        if (FFDItems.isGlowBerryEnabled()
                && LootTableList.CHESTS_ABANDONED_MINESHAFT.equals(event.getName())) {
            addGlowBerries(event);
        } else if (FFDItems.isOthersideEnabled()
                && LootTableList.CHESTS_SIMPLE_DUNGEON.equals(event.getName())) {
            addOtherside(event, 2, OTHERSIDE_DUNGEON_ENTRY);
        } else if (FFDItems.isOthersideEnabled()
                && LootTableList.CHESTS_STRONGHOLD_CORRIDOR.equals(event.getName())) {
            addOtherside(event, 1, OTHERSIDE_STRONGHOLD_ENTRY);
        }
        if (FFDItems.isNetheriteEnabled() && NETHER_BRIDGE_LOOT.equals(event.getName())) {
            addNetheriteTemplate(event);
        }
        if (LootTableList.CHESTS_ABANDONED_MINESHAFT.equals(event.getName())) {
            addBounce(event);
        }
        if (LootTableList.CHESTS_IGLOO_CHEST.equals(event.getName())
                && FFDItems.isItemRegistered(FFDItems.MUSIC_DISC_FLURRY)
                && event.getTable().getPool(FLURRY_IGLOO_POOL) == null) {
            LootEntryItem disc = new LootEntryItem(FFDItems.MUSIC_DISC_FLURRY, 1, 0,
                    new LootFunction[0], new LootCondition[0], FLURRY_IGLOO_POOL);
            event.getTable().addPool(new LootPool(new LootEntryItem[] {disc},
                    new LootCondition[] {new RandomChance(0.3F)}, new RandomValueRange(1),
                    new RandomValueRange(0), FLURRY_IGLOO_POOL));
        }
        boolean oceanLoot = FFDOceanStructures.isOceanLootTable(event.getName());
        if (oceanLoot) addNautilusArmor(event);
        if ((oceanLoot || FFDNetherStructures.isLootTable(event.getName())
                || FFDAbandonedCampLoot.matches(event.getName()))
                && !(event.getTable() instanceof FFDModernLootTable)) {
            event.setTable(new FFDModernLootTable(event.getTable()));
        }
        if (!FFDItems.effectiveStack(FFDItems.SUSPICIOUS_STEW).isEmpty()
                && FFDOceanStructures.SHIPWRECK_SUPPLY_LOOT.equals(event.getName())) {
            addSuspiciousStew(event);
        }
        if (LootTableList.GAMEPLAY_FISHING_TREASURE.equals(event.getName())) {
            addNautilusShell(event);
        }
    }

    public static void replaceSaddleLoot(LootTableLoadEvent event) {
        ResourceLocation name = event.getName();
        LootPool pool;
        if (ANCIENT_CITY_LOOT.equals(name)) {
            pool = event.getTable().getPool("city_supplies");
        } else if (LootTableList.CHESTS_SIMPLE_DUNGEON.equals(name)
                || LootTableList.CHESTS_DESERT_PYRAMID.equals(name)
                || LootTableList.CHESTS_JUNGLE_TEMPLE.equals(name)
                || LootTableList.CHESTS_STRONGHOLD_CORRIDOR.equals(name)) {
            pool = event.getTable().getPool("main");
        } else {
            return;
        }
        LootEntry saddle = pool == null ? null : pool.removeEntry("minecraft:saddle");
        if (saddle != null) {
            LootCondition[] conditions = new LootCondition[0];
            LootFunction[] count = {new SetCount(conditions, new RandomValueRange(1, 5))};
            pool.addEntry(new LootEntryItem(Items.LEATHER, saddle.getEffectiveWeight(0), 0, count, conditions,
                    FarmerFutureDelight.MODID + ":saddle_leather"));
        }
    }

    public static void addEndCitySpear(LootTableLoadEvent event) {
        LootPool pool = event.getTable().getPool("main");
        String entryName = DIAMOND_SPEAR.toString();
        if (pool != null && pool.getEntry(entryName) == null) {
            LootCondition[] conditions = new LootCondition[0];
            LootFunction[] functions = {new EnchantWithLevels(conditions, new RandomValueRange(20, 39), true)};
            pool.addEntry(new LootEntryItem(ForgeRegistries.ITEMS.getValue(DIAMOND_SPEAR),
                    3, 0, functions, conditions, entryName));
        }
    }

    public static void addNautilusArmor(LootTableLoadEvent event) {
        if (event.getTable().getPool(NAUTILUS_ARMOR_POOL) != null) return;
        LootCondition[] conditions = new LootCondition[0];
        LootFunction[] functions = new LootFunction[0];
        int[] weights = {20, 10, 5, 2};
        LootEntry[] entries = new LootEntry[weights.length + 1];
        entries[0] = new LootEntryEmpty(148, 0, conditions, "empty");
        for (int index = 0; index < weights.length; index++) {
            net.minecraft.item.Item armor = FFDItems.NAUTILUS_ARMOR[index];
            entries[index + 1] = new LootEntryItem(armor, weights[index], 0, functions, conditions,
                    armor.getRegistryName().toString());
        }
        event.getTable().addPool(new LootPool(entries, conditions, new RandomValueRange(1),
                new RandomValueRange(0), NAUTILUS_ARMOR_POOL));
    }

    public static void addBounce(LootTableLoadEvent event) {
        LootPool pool = event.getTable().getPool("pool2");
        if (pool == null || pool.getEntry(BOUNCE_MINESHAFT_ENTRY) != null) {
            return;
        }
        LootCondition inSulfurCaves = (random, context) -> {
            BlockPos pos = FFDModernLootTable.origin();
            return pos != null && FFDVerticalBiomeManager.isBiome(context.getWorld(), pos, FFDVerticalBiome.SULFUR_CAVES);
        };
        pool.addEntry(new LootEntryItem(FFDSulfurContent.MUSIC_DISC_BOUNCE, 10, 0,
                new LootFunction[0], new LootCondition[] {inSulfurCaves}, BOUNCE_MINESHAFT_ENTRY));
        if (!(event.getTable() instanceof FFDModernLootTable)) {
            event.setTable(new FFDModernLootTable(event.getTable()));
        }
    }

    public static void addGlowBerries(LootTableLoadEvent event) {
        LootPool pool = event.getTable().getPool("pool1");
        ItemStack berries = FFDItems.effectiveStack(FFDItems.GLOW_BERRIES);
        if (pool == null || berries.isEmpty()
                || pool.getEntry(GLOW_BERRIES_ENTRY) != null) {
            return;
        }

        LootFunction[] functions = {
                new SetCount(new LootCondition[0], new RandomValueRange(3.0F, 6.0F))
        };
        pool.addEntry(new LootEntryItem(berries.getItem(), 15, 0, functions,
                new LootCondition[0], GLOW_BERRIES_ENTRY));
    }

    public static void addOtherside(LootTableLoadEvent event, int weight, String entryName) {
        LootPool pool = event.getTable().getPool("pool1");
        ItemStack disc = FFDItems.effectiveStack(FFDItems.MUSIC_DISC_OTHERSIDE);
        if (pool == null || disc.isEmpty() || pool.getEntry(entryName) != null) {
            return;
        }
        pool.addEntry(new LootEntryItem(disc.getItem(), weight, 0,
                new LootFunction[0], new LootCondition[0], entryName));
    }

    public static void addNautilusShell(LootTableLoadEvent event) {
        LootPool pool = event.getTable().getPool("main");
        ItemStack shell = FFDItems.effectiveStack(FFDItems.NAUTILUS_SHELL);
        if (pool == null || shell.isEmpty() || pool.getEntry(NAUTILUS_SHELL_ENTRY) != null) {
            return;
        }
        pool.addEntry(new LootEntryItem(shell.getItem(), 1, 0,
                new LootFunction[0], new LootCondition[0], NAUTILUS_SHELL_ENTRY));
    }

    public static void addSuspiciousStew(LootTableLoadEvent event) {
        LootPool pool = event.getTable().getPool("supplies");
        if (pool == null || pool.getEntry(SUSPICIOUS_STEW_ENTRY) != null) {
            return;
        }
        LootFunction[] functions = {
                new xy177.farmersfuturedelight.common.worldgen.FFDSuspiciousStewLootFunction(
                        new LootCondition[0])
        };
        pool.addEntry(new LootEntryItem(FFDItems.effectiveStack(FFDItems.SUSPICIOUS_STEW).getItem(),
                10, 0, functions,
                new LootCondition[0], SUSPICIOUS_STEW_ENTRY));
    }

    public static void addNetheriteTemplate(LootTableLoadEvent event) {
        LootPool pool = event.getTable().getPool("pool0");
        if (pool == null) {
            pool = event.getTable().getPool("main");
        }
        ItemStack template = FFDItems.effectiveStack(
                FFDItems.NETHERITE_UPGRADE_SMITHING_TEMPLATE);
        if (pool == null || template.isEmpty()
                || pool.getEntry(NETHERITE_TEMPLATE_ENTRY) != null) {
            return;
        }
        pool.addEntry(new LootEntryItem(template.getItem(), 1, 0,
                new LootFunction[0], new LootCondition[] {(random, context) -> !FFDNetherStructures.generatesBastions(context.getWorld())},
                NETHERITE_TEMPLATE_ENTRY));
    }
}
