package xy177.farmersfuturedelight.common;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.Item;
import net.minecraft.item.ItemMonsterPlacer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.registries.ForgeRegistry;
import net.minecraftforge.registries.IForgeRegistry;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDRawOreOreDictionaryCompat;
import xy177.farmersfuturedelight.common.registry.FFDRawOres;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Set;

public final class FFDCompat {
    public static final String HONEYCOMB_ORE_DICTIONARY = "ffdHoneycomb";
    public static final String GLOW_INK_SAC_ORE_DICTIONARY = "ffdGlowInkSac";

    private static final ResourceLocation FUTURE_MC_HONEYCOMB =
            new ResourceLocation("futuremc", "honeycomb");
    private static final ResourceLocation OCEANIC_EXPANSE_GLOW_INK_SAC =
            new ResourceLocation("oe", "glow_ink_sac");
    private static final ResourceLocation NB_CRIMSON_FOREST =
            new ResourceLocation("nb", "crimson_forest");
    private static final ResourceLocation NB_WARPED_FOREST =
            new ResourceLocation("nb", "warped_forest");
    private static final ResourceLocation NETHERIZED_CRIMSON_FOREST =
            new ResourceLocation("netherized", "crimson_forest");
    private static final ResourceLocation NETHERIZED_WARPED_FOREST =
            new ResourceLocation("netherized", "warped_forest");
    private static final Logger LOGGER = LogManager.getLogger("FFD Auto Compatibility");
    private static final Set<String> LOGGED_CONTENT = Collections.synchronizedSet(new ObjectOpenHashSet<>());
    private static volatile RegistrySnapshot registries;
    private static boolean honeycombCompatibilityRegistered;
    private static boolean glowInkCompatibilityRegistered;

    private FFDCompat() {
    }

    public static void finishRegistration() {
        registries = new RegistrySnapshot();
    }

    public static void refreshRegistries() {
        if (registries != null) finishRegistration();
    }

    public static boolean isFluidloggedApiLoaded() {
        RegistrySnapshot snapshot = registries;
        return snapshot == null ? Loader.isModLoaded("fluidlogged_api") : snapshot.fluidloggedApi;
    }

    public static boolean isAquaAcrobaticsLoaded() {
        RegistrySnapshot snapshot = registries;
        return snapshot == null ? Loader.isModLoaded("aquaacrobatics") : snapshot.aquaAcrobatics;
    }

    public static boolean isBlockRegistered(Block block) {
        RegistrySnapshot snapshot = registries;
        return snapshot != null && block == FFDBlocks.BUBBLE_COLUMN
            ? snapshot.bubbleColumn : registered(block);
    }

    private static boolean registered(Block block) {
        return block.getRegistryName() != null
            && ForgeRegistries.BLOCKS.getValue(block.getRegistryName()) == block;
    }

    private static boolean singlePath(String path, String[] aliases) {
        return aliases == null || aliases.length == 0 || aliases.length == 1 && path.equals(aliases[0]);
    }

    public static boolean isLocalItemEnabled(FFDConfig.FeatureMode mode, Feature feature,
                                             Item local, Block localBlock, String... aliases) {
        if (mode != FFDConfig.FeatureMode.AUTO) {
            return mode == FFDConfig.FeatureMode.ENABLED;
        }
        String path = registryPath(local.getRegistryName());
        RegistrySnapshot snapshot = registries;
        if (snapshot != null && localBlock == null && feature == Feature.CROSSBOW
            && "crossbow".equals(path) && singlePath(path, aliases)) {
            logDecision(feature, "item", path, snapshot.crossbow);
            return snapshot.crossbow == null;
        }
        String[] paths = contentPaths(path, aliases);
        if (localBlock != null
            && !isLocalBlockEnabled(mode, feature, localBlock, aliases)) {
            return false;
        }
        ProviderSet provider = feature.findItemProvider(paths);
        logDecision(feature, "item", paths[0], provider);
        return provider == null;
    }

    public static boolean isLocalEntityEnabled(FFDConfig.FeatureMode mode, Feature feature,
                                               ResourceLocation local, String... aliases) {
        if (mode != FFDConfig.FeatureMode.AUTO) {
            return mode == FFDConfig.FeatureMode.ENABLED;
        }
        String path = registryPath(local);
        RegistrySnapshot snapshot = registries;
        if (snapshot != null && !path.isEmpty() && singlePath(path, aliases)) {
            EntityMatch match = snapshot.entities.get(path);
            if (match != null && match.feature == feature) {
                logDecision(feature, "entity", path, match.external == null ? null : match.external.provider);
                return match.external == null;
            }
            if (feature.providers.length == 0) {
                logDecision(feature, "entity", path, null);
                return true;
            }
        }
        String[] paths = contentPaths(path, aliases);
        ExternalEntity external = feature.findEntity(paths);
        logDecision(feature, "entity", paths[0], external == null ? null : external.provider);
        return external == null;
    }

    public static void registerItemAliases() {
        for (Item log : FFDItems.STRIPPED_LOG_ITEMS) registerItemAlias(log);
        registerItemAlias(FFDItems.SCAFFOLDING);
        registerItemAlias(FFDItems.NAUTILUS_SHELL);
        registerItemAlias(FFDItems.TRIDENT);
        registerItemAlias(FFDItems.CROSSBOW);
    }

    public static void registerLootEnchantmentAliases() {
        if (FFDConfig.tridentMode != FFDConfig.FeatureMode.AUTO) return;
        for (String path : new String[]{"riptide", "loyalty", "channeling", "impaling"}) {
            ResourceLocation local = new ResourceLocation(FarmerFutureDelight.MODID, path);
            if (ForgeRegistries.ENCHANTMENTS.containsKey(local)) continue;
            String[] names = "impaling".equals(path) ? new String[]{path, "is_watermob"} : new String[]{path};
            ProviderSet provider = Feature.TRIDENT.findEnchantmentProvider(names);
            if (provider == null) continue;
            Enchantment external = provider.findEnchantment(names);
            if (external != null) addAlias(ForgeRegistries.ENCHANTMENTS, local, external.getRegistryName());
        }
    }

    public static void registerItemAlias(Item item) {
        ResourceLocation local = item.getRegistryName();
        if (ForgeRegistries.ITEMS.containsKey(local)) return;
        ItemStack external = FFDItems.effectiveStack(item);
        if (!external.isEmpty() && external.getMetadata() == 0) {
            addAlias(ForgeRegistries.ITEMS, local, external.getItem().getRegistryName());
        }
    }

    public static void addAlias(IForgeRegistry<?> registry, ResourceLocation local, ResourceLocation external) {
        try {
            Method method = ForgeRegistry.class.getDeclaredMethod("addAlias",
                    ResourceLocation.class, ResourceLocation.class);
            method.setAccessible(true);
            method.invoke(registry, local, external);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot register " + local + " -> " + external, e);
        }
    }

    public static boolean isEnabled(FFDConfig.FeatureMode mode) {
        if (mode == FFDConfig.FeatureMode.ENABLED) {
            return true;
        }
        return mode != FFDConfig.FeatureMode.DISABLED;
    }

    public static boolean isEnabled(FFDConfig.FeatureMode mode, Feature feature) {
        return mode != FFDConfig.FeatureMode.DISABLED;
    }

    public static boolean isLocalBlockEnabled(FFDConfig.FeatureMode mode, Feature feature,
                                              Block local, String... aliases) {
        if (mode != FFDConfig.FeatureMode.AUTO) {
            return mode == FFDConfig.FeatureMode.ENABLED;
        }
        String[] paths = contentPaths(registryPath(local.getRegistryName()), aliases);
        ProviderSet provider = feature.findBlockProvider(paths);
        logDecision(feature, "block", paths[0], provider);
        return provider == null;
    }

    public static EntityEntry getExternalEntityEntry(Feature feature, String... paths) {
        RegistrySnapshot snapshot = registries;
        if (snapshot != null && paths != null && paths.length == 1) {
            EntityMatch match = snapshot.entities.get(paths[0]);
            if (match != null && match.feature == feature) {
                return match.external == null ? null : match.external.entity;
            }
        }
        ExternalEntity external = feature.findEntity(contentPaths(null, paths));
        return external == null ? null : external.entity;
    }

    public static String[] contentPaths(String localPath, String... aliases) {
        ObjectLinkedOpenHashSet<String> paths = new ObjectLinkedOpenHashSet<>();
        if (localPath != null && !localPath.isEmpty()) {
            paths.add(localPath);
            addAutomaticAliases(paths, localPath);
        }
        if (aliases != null) {
            for (String alias : aliases) {
                if (alias != null && !alias.isEmpty()) {
                    paths.add(alias);
                    addAutomaticAliases(paths, alias);
                }
            }
        }
        return paths.toArray(new String[0]);
    }

    public static boolean isLocalEnchantmentEnabled(FFDConfig.FeatureMode mode, Feature feature,
                                                     Enchantment local, String... aliases) {
        if (mode != FFDConfig.FeatureMode.AUTO) {
            return mode == FFDConfig.FeatureMode.ENABLED;
        }
        String[] paths = contentPaths(registryPath(local.getRegistryName()), aliases);
        ProviderSet provider = feature.findEnchantmentProvider(paths);
        logDecision(feature, "enchantment", paths[0], provider);
        return provider == null;
    }

    public static IBlockState getExternalBlockState(Feature feature, String... paths) {
        ExternalBlock external = feature.findBlock(contentPaths(null, paths));
        return external == null ? null : external.state;
    }

    public static ItemStack getExternalItemStack(Feature feature, String... paths) {
        ExternalItem external = feature.findItem(contentPaths(null, paths));
        return external == null ? ItemStack.EMPTY : external.stack.copy();
    }

    public static ProviderSet stoneDecorProvider() {
        Set<String> paths = new ObjectLinkedOpenHashSet<>();
        Collections.addAll(paths, "smooth_stone", "smooth_sandstone",
            "smooth_red_sandstone", "smooth_quartz");
        String[] families = {"polished_granite", "smooth_red_sandstone", "mossy_stone_brick",
            "polished_diorite", "mossy_cobblestone", "end_stone_brick", "stone",
            "smooth_sandstone", "smooth_quartz", "granite", "andesite", "red_nether_brick",
            "polished_andesite", "diorite", "cut_sandstone", "cut_red_sandstone"};
        for (String family : families) {
            if (!family.startsWith("cut_")) {
                paths.add(family + "_stairs");
            }
            paths.add(family + "_slab");
            paths.add(family + "_double_slab");
        }
        for (String family : new String[]{"brick", "prismarine", "red_sandstone",
            "mossy_stone_brick", "granite", "stone_brick", "nether_brick", "andesite",
            "red_nether_brick", "sandstone", "end_stone_brick", "diorite"}) {
            paths.add(family + "_wall");
        }
        ContentVariant[] aliases = {
            variant("mossy_cobblestone_slab", "futuremc", "mossy_stone_slab", 0),
            variant("mossy_cobblestone_double_slab", "futuremc", "mossy_stone_double_slab", 0)
        };
        return content("Future MC", ids("futuremc", paths.toArray(new String[0])),
            null, null, aliases, aliases);
    }

    public static boolean shouldGenerateNetherForest(boolean warped) {
        FFDConfig.FeatureMode mode = warped ? FFDConfig.warpedMode : FFDConfig.crimsonMode;
        if (mode != FFDConfig.FeatureMode.AUTO) {
            return mode == FFDConfig.FeatureMode.ENABLED;
        }
        ExternalBiome externalBiome = findExternalNetherForest(warped);
        logWorldgenDecision(warped, externalBiome == null ? null : externalBiome.provider);
        return externalBiome == null;
    }

