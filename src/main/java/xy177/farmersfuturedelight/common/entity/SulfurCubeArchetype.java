package xy177.farmersfuturedelight.common.entity;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import xy177.farmersfuturedelight.common.FFDEnumValues;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDModernItemLookup;

public final class SulfurCubeArchetype {
    public static final String[] NAMES = {"bouncy", "cold", "explosive", "fast_flat", "fast_sliding", "high_resistance",
            "hot", "light", "regular", "slow_bouncy", "slow_flat", "slow_sliding", "sticky"};
    private static final String ROOT = "/assets/" + FarmerFutureDelight.MODID + "/";
    private static final Block[] GLAZED_TERRACOTTA = {Blocks.WHITE_GLAZED_TERRACOTTA, Blocks.ORANGE_GLAZED_TERRACOTTA,
            Blocks.MAGENTA_GLAZED_TERRACOTTA, Blocks.LIGHT_BLUE_GLAZED_TERRACOTTA, Blocks.YELLOW_GLAZED_TERRACOTTA,
            Blocks.LIME_GLAZED_TERRACOTTA, Blocks.PINK_GLAZED_TERRACOTTA, Blocks.GRAY_GLAZED_TERRACOTTA,
            Blocks.SILVER_GLAZED_TERRACOTTA, Blocks.CYAN_GLAZED_TERRACOTTA, Blocks.PURPLE_GLAZED_TERRACOTTA,
            Blocks.BLUE_GLAZED_TERRACOTTA, Blocks.BROWN_GLAZED_TERRACOTTA, Blocks.GREEN_GLAZED_TERRACOTTA,
            Blocks.RED_GLAZED_TERRACOTTA, Blocks.BLACK_GLAZED_TERRACOTTA};

    final String name;
    final float horizontalPower;
    final float verticalPower;
    final double resistance;
    final double bounce;
    final float groundFriction;
    final float airDrag;
    final boolean buoyant;
    final int fuse;
    final float explosionPower;
    final boolean causesFire;
    final float contactDamage;
    final SoundEvent hitSound;
    final SoundEvent pushSound;
    final int pushCooldown;
    final float pushThreshold;

    private SulfurCubeArchetype(String name, JsonObject definition) {
        this.name = name;
        JsonObject powers = definition.getAsJsonObject("knockback_modifiers");
        horizontalPower = powers.get("horizontal_power").getAsFloat();
        verticalPower = powers.get("vertical_power").getAsFloat();
        Map<String, Double> attributes = new HashMap<>();
        for (JsonElement entry : definition.getAsJsonArray("attribute_modifiers")) {
            JsonObject modifier = entry.getAsJsonObject();
            attributes.put(new ResourceLocation(modifier.get("attribute").getAsString()).getResourcePath(),
                    modifier.get("amount").getAsDouble());
        }
        resistance = Math.max(0.0D, attributes.getOrDefault("knockback_resistance", 0.0D));
        bounce = attributes.getOrDefault("bounciness", 0.0D);
        groundFriction = 1.0F + attributes.getOrDefault("friction_modifier", 0.0D).floatValue();
        airDrag = 1.0F + attributes.getOrDefault("air_drag_modifier", 0.0D).floatValue();
        buoyant = definition.has("buoyant") && definition.get("buoyant").getAsBoolean();
        JsonObject explosion = definition.getAsJsonObject("explosion");
        fuse = explosion == null ? -1 : explosion.get("fuse").getAsInt();
        explosionPower = explosion == null ? 0.0F : explosion.get("power").getAsFloat();
        causesFire = explosion != null && explosion.get("causes_fire").getAsBoolean();
        JsonObject contact = definition.getAsJsonObject("contact_damage");
        contactDamage = contact == null ? 0.0F : contact.get("amount").getAsFloat();
        JsonObject sounds = definition.getAsJsonObject("sound_settings");
        hitSound = sound(sounds.get("hit_sound").getAsString());
        pushSound = sound(sounds.get("push_sound").getAsString());
        pushCooldown = (int) (sounds.get("push_sound_cooldown").getAsFloat() * 20.0F);
        pushThreshold = sounds.get("push_sound_impulse_threshold").getAsFloat();
    }

    public static SoundEvent sound(String id) {
        return FFDSounds.sulfurCubeMaterialSound(new ResourceLocation(id));
    }

    public static SulfurCubeArchetype forStack(ItemStack stack) {
        if (stack.isEmpty()) return null;
        Map<Integer, SulfurCubeArchetype> overrides = Materials.OVERRIDES.get(stack.getItem());
        if (overrides != null) {
            SulfurCubeArchetype kind = overrides.getOrDefault(stack.getMetadata(), overrides.get(OreDictionary.WILDCARD_VALUE));
            if (kind != null) return kind;
        }
        Map<Integer, SulfurCubeArchetype> variants = Materials.BY_ITEM.get(stack.getItem());
        if (variants != null) {
            SulfurCubeArchetype kind = variants.get(stack.getMetadata());
            if (kind != null) return kind;
        }
        for (int id : OreDictionary.getOreIDs(stack)) {
            String name = OreDictionary.getOreName(id);
            if ("logWood".equals(name) || "plankWood".equals(name)) return Materials.BOUNCY;
        }
        return null;
    }

