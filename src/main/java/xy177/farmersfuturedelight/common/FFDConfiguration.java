package xy177.farmersfuturedelight.common;

import it.unimi.dsi.fastutil.objects.Object2BooleanLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanMaps;
import it.unimi.dsi.fastutil.objects.Object2ByteOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.item.EnumDyeColor;
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

import java.io.File;
import java.util.Arrays;
import java.util.List;

public final class FFDConfiguration extends Configuration {
    public static final String AUTO_COMPATIBILITY = "automatic_compatibility";
    public static final String AUTO_COMPATIBILITY_RULES = "rules";
    public static final String CLIENT = "general.client";
    public static final String FRIENDS = "general.friends";
    public static final String DEEP_CAVES = "caves_and_cliffs.generation";
    private static final String ENABLED = "enabled";
    private static final String GROUP_ENABLED = "enable_";
    private static final byte GROUP_ON = 1;
    private static final byte GROUP_OFF = -1;
    private static final String[] LEGACY_CATEGORIES = {
            "features", "gameplay", "worldgen", "growth", "particles", "compatibility", "commands", "debug"
    };
    private static final Object2ObjectLinkedOpenHashMap<String, String[]> GROUPS = new Object2ObjectLinkedOpenHashMap<>();
    private static final Object2ObjectLinkedOpenHashMap<String, String> MATCHES = new Object2ObjectLinkedOpenHashMap<>();
    private static final Object2ObjectLinkedOpenHashMap<String, String> CONTENT = new Object2ObjectLinkedOpenHashMap<>();
    private static final Object2ObjectLinkedOpenHashMap<String, String> CONTENT_ALIASES = new Object2ObjectLinkedOpenHashMap<>();
    private static final Wildcard[] CONTENT_WILDCARDS;