    public static void logDecision(Feature feature, String type, String path,
                                    ProviderSet provider) {
        if (!FFDConfig.logAutoCompatibilityDecisions) {
            return;
        }
        String key = feature.name() + ':' + type + ':' + path;
        if (!LOGGED_CONTENT.add(key)) {
            return;
        }
        LOGGER.info("AUTO content {} {}: {}{}", feature.name(), path,
                provider == null ? "using Farmer's Future Delight"
                        : "yielding to external content",
                provider == null ? "" : " (" + provider.name + ")");
    }

    public static void logWorldgenDecision(boolean warped, String provider) {
        if (!FFDConfig.logAutoCompatibilityDecisions) {
            return;
        }
        String forest = warped ? "warped" : "crimson";
        String key = "NETHER_FOREST:worldgen:" + forest;
        if (!LOGGED_CONTENT.add(key)) {
            return;
        }
        LOGGER.info("AUTO Nether forest worldgen {}: {}{}", forest,
                provider == null ? "using Farmer's Future Delight"
                        : "yielding to external biome",
                provider == null ? "" : " (" + provider + ")");
    }

    public static ExternalBiome findExternalNetherForest(boolean warped) {
        ResourceLocation[] biomes = warped
                ? new ResourceLocation[] {NB_WARPED_FOREST, NETHERIZED_WARPED_FOREST}
                : new ResourceLocation[] {NB_CRIMSON_FOREST, NETHERIZED_CRIMSON_FOREST};
        String[] providers = new String[]{"Unseens Nether Backport", "Netherized"};
        for (int index = 0; index < biomes.length; index++) {
            ResourceLocation key = biomes[index];
            Biome biome = ForgeRegistries.BIOMES.getValue(key);
            if (biome == null) {
                biome = findPendingBiome(key);
            }
            if (biome != null && key.equals(biome.getRegistryName())
                    && FFDConfig.isAutoCompatibilityEnabled(key.getResourcePath(),
                    key.getResourceDomain())) {
                return new ExternalBiome(providers[index], key);
            }
        }
        return null;
    }

    public static String registryPath(ResourceLocation registryName) {
        return registryName == null ? "" : registryName.getResourcePath();
    }

    public static String[] defaultAutoCompatibilityToggles() {
        ObjectLinkedOpenHashSet<String> entries = new ObjectLinkedOpenHashSet<>();
        for (Feature feature : Feature.values()) {
            for (ProviderSet provider : feature.providers) {
                provider.addDefaultEntries(entries);
            }
        }
        for (String material : FFDRawOres.NAMES) {
            entries.add(FFDRawOres.rawItemName(material) + "@suikerawore=true");
            entries.add(FFDRawOres.rawBlockName(material) + "@suikerawore=true");
        }
        entries.add("slow_falling@phantoms=true");
        entries.add("crimson_forest@nb=true");
        entries.add("warped_forest@nb=true");
        entries.add("crimson_forest@netherized=true");
        entries.add("warped_forest@netherized=true");
        entries.add("zombified_piglin@nb=true");
        entries.add("zombified_piglin@netherized=true");
        entries.add("shipwreck@oe=true");
        return entries.toArray(new String[0]);
    }

    public static void addAutomaticAliases(Set<String> paths, String path) {
        if ("big_dripleaf_waterlogged".equals(path)) {
            paths.add("big_dripleaf");
        } else if ("kelp_young".equals(path) || "kelp_plant".equals(path)) {
            paths.add("kelp");
        } else if ("tall_seagrass".equals(path)) {
            paths.add("seagrass");
        } else if ("turtle_scute".equals(path)) {
            paths.add("scute");
        } else if ("iron_chain".equals(path)) {
            paths.add("chain");
        } else if ("music_disc_otherside".equals(path)) {
            paths.add("record_otherside");
        } else if ("deepslate_bricks".equals(path)) {
            paths.add("deepslate_brick");
        } else if ("cracked_deepslate_bricks".equals(path)) {
            paths.add("cracked_deepslate_brick");
        } else if ("deepslate_tiles".equals(path)) {
            paths.add("deepslate_tile");
        } else if ("cracked_deepslate_tiles".equals(path)) {
            paths.add("cracked_deepslate_tile");
        }
    }

