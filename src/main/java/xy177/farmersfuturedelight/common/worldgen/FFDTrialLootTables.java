package xy177.farmersfuturedelight.common.worldgen;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSyntaxException;
import java.util.Random;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.LootTableList;
import net.minecraft.world.storage.loot.conditions.LootCondition;
import net.minecraft.world.storage.loot.functions.LootFunction;
import net.minecraft.world.storage.loot.functions.LootFunctionManager;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public final class FFDTrialLootTables {
    private FFDTrialLootTables() {}

    static boolean isChamberLoot(String path) {
        return path.startsWith("chests/trial_chambers/") || path.startsWith("dispensers/trial_chambers/")
                || path.startsWith("pots/trial_chambers/");
    }

    public static void register() {
        for (String path : new String[]{"spawners/trial_chamber/key", "spawners/trial_chamber/consumables",
                "spawners/ominous/trial_chamber/key", "spawners/ominous/trial_chamber/consumables",
                "spawners/trial_chamber/items_to_drop_when_ominous", "chests/trial_chambers/reward",
                "chests/trial_chambers/reward_common", "chests/trial_chambers/reward_rare", "chests/trial_chambers/reward_unique",
                "chests/trial_chambers/reward_ominous", "chests/trial_chambers/reward_ominous_common",
                "chests/trial_chambers/reward_ominous_rare", "chests/trial_chambers/reward_ominous_unique",
                "equipment/trial_chamber", "equipment/trial_chamber_melee", "equipment/trial_chamber_ranged",
                "equipment/trial_chamber_chainmail", "equipment/trial_chamber_iron", "equipment/trial_chamber_diamond",
                "chests/trial_chambers/corridor", "chests/trial_chambers/entrance", "chests/trial_chambers/intersection",
                "chests/trial_chambers/intersection_barrel", "chests/trial_chambers/supply", "dispensers/trial_chambers/chamber",
                "dispensers/trial_chambers/corridor", "dispensers/trial_chambers/water", "pots/trial_chambers/corridor"}) {
            LootTableList.register(new ResourceLocation(FarmerFutureDelight.MODID, path));
        }
        LootFunctionManager.registerFunction(new BookEnchantment.Serializer());
    }

    public static final class BookEnchantment extends LootFunction {
        private final ResourceLocation enchantment;
        private final int level;

        private BookEnchantment(LootCondition[] conditions, ResourceLocation enchantment, int level) {
            super(conditions);
            this.enchantment = enchantment;
            this.level = level;
        }

        @Override public ItemStack apply(ItemStack stack, Random random, LootContext context) {
            Enchantment value = ForgeRegistries.ENCHANTMENTS.getValue(enchantment);
            return value == null ? stack : ItemEnchantedBook.getEnchantedItemStack(new EnchantmentData(value, level));
        }

        public static final class Serializer extends LootFunction.Serializer<BookEnchantment> {
            public Serializer() {
                super(new ResourceLocation(FarmerFutureDelight.MODID, "set_book_enchantment"), BookEnchantment.class);
            }
            @Override public void serialize(JsonObject json, BookEnchantment function, JsonSerializationContext context) {
                json.addProperty("enchantment", function.enchantment.toString());
                json.addProperty("level", function.level);
            }
            @Override public BookEnchantment deserialize(JsonObject json, JsonDeserializationContext context, LootCondition[] conditions) {
                ResourceLocation id = new ResourceLocation(json.get("enchantment").getAsString());
                int level = json.get("level").getAsInt();
                if (level < 1) throw new JsonSyntaxException("Invalid book enchantment level " + level);
                return new BookEnchantment(conditions, id, level);
            }
        }
    }
}