    static {
        theme("aquatic", "mobs plants blocks items mechanics generation");
        group("aquatic.generation", "shipwreckMode");
        group("aquatic.mobs", "fish dolphin drowned turtle phantom");
        group("aquatic.plants", "kelp seagrass seaPickle coral");
        group("aquatic.blocks", "blueIce strippedWood pumpkin prismarineDecor conduit bubbleColumn");
        group("aquatic.items", "trident impaling");
        group("aquatic.mechanics", "waterlogging fluidlogging waterVisualMode waterSinking waterDrowning gradualAirRecovery modernUnderwaterFog aquaAcrobatics");
        theme("village_and_pillage", "mobs plants blocks items mechanics generation");
        group("village_and_pillage.mobs", "pillager ravager cat fox panda wanderingTrader");
        group("village_and_pillage.plants", "sweetBerry berryHarvest bambooMode flowersMode");
        group("village_and_pillage.blocks", "barrel smoker blastFurnace composter stonecutter grindstone cartographyTable loom lectern fletchingTable smithingTable bell stoneDecor scaffolding lantern campfire");
        group("village_and_pillage.items", "crossbow suspiciousStew leatherHorseArmor");
        group("village_and_pillage.mechanics", "modernVillagerSystem modernBedSpawn illagersIgnoreBabyVillagers villagerWorkstationLossParticles legacyDyeCompatibility");
        group("village_and_pillage.generation", "modernVillage");

        theme("buzzy_bees", "mobs blocks items generation");
        group("buzzy_bees.mobs", "beeAdditionalPollinationTargets");
        group("buzzy_bees", "honeyMode");
        group("buzzy_bees.generation", "beeNest");
        theme("nether_update", "mobs plants blocks items generation");
        group("nether_update.mobs", "hoglin zoglin strider piglinMode piglinBrute zombifiedPiglin");
        group("nether_update.plants", "crimsonMode warpedMode");
        group("nether_update.blocks", "basalt netherGoldOre blackstone quartzBricks cryingObsidian netherBricks target lodestone respawnAnchor soulFire soulCampfire crimsonWood warpedWood");
        group("nether_update.items", "netherite soulSpeed pigstep");
        group("nether_update.generation", "modernNether netherForest crimsonForest crimsonFungi warpedForest warpedFungi netherSprouts netherHugeFungus netherVegetation weepingVines twistingVines bastionRemnant ruinedPortal");

        theme("caves_and_cliffs", "mobs plants blocks items mechanics generation");
        group("caves_and_cliffs.mobs", "glowSquid axolotl goat");
        group("caves_and_cliffs.plants", "glowBerry moss azalea dripleaf rootedDirt hangingRoots sporeBlossom glowLichen");
        group("caves_and_cliffs.blocks", "amethyst deepslate copperMode dripstone ironChain lightBlock candle powderSnow modernCauldron cauldron");
        group("caves_and_cliffs.items", "rawOre oresDropRawMaterials otherside");
        group("caves_and_cliffs.mechanics", "experienceOrbMerging hostileMobsRequireZeroBlockLight shovelCreatesDirtPath glowItemFrame");
        group("caves_and_cliffs.generation", "deepCaves modernOre modernFossil cavesAndCliffs modernCoal modernIron modernGold modernRedstone modernDiamond modernLapis modernCopper modernEmerald modernTuff modernInfested modernGranite modernDiorite modernDirt modernGravel modernAndesite lushCave cloudHeightMode");

        theme("wild_update", "mobs plants blocks items generation");
        group("wild_update.mobs", "allay frog tadpole warden");
        group("wild_update.generation", "legacyMangroveSwamp");
        theme("trails_and_tales", "mobs plants blocks items generation");
        group("trails_and_tales.mobs", "camelMode sniffer");
        group("trails_and_tales.blocks", "chiseledBookshelf signText");
        group("trails_and_tales.items", "separateSmithingTrimRecipes moddedArmorTrims armorTrimBlacklist");
        group("trails_and_tales.generation", "legacyCherryGrove legacyTrailRuins");
        theme("armored_paws", "mobs items");
        theme("tricky_trials", "mobs blocks items generation");
        group("tricky_trials.generation", "extendedTrialChambers deepCavesTrialChambers legacyTrialChambers");
        theme("bundles_of_bravery", "items");
        group("bundles_of_bravery.items", "bundleMode modernGoldenAppleRarity");
        theme("garden_awakens", "mobs plants blocks items generation");
        group("garden_awakens.generation", "paleGardenGenerationMode");
        theme("spring_to_life", "plants items mechanics");
        group("spring_to_life.mechanics", "modernBabyModels");
        theme("chase_the_skies", "mobs blocks items mechanics");
        group("chase_the_skies.mechanics", "modernClouds cloudRenderDistance modernLeashRendering modernSaddleCrafting playerLocatorBar");
        theme("copper_age", "mobs blocks items");
        theme("mounts_of_mayhem", "mobs items");
        theme("tiny_takeover", "plants");
        theme("chaos_cubed", "mobs blocks items generation");
        group("chaos_cubed.mobs", "sulfurCubeBlockArchetypes");
        theme("wilderness_bound", "plants blocks items generation");
        theme("deep_freeze", "mobs blocks items generation");
        theme("general", "gameplay display client friends commands recipes diagnostics");
        group("general.display", "endFlashes smoothBiomeSkyColors modernSkyOcclusion modernRenderDistanceFog modernAtmosphericFog smoothBiomeFog improvedSkyFog improvedTransparency creativeInventoryMode modernWorldLoadingScreen modernMenuVisuals modernCreateWorldScreen mainMenuBackgroundBlur menuPanorama");
        group("general.gameplay", "cookingRecipeBook enchantingTableEmitsLight pistonBreakParticles infestedBlocksHalfBreakTime shulkerDuplication shearsStopPlantGrowth");
        group("general.commands", "commandCompletion gameModeSwitcher scheduledFunctionPermissionLevel");

        content("aquatic.mobs", "cod salmon pufferfish tropical_fish");
        content("aquatic.generation", "ocean_ruin buried_treasure");
        content("wild_update.plants", "mangrove_propagule");
        content("wild_update.blocks", "mud packed_mud mud_bricks sculk reinforced_deepslate mangrove_log mangrove_leaves mangrove_roots muddy_mangrove_roots mangrove_wood stripped_mangrove_log stripped_mangrove_wood mangrove_planks mangrove_stairs mangrove_slab mangrove_fence mangrove_fence_gate mangrove_door mangrove_trapdoor mangrove_button mangrove_pressure_plate mangrove_sign ochre_froglight verdant_froglight pearlescent_froglight frogspawn");
        content("wild_update.items", "chest_boat music_disc_5");
        content("trails_and_tales.plants", "cherry_sapling sniffer_egg pink_petals torchflower pitcher_plant");
        content("trails_and_tales.blocks", "suspicious_sand suspicious_gravel decorated_pot hanging_sign cherry_log cherry_leaves cherry_wood stripped_cherry_log stripped_cherry_wood cherry_planks cherry_stairs cherry_slab cherry_fence cherry_fence_gate cherry_door cherry_trapdoor cherry_button cherry_pressure_plate cherry_sign piglin_head");
        content("trails_and_tales.items", "brush pottery_sherd armor_trim_smithing_template netherite_upgrade_smithing_template music_disc_relic");
        content("buzzy_bees.mobs", "bee");
        content("buzzy_bees.blocks", "bee_nest beehive honey_block honeycomb_block");
        content("buzzy_bees.items", "honey_bottle honeycomb");
        content("armored_paws.mobs", "armadillo");
        content("armored_paws.items", "armadillo_scute wolf_armor");
        content("tricky_trials.mobs", "bogged breeze");
        content("tricky_trials.items", "mace wind_charge breeze_rod heavy_core trial_key ominous_trial_key ominous_bottle music_disc_creator music_disc_creator_music_box music_disc_precipice");
        content("tricky_trials.blocks", "crafter trial_spawner vault copper_bulb copper_grate copper_door copper_trapdoor chiseled_copper");
        content("garden_awakens.mobs", "creaking");
        content("garden_awakens.blocks", "creaking_heart pale_moss_block pale_moss_carpet pale_hanging_moss resin_block resin_bricks pale_oak_log pale_oak_leaves pale_oak_wood stripped_pale_oak_log stripped_pale_oak_wood pale_oak_planks pale_oak_stairs pale_oak_slab pale_oak_fence pale_oak_fence_gate pale_oak_door pale_oak_trapdoor pale_oak_button pale_oak_pressure_plate pale_oak_sign");
        content("garden_awakens.plants", "pale_oak_sapling eyeblossom");
        content("garden_awakens.items", "resin_clump resin_brick");
        content("spring_to_life.items", "blue_egg brown_egg");
        content("spring_to_life.plants", "wildflowers leaf_litter bush short_dry_grass tall_dry_grass cactus_flower firefly_bush");
        content("chase_the_skies.mobs", "happy_ghast");
        content("chase_the_skies.blocks", "dried_ghast");
        content("chase_the_skies.items", "harness music_disc_tears music_disc_lava_chicken");
        content("copper_age.mobs", "copper_golem");
        content("copper_age.blocks", "copper_golem_statue copper_chest copper_bars copper_chain copper_lantern copper_torch shelf");
        content("copper_age.items", "copper_nugget copper_sword copper_pickaxe copper_axe copper_shovel copper_hoe copper_helmet copper_chestplate copper_leggings copper_boots");
        content("mounts_of_mayhem.mobs", "nautilus zombie_nautilus camel_husk parched");
        content("mounts_of_mayhem.items", "copper_nautilus_armor iron_nautilus_armor golden_nautilus_armor diamond_nautilus_armor netherite_nautilus_armor wooden_spear stone_spear copper_spear iron_spear golden_spear diamond_spear netherite_spear");
        content("tiny_takeover.plants", "golden_dandelion");
        content("chaos_cubed.mobs", "sulfur_cube");
        content("chaos_cubed.blocks", "sulfur cinnabar potent_sulfur sulfur_spike");
        content("chaos_cubed.items", "sulfur_cube_bucket music_disc_bounce");
        content("wilderness_bound.plants", "poplar_sapling red_shrub shelf_mushroom");
        content("wilderness_bound.blocks", "poplar_log poplar_wood stripped_poplar_log stripped_poplar_wood "
                + "poplar_planks poplar_stairs poplar_slab poplar_fence poplar_fence_gate poplar_door "
                + "poplar_trapdoor poplar_button poplar_pressure_plate poplar_sign poplar_hanging_sign "
                + "red_poplar_leaves orange_poplar_leaves yellow_poplar_leaves straw_bed");
        content("wilderness_bound.items", "poplar_boat poplar_chest_boat");
        for (EnumDyeColor dye : EnumDyeColor.values()) {
            String color = dye == EnumDyeColor.SILVER ? "light_gray" : dye.getName();
            content("wilderness_bound.items", color + "_cushion");
            for (String material : new String[]{"wool", "concrete"}) {
                String base = color + "_" + material;
                content("wilderness_bound.blocks", base + "_stairs " + base + "_slab");
                alias(base + "_slab", base + "_double_slab");
            }
        }
        content("wilderness_bound.generation", "dappled_forest abandoned_camp");
        content("deep_freeze.mobs", "frostbite");
        content("deep_freeze.blocks", "ice_crystal icicle brittle_ice snow_bricks packed_ice_bricks calcite_pillar polished_calcite polished_calcite_bricks");
        content("deep_freeze.items", "ice_ball music_disc_flurry");
        content("caves_and_cliffs.generation", "caves_and_cliffs_world_type");
        content("deep_freeze.generation", "ice_caves ice_crevasse");
        content("chaos_cubed.generation", "sulfur_caves");

        alias("breeze", "breeze_wind_charge");
        alias("trial_spawner", "ominous_item_spawner");
        alias("sculk", "sculk_vein sculk_sensor sculk_shrieker calibrated_sculk_sensor sculk_catalyst");
        alias("music_disc_5", "disc_fragment_5");
        alias("eyeblossom", "open_eyeblossom closed_eyeblossom potted_open_eyeblossom potted_closed_eyeblossom");
        alias("torchflower", "torchflower_crop torchflower_seeds potted_torchflower");
        alias("pitcher_plant", "pitcher_crop pitcher_pod");
        for (String wood : new String[]{"mangrove", "cherry", "pale_oak", "poplar"}) {
            alias(wood + "_slab", wood + "_double_slab");
            alias(wood + "_trapdoor", wood + "_trapdoor_waterlogged");
            alias(wood + "_sign", wood + "_wall_sign");
        }
        alias("cherry_sapling", "potted_cherry_sapling");
        alias("poplar_sapling", "potted_poplar_sapling");
        alias("poplar_hanging_sign", "poplar_wall_hanging_sign");
        alias("pale_oak_sapling", "potted_pale_oak_sapling");
        alias("mangrove_propagule", "potted_mangrove_propagule");
        alias("golden_dandelion", "potted_golden_dandelion");
        alias("dried_ghast", "dried_ghast_waterlogged");
        alias("hanging_sign", "*_hanging_sign");
        alias("harness", "*_harness");
        alias("shelf", "*_shelf");
        alias("pottery_sherd", "*_pottery_sherd");
        alias("armor_trim_smithing_template", "*_armor_trim_smithing_template");
        alias("resin_clump", "resin_clump_*");
        alias("chest_boat", "*_chest_boat *_chest_raft");
        alias("resin_bricks", "chiseled_resin_bricks resin_brick_*");
        alias("mud_bricks", "mud_brick_*");
        alias("snow_bricks", "snow_brick_*");
        alias("packed_ice_bricks", "chiseled_packed_ice packed_ice_brick_*");
        alias("polished_calcite", "calcite_slab calcite_double_slab calcite_stairs calcite_wall polished_calcite_slab polished_calcite_double_slab polished_calcite_stairs polished_calcite_wall");
        alias("polished_calcite_bricks", "polished_calcite_brick_*");
        alias("sulfur", "sulfur_stairs sulfur_slab sulfur_double_slab sulfur_wall polished_sulfur* sulfur_brick* chiseled_sulfur");
        alias("cinnabar", "cinnabar_stairs cinnabar_slab cinnabar_double_slab cinnabar_wall polished_cinnabar* cinnabar_brick* chiseled_cinnabar");
        for (String family : ("copper_golem_statue copper_chest copper_bars copper_chain copper_lantern copper_torch "
                + "copper_bulb copper_grate copper_door copper_trapdoor chiseled_copper").split(" ")) {
            alias(family, "*_" + family + " " + family + "_waterlogged *_" + family + "_waterlogged");
        }
        CONTENT_WILDCARDS = compileWildcards(CONTENT_ALIASES);
    }