    public enum Feature {
        SWEET_BERRY(
                blocks("Future MC", "futuremc", "sweet_berry_bush"),
                blocks("Future Decoration", "fd", "sweet_berry_bush"),
                items("Future MC", "futuremc", "sweet_berries"),
                items("Future Decoration", "fd", "sweet_berries")),
        MOSS(
                blocks("Depths Update", "depthsupdate", "moss_block", "moss_carpet"),
                blocks("Caves Not Cliffs", "cavesnotcliffs", "moss_block", "moss_carpet"),
                blocks("Future Decoration", "fd", "moss_block", "moss_carpet"),
                blocks("BOMD + DA", "da", "moss_block", "moss_carpet")),
        GLOW_BERRY(
                blocks("Depths Update", "depthsupdate", "cave_vines", "cave_vines_plant"),
                blocks("Caves Not Cliffs", "cavesnotcliffs", "cave_vines", "cave_vines_plant"),
                blocks("Future Decoration", "fd", "cave_vines", "cave_vines_plant"),
                items("Depths Update", "depthsupdate", "glow_berries"),
                items("Caves Not Cliffs", "cavesnotcliffs", "glow_berries"),
                items("Future Decoration", "fd", "glow_berries"),
                content("BOMD + DA", null, null, null,
                        new ContentVariant[] {
                                variant("cave_vines", "da", "aza_vines", 0),
                                variant("cave_vines", "da", "aza_vines_berries", 0),
                                variant("cave_vines_plant", "da", "aza_vines", 0),
                                variant("cave_vines_plant", "da", "aza_vines_berries", 0)
                        },
                        new ContentVariant[] {variant("glow_berries", "da", "glow_berry", 0)})),
        AZALEA(
                blocks("Depths Update", "depthsupdate", "azalea", "flowering_azalea",
                        "azalea_leaves", "flowering_azalea_leaves", "potted_azalea_bush",
                        "potted_flowering_azalea_bush"),
                blocks("Caves Not Cliffs", "cavesnotcliffs", "azalea", "flowering_azalea",
                        "azalea_leaves", "flowering_azalea_leaves", "potted_azalea_bush",
                        "potted_flowering_azalea_bush"),
                futureDecorationAzalea(),
                content("BOMD + DA", null, null, null,
                        new ContentVariant[] {
                                variant("azalea_leaves", "da", "azaela_leaf", 0),
                                variant("flowering_azalea_leaves", "da", "azaela_leaf", 0)
                        },
                        new ContentVariant[] {
                                variant("azalea_leaves", "da", "azaela_leaf", 0),
                                variant("flowering_azalea_leaves", "da", "azaela_leaf", 0)
                        })),
        DRIPLEAF(
                blocks("Depths Update", "depthsupdate", "small_dripleaf", "big_dripleaf",
                        "big_dripleaf_stem"),
                blocks("Caves Not Cliffs", "cavesnotcliffs", "small_dripleaf", "big_dripleaf",
                        "big_dripleaf_stem"),
                blocks("Future Decoration", "fd", "small_dripleaf", "big_dripleaf",
                        "big_dripleaf_stem")),
        ROOTED_DIRT(
                blocks("Depths Update", "depthsupdate", "rooted_dirt"),
                blocks("Caves Not Cliffs", "cavesnotcliffs", "rooted_dirt"),
                blocks("Future Decoration", "fd", "rooted_dirt")),
        HANGING_ROOTS(
                blocks("Depths Update", "depthsupdate", "hanging_roots"),
                blocks("Caves Not Cliffs", "cavesnotcliffs", "hanging_roots"),
                blocks("Future Decoration", "fd", "hanging_roots")),
        SPORE_BLOSSOM(
                blocks("Depths Update", "depthsupdate", "spore_blossom"),
                blocks("Caves Not Cliffs", "cavesnotcliffs", "spore_blossom"),
                blocks("BOMD + DA", "da", "spore_blossom")),
        HONEY(
                blocks("Future MC", "futuremc", "honey_block", "honeycomb_block",
                        "bee_nest", "beehive"),
                blocks("Caves Not Cliffs", "cavesnotcliffs", "honey_block",
                        "honeycomb_block", "bee_nest", "beehive"),
                items("Future MC", "futuremc", "honeycomb", "honey_bottle"),
                items("Caves Not Cliffs", "cavesnotcliffs", "honeycomb", "honey_bottle"),
                entities("Future MC", "futuremc", "bee")),
        KELP(
                blocks("Oceanic Expanse", "oe", "kelp", "dried_kelp_block"),
                items("Oceanic Expanse", "oe", "kelp", "dried_kelp")),
        SEAGRASS(
                blocks("Oceanic Expanse", "oe", "seagrass"),
                blocks("Future MC", "futuremc", "seagrass")),
        SEA_PICKLE(
                blocks("Oceanic Expanse", "oe", "sea_pickle")),
        CORAL(oceanicExpanseCoral()),
        AQUATIC_DECOR(
                blocks("Future MC", "futuremc", "blue_ice",
                        "bubble_column",
                        "oak_wood", "spruce_wood", "birch_wood",
                        "jungle_wood", "acacia_wood", "dark_oak_wood",
                        "stripped_oak_log", "stripped_spruce_log", "stripped_birch_log",
                        "stripped_jungle_log", "stripped_acacia_log", "stripped_dark_oak_log",
                        "stripped_oak_wood", "stripped_spruce_wood", "stripped_birch_wood",
                        "stripped_jungle_wood", "stripped_acacia_wood", "stripped_dark_oak_wood",
                        "prismarine_stairs", "prismarine_brick_stairs",
                        "dark_prismarine_stairs", "prismarine_slab",
                        "prismarine_brick_slab", "dark_prismarine_slab",
                        "prismarine_double_slab", "prismarine_brick_double_slab",
                        "dark_prismarine_double_slab"),
                items("Future MC", "futuremc", "blue_ice",
                        "oak_wood", "spruce_wood", "birch_wood",
                        "jungle_wood", "acacia_wood", "dark_oak_wood",
                        "stripped_oak_log", "stripped_spruce_log", "stripped_birch_log",
                        "stripped_jungle_log", "stripped_acacia_log", "stripped_dark_oak_log",
                        "stripped_oak_wood", "stripped_spruce_wood", "stripped_birch_wood",
                        "stripped_jungle_wood", "stripped_acacia_wood", "stripped_dark_oak_wood",
                         "prismarine_stairs", "prismarine_brick_stairs",
                         "dark_prismarine_stairs", "prismarine_slab",
                         "prismarine_brick_slab", "dark_prismarine_slab", "nautilus_shell",
                         "heart_of_the_sea"),
                oceanicExpanseAquaticDecor()),
        FISH(
                content("Future MC", null,
                        ids("futuremc", "cod_bucket", "salmon_bucket", "pufferfish_bucket",
                                "tropical_fish_bucket"),
                        ids("futuremc", "cod", "salmon", "pufferfish", "tropical_fish")),
                content("Oceanic Expanse", null,
                        null, ids("oe", "cod", "salmon", "pufferfish", "tropical_fish"),
                        null, new ContentVariant[] {
                                oceanicExpanseFishBucket("cod"),
                                oceanicExpanseFishBucket("salmon"),
                                oceanicExpanseFishBucket("pufferfish"),
                                oceanicExpanseFishBucket("tropical_fish")})),
        DOLPHIN(
                contentWithLocalPaths("Oceanic Expanse", null, null,
                        ids("oe", "dolphin"), null, null,
                        "dolphin", "dolphins_grace")),
        DROWNED(
                entities("Oceanic Expanse", "oe", "drowned")),
        TRIDENT(
                contentWithLocalPaths("Future MC", null, ids("futuremc", "trident"),
                        null, null, null, "trident", "loyalty", "impaling", "riptide",
                        "channeling"),
                contentWithLocalPaths("Oceanic Expanse", null, ids("oe", "trident"),
                        null, null, null, "trident", "loyalty", "impaling", "riptide",
                        "channeling")),
        CROSSBOW(
                contentWithLocalPaths("Future MC", null, ids("futuremc", "crossbow"),
                        null, null, null, "crossbow", "multishot", "piercing", "quick_charge")),
        TURTLE(
                blocks("Oceanic Expanse", "oe", "turtle_egg"),
                items("Oceanic Expanse", "oe", "turtle_scute", "turtle_helmet"),
                entities("Oceanic Expanse", "oe", "turtle")),
        GLOW_SQUID(
                items("Oceanic Expanse", "oe", "glow_ink_sac"),
                entities("Oceanic Expanse", "oe", "glow_squid")),
        AXOLOTL(
                items("Caves Not Cliffs", "cavesnotcliffs", "axolotl_bucket"),
                entities("Caves Not Cliffs", "cavesnotcliffs", "axolotl")),
        CAT(entities("Future MC", "futuremc", "cat")),
        FOX(entities("Future MC", "futuremc", "fox")),
        HOGLIN(entities("Unseens Nether Backport", "nb", "hoglin"),
                entities("Netherized", "netherized", "hoglin")),
        ZOGLIN(entities("Unseens Nether Backport", "nb", "zoglin"),
                entities("Netherized", "netherized", "zoglin")),
        STRIDER(entities("Unseens Nether Backport", "nb", "strider"),
                items("Unseens Nether Backport", "nb", "warped_fungus_on_a_stick"),
                entities("Netherized", "netherized", "strider"),
                items("Netherized", "netherized", "warped_fungus_on_a_stick")),
        PIGLIN(entities("Unseens Nether Backport", "nb", "piglin"), entities("Netherized", "netherized", "piglin")),
        PIGLIN_BRUTE(entities("Unseens Nether Backport", "nb", "piglin_brute"), entities("Netherized", "netherized", "piglin_brute")),
        PANDA(entities("Future MC", "futuremc", "panda")),
        PILLAGER(entities("Future MC", "futuremc", "pillager")),
        RAVAGER(entities("Future MC", "futuremc", "ravager")),
        WANDERING_TRADER(),
        PHANTOM(
                content("Phantoms", null, ids("phantoms", "phantom_membrane"),
                        ids("phantoms", "phantom"))),
        ALLAY(entities("Wild Update Backport", "wildupdatebackport", "allay")),
        OTHERSIDE(
                items("Caves Not Cliffs", "cavesnotcliffs", "music_disc_otherside"),
                contentWithLocalPaths("Future MC", ids("futuremc", "record_otherside"),
                        null, null, null, null, "music_disc_otherside")),
        GLOW_ITEM_FRAME(
                items("Oceanic Expanse", "oe", "glow_item_frame"),
                entities("Oceanic Expanse", "oe", "glow_item_frame")),
        AMETHYST(
                blocks("Depths Update", "depthsupdate", "amethyst_block", "budding_amethyst",
                        "small_amethyst_bud", "medium_amethyst_bud", "large_amethyst_bud",
                        "amethyst_cluster", "calcite", "smooth_basalt", "tinted_glass"),
                items("Depths Update", "depthsupdate", "amethyst_shard"),
                deeperDepthsAmethyst(),
                blocks("Unseens Nether Backport", "nb", "smooth_basalt"),
                blocks("Caves Not Cliffs", "cavesnotcliffs", "amethyst_block",
                        "budding_amethyst", "small_amethyst_bud", "medium_amethyst_bud",
                        "large_amethyst_bud", "amethyst_cluster", "calcite", "smooth_basalt",
                        "tinted_glass"),
                items("Caves Not Cliffs", "cavesnotcliffs", "amethyst_shard"),
                futureDecorationAmethyst()),
        NETHERITE(
                blocks("Future MC", "futuremc", "ancient_debris", "netherite_block"),
                items("Future MC", "futuremc", "netherite_scrap", "netherite_ingot",
                        "netherite_block", "netherite_upgrade_smithing_template", "netherite_sword",
                        "netherite_pickaxe", "netherite_axe", "netherite_shovel",
                        "netherite_hoe", "netherite_helmet", "netherite_chestplate",
                        "netherite_leggings", "netherite_boots", "netherite_horse_armor")),
        BLACKSTONE(
                blocks("Future MC", "futuremc",
                        "blackstone", "polished_blackstone", "polished_blackstone_bricks", "cracked_polished_blackstone_bricks", "chiseled_polished_blackstone", "gilded_blackstone", "blackstone_stairs", "polished_blackstone_stairs", "polished_blackstone_brick_stairs", "blackstone_wall", "polished_blackstone_wall", "polished_blackstone_brick_wall", "polished_blackstone_button", "polished_blackstone_pressure_plate", "blackstone_slab", "polished_blackstone_slab", "polished_blackstone_brick_slab", "blackstone_double_slab", "polished_blackstone_double_slab", "polished_blackstone_brick_double_slab"),
                blocks("Unseens Nether Backport", "nb",
                        "blackstone", "polished_blackstone", "polished_blackstone_bricks", "cracked_polished_blackstone_bricks", "chiseled_polished_blackstone", "gilded_blackstone", "blackstone_stairs", "polished_blackstone_stairs", "polished_blackstone_brick_stairs", "blackstone_wall", "polished_blackstone_wall", "polished_blackstone_brick_wall", "polished_blackstone_button", "polished_blackstone_pressure_plate", "blackstone_slab", "polished_blackstone_slab", "polished_blackstone_brick_slab", "blackstone_double_slab", "polished_blackstone_double_slab", "polished_blackstone_brick_double_slab"),
                blocks("Netherized", "netherized",
                        "blackstone", "polished_blackstone", "polished_blackstone_bricks", "cracked_polished_blackstone_bricks", "chiseled_polished_blackstone", "gilded_blackstone", "blackstone_stairs", "polished_blackstone_stairs", "polished_blackstone_brick_stairs", "blackstone_wall", "polished_blackstone_wall", "polished_blackstone_brick_wall", "polished_blackstone_button", "polished_blackstone_pressure_plate", "blackstone_slab", "polished_blackstone_slab", "polished_blackstone_brick_slab", "blackstone_double_slab", "polished_blackstone_double_slab", "polished_blackstone_brick_double_slab")),
        BASALT(blocks("Unseens Nether Backport", "nb", "basalt", "polished_basalt"),
                blocks("Netherized", "netherized", "basalt", "polished_basalt")),
        NETHER_GOLD_ORE(blocks("Unseens Nether Backport", "nb", "nether_gold_ore"),
                blocks("Netherized", "netherized", "nether_gold_ore")),
        SOUL_SPEED(items("Unseens Nether Backport", "nb", "soul_speed"),
                items("Netherized", "netherized", "soul_speed")),
        QUARTZ_BRICKS(
                blocks("Unseens Nether Backport", "nb", "quartz_bricks"),
                items("Unseens Nether Backport", "nb", "quartz_bricks"),
                blocks("Netherized", "netherized", "quartz_bricks"),
                items("Netherized", "netherized", "quartz_bricks")),
        CRYING_OBSIDIAN(
                blocks("Future MC", "futuremc", "crying_obsidian"),
                items("Future MC", "futuremc", "crying_obsidian"),
                blocks("Netherized", "netherized", "crying_obsidian"),
                items("Netherized", "netherized", "crying_obsidian")),
        NETHER_COMPLETION(
                blocks("Future MC", "futuremc", "chiseled_nether_bricks", "cracked_nether_bricks"),
                items("Future MC", "futuremc", "chiseled_nether_bricks", "cracked_nether_bricks", "music_disc_pigstep"),
                contentWithLocalPaths("Future MC", ids("futuremc", "record_pigstep"),
                        null, null, null, null, "music_disc_pigstep"),
                blocks("Unseens Nether Backport", "nb", "chiseled_nether_bricks", "cracked_nether_bricks"),
                items("Unseens Nether Backport", "nb", "chiseled_nether_bricks", "cracked_nether_bricks", "music_disc_pigstep"),
                blocks("Netherized", "netherized", "chiseled_nether_bricks", "cracked_nether_bricks"),
                items("Netherized", "netherized", "chiseled_nether_bricks", "cracked_nether_bricks", "music_disc_pigstep")),
        NETHER_DEVICES(
                blocks("Future MC", "futuremc", "target", "lodestone", "respawn_anchor"),
                blocks("Unseens Nether Backport", "nb", "target", "lodestone", "respawn_anchor"),
                blocks("Netherized", "netherized", "target", "lodestone", "respawn_anchor")),
        DEEPSLATE(
                depthsUpdateDeepslate(),
                deeperDepthsDeepslate(),
                cavesNotCliffsDeepslate(),
                futureDecorationDeepslate()),
        RAW_ORE(
                blocks("Depths Update", "depthsupdate", "raw_iron_block", "raw_gold_block"),
                items("Depths Update", "depthsupdate", "raw_iron", "raw_gold"),
                blocks("Caves Not Cliffs", "cavesnotcliffs", "raw_iron_block", "raw_gold_block"),
                items("Caves Not Cliffs", "cavesnotcliffs", "raw_iron", "raw_gold"),
                futureDecorationRawOre(),
                rawOreProvider()),
        COPPER(
                copper("Depths Update", "depthsupdate"),
                deeperDepthsCopper(),
                cavesNotCliffsCopper(),
                futureDecorationCopper(),
                rawOreProvider()),
        DRIPSTONE(
                blocks("Depths Update", "depthsupdate", "dripstone_block", "pointed_dripstone"),
                blocks("Caves Not Cliffs", "cavesnotcliffs", "dripstone_block",
                        "pointed_dripstone")),
        LANTERN(blocks("Future MC", "futuremc", "lantern")),
        BARREL(blocks("Future MC", "futuremc", "barrel")),
        CAMPFIRE(blocks("Future MC", "futuremc", "campfire")),
        SOUL_FIRE(
                blocks("Future MC", "futuremc", "soul_soil", "soul_fire", "soul_torch", "soul_lantern", "soul_campfire"),
                blocks("Unseens Nether Backport", "nb", "soul_soil", "soul_fire", "soul_torch", "soul_lantern", "soul_campfire"),
                blocks("Netherized", "netherized", "soul_soil", "soul_fire", "soul_torch", "soul_lantern", "soul_campfire")),
        SMOKER(blocks("Future MC", "futuremc", "smoker")),
        BLAST_FURNACE(blocks("Future MC", "futuremc", "blast_furnace")),
        COMPOSTER(blocks("Future MC", "futuremc", "composter")),
        STONECUTTER(blocks("Future MC", "futuremc", "stonecutter")),
        GRINDSTONE(blocks("Future MC", "futuremc", "grindstone")),
        CARTOGRAPHY_TABLE(blocks("Future MC", "futuremc", "cartography_table")),
        LECTERN(blocks("Future MC", "futuremc", "lectern")),
        FLETCHING_TABLE(blocks("Future MC", "futuremc", "fletching_table")),
        SMITHING_TABLE(blocks("Future MC", "futuremc", "smithing_table")),
        BELL(blocks("Future MC", "futuremc", "bell")),
        LOOM(blocks("Future MC", "futuremc", "loom"),
                items("Future MC", "futuremc", "flower_banner_pattern",
                        "creeper_banner_pattern", "skull_banner_pattern",
                        "mojang_banner_pattern")),
        SUSPICIOUS_STEW(items("Future MC", "futuremc", "suspicious_stew")),
        LEATHER_HORSE_ARMOR(),
        STONE_DECOR(stoneDecorProvider()),
        FLOWERS(blocks("Future MC", "futuremc", "cornflower", "lily_of_the_valley", "wither_rose",
                "potted_cornflower", "potted_lily_of_the_valley", "potted_wither_rose")),
        BAMBOO(blocks("Future MC", "futuremc", "bamboo", "bamboo_sapling", "potted_bamboo")),
        SCAFFOLDING(blocks("Future MC", "futuremc", "scaffolding")),
        IRON_CHAIN(
                contentWithLocalPaths("Future MC", ids("futuremc", "chain"), null, null,
                        null, null, "iron_chain"),
                contentWithLocalPaths("Future Decoration", ids("fd", "chain"), null, null,
                        null, null, "iron_chain"),
                netherBackportChain(),
                netherizedChain()),
        CANDLE(
                candles("Deeper Depths", "deeperdepths"),
                candles("Caves Not Cliffs", "cavesnotcliffs")),
        POWDER_SNOW(
                content("Caves Not Cliffs", ids("cavesnotcliffs", "powder_snow"),
                        ids("cavesnotcliffs", "powder_snow_bucket"), null)),
        CRIMSON(
                netherPlants("Future MC", "futuremc", true),
                netherBackportPlants(true),
                netherizedPlants(true)),
        WARPED(
                netherPlants("Future MC", "futuremc", false),
                netherBackportPlants(false),
                netherizedPlants(false)),
        CRIMSON_WOOD(
                netherWood("Future MC", "futuremc", true),
                netherBackportWood(true),
                netherizedWood(true)),
        WARPED_WOOD(
                netherWood("Future MC", "futuremc", false),
                blocks("Future MC", "futuremc", "warped_wart_block"),
                netherBackportWood(false),
                netherizedWood(false));

