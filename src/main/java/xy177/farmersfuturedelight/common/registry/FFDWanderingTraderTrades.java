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
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.village.MerchantRecipeList;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.api.DynamicMerchantTrade;
import xy177.farmersfuturedelight.common.entity.EntityWanderingTrader;

public final class FFDWanderingTraderTrades {
    private static final Logger LOGGER = LogManager.getLogger("FFD Wandering Trader");
    private static final List<Group> GROUPS = new ArrayList<>();
    private static final Map<ResourceLocation, FFDTradeCandidate<EntityWanderingTrader>> COMMON_TRADES = new LinkedHashMap<>();
    private static boolean loaded;

    private FFDWanderingTraderTrades() {
    }

    public static synchronized void registerDynamicTrade(ResourceLocation id, int weight,
                                                         DynamicMerchantTrade<EntityWanderingTrader> factory) {
        COMMON_TRADES.put(Objects.requireNonNull(id, "id"), FFDTradeCandidate.dynamic(weight, factory));
    }

    public static MerchantRecipeList create(Random random) {
        return create(null, random);
    }

    public static MerchantRecipeList create(@Nullable EntityWanderingTrader merchant, Random random) {
        load();
        MerchantRecipeList result = new MerchantRecipeList();
        for (Group group : GROUPS) {
            List<FFDTradeCandidate<EntityWanderingTrader>> candidates = new ArrayList<>();
            for (JsonObject definition : group.trades) {
                candidates.add(new FFDTradeCandidate<>(FFDTradeConfiguration.weight(definition),
                        (trader, rng) -> FFDTradeItemModifiers.create(definition, rng, false)));
            }
            if (group.common && merchant != null && !merchant.world.isRemote) addCommonTrades(candidates);
            result.addAll(FFDTradeCandidate.draw(candidates, group.amount, merchant, random));
        }
        return result;
    }

    public static synchronized void addCommonTrades(List<FFDTradeCandidate<EntityWanderingTrader>> candidates) {
        candidates.addAll(COMMON_TRADES.values());
    }

    public static synchronized void load() {
        if (loaded) return;
        loaded = true;
        String path = "/assets/farmers_future_delight/trades/wandering_trader_defaults.json";
        try (InputStream stream = FFDWanderingTraderTrades.class.getResourceAsStream(path)) {
            if (stream == null) throw new IllegalStateException("Missing " + path);
            JsonObject root = new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            for (JsonElement element : root.getAsJsonArray("groups")) {
                JsonObject groupDefinition = element.getAsJsonObject();
                Group group = new Group(groupDefinition.get("amount").getAsInt(),
                        groupDefinition.has("id") && "common".equals(groupDefinition.get("id").getAsString()));
                for (JsonElement tradeElement : groupDefinition.getAsJsonArray("trades")) {
                    JsonObject trade = tradeElement.getAsJsonObject();
                    JsonObject definition = trade.getAsJsonObject("definition");
                    if (trade.has("weight") && !definition.has("weight")) {
                        definition.add("weight", trade.get("weight"));
                    }
                    ItemStack input = stack(definition.getAsJsonObject("wants"));
                    ItemStack output = stack(definition.getAsJsonObject("gives"));
                    if (input.isEmpty() || output.isEmpty()) {
                        LOGGER.debug("Unavailable trader offer {}: item outside the active content registry", trade.get("id"));
                        continue;
                    }
                    group.trades.add(definition);
                }
                GROUPS.add(group);
            }
        } catch (Exception exception) {
            GROUPS.clear();
            LOGGER.error("Cannot load wandering trader defaults", exception);
        }
    }

    public static ItemStack stack(JsonObject definition) {
        return FFDTradeItemModifiers.stack(definition);
    }

    private static final class Group {
        private final int amount;
        private final boolean common;
        private final List<JsonObject> trades = new ArrayList<>();

        private Group(int amount, boolean common) {
            this.amount = amount;
            this.common = common;
        }
    }

    public static List<JsonObject> getDisplayOffers() {
        load();
        List<JsonObject> result = new ArrayList<>();
        for (Group group : GROUPS) {
            for (JsonObject offer : group.trades) {
                result.add(new JsonParser().parse(offer.toString()).getAsJsonObject());
            }
        }
        return Collections.unmodifiableList(result);
    }
}