    private static void theme(String theme, String groups) {
        GROUPS.put(theme, groups.split(" "));
    }

    private static void group(String category, String matches) {
        for (String name : matches.split(" ")) MATCHES.put(name, category);
    }

    private static void content(String category, String paths) {
        for (String path : paths.split(" ")) CONTENT.put(path, category);
    }

    private static void alias(String id, String paths) {
        for (String path : paths.split(" ")) CONTENT_ALIASES.put(path, id);
    }

    private static Wildcard[] compileWildcards(Object2ObjectLinkedOpenHashMap<String, String> aliases) {
        ObjectArrayList<Wildcard> rules = new ObjectArrayList<>();
        for (ObjectIterator<Object2ObjectMap.Entry<String, String>> it =
                aliases.object2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
            Object2ObjectMap.Entry<String, String> alias = it.next();
            String pattern = alias.getKey();
            int wildcard = pattern.indexOf('*');
            if (wildcard >= 0) rules.add(new Wildcard(pattern, wildcard, alias.getValue()));
        }
        return rules.toArray(new Wildcard[rules.size()]);
    }

    private static final class Wildcard {
        final String prefix, suffix, key;

        Wildcard(String pattern, int star, String key) {
            prefix = pattern.substring(0, star);
            suffix = pattern.substring(star + 1);
            this.key = key;
        }