        private final ProviderSet[] providers;

        Feature(ProviderSet... providers) {
            this.providers = providers;
        }

        public ExternalBlock findBlock(String... paths) {
            for (ProviderSet provider : providers) {
                if (!provider.isEnabled(paths)) {
                    continue;
                }
                IBlockState state = provider.findBlock(paths);
                if (state != null) {
                    return new ExternalBlock(provider, state);
                }
            }
            return null;
        }

        public ProviderSet findBlockProvider(String... paths) {
            for (ProviderSet provider : providers) {
                if (!provider.isEnabled(paths)) {
                    continue;
                }
                if (provider.findBlock(paths) != null || provider.providesPendingRawOre(paths)) {
                    return provider;
                }
            }
            return null;
        }

        public ExternalItem findItem(String... paths) {
            for (ProviderSet provider : providers) {
                if (!provider.isEnabled(paths)) {
                    continue;
                }
                ItemStack stack = provider.findItem(paths);
                if (!stack.isEmpty()) {
                    return new ExternalItem(provider, stack);
                }
            }
            return null;
        }

        public ProviderSet findItemProvider(String... paths) {
            for (ProviderSet provider : providers) {
                if (!provider.isEnabled(paths)) {
                    continue;
                }
                if (!provider.findItem(paths).isEmpty() || provider.providesPendingRawOre(paths)) {
                    return provider;
                }
            }
            return null;
        }

        public ProviderSet findEnchantmentProvider(String... paths) {
            for (ProviderSet provider : providers) {
                if (!provider.isEnabled(paths)) {
                    continue;
                }
                if (provider.providesEnchantment(paths)) {
                    return provider;
                }
            }
            return null;
        }

        public ExternalEntity findEntity(String... paths) {
            for (ProviderSet provider : providers) {
                if (!provider.isEnabled(paths)) {
                    continue;
                }
                EntityEntry entity = provider.findEntity(paths);
                if (entity != null) {
                    return new ExternalEntity(provider, entity);
                }
            }
            return null;
        }

    }

    public static ProviderSet blocks(String name, String namespace, String... paths) {
        return content(name, ids(namespace, paths), null, null);
    }

    public static String[] localPaths(String[] blocks, String[] items, String[] entities,
                                      ContentVariant[] blockVariants,
                                      ContentVariant[] itemVariants) {
        ObjectLinkedOpenHashSet<String> paths = new ObjectLinkedOpenHashSet<>();
        addLocalPaths(paths, blocks);
        addLocalPaths(paths, items);
        addLocalPaths(paths, entities);
        addVariantPaths(paths, blockVariants);
        addVariantPaths(paths, itemVariants);
        return paths.toArray(new String[0]);
    }

    public static ProviderSet items(String name, String namespace, String... paths) {
        return content(name, null, ids(namespace, paths), null);
    }

    public static ProviderSet entities(String name, String namespace, String... paths) {
        return content(name, null, null, ids(namespace, paths));
    }

    public static ProviderSet content(String name, String[] blocks, String[] items,
                                       String[] entities) {
        return new ProviderSet(name, blocks, items, entities);
    }

    public static ProviderSet content(String name, String[] blocks, String[] items,
                                       String[] entities, ContentVariant[] blockVariants,
                                       ContentVariant[] itemVariants) {
        return new ProviderSet(name, blocks, items, entities, blockVariants, itemVariants);
    }

    public static ProviderSet contentWithLocalPaths(String name, String[] blocks,
                                                     String[] items, String[] entities,
                                                     ContentVariant[] blockVariants,
                                                     ContentVariant[] itemVariants,
                                                     String... localPaths) {
        return new ProviderSet(name, blocks, items, entities, blockVariants, itemVariants,
                false, localPaths);
    }

    public static ContentVariant variant(String path, String namespace,
                                          String registryPath, int metadata) {
        return new ContentVariant(path, namespace + ':' + registryPath, metadata);
    }

    public static ContentVariant oceanicExpanseFishBucket(String entityPath) {
        return new ContentVariant(entityPath + "_bucket", "oe:spawn_bucket", 0,
                "oe:" + entityPath);
    }

    public static ProviderSet oceanicExpanseCoral() {
        String[] localNames = {"tube", "brain", "bubble", "fire", "horn"};
        String[] externalNames = {"blue", "pink", "purple", "red", "yellow"};
        ContentVariant[] blocks = new ContentVariant[localNames.length * 8];
        ContentVariant[] items = new ContentVariant[localNames.length * 6];
        for (int index = 0; index < localNames.length; index++) {
            String local = localNames[index];
            String external = externalNames[index];
            int blockOffset = index * 8;
            blocks[blockOffset] = variant(local + "_coral_block", "oe",
                    external + "_coral_block", 0);
            blocks[blockOffset + 1] = variant("dead_" + local + "_coral_block", "oe",
                    external + "_coral_block_dead", 0);
            blocks[blockOffset + 2] = variant(local + "_coral", "oe",
                    external + "_coral", 0);
            blocks[blockOffset + 3] = variant("dead_" + local + "_coral", "oe",
                    external + "_coral_dead", 0);
            blocks[blockOffset + 4] = variant(local + "_coral_fan", "oe",
                    external + "_coral_fan", 0);
            blocks[blockOffset + 5] = variant("dead_" + local + "_coral_fan", "oe",
                    external + "_coral_fan_dead", 0);
            blocks[blockOffset + 6] = variant(local + "_coral_wall_fan", "oe",
                    external + "_coral_fan", 0);
            blocks[blockOffset + 7] = variant("dead_" + local + "_coral_wall_fan", "oe",
                    external + "_coral_fan_dead", 0);
            int itemOffset = index * 6;
            System.arraycopy(blocks, blockOffset, items, itemOffset, 6);
        }
        return content("Oceanic Expanse", null, null, null, blocks, items);
    }

    public static ProviderSet oceanicExpanseAquaticDecor() {
        return contentWithLocalPaths("Oceanic Expanse",
                ids("oe", "blue_ice", "conduit"),
                ids("oe", "blue_ice", "conduit", "nautilus_shell", "heart_of_the_sea"),
                null, null, null, "blue_ice", "conduit", "conduit_power",
                "nautilus_shell", "heart_of_the_sea");
    }

    public static ProviderSet depthsUpdateDeepslate() {
        ContentVariant[] blocks = {
                variant("cobbled_deepslate_slab", "depthsupdate", "deepslate_slab_half", 0),
                variant("cobbled_deepslate_double_slab", "depthsupdate", "deepslate_slab_double", 0),
                variant("polished_deepslate_slab", "depthsupdate", "deepslate_slab_half", 1),
                variant("polished_deepslate_double_slab", "depthsupdate", "deepslate_slab_double", 1),
                variant("deepslate_brick_slab", "depthsupdate", "deepslate_slab_half", 2),
                variant("deepslate_brick_double_slab", "depthsupdate", "deepslate_slab_double", 2),
                variant("deepslate_tile_slab", "depthsupdate", "deepslate_slab_half", 3),
                variant("deepslate_tile_double_slab", "depthsupdate", "deepslate_slab_double", 3)
        };
        ContentVariant[] items = {
                variant("cobbled_deepslate_slab", "depthsupdate", "deepslate_slab_half", 0),
                variant("polished_deepslate_slab", "depthsupdate", "deepslate_slab_half", 1),
                variant("deepslate_brick_slab", "depthsupdate", "deepslate_slab_half", 2),
                variant("deepslate_tile_slab", "depthsupdate", "deepslate_slab_half", 3)
        };
        return content("Depths Update", ids("depthsupdate", "deepslate", "tuff",
                        "cobbled_deepslate", "polished_deepslate", "deepslate_bricks",
                        "cracked_deepslate_bricks", "deepslate_tiles",
                        "cracked_deepslate_tiles", "chiseled_deepslate",
                        "infested_deepslate", "cobbled_deepslate_stairs",
                        "polished_deepslate_stairs", "deepslate_brick_stairs",
                        "deepslate_tile_stairs", "cobbled_deepslate_wall",
                        "polished_deepslate_wall", "deepslate_brick_wall",
                        "deepslate_tile_wall", "deepslate_coal_ore",
                        "deepslate_iron_ore", "deepslate_gold_ore",
                        "deepslate_redstone_ore", "deepslate_lapis_ore",
                        "deepslate_diamond_ore", "deepslate_emerald_ore"),
                null, null, blocks, items);
    }

    public static ProviderSet cavesNotCliffsDeepslate() {
        ContentVariant[] blocks = {
                variant("cobbled_deepslate_double_slab", "cavesnotcliffs",
                        "cobbled_deepslate_slab_double", 0),
                variant("polished_deepslate_double_slab", "cavesnotcliffs",
                        "polished_deepslate_slab_double", 0),
                variant("deepslate_brick_double_slab", "cavesnotcliffs",
                        "deepslate_brick_slab_double", 0),
                variant("deepslate_tile_double_slab", "cavesnotcliffs",
                        "deepslate_tile_slab_double", 0)
        };
        return content("Caves Not Cliffs", ids("cavesnotcliffs", "deepslate", "tuff",
                        "cobbled_deepslate", "polished_deepslate", "deepslate_bricks",
                        "cracked_deepslate_bricks", "deepslate_tiles",
                        "cracked_deepslate_tiles", "chiseled_deepslate",
                        "infested_deepslate", "cobbled_deepslate_stairs",
                        "polished_deepslate_stairs", "deepslate_brick_stairs",
                        "deepslate_tile_stairs", "cobbled_deepslate_slab",
                        "cobbled_deepslate_slab_double", "polished_deepslate_slab",
                        "polished_deepslate_slab_double", "deepslate_brick_slab",
                        "deepslate_brick_slab_double", "deepslate_tile_slab",
                        "deepslate_tile_slab_double", "cobbled_deepslate_wall",
                        "polished_deepslate_wall", "deepslate_brick_wall",
                        "deepslate_tile_wall", "deepslate_coal_ore",
                        "deepslate_iron_ore", "deepslate_gold_ore",
                        "deepslate_redstone_ore", "deepslate_lapis_ore",
                        "deepslate_diamond_ore", "deepslate_emerald_ore"),
                null, null, blocks, null);
    }

