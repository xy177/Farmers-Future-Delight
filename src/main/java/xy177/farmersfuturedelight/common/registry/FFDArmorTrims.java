package xy177.farmersfuturedelight.common.registry;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.storage.loot.LootEntry;
import net.minecraft.world.storage.loot.LootEntryEmpty;
import net.minecraft.world.storage.loot.LootEntryItem;
import net.minecraft.world.storage.loot.LootPool;
import net.minecraft.world.storage.loot.RandomValueRange;
import net.minecraft.world.storage.loot.conditions.LootCondition;
import net.minecraft.world.storage.loot.functions.LootFunction;
import net.minecraft.world.storage.loot.functions.SetCount;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.oredict.OreIngredient;
import net.minecraftforge.oredict.ShapedOreRecipe;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.ArmorTrims;
import xy177.farmersfuturedelight.api.WorkstationRecipes;
import xy177.farmersfuturedelight.common.item.ItemArmorTrimTemplate;

public final class FFDArmorTrims {
    private static final String MOD = FarmerFutureDelight.MODID;
    private static final LootCondition[] CONDITIONS = new LootCondition[0];
    private static final Map<ResourceLocation, Template> TEMPLATES = new LinkedHashMap<>();
    private static final Map<String, LootPoolSpec> LOOT = new LinkedHashMap<>();
    private static boolean inputsRegistered;
    private static final Ingredient ARMOR = new Ingredient(0) {
        @Override
        public boolean apply(@Nullable ItemStack stack) {
            return ArmorTrims.canApplyTrim(stack);
        }

        @Override
        public ItemStack[] getMatchingStacks() {
            return ArmorTrims.getTrimmableArmorStacks().toArray(new ItemStack[0]);
        }

        @Override
        public boolean isSimple() {
            return false;
        }
    };
    private static final Ingredient MATERIAL = new Ingredient(0) {
        @Override
        public boolean apply(@Nullable ItemStack stack) {
            return ArmorTrims.findMaterial(stack) != null;
        }

        @Override
        public ItemStack[] getMatchingStacks() {
            return ArmorTrims.getMaterials().stream()
                    .flatMap(material -> Arrays.stream(material.input.getMatchingStacks()))
                    .filter(stack -> !stack.isEmpty()).toArray(ItemStack[]::new);
        }

        @Override
        public boolean isSimple() {
            return false;
        }
    };

    static {
        Template sentry = template("sentry", "cobblestone", "pillager_outpost");
        Template dune = template("dune", "sandstone", "desert_pyramid");
        Template coast = template("coast", "cobblestone", "shipwreck");
        Template wild = template("wild", "mossy_cobblestone", "jungle_temple");
        Template ward = template("ward", "cobbled_deepslate", "ancient_city");
        Template eye = template("eye", "end_stone", "stronghold");
        Template vex = template("vex", "cobblestone", "woodland_mansion");
        Template tide = template("tide", "prismarine", "elder_guardian");
        Template snout = template("snout", "blackstone", "bastion");
        Template rib = template("rib", "netherrack", "nether_bridge");
        Template spire = template("spire", "purpur_block", "end_city");
        template("wayfinder", "terracotta", "trail_ruins_rare");
        template("shaper", "terracotta", "trail_ruins_rare");
        Template silence = template("silence", "cobbled_deepslate", "ancient_city");
        template("raiser", "terracotta", "trail_ruins_rare");
        template("host", "terracotta", "trail_ruins_rare");
        template("bolt", "copper_block", "trial_chambers");
        template("flow", "breeze_rod", "trial_chambers");

        chest(sentry, 3, 2, "pillager_outpost");
        chest(dune, 6, 2, "desert_pyramid");
        chest(coast, 5, 2, "shipwreck_map", "shipwreck_supply", "shipwreck_treasure");
        chest(wild, 2, 2, "jungle_temple");
        LOOT.put("chests/ancient_city", new LootPoolSpec(75, new LootChoice(ward, 4, 1),
                new LootChoice(silence, 1, 1)));
        chest(eye, 9, 1, "stronghold_corridor");
        chest(eye, 0, 1, "stronghold_library");
        chest(vex, 1, 1, "woodland_mansion");
        chest(snout, 11, 1, "bastion_bridge", "bastion_hoglin_stable", "bastion_other", "bastion_treasure");
        chest(rib, 14, 1, "nether_bridge");
        chest(spire, 14, 1, "end_city_treasure");
        LOOT.put("entities/elder_guardian", new LootPoolSpec(4, new LootChoice(tide, 1, 1)));
    }

    private FFDArmorTrims() {
    }

    public static Template template(String pattern, String copyBase, String source) {
        Template template = new Template(new ItemArmorTrimTemplate(pattern), copyBase, source);
        TEMPLATES.put(template.item.pattern, template);
        return template;
    }

