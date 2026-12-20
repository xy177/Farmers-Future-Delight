package xy177.farmersfuturedelight.common.registry;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.init.Items;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.registry.VillagerRegistry.VillagerProfession;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.api.DynamicMerchantTrade;
import xy177.farmersfuturedelight.common.FFDConfig;

public final class FFDModernVillagerTrades {
    private static final Logger LOGGER = LogManager.getLogger("FFD Villager Trades");
    private static final Map<String, JsonObject> LEVELS = new LinkedHashMap<>();
    private static final Map<String, Map<ResourceLocation, FFDTradeCandidate<EntityVillager>>> DYNAMIC_TRADES = new LinkedHashMap<>();
    private static final String LIBRARIAN_BOOKS_FIXED = "librarianBooksFixed";
    public static final String VARIANT_TAG = "farmers_future_delight:villager_variant";
    private static boolean loaded;

    private FFDModernVillagerTrades() {
    }

    public static synchronized void registerDynamicTrade(String profession, int level, ResourceLocation id,
                                                         int weight, DynamicMerchantTrade<EntityVillager> factory) {
        String group = Objects.requireNonNull(profession, "profession") + "/level_" + level;
        Objects.requireNonNull(id, "id");
        load();
        if (!LEVELS.containsKey(group)) throw new IllegalArgumentException("Unknown villager trade group: " + group);
        FFDTradeCandidate<EntityVillager> candidate = FFDTradeCandidate.dynamic(weight, factory);
        DYNAMIC_TRADES.computeIfAbsent(group, key -> new LinkedHashMap<>()).put(id, candidate);
    }

    public static synchronized void addDynamicTrades(String group, List<FFDTradeCandidate<EntityVillager>> candidates) {
        candidates.addAll(DYNAMIC_TRADES.getOrDefault(group, Collections.emptyMap()).values());
    }

    public static boolean populate(EntityVillager villager) {
        if (!FFDConfig.modernVillagerSystem) return false;
        if (FFDProfessionWorkstations.isProfessionUnassigned(villager)) {
            ObfuscationReflectionHelper.setPrivateValue(EntityVillager.class, villager,
                    new MerchantRecipeList(), "field_70963_i");
            return true;
        }
        if (!canManage(villager) || !FFDVillagerRestocking.isManaged(villager)) return false;
        FFDVillagerTypes.ensureType(villager);
        load();
        String profession = getModernProfession(villager);
        if (profession == null) return false;
        NBTTagCompound state = FFDVillagerRestocking.getState(villager);
        int level = Math.max(1, Math.min(5, state.getInteger("level")));
        int generated = state.getInteger("generatedLevel");
        MerchantRecipeList recipes = ObfuscationReflectionHelper.getPrivateValue(EntityVillager.class,
                villager, "field_70963_i");
        if (recipes == null) {
            recipes = new MerchantRecipeList();
            generated = 0;
            ObfuscationReflectionHelper.setPrivateValue(EntityVillager.class, villager, recipes, "field_70963_i");
        }
        for (int rank = generated + 1; rank <= level; rank++) {
            String groupId = profession + "/level_" + rank;
            JsonObject group = LEVELS.get(groupId);
            if (group == null) continue;
            List<FFDTradeCandidate<EntityVillager>> candidates = new ArrayList<>();
            for (JsonElement element : group.getAsJsonArray("trades")) {
                JsonObject trade = element.getAsJsonObject();
                JsonObject definition = trade.getAsJsonObject("definition");
                if (trade.has("weight") && !definition.has("weight")) {
                    definition.add("weight", trade.get("weight"));
                }
                if (matchesMerchant(villager, definition)) {
                    candidates.add(new FFDTradeCandidate<>(FFDTradeConfiguration.weight(definition),
                            (merchant, random) -> FFDTradeItemModifiers.create(definition, random, true, merchant)));
                }
            }
            addDynamicTrades(groupId, candidates);
            MerchantRecipeList additions = FFDTradeCandidate.draw(candidates,
                    group.get("amount").getAsInt(), villager, villager.getRNG());
            FFDTradeConfiguration.applyNewLevel(villager, additions, rank);
            recipes.addAll(additions);
        }
        state.setInteger("level", level);
        state.setInteger("generatedLevel", level);
        if ("librarian".equals(profession)) state.setBoolean(LIBRARIAN_BOOKS_FIXED, true);
        state.setString("profileKey", FFDTradeConfiguration.getVillagerProfileKey(villager));
        ObfuscationReflectionHelper.setPrivateValue(EntityVillager.class, villager, level, "field_175562_bw");
        villager.getEntityData().setBoolean(FFDTradeConfiguration.getAppliedTag(), true);
        FFDVillagerRestocking.wrapOffers(villager, recipes);
        return true;
    }

