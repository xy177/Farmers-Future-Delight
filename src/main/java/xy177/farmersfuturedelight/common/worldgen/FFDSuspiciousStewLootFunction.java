package xy177.farmersfuturedelight.common.worldgen;

import java.util.Random;

import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSyntaxException;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.conditions.LootCondition;
import net.minecraft.world.storage.loot.functions.LootFunction;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDItems;

public final class FFDSuspiciousStewLootFunction extends LootFunction {
    private static final Effect[] EFFECTS = {
            new Effect("night_vision", 7, 10),
            new Effect("jump_boost", 7, 10),
            new Effect("weakness", 6, 8),
            new Effect("blindness", 5, 7),
            new Effect("poison", 10, 20),
            new Effect("saturation", 7, 10)
    };

    private final Effect[] effects;

    public FFDSuspiciousStewLootFunction(LootCondition[] conditions) {
        this(conditions, EFFECTS);
    }

    private FFDSuspiciousStewLootFunction(LootCondition[] conditions, Effect[] effects) {
        super(conditions);
        this.effects = effects;
    }

    @Override
    public ItemStack apply(ItemStack stack, Random random, LootContext context) {
        Effect selected = effects[random.nextInt(effects.length)];
        Potion potion = Potion.getPotionFromResourceLocation(selected.id);
        ItemStack stew = FFDItems.effectiveStack(FFDItems.SUSPICIOUS_STEW);
        if (stew.isEmpty() || potion == null) {
            return stack;
        }
        int duration = selected.minimum + random.nextInt(selected.maximum - selected.minimum + 1);
        if (!potion.isInstant()) duration *= 20;
        if (stew.getItem() == FFDItems.SUSPICIOUS_STEW) {
            stew = ((xy177.farmersfuturedelight.common.item.ItemSuspiciousStew) stew.getItem())
                    .createStack(potion, duration);
        } else {
            stew = PotionUtils.appendEffects(stew, java.util.Collections.singletonList(new PotionEffect(potion, duration)));
        }
        stew.setCount(stack.getCount());
        return stew;
    }

    public static final class Serializer extends LootFunction.Serializer<FFDSuspiciousStewLootFunction> {
        public Serializer() {
            super(new ResourceLocation(FarmerFutureDelight.MODID, "suspicious_stew_effect"),
                    FFDSuspiciousStewLootFunction.class);
        }

        @Override
        public void serialize(JsonObject object, FFDSuspiciousStewLootFunction function,
                              JsonSerializationContext context) {
            if (function.effects == EFFECTS) return;
            JsonArray entries = new JsonArray();
            for (Effect effect : function.effects) {
                JsonObject entry = new JsonObject();
                entry.addProperty("id", effect.id);
                entry.addProperty("min", effect.minimum);
                entry.addProperty("max", effect.maximum);
                entries.add(entry);
            }
            object.add("effects", entries);
        }

        @Override
        public FFDSuspiciousStewLootFunction deserialize(JsonObject object,
                                                          JsonDeserializationContext context,
                                                          LootCondition[] conditions) {
            if (!object.has("effects")) return new FFDSuspiciousStewLootFunction(conditions);
            JsonArray entries = object.getAsJsonArray("effects");
            if (entries.size() < 1 || entries.size() > 64) throw new JsonSyntaxException("Invalid stew effect count");
            Effect[] effects = new Effect[entries.size()];
            for (int index = 0; index < effects.length; index++) {
                JsonObject entry = entries.get(index).getAsJsonObject();
                String id = entry.get("id").getAsString();
                int minimum = entry.get("min").getAsInt();
                int maximum = entry.get("max").getAsInt();
                if (Potion.getPotionFromResourceLocation(id) == null || minimum < 1 || maximum < minimum
                        || maximum > Integer.MAX_VALUE / 20) throw new JsonSyntaxException("Invalid stew effect " + id);
                effects[index] = new Effect(id, minimum, maximum);
            }
            return new FFDSuspiciousStewLootFunction(conditions, effects);
        }
    }

    private static final class Effect {
        private final String id;
        private final int minimum;
        private final int maximum;

        private Effect(String id, int minimum, int maximum) {
            this.id = id;
            this.minimum = minimum;
            this.maximum = maximum;
        }
    }
}
