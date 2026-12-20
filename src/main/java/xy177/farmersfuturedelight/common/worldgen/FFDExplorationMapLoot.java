package xy177.farmersfuturedelight.common.worldgen;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import java.util.Random;
import net.minecraft.item.ItemMap;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.conditions.LootCondition;
import net.minecraft.world.storage.loot.conditions.LootConditionManager;
import net.minecraft.world.storage.loot.functions.LootFunction;
import net.minecraft.world.storage.loot.functions.LootFunctionManager;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.item.FFDMapDecorations;

public final class FFDExplorationMapLoot extends LootFunction {
    private final JsonObject settings;

    private FFDExplorationMapLoot(LootCondition[] conditions, JsonObject settings) {
        super(conditions);
        this.settings = settings;
    }

    static void register() {
        LootFunctionManager.registerFunction(new Serializer());
        LootConditionManager.registerCondition(new DifferentCampBiome.Serializer());
    }

    @Override
    public ItemStack apply(ItemStack stack, Random random, LootContext context) {
        BlockPos origin = FFDModernLootTable.origin();
        if (origin == null) return ItemStack.EMPTY;
        WorldServer world = context.getWorld();
        BlockPos target = FFDExplorationMaps.find(world, origin, settings);
        if (target == null) return ItemStack.EMPTY;
        byte zoom = (byte) (settings.has("zoom") ? settings.get("zoom").getAsInt() : 2);
        ItemStack map = ItemMap.setupNewMap(world, target.getX(), target.getZ(), zoom, true, true);
        ItemMap.renderBiomePreviewMap(world, map);
        FFDMapDecorations.addTarget(map, world, target, settings.get("decoration").getAsString());
        map.setTranslatableName(settings.get("name").getAsString());
        return map;
    }

    private static final class Serializer extends LootFunction.Serializer<FFDExplorationMapLoot> {
        private Serializer() {
            super(new ResourceLocation(FarmerFutureDelight.MODID, "exploration_map"), FFDExplorationMapLoot.class);
        }

        @Override
        public void serialize(JsonObject object, FFDExplorationMapLoot function, JsonSerializationContext context) {
            object.add("map", function.settings);
        }

        @Override
        public FFDExplorationMapLoot deserialize(JsonObject object, JsonDeserializationContext context,
                                                  LootCondition[] conditions) {
            return new FFDExplorationMapLoot(conditions, object.getAsJsonObject("map"));
        }
    }

    private static final class DifferentCampBiome implements LootCondition {
        private final String biome;

        private DifferentCampBiome(String biome) {
            this.biome = biome;
        }

        @Override
        public boolean testCondition(Random random, LootContext context) {
            BlockPos origin = FFDModernLootTable.origin();
            return origin != null && !biome.equals(MapGenFFDAbandonedCamp.variantFor(
                    context.getWorld().getBiome(origin)));
        }

        private static final class Serializer extends LootCondition.Serializer<DifferentCampBiome> {
            private Serializer() {
                super(new ResourceLocation(FarmerFutureDelight.MODID, "different_camp_biome"), DifferentCampBiome.class);
            }

            @Override
            public void serialize(JsonObject object, DifferentCampBiome condition, JsonSerializationContext context) {
                object.addProperty("biome", condition.biome);
            }

            @Override
            public DifferentCampBiome deserialize(JsonObject object, JsonDeserializationContext context) {
                return new DifferentCampBiome(object.get("biome").getAsString());
            }
        }
    }
}