    public static ProviderSet deeperDepthsDeepslate() {
        ContentVariant[] blocks = {
                variant("tuff", "deeperdepths", "stone", 0),
                variant("cobbled_deepslate", "deeperdepths", "stone", 6),
                variant("chiseled_deepslate", "deeperdepths", "stone", 7),
                variant("polished_deepslate", "deeperdepths", "stone", 8),
                variant("deepslate_bricks", "deeperdepths", "stone", 9),
                variant("cracked_deepslate_bricks", "deeperdepths", "stone", 10),
                variant("deepslate_tiles", "deeperdepths", "stone", 11),
                variant("cracked_deepslate_tiles", "deeperdepths", "stone", 12),
                variant("infested_deepslate", "deeperdepths", "deepslate", 1),
                variant("cobbled_deepslate_slab", "deeperdepths", "stone_slab", 3),
                variant("cobbled_deepslate_double_slab", "deeperdepths", "double_stone_slab", 3),
                variant("polished_deepslate_slab", "deeperdepths", "stone_slab", 4),
                variant("polished_deepslate_double_slab", "deeperdepths", "double_stone_slab", 4),
                variant("deepslate_brick_slab", "deeperdepths", "stone_slab", 5),
                variant("deepslate_brick_double_slab", "deeperdepths", "double_stone_slab", 5),
                variant("deepslate_tile_slab", "deeperdepths", "stone_slab", 6),
                variant("deepslate_tile_double_slab", "deeperdepths", "double_stone_slab", 6),
                variant("cobbled_deepslate_wall", "deeperdepths", "stone_wall", 3),
                variant("polished_deepslate_wall", "deeperdepths", "stone_wall", 4),
                variant("deepslate_brick_wall", "deeperdepths", "stone_wall", 5),
                variant("deepslate_tile_wall", "deeperdepths", "stone_wall", 6)
        };
        ContentVariant[] items = {
                variant("tuff", "deeperdepths", "stone", 0),
                variant("cobbled_deepslate", "deeperdepths", "stone", 6),
                variant("chiseled_deepslate", "deeperdepths", "stone", 7),
                variant("polished_deepslate", "deeperdepths", "stone", 8),
                variant("deepslate_bricks", "deeperdepths", "stone", 9),
                variant("cracked_deepslate_bricks", "deeperdepths", "stone", 10),
                variant("deepslate_tiles", "deeperdepths", "stone", 11),
                variant("cracked_deepslate_tiles", "deeperdepths", "stone", 12),
                variant("infested_deepslate", "deeperdepths", "deepslate", 1),
                variant("cobbled_deepslate_slab", "deeperdepths", "stone_slab", 3),
                variant("polished_deepslate_slab", "deeperdepths", "stone_slab", 4),
                variant("deepslate_brick_slab", "deeperdepths", "stone_slab", 5),
                variant("deepslate_tile_slab", "deeperdepths", "stone_slab", 6),
                variant("cobbled_deepslate_wall", "deeperdepths", "stone_wall", 3),
                variant("polished_deepslate_wall", "deeperdepths", "stone_wall", 4),
                variant("deepslate_brick_wall", "deeperdepths", "stone_wall", 5),
                variant("deepslate_tile_wall", "deeperdepths", "stone_wall", 6)
        };
        return content("Deeper Depths", ids("deeperdepths", "deepslate",
                        "cobbled_deepslate_stairs", "polished_deepslate_stairs",
                        "deepslate_brick_stairs", "deepslate_tile_stairs"), null, null,
                blocks, items);
    }

    public static ProviderSet deeperDepthsAmethyst() {
        ContentVariant[] blocks = {
                variant("calcite", "deeperdepths", "stone", 5)
        };
        ContentVariant[] items = {
                variant("calcite", "deeperdepths", "stone", 5),
                variant("amethyst_shard", "deeperdepths", "material", 1)
        };
        return content("Deeper Depths", ids("deeperdepths", "amethyst_block",
                        "budding_amethyst", "small_amethyst_bud", "medium_amethyst_bud",
                        "large_amethyst_bud", "amethyst_cluster", "tinted_glass"),
                null, null, blocks, items);
    }

    public static ProviderSet futureDecorationAzalea() {
        ContentVariant[] variants = {
                variant("flowering_azalea", "fd", "azalea", 1)
        };
        return content("Future Decoration",
                ids("fd", "azalea", "azalea_leaves", "flowering_azalea_leaves"),
                null, null, variants, variants);
    }

    public static ProviderSet futureDecorationAmethyst() {
        ContentVariant[] blocks = {
                variant("budding_amethyst", "fd", "amethyst_budding", 0),
                variant("small_amethyst_bud", "fd", "amethyst_small_bud", 0),
                variant("medium_amethyst_bud", "fd", "amethyst_medium_bud", 0),
                variant("large_amethyst_bud", "fd", "amethyst_large_bud", 0),
                variant("calcite", "fd", "rock_block", 6),
                variant("smooth_basalt", "fd", "rock_block", 7)
        };
        ContentVariant[] items = {
                variant("budding_amethyst", "fd", "amethyst_budding", 0),
                variant("small_amethyst_bud", "fd", "amethyst_small_bud", 0),
                variant("medium_amethyst_bud", "fd", "amethyst_medium_bud", 0),
                variant("large_amethyst_bud", "fd", "amethyst_large_bud", 0),
                variant("calcite", "fd", "rock_block", 6),
                variant("smooth_basalt", "fd", "rock_block", 7),
                variant("amethyst_shard", "fd", "crystal_shard", 0)
        };
        return content("Future Decoration",
                ids("fd", "amethyst_block", "amethyst_cluster", "tinted_glass"),
                null, null, blocks, items);
    }

    public static ProviderSet futureDecorationDeepslate() {
        ContentVariant[] variants = {
                variant("cobbled_deepslate", "fd", "deepslate_rock", 0),
                variant("polished_deepslate", "fd", "deepslate_rock", 1),
                variant("deepslate_bricks", "fd", "deepslate_rock", 2),
                variant("deepslate_tiles", "fd", "deepslate_rock", 3),
                variant("chiseled_deepslate", "fd", "deepslate_rock", 4),
                variant("cracked_deepslate_bricks", "fd", "deepslate_rock", 5),
                variant("cracked_deepslate_tiles", "fd", "deepslate_rock", 6),
                variant("tuff", "fd", "rock_block", 8),
                variant("deepslate_brick_stairs", "fd", "deepslate_bricks_stairs", 0),
                variant("deepslate_tile_stairs", "fd", "deepslate_tiles_stairs", 0),
                variant("cobbled_deepslate_double_slab", "fd",
                        "cobbled_deepslate_slab_double", 0),
                variant("polished_deepslate_double_slab", "fd",
                        "polished_deepslate_slab_double", 0),
                variant("deepslate_brick_slab", "fd", "deepslate_bricks_slab", 0),
                variant("deepslate_brick_double_slab", "fd", "deepslate_bricks_slab_double", 0),
                variant("deepslate_tile_slab", "fd", "deepslate_tiles_slab", 0),
                variant("deepslate_tile_double_slab", "fd", "deepslate_tiles_slab_double", 0),
                variant("cobbled_deepslate_wall", "fd", "stone_wall", 5),
                variant("polished_deepslate_wall", "fd", "stonebrick_wall", 10),
                variant("deepslate_brick_wall", "fd", "stonebrick_wall", 11),
                variant("deepslate_tile_wall", "fd", "stonebrick_wall", 12),
                variant("deepslate_iron_ore", "fd", "ore", 0),
                variant("deepslate_gold_ore", "fd", "ore", 1),
                variant("deepslate_coal_ore", "fd", "ore", 3),
                variant("deepslate_lapis_ore", "fd", "ore", 4),
                variant("deepslate_diamond_ore", "fd", "ore", 5),
                variant("deepslate_emerald_ore", "fd", "ore", 6)
        };
        return content("Future Decoration", ids("fd", "deepslate",
                        "cobbled_deepslate_stairs", "polished_deepslate_stairs",
                        "cobbled_deepslate_slab", "cobbled_deepslate_slab_double",
                        "polished_deepslate_slab", "polished_deepslate_slab_double",
                        "deepslate_redstone_ore"),
                null, null, variants, variants);
    }

    public static ProviderSet futureDecorationRawOre() {
        ContentVariant[] blocks = {
                variant("raw_iron_block", "fd", "raw_ore_block", 0),
                variant("raw_gold_block", "fd", "raw_ore_block", 1)
        };
        ContentVariant[] items = {
                variant("raw_iron", "fd", "raw_ore", 0),
                variant("raw_gold", "fd", "raw_ore", 1),
                variant("raw_iron_block", "fd", "raw_ore_block", 0),
                variant("raw_gold_block", "fd", "raw_ore_block", 1)
        };
        return content("Future Decoration", null, null, null, blocks, items);
    }

    public static ProviderSet futureDecorationCopper() {
        ContentVariant[] blocks = {
                variant("deepslate_copper_ore", "fd", "ore", 2),
                variant("raw_copper_block", "fd", "raw_ore_block", 2)
        };
        ContentVariant[] items = {
                variant("deepslate_copper_ore", "fd", "ore", 2),
                variant("raw_copper", "fd", "raw_ore", 2),
                variant("raw_copper_block", "fd", "raw_ore_block", 2)
        };
        return content("Future Decoration", ids("fd", "copper_ore", "copper_block"),
                ids("fd", "copper_ingot"), null, blocks, items);
    }

