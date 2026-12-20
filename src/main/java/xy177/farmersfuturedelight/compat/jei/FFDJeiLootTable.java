package xy177.farmersfuturedelight.compat.jei;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.JsonUtils;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.storage.loot.RandomValueRange;
import net.minecraft.world.storage.loot.conditions.LootCondition;
import net.minecraft.world.storage.loot.conditions.LootConditionManager;
import net.minecraft.world.storage.loot.functions.EnchantRandomly;
import net.minecraft.world.storage.loot.functions.LootFunction;
import net.minecraft.world.storage.loot.functions.LootFunctionManager;
import net.minecraft.world.storage.loot.functions.SetMetadata;
import net.minecraft.world.storage.loot.functions.SetNBT;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfiguredLoot;
import xy177.farmersfuturedelight.common.worldgen.FFDModernStructureItemFunction;
import xy177.farmersfuturedelight.common.worldgen.FFDSuspiciousStewLootFunction;
import xy177.farmersfuturedelight.common.worldgen.FFDTrialLootTables;

final class FFDJeiLootTable {
    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(RandomValueRange.class, new RandomValueRange.Serializer())
            .registerTypeHierarchyAdapter(LootFunction.class, new LootFunctionManager.Serializer())
            .registerTypeHierarchyAdapter(LootCondition.class, new LootConditionManager.Serializer()).create();

    private FFDJeiLootTable() {
    }

    static List<Drop> read(ResourceLocation table) {
        try {
            JsonArray pools = readPools(table);
            List<Drop> drops = new ArrayList<>();
            Random previewRandom = new Random(0L);
            for (JsonElement element : pools) {
                JsonObject pool = element.getAsJsonObject();
                JsonArray entries = pool.getAsJsonArray("entries");
                int totalWeight = 0;
                boolean exactChance = pools.size() == 1 && isSingleRoll(pool) && !hasConditions(pool);
                for (JsonElement value : entries) {
                    JsonObject entry = value.getAsJsonObject();
                    totalWeight += weight(entry);
                    exactChance &= !hasConditions(entry) && JsonUtils.getInt(entry, "quality", 0) == 0;
                    String type = JsonUtils.getString(entry, "type");
                    exactChance &= "item".equals(type) || "empty".equals(type);
                }
                for (JsonElement value : entries) {
                    JsonObject entry = value.getAsJsonObject();
                    if (weight(entry) == 0 || !"item".equals(JsonUtils.getString(entry, "type"))) continue;
                    ItemStack stack = preview(entry, previewRandom);
                    if (!stack.isEmpty()) {
                        String chance = exactChance && !hasConditionalFunctions(entry)
                                ? formatChance((double) weight(entry) / totalWeight) : "";
                        drops.add(new Drop(stack, chance));
                    }
                }
            }
            return drops;
        } catch (IOException | RuntimeException exception) {
            LogManager.getLogger(FarmerFutureDelight.MODID).warn("Could not show default JEI loot for {}", table, exception);
            return Collections.emptyList();
        }
    }

    static List<Drop> readVaultRewards(ResourceLocation table) {
        try {
            List<Drop> rewards = new ArrayList<>();
            vaultChances(table, new Random(0L)).forEach((stack, chance) ->
                    rewards.add(new Drop(new ItemStack(stack), formatChance(chance))));
            return rewards;
        } catch (IOException | RuntimeException exception) {
            LogManager.getLogger(FarmerFutureDelight.MODID).warn("Could not show default JEI vault loot for {}", table, exception);
            return Collections.emptyList();
        }
    }