    public static void chest(Template template, int empty, int count, String... tables) {
        for (String table : tables) {
            LOOT.put("chests/" + table, new LootPoolSpec(empty, new LootChoice(template, 1, count)));
        }
    }

    public static ItemArmorTrimTemplate[] items() {
        return TEMPLATES.values().stream().map(template -> template.item).toArray(ItemArmorTrimTemplate[]::new);
    }

    @Nullable
    public static Template getTemplate(ResourceLocation pattern) {
        return TEMPLATES.get(pattern);
    }

    public static boolean isTrimRecipe(WorkstationRecipes.Recipe recipe) {
        return recipe.getType() == WorkstationRecipes.Type.SMITHING
                && recipe.getIngredients().get(1) == ARMOR && recipe.getIngredients().get(2) == MATERIAL;
    }

    public static boolean isTrimTemplate(ItemStack stack) {
        for (WorkstationRecipes.Recipe recipe : WorkstationRecipes.getRecipes(WorkstationRecipes.Type.SMITHING)) {
            if (isTrimRecipe(recipe) && recipe.getIngredients().get(0).apply(stack)) return true;
        }
        return false;
    }

    public static void addCopyRecipes(List<IRecipe> recipes) {
        for (Template template : TEMPLATES.values()) {
            ItemStack base = FFDModernItemLookup.resolve("minecraft:" + template.copyBase);
            if (base.isEmpty()) continue;
            Object copyBase = "bolt".equals(template.item.pattern.getResourcePath())
                    ? Ingredient.fromStacks(base, FFDModernItemLookup.resolve("minecraft:waxed_copper_block")) : base;
            recipes.add(new ShapedOreRecipe(null, new ItemStack(template.item, 2),
                    "#S#", "#C#", "###", '#', Items.DIAMOND, 'S', template.item, 'C', copyBase)
                    .setMirrored(false).setRegistryName(template.item.getRegistryName()));
        }
    }

    public static void registerInputs() {
        if (inputsRegistered) return;
        for (Template template : TEMPLATES.values()) {
            ResourceLocation pattern = template.item.pattern;
            ArmorTrims.registerPattern(pattern, template.translationKey(),
                    new ResourceLocation(MOD, "textures/trims/entity/humanoid/" + pattern.getResourcePath() + ".png"),
                    new ResourceLocation(MOD, "textures/trims/entity/humanoid_leggings/" + pattern.getResourcePath() + ".png"));
        }
        armor(null, Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS,
                Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS,
                FFDItems.TURTLE_HELMET);
        armor("copper", FFDCopperEquipment.HELMET, FFDCopperEquipment.CHESTPLATE,
                FFDCopperEquipment.LEGGINGS, FFDCopperEquipment.BOOTS);
        armor("iron", Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS);
        armor("gold", Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS);
        armor("diamond", Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS);
        armor("netherite", FFDItems.NETHERITE_HELMET, FFDItems.NETHERITE_CHESTPLATE,
                FFDItems.NETHERITE_LEGGINGS, FFDItems.NETHERITE_BOOTS);

        material("amethyst", FFDItems.effectiveStack(FFDItems.AMETHYST_SHARD), "gemAmethyst", 0x9A5CC6, false);
        material("copper", FFDItems.effectiveStack(FFDItems.COPPER_INGOT), "ingotCopper", 0xB4684D, true);
        material("diamond", new ItemStack(Items.DIAMOND), "gemDiamond", 0x6EECD2, true);
        material("emerald", new ItemStack(Items.EMERALD), "gemEmerald", 0x11A036, false);
        material("gold", new ItemStack(Items.GOLD_INGOT), "ingotGold", 0xDEB12D, true);
        material("iron", new ItemStack(Items.IRON_INGOT), "ingotIron", 0xECECEC, true);
        material("lapis", new ItemStack(Items.DYE, 1, 4), "gemLapis", 0x416E97, false);
        material("netherite", FFDItems.effectiveStack(FFDItems.NETHERITE_INGOT), "ingotNetherite", 0x625859, true);
        material("quartz", new ItemStack(Items.QUARTZ), "gemQuartz", 0xE3D4C4, false);
        material("redstone", new ItemStack(Items.REDSTONE), "dustRedstone", 0x971607, false);
        ArmorTrims.registerMaterial(new ResourceLocation("minecraft", "resin"),
                Ingredient.fromStacks(new ItemStack(FFDItems.RESIN_BRICK)), "trim_material." + MOD + ".resin",
                0xFC7812, new ResourceLocation(MOD, "textures/palettes/trim/resin.png"), null);
        inputsRegistered = true;
    }

    static void registerRecipes() {
        registerInputs();
        for (Template template : TEMPLATES.values()) {
            ResourceLocation id = template.recipeId();
            if (WorkstationRecipes.get(WorkstationRecipes.Type.SMITHING, id) != null) continue;
            registerTrimRecipe(id, template.item.pattern, Ingredient.fromItem(template.item));
        }
    }