    public static ProviderSet deeperDepthsCopper() {
        ContentVariant[] blocks = {
                variant("copper_block", "deeperdepths", "copper_block", 0),
                variant("exposed_copper", "deeperdepths", "copper_block", 1),
                variant("weathered_copper", "deeperdepths", "copper_block", 2),
                variant("oxidized_copper", "deeperdepths", "copper_block", 3),
                variant("waxed_copper_block", "deeperdepths", "copper_block", 4),
                variant("waxed_exposed_copper", "deeperdepths", "copper_block", 5),
                variant("waxed_weathered_copper", "deeperdepths", "copper_block", 6),
                variant("waxed_oxidized_copper", "deeperdepths", "copper_block", 7),
                variant("cut_copper", "deeperdepths", "cut_copper", 0),
                variant("exposed_cut_copper", "deeperdepths", "cut_copper", 1),
                variant("weathered_cut_copper", "deeperdepths", "cut_copper", 2),
                variant("oxidized_cut_copper", "deeperdepths", "cut_copper", 3),
                variant("waxed_cut_copper", "deeperdepths", "cut_copper", 4),
                variant("waxed_exposed_cut_copper", "deeperdepths", "cut_copper", 5),
                variant("waxed_weathered_cut_copper", "deeperdepths", "cut_copper", 6),
                variant("waxed_oxidized_cut_copper", "deeperdepths", "cut_copper", 7),
                variant("cut_copper_slab", "deeperdepths", "cut_copper_slab", 0),
                variant("exposed_cut_copper_slab", "deeperdepths", "cut_copper_slab", 1),
                variant("weathered_cut_copper_slab", "deeperdepths", "cut_copper_slab", 2),
                variant("oxidized_cut_copper_slab", "deeperdepths", "cut_copper_slab", 3),
                variant("waxed_cut_copper_slab", "deeperdepths", "cut_copper_slab", 4),
                variant("waxed_exposed_cut_copper_slab", "deeperdepths", "cut_copper_slab", 5),
                variant("waxed_weathered_cut_copper_slab", "deeperdepths", "cut_copper_slab", 6),
                variant("waxed_oxidized_cut_copper_slab", "deeperdepths", "cut_copper_slab", 7),
                variant("cut_copper_double_slab", "deeperdepths", "double_cut_copper_slab", 0),
                variant("exposed_cut_copper_double_slab", "deeperdepths", "double_cut_copper_slab", 1),
                variant("weathered_cut_copper_double_slab", "deeperdepths", "double_cut_copper_slab", 2),
                variant("oxidized_cut_copper_double_slab", "deeperdepths", "double_cut_copper_slab", 3),
                variant("waxed_cut_copper_double_slab", "deeperdepths", "double_cut_copper_slab", 4),
                variant("waxed_exposed_cut_copper_double_slab", "deeperdepths", "double_cut_copper_slab", 5),
                variant("waxed_weathered_cut_copper_double_slab", "deeperdepths", "double_cut_copper_slab", 6),
                variant("waxed_oxidized_cut_copper_double_slab", "deeperdepths", "double_cut_copper_slab", 7)
        };
        ContentVariant[] items = {
                variant("copper_block", "deeperdepths", "copper_block", 0),
                variant("exposed_copper", "deeperdepths", "copper_block", 1),
                variant("weathered_copper", "deeperdepths", "copper_block", 2),
                variant("oxidized_copper", "deeperdepths", "copper_block", 3),
                variant("waxed_copper_block", "deeperdepths", "copper_block", 4),
                variant("waxed_exposed_copper", "deeperdepths", "copper_block", 5),
                variant("waxed_weathered_copper", "deeperdepths", "copper_block", 6),
                variant("waxed_oxidized_copper", "deeperdepths", "copper_block", 7),
                variant("cut_copper", "deeperdepths", "cut_copper", 0),
                variant("exposed_cut_copper", "deeperdepths", "cut_copper", 1),
                variant("weathered_cut_copper", "deeperdepths", "cut_copper", 2),
                variant("oxidized_cut_copper", "deeperdepths", "cut_copper", 3),
                variant("waxed_cut_copper", "deeperdepths", "cut_copper", 4),
                variant("waxed_exposed_cut_copper", "deeperdepths", "cut_copper", 5),
                variant("waxed_weathered_cut_copper", "deeperdepths", "cut_copper", 6),
                variant("waxed_oxidized_cut_copper", "deeperdepths", "cut_copper", 7),
                variant("cut_copper_slab", "deeperdepths", "cut_copper_slab", 0),
                variant("exposed_cut_copper_slab", "deeperdepths", "cut_copper_slab", 1),
                variant("weathered_cut_copper_slab", "deeperdepths", "cut_copper_slab", 2),
                variant("oxidized_cut_copper_slab", "deeperdepths", "cut_copper_slab", 3),
                variant("waxed_cut_copper_slab", "deeperdepths", "cut_copper_slab", 4),
                variant("waxed_exposed_cut_copper_slab", "deeperdepths", "cut_copper_slab", 5),
                variant("waxed_weathered_cut_copper_slab", "deeperdepths", "cut_copper_slab", 6),
                variant("waxed_oxidized_cut_copper_slab", "deeperdepths", "cut_copper_slab", 7),
                variant("copper_ingot", "deeperdepths", "material", 0)
        };
        return content("Deeper Depths", ids("deeperdepths", "copper_ore",
                        "cut_copper_stairs",
                        "exposed_cut_copper_stairs", "weathered_cut_copper_stairs",
                        "oxidized_cut_copper_stairs", "waxed_cut_copper_stairs",
                        "waxed_exposed_cut_copper_stairs",
                        "waxed_weathered_cut_copper_stairs",
                        "waxed_oxidized_cut_copper_stairs", "lightning_rod",
                        "exposed_lightning_rod", "weathered_lightning_rod",
                        "oxidized_lightning_rod", "waxed_lightning_rod",
                        "waxed_exposed_lightning_rod", "waxed_weathered_lightning_rod",
                        "waxed_oxidized_lightning_rod"),
                null, null, blocks, items);
    }

    public static ProviderSet copper(String name, String namespace) {
        return copper(name, namespace, null);
    }

    public static ProviderSet copper(String name, String namespace,
                                      ContentVariant[] blockVariants) {
        return content(name, ids(namespace, "copper_ore", "raw_copper_block",
                        "copper_block", "exposed_copper", "weathered_copper",
                        "oxidized_copper", "cut_copper", "exposed_cut_copper",
                        "weathered_cut_copper", "oxidized_cut_copper",
                        "cut_copper_stairs", "exposed_cut_copper_stairs",
                        "weathered_cut_copper_stairs", "oxidized_cut_copper_stairs",
                        "cut_copper_slab", "exposed_cut_copper_slab",
                        "weathered_cut_copper_slab", "oxidized_cut_copper_slab",
                        "waxed_copper_block", "waxed_exposed_copper",
                        "waxed_weathered_copper", "waxed_oxidized_copper",
                        "waxed_cut_copper", "waxed_exposed_cut_copper",
                        "waxed_weathered_cut_copper", "waxed_oxidized_cut_copper",
                        "lightning_rod"), null, null, blockVariants, null);
    }

    public static ProviderSet cavesNotCliffsCopper() {
        ContentVariant[] blocks = {
                variant("cut_copper_double_slab", "cavesnotcliffs",
                        "cut_copper_slab_double", 0),
                variant("exposed_cut_copper_double_slab", "cavesnotcliffs",
                        "exposed_cut_copper_slab_double", 0),
                variant("weathered_cut_copper_double_slab", "cavesnotcliffs",
                        "weathered_cut_copper_slab_double", 0),
                variant("oxidized_cut_copper_double_slab", "cavesnotcliffs",
                        "oxidized_cut_copper_slab_double", 0),
                variant("waxed_cut_copper_double_slab", "cavesnotcliffs",
                        "waxed_cut_copper_slab_double", 0),
                variant("waxed_exposed_cut_copper_double_slab", "cavesnotcliffs",
                        "waxed_exposed_cut_copper_slab_double", 0),
                variant("waxed_weathered_cut_copper_double_slab", "cavesnotcliffs",
                        "waxed_weathered_cut_copper_slab_double", 0),
                variant("waxed_oxidized_cut_copper_double_slab", "cavesnotcliffs",
                        "waxed_oxidized_cut_copper_slab_double", 0)
        };
        return copper("Caves Not Cliffs", "cavesnotcliffs", blocks);
    }

    public static ProviderSet candles(String name, String namespace) {
        return blocks(name, namespace, "candle", "white_candle", "orange_candle",
                "magenta_candle", "light_blue_candle", "yellow_candle", "lime_candle",
                "pink_candle", "gray_candle", "light_gray_candle", "cyan_candle",
                "purple_candle", "blue_candle", "brown_candle", "green_candle",
                "red_candle", "black_candle", "candle_cake", "white_candle_cake",
                "orange_candle_cake", "magenta_candle_cake", "light_blue_candle_cake",
                "yellow_candle_cake", "lime_candle_cake", "pink_candle_cake",
                "gray_candle_cake", "light_gray_candle_cake", "cyan_candle_cake",
                "purple_candle_cake", "blue_candle_cake", "brown_candle_cake",
                "green_candle_cake", "red_candle_cake", "black_candle_cake");
    }

    public static ProviderSet netherPlants(String name, String namespace, boolean crimson) {
        return crimson
                ? blocks(name, namespace, "crimson_nylium", "crimson_fungus", "crimson_roots",
                        "potted_crimson_fungus", "potted_crimson_roots", "weeping_vines",
                        "weeping_vines_plant")
                : blocks(name, namespace, "warped_nylium", "warped_fungus", "warped_roots",
                        "potted_warped_fungus", "potted_warped_roots", "nether_sprouts",
                        "twisting_vines", "twisting_vines_plant");
    }

    public static ProviderSet netherWood(String name, String namespace, boolean crimson) {
        String prefix = crimson ? "crimson" : "warped";
        return blocks(name, namespace, prefix + "_stem", "stripped_" + prefix + "_stem",
                prefix + "_hyphae", "stripped_" + prefix + "_hyphae",
                prefix + "_planks", prefix + "_stairs", prefix + "_slab",
                prefix + "_fence", prefix + "_fence_gate", prefix + "_door",
                prefix + "_trapdoor", prefix + "_button", prefix + "_pressure_plate",
                "shroomlight");
    }

    public static ProviderSet netherBackportPlants(boolean crimson) {
        ContentVariant[] variants = crimson
                ? new ContentVariant[] {
                        variant("crimson_nylium", "nb", "crimson_grass", 0),
                        variant("crimson_fungus", "nb", "crimson_fungus", 0),
                        variant("crimson_roots", "nb", "crimson_roots", 0),
                        variant("potted_crimson_fungus", "nb", "potted_crimson_fungus", 0),
                        variant("potted_crimson_roots", "nb", "potted_crimson_roots", 0),
                        variant("weeping_vines", "nb", "crimson_vine", 0),
                        variant("weeping_vines_plant", "nb", "crimson_vine", 0)
                }
                : new ContentVariant[] {
                        variant("warped_nylium", "nb", "warped_grass", 0),
                        variant("warped_fungus", "nb", "warped_fungus", 0),
                        variant("warped_roots", "nb", "warped_roots", 0),
                        variant("potted_warped_fungus", "nb", "potted_warped_fungus", 0),
                        variant("potted_warped_roots", "nb", "potted_warped_roots", 0),
                        variant("nether_sprouts", "nb", "warped_sprout", 0),
                        variant("twisting_vines", "nb", "warped_vine", 0),
                        variant("twisting_vines_plant", "nb", "warped_vine", 0)
                };
        return content("Unseens Nether Backport", null, null, null, variants, variants);
    }

    public static ProviderSet rawOreProvider() {
        String[] blocks = new String[FFDRawOres.NAMES.length];
        String[] items = new String[FFDRawOres.NAMES.length * 2];
        String[] localPaths = new String[FFDRawOres.NAMES.length * 2];
        for (int i = 0; i < FFDRawOres.NAMES.length; i++) {
            blocks[i] = FFDRawOres.externalRawBlockName(FFDRawOres.NAMES[i]);
            items[i] = FFDRawOres.rawItemName(FFDRawOres.NAMES[i]);
            items[FFDRawOres.NAMES.length + i] = FFDRawOres.externalRawBlockName(
                    FFDRawOres.NAMES[i]);
            localPaths[i] = FFDRawOres.rawItemName(FFDRawOres.NAMES[i]);
            localPaths[FFDRawOres.NAMES.length + i] = FFDRawOres.rawBlockName(
                    FFDRawOres.NAMES[i]);
        }
        return new ProviderSet("Raw Ore", ids("suikerawore", blocks),
                ids("suikerawore", items), null, null, null, true, localPaths);
    }

