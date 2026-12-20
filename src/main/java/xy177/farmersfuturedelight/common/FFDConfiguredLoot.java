package xy177.farmersfuturedelight.common;

import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.JsonUtils;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.conditions.LootCondition;
import net.minecraft.world.storage.loot.conditions.LootConditionManager;
import net.minecraft.world.storage.loot.functions.EnchantRandomly;
import net.minecraft.world.storage.loot.functions.LootFunction;
import net.minecraft.world.storage.loot.functions.LootFunctionManager;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public final class FFDConfiguredLoot {
    private FFDConfiguredLoot() {
    }

    public static void register() {
        LootConditionManager.registerCondition(new ItemExists.Serializer());
        LootFunctionManager.registerFunction(new ResolveItem.Serializer());
        LootFunctionManager.registerFunction(new AvailableEnchantments.Serializer());
    }

    static final class ItemExists implements LootCondition {
        private final ResourceLocation item;

        ItemExists(ResourceLocation item) {
            this.item = item;
        }

        @Override
        public boolean testCondition(Random random, LootContext context) {
            return ForgeRegistries.ITEMS.containsKey(item);
        }

        static final class Serializer extends LootCondition.Serializer<ItemExists> {
            Serializer() {
                super(new ResourceLocation(FarmerFutureDelight.MODID, "item_exists"), ItemExists.class);
            }

            @Override
            public void serialize(JsonObject json, ItemExists value, JsonSerializationContext context) {
                json.addProperty("item", value.item.toString());
            }

            @Override
            public ItemExists deserialize(JsonObject json, JsonDeserializationContext context) {
                return new ItemExists(new ResourceLocation(JsonUtils.getString(json, "item")));
            }
        }
    }

    public static final class AvailableEnchantments extends EnchantRandomly {
        private final List<ResourceLocation> ids;
        private final boolean hasAvailableEnchantment;

        AvailableEnchantments(LootCondition[] conditions, List<ResourceLocation> ids,
                              List<Enchantment> available) {
            super(conditions, available);
            this.ids = ids;
            this.hasAvailableEnchantment = !available.isEmpty();
        }

        @Override
        public ItemStack apply(ItemStack stack, Random random, LootContext context) {
            return hasAvailableEnchantment ? super.apply(stack, random, context) : stack;
        }

        static final class Serializer extends LootFunction.Serializer<AvailableEnchantments> {
            Serializer() {
                super(new ResourceLocation(FarmerFutureDelight.MODID, "available_enchantments"),
                        AvailableEnchantments.class);
            }

            @Override
            public void serialize(JsonObject json, AvailableEnchantments value, JsonSerializationContext context) {
                JsonArray enchantments = new JsonArray();
                for (ResourceLocation id : value.ids) enchantments.add(id.toString());
                json.add("enchantments", enchantments);
            }

            @Override
            public AvailableEnchantments deserialize(JsonObject json, JsonDeserializationContext context,
                                                     LootCondition[] conditions) {
                List<ResourceLocation> ids = new ArrayList<>();
                List<Enchantment> available = new ArrayList<>();
                for (JsonElement entry : JsonUtils.getJsonArray(json, "enchantments")) {
                    ResourceLocation id = new ResourceLocation(entry.getAsString());
                    ids.add(id);
                    Enchantment enchantment = ForgeRegistries.ENCHANTMENTS.getValue(id);
                    if (enchantment != null) available.add(enchantment);
                }
                return new AvailableEnchantments(conditions, ids, available);
            }
        }
    }

    public static final class ResolveItem extends LootFunction {
        private final ResourceLocation item;

        ResolveItem(LootCondition[] conditions, ResourceLocation item) {
            super(conditions);
            this.item = item;
        }

        @Override
        public ItemStack apply(ItemStack stack, Random random, LootContext context) {
            Item registered = ForgeRegistries.ITEMS.getValue(item);
            return registered == null ? ItemStack.EMPTY : new ItemStack(registered, stack.getCount());
        }

        static final class Serializer extends LootFunction.Serializer<ResolveItem> {
            Serializer() {
                super(new ResourceLocation(FarmerFutureDelight.MODID, "resolve_item"), ResolveItem.class);
            }

            @Override
            public void serialize(JsonObject json, ResolveItem value, JsonSerializationContext context) {
                json.addProperty("item", value.item.toString());
            }

            @Override
            public ResolveItem deserialize(JsonObject json, JsonDeserializationContext context, LootCondition[] conditions) {
                return new ResolveItem(conditions, new ResourceLocation(JsonUtils.getString(json, "item")));
            }
        }
    }
}
