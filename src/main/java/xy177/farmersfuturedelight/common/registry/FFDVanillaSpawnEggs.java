package xy177.farmersfuturedelight.common.registry;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.MultiPartEntityPart;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemMonsterPlacer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.translation.I18n;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import xy177.farmersfuturedelight.FarmerFutureDelight;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDVanillaSpawnEggs {
    private static final Map<String, Egg> BY_LEGACY_ITEM = new HashMap<>();
    private static final Map<ResourceLocation, Egg> BY_ENTITY = new HashMap<>();

    static {
        for (Egg egg : Egg.values()) {
            BY_LEGACY_ITEM.put(FarmerFutureDelight.MODID + ":" + egg.itemPath, egg);
            BY_ENTITY.put(egg.entityId, egg);
        }
    }

    private FFDVanillaSpawnEggs() {
    }

    public static void register() {
        for (Egg egg : Egg.values()) {
            if (!EntityList.ENTITY_EGGS.containsKey(egg.entityId)) {
                EntityRegistry.registerEgg(egg.entityId, egg.primary, egg.secondary);
            }
        }
    }

    public static boolean addCreativeEgg(NonNullList<ItemStack> items, ItemStack stack) {
        Egg egg = BY_ENTITY.get(ItemMonsterPlacer.getNamedIdFrom(stack));
        return (egg == null || egg.inCreativeInventory) && items.add(stack);
    }

    public static String displayName(String original, ItemStack stack) {
        Egg egg = BY_ENTITY.get(ItemMonsterPlacer.getNamedIdFrom(stack));
        return egg == null ? original : I18n.translateToLocal(
                "item." + FarmerFutureDelight.MODID + "." + egg.itemPath + ".name");
    }

    public static ItemStack pickDragonPart(Entity entity, RayTraceResult target) {
        if (entity instanceof MultiPartEntityPart && ((MultiPartEntityPart) entity).parent instanceof EntityDragon) {
            return ((EntityDragon) ((MultiPartEntityPart) entity).parent).getPickedResult(target);
        }
        return ItemStack.EMPTY;
    }

    @SubscribeEvent
    public static void retireLegacyItems(RegistryEvent.MissingMappings<Item> event) {
        for (RegistryEvent.MissingMappings.Mapping<Item> mapping : event.getAllMappings()) {
            if (BY_LEGACY_ITEM.containsKey(mapping.key.toString())) {
                mapping.ignore();
            }
        }
    }

    public static NBTTagCompound migrateStack(NBTTagCompound serialized) {
        Egg egg = BY_LEGACY_ITEM.get(serialized.getString("id"));
        if (egg == null) {
            return serialized;
        }
        NBTTagCompound converted = serialized.copy();
        NBTTagCompound tag = converted.getCompoundTag("tag");
        NBTTagCompound entityTag = tag.getCompoundTag("EntityTag");
        entityTag.setString("id", egg.entityId.toString());
        tag.setTag("EntityTag", entityTag);
        converted.setTag("tag", tag);
        converted.setString("id", "minecraft:spawn_egg");
        return converted;
    }

    private enum Egg {
        IRON_GOLEM("iron_golem", "villager_golem", 14405058, 7643954, true),
        SNOW_GOLEM("snow_golem", "snowman", 14283506, 8496292, true),
        ENDER_DRAGON("ender_dragon", "ender_dragon", 1842204, 14711290, false),
        WITHER("wither", "wither", 1315860, 5075616, false);

        private final String itemPath;
        private final ResourceLocation entityId;
        private final int primary;
        private final int secondary;
        private final boolean inCreativeInventory;

        Egg(String itemName, String entityName, int primary, int secondary, boolean inCreativeInventory) {
            itemPath = itemName + "_spawn_egg";
            entityId = new ResourceLocation("minecraft", entityName);
            this.primary = primary;
            this.secondary = secondary;
            this.inCreativeInventory = inCreativeInventory;
        }
    }
}