    public static ProviderSet netherBackportChain() {
        ContentVariant[] variants = {
                variant("iron_chain", "nb", "chain_block", 0)
        };
        return content("Unseens Nether Backport", null, null, null, variants, variants);
    }

    public static ProviderSet netherizedChain() {
        ContentVariant[] variants = {
                variant("iron_chain", "netherized", "chain", 0)
        };
        return content("Netherized", null, null, null, variants, variants);
    }

    public static ProviderSet netherizedPlants(boolean crimson) {
        ContentVariant[] variants = crimson
                ? new ContentVariant[] {
                        variant("crimson_nylium", "netherized", "crimson_nylium", 0),
                        variant("crimson_fungus", "netherized", "crimson_fungus", 0),
                        variant("crimson_roots", "netherized", "crimson_roots", 0),
                        variant("weeping_vines", "netherized", "weeping_vines", 0),
                        variant("weeping_vines_plant", "netherized", "weeping_vines", 0)
                }
                : new ContentVariant[] {
                        variant("warped_nylium", "netherized", "warped_nylium", 0),
                        variant("warped_fungus", "netherized", "warped_fungus", 0),
                        variant("warped_roots", "netherized", "warped_roots", 0),
                        variant("nether_sprouts", "netherized", "warped_sprouts", 0),
                        variant("twisting_vines", "netherized", "twisting_vines", 0),
                        variant("twisting_vines_plant", "netherized", "twisting_vines", 0)
                };
        return content("Netherized", null, null, null, variants, variants);
    }

    public static ProviderSet netherizedWood(boolean crimson) {
        String prefix = crimson ? "crimson" : "warped";
        ContentVariant[] variants = {
                variant(prefix + "_stem", "netherized", prefix + "_stem", 0),
                variant(prefix + "_planks", "netherized", prefix + "_planks", 0),
                variant(prefix + "_stairs", "netherized", prefix + "_stairs", 0),
                variant(prefix + "_slab", "netherized", prefix + "_slab", 0),
                variant(prefix + "_double_slab", "netherized", prefix + "_slab_double", 0),
                variant(prefix + "_fence", "netherized", prefix + "_fence", 0),
                variant(prefix + "_fence_gate", "netherized", prefix + "_fence_gate", 0),
                variant(prefix + "_door", "netherized", prefix + "_door", 0),
                variant("shroomlight", "netherized", "shroomlight", 0)
        };
        if (!crimson) {
            ContentVariant[] expanded = new ContentVariant[variants.length + 1];
            System.arraycopy(variants, 0, expanded, 0, variants.length);
            expanded[variants.length] = variant("warped_wart_block", "netherized",
                    "warped_wart_block", 0);
            variants = expanded;
        }
        return content("Netherized", null, null, null, variants, variants);
    }

    public static ProviderSet netherBackportWood(boolean crimson) {
        String prefix = crimson ? "crimson" : "warped";
        ContentVariant[] variants = {
                variant(prefix + "_stem", "nb", prefix + "_stem", 0),
                variant(prefix + "_hyphae", "nb", prefix + "_hyphae", 0),
                 variant(prefix + "_planks", "nb", prefix + "_planks", 0),
                variant(prefix + "_stairs", "nb", prefix + "_stairs", 0),
                variant(prefix + "_slab", "nb", prefix + "_slab_half", 0),
                variant(prefix + "_double_slab", "nb", prefix + "_slab_double", 0),
                variant(prefix + "_fence", "nb", prefix + "_fence", 0),
                variant(prefix + "_fence_gate", "nb", prefix + "_gate", 0),
                variant(prefix + "_door", "nb", prefix + "_door", 0),
                variant(prefix + "_trapdoor", "nb", prefix + "_trapdoor", 0),
                variant("shroomlight", "nb", "shroom_light", 0)
        };
        if (!crimson) {
            ContentVariant[] expanded = new ContentVariant[variants.length + 1];
            System.arraycopy(variants, 0, expanded, 0, variants.length);
            expanded[variants.length] = variant("warped_wart_block", "nb",
                    "warped_wart_block", 0);
            variants = expanded;
        }
        return content("Unseens Nether Backport", null, null, null, variants, variants);
    }

    public static String[] ids(String namespace, String... paths) {
        String[] result = new String[paths.length];
        for (int index = 0; index < paths.length; index++) {
            result[index] = namespace + ":" + paths[index];
        }
        return result;
    }

    private static final class ProviderSet {
        private final String name;
        private final String[] blocks;
        private final String[] items;
        private final String[] entities;
        private final ContentVariant[] blockVariants;
        private final ContentVariant[] itemVariants;
        private final String[] localPaths;
        private final String namespace;
        private final boolean pendingRawOre;

        private ProviderSet(String name, String[] blocks, String[] items, String[] entities) {
            this(name, blocks, items, entities, null, null, false);
        }

        private ProviderSet(String name, String[] blocks, String[] items, String[] entities,
                            boolean pendingRawOre) {
            this(name, blocks, items, entities, null, null, pendingRawOre);
        }

        private ProviderSet(String name, String[] blocks, String[] items, String[] entities,
                            ContentVariant[] blockVariants, ContentVariant[] itemVariants) {
            this(name, blocks, items, entities, blockVariants, itemVariants, false);
        }

        private ProviderSet(String name, String[] blocks, String[] items, String[] entities,
                            ContentVariant[] blockVariants, ContentVariant[] itemVariants,
                            boolean pendingRawOre) {
            this(name, blocks, items, entities, blockVariants, itemVariants,
                    pendingRawOre, null);
        }

        private ProviderSet(String name, String[] blocks, String[] items, String[] entities,
                            ContentVariant[] blockVariants, ContentVariant[] itemVariants,
                            boolean pendingRawOre, String[] localPathsOverride) {
            this.name = name;
            this.blocks = blocks;
            this.items = items;
            this.entities = entities;
            this.blockVariants = blockVariants;
            this.itemVariants = itemVariants;
            String resolvedNamespace = namespace(blocks, items, entities);
            if (resolvedNamespace == null) {
                resolvedNamespace = variantNamespace(blockVariants, itemVariants);
            }
            this.namespace = resolvedNamespace;
            this.localPaths = localPathsOverride == null
                    ? localPaths(blocks, items, entities, blockVariants, itemVariants)
                    : localPathsOverride;
            this.pendingRawOre = pendingRawOre;
        }

        public IBlockState findBlock(String... paths) {
            Block explicit = findRegisteredBlock(blocks, paths);
            if (explicit != null) {
                return explicit.getDefaultState();
            }
            IBlockState variant = findRegisteredBlockVariant(blockVariants, paths);
            if (variant != null) {
                return variant;
            }
            Block inferred = findRegisteredBlock(namespace, paths);
            return inferred == null ? null : inferred.getDefaultState();
        }

        public ItemStack findItem(String... paths) {
            Item explicit = findRegisteredItem(items, paths);
            if (explicit != null) {
                return new ItemStack(explicit);
            }
            ItemStack variant = findRegisteredItemVariant(itemVariants, paths);
            if (!variant.isEmpty()) {
                return variant;
            }
            Item inferred = findRegisteredItem(namespace, paths);
            return inferred == null ? ItemStack.EMPTY : new ItemStack(inferred);
        }

        public EntityEntry findEntity(String... paths) {
            EntityEntry explicit = findRegisteredEntity(entities, paths);
            return explicit != null ? explicit : findRegisteredEntity(namespace, paths);
        }

        public Enchantment findEnchantment(String... paths) {
            if (namespace == null || paths == null) {
                return null;
            }
            for (String path : paths) {
                if (path == null || path.isEmpty()) {
                    continue;
                }
                Enchantment enchantment = ForgeRegistries.ENCHANTMENTS.getValue(
                        new ResourceLocation(namespace, path));
                if (enchantment != null) {
                    return enchantment;
                }
            }
            return null;
        }

        public boolean providesEnchantment(String... paths) {
            if (findEnchantment(paths) != null) {
                return true;
            }
            if (!("futuremc".equals(namespace) || "oe".equals(namespace))
                    || findItem("trident").isEmpty()) {
                return false;
            }
            for (String path : paths) {
                if ("loyalty".equals(path) || "impaling".equals(path)
                        || "is_watermob".equals(path) || "riptide".equals(path)
                        || "channeling".equals(path)) {
                    return true;
                }
            }
            return false;
        }

        public boolean providesPendingRawOre(String... paths) {
            return pendingRawOre && FFDRawOreOreDictionaryCompat.willRawOreProvide(paths);
        }

        public boolean isEnabled(String... paths) {
            return FFDConfig.isAutoCompatibilityEnabled(
                    paths == null || paths.length == 0 ? null : paths[0], namespace);
        }

        public void addDefaultEntries(Set<String> entries) {
            if (namespace == null) {
                return;
            }
            for (String path : localPaths) {
                entries.add(path + "@" + namespace + "=true");
            }
        }

    }

    private static final class RegistrySnapshot {
        final boolean fluidloggedApi = Loader.isModLoaded("fluidlogged_api");
        final boolean aquaAcrobatics = Loader.isModLoaded("aquaacrobatics");
        final boolean bubbleColumn = registered(FFDBlocks.BUBBLE_COLUMN);
        final ProviderSet crossbow = Feature.CROSSBOW.findItemProvider("crossbow");
        final Object2ObjectOpenHashMap<String, EntityMatch> entities = new Object2ObjectOpenHashMap<>();

        RegistrySnapshot() {
            Set<String> paths = new ObjectLinkedOpenHashSet<>();
            for (Feature feature : Feature.values()) {
                paths.clear();
                for (ProviderSet provider : feature.providers) addLocalPaths(paths, provider.entities);
                for (String path : paths) {
                    entities.put(path, new EntityMatch(feature, feature.findEntity(contentPaths(path))));
                }
            }
        }
    }

    public static boolean shouldGenerateShipwreck() {
        if (FFDConfig.shipwreckMode != FFDConfig.FeatureMode.AUTO) {
            return FFDConfig.shipwreckMode == FFDConfig.FeatureMode.ENABLED;
        }
        if (!Loader.isModLoaded("oe")
                || !FFDConfig.isAutoCompatibilityEnabled("shipwreck", "oe")) {
            return true;
        }
        boolean external = isOceanicExpanseShipwreckEnabled();
        if (FFDConfig.logAutoCompatibilityDecisions
                && LOGGED_CONTENT.add("OCEAN_STRUCTURE:worldgen:shipwreck")) {
            LOGGER.info("AUTO ocean structure shipwreck: {}",
                    external ? "yielding to Oceanic Expanse"
                            : "using Farmer's Future Delight");
        }
        return !external;
    }