    static void registerCustomPattern(ResourceLocation id, Ingredient template, String translationKey,
                                      ResourceLocation humanoid, ResourceLocation leggings) {
        if (template == Ingredient.EMPTY) throw new IllegalArgumentException("Empty trim template " + id);
        ArmorTrims.registerPattern(id, translationKey, humanoid, leggings);
        registerTrimRecipe(id, id, template);
    }

    public static void registerTrimRecipe(ResourceLocation id, ResourceLocation pattern, Ingredient template) {
        WorkstationRecipes.register(WorkstationRecipes.Type.SMITHING, id, Arrays.asList(template, ARMOR, MATERIAL),
                inputs -> {
                    ArmorTrims.Material material = ArmorTrims.findMaterial(inputs.get(2));
                    return material == null ? ItemStack.EMPTY : ArmorTrims.apply(inputs.get(1), pattern, material.id);
                }, 1, 0.0F);
    }

    public static void armor(@Nullable String material, Item... items) {
        ResourceLocation id = material == null ? null : new ResourceLocation("minecraft", material);
        for (Item item : items) {
            if (FFDItems.isItemRegistered(item)) {
                ArmorTrims.registerArmor(item, ((ItemArmor) item).armorType, id);
            }
        }
    }

    public static void material(String name, ItemStack stack, String ore, int color, boolean darker) {
        Ingredient dictionary = new OreIngredient(ore);
        Ingredient input = stack.isEmpty() ? dictionary : trimMaterialIngredient(stack, dictionary);
        String path = "textures/palettes/trim/" + name;
        ArmorTrims.registerMaterial(new ResourceLocation("minecraft", name), input,
                "trim_material." + MOD + "." + name, color, new ResourceLocation(MOD, path + ".png"),
                darker ? new ResourceLocation(MOD, path + "_darker.png") : null);
    }

    public static Ingredient trimMaterialIngredient(ItemStack stack, Ingredient dictionary) {
        Ingredient base = Ingredient.fromStacks(stack);
        return new Ingredient(0) {
            @Override
            public boolean apply(@Nullable ItemStack input) {
                return base.apply(input) || dictionary.apply(input);
            }

            @Override
            public ItemStack[] getMatchingStacks() {
                return Stream.concat(Arrays.stream(base.getMatchingStacks()), Arrays.stream(dictionary.getMatchingStacks()))
                        .toArray(ItemStack[]::new);
            }

            @Override
            public boolean isSimple() {
                return false;
            }
        };
    }

    public static void addLoot(LootTableLoadEvent event) {
        ResourceLocation id = event.getName();
        String domain = id.getResourceDomain();
        if (!"minecraft".equals(domain) && !MOD.equals(domain)) return;
        LootPoolSpec spec = LOOT.get(id.getResourcePath());
        if (spec == null || event.getTable().getPool(MOD + ":armor_trims") != null) return;
        List<LootEntry> entries = new ArrayList<>();
        if (spec.empty > 0) {
            entries.add(new LootEntryEmpty(spec.empty, 0, CONDITIONS, MOD + ":empty"));
        }
        for (LootChoice choice : spec.choices) {
            LootFunction[] functions = choice.count > 1
                    ? new LootFunction[]{new SetCount(CONDITIONS, new RandomValueRange(choice.count))}
                    : new LootFunction[0];
            entries.add(new LootEntryItem(choice.template.item, choice.weight, 0, functions, CONDITIONS,
                    choice.template.item.getRegistryName().toString()));
        }
        event.getTable().addPool(new LootPool(entries.toArray(new LootEntry[0]), CONDITIONS,
                new RandomValueRange(1), new RandomValueRange(0), MOD + ":armor_trims"));
    }

    public static final class Template {
        public final ItemArmorTrimTemplate item;
        public final String copyBase;
        public final String source;

        private Template(ItemArmorTrimTemplate item, String copyBase, String source) {
            this.item = item;
            this.copyBase = copyBase;
            this.source = source;
        }

        public ResourceLocation recipeId() {
            return new ResourceLocation(MOD, item.getRegistryName().getResourcePath() + "_smithing_trim");
        }

        public String translationKey() {
            return "trim_pattern." + MOD + "." + item.pattern.getResourcePath();
        }
    }

    private static final class LootPoolSpec {
        final int empty;
        final LootChoice[] choices;

        LootPoolSpec(int empty, LootChoice... choices) {
            this.empty = empty;
            this.choices = choices;
        }
    }

    private static final class LootChoice {
        final Template template;
        final int weight;
        final int count;

        LootChoice(Template template, int weight, int count) {
            this.template = template;
            this.weight = weight;
            this.count = count;
        }
    }
}