        boolean matches(String path) {
            // Only the first star is special. The two matched regions may overlap.
            return path.startsWith(prefix) && path.endsWith(suffix);
        }
    }

    public static String contentKey(String path) {
        if (CONTENT.containsKey(path)) return path;
        String exact = CONTENT_ALIASES.get(path);
        if (exact != null) return exact;
        for (Wildcard rule : CONTENT_WILDCARDS) {
            if (rule.matches(path)) return rule.key;
        }
        return path;
    }

    private static final String[] THEMES = GROUPS.keySet().toArray(new String[0]);
    private final Object2ByteOpenHashMap<String> groupStates = new Object2ByteOpenHashMap<>();
    private final Object2BooleanLinkedOpenHashMap<String> contentStates = new Object2BooleanLinkedOpenHashMap<>();

    public FFDConfiguration(File file) {
        super(file);
        contentStates.defaultReturnValue(true);
    }

    public static List<String> themes() {
        return new ObjectArrayList<>(THEMES);
    }

    private boolean readSwitch(String category, String key) {
        return super.get(category, key, true).setRequiresMcRestart(true).getBoolean();
    }

    public void prepare() {
        for (String legacy : LEGACY_CATEGORIES) {
            if (!hasCategory(legacy)) continue;
            ConfigCategory category = getCategory(legacy);
            for (String key : category.keySet().toArray(new String[0])) {
                if ("autoCompatibilityToggles".equals(key)) continue;
                String destination = destination(legacy, key);
                if (hasKey(destination, key)) category.remove(key);
                else moveProperty(legacy, key, destination);
            }
            if (category.isEmpty() && category.getChildren().isEmpty()) removeCategory(category);
        }
        for (ObjectIterator<Object2ObjectMap.Entry<String, String[]>> it =
                GROUPS.object2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
            Object2ObjectMap.Entry<String, String[]> entry = it.next();
            String theme = entry.getKey();
            ConfigCategory category = getCategory(theme);
            List<String> order = new ObjectArrayList<>();
            boolean configurable = !"general".equals(theme);
            boolean themeEnabled = !configurable || readSwitch(theme, ENABLED);
            groupStates.put(theme, themeEnabled ? GROUP_ON : GROUP_OFF);
            order.add(ENABLED);
            for (String group : entry.getValue()) {
                String categoryName = theme + "." + group;
                getCategory(categoryName);
                boolean groupEnabled = !configurable || readSwitch(theme, GROUP_ENABLED + group);
                groupStates.put(categoryName, themeEnabled && groupEnabled ? GROUP_ON : GROUP_OFF);
                order.add(GROUP_ENABLED + group);
            }
            category.setPropertyOrder(order);
        }
        for (ObjectIterator<Object2ObjectMap.Entry<String, String>> it =
                CONTENT.object2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
            Object2ObjectMap.Entry<String, String> entry = it.next();
            String key = "enable_" + entry.getKey();
            String category = entry.getValue();
            contentStates.put(entry.getKey(), readSwitch(category, key) && enabled(category));
        }
        if (!contentEnabled("hanging_sign")) contentStates.put("poplar_hanging_sign", false);
        if (!contentEnabled("chest_boat")) contentStates.put("poplar_chest_boat", false);
    }