    public static Map<NBTTagCompound, Double> vaultChances(ResourceLocation table, Random previewRandom) throws IOException {
        Map<NBTTagCompound, Double> chances = new LinkedHashMap<>();
        for (JsonElement value : readPools(table)) {
            JsonObject pool = value.getAsJsonObject();
            if (pool.has("bonus_rolls")) throw new JsonSyntaxException("Bonus rolls in " + table);
            double poolChance = 1;
            for (JsonElement element : JsonUtils.getJsonArray(pool, "conditions", new JsonArray())) {
                JsonObject condition = element.getAsJsonObject();
                String type = new ResourceLocation(JsonUtils.getString(condition, "condition")).toString();
                if (!"minecraft:random_chance".equals(type)) throw new JsonSyntaxException("Unsupported condition " + type);
                poolChance *= JsonUtils.getFloat(condition, "chance");
            }

            JsonArray entries = pool.getAsJsonArray("entries");
            int totalWeight = 0;
            for (JsonElement entry : entries) totalWeight += weight(entry.getAsJsonObject());
            Map<NBTTagCompound, Double> rollChances = new LinkedHashMap<>();
            for (JsonElement element : entries) {
                JsonObject entry = element.getAsJsonObject();
                int weight = weight(entry);
                if (weight == 0) continue;
                if (hasConditions(entry) || hasConditionalFunctions(entry) || JsonUtils.getInt(entry, "quality", 0) != 0) {
                    throw new JsonSyntaxException("Context-dependent entry in " + table);
                }
                double selectionChance = (double) weight / totalWeight;
                String type = JsonUtils.getString(entry, "type");
                switch (type) {
                    case "item":
                        ItemStack stack = preview(entry, previewRandom);
                        if (!stack.isEmpty()) rollChances.merge(stack.serializeNBT(), selectionChance, Double::sum);
                        break;
                    case "loot_table":
                        ResourceLocation child = new ResourceLocation(JsonUtils.getString(entry, "name"));
                        vaultChances(child, previewRandom).forEach((item, chance) ->
                                rollChances.merge(item, selectionChance * chance, Double::sum));
                        break;
                    case "empty":
                        break;
                    default:
                        throw new JsonSyntaxException("Unsupported entry " + type);
                }
            }

            RandomValueRange rolls = GSON.fromJson(pool.get("rolls"), RandomValueRange.class);
            int minRolls = MathHelper.floor(rolls.getMin());
            int maxRolls = Math.max(minRolls, MathHelper.floor(rolls.getMax()));
            for (Map.Entry<NBTTagCompound, Double> reward : rollChances.entrySet()) {
                double missChance = 0;
                for (int count = minRolls; count <= maxRolls; count++) {
                    missChance += Math.pow(1 - reward.getValue(), Math.max(0, count));
                }
                double hitChance = poolChance * (1 - missChance / (maxRolls - minRolls + 1));
                chances.merge(reward.getKey(), hitChance, (first, second) -> 1 - (1 - first) * (1 - second));
            }
        }
        return chances;
    }

    public static JsonArray readPools(ResourceLocation table) throws IOException {
        String path = "/assets/" + table.getResourceDomain() + "/loot_tables/" + table.getResourcePath() + ".json";
        try (InputStream input = FarmerFutureDelight.class.getResourceAsStream(path)) {
            if (input == null) throw new IOException("Missing resource " + path);
            return GSON.fromJson(new InputStreamReader(input, StandardCharsets.UTF_8), JsonObject.class).getAsJsonArray("pools");
        }
    }

    public static String formatChance(double chance) {
        return String.format(Locale.ROOT, "%.2f%%", chance * 100);
    }

    public static ItemStack preview(JsonObject entry, Random random) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(JsonUtils.getString(entry, "name")));
        if (item == null) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(item);
        JsonArray functions = JsonUtils.getJsonArray(entry, "functions", new JsonArray());
        for (JsonElement value : functions) {
            LootFunction function = GSON.fromJson(value, LootFunction.class);
            if (function.getConditions().length > 0) continue;
            if (function instanceof FFDConfiguredLoot.ResolveItem
                    || function instanceof FFDModernStructureItemFunction || function instanceof SetNBT
                    || function instanceof SetMetadata || function instanceof FFDTrialLootTables.BookEnchantment) {
                stack = function.apply(stack, random, null);
            } else if (function instanceof FFDSuspiciousStewLootFunction) {
                ItemStack stew = function.apply(stack, random, null);
                stack = new ItemStack(stew.getItem(), stew.getCount(), stew.getMetadata());
            } else if (function instanceof EnchantRandomly && stack.getItem() == Items.BOOK) {
                stack = new ItemStack(Items.ENCHANTED_BOOK);
            }
        }
        return stack;
    }

    public static boolean isSingleRoll(JsonObject pool) {
        JsonElement rolls = pool.get("rolls");
        return rolls.isJsonPrimitive() && rolls.getAsDouble() == 1.0 && !pool.has("bonus_rolls");
    }

    public static boolean hasConditions(JsonObject object) {
        for (JsonElement value : JsonUtils.getJsonArray(object, "conditions", new JsonArray())) {
            if (!isRegistrationCondition(value.getAsJsonObject())) return true;
        }
        return false;
    }

    public static boolean hasConditionalFunctions(JsonObject entry) {
        for (JsonElement value : JsonUtils.getJsonArray(entry, "functions", new JsonArray())) {
            if (hasConditions(value.getAsJsonObject())) return true;
        }
        return false;
    }

    private static boolean isRegistrationCondition(JsonObject condition) {
        return "farmers_future_delight:item_exists".equals(JsonUtils.getString(condition, "condition"));
    }

    public static int weight(JsonObject entry) {
        for (JsonElement value : JsonUtils.getJsonArray(entry, "conditions", new JsonArray())) {
            JsonObject condition = value.getAsJsonObject();
            if (isRegistrationCondition(condition) && !ForgeRegistries.ITEMS.containsKey(
                    new ResourceLocation(JsonUtils.getString(condition, "item")))) return 0;
        }
        return Math.max(0, JsonUtils.getInt(entry, "weight", 1));
    }

    static final class Drop {
        final ItemStack stack;
        final String chance;

        private Drop(ItemStack stack, String chance) {
            this.stack = stack;
            this.chance = chance;
        }
    }
}
