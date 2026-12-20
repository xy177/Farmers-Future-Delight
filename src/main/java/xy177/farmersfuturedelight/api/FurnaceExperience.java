package xy177.farmersfuturedelight.api;

import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

public final class FurnaceExperience {
    private static final Map<Item, Map<Integer, Float>> EXPERIENCE = new HashMap<>();

    private FurnaceExperience() {
    }

    public static void register(ItemStack input, float experience) {
        if (input.isEmpty() || !Float.isFinite(experience) || experience < 0.0F) {
            throw new IllegalArgumentException("Expected a furnace input and nonnegative finite experience");
        }
        EXPERIENCE.computeIfAbsent(input.getItem(), item -> new HashMap<>()).put(input.getMetadata(), experience);
    }

    @Nullable
    public static Float getRegisteredExperience(ItemStack input) {
        if (input.isEmpty()) return null;
        Map<Integer, Float> variants = EXPERIENCE.get(input.getItem());
        return variants == null ? null : variants.getOrDefault(input.getMetadata(), variants.get(OreDictionary.WILDCARD_VALUE));
    }
}