    public static void refreshUntradedProfile(EntityVillager villager) {
        if (!FFDConfig.modernVillagerSystem) return;
        if (!canManage(villager) || !FFDVillagerRestocking.isManaged(villager)) return;
        NBTTagCompound state = FFDVillagerRestocking.getState(villager);
        restoreLibrarianBook(villager, state);
        if (!FFDTradeConfiguration.shouldUpdateExistingUntradedVillagers()) return;
        if (state.getBoolean("hasTraded") || state.getInteger("experience") != 0) return;
        String key = FFDTradeConfiguration.getVillagerProfileKey(villager);
        if (key.equals(state.getString("profileKey"))) return;
        MerchantRecipeList recipes = ObfuscationReflectionHelper.getPrivateValue(EntityVillager.class,
                villager, "field_70963_i");
        if (recipes == null) return;
        for (MerchantRecipe recipe : recipes) {
            if (recipe.getToolUses() != 0 || !(recipe instanceof FFDModernMerchantRecipe)) return;
        }
        ObfuscationReflectionHelper.setPrivateValue(EntityVillager.class, villager, null, "field_70963_i");
        state.setInteger("generatedLevel", 0);
        populate(villager);
    }

    public static void restoreLibrarianBook(EntityVillager villager, NBTTagCompound state) {
        int generated = state.getInteger("generatedLevel");
        if (generated < 1 || state.getBoolean(LIBRARIAN_BOOKS_FIXED)
                || !villager.getEntityData().getBoolean(FFDTradeConfiguration.getAppliedTag())
                || !"librarian".equals(FFDProfessionWorkstations.getCareerName(villager))
                || FFDTradeConfiguration.hasTradeOverrides(villager)) return;
        MerchantRecipeList recipes = ObfuscationReflectionHelper.getPrivateValue(EntityVillager.class,
                villager, "field_70963_i");
        if (recipes == null || recipes.isEmpty()) return;
        if (recipes.stream().noneMatch(recipe -> recipe.getItemToSell().getItem() == Items.ENCHANTED_BOOK)) {
            load();
            int rank = 1 + villager.getRNG().nextInt(Math.min(generated, 4));
            JsonObject group = LEVELS.get("librarian/level_" + rank);
            if (group == null) return;
            for (JsonElement element : group.getAsJsonArray("trades")) {
                JsonObject definition = element.getAsJsonObject().getAsJsonObject("definition");
                if (!"minecraft:enchanted_book".equals(definition.getAsJsonObject("gives").get("id").getAsString())) {
                    continue;
                }
                MerchantRecipe recipe = FFDTradeItemModifiers.create(definition, villager.getRNG(), true, villager);
                if (recipe == null) return;
                recipes.add(recipe);
                break;
            }
        }
        state.setBoolean(LIBRARIAN_BOOKS_FIXED, true);
    }