    public static boolean isOceanicExpanseShipwreckEnabled() {
        try {
            Class<?> configClass = Class.forName(
                    "com.sirsquidly.oe.util.handlers.ConfigHandler", true,
                    FFDCompat.class.getClassLoader());
            Object worldGen = configClass.getField("worldGen").get(null);
            Object shipwreck = worldGen.getClass().getField("shipwreck").get(worldGen);
            return shipwreck.getClass().getField("enableShipwrecks").getBoolean(shipwreck);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static IBlockState findRegisteredBlockVariant(ContentVariant[] variants,
                                                           String... paths) {
        if (variants == null) {
            return null;
        }
        for (ContentVariant variant : variants) {
            if (!containsPath(paths, variant.path)) {
                continue;
            }
            ResourceLocation key = new ResourceLocation(variant.registryName);
            Block block = ForgeRegistries.BLOCKS.getValue(key);
            if (block == null) {
                block = findPendingBlock(key);
            }
            if (block != null && key.equals(block.getRegistryName())) {
                return block.getStateFromMeta(variant.metadata);
            }
        }
        return null;
    }

    public static ItemStack findRegisteredItemVariant(ContentVariant[] variants,
                                                       String... paths) {
        if (variants == null) {
            return ItemStack.EMPTY;
        }
        for (ContentVariant variant : variants) {
            if (!containsPath(paths, variant.path)) {
                continue;
            }
            ResourceLocation key = new ResourceLocation(variant.registryName);
            Item item = ForgeRegistries.ITEMS.getValue(key);
            if (item == null) {
                item = findPendingItem(key);
            }
            if (item != null && key.equals(item.getRegistryName())) {
                ItemStack stack = new ItemStack(item, 1, variant.metadata);
                if (variant.entityRegistryName != null) {
                    ResourceLocation entityKey = new ResourceLocation(variant.entityRegistryName);
                    if (!(item instanceof ItemMonsterPlacer)
                            || !ForgeRegistries.ENTITIES.containsKey(entityKey)) {
                        continue;
                    }
                    ItemMonsterPlacer.applyEntityIdToItemStack(stack, entityKey);
                }
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    public static Block findRegisteredBlock(String[] ids, String... paths) {
        if (ids == null) {
            return null;
        }
        for (String id : ids) {
            ResourceLocation key = new ResourceLocation(id);
            if (!containsPath(paths, key.getResourcePath())) {
                continue;
            }
            Block block = ForgeRegistries.BLOCKS.getValue(key);
            if (block == null) {
                block = findPendingBlock(key);
            }
            if (block != null && key.equals(block.getRegistryName())) {
                return block;
            }
        }
        return null;
    }

    public static Block findRegisteredBlock(String namespace, String... paths) {
        if (namespace == null) {
            return null;
        }
        for (String path : paths) {
            ResourceLocation key = new ResourceLocation(namespace, path);
            Block block = ForgeRegistries.BLOCKS.getValue(key);
            if (block == null) {
                block = findPendingBlock(key);
            }
            if (block != null && key.equals(block.getRegistryName())) {
                return block;
            }
        }
        return null;
    }

    public static Item findRegisteredItem(String[] ids, String... paths) {
        if (ids == null) {
            return null;
        }
        for (String id : ids) {
            ResourceLocation key = new ResourceLocation(id);
            if (!containsPath(paths, key.getResourcePath())) {
                continue;
            }
            Item item = ForgeRegistries.ITEMS.getValue(key);
            if (item == null) {
                item = findPendingItem(key);
            }
            if (item != null && key.equals(item.getRegistryName())) {
                return item;
            }
        }
        return null;
    }

    public static Item findRegisteredItem(String namespace, String... paths) {
        if (namespace == null) {
            return null;
        }
        for (String path : paths) {
            ResourceLocation key = new ResourceLocation(namespace, path);
            Item item = ForgeRegistries.ITEMS.getValue(key);
            if (item == null) {
                item = findPendingItem(key);
            }
            if (item != null && key.equals(item.getRegistryName())) {
                return item;
            }
        }
        return null;
    }

    public static EntityEntry findRegisteredEntity(String[] ids, String... paths) {
        if (ids == null) {
            return null;
        }
        for (String id : ids) {
            ResourceLocation key = new ResourceLocation(id);
            if (!containsPath(paths, key.getResourcePath())) {
                continue;
            }
            EntityEntry entity = ForgeRegistries.ENTITIES.getValue(key);
            if (entity != null && key.equals(entity.getRegistryName())) {
                return entity;
            }
        }
        return null;
    }

    public static EntityEntry findRegisteredEntity(String namespace, String... paths) {
        if (namespace == null) {
            return null;
        }
        for (String path : paths) {
            ResourceLocation key = new ResourceLocation(namespace, path);
            EntityEntry entity = ForgeRegistries.ENTITIES.getValue(key);
            if (entity != null && key.equals(entity.getRegistryName())) {
                return entity;
            }
        }
        return null;
    }

    public static Block findPendingBlock(ResourceLocation key) {
        Object entry = findPendingEntry(key, false, false);
        return entry instanceof Block ? (Block) entry : null;
    }

    public static Item findPendingItem(ResourceLocation key) {
        Object entry = findPendingEntry(key, true, false);
        return entry instanceof Item ? (Item) entry : null;
    }

    public static Biome findPendingBiome(ResourceLocation key) {
        Object entry = findPendingEntry(key, false, true);
        return entry instanceof Biome ? (Biome) entry : null;
    }

    public static Object findPendingEntry(ResourceLocation key, boolean item, boolean biome) {
        if (key == null || !Loader.isModLoaded(key.getResourceDomain())) {
            return null;
        }
        String className;
        String fieldName;
        if ("da".equals(key.getResourceDomain())) {
            className = item ? "com.dungeon_additions.da.init.ModItems"
                    : "com.dungeon_additions.da.init.ModBlocks";
            fieldName = item ? "ITEMS" : "BLOCKS";
        } else if ("netherized".equals(key.getResourceDomain())) {
            if (biome) {
                className = "mellohi138.netherized.init.NetherizedBiomes";
                fieldName = "BIOME_LIST";
            } else {
                className = item ? "mellohi138.netherized.init.NetherizedItems"
                        : "mellohi138.netherized.init.NetherizedBlocks";
                fieldName = item ? "ITEM_LIST" : "BLOCK_LIST";
            }
        } else {
            return null;
        }
        try {
            Class<?> owner = Class.forName(className, true, FFDCompat.class.getClassLoader());
            Field field = owner.getDeclaredField(fieldName);
            field.setAccessible(true);
            Object values = field.get(null);
            if (!(values instanceof Iterable<?>)) {
                return null;
            }
            for (Object value : (Iterable<?>) values) {
                if (value instanceof Block && !item && !biome
                        && key.equals(((Block) value).getRegistryName())) {
                    return value;
                }
                if (value instanceof Item && item && !biome
                        && key.equals(((Item) value).getRegistryName())) {
                    return value;
                }
                if (value instanceof Biome && biome
                        && key.equals(((Biome) value).getRegistryName())) {
                    return value;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static boolean containsPath(String[] paths, String target) {
        for (String path : paths) {
            if (target.equals(path)) {
                return true;
            }
        }
        return false;
    }

    public static String namespace(String[]... groups) {
        for (String[] group : groups) {
            if (group != null && group.length > 0) {
                return new ResourceLocation(group[0]).getResourceDomain();
            }
        }
        return null;
    }

    private static final class EntityMatch {
        final Feature feature;
        final ExternalEntity external;

        EntityMatch(Feature feature, ExternalEntity external) {
            this.feature = feature;
            this.external = external;
        }
    }

    public static void addLocalPaths(Set<String> paths, String[] ids) {
        if (ids == null) {
            return;
        }
        for (String id : ids) {
            if (id != null && !id.isEmpty()) {
                paths.add(new ResourceLocation(id).getResourcePath());
            }
        }
    }

    public static void addVariantPaths(Set<String> paths, ContentVariant[] variants) {
        if (variants == null) {
            return;
        }
        for (ContentVariant variant : variants) {
            if (variant != null && variant.path != null && !variant.path.isEmpty()) {
                paths.add(variant.path);
            }
        }
    }

    public static String variantNamespace(ContentVariant[]... groups) {
        for (ContentVariant[] group : groups) {
            if (group != null && group.length > 0 && group[0] != null
                    && group[0].registryName != null) {
                return new ResourceLocation(group[0].registryName).getResourceDomain();
            }
        }
        return null;
    }

    private static final class ExternalBlock {
        private final IBlockState state;

        private ExternalBlock(ProviderSet provider, IBlockState state) {
            this.state = state;
        }
    }

    private static final class ExternalBiome {
        private final String provider;

        private ExternalBiome(String provider, ResourceLocation registryName) {
            this.provider = provider;
        }
    }

    private static final class ExternalItem {
        private final ItemStack stack;

        private ExternalItem(ProviderSet provider, ItemStack stack) {
            this.stack = stack;
        }
    }

    private static final class ContentVariant {
        private final String path;
        private final String registryName;
        private final int metadata;
        private final String entityRegistryName;

        private ContentVariant(String path, String registryName, int metadata) {
            this(path, registryName, metadata, null);
        }

        private ContentVariant(String path, String registryName, int metadata,
                               String entityRegistryName) {
            this.path = path;
            this.registryName = registryName;
            this.metadata = metadata;
            this.entityRegistryName = entityRegistryName;
        }
    }

    private static final class ExternalEntity {
        private final ProviderSet provider;
        private final EntityEntry entity;

        private ExternalEntity(ProviderSet provider, EntityEntry entity) {
            this.provider = provider;
            this.entity = entity;
        }
    }

    public static void registerHoneycombCompatibility() {
        if (honeycombCompatibilityRegistered) {
            return;
        }
        honeycombCompatibilityRegistered = true;
        if (FFDItems.isItemRegistered(FFDItems.HONEYCOMB)) {
            OreDictionary.registerOre(HONEYCOMB_ORE_DICTIONARY, FFDItems.HONEYCOMB);
        }
        registerExternalHoneycomb(FUTURE_MC_HONEYCOMB);
    }

    public static boolean hasCompatibleHoneycomb() {
        return !OreDictionary.getOres(HONEYCOMB_ORE_DICTIONARY).isEmpty();
    }

    public static void registerGlowInkCompatibility() {
        if (glowInkCompatibilityRegistered) {
            return;
        }
        glowInkCompatibilityRegistered = true;
        if (FFDItems.isItemRegistered(FFDItems.GLOW_INK_SAC)) {
            OreDictionary.registerOre(GLOW_INK_SAC_ORE_DICTIONARY, FFDItems.GLOW_INK_SAC);
        }
        registerExternalItem(GLOW_INK_SAC_ORE_DICTIONARY, OCEANIC_EXPANSE_GLOW_INK_SAC);
    }

    public static boolean hasCompatibleGlowInkSac() {
        return !OreDictionary.getOres(GLOW_INK_SAC_ORE_DICTIONARY).isEmpty();
    }

    public static boolean isCompatibleHoneycomb(ItemStack stack) {
        return isInOreDictionary(stack, HONEYCOMB_ORE_DICTIONARY);
    }

    public static boolean isCompatibleGlowInkSac(ItemStack stack) {
        return isInOreDictionary(stack, GLOW_INK_SAC_ORE_DICTIONARY);
    }

    public static ItemStack firstOreDictionaryStack(String name) {
        if (name == null || name.isEmpty()) {
            return ItemStack.EMPTY;
        }
        for (ItemStack stack : OreDictionary.getOres(name)) {
            if (stack != null && !stack.isEmpty()) {
                return stack.copy();
            }
        }
        return ItemStack.EMPTY;
    }

    public static boolean isInOreDictionary(ItemStack stack, String oreDictionaryName) {
        if (stack.isEmpty()) {
            return false;
        }
        int targetOreId = OreDictionary.getOreID(oreDictionaryName);
        for (int oreId : OreDictionary.getOreIDs(stack)) {
            if (oreId == targetOreId) {
                return true;
            }
        }
        return false;
    }

    public static void registerExternalHoneycomb(ResourceLocation registryName) {
        registerExternalItem(HONEYCOMB_ORE_DICTIONARY, registryName);
    }

    public static void registerExternalItem(String oreDictionaryName,
                                             ResourceLocation registryName) {
        Item item = ForgeRegistries.ITEMS.getValue(registryName);
        if (item != null) {
            OreDictionary.registerOre(oreDictionaryName, item);
        }
    }
}
