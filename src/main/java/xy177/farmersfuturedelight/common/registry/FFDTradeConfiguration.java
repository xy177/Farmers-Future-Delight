package xy177.farmersfuturedelight.common.registry;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.common.registry.VillagerRegistry.VillagerProfession;
import net.minecraftforge.registries.IForgeRegistryEntry;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class FFDTradeConfiguration {
    private static final Logger LOGGER = LogManager.getLogger("FFD Trades");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String APPLIED_TAG = "farmers_future_delight:trade_config_applied";
    private static final Map<String, JsonObject> VILLAGER_PROFILES = new LinkedHashMap<>();
    private static File configurationDirectory;
    private static JsonObject wanderingTraderProfile;
    private static boolean updateExistingUntradedVillagers;
    private static boolean loaded;

    private FFDTradeConfiguration() {
    }

    public static synchronized void configure(File configDirectory) throws IOException {
        configurationDirectory = new File(new File(configDirectory, "farmers_future_delight"), "trades");
        Files.createDirectories(new File(configurationDirectory, "villagers").toPath());
        createIfMissing("settings.json", "{\"updateExistingUntradedVillagers\":false}\n");
        copyExample("_example_villager.json");
        copyExample("_example_wandering_trader.json");
        createIfMissing("wandering_trader.json", "{\"enabled\":true,\"replaceDefaults\":false,\"remove\":[],\"replace\":[],\"add\":[],\"pools\":[]}\n");
    }

    public static synchronized void load() {
        if (loaded) return;
        loaded = true;
        if (configurationDirectory == null) return;
        loadSettings();
        generateVillagerProfiles();
        loadVillagerProfiles();
        JsonObject wanderingProfile = readObject(new File(configurationDirectory, "wandering_trader.json"));
        wanderingTraderProfile = wanderingProfile == null ? null
                : sanitizeProfile(wanderingProfile, "wandering trader");
    }

    public static synchronized boolean hasProfile(EntityVillager villager) {
        load();
        JsonObject profile = getVillagerProfile(villager);
        return profile != null && (!profile.has("enabled") || profile.get("enabled").getAsBoolean());
    }

    static synchronized boolean hasTradeOverrides(EntityVillager villager) {
        load();
        JsonObject profile = getVillagerProfile(villager);
        if (profile == null || profile.has("enabled") && !profile.get("enabled").getAsBoolean()) return false;
        if (profile.has("replaceDefaults") && profile.get("replaceDefaults").getAsBoolean()) return true;
        for (String key : new String[]{"remove", "replace", "add", "pools"}) {
            if (profile.has(key) && profile.getAsJsonArray(key).size() != 0) return true;
        }
        return false;
    }

    public static synchronized boolean shouldUpdateExistingUntradedVillagers() {
        load();
        return updateExistingUntradedVillagers;
    }

    public static synchronized boolean apply(EntityVillager villager, MerchantRecipeList recipes) {
        load();
        JsonObject profile = getVillagerProfile(villager);
        if (profile == null || profile.has("enabled") && !profile.get("enabled").getAsBoolean()) return false;
        int careerLevel = getCareerLevel(villager);
        return applyProfile(profile, recipes, careerLevel, villager.getRNG(), villager);
    }

    public static synchronized boolean applyWanderingTrader(MerchantRecipeList recipes, int level) {
        return applyWanderingTrader(recipes, level, new Random());
    }

    public static synchronized boolean applyWanderingTrader(MerchantRecipeList recipes, int level, Random random) {
        return applyWanderingTrader(recipes, level, random, null);
    }

    public static synchronized boolean applyWanderingTrader(MerchantRecipeList recipes, int level, Random random,
                                                             @Nullable EntityLivingBase trader) {
        load();
        return wanderingTraderProfile != null
                && (!wanderingTraderProfile.has("enabled")
                || wanderingTraderProfile.get("enabled").getAsBoolean())
                && applyProfile(wanderingTraderProfile, recipes, level, random, trader);
    }

    public static synchronized boolean applyNewLevel(EntityVillager villager, MerchantRecipeList recipes, int level) {
        load();
        JsonObject profile = getVillagerProfile(villager);
        if (profile == null || profile.has("enabled") && !profile.get("enabled").getAsBoolean()) return false;
        JsonObject current = new JsonParser().parse(profile.toString()).getAsJsonObject();
        JsonArray additions = new JsonArray();
        if (current.has("add")) {
            for (JsonElement element : current.getAsJsonArray("add")) {
                JsonObject offer = element.getAsJsonObject();
                int firstLevel = offer.has("minCareerLevel") ? offer.get("minCareerLevel").getAsInt() : 1;
                if (firstLevel == level) additions.add(offer);
            }
        }
        current.add("add", additions);
        return applyProfile(current, recipes, level, villager.getRNG(), villager, true);
    }

    public static synchronized String getWanderingTraderProfileKey() {
        load();
        String profile = wanderingTraderProfile == null ? "" : wanderingTraderProfile.toString();
        return com.google.common.hash.Hashing.sha256().hashString(profile, StandardCharsets.UTF_8).toString();
    }

    public static synchronized String getVillagerProfileKey(EntityVillager villager) {
        load();
        JsonObject profile = getVillagerProfile(villager);
        String definition = profile == null ? "" : profile.toString();
        return com.google.common.hash.Hashing.sha256().hashString(definition, StandardCharsets.UTF_8).toString();
    }

    public static String getAppliedTag() {
        return APPLIED_TAG;
    }

    public static synchronized void applyDisplayProfile(ResourceLocation profession, String career,
                                                         MerchantRecipeList recipes, int level) {
        load();
        JsonObject profile = VILLAGER_PROFILES.get(profileKey(profession, career));
        if (profile != null && (!profile.has("enabled") || profile.get("enabled").getAsBoolean())) {
            JsonObject current = new JsonParser().parse(profile.toString()).getAsJsonObject();
            JsonArray additions = new JsonArray();
            if (current.has("add")) {
                for (JsonElement element : current.getAsJsonArray("add")) {
                    JsonObject offer = element.getAsJsonObject();
                    int firstLevel = offer.has("minCareerLevel") ? offer.get("minCareerLevel").getAsInt() : 1;
                    if (firstLevel == level) additions.add(offer);
                }
            }
            current.add("add", additions);
            applyProfile(current, recipes, level, new Random(), null, false);
        }
    }

    public static void loadSettings() {
        JsonObject settings = readObject(new File(configurationDirectory, "settings.json"));
        if (settings == null || !settings.has("updateExistingUntradedVillagers")) return;
        try {
            updateExistingUntradedVillagers = settings.get("updateExistingUntradedVillagers").getAsBoolean();
        } catch (RuntimeException exception) {
            LOGGER.warn("Ignoring invalid updateExistingUntradedVillagers setting", exception);
        }
    }

    public static void generateVillagerProfiles() {
        for (VillagerProfession profession : ForgeRegistries.VILLAGER_PROFESSIONS.getValuesCollection()) {
            ResourceLocation id = profession.getRegistryName();
            if (id == null) continue;
            File file = profileFile(id);
            boolean exists = file.exists();
            JsonObject root = exists ? readObject(file) : new JsonObject();
            if (root == null) continue;
            JsonElement careersElement = root.get("careers");
            if (careersElement != null && !careersElement.isJsonObject()) {
                LOGGER.warn("Skipping invalid villager careers in {}", file);
                continue;
            }
            JsonObject careers = careersElement == null ? null : careersElement.getAsJsonObject();
            if (careers == null) {
                careers = new JsonObject();
                root.add("careers", careers);
            }
            boolean changed = false;
            List<String> careerNames = FFDProfessionWorkstations.careerNames(profession);
            if (careerNames.isEmpty()) careerNames.add("*");
            for (String career : careerNames) {
                if (careers.has(career)) continue;
                careers.add(career, emptyProfile());
                changed = true;
            }
            if (!exists || changed) writeObject(file, root);
        }
    }

    public static void loadVillagerProfiles() {
        File directory = new File(configurationDirectory, "villagers");
        File[] namespaces = directory.listFiles();
        if (namespaces == null) return;
        for (File namespace : namespaces) {
            if (!namespace.isDirectory()) continue;
            loadVillagerProfiles(namespace, namespace, namespace.getName());
        }
    }

    public static void loadVillagerProfiles(File namespaceDirectory, File currentDirectory, String namespace) {
        File[] children = currentDirectory.listFiles();
        if (children == null) return;
        for (File file : children) {
            if (file.isDirectory()) {
                loadVillagerProfiles(namespaceDirectory, file, namespace);
                continue;
            }
            if (!file.getName().endsWith(".json")) continue;
            JsonObject root = readObject(file);
            if (root == null) continue;
            JsonElement careersElement = root.get("careers");
            if (careersElement == null || !careersElement.isJsonObject()) {
                LOGGER.warn("Skipping invalid villager careers in {}", file);
                continue;
            }
            String relativePath = namespaceDirectory.toPath().relativize(file.toPath()).toString()
                    .replace(File.separatorChar, '/');
            String professionPath = relativePath.substring(0, relativePath.length() - 5);
            ResourceLocation profession;
            try {
                profession = new ResourceLocation(namespace, professionPath);
            } catch (RuntimeException exception) {
                LOGGER.warn("Skipping trade profile with invalid profession path {}", file, exception);
                continue;
            }
            for (Map.Entry<String, JsonElement> entry : careersElement.getAsJsonObject().entrySet()) {
                JsonObject profile = sanitizeProfile(entry.getValue(), profession + " career " + entry.getKey());
                if (profile != null) {
                    VILLAGER_PROFILES.put(profileKey(profession, entry.getKey()), profile);
                }
            }
        }
    }

    @Nullable
    public static JsonObject getVillagerProfile(EntityVillager villager) {
        VillagerProfession profession = villager.getProfessionForge();
        ResourceLocation id = profession == null ? null : profession.getRegistryName();
        String career = FFDProfessionWorkstations.getCareerName(villager);
        return id == null || career == null ? null : VILLAGER_PROFILES.get(profileKey(id, career));
    }

    public static boolean applyProfile(JsonObject profile, MerchantRecipeList recipes, int level, Random random,
                                        @Nullable EntityLivingBase merchant) {
        return applyProfile(profile, recipes, level, random, merchant, false);
    }

    public static boolean applyProfile(JsonObject profile, MerchantRecipeList recipes, int level, Random random,
                                        @Nullable EntityLivingBase merchant, boolean newlyUnlocked) {
        boolean changed = false;
        if (profile.has("replaceDefaults") && profile.get("replaceDefaults").getAsBoolean()) {
            recipes.clear();
            changed = true;
        }
        changed |= removeRecipes(profile.getAsJsonArray("remove"), recipes);
        changed |= replaceRecipes(profile.getAsJsonArray("replace"), recipes, level, random, merchant);
        changed |= addRecipes(profile, recipes, level, random, merchant);
        changed |= addPools(profile, recipes, level, random, merchant, newlyUnlocked);
        return changed;
    }

    public static boolean removeRecipes(@Nullable JsonArray removals, MerchantRecipeList recipes) {
        if (removals == null) return false;
        boolean changed = false;
        for (JsonElement element : removals) {
            try {
                JsonObject match = element.getAsJsonObject();
                validateTradeMatcher(match);
                for (int index = recipes.size() - 1; index >= 0; index--) {
                    if (matches(recipes.get(index), match)) {
                        recipes.remove(index);
                        changed = true;
                    }
                }
            } catch (RuntimeException exception) {
                LOGGER.warn("Skipping invalid trade removal {}", element, exception);
            }
        }
        return changed;
    }

    public static boolean replaceRecipes(@Nullable JsonArray replacements, MerchantRecipeList recipes,
                                          int level, Random random, @Nullable EntityLivingBase merchant) {
        if (replacements == null) return false;
        boolean changed = false;
        for (JsonElement element : replacements) {
            try {
                JsonObject replacement = element.getAsJsonObject();
                JsonObject match = replacement.getAsJsonObject("match");
                if (match == null) throw new IllegalArgumentException("Trade replacement has no match");
                validateTradeMatcher(match);
                JsonObject offer = replacement.getAsJsonObject("offer");
                int index = 0;
                while (index < recipes.size() && !matches(recipes.get(index), match)) index++;
                if (index < recipes.size() && matchesConditions(offer, merchant, random)) {
                    MerchantRecipe recipe = createRecipe(offer, level, random, merchant);
                    if (recipe != null) {
                        removeRecipes(singleton(match), recipes);
                        recipes.add(index, recipe);
                        changed = true;
                    }
                }
            } catch (RuntimeException exception) {
                LOGGER.warn("Skipping invalid trade replacement {}", element, exception);
            }
        }
        return changed;
    }

    public static boolean addRecipes(JsonObject profile, MerchantRecipeList recipes, int level,
                                      Random random, @Nullable EntityLivingBase merchant) {
        JsonArray additions = profile.getAsJsonArray("add");
        if (additions == null) return false;
        boolean changed = false;
        int amount = profile.has("addAmount") ? profile.get("addAmount").getAsInt() : additions.size();
        return draw(additions, recipes, level, random, merchant, false, amount, profile.has("addAmount"), false);
    }

    public static boolean addPools(JsonObject profile, MerchantRecipeList recipes, int level, Random random,
                                    @Nullable EntityLivingBase merchant, boolean newlyUnlocked) {
        JsonArray pools = profile.getAsJsonArray("pools");
        if (pools == null) return false;
        boolean changed = false;
        for (JsonElement poolElement : pools) {
            try {
                JsonObject pool = poolElement.getAsJsonObject();
                if (!matchesConditions(pool, merchant, random)) continue;
                JsonArray trades = pool.getAsJsonArray("trades");
                if (trades == null) throw new IllegalArgumentException("Trade pool has no trades");
                int amount = pool.has("amount") ? chooseIntChoice(pool.get("amount"), random, 1) : 1;
                if (amount < 0 || amount > 255) throw new IllegalArgumentException("Trade pool amount must be 0–255");
                changed |= draw(trades, recipes, level, random, merchant, newlyUnlocked, amount, true,
                        pool.has("allowDuplicates") && pool.get("allowDuplicates").getAsBoolean());
            } catch (RuntimeException exception) {
                LOGGER.warn("Skipping invalid trade pool {}", poolElement, exception);
            }
        }
        return changed;
    }

    public static boolean draw(JsonArray trades, MerchantRecipeList recipes, int level, Random random,
                                @Nullable EntityLivingBase merchant, boolean newlyUnlocked, int amount,
                                boolean weighted, boolean allowDuplicates) {
        List<JsonObject> candidates = new ArrayList<>();
        for (JsonElement trade : trades) {
            try {
                JsonObject offer = trade.getAsJsonObject();
                int minimum = offer.has("minCareerLevel") ? offer.get("minCareerLevel").getAsInt() : 1;
                if ((!newlyUnlocked || minimum == level) && eligibleLevel(offer, level)
                        && matchesConditions(offer, merchant, random)) candidates.add(offer);
            } catch (RuntimeException exception) {
                LOGGER.warn("Skipping invalid trade candidate {}", trade, exception);
            }
        }
        int added = 0;
        while (!candidates.isEmpty() && added < amount) {
            int index = weighted ? weightedIndex(candidates, random) : 0;
            if (index < 0) break;
            JsonObject offer = candidates.get(index);
            try {
                MerchantRecipe recipe = createRecipe(offer, level, random, merchant);
                if (recipe != null) {
                    boolean repeat = offer.has("allowDuplicates") ? offer.get("allowDuplicates").getAsBoolean()
                            : allowDuplicates;
                    recipes.add(recipe);
                    added++;
                    if (weighted && repeat) continue;
                }
            } catch (RuntimeException exception) {
                LOGGER.warn("Skipping invalid trade offer {}", offer, exception);
            }
            candidates.remove(index);
        }
        return added > 0;
    }

    public static boolean eligibleLevel(JsonObject entry, int level) {
        int minimum = entry.has("minCareerLevel") ? entry.get("minCareerLevel").getAsInt() : 0;
        int maximum = entry.has("maxCareerLevel") ? entry.get("maxCareerLevel").getAsInt() : Integer.MAX_VALUE;
        return level >= minimum && level <= maximum;
    }

    public static MerchantRecipe createRecipe(JsonObject entry, int level, Random random,
                                                @Nullable EntityLivingBase merchant) {
        if (!eligibleLevel(entry, level)) return null;
        JsonObject normalized = normalizeRecipe(entry);
        return FFDTradeItemModifiers.create(normalized, random, merchant instanceof EntityVillager,
                merchant instanceof EntityVillager ? (EntityVillager) merchant : null);
    }

    public static JsonObject normalizeRecipe(JsonObject entry) {
        JsonObject normalized = new JsonParser().parse(entry.toString()).getAsJsonObject();
        if (!normalized.has("wants") && normalized.has("buy")) normalized.add("wants", normalized.get("buy"));
        if (!normalized.has("gives") && normalized.has("sell")) normalized.add("gives", normalized.get("sell"));
        if (!normalized.has("additional_wants") && normalized.has("buySecond")) {
            normalized.add("additional_wants", normalized.get("buySecond"));
        }
        if (!normalized.has("max_uses") && normalized.has("maxUses")) {
            normalized.add("max_uses", normalized.get("maxUses"));
        }
        if (!normalized.has("max_uses")) normalized.addProperty("max_uses", 12);
        if (!normalized.has("reputation_discount")) normalized.addProperty("reputation_discount", 0.05F);
        if (normalized.has("priceMultiplier")) normalized.add("reputation_discount", normalized.get("priceMultiplier"));
        return normalized;
    }

    static boolean matchesConditions(JsonObject definition, @Nullable EntityLivingBase merchant,
                                             Random random) {
        JsonArray conditions = definition.getAsJsonArray("conditions");
        if (conditions == null) return true;
        for (JsonElement element : conditions) {
            if (!matchesCondition(element.getAsJsonObject(), merchant, random)) return false;
        }
        return true;
    }

    public static boolean matchesCondition(JsonObject condition, @Nullable EntityLivingBase merchant,
                                            Random random) {
        String type = condition.has("type") ? condition.get("type").getAsString()
                : condition.has("condition") ? condition.get("condition").getAsString() : "";
        JsonElement value = condition.get("value");
        if ("mod_loaded".equals(type) || "mod_installed".equals(type)) {
            return Loader.isModLoaded(value.getAsString());
        }
        if ("chance".equals(type) || "random".equals(type)) {
            double chance = value.getAsDouble();
            return random.nextDouble() < (chance > 1.0D ? chance / 100.0D : chance);
        }
        if ("biome".equals(type)) {
            if (merchant == null) return true;
            ResourceLocation biome = merchant.world.getBiome(merchant.getPosition()).getRegistryName();
            return biome != null && matchesString(value, biome.toString());
        }
        if ("dimension".equals(type)) {
            return merchant == null || matchesString(value, Integer.toString(merchant.dimension));
        }
        if ("difficulty".equals(type) || "game_difficulty".equals(type)) {
            if (merchant == null) return true;
            String difficulty = merchant.world.getDifficulty().name().toLowerCase(java.util.Locale.ROOT);
            return matchesString(value, difficulty)
                    || matchesString(value, Integer.toString(merchant.world.getDifficulty().getDifficultyId()));
        }
        if ("local_difficulty".equals(type)) {
            if (merchant == null) return true;
            double local = merchant.world.getDifficultyForLocation(merchant.getPosition()).getAdditionalDifficulty();
            return value.isJsonObject() && withinRange(value.getAsJsonObject(), local);
        }
        if ("not".equals(type)) {
            return !matchesCondition(value.getAsJsonObject(), merchant, random);
        }
        if ("all".equals(type) || "and".equals(type)) {
            for (JsonElement member : value.getAsJsonArray()) {
                if (!matchesCondition(member.getAsJsonObject(), merchant, random)) return false;
            }
            return true;
        }
        if ("any".equals(type) || "or".equals(type)) {
            for (JsonElement member : value.getAsJsonArray()) {
                if (matchesCondition(member.getAsJsonObject(), merchant, random)) return true;
            }
            return false;
        }
        if ("compare".equals(type)) {
            double left = condition.has("left") ? condition.get("left").getAsDouble()
                    : condition.get("value1").getAsDouble();
            double right = condition.has("right") ? condition.get("right").getAsDouble()
                    : condition.get("value2").getAsDouble();
            String operator = condition.has("operator") ? condition.get("operator").getAsString()
                    : condition.get("comparison").getAsString();
            if ("eq".equals(operator) || "==".equals(operator)) return left == right;
            if ("ne".equals(operator) || "!=".equals(operator)) return left != right;
            if ("lt".equals(operator) || "<".equals(operator)) return left < right;
            if ("le".equals(operator) || "<=".equals(operator)) return left <= right;
            if ("gt".equals(operator) || ">".equals(operator)) return left > right;
            if ("ge".equals(operator) || ">=".equals(operator)) return left >= right;
        }
        throw new IllegalArgumentException("Unknown trade condition " + type);
    }

    public static boolean matchesString(JsonElement expected, String actual) {
        if (expected.isJsonArray()) {
            for (JsonElement element : expected.getAsJsonArray()) {
                if (actual.equals(element.getAsString())) return true;
            }
            return false;
        }
        return actual.equals(expected.getAsString());
    }

    public static boolean withinRange(JsonObject range, double value) {
        return (!range.has("min") || value >= range.get("min").getAsDouble())
                && (!range.has("max") || value <= range.get("max").getAsDouble());
    }

    public static boolean matches(MerchantRecipe recipe, JsonObject match) {
        return matchesStack(recipe.getItemToBuy(), match.get("buy"))
                && matchesStack(recipe.getSecondItemToBuy(), match.get("buySecond"))
                && matchesStack(recipe.getItemToSell(), match.get("sell"));
    }

    public static boolean matchesStack(ItemStack actual, @Nullable JsonElement requested) {
        if (requested == null) return true;
        if (!requested.isJsonObject()) throw new IllegalArgumentException("Stack matcher must be an object");
        JsonObject matcher = requested.getAsJsonObject();
        if (matcher.has("id")) {
            ResourceLocation id = new ResourceLocation(matcher.get("id").getAsString());
            if (actual.isEmpty() || !id.equals(actual.getItem().getRegistryName())) return false;
        } else if (matcher.has("meta") || matcher.has("count") || matcher.has("minCount")
                || matcher.has("maxCount") || matcher.has("nbt")) {
            throw new IllegalArgumentException("Stack matcher modifiers require an id");
        }
        if (actual.isEmpty()) return false;
        if (matcher.has("meta") && !matchesInt(actual.getMetadata(), matcher.get("meta"))) return false;
        if (matcher.has("count") && !matchesInt(actual.getCount(), matcher.get("count"))) return false;
        if ((matcher.has("minCount") || matcher.has("maxCount"))
                && !matchesRange(actual.getCount(), matcher, "Count")) return false;
        if (matcher.has("nbt") && !matchesNbt(actual.getTagCompound(), matcher.get("nbt"))) return false;
        return true;
    }

    public static void validateTradeMatcher(JsonObject match) {
        if (!match.has("buy") && !match.has("buySecond") && !match.has("sell")) {
            throw new IllegalArgumentException("Trade matcher requires at least one stack matcher");
        }
        validateStackMatcher(match.get("buy"));
        validateStackMatcher(match.get("buySecond"));
        validateStackMatcher(match.get("sell"));
    }

    public static void validateStackMatcher(@Nullable JsonElement element) {
        if (element == null) return;
        if (!element.isJsonObject()) throw new IllegalArgumentException("Stack matcher must be an object");
        JsonObject matcher = element.getAsJsonObject();
        if (!matcher.has("id") && (matcher.has("meta") || matcher.has("count")
                || matcher.has("minCount") || matcher.has("maxCount") || matcher.has("nbt"))) {
            throw new IllegalArgumentException("Stack matcher modifiers require an id");
        }
        if (matcher.has("id")) new ResourceLocation(matcher.get("id").getAsString());
        if (matcher.has("meta")) validateIntChoice(matcher.get("meta"));
        if (matcher.has("count")) validateIntChoice(matcher.get("count"));
        if (matcher.has("minCount")) matcher.get("minCount").getAsInt();
        if (matcher.has("maxCount")) matcher.get("maxCount").getAsInt();
        if (matcher.has("nbt")) validateNbtChoice(matcher.get("nbt"));
    }

    public static ItemStack readStack(JsonObject entry, Random random) {
        if (entry == null || !entry.has("id")) return ItemStack.EMPTY;
        ResourceLocation id = new ResourceLocation(entry.get("id").getAsString());
        Item item = ForgeRegistries.ITEMS.getValue(id);
        if (item == null) return ItemStack.EMPTY;
        int count = chooseInt(entry, "count", random, 1);
        int metadata = chooseInt(entry, "meta", random, 0);
        if (count < 1 || count > 64 || metadata < 0) {
            throw new IllegalArgumentException("Trade stack has invalid count or metadata");
        }
        ItemStack stack = new ItemStack(item, count, metadata);
        if (entry.has("nbt")) stack.setTagCompound(chooseNbt(entry.get("nbt"), random));
        return stack;
    }

    static <T> List<T> weightedOrder(List<T> source, Random random, java.util.function.ToIntFunction<T> weight) {
        List<T> remaining = new ArrayList<>(source);
        List<T> result = new ArrayList<>();
        while (!remaining.isEmpty()) {
            int index = weightedIndex(remaining, random, weight);
            if (index < 0) break;
            result.add(remaining.remove(index));
        }
        return result;
    }

    static int weightedIndex(List<JsonObject> entries, Random random) {
        return weightedIndex(entries, random, FFDTradeConfiguration::weight);
    }

    public static <T> int weightedIndex(List<T> entries, Random random, java.util.function.ToIntFunction<T> weight) {
        long total = 0;
        for (T entry : entries) total += weight.applyAsInt(entry);
        if (total == 0) return -1;
        long selected = total <= Integer.MAX_VALUE ? random.nextInt((int) total)
                : (long) (random.nextDouble() * total);
        for (int index = 0; index < entries.size(); index++) {
            selected -= weight.applyAsInt(entries.get(index));
            if (selected < 0) return index;
        }
        return -1;
    }

    static int weight(JsonObject entry) {
        if (!entry.has("weight")) return 1;
        try {
            return Math.max(0, entry.get("weight").getAsInt());
        } catch (RuntimeException exception) {
            return 1;
        }
    }

    public static int chooseInt(JsonObject entry, String key, Random random, int defaultValue) {
        if (entry.has(key)) return chooseIntChoice(entry.get(key), random, defaultValue);
        String minKey = "min" + Character.toUpperCase(key.charAt(0)) + key.substring(1);
        String maxKey = "max" + Character.toUpperCase(key.charAt(0)) + key.substring(1);
        if (entry.has(minKey) || entry.has(maxKey)) {
            int minimum = entry.has(minKey) ? entry.get(minKey).getAsInt() : defaultValue;
            int maximum = entry.has(maxKey) ? entry.get(maxKey).getAsInt() : minimum;
            return chooseInt(minimum, maximum, random);
        }
        return defaultValue;
    }

    static int chooseIntChoice(JsonElement element, Random random, int defaultValue) {
        if (element.isJsonObject()) {
            JsonObject range = element.getAsJsonObject();
            int minimum = range.has("min") ? range.get("min").getAsInt() : defaultValue;
            int maximum = range.has("max") ? range.get("max").getAsInt() : minimum;
            return chooseInt(minimum, maximum, random);
        }
        if (element.isJsonArray()) {
            JsonArray values = element.getAsJsonArray();
            if (values.size() == 0) throw new IllegalArgumentException("Trade choice set is empty");
            return values.get(random.nextInt(values.size())).getAsInt();
        }
        return element.getAsInt();
    }

    public static int chooseInt(int minimum, int maximum, Random random) {
        if (minimum > maximum) throw new IllegalArgumentException("Trade range minimum exceeds maximum");
        if (maximum - minimum >= Integer.MAX_VALUE) return minimum;
        return minimum + random.nextInt(maximum - minimum + 1);
    }

    public static NBTTagCompound chooseNbt(JsonElement element, Random random) {
        if (element.isJsonArray()) {
            JsonArray values = element.getAsJsonArray();
            if (values.size() == 0) throw new IllegalArgumentException("Trade NBT choice set is empty");
            return parseNbt(values.get(random.nextInt(values.size())).getAsString());
        }
        return parseNbt(element.getAsString());
    }

    public static boolean matchesInt(int actual, JsonElement requested) {
        if (requested.isJsonArray()) {
            for (JsonElement value : requested.getAsJsonArray()) {
                if (matchesInt(actual, value)) return true;
            }
            return false;
        }
        if (requested.isJsonObject()) {
            JsonObject range = requested.getAsJsonObject();
            int minimum = range.has("min") ? range.get("min").getAsInt() : Integer.MIN_VALUE;
            int maximum = range.has("max") ? range.get("max").getAsInt() : Integer.MAX_VALUE;
            return actual >= minimum && actual <= maximum;
        }
        return actual == requested.getAsInt();
    }

    public static boolean matchesNbt(@Nullable NBTTagCompound actual, JsonElement requested) {
        if (requested.isJsonArray()) {
            for (JsonElement value : requested.getAsJsonArray()) {
                if (matchesNbt(actual, value)) return true;
            }
            return false;
        }
        return parseNbt(requested.getAsString()).equals(actual);
    }

    public static boolean matchesRange(int actual, JsonObject object, String suffix) {
        String minimumKey = "min" + suffix;
        String maximumKey = "max" + suffix;
        int minimum = object.has(minimumKey) ? object.get(minimumKey).getAsInt() : Integer.MIN_VALUE;
        int maximum = object.has(maximumKey) ? object.get(maximumKey).getAsInt() : Integer.MAX_VALUE;
        return actual >= minimum && actual <= maximum;
    }

    public static void validateIntChoice(JsonElement element) {
        if (element.isJsonArray()) {
            if (element.getAsJsonArray().size() == 0) throw new IllegalArgumentException("Trade choice set is empty");
            for (JsonElement value : element.getAsJsonArray()) validateIntChoice(value);
        } else if (element.isJsonObject()) {
            JsonObject range = element.getAsJsonObject();
            if (range.has("min")) range.get("min").getAsInt();
            if (range.has("max")) range.get("max").getAsInt();
        } else element.getAsInt();
    }

    public static void validateNbtChoice(JsonElement element) {
        if (element.isJsonArray()) {
            if (element.getAsJsonArray().size() == 0) throw new IllegalArgumentException("Trade NBT choice set is empty");
            for (JsonElement value : element.getAsJsonArray()) parseNbt(value.getAsString());
        } else parseNbt(element.getAsString());
    }

    public static NBTTagCompound parseNbt(String value) {
        try {
            return JsonToNBT.getTagFromJson(value);
        } catch (Exception exception) {
            throw new IllegalArgumentException("Invalid trade stack NBT", exception);
        }
    }

    public static JsonArray singleton(JsonObject object) {
        JsonArray array = new JsonArray();
        array.add(object);
        return array;
    }

    public static int getCareerLevel(EntityVillager villager) {
        try {
            return ObfuscationReflectionHelper.getPrivateValue(EntityVillager.class, villager,
                    "field_175562_bw");
        } catch (RuntimeException exception) {
            LOGGER.warn("Could not read villager career level", exception);
            return 0;
        }
    }

    public static JsonObject emptyProfile() {
        JsonObject profile = new JsonObject();
        profile.addProperty("enabled", true);
        profile.addProperty("replaceDefaults", false);
        profile.add("remove", new JsonArray());
        profile.add("replace", new JsonArray());
        profile.add("add", new JsonArray());
        profile.add("pools", new JsonArray());
        return profile;
    }

    public static String profileKey(ResourceLocation profession, String career) {
        return profession + "/" + career;
    }

    public static File profileFile(ResourceLocation profession) {
        File directory = new File(new File(configurationDirectory, "villagers"), profession.getResourceDomain());
        return new File(directory, profession.getResourcePath() + ".json");
    }

    @Nullable
    public static JsonObject sanitizeProfile(JsonElement element, String context) {
        if (!element.isJsonObject()) {
            LOGGER.warn("Skipping invalid trade profile for {}: expected an object", context);
            return null;
        }
        JsonObject profile = element.getAsJsonObject();
        validateBoolean(profile, "enabled", false, context);
        validateBoolean(profile, "replaceDefaults", false, context);
        if (profile.has("addAmount")) {
            try {
                if (profile.get("addAmount").getAsInt() < 0) throw new IllegalArgumentException();
            } catch (RuntimeException exception) {
                LOGGER.warn("Ignoring invalid addAmount in trade profile for {}", context);
                profile.remove("addAmount");
            }
        }
        validateArray(profile, "remove", context);
        validateArray(profile, "replace", context);
        validateArray(profile, "add", context);
        validateArray(profile, "pools", context);
        return profile;
    }

    public static void validateBoolean(JsonObject object, String key, boolean invalidValue, String context) {
        if (!object.has(key)) return;
        JsonElement value = object.get(key);
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean()) return;
        LOGGER.warn("Ignoring invalid {} value in trade profile for {}", key, context);
        object.addProperty(key, invalidValue);
    }

    public static void validateArray(JsonObject object, String key, String context) {
        if (!object.has(key) || object.get(key).isJsonArray()) return;
        LOGGER.warn("Ignoring invalid {} list in trade profile for {}", key, context);
        object.add(key, new JsonArray());
    }

    public static void createIfMissing(String relativePath, String contents) throws IOException {
        File file = new File(configurationDirectory, relativePath);
        if (file.exists()) return;
        File parent = file.getParentFile();
        if (parent != null) Files.createDirectories(parent.toPath());
        Files.write(file.toPath(), contents.getBytes(StandardCharsets.UTF_8));
    }

    public static void copyExample(String name) throws IOException {
        File file = new File(configurationDirectory, name);
        if (file.exists()) return;
        String path = "/assets/farmers_future_delight/trades/" + name;
        try (InputStream input = FFDTradeConfiguration.class.getResourceAsStream(path)) {
            if (input == null) throw new IOException("Missing trade example " + path);
            try (FileOutputStream output = new FileOutputStream(file)) {
                byte[] buffer = new byte[8192];
                int length;
                while ((length = input.read(buffer)) != -1) output.write(buffer, 0, length);
            }
        }
    }

    @Nullable
    public static JsonObject readObject(File file) {
        if (!file.exists()) return null;
        try (Reader reader = new InputStreamReader(Files.newInputStream(file.toPath()), StandardCharsets.UTF_8)) {
            return new JsonParser().parse(reader).getAsJsonObject();
        } catch (Exception exception) {
            LOGGER.error("Skipping invalid trade configuration {}", file, exception);
            return null;
        }
    }

    public static void writeObject(File file, JsonObject object) {
        File parent = file.getParentFile();
        try {
            if (parent != null) Files.createDirectories(parent.toPath());
            Files.write(file.toPath(), GSON.toJson(object).getBytes(StandardCharsets.UTF_8));
        } catch (IOException exception) {
            LOGGER.error("Could not write generated trade configuration {}", file, exception);
        }
    }
}