    public static boolean canManage(EntityVillager villager) {
        if (!FFDConfig.modernVillagerSystem || villager.getClass() != EntityVillager.class || villager.world.isRemote
                || FFDProfessionWorkstations.isProfessionUnassigned(villager)) return false;
        VillagerProfession profession = villager.getProfessionForge();
        if (profession == null || profession.getRegistryName() == null) return false;
        ResourceLocation id = profession.getRegistryName();
        if (FFDVillagerTypes.MASON.equals(id)) return true;
        if (!"minecraft".equals(id.getResourceDomain()) || "nitwit".equals(id.getResourcePath())) return false;
        String career = FFDProfessionWorkstations.getCareerName(villager);
        if (career == null) return true;
        switch (career) {
            case "farmer":
            case "fisherman":
            case "shepherd":
            case "fletcher":
            case "librarian":
            case "cartographer":
            case "cleric":
            case "armor":
            case "weapon":
            case "tool":
            case "butcher":
            case "leather": return true;
            default: return false;
        }
    }

    public static boolean matchesMerchant(EntityVillager villager, JsonObject definition) {
        if (!definition.has("merchant_predicate")) return true;
        String variant = villager.getEntityData().getString(VARIANT_TAG);
        if (variant.isEmpty()) return false;
        JsonObject condition = definition.getAsJsonObject("merchant_predicate");
        if (!"minecraft:entity_properties".equals(condition.get("type").getAsString())) return false;
        JsonObject predicates = condition.getAsJsonObject("predicate").getAsJsonObject("minecraft:predicates");
        if (predicates == null || !predicates.has("minecraft:villager/variant")) return false;
        JsonElement variants = predicates.get("minecraft:villager/variant");
        if (variants.isJsonPrimitive()) return variants.getAsString().equals("minecraft:" + variant);
        for (JsonElement candidate : variants.getAsJsonArray()) {
            if (candidate.getAsString().equals("minecraft:" + variant)) return true;
        }
        return false;
    }

    @Nullable
    public static String getModernProfession(EntityVillager villager) {
        if (!FFDConfig.modernVillagerSystem) return null;
        VillagerProfession profession = villager.getProfessionForge();
        if (profession == null || profession.getRegistryName() == null) return null;
        ResourceLocation id = profession.getRegistryName();
        String career = FFDProfessionWorkstations.getCareerName(villager);
        if (career == null) {
            int careerIndex = profession.getRandomCareer(villager.getRNG());
            ObfuscationReflectionHelper.setPrivateValue(EntityVillager.class, villager,
                    careerIndex + 1, "field_175563_bv");
            career = profession.getCareer(careerIndex).getName();
        }
        if ("farmers_future_delight:mason".equals(id.toString())) return "mason";
        if (!"minecraft".equals(id.getResourceDomain())) return null;
        switch (career) {
            case "armor": return "armorer";
            case "weapon": return "weaponsmith";
            case "tool": return "toolsmith";
            case "leather": return "leatherworker";
            case "farmer":
            case "fisherman":
            case "shepherd":
            case "fletcher":
            case "librarian":
            case "cartographer":
            case "cleric":
            case "butcher": return career;
            default: return null;
        }
    }

    public static synchronized void load() {
        if (loaded) return;
        loaded = true;
        try (InputStream stream = FFDModernVillagerTrades.class.getResourceAsStream(
                "/assets/farmers_future_delight/trades/villager_defaults.json")) {
            if (stream == null) throw new IllegalStateException("Missing villager trade defaults");
            JsonObject root = new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            for (JsonElement element : root.getAsJsonArray("groups")) {
                JsonObject group = element.getAsJsonObject();
                LEVELS.put(group.get("id").getAsString(), group);
            }
        } catch (Exception exception) {
            LOGGER.error("Cannot load modern villager trade defaults", exception);
        }
    }

    public static Map<String, JsonObject> getDisplayGroups() {
        load();
        Map<String, JsonObject> result = new LinkedHashMap<>();
        for (Map.Entry<String, JsonObject> entry : LEVELS.entrySet()) {
            result.put(entry.getKey(), new JsonParser().parse(entry.getValue().toString()).getAsJsonObject());
        }
        return Collections.unmodifiableMap(result);
    }
}