    public static Set<Item> dispenserItems() {
        Set<Item> items = Collections.newSetFromMap(new IdentityHashMap<>());
        items.addAll(Materials.BY_ITEM.keySet());
        items.addAll(Materials.OVERRIDES.keySet());
        for (String ore : new String[]{"logWood", "plankWood"}) {
            for (ItemStack stack : OreDictionary.getOres(ore, false)) {
                if (!stack.isEmpty()) items.add(stack.getItem());
            }
        }
        return items;
    }

    private static final class Materials {
        static final Map<Item, Map<Integer, SulfurCubeArchetype>> BY_ITEM = new IdentityHashMap<>();
        static final Map<Item, Map<Integer, SulfurCubeArchetype>> OVERRIDES;
        static final SulfurCubeArchetype BOUNCY;

        static {
            Map<String, SulfurCubeArchetype> kinds = new HashMap<>();
            for (String name : NAMES) {
                JsonObject definition = read("sulfur_cube_archetype/" + name + ".json");
                SulfurCubeArchetype kind = new SulfurCubeArchetype(name, definition);
                add(definition.get("items").getAsString(), kind);
                kinds.put(name, kind);
            }
            BOUNCY = kinds.get("bouncy");
            OVERRIDES = configuredMaterials(kinds);
        }
    }

    public static Map<Item, Map<Integer, SulfurCubeArchetype>> configuredMaterials(
            Map<String, SulfurCubeArchetype> kinds) {
        Map<Item, Map<Integer, SulfurCubeArchetype>> materials = new IdentityHashMap<>();
        for (String entry : FFDConfig.sulfurCubeBlockArchetypes) {
            if (entry.trim().isEmpty()) continue;
            try {
                String[] fields = entry.split(";", -1);
                if (fields.length < 2 || fields.length > 3 || !fields[0].contains(":")) {
                    throw new IllegalArgumentException("expected modid:block;[metadata;]preset");
                }
                Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(fields[0].trim()));
                if (!(item instanceof ItemBlock)) throw new IllegalArgumentException("unknown block item");
                SulfurCubeArchetype kind = kinds.get(fields[fields.length - 1].trim());
                if (kind == null) throw new IllegalArgumentException("unknown preset");
                int metadata = fields.length == 3 ? Integer.parseInt(fields[1].trim()) : OreDictionary.WILDCARD_VALUE;
                if (metadata < 0 || metadata > OreDictionary.WILDCARD_VALUE) {
                    throw new IllegalArgumentException("metadata out of range");
                }
                materials.computeIfAbsent(item, ignored -> new HashMap<>()).put(metadata, kind);
            } catch (IllegalArgumentException exception) {
                LogManager.getLogger(FarmerFutureDelight.MODID).warn(
                        "Skipping sulfurCubeBlockArchetypes entry '{}': {}", entry, exception.getMessage());
            }
        }
        return materials;
    }

    public static void add(String id, SulfurCubeArchetype kind) {
        if (id.startsWith("#")) {
            String tag = new ResourceLocation(id.substring(1)).getResourcePath();
            for (JsonElement entry : read("sulfur_cube_tags/" + tag + ".json").getAsJsonArray("values")) {
                add(entry.isJsonObject() ? entry.getAsJsonObject().get("id").getAsString() : entry.getAsString(), kind);
            }
            return;
        }
        ItemStack stack = legacyStack(id);
        if (!stack.isEmpty()) Materials.BY_ITEM.computeIfAbsent(stack.getItem(), item -> new HashMap<>())
                .put(stack.getMetadata(), kind);
    }

    public static ItemStack legacyStack(String id) {
        String name = new ResourceLocation(id).getResourcePath();
        switch (name) {
            case "coarse_dirt": return new ItemStack(Blocks.DIRT, 1, 1);
            case "grass_block": return new ItemStack(Blocks.GRASS);
            case "wet_sponge": return new ItemStack(Blocks.SPONGE, 1, 1);
            case "jack_o_lantern": return new ItemStack(Blocks.LIT_PUMPKIN);
            case "mushroom_stem": return new ItemStack(Blocks.BROWN_MUSHROOM_BLOCK, 1, 10);
            case "magma_block": return new ItemStack(Blocks.MAGMA);
            default: break;
        }
        for (int dyeIndex = 0; dyeIndex < FFDEnumValues.DYE_COUNT; dyeIndex++) {
            EnumDyeColor color = FFDEnumValues.dyeColor(dyeIndex);
            String prefix = color == EnumDyeColor.SILVER ? "light_gray_" : color.getName() + "_";
            if (name.equals(prefix + "concrete")) return new ItemStack(Blocks.CONCRETE, 1, color.getMetadata());
            if (name.equals(prefix + "concrete_powder")) return new ItemStack(Blocks.CONCRETE_POWDER, 1, color.getMetadata());
            if (name.equals(prefix + "glazed_terracotta")) return new ItemStack(GLAZED_TERRACOTTA[color.getMetadata()]);
        }
        return FFDModernItemLookup.resolve(id);
    }

    public static JsonObject read(String path) {
        try (InputStream stream = SulfurCubeArchetype.class.getResourceAsStream(ROOT + path)) {
            return new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException exception) {
            throw new IllegalStateException(path, exception);
        }
    }
}
