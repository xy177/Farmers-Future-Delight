package xy177.farmersfuturedelight.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemArmor.ArmorMaterial;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.ISpecialArmor;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import xy177.farmersfuturedelight.common.FFDConfig;

public final class ArmorTrims {
    private static final String TAG = "Trim";
    private static final Map<Item, Armor> ARMOR = new LinkedHashMap<>();
    private static final Map<ResourceLocation, Pattern> PATTERNS = new LinkedHashMap<>();
    private static final Map<ResourceLocation, Material> MATERIALS = new LinkedHashMap<>();

    private ArmorTrims() {
    }

    public static void registerArmor(Item item, EntityEquipmentSlot slot, @Nullable ResourceLocation material) {
        Objects.requireNonNull(item, "item");
        if (slot.getSlotType() != EntityEquipmentSlot.Type.ARMOR) {
            throw new IllegalArgumentException("Trim requires an armor slot");
        }
        ARMOR.put(item, new Armor(slot, material));
    }

    public static void registerMaterial(ResourceLocation id, Ingredient input, String translationKey, int color,
                                        ResourceLocation palette, @Nullable ResourceLocation matchingArmorPalette) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(translationKey, "translationKey");
        Objects.requireNonNull(palette, "palette");
        if (input == Ingredient.EMPTY || color < 0 || color > 0xFFFFFF) {
            throw new IllegalArgumentException("Invalid trim material " + id);
        }
        if (MATERIALS.putIfAbsent(id, new Material(id, input, translationKey, color, palette,
                matchingArmorPalette)) != null) {
            throw new IllegalArgumentException("Duplicate trim material " + id);
        }
    }

    @Nullable
    public static Armor getArmor(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        Item item = stack.getItem();
        Armor registered = ARMOR.get(item);
        if (registered != null || !FFDConfig.moddedArmorTrims
                || !(item instanceof ItemArmor || item instanceof ISpecialArmor)) return registered;
        EntityEquipmentSlot slot = EntityLiving.getSlotForItemStack(stack);
        if (slot.getSlotType() != EntityEquipmentSlot.Type.ARMOR) return null;
        ResourceLocation material = null;
        if (item instanceof ItemArmor) {
            ArmorMaterial armorMaterial = ((ItemArmor) item).getArmorMaterial();
            if (armorMaterial == ArmorMaterial.IRON) {
                material = new ResourceLocation("minecraft", "iron");
            } else if (armorMaterial == ArmorMaterial.GOLD) {
                material = new ResourceLocation("minecraft", "gold");
            } else if (armorMaterial == ArmorMaterial.DIAMOND) {
                material = new ResourceLocation("minecraft", "diamond");
            }
        }
        return new Armor(slot, material);
    }

    @Nullable
    public static Material getMaterial(ResourceLocation id) {
        return MATERIALS.get(id);
    }

    @Nullable
    public static Material findMaterial(@Nullable ItemStack stack) {
        if (stack != null && !stack.isEmpty()) {
            for (Material material : MATERIALS.values()) {
                if (material.input.apply(stack)) return material;
            }
        }
        return null;
    }

    public static List<Material> getMaterials() {
        return Collections.unmodifiableList(new ArrayList<>(MATERIALS.values()));
    }

    public static List<Item> getArmorItems() {
        return Collections.unmodifiableList(new ArrayList<>(ARMOR.keySet()));
    }

    public static List<ItemStack> getArmorStacks() {
        List<ItemStack> stacks = new ArrayList<>();
        for (Item item : ForgeRegistries.ITEMS) {
            if (ARMOR.containsKey(item)) {
                stacks.add(new ItemStack(item));
            } else if (FFDConfig.moddedArmorTrims && (item instanceof ItemArmor || item instanceof ISpecialArmor)) {
                net.minecraft.util.NonNullList<ItemStack> variants = net.minecraft.util.NonNullList.create();
                item.getSubItems(net.minecraft.creativetab.CreativeTabs.SEARCH, variants);
                if (variants.isEmpty()) variants.add(new ItemStack(item));
                for (ItemStack stack : variants) {
                    if (getArmor(stack) != null) stacks.add(stack);
                }
            }
        }
        return stacks;
    }

    public static boolean canApplyTrim(ItemStack stack) {
        return getArmor(stack) != null && !FFDConfig.armorTrimBlacklist.contains(
                String.valueOf(stack.getItem().getRegistryName()));
    }

    public static List<ItemStack> getTrimmableArmorStacks() {
        List<ItemStack> stacks = getArmorStacks();
        stacks.removeIf(stack -> !canApplyTrim(stack));
        return stacks;
    }

    public static void registerPattern(ResourceLocation id, String translationKey,
                                       ResourceLocation humanoid, ResourceLocation leggings) {
        if (PATTERNS.putIfAbsent(id, new Pattern(translationKey, humanoid, leggings)) != null) {
            throw new IllegalArgumentException("Duplicate trim pattern " + id);
        }
    }

    @Nullable
    public static Pattern getPattern(ResourceLocation id) {
        return PATTERNS.get(id);
    }

    @Nullable
    public static Trim getTrim(ItemStack stack) {
        NBTTagCompound tag = stack.getSubCompound(TAG);
        if (tag == null || !tag.hasKey("pattern", Constants.NBT.TAG_STRING)
                || !tag.hasKey("material", Constants.NBT.TAG_STRING)) return null;
        String pattern = tag.getString("pattern");
        String material = tag.getString("material");
        if (pattern.isEmpty() || material.isEmpty()) return null;
        return new Trim(new ResourceLocation(pattern), new ResourceLocation(material));
    }

    public static ItemStack apply(ItemStack stack, ResourceLocation pattern, ResourceLocation material) {
        if (!canApplyTrim(stack) || getMaterial(material) == null) return ItemStack.EMPTY;
        Objects.requireNonNull(pattern, "pattern");
        Trim previous = getTrim(stack);
        if (previous != null && previous.pattern.equals(pattern) && previous.material.equals(material)) {
            return ItemStack.EMPTY;
        }
        ItemStack result = stack.copy();
        result.setCount(1);
        NBTTagCompound trim = new NBTTagCompound();
        trim.setString("pattern", pattern.toString());
        trim.setString("material", material.toString());
        result.setTagInfo(TAG, trim);
        return result;
    }

    public static final class Pattern {
        public final String translationKey;
        public final ResourceLocation humanoid;
        public final ResourceLocation leggings;

        private Pattern(String translationKey, ResourceLocation humanoid, ResourceLocation leggings) {
            this.translationKey = Objects.requireNonNull(translationKey, "translationKey");
            this.humanoid = Objects.requireNonNull(humanoid, "humanoid");
            this.leggings = Objects.requireNonNull(leggings, "leggings");
        }
    }

    public static final class Armor {
        public final EntityEquipmentSlot slot;
        @Nullable public final ResourceLocation material;

        private Armor(EntityEquipmentSlot slot, @Nullable ResourceLocation material) {
            this.slot = slot;
            this.material = material;
        }
    }

    public static final class Material {
        public final ResourceLocation id;
        public final Ingredient input;
        public final String translationKey;
        public final int color;
        public final ResourceLocation palette;
        @Nullable public final ResourceLocation matchingArmorPalette;

        private Material(ResourceLocation id, Ingredient input, String translationKey, int color,
                         ResourceLocation palette, @Nullable ResourceLocation matchingArmorPalette) {
            this.id = id;
            this.input = input;
            this.translationKey = translationKey;
            this.color = color;
            this.palette = palette;
            this.matchingArmorPalette = matchingArmorPalette;
        }

        public ResourceLocation paletteFor(Armor armor) {
            return matchingArmorPalette != null && id.equals(armor.material) ? matchingArmorPalette : palette;
        }
    }

    public static final class Trim {
        public final ResourceLocation pattern;
        public final ResourceLocation material;

        private Trim(ResourceLocation pattern, ResourceLocation material) {
            this.pattern = pattern;
            this.material = material;
        }
    }
}