    public boolean enabled(String category) {
        byte state = groupStates.getByte(category);
        if (state != 0) return state == GROUP_ON;
        int split = category.indexOf('.');
        if (split > 0) {
            for (String theme : THEMES) {
                if (theme.length() == split && category.startsWith(theme)) {
                    return groupStates.getByte(theme) != GROUP_OFF;
                }
            }
        }
        return true;
    }

    public Object2BooleanMap<String> contentStates() {
        return Object2BooleanMaps.unmodifiable(contentStates);
    }

    boolean contentEnabled(String path) {
        return contentStates.getBoolean(contentKey(path));
    }

    public static String[] groups(String theme) {
        return GROUPS.get(theme).clone();
    }

    public static String destination(String category, String key) {
        if (!Arrays.asList(LEGACY_CATEGORIES).contains(category)) return category;
        if ("autoCompatibilityToggles".equals(key)) return category;
        String match = null;
        int length = 0;
        for (ObjectIterator<Object2ObjectMap.Entry<String, String>> it =
                MATCHES.object2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
            Object2ObjectMap.Entry<String, String> entry = it.next();
            if (entry.getKey().length() > length && key.startsWith(entry.getKey())) {
                match = entry.getValue();
                length = entry.getKey().length();
            }
        }
        if (match != null) return match;
        switch (category) {
            case "commands": return "general.commands";
            case "compatibility": return "general.recipes";
            case "debug": return "general.diagnostics";
            default: return "general.gameplay";
        }
    }

    @Override
    public Property get(String category, String key, String value, String comment, Property.Type type) {
        return super.get(destination(category, key), key, value, comment, type);
    }

    @Override
    public Property get(String category, String key, String[] values, String comment, Property.Type type) {
        return super.get(destination(category, key), key, values, comment, type);
    }

    @Override
    public boolean getBoolean(String key, String category, boolean value, String comment, String languageKey) {
        boolean configured = super.getBoolean(key, category, value, comment, languageKey);
        return configured && enabled(destination(category, key));
    }

    public static ConfigCategory categoryOf(Configuration config, String legacy, String key) {
        return config.getCategory(destination(legacy, key));
    }
}

