package xy177.farmersfuturedelight.common;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import it.unimi.dsi.fastutil.objects.Object2BooleanLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.fluid.FFDFluidloggedData;
import xy177.farmersfuturedelight.common.fluid.FFDStoredFluidStates;
import xy177.farmersfuturedelight.common.registry.FFDRawOres;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class FFDConfig {
    private static final String[][] MENU_PANORAMA_VERSIONS = {
            {"1.12.2"},
            {"1.13.2", "1.13", "1.13.1"},
            {"1.14.4", "1.14", "1.14.1", "1.14.2", "1.14.3"},
            {"1.15.2", "1.15", "1.15.1"},
            {"1.16.5", "1.16", "1.16.1", "1.16.2", "1.16.3", "1.16.4"},
            {"1.17.1", "1.17"},
            {"1.18.2", "1.18", "1.18.1"},
            {"1.19.4", "1.19", "1.19.1", "1.19.2", "1.19.3"},
            {"1.20.6", "1.20", "1.20.1", "1.20.2", "1.20.3", "1.20.4", "1.20.5"},
            {"1.21", "1.21.1", "1.21.2", "1.21.3"},
            {"1.21.4"},
            {"1.21.5"},
            {"1.21.6", "1.21.7", "1.21.8"},
            {"1.21.9", "1.21.10"},
            {"1.21.11"},
            {"26.1", "26.1.1", "26.1.2"},
            {"26.2"},
            {"26.3"},
            {"26.4"}
    };
    private static final String[] MENU_PANORAMA_OPTIONS = Stream.concat(Stream.of("RESOURCE_PACK"),
            Arrays.stream(MENU_PANORAMA_VERSIONS).flatMap(Arrays::stream)).toArray(String[]::new);

    public static String getMenuPanoramaResourceVersion(String version) {
        for (String[] versions : MENU_PANORAMA_VERSIONS) {
            for (String candidate : versions) {
                if (candidate.equals(version)) return versions[0];
            }
        }
        return null;
    }

    public enum FeatureMode {
        ENABLED,
        DISABLED,
        AUTO;

        public static FeatureMode parse(String value) {
            return parse(value, ENABLED);
        }

        public static FeatureMode parse(String value, FeatureMode defaultMode) {
            try {
                return valueOf(value.trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                return defaultMode;
            }
        }
    }

    public enum CloudHeightMode {
        DISABLED,
        CAVES_CLIFFS_ONLY,
        ALL_WORLDS;

        public static CloudHeightMode parse(String value) {
            try {
                return valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                return CAVES_CLIFFS_ONLY;
            }
        }
    }

    public enum CreativeInventoryMode {
        MOD_TAB,
        CLASSIC,
        MODERN;

        public static CreativeInventoryMode parse(String value) {
            try {
                return valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                return MODERN;
            }
        }
    }

    public enum WaterVisualMode {
        MODERN,
        LEGACY;

        public static WaterVisualMode parse(String value) {
            try {
                return valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                return MODERN;
            }
        }
    }

    public enum FluidloggingScope {
        WATER,
        ALL_FLUIDS,
        WHITELIST,
        BLACKLIST;

        public static FluidloggingScope parse(String value) {
            try {
                return valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                return WATER;
            }
        }
    }

    private static final String CATEGORY_FEATURES = "features";
    private static final String CATEGORY_GAMEPLAY = "gameplay";
    private static final String CATEGORY_WORLDGEN = "worldgen";
    private static final String CATEGORY_GROWTH = "growth";
    private static final String CATEGORY_PARTICLES = "particles";
    private static final String CATEGORY_DEBUG = "debug";
    private static final String CATEGORY_INTERNAL = "internal";
    private static final String CATEGORY_COMPATIBILITY = "compatibility";
    private static final String CATEGORY_COMMANDS = "commands";
    private static final int CURRENT_CONFIG_VERSION = 27;
    private static final String[] DEFAULT_POWDER_SNOW_TRANSFORMATIONS = {
            "minecraft:skeleton;minecraft:stray",
            "minecraft:zombie;farmers_future_delight:frostbite",
            "minecraft:husk;minecraft:zombie",
            "farmers_future_delight:drowned;minecraft:zombie"
    };
    private static final String[] DEFAULT_DROWNED_TRANSFORMATIONS = {
            "minecraft:zombie;farmers_future_delight:drowned",
            "farmers_future_delight:frostbite;minecraft:zombie"
    };
    private static final String[] DEFAULT_WATER_DROWNING_IMMUNITIES = {
            "minecraft:zombie", "minecraft:zombie_villager", "minecraft:husk",
            "minecraft:zombie_pigman", "minecraft:skeleton", "minecraft:stray",
            "minecraft:wither_skeleton", "minecraft:skeleton_horse",
            "minecraft:zombie_horse", "minecraft:wither", "farmers_future_delight:frostbite"
    };
    private static final String[] DEFAULT_BEE_NEST_LEAVES = {"minecraft:leaves[variant=oak]",
            "minecraft:leaves[variant=birch]", "farmers_future_delight:cherry_leaves",
            "farmers_future_delight:mangrove_leaves"};
    private static final String[] DEFAULT_TURTLE_EGG_DESTROYING_MOBS = {
        "minecraft:zombie", "minecraft:husk", "minecraft:zombie_villager",
        "farmers_future_delight:drowned", "minecraft:zombie_pigman"
    };
    private static final String[] DEFAULT_CHISELED_BOOKSHELF_BOOKS = {
        "minecraft:book", "minecraft:writable_book", "minecraft:written_book",
        "minecraft:enchanted_book", "minecraft:knowledge_book"
    };
    private static final String[] DEFAULT_SUSPICIOUS_STEW_INGREDIENTS = {
        "minecraft:yellow_flower;0;minecraft:saturation;7",
        "farmers_future_delight:golden_dandelion;0;minecraft:saturation;7",
        "minecraft:red_flower;0;minecraft:night_vision;100",
        "minecraft:red_flower;1;minecraft:saturation;7",
        "minecraft:red_flower;2;minecraft:fire_resistance;60",
        "minecraft:red_flower;3;minecraft:blindness;220",
        "minecraft:red_flower;4;minecraft:weakness;140",
        "minecraft:red_flower;5;minecraft:weakness;140",
        "minecraft:red_flower;6;minecraft:weakness;140",
        "minecraft:red_flower;7;minecraft:weakness;140",
        "minecraft:red_flower;8;minecraft:regeneration;140",
        "farmers_future_delight:cornflower;0;minecraft:jump_boost;100",
        "farmers_future_delight:lily_of_the_valley;0;minecraft:poison;220",
        "farmers_future_delight:wither_rose;0;minecraft:wither;140",
        "farmers_future_delight:torchflower;0;minecraft:night_vision;100",
        "farmers_future_delight:open_eyeblossom;0;minecraft:blindness;220",
        "farmers_future_delight:closed_eyeblossom;0;minecraft:nausea;140"
    };
    private static final Pattern AUTO_COMPATIBILITY_RULE = Pattern.compile("[a-z0-9_./-]+@[a-z0-9_.-]+", Pattern.CASE_INSENSITIVE);
    private static final String AUTO_COMPATIBILITY_COMMENT = "每行填写一条内容注册路径@模组ID。名单决定使用自动避让时可让位的内容和模组组合。修改后需重启游戏或服务端。";

    public static FeatureMode sweetBerryMode;
    public static FeatureMode honeyMode;
    public static FeatureMode glowSquidMode;
    public static FeatureMode glowBerryMode;
    public static FeatureMode mossMode;
    public static FeatureMode lushCaveMode;
    public static FeatureMode azaleaMode;
    public static FeatureMode dripleafMode;
    public static FeatureMode rootedDirtMode;
    public static FeatureMode hangingRootsMode;
    public static FeatureMode sporeBlossomMode;
    public static boolean sporeBlossomParticlesEnabled;
    public static int sporeBlossomParticleFrequency;
    public static int sporeBlossomParticleDensity;
    public static FeatureMode glowLichenMode;
    public static String[] autoCompatibilityToggles;
    public static FeatureMode kelpMode;
    public static FeatureMode seagrassMode;
    public static FeatureMode seaPickleMode;
    public static FeatureMode shipwreckMode = FeatureMode.AUTO;
    public static FeatureMode coralMode;
    public static FeatureMode blueIceMode;
    public static FeatureMode strippedWoodMode;
    public static FeatureMode pumpkinMode;
    public static FeatureMode prismarineDecorMode;
    public static FeatureMode conduitMode;
    public static FeatureMode bubbleColumnMode;
    public static FeatureMode fishMode;
    public static FeatureMode dolphinMode;
    public static FeatureMode drownedMode;
    public static FeatureMode tridentMode;
    public static FeatureMode crossbowMode;
    public static FeatureMode turtleMode;
    public static FeatureMode axolotlMode;
    public static FeatureMode catMode;
    public static FeatureMode foxMode;
    public static FeatureMode pandaMode;
    public static FeatureMode pillagerMode;
    public static FeatureMode ravagerMode;
    public static FeatureMode wanderingTraderMode;
    public static int wanderingTraderCheckInterval;
    public static int wanderingTraderSpawnInterval;
    public static int wanderingTraderInitialChance;
    public static int wanderingTraderChanceStep;
    public static int wanderingTraderMaximumChance;
    public static int wanderingTraderPositionChance;
    public static int wanderingTraderSpawnRadius;
    public static int wanderingTraderMeetingPointRange;
    public static int wanderingTraderSpawnAttempts;
    public static int wanderingTraderDespawnDelay;
    public static int wanderingTraderLlamaCount;
    public static int wanderingTraderLlamaRadius;
    public static FeatureMode goatMode;
    public static FeatureMode phantomMode;
    public static FeatureMode allayMode;
    public static FeatureMode frogMode = FeatureMode.ENABLED;
    public static FeatureMode tadpoleMode = FeatureMode.ENABLED;
    public static FeatureMode camelMode = FeatureMode.ENABLED;
    public static FeatureMode wardenMode = FeatureMode.ENABLED;
    public static FeatureMode snifferMode = FeatureMode.ENABLED;
    public static FeatureMode bundleMode = FeatureMode.ENABLED;
    public static boolean modernGoldenAppleRarity = true;
    public static FeatureMode othersideMode;
    public static FeatureMode amethystMode;
    public static FeatureMode netheriteMode;
    public static FeatureMode hoglinMode;
    public static FeatureMode zoglinMode;
    public static FeatureMode striderMode;
    public static FeatureMode piglinMode;
    public static FeatureMode piglinBruteMode;
    public static FeatureMode zombifiedPiglinMode;
    public static FeatureMode basaltMode;
    public static FeatureMode netherGoldOreMode;
    public static FeatureMode modernNetherGenerationMode;
    public static FeatureMode soulSpeedMode;
    public static FeatureMode blackstoneMode;
    public static FeatureMode quartzBricksMode;
    public static FeatureMode cryingObsidianMode;
    public static FeatureMode netherBricksMode;
    public static FeatureMode pigstepMode;
    public static FeatureMode targetMode;
    public static FeatureMode lodestoneMode;
    public static FeatureMode respawnAnchorMode;
    public static FeatureMode bastionRemnantMode;
    public static FeatureMode ruinedPortalMode;
    public static FeatureMode deepslateMode;
    public static String[] deepslateCompatToggles;
    public static String[] deepslateCompatGenerationToggles;
    public static FeatureMode rawOreMode;
    public static String[] rawOreMaterialToggles;
    public static FeatureMode copperMode;
    public static FeatureMode dripstoneMode;
    public static FeatureMode ironChainMode;
    public static FeatureMode lanternMode;
    public static FeatureMode barrelMode;
    public static FeatureMode campfireMode;
    public static FeatureMode soulFireMode;
    public static FeatureMode soulCampfireMode;
    public static FeatureMode smokerMode;
    public static FeatureMode blastFurnaceMode;
    public static FeatureMode composterMode;
    public static FeatureMode stonecutterMode;
    public static FeatureMode grindstoneMode;
    public static FeatureMode cartographyTableMode;
    public static FeatureMode loomMode;
    public static FeatureMode lecternMode;
    public static FeatureMode fletchingTableMode;
    public static FeatureMode smithingTableMode;
    public static boolean separateSmithingTrimRecipes = true;
    public static boolean moddedArmorTrims = true;
    public static Set<String> armorTrimBlacklist = Collections.emptySet();
    public static String[] sulfurCubeBlockArchetypes = new String[0];
    public static FeatureMode bellMode;
    public static int bellRaidHighlightRange;
    public static FeatureMode flowersMode;
    public static FeatureMode suspiciousStewMode;
    public static FeatureMode stoneDecorMode;
    public static FeatureMode leatherHorseArmorMode;
    public static FeatureMode bambooMode;
    public static FeatureMode scaffoldingMode;
    public static FeatureMode candleMode;
    public static FeatureMode powderSnowMode;
    public static FeatureMode crimsonMode;
    public static FeatureMode warpedMode;
    public static FeatureMode crimsonWoodMode;
    public static FeatureMode warpedWoodMode;
    public static FeatureMode glowItemFrameMode;
    public static FeatureMode signTextMode;
    public static FeatureMode lightBlockMode;
    private static final Map<World, RemotePolicy> remoteFluidPolicies = new WeakHashMap<>();
    public static volatile FeatureMode waterloggingMode;
    public static volatile FluidloggingScope fluidloggingScope;
    public static volatile String[] fluidloggingFluidList;
    private static File configurationFile;
    public static volatile String[] waterloggingAdditionalBlocks = new String[0];
    private static volatile FFDConfiguration configuration;
    private static volatile int configurationRevision;
    private static volatile long generationEpoch;

    public static FFDConfiguration configuration() {
        return configuration;
    }

    private static Object2BooleanMap<String> rawOreMaterialStates = parseRawOreMaterialStates(null);

    public static boolean isCategoryEnabled(String category) {
        return configuration == null || configuration.enabled(category);
    }
    public static FeatureMode aquaAcrobaticsMode;
    public static String[] conduitFrameBlocks;
    public static FeatureMode commandCompletionMode;
    public static FeatureMode gameModeSwitcherMode = FeatureMode.AUTO;
    public static int scheduledFunctionPermissionLevel = 2;

    public static boolean hostileMobsRequireZeroBlockLight;
    public static CloudHeightMode cloudHeightMode;
    public static boolean modernClouds = true;
    public static boolean endFlashes;
    public static int cloudRenderDistance = 128;
    public static boolean smoothBiomeSkyColors;
    public static boolean modernSkyOcclusion;
    public static boolean modernUnderwaterFog;
    public static boolean modernRenderDistanceFog;
    public static boolean modernAtmosphericFog;
    public static boolean smoothBiomeFog;
    public static boolean improvedSkyFog;
    public static boolean improvedTransparency;
    public static CreativeInventoryMode creativeInventoryMode = CreativeInventoryMode.MODERN;
    public static WaterVisualMode waterVisualMode;
    public static boolean modernWorldLoadingScreen;
    public static boolean modernMenuVisuals;
    public static boolean modernCreateWorldScreen;
    public static boolean cookingRecipeBook = true;
    public static boolean modernVillagerSystem = true;
    public static boolean mainMenuBackgroundBlur;
    public static String menuPanorama = "RESOURCE_PACK";
    public static boolean modernBabyModels = true;
    public static boolean modernLeashRendering = true;
    public static boolean modernBedSpawn = true;
    public static boolean cavesAndCliffsBackgroundMusic;
    public static boolean shovelCreatesDirtPath;
    public static boolean shearsStopPlantGrowth;
    public static boolean modernSaddleCrafting = true;
    public static boolean playerLocatorBar = true;
    public static boolean berryHarvestToInventory;
    public static boolean oresDropRawMaterials;
    public static int rawOreDropAmount;
    public static boolean denseRawOreDrop;
    public static int osvDenseRawOreMultiplier;
    public static int furnaceOutputAmount;
    public static boolean rawBlockSmelt;
    public static int maceratorRawOutputAmount;
    public static int ic2BlastFurnaceSteelOutputAmount;
    public static int ic2BlastFurnaceSlagOutputAmount;
    public static int enrichmentOutputAmount;
    public static int purificationOutputAmount;
    public static int chemicalInjectionChamberOutputAmount;
    public static int chemicalDissolutionChamberMultiple;
    public static int pulverizerOutputAmount;
    public static int pulverizerSecondaryOutputAmount;
    public static float magmaCrucibleOutputMultiple;
    public static float fluidMultiple;
    public static int inductionSmelterSandOutputAmount;
    public static int inductionSmelterRichSlagOutputAmount;
    public static int inductionSmelterCinnabarOutputAmount;
    public static int metallurgyCrusherOutputAmount;
    public static int galacticraftCompressedOutputAmount;
    public static int galacticraftPlateOutputAmount;
    public static int galaxySpaceModernStorageModuleOutputAmount;
    public static int rollingMachinePlateOutputAmount;
    public static int smallPlatePressOutputAmount;
    public static int latheRodOutputAmount;
    public static int arcFurnaceTitaniumIridiumOutputAmount;
    public static int arcFurnaceTitaniumAluminideOutputAmount;
    public static int techgunsYellowcakeOutputAmount;
    public static int techgunsTitaniumOreOutputAmount;
    public static int techgunsRawIronOutputAmount;
    public static int techgunsChemicalLabAcidAmount;
    public static int techgunsReactionChamberAcidAmount;
    public static int cropariaRefinedOutputAmount;
    public static int mysticalAgricultureRefinedOutputAmount;
    public static boolean modernCauldronFeatures;
    public static boolean enchantingTableEmitsLight;
    public static boolean pistonBreakParticles;
    public static boolean infestedBlocksHalfBreakTime;
    public static boolean shulkerDuplication;
    public static boolean experienceOrbMerging;
    public static boolean illagersIgnoreBabyVillagers;
    public static boolean villagerWorkstationLossParticles;
    public static boolean legacyDyeCompatibility;
    public static boolean crossbowLoadOnRelease;
    public static boolean gradualAirRecovery = true;
    public static boolean logAutoCompatibilityDecisions;
    public static String[] beeAdditionalPollinationTargets;
    public static String[] powderSnowMobTransformations;
    public static String[] powderSnowMobImmunities;
    public static String[] powderSnowAdditionalDamage;
    public static String[] powderSnowWalkableBoots;
    public static String[] powderSnowWalkableMobs;
    public static String[] powderSnowFreezingArmor;
    public static String[] turtleEggDestroyingMobs;
    public static String[] turtleBabyPredatorMobs;
    public static String[] waterSinkingMobs;
    public static String[] waterSinkingItems;
    public static String[] waterDrowningImmuneMobs;
    public static String[] drownedTransformationMobs;
    public static String[] impalingDamageMobs;
    public static String[] suspiciousStewIngredients;
    private static Set<String> chiseledBookshelfBooks = parseChiseledBookshelfBooks(DEFAULT_CHISELED_BOOKSHELF_BOOKS);
    private static volatile Map<ResourceLocation, ResourceLocation> drownedTransformationTargets =
            Collections.emptyMap();
    public static float goatScreamingChance;
    public static float goatSingleHornChance;
    public static int goatLongJumpCooldownMinTicks;
    public static int goatLongJumpCooldownMaxTicks;
    public static int goatLongJumpHorizontalRange;
    public static int goatLongJumpVerticalRange;
    public static int goatLongJumpPrepareTicks;
    public static float goatLongJumpVelocityMultiplier;
    public static int goatRamCooldownMinTicks;
    public static int goatRamCooldownMaxTicks;
    public static int screamingGoatRamCooldownMinTicks;
    public static int screamingGoatRamCooldownMaxTicks;
    public static int goatRamPrepareTicks;
    public static int goatRamMinDistance;
    public static int goatRamMaxDistance;
    public static float goatRamSpeedMultiplier;
    public static float goatAdultRamKnockback;
    public static float goatBabyRamKnockback;

    public static float dripstoneGrowthChance;
    public static float dripstoneWaterTransferChance;
    public static float dripstoneLavaTransferChance;
    public static float cauldronRainFillChance;
    public static float cauldronSnowFillChance;

    public static int sweetBerryCommonRarity;
    public static int sweetBerryRareRarity;
    public static int sweetBerryPatchAttempts;
    public static int sweetBerryHorizontalOffset;
    public static int sweetBerryVerticalOffset;
    public static int sweetBerryGrowthRoll;
    public static int amethystGrowthRoll;
    public static int amethystGeodeRarity;
    public static int amethystGeodeMinY;
    public static int amethystGeodeMaxY;
    public static int amethystGeodeLegacyMinY;
    public static int amethystGeodeLegacyMaxY;
    public static int amethystGeodeOuterWallMin;
    public static int amethystGeodeOuterWallMax;
    public static int amethystGeodeDistributionMin;
    public static int amethystGeodeDistributionMax;
    public static int amethystGeodePointOffsetMin;
    public static int amethystGeodePointOffsetMax;
    public static float amethystGeodeCrackChance;
    public static float amethystGeodeBuddingChance;
    public static float amethystGeodeBudPlacementChance;
    public static int deepslateTransitionMinY;
    public static int deepCavesDimensionId;
    public static int deepslateTransitionMaxY;
    public static int modernOreVeinSizePercent;
    public static int modernFossilRarity;
    public static boolean modernVillageGeneration = true;
    public static FeatureMode paleGardenGenerationMode = FeatureMode.AUTO;
    public static int modernVillageSpacing;
    public static String[] cavesAndCliffsAdditionalBiomeCandidates;
    public static int modernCoalUpperCount;
    public static int modernCoalLowerCount;
    public static int modernIronUpperCount;
    public static int modernIronMiddleCount;
    public static int modernIronSmallCount;
    public static int modernGoldCount;
    public static int modernGoldLowerMaxCount;
    public static int modernGoldExtraCount;
    public static int modernRedstoneCount;
    public static int modernRedstoneLowerCount;
    public static int modernDiamondCount;
    public static int modernDiamondBuriedCount;
    public static int modernDiamondLargeRarity;
    public static int modernLapisCount;
    public static int modernLapisBuriedCount;
    public static int modernCopperCount;
    public static int modernCopperLargeCount;
    public static int modernEmeraldCount;
    public static int modernTuffCount;
    public static int modernInfestedCount;
    public static int modernGraniteLowerCount;
    public static int modernGraniteUpperRarity;
    public static int modernDioriteLowerCount;
    public static int modernDioriteUpperRarity;
    public static int modernAndesiteLowerCount;
    public static int modernAndesiteUpperRarity;
    public static int modernDirtCount;
    public static int modernGravelCount;
    public static int glowSquidSpawnWeight;
    public static int glowSquidMinGroupSize;
    public static int glowSquidMaxGroupSize;
    public static int glowSquidDepthBelowSeaLevel;
    public static int phantomSpawnMinIntervalSeconds;
    public static int phantomSpawnMaxIntervalSeconds;
    public static int phantomInsomniaThresholdTicks;
    public static int kelpColdNoiseRatio;
    public static int kelpWarmNoiseRatio;
    public static int kelpNoiseScale;
    public static int kelpWorldgenMaxBodyHeight;
    public static float kelpGrowthChance;
    public static int seagrassWarmAttempts;
    public static int seagrassNormalAttempts;
    public static int seagrassColdAttempts;
    public static int seagrassRiverAttempts;
    public static int seagrassSwampAttempts;
    public static int seagrassDeepWarmAttempts;
    public static int seagrassDeepAttempts;
    public static int seagrassDeepColdAttempts;
    public static int seagrassWarmTallPercent;
    public static int seagrassNormalTallPercent;
    public static int seagrassColdTallPercent;
    public static int seagrassRiverTallPercent;
    public static int seagrassSwampTallPercent;
    public static int seagrassDeepWarmTallPercent;
    public static int seagrassDeepTallPercent;
    public static int seagrassDeepColdTallPercent;
    public static int seaPickleRarity;
    public static int seaPickleWorldgenAttempts;
    public static int seaPickleWorldgenOffsetRadius;
    public static int seaPickleSpreadChanceRoll;
    public static int coralReefNoiseRatio;
    public static int coralReefNoiseScale;
    public static int turtleSpawnWeight;
    public static int turtleMinGroupSize;
    public static int turtleMaxGroupSize;
    public static int dolphinSpawnWeight;
    public static int dolphinMinGroupSize;
    public static int dolphinMaxGroupSize;
    public static int drownedOceanSpawnWeight;
    public static int drownedRiverSpawnWeight;
    public static int drownedFrozenRiverSpawnWeight;
    public static int drownedDripstoneCaveSpawnWeight;
    public static float turtleEggHatchChance;
    public static int axolotlSpawnCheckIntervalTicks;
    public static int axolotlSpawnAttemptsPerPlayer;
    public static int axolotlMinGroupSize;
    public static int axolotlMaxGroupSize;
    public static int axolotlMobCap;
    public static int goatSpawnWeight;
    public static int goatMinGroupSize;
    public static int goatMaxGroupSize;
    public static float beeNestPlainsChance;
    public static float beeNestFlowerForestChance;
    public static float beeNestForestChance;
    public static String[] beeNestAllowedLeaves;
    public static boolean legacyCherryGroveGeneration;
    public static boolean legacyMangroveSwampGeneration;
    public static boolean legacyTrailRuinsGeneration;
    public static boolean extendedTrialChambersGeneration;
    public static boolean deepCavesTrialChambersGeneration;
    public static boolean legacyTrialChambersGeneration;
    public static int beeNestMinBees;
    public static int beeNestMaxBees;
    public static int lushCaveMinY;
    public static int lushCaveMaxY;
    public static int lushCaveRegionRarity;
    public static int lushCaveCavernsPerRegion;
    public static int lushCaveMinRadius;
    public static int lushCaveMaxRadius;
    public static int lushCaveMinVerticalRadius;
    public static int lushCaveMaxVerticalRadius;
    public static int lushCaveMinRegionRadius;
    public static int lushCaveMaxRegionRadius;
    public static int lushCaveMinBranches;
    public static int lushCaveMaxBranches;
    public static int lushCaveMinBranchLength;
    public static int lushCaveMaxBranchLength;
    public static int lushCaveMinTunnelRadius;
    public static int lushCaveMaxTunnelRadius;
    public static int lushCaveWaterPoolChance;
    public static int lushCaveMossFloorAttempts;
    public static int lushCaveMossCeilingAttempts;
    public static float lushCaveTallGrassNoiseThreshold;
    public static int lushCaveTallGrassAboveNoiseCount;
    public static int lushCaveTallGrassRarity;
    public static int lushCaveTallGrassPatchAttempts;
    public static int lushCaveTallGrassHorizontalOffset;
    public static int lushCaveTallGrassVerticalOffset;
    public static int lushCaveMossPatchMinRadius;
    public static int lushCaveMossPatchMaxRadius;
    public static int lushCaveMossPatchVerticalRange;
    public static int lushCaveMossCeilingMinDepth;
    public static int lushCaveMossCeilingMaxDepth;
    public static float lushCaveMossEdgeColumnChance;
    public static float lushCaveMossFloorVegetationChance;
    public static float lushCaveMossCeilingVineChance;
    public static int lushCaveClayAttempts;
    public static int lushCaveVineAttempts;
    public static int lushCaveSporeBlossomAttempts;
    public static int lushCaveGlowLichenMinAttempts;
    public static int lushCaveGlowLichenMaxAttempts;
    public static int lushCaveGlowLichenSearchRange;
    public static float lushCaveGlowLichenSpreadChance;
    public static int lushCaveClassicVineAttempts;
    public static int lushCaveAzaleaTreeMin;
    public static int lushCaveAzaleaTreeMax;
    public static int lushCaveRootColumnMaxHeight;
    public static int lushCaveRootPlacementAttempts;
    public static int lushCaveRootRadius;
    public static int lushCaveHangingRootPlacementAttempts;
    public static int lushCaveHangingRootRadius;
    public static int lushCaveHangingRootsVerticalSpan;
    public static int lushCaveRequiredVerticalSpaceForTree;
    public static int lushCaveAllowedVerticalWaterForTree;
    public static int lushCaveClayPatchMinRadius;
    public static int lushCaveClayPatchMaxRadius;
    public static int lushCaveClayPatchDepth;
    public static int lushCaveDryClayVerticalRange;
    public static int lushCaveWaterClayVerticalRange;
    public static float lushCaveClayExtraBottomChance;
    public static float lushCaveClayEdgeColumnChance;
    public static int lushCaveDryDripleafChance;
    public static int lushCaveWaterDripleafChance;
    public static int glowLichenSurfaceOffset;
    public static int dripstoneLargeMinAttempts;
    public static int dripstoneLargeMaxAttempts;
    public static int dripstoneClusterMinAttempts;
    public static int dripstoneClusterMaxAttempts;
    public static int dripstonePointedMinAttempts;
    public static int dripstonePointedMaxAttempts;
    public static int netherForestBiomeNoiseScale;
    public static float netherForestBiomeThreshold;
    public static int crimsonForestVegetationAttempts;
    public static int crimsonFungiAttempts;
    public static int warpedForestVegetationAttempts;
    public static int warpedFungiAttempts;
    public static int netherSproutsAttempts;
    public static int netherHugeFungusChanceRoll;
    public static int netherVegetationSpreadWidth;
    public static int netherVegetationSpreadHeight;
    public static int weepingVinesAttempts;
    public static int weepingVinesWartPatchAttempts;
    public static int weepingVinesColumnAttempts;
    public static int twistingVinesAttempts;
    public static int twistingVinesSpreadWidth;
    public static int twistingVinesSpreadHeight;
    public static int twistingVinesMaxHeight;
    private static volatile BlockNames globalBlockNames;
    private static Set<String> autoCompatibilityRules;

    private FFDConfig() {
    }

    private static long blockNamesRevision;

    public static boolean canScheduledFunctionUseCommand(int permissionLevel) {
        return permissionLevel <= scheduledFunctionPermissionLevel;
    }

    public static int functionPermissionLimit(int original) {
        return scheduledFunctionPermissionLevel == 2 ? original : scheduledFunctionPermissionLevel;
    }

    public static void migrateLegacyDefaults(Configuration config, int loadedConfigVersion) {
        String[] previousWaterDrowningImmunities = Arrays.copyOf(
            DEFAULT_WATER_DROWNING_IMMUNITIES, DEFAULT_WATER_DROWNING_IMMUNITIES.length - 1);
        if (loadedConfigVersion < 26 && Arrays.equals(waterDrowningImmuneMobs,
            previousWaterDrowningImmunities)) {
            waterDrowningImmuneMobs = DEFAULT_WATER_DROWNING_IMMUNITIES.clone();
            FFDConfiguration.categoryOf(config, CATEGORY_GAMEPLAY, "waterDrowningImmuneMobs").get("waterDrowningImmuneMobs").set(waterDrowningImmuneMobs);
        }
        if (loadedConfigVersion < 26 && Arrays.equals(powderSnowMobTransformations,
            new String[]{DEFAULT_POWDER_SNOW_TRANSFORMATIONS[0]})) {
            powderSnowMobTransformations = DEFAULT_POWDER_SNOW_TRANSFORMATIONS.clone();
            FFDConfiguration.categoryOf(config, CATEGORY_GAMEPLAY, "powderSnowMobTransformations").get("powderSnowMobTransformations").set(powderSnowMobTransformations);
        }
        if (loadedConfigVersion < 26 && Arrays.equals(drownedTransformationMobs,
            new String[]{DEFAULT_DROWNED_TRANSFORMATIONS[0]})) {
            drownedTransformationMobs = DEFAULT_DROWNED_TRANSFORMATIONS.clone();
            FFDConfiguration.categoryOf(config, CATEGORY_GAMEPLAY, "drownedTransformationMobs").get("drownedTransformationMobs").set(drownedTransformationMobs);
        }
        int defaultStewCount = DEFAULT_SUSPICIOUS_STEW_INGREDIENTS.length;
        if ((loadedConfigVersion < 25 && Arrays.equals(suspiciousStewIngredients,
            Arrays.copyOf(DEFAULT_SUSPICIOUS_STEW_INGREDIENTS, defaultStewCount - 2)))
            || (loadedConfigVersion < 24 && Arrays.equals(suspiciousStewIngredients,
            Arrays.copyOf(DEFAULT_SUSPICIOUS_STEW_INGREDIENTS, defaultStewCount - 3)))) {
            suspiciousStewIngredients = DEFAULT_SUSPICIOUS_STEW_INGREDIENTS.clone();
            FFDConfiguration.categoryOf(config, CATEGORY_GAMEPLAY, "suspiciousStewIngredients").get("suspiciousStewIngredients").set(suspiciousStewIngredients);
        }
        if (loadedConfigVersion < 23 && (Arrays.equals(beeNestAllowedLeaves, Arrays.copyOf(DEFAULT_BEE_NEST_LEAVES, 2))
            || Arrays.equals(beeNestAllowedLeaves, Arrays.copyOf(DEFAULT_BEE_NEST_LEAVES, 3)))) {
            beeNestAllowedLeaves = DEFAULT_BEE_NEST_LEAVES.clone();
            FFDConfiguration.categoryOf(config, CATEGORY_WORLDGEN, "beeNestAllowedLeaves").get("beeNestAllowedLeaves").set(beeNestAllowedLeaves);
        }
        if (loadedConfigVersion < 22 && Arrays.equals(turtleEggDestroyingMobs,
            new String[]{"minecraft:zombie", "minecraft:husk", "minecraft:zombie_villager"})) {
            turtleEggDestroyingMobs = DEFAULT_TURTLE_EGG_DESTROYING_MOBS.clone();
            FFDConfiguration.categoryOf(config, CATEGORY_GAMEPLAY, "turtleEggDestroyingMobs").get("turtleEggDestroyingMobs").set(turtleEggDestroyingMobs);
        }
        if (loadedConfigVersion < 12 && drownedRiverSpawnWeight == 1) {
            drownedRiverSpawnWeight = 100;
            config.get(CATEGORY_WORLDGEN, "drownedRiverSpawnWeight", 100).set(100);
        }
        if (loadedConfigVersion < 4 && axolotlSpawnAttemptsPerPlayer == 3) {
            axolotlSpawnAttemptsPerPlayer = 16;
            config.get(CATEGORY_WORLDGEN, "axolotlSpawnAttemptsPerPlayer", 16).set(16);
        }
        if (loadedConfigVersion < 2
            && lushCaveMinVerticalRadius == 4 && lushCaveMaxVerticalRadius == 8) {
            lushCaveMinVerticalRadius = 8;
            lushCaveMaxVerticalRadius = 14;
            config.get(CATEGORY_WORLDGEN, "lushCaveMinVerticalRadius", 8).set(8);
            config.get(CATEGORY_WORLDGEN, "lushCaveMaxVerticalRadius", 14).set(14);
        }
        if (loadedConfigVersion < 1 && netherHugeFungusChanceRoll == 8) {
            netherHugeFungusChanceRoll = 1;
            config.get(CATEGORY_WORLDGEN, "netherHugeFungusChanceRoll", 1).set(1);
        }
    }

    public static String[] normalizeDrownedTransformationEntries(Configuration config,
                                                                 String[] entries) {
        if (entries == null) {
            return new String[0];
        }
        String[] normalized = entries.clone();
        boolean changed = false;
        for (int index = 0; index < normalized.length; index++) {
            String entry = normalized[index];
            if (entry == null) {
                continue;
            }
            String[] parts = entry.split(";", -1);
            if (parts.length == 1 && parseEntityId(parts[0]) != null) {
                normalized[index] = parts[0].trim() + ";farmers_future_delight:drowned";
                changed = true;
            }
        }
        if (changed) {
            FFDConfiguration.categoryOf(config, CATEGORY_GAMEPLAY, "drownedTransformationMobs").get("drownedTransformationMobs").set(normalized);
        }
        return normalized;
    }

    public static long generationEpoch() {
        return generationEpoch;
    }

    public static int configurationRevision() {
        return configurationRevision;
    }

    public static void reloadDrownedTransformationRules() {
        drownedTransformationTargets = Collections.unmodifiableMap(
            parseDrownedTransformationTargets(drownedTransformationMobs));
    }

    public static ResourceLocation parseEntityId(String value) {
        if (value == null) {
            return null;
        }
        String id = value.trim().toLowerCase(Locale.ROOT);
        if (id.isEmpty()) {
            return null;
        }
        if (id.indexOf(':') < 0) {
            id = "minecraft:" + id;
        }
        try {
            return new ResourceLocation(id);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public static boolean applyBilingualComments(Configuration config) {
        boolean changed = false;
        for (String categoryName : config.getCategoryNames()) {
            ConfigCategory category = config.getCategory(categoryName);
            String categoryComment = bilingualCategoryComment(categoryName);
            if (!categoryComment.equals(category.getComment())) {
                category.setComment(categoryComment);
                changed = true;
            }
            for (Map.Entry<String, Property> entry : category.getValues().entrySet()) {
                Property property = entry.getValue();
                String comment = bilingualPropertyComment(property.getComment(), categoryName, entry.getKey());
                if (!comment.equals(property.getComment())) {
                    property.setComment(comment);
                    changed = true;
                }
            }
        }
        return changed;
    }

    public static String bilingualCategoryComment(String category) {
        if (CATEGORY_FEATURES.equals(category)) {
            return "内容开关。\nFeature toggles for the backported content.";
        }
        if (CATEGORY_GAMEPLAY.equals(category)) {
            return "通用玩法规则。\nGeneral gameplay rules.";
        }
        if (CATEGORY_WORLDGEN.equals(category)) {
            return "世界生成设置。\nWorld-generation settings.";
        }
        if (CATEGORY_GROWTH.equals(category)) {
            return "生长设置。\nGrowth settings.";
        }
        if (CATEGORY_PARTICLES.equals(category)) {
            return "粒子视觉设置，仅影响客户端显示。\nParticle visual settings; these affect client-side rendering only.";
        }
        if (CATEGORY_DEBUG.equals(category)) {
            return "诊断日志设置。\nDiagnostic logging settings.";
        }
        if (CATEGORY_INTERNAL.equals(category)) {
            return "内部设置，请勿手动修改。\nInternal settings; do not edit manually.";
        }
        if (CATEGORY_COMPATIBILITY.equals(category)) {
            return "模组联动配方设置。\nCross-mod recipe compatibility settings.";
        }
        if (CATEGORY_COMMANDS.equals(category)) {
            return "函数与命令权限设置。\nFunction and command permission settings.";
        }
        return "配置分类：" + humanizeKey(category) + "。\nConfiguration category: "
            + humanizeKey(category) + ".";
    }

    public static String bilingualPropertyComment(String comment, String category, String key) {
        String primary = comment == null ? "" : comment;
        int marker = primary.indexOf("\n[English] ");
        if (marker >= 0) {
            primary = primary.substring(0, marker);
        }
        if (FFDConfiguration.AUTO_COMPATIBILITY.equals(category) && FFDConfiguration.AUTO_COMPATIBILITY_RULES.equals(key)) {
            primary = AUTO_COMPATIBILITY_COMMENT;
        }
        if (primary.isEmpty()) {
            primary = "配置项：" + key + "。";
        }
        return primary + "\n[English] " + englishDescription(category, key);
    }

    public static String englishDescription(String category, String key) {
        if ("modernGoldenAppleRarity".equals(key)) {
            return "Use the modern rarity for golden apples and enchanted golden apples. Restart required.";
        }
        if ("crossbowLoadOnRelease".equals(key)) {
            return "Crossbow loading timing. False (default) loads as soon as the crossbow is fully drawn while held. True loads on release after a full draw. Restart required.";
        }
        if ("soulFireMode".equals(key)) {
            return "Feature mode for soul fire, soul soil, soul torches and soul lanterns. Defaults to AUTO. Restart required.";
        }
        if ("soulCampfireMode".equals(key)) {
            return "Feature mode for soul campfires. Defaults to AUTO. Restart required.";
        }
        if ("scheduledFunctionPermissionLevel".equals(key)) {
            return "Maximum command permission level available to functions, including vanilla game-loop functions and functions scheduled by this mod's /schedule command. Defaults to 2; valid range is 0-4. Restart required.";
        }
        if ("smokerMode".equals(key)) {
            return "Feature mode for smokers. Defaults to AUTO; yields to a supported external smoker provider. Restart required.";
        }
        if ("campfireMode".equals(key)) {
            return "Feature mode for campfires. Defaults to AUTO; yields to a supported external campfire provider. Restart required.";
        }
        if ("blastFurnaceMode".equals(key)) {
            return "Feature mode for blast furnaces. Defaults to AUTO; yields to a supported external blast furnace provider. Restart required.";
        }
        if ("composterMode".equals(key)) {
            return "Feature mode for composters. Defaults to AUTO; yields to a supported external composter provider. Restart required.";
        }
        if ("barrelMode".equals(key)) {
            return "Feature mode for barrels. Defaults to AUTO; yields to a supported external barrel provider. Restart required.";
        }
        if ("stonecutterMode".equals(key)) {
            return "Feature mode for the stonecutter. Defaults to AUTO; yields to a supported external stonecutter provider. Restart required.";
        }
        if ("loomMode".equals(key)) {
            return "Feature mode for the loom and banner patterns. Defaults to AUTO; yields to a supported external loom provider. Restart required.";
        }
        if ("lecternMode".equals(key)) {
            return "Feature mode for the lectern. Defaults to AUTO; yields to a supported external provider. Restart required.";
        }
        if ("fletchingTableMode".equals(key)) {
            return "Feature mode for the fletching table. Defaults to AUTO; yields to a supported external provider. Restart required.";
        }
        if ("smithingTableMode".equals(key)) {
            return "Feature mode for the smithing table. Defaults to AUTO; yields to a supported external provider. Restart required.";
        }
        if ("bellMode".equals(key)) {
            return "Feature mode for bells. Defaults to AUTO; yields to a supported external provider. Restart required.";
        }
        if ("bellRaidHighlightRange".equals(key)) {
            return "Range in blocks in which ringing a bell highlights raiders. Defaults to 48. Restart required.";
        }
        if ("catMode".equals(key)) {
            return "Feature mode for cats. Defaults to AUTO; yields to Future MC when it provides cats. Restart required.";
        }
        if ("foxMode".equals(key)) {
            return "Feature mode for foxes. Defaults to AUTO; yields to Future MC when it provides foxes. Restart required.";
        }
        if ("pandaMode".equals(key)) {
            return "Feature mode for pandas. Defaults to AUTO; yields to Future MC when it provides pandas. Restart required.";
        }
        if ("pillagerMode".equals(key)) {
            return "Feature mode for pillagers. Defaults to AUTO; yields to Future MC when it provides pillagers. Requires the local crossbow feature. Restart required.";
        }
        if ("ravagerMode".equals(key)) {
            return "Feature mode for ravagers. Defaults to AUTO; yields to Future MC when it provides ravagers. Restart required.";
        }
        if ("wanderingTraderMode".equals(key)) {
            return "Feature mode for wandering traders and trader llamas. Defaults to AUTO. Natural spawning follows doTraderSpawning. Restart required.";
        }
        if ("wanderingTraderCheckInterval".equals(key)) {
            return "Interval between wandering trader spawn checks in ticks. Defaults to 1200. Restart required.";
        }
        if ("wanderingTraderSpawnInterval".equals(key)) {
            return "Interval between wandering trader spawn attempts in ticks. Defaults to 24000. Restart required.";
        }
        if ("wanderingTraderInitialChance".equals(key)) {
            return "Initial wandering trader spawn chance as a percentage. Defaults to 25. Restart required.";
        }
        if ("wanderingTraderChanceStep".equals(key)) {
            return "Percentage added to the wandering trader spawn chance after an unsuccessful attempt. Defaults to 25. Restart required.";
        }
        if ("wanderingTraderMaximumChance".equals(key)) {
            return "Maximum wandering trader spawn chance as a percentage. Defaults to 75. Restart required.";
        }
        if ("wanderingTraderPositionChance".equals(key)) {
            return "Chance of accepting one wandering trader spawn position as a percentage. Defaults to 10. Restart required.";
        }
        if ("wanderingTraderSpawnRadius".equals(key)) {
            return "Wandering trader spawn radius around the reference point in blocks. Defaults to 48. Restart required.";
        }
        if ("wanderingTraderMeetingPointRange".equals(key)) {
            return "Range in which bells are searched for the wandering trader reference point in blocks. Defaults to 48. Restart required.";
        }
        if ("wanderingTraderSpawnAttempts".equals(key)) {
            return "Number of positions checked during one wandering trader spawn attempt. Defaults to 10. Restart required.";
        }
        if ("wanderingTraderDespawnDelay".equals(key)) {
            return "Wandering trader lifetime in ticks. Defaults to 48000. Restart required.";
        }
        if ("wanderingTraderLlamaCount".equals(key)) {
            return "Number of trader llamas spawned with each wandering trader. Defaults to 2. Restart required.";
        }
        if ("wanderingTraderLlamaRadius".equals(key)) {
            return "Trader llama spawn radius around the wandering trader in blocks. Defaults to 4. Restart required.";
        }
        if ("leatherHorseArmorMode".equals(key)) {
            return "Feature mode for dyeable leather horse armor. Defaults to AUTO. Restart required.";
        }
        if ("stoneDecorMode".equals(key)) {
            return "Feature mode for smooth stone blocks and additional stone stairs, slabs and walls. Defaults to AUTO; yields to supported external providers per content. Restart required.";
        }
        if ("quartzBricksMode".equals(key)) {
            return "Feature mode for quartz bricks. Defaults to AUTO; yields to Unseens Nether Backport or Netherized when either provides the block. Restart required.";
        }
        if ("basaltMode".equals(key)) return "Basalt and polished basalt content mode.";
        if ("netherGoldOreMode".equals(key)) return "Nether gold ore content mode.";
        if ("soulSpeedMode".equals(key)) return "Soul Speed enchantment mode.";
        if ("piglinMode".equals(key)) return "Piglin content mode.";
        if ("piglinBruteMode".equals(key)) return "Piglin brute content mode.";
        if ("zombifiedPiglinMode".equals(key)) return "Zombified piglin models and sounds mode.";
        if ("striderMode".equals(key)) {
            return "Strider and warped fungus on a stick content mode.";
        }
        if ("hoglinMode".equals(key)) {
            return "Feature mode for hoglins. Options: ENABLED, DISABLED, AUTO. AUTO uses supported external providers. Restart required.";
        }
        if ("zoglinMode".equals(key)) {
            return "Feature mode for zoglins. Options: ENABLED, DISABLED, AUTO. AUTO uses supported external providers. Restart required.";
        }
        if ("cryingObsidianMode".equals(key)) {
            return "Feature mode for crying obsidian. Defaults to AUTO; yields to Future MC or Netherized when either provides the block. Restart required.";
        }
        if ("suspiciousStewMode".equals(key)) {
            return "Feature mode for suspicious stew. Defaults to AUTO; yields to a supported external provider. Restart required.";
        }
        if ("scaffoldingMode".equals(key)) {
            return "Feature mode for scaffolding. Defaults to AUTO; yields to a supported external provider. Restart required.";
        }
        if ("bambooMode".equals(key)) {
            return "Feature mode for bamboo plants, shoots and potted bamboo. Defaults to AUTO; yields to supported external providers per content. Restart required.";
        }
        if ("lanternMode".equals(key)) {
            return "Feature mode for lanterns. Defaults to AUTO. ENABLED uses this mod's lantern; DISABLED turns it off; AUTO yields to a supported external lantern provider. Restart required.";
        }
        if ("flowersMode".equals(key)) {
            return "Feature mode for cornflowers, lilies of the valley, wither roses and their potted variants. Defaults to AUTO; yields to supported external providers per content. Restart required.";
        }
        if (FFDConfiguration.AUTO_COMPATIBILITY.equals(category) && FFDConfiguration.AUTO_COMPATIBILITY_RULES.equals(key)) {
            return "Use one content_path@mod_id pair per line. The list determines which providers AUTO may yield to for each content entry. Changes take effect after restarting the game or server.";
        }
        if ("signTextMode".equals(key)) {
            return "Enables or disables sign text dyeing and glowing. Options: ENABLED and DISABLED. Defaults to ENABLED. Restart required.";
        }
        if ("rawOreMaterialToggles".equals(key)) {
            return "Per-material raw-ore toggles in material=true or material=false form. Each entry controls that raw material, its storage block, ore-drop replacement, and compatibility recipes. Missing materials default to true. Restart required.";
        }
        if ("deepslateCompatToggles".equals(key)) {
            return "Per-source deep-ore compatibility toggles in modid:material=true or modid:material=false form. Sources for the same material share one deep-ore object. Missing entries default to true for the built-in compatibility list. Restart required.";
        }
        if ("deepslateCompatGenerationToggles".equals(key)) {
            return "Per-source deep-ore generation settings. Use modid:material=count,size or modid:material=count,size,minY,maxY,uniform|trapezoid,discardChance[,plateau]. Sources for the same material place into one shared deep-ore object. Plateau is optional and only affects trapezoid distributions. Missing entries use the built-in defaults. Restart required.";
        }
        if ("lightBlockMode".equals(key)) {
            return "Feature mode for the invisible administrator light block. ENABLED uses this mod's implementation; DISABLED turns it off; AUTO is enabled unless a compatible provider is added.";
        }
        if ("waterloggingMode".equals(key)) {
            return "Feature mode for universal waterlogging. Defaults to AUTO. ENABLED uses this mod's system; DISABLED turns it off; AUTO yields to Fluidlogged API when it is installed. Restart required.";
        }
        if ("fluidloggingScope".equals(key)) {
            return "Fluid scope for fluidlogged blocks. WATER accepts only water; ALL_FLUIDS accepts every placeable fluid; WHITELIST accepts only entries in fluidloggingFluidList; BLACKLIST accepts every placeable fluid except listed entries. Defaults to WATER. Restart required.";
        }
        if ("fluidloggingFluidList".equals(key)) {
            return "Fluid whitelist or blacklist used by fluidloggingScope. Enter one Forge fluid registry name per line, such as water or lava; a full fluid-block registry name such as minecraft:lava is also accepted. Restart required.";
        }
        if ("waterloggingAdditionalBlocks".equals(key)) {
            return "Additional fluidloggable block registry names. Empty by default; built-in support follows the corresponding Java 26.3 blocks. Confirmed legacy-world migrations add only the required blocks.";
        }
        if ("aquaAcrobaticsMode".equals(key)) {
            return "Aqua Acrobatics compatibility mode. Defaults to AUTO. ENABLED and AUTO yield to Aqua Acrobatics when it is detected; DISABLED keeps Farmer's Future Delight swimming and water rendering active. Restart required.";
        }
        if ("conduitFrameBlocks".equals(key)) {
            return "Conduit frame block list. Use namespace:block or namespace:block:metadata; omitting metadata accepts every variant of that block. The default list includes all prismarine variants and sea lanterns. Restart required.";
        }
        if ("commandCompletionMode".equals(key)) {
            return "Feature mode for the high-version-style command completion screen. ENABLED uses this mod's screen; DISABLED turns it off; AUTO yields to Cleanroom Loader when it is detected. When Salutation is installed, both ENABLED and AUTO yield to it to prevent chat-screen conflicts. Restart required.";
        }
        if ("gameModeSwitcherMode".equals(key)) {
            return "F3+F4 game mode switcher. ENABLED uses this mod's screen; DISABLED turns it off; AUTO yields when Future MC is installed. Defaults to AUTO. Client-side only. Restart required.";
        }
        if (CATEGORY_FEATURES.equals(category)) {
            String featureName = "strippedWoodMode".equals(key)
                ? "vanilla bark wood, stripped logs, stripped wood and overworld wood decorations"
                : humanizeKey(key.replace("Mode", ""));
            return "Feature mode for " + featureName
                + ". Defaults to " + defaultFeatureMode(key).name()
                + ". ENABLED uses this mod's implementation; DISABLED turns it off; AUTO resolves each compatible content unit independently and fills only missing units locally.";
        }
        if ("sporeBlossomParticlesEnabled".equals(key)) {
            return "Enable falling spore particles from spore blossoms. Disabled by default.";
        }
        if ("logAutoCompatibilityDecisions".equals(key)) {
            return "Log each AUTO compatibility content and world-generation decision. Disabled by default; enable only when diagnosing compatibility issues.";
        }
        if ("sporeBlossomParticleFrequency".equals(key)) {
            return "Emission frequency denominator per random display tick. 1 emits every display tick; larger values reduce the frequency.";
        }
        if ("sporeBlossomParticleDensity".equals(key)) {
            return "Number of falling spore particles emitted per burst. The default of 15 matches one primary particle plus fourteen ambient particles.";
        }
        if ("phantomSpawnMinIntervalSeconds".equals(key)) {
            return "Minimum delay in seconds between phantom spawn checks. The 26.3 default is 60 seconds.";
        }
        if ("phantomSpawnMaxIntervalSeconds".equals(key)) {
            return "Maximum delay in seconds between phantom spawn checks. The 26.3 default is 119 seconds.";
        }
        if ("phantomInsomniaThresholdTicks".equals(key)) {
            return "Time without rest before phantoms begin to gain a spawn chance, in ticks. The 26.3 default is 72000 ticks.";
        }
        if ("hostileMobsRequireZeroBlockLight".equals(key)) {
            return "Require block light level 0 for natural hostile mob spawning in every world type. Mob spawners are not affected.";
        }
        if ("cloudHeightMode".equals(key)) {
            return "Scope for the modern cloud height. DISABLED keeps the original height; CAVES_CLIFFS_ONLY changes only Caves & Cliffs worlds; ALL_WORLDS changes every world type.";
        }
        if ("modernClouds".equals(key)) {
            return "Use modern clouds. Cloud mode and height are controlled by the existing cloud settings and cloudHeightMode. Client-side only.";
        }
        if ("endFlashes".equals(key)) {
            return "Enable End sky flashes, short-lived lighting and rumbles. Client-side only. Rejoin the world to apply.";
        }
        if ("cloudRenderDistance".equals(key)) {
            return "Render distance for modern clouds, in chunks. Client-side only.";
        }
        if ("smoothBiomeSkyColors".equals(key)) {
            return "Smoothly blend sky colors across biome borders. When disabled, use the sky color of the biome at the player's position. Client-side display only.";
        }
        if ("modernSkyOcclusion".equals(key)) {
            return "Use modern fog-colored sky occlusion in the Overworld. Client-side only. Restart required.";
        }
        if ("modernUnderwaterFog".equals(key)) {
            return "Use modern underwater fog colors and gradually improving underwater visibility. Independent of the water texture and tint mode. Defaults to enabled, including after upgrading an older config. Client-side display only.";
        }
        if ("modernRenderDistanceFog".equals(key)) {
            return "Use modern cylindrical render-distance fog. Client-side only.";
        }
        if ("modernAtmosphericFog".equals(key)) {
            return "Use modern atmospheric fog that varies with the weather. Client-side only.";
        }
        if ("smoothBiomeFog".equals(key)) {
            return "Blend fog across biome borders. Client-side only.";
        }
        if ("improvedSkyFog".equals(key)) {
            return "Blend the sky background into terrain fog at the edge of visibility. Client-side only.";
        }
        if ("improvedTransparency".equals(key)) {
            return "Use improved transparency (experimental option). Enables the F3 + X shortcut. Client-side only.";
        }
        if ("creativeInventoryMode".equals(key)) {
            return "Creative inventory categories. MOD_TAB uses the Farmer's Future Delight tab; CLASSIC places items in the classic vanilla categories; MODERN uses modern categories and ordering. Special content appears in the Farmer's Future Delight tab. Restart required.";
        }
        if ("waterVisualMode".equals(key)) {
            return "Water visual mode. MODERN uses 1.13-style grayscale water textures and biome tinting; LEGACY preserves 1.12.2 water textures and tinting. Underwater fog is controlled separately by modernUnderwaterFog. Client-side only. Restart required.";
        }
        if ("modernWorldLoadingScreen".equals(key)) {
            return "Use the modern-style loading screen while creating or entering a world.";
        }
        if ("modernMenuVisuals".equals(key)) {
            return "Use modern menu backgrounds, layouts, and dimension transitions. Restart required.";
        }
        if ("modernCreateWorldScreen".equals(key)) {
            return "Use the modern Create World screen and game rule editor. Restart required.";
        }
        if ("cookingRecipeBook".equals(key)) {
            return "Show the recipe book and recipe unlock notifications for blast furnaces and smokers. Restart required.";
        }
        if ("modernVillagerSystem".equals(key)) {
            return "Use the modern villager profession system, where professions follow workstation binding and changes; when disabled, villagers keep the profession assigned at birth. Restart required.";
        }
        if ("mainMenuBackgroundBlur".equals(key)) {
            return "Whether to blur the main menu panorama background.";
        }
        if ("menuPanorama".equals(key)) {
            return "Panorama for the title screen, menu screens, and loading screens. RESOURCE_PACK follows the active resource pack. Choose a release version from 1.12.2 through 26.4 to use its panorama from the FFD Additional Resource Pack.";
        }
        if ("modernBabyModels".equals(key)) {
            return "Whether to use modern baby mob models.";
        }
        if ("modernLeashRendering".equals(key)) {
            return "Whether to use modern lead attachment points.";
        }
        if ("modernBedSpawn".equals(key)) {
            return "Set the respawn point by using a bed during daytime or with monsters nearby.";
        }
        if ("legacyDyeCompatibility".equals(key)) {
            return "Allow bone meal, ink sacs, lapis lazuli, and cocoa beans to act as white, black, blue, and brown dyes.";
        }
        if ("cavesAndCliffsBackgroundMusic".equals(key)) {
            return "Add the eight Minecraft 1.18 background tracks to the survival and main-menu music pools in every world type.";
        }
        if ("shovelCreatesDirtPath".equals(key)) {
            return "Allow shovels to turn dirt, coarse dirt, podzol, and mycelium into dirt paths.";
        }
        if ("shearsStopPlantGrowth".equals(key)) {
            return "Allow shears to set kelp, cave vines, weeping vines, and twisting vines to their maximum growth age.";
        }
        if ("modernSaddleCrafting".equals(key)) {
            return "Enable saddle crafting and replace saddles with 1–5 leather in the corresponding structure chests. Restart required.";
        }
        if ("playerLocatorBar".equals(key)) {
            return "Enable the player locator bar in multiplayer.";
        }
        if ("berryHarvestToInventory".equals(key)) {
            return "Place harvested sweet berries and glow berries into the player's inventory. Excess items drop near the player.";
        }
        if ("oresDropRawMaterials".equals(key)) {
            return "Make recognized ores drop their matching raw materials with Fortune support in every world type; Silk Touch and auto-smelted outputs remain unchanged.";
        }
        if ("rawOreDropAmount".equals(key)) {
            return "Base raw-material drop amount for every supported ore except copper. The Raw Ore 1.5.4 default is 1.";
        }
        if ("denseRawOreDrop".equals(key)) {
            return "Apply the Dense Metals dense-ore multiplier to raw-material drops. Enabled by default, matching Raw Ore 1.5.4.";
        }
        if ("osvDenseRawOreMultiplier".equals(key)) {
            return "Raw-material drop multiplier for Ore Stone Variants (osv) dense ores. The default is 2.";
        }
        if ("furnaceOutputAmount".equals(key)) {
            return "Ingot output amount when a raw ore is smelted in a furnace. The Raw Ore 1.5.4 default is 1.";
        }
        if ("rawBlockSmelt".equals(key)) {
            return "Allow raw ore blocks to be smelted directly into matching metal blocks. Disabled by default, matching Raw Ore 1.5.4.";
        }
        if ("maceratorRawOutputAmount".equals(key)) {
            return "IndustrialCraft 2 Macerator raw-ore output amount. The Raw Ore 1.5.4 default is 2.";
        }
        if ("ic2BlastFurnaceSteelOutputAmount".equals(key)) {
            return "IndustrialCraft 2 Blast Furnace steel output for raw iron. The Raw Ore 1.5.4 default is 1.";
        }
        if ("ic2BlastFurnaceSlagOutputAmount".equals(key)) {
            return "IndustrialCraft 2 Blast Furnace slag output for raw iron. The Raw Ore 1.5.4 default is 1.";
        }
        if ("enrichmentOutputAmount".equals(key)) {
            return "Mekanism Enrichment Chamber raw-ore output amount. The Raw Ore 1.5.4 default is 2.";
        }
        if ("purificationOutputAmount".equals(key)) {
            return "Mekanism Purification Chamber raw-ore output amount. The Raw Ore 1.5.4 default is 3.";
        }
        if ("chemicalInjectionChamberOutputAmount".equals(key)) {
            return "Mekanism Chemical Injection Chamber raw-ore output amount. The Raw Ore 1.5.4 default is 4.";
        }
        if ("chemicalDissolutionChamberMultiple".equals(key)) {
            return "Mekanism Chemical Dissolution Chamber raw-ore processing multiplier. The Raw Ore 1.5.4 default is 1.";
        }
        if ("pulverizerOutputAmount".equals(key)) {
            return "Thermal Expansion Pulverizer raw-ore primary output amount. The Raw Ore 1.5.4 default is 2.";
        }
        if ("pulverizerSecondaryOutputAmount".equals(key)) {
            return "Thermal Expansion Pulverizer raw-ore secondary output amount. The Raw Ore 1.5.4 default is 1.";
        }
        if ("magmaCrucibleOutputMultiple".equals(key)) {
            return "Thermal Expansion Magma Crucible raw-ore fluid output multiplier. The Raw Ore 1.5.4 default is 1.";
        }
        if ("fluidMultiple".equals(key)) {
            return "Tinkers' Construct raw-ore melting fluid output multiplier. The Raw Ore 1.5.4 default is 1.";
        }
        if ("inductionSmelterSandOutputAmount".equals(key)) {
            return "Thermal Expansion Induction Smelter primary output amount when processing raw ore with sand. The Raw Ore 1.5.4 default is 2.";
        }
        if ("inductionSmelterRichSlagOutputAmount".equals(key)) {
            return "Thermal Expansion Induction Smelter primary output amount when processing raw ore with rich slag. The Raw Ore 1.5.4 default is 3.";
        }
        if ("inductionSmelterCinnabarOutputAmount".equals(key)) {
            return "Thermal Expansion Induction Smelter primary output amount when processing raw ore with cinnabar. The Raw Ore 1.5.4 default is 3.";
        }
        if ("metallurgyCrusherOutputAmount".equals(key)) {
            return "Metallurgy 4: Reforged Crusher raw-ore output amount. The Raw Ore 1.5.4 default is 2.";
        }
        if ("galacticraftCompressedOutputAmount".equals(key)) {
            return "Galacticraft Compressor compressed-material output amount. The Raw Ore 1.5.4 default is 1.";
        }
        if ("galacticraftPlateOutputAmount".equals(key)) {
            return "Galacticraft Compressor IndustrialCraft 2 plate output amount. The Raw Ore 1.5.4 default is 1.";
        }
        if ("galaxySpaceModernStorageModuleOutputAmount".equals(key)) {
            return "Galaxy Space modern storage module recipe output amount. The Raw Ore 1.5.4 default is 1.";
        }
        if ("rollingMachinePlateOutputAmount".equals(key)) {
            return "Advanced Rocketry Rolling Machine plate output amount. The Raw Ore 1.5.4 default is 1.";
        }
        if ("smallPlatePressOutputAmount".equals(key)) {
            return "Advanced Rocketry Small Plate Press plate output amount. The Raw Ore 1.5.4 default is 4.";
        }
        if ("latheRodOutputAmount".equals(key)) {
            return "Advanced Rocketry Lathe rod output amount. The Raw Ore 1.5.4 default is 2.";
        }
        if ("arcFurnaceTitaniumIridiumOutputAmount".equals(key)) {
            return "Advanced Rocketry Electric Arc Furnace titanium-iridium alloy output amount. The Raw Ore 1.5.4 default is 2.";
        }
        if ("arcFurnaceTitaniumAluminideOutputAmount".equals(key)) {
            return "Advanced Rocketry Electric Arc Furnace titanium-aluminide alloy output amount. The Raw Ore 1.5.4 default is 3.";
        }
        if ("techgunsYellowcakeOutputAmount".equals(key)) {
            return "Techguns Chemical Lab yellowcake output amount for the raw uranium recipe. The Raw Ore 1.5.4 default is 3.";
        }
        if ("techgunsTitaniumOreOutputAmount".equals(key)) {
            return "Techguns Reaction Chamber titanium ore output amount for the raw titanium recipe. The Raw Ore 1.5.4 default is 2.";
        }
        if ("techgunsRawIronOutputAmount".equals(key)) {
            return "Techguns Reaction Chamber raw iron byproduct amount for the raw titanium recipe. The Raw Ore 1.5.4 default is 1.";
        }
        if ("techgunsChemicalLabAcidAmount".equals(key)) {
            return "Techguns Chemical Lab acid input for the raw uranium recipe, in mB. The Raw Ore 1.5.4 default is 250.";
        }
        if ("techgunsReactionChamberAcidAmount".equals(key)) {
            return "Techguns Reaction Chamber acid input for the raw titanium recipe, in mB. The Raw Ore 1.5.4 default is 100.";
        }
        if ("cropariaRefinedOutputAmount".equals(key)) {
            return "Croparia fruit recipe refined-material output amount. The Raw Ore 1.5.4 default is 2.";
        }
        if ("mysticalAgricultureRefinedOutputAmount".equals(key)) {
            return "Mystical Agriculture essence recipe refined-material output amount. The Raw Ore 1.5.4 default is 4.";
        }
        if ("modernCauldronFeatures".equals(key)) {
            return "Enable lava and powder snow cauldrons, pointed dripstone filling, and precipitation accumulation in every world type.";
        }
        if ("modernFossilRarity".equals(key)) {
            return "Chunk trigger denominator for lower fossils in ffd_cac. The 26.3 default is 64.";
        }
        if ("modernVillageGeneration".equals(key)) {
            return "Whether to use modern village layouts. Turning it off uses the 1.12.2 or another mod's village generator in new chunks. Restart required.";
        }
        if ("modernVillageSpacing".equals(key)) {
            return "Village random-spread spacing in chunks for ffd_cac. The 26.3 default is 34; separation remains 8.";
        }
        if ("cavesAndCliffsAdditionalBiomeCandidates".equals(key)) {
            return "Registry names of additional Overworld biomes allowed in the ffd_cac candidate pool. Use this only for biomes that are not registered with Forge's Overworld biome lists.";
        }
        if ("enchantingTableEmitsLight".equals(key)) {
            return "Make enchanting tables emit modern light level 7 in every world type.";
        }
        if ("pistonBreakParticles".equals(key)) {
            return "Show the destroyed block's break particles when a piston destroys a block in every world type.";
        }
        if ("infestedBlocksHalfBreakTime".equals(key)) {
            return "Give infested blocks half the breaking time of their corresponding ordinary host blocks in every world type.";
        }
        if ("shulkerDuplication".equals(key)) {
            return "Allow shulkers hit by shulker bullets to duplicate using the modern nearby-shulker chance in every world type.";
        }
        if ("experienceOrbMerging".equals(key)) {
            return "Merge nearby experience orbs with the same value without losing experience, and pick up merged units one at a time.";
        }
        if ("villagerWorkstationLossParticles".equals(key)) {
            return "Show angry particles when villagers lose their workstation.";
        }
        if ("illagersIgnoreBabyVillagers".equals(key)) {
            return "Whether illagers skip baby villagers when choosing attack targets in every world type.";
        }
        if ("legacyCherryGroveGeneration".equals(key)) {
            return "Generate cherry groves in suitable highlands in non-Caves & Cliffs Overworlds. Restart required.";
        }
        if ("legacyMangroveSwampGeneration".equals(key)) {
            return "Generate mangrove swamps in warm swampland in standard Overworlds. Restart required.";
        }
        if ("legacyTrailRuinsGeneration".equals(key)) {
            return "Generate trail ruins in eligible biomes in standard Overworlds. Restart required.";
        }
        if ("extendedTrialChambersGeneration".equals(key)) {
            return "Generate trial chambers in the Caves & Cliffs Overworld. Restart required.";
        }
        if ("deepCavesTrialChambersGeneration".equals(key)) {
            return "Generate trial chambers in the Deep Caves dimension. Restart required.";
        }
        if ("legacyTrialChambersGeneration".equals(key)) {
            return "Generate trial chambers in standard Overworlds. Restart required.";
        }
        if ("beeNestAllowedLeaves".equals(key)) {
            return "Leaves that can generate natural bee nests. Supports modid:block, modid:block@metadata, and modid:block[property=value,property=value]. Restart required.";
        }
        if ("beeAdditionalPollinationTargets".equals(key)) {
            return "Additional blocks or block states that bees can pollinate. Supported formats: modid:block, modid:block@metadata, and modid:block[property=value,property=value].";
        }
        if ("powderSnowMobTransformations".equals(key)) {
            return "Powder-snow entity transformation rules. Use source entity registry name;target entity registry name. By default, skeletons become strays, zombies become frostbites, and husks and drowned become zombies.";
        }
        if ("powderSnowMobImmunities".equals(key)) {
            return "Entity registry names that are immune to powder-snow freezing. Spectators and entities wearing leather armor remain handled separately.";
        }
        if ("powderSnowAdditionalDamage".equals(key)) {
            return "Entity registry name;damage rules for extra damage after an entity is fully frozen in powder snow. For example minecraft:blaze;5.0.";
        }
        if ("powderSnowWalkableBoots".equals(key)) {
            return "Item registry names for boots that let their wearer walk on powder snow without sinking. Leather boots always work.";
        }
        if ("powderSnowWalkableMobs".equals(key)) {
            return "Entity registry names that can walk on powder snow without sinking. Defaults to rabbits, endermites, and silverfish; boot-based walking and freezing immunity remain independent.";
        }
        if ("powderSnowFreezingArmor".equals(key)) {
            return "Item registry names for armor that prevents powder-snow freezing. One matching item in any armor slot is enough; vanilla leather armor always works. For example twilightforest:yeti_chestplate.";
        }
        if ("turtleEggDestroyingMobs".equals(key)) {
            return "Entity registry names that actively seek and trample turtle eggs. Defaults to zombies, husks, zombie villagers, drowned, and zombified piglins. Controlled by mobGriefing.";
        }
        if ("turtleBabyPredatorMobs".equals(key)) {
            return "Entity registry names that actively attack baby turtles outside water. Defaults to zombies, husks, and zombie villagers; invalid IDs and entities without supported AI are ignored safely.";
        }
        if ("waterSinkingMobs".equals(key)) {
            return "Entity registry names that cannot actively swim and only sink in water. Defaults to the zombie and skeleton variants present in 1.12.2 that sink in 26.3; invalid IDs have no effect.";
        }
        if ("waterSinkingItems".equals(key)) {
            return "Items that do not receive FFD water buoyancy and sink with normal gravity. Use one item registry name or item registry name:metadata per line; omitting metadata accepts every variant. An empty list keeps buoyancy for all items; invalid IDs have no effect. Restart required.";
        }
        if ("waterDrowningImmuneMobs".equals(key)) {
            return "Entity registry names that do not lose air or drown in water, independently of the sinking list. Defaults to 26.3 undead types present in 1.12.2 and the Frostbite; innate underwater breathing, lava damage, and in-wall suffocation are unchanged.";
        }
        if ("drownedTransformationMobs".equals(key)) {
            return "Submerged entity transformation rules, one source entity registry name;target entity registry name per line. Defaults to minecraft:zombie;farmers_future_delight:drowned and farmers_future_delight:frostbite;minecraft:zombie. Legacy source-only entries receive the drowned target automatically. Each step in a chain requires a new submersion countdown; cyclic rules are ignored.";
        }
        if ("impalingDamageMobs".equals(key)) {
            return "Entity registry names that receive extra Impaling damage. Each enchantment level adds 2.5 damage by default.";
        }
        if ("suspiciousStewIngredients".equals(key)) {
            return "Suspicious stew ingredient rules: item registry name;metadata;potion effect registry name;duration in ticks. 20 ticks = 1 second; instant effects also require a positive duration. Use * for all metadata; exact metadata takes priority. Rules apply to crafting and feeding brown mooshrooms. Remove entries to disable ingredients; an empty list disables all ingredients. Modded items and effects are supported; local FFD ingredients follow effective compatibility replacements. Invalid or duplicate entries are logged and skipped. Restart the game after changes.";
        }
        if ("chiseledBookshelfBooks".equals(key)) {
            return "Items accepted by chiseled bookshelves. Enter one full item registry ID per line in namespace:path format. Each ID matches all variants of the item. An empty list disables new insertions and stored books remain retrievable. Use the same list on the client and server in multiplayer. Restart after changes.";
        }
        if ("goatScreamingChance".equals(key)) {
            return "Base chance for a spawned or bred goat to be a screaming goat. The 26.3 default is 0.02.";
        }
        if ("goatSingleHornChance".equals(key)) {
            return "Chance for a newly spawned adult goat to be missing one random horn. The 26.3 default is 0.1.";
        }
        if ("goatLongJumpCooldownMinTicks".equals(key)) {
            return "Minimum delay between goat long jumps, in ticks. The 26.3 default is 600.";
        }
        if ("goatLongJumpCooldownMaxTicks".equals(key)) {
            return "Maximum delay between goat long jumps, in ticks. The 26.3 default is 1200.";
        }
        if ("goatLongJumpHorizontalRange".equals(key)) {
            return "Maximum horizontal search range for goat long-jump landing positions. The 26.3 default is 5 blocks.";
        }
        if ("goatLongJumpVerticalRange".equals(key)) {
            return "Maximum vertical search range for goat long-jump landing positions. The 26.3 default is 5 blocks.";
        }
        if ("goatLongJumpPrepareTicks".equals(key)) {
            return "Preparation time after a goat selects a long-jump landing position, in ticks. The 26.3 default is 40.";
        }
        if ("goatLongJumpVelocityMultiplier".equals(key)) {
            return "Maximum long-jump launch velocity multiplier relative to the base jump strength. The 26.3 default is 3.5714288.";
        }
        if ("goatRamCooldownMinTicks".equals(key)) {
            return "Minimum delay between rams for a regular goat, in ticks. The 26.3 default is 600.";
        }
        if ("goatRamCooldownMaxTicks".equals(key)) {
            return "Maximum delay between rams for a regular goat, in ticks. The 26.3 default is 6000.";
        }
        if ("screamingGoatRamCooldownMinTicks".equals(key)) {
            return "Minimum delay between rams for a screaming goat, in ticks. The 26.3 default is 100.";
        }
        if ("screamingGoatRamCooldownMaxTicks".equals(key)) {
            return "Maximum delay between rams for a screaming goat, in ticks. The 26.3 default is 300.";
        }
        if ("goatRamPrepareTicks".equals(key)) {
            return "Time a goat lowers its head at the starting position before ramming, in ticks. The 26.3 default is 20.";
        }
        if ("goatRamMinDistance".equals(key)) {
            return "Minimum distance between a goat's ram starting position and its target. The 26.3 default is 4 blocks.";
        }
        if ("goatRamMaxDistance".equals(key)) {
            return "Maximum distance between a goat's ram starting position and its target. The 26.3 default is 7 blocks.";
        }
        if ("goatRamSpeedMultiplier".equals(key)) {
            return "Movement-speed multiplier used during the active ram. The 26.3 default is 3.0.";
        }
        if ("goatAdultRamKnockback".equals(key)) {
            return "Base knockback force applied by an adult goat's ram. The 26.3 default is 2.5.";
        }
        if ("goatBabyRamKnockback".equals(key)) {
            return "Base knockback force applied by a baby goat's ram. The 26.3 default is 1.0.";
        }
        if ("goatSpawnWeight".equals(key)) {
            return "Goat spawn weight in modern mountain biomes. The 26.3 default is 5.";
        }
        if ("dolphinSpawnWeight".equals(key)) {
            return "Dolphin spawn weight in neutral oceans. Warm and lukewarm oceans use twice this weight. The 1.13.2 default is 1.";
        }
        if ("dolphinMinGroupSize".equals(key)) {
            return "Minimum number of dolphins in a natural spawn group. The 1.13.2 default is 1.";
        }
        if ("dolphinMaxGroupSize".equals(key)) {
            return "Maximum number of dolphins in a natural spawn group. The 1.13.2 default is 2.";
        }
        if ("drownedOceanSpawnWeight".equals(key)) {
            return "Drowned spawn-list weight in ocean biomes. The 26.3 default is 5.";
        }
        if ("drownedRiverSpawnWeight".equals(key)) {
            return "Drowned spawn-list weight in ordinary river biomes. The 26.3 default is 100.";
        }
        if ("drownedFrozenRiverSpawnWeight".equals(key)) {
            return "Drowned spawn-list weight in frozen river biomes. The 26.3 default is 1.";
        }
        if ("drownedDripstoneCaveSpawnWeight".equals(key)) {
            return "Local drowned spawn-list weight in dripstone caves. The 26.3 default is 95.";
        }
        if ("goatMinGroupSize".equals(key)) {
            return "Minimum number of goats in a natural spawn group. The 26.3 default is 1.";
        }
        if ("goatMaxGroupSize".equals(key)) {
            return "Maximum number of goats in a natural spawn group. The 26.3 default is 3.";
        }
        if ("dripstoneGrowthChance".equals(key)) {
            return "Chance per random tick for pointed dripstone to attempt natural growth. The 26.3 default is 0.011377778.";
        }
        if ("dripstoneWaterTransferChance".equals(key)) {
            return "Chance per random tick for a stalactite to schedule water transfer into a cauldron. The 26.3 default is 0.17578125.";
        }
        if ("dripstoneLavaTransferChance".equals(key)) {
            return "Chance per random tick for a stalactite to schedule lava transfer into a cauldron. The 26.3 default is 0.05859375.";
        }
        if ("cauldronRainFillChance".equals(key)) {
            return "Chance per precipitation update for rain to add one water level to a cauldron. The 26.3 default is 0.05.";
        }
        if ("cauldronSnowFillChance".equals(key)) {
            return "Chance per precipitation update for snow to add one powder snow level to a cauldron. The 26.3 default is 0.1.";
        }
        if ("dripstoneLargeMinAttempts".equals(key)) {
            return "Minimum large-dripstone placement attempts per dripstone-cave chunk. The 26.3 default range is 10 to 48.";
        }
        if ("dripstoneLargeMaxAttempts".equals(key)) {
            return "Maximum large-dripstone placement attempts per dripstone-cave chunk. The 26.3 default range is 10 to 48.";
        }
        if ("dripstoneClusterMinAttempts".equals(key)) {
            return "Minimum dripstone-cluster placement attempts per dripstone-cave chunk. The 26.3 default range is 48 to 96.";
        }
        if ("dripstoneClusterMaxAttempts".equals(key)) {
            return "Maximum dripstone-cluster placement attempts per dripstone-cave chunk. The 26.3 default range is 48 to 96.";
        }
        if ("dripstonePointedMinAttempts".equals(key)) {
            return "Minimum scattered pointed-dripstone placement attempts per dripstone-cave chunk. The 26.3 default range is 192 to 256.";
        }
        if ("dripstonePointedMaxAttempts".equals(key)) {
            return "Maximum scattered pointed-dripstone placement attempts per dripstone-cave chunk. The 26.3 default range is 192 to 256.";
        }
        String prefix = CATEGORY_WORLDGEN.equals(category) ? "World-generation setting: "
            : CATEGORY_GROWTH.equals(category) ? "Growth setting: "
            : CATEGORY_PARTICLES.equals(category) ? "Particle setting: "
            : CATEGORY_INTERNAL.equals(category) ? "Internal setting: " : "Configuration setting: ";
        return prefix + humanizeKey(key) + ".";
    }

    public static String humanizeKey(String key) {
        String[] words = key.replaceAll("([a-z])([A-Z])", "$1 $2")
                            .replaceAll("([A-Z])([A-Z][a-z])", "$1 $2").split(" ");
        StringBuilder result = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) {
                continue;
            }
            if (result.length() > 0) {
                result.append(' ');
            }
            result.append(englishWord(word));
        }
        if (result.length() > 0) {
            result.setCharAt(0, Character.toUpperCase(result.charAt(0)));
        }
        return result.toString();
    }

    public static String englishWord(String word) {
        String lower = word.toLowerCase(Locale.ROOT);
        switch (lower) {
            case "min":
                return "minimum";
            case "max":
                return "maximum";
            case "y":
                return "Y";
            case "id":
                return "ID";
            case "gui":
                return "GUI";
            case "worldgen":
                return "world generation";
        }
        return lower;
    }

    public static FeatureMode defaultFeatureMode(String key) {
        switch (key) {
            case "barrelMode":
            case "campfireMode":
            case "soulFireMode":
            case "soulCampfireMode":
            case "smokerMode":
            case "blastFurnaceMode":
            case "composterMode":
            case "stonecutterMode":
            case "grindstoneMode":
            case "cartographyTableMode":
            case "loomMode":
            case "lecternMode":
            case "fletchingTableMode":
            case "smithingTableMode":
            case "bellMode":
            case "bambooMode":
            case "scaffoldingMode":
            case "lanternMode":
            case "flowersMode":
            case "suspiciousStewMode":
            case "stoneDecorMode":
            case "quartzBricksMode":
            case "cryingObsidianMode":
            case "leatherHorseArmorMode":
            case "kelpMode":
            case "seagrassMode":
            case "seaPickleMode":
            case "shipwreckMode":
            case "coralMode":
            case "blueIceMode":
            case "strippedWoodMode":
            case "prismarineDecorMode":
            case "conduitMode":
            case "bubbleColumnMode":
            case "fishMode":
            case "dolphinMode":
            case "drownedMode":
            case "tridentMode":
            case "crossbowMode":
            case "turtleMode":
            case "axolotlMode":
            case "catMode":
            case "foxMode":
            case "allayMode":
            case "pandaMode":
            case "pillagerMode":
            case "ravagerMode":
            case "wanderingTraderMode":
            case "glowSquidMode":
            case "glowItemFrameMode":
            case "waterloggingMode":
            case "aquaAcrobaticsMode":
            case "gameModeSwitcherMode":
                return FeatureMode.AUTO;
            default:
                return FeatureMode.ENABLED;
        }
    }

    public static FeatureMode readMode(Configuration config, String key, String comment) {
        FeatureMode defaultMode = defaultFeatureMode(key);
        String value = config.getString(key, CATEGORY_FEATURES, defaultMode.name(),
            comment + "。默认值为 " + defaultMode.name()
                + "。可选值：ENABLED、DISABLED、AUTO。"
                + ("commandCompletionMode".equals(key) || "gameModeSwitcherMode".equals(key) ? ""
                : "ENABLED 关闭自动避让并使用本模组实现；AUTO 会逐个识别外部内容单元，并仅由本模组补齐缺失内容。"),
            new String[]{"ENABLED", "DISABLED", "AUTO"});
        return isCategoryEnabled(FFDConfiguration.destination(CATEGORY_FEATURES, key))
            ? FeatureMode.parse(value, defaultMode) : FeatureMode.DISABLED;
    }

    public static FeatureMode readNonAvoidingMode(Configuration config, String key, String comment) {
        Property property = config.get(CATEGORY_FEATURES, key, "ENABLED",
            comment + "。默认值为 ENABLED。可选值：ENABLED、DISABLED。");
        property.setValidValues(new String[]{"ENABLED", "DISABLED"});
        FeatureMode mode = FeatureMode.parse(property.getString());
        if (mode == FeatureMode.AUTO) {
            property.set("ENABLED");
        }
        return mode == FeatureMode.DISABLED || !isCategoryEnabled(FFDConfiguration.destination(CATEGORY_FEATURES, key))
            ? FeatureMode.DISABLED : FeatureMode.ENABLED;
    }

    public static boolean isContentEnabled(String id) {
        FFDConfiguration config = configuration;
        return config == null || config.contentEnabled(id);
    }

    public static boolean isChiseledBookshelfBook(ItemStack stack) {
        if (stack.isEmpty()) return false;
        ResourceLocation id = stack.getItem().getRegistryName();
        return id != null && chiseledBookshelfBooks.contains(id.toString());
    }

    public static synchronized void load(File file) {
        generationEpoch++;
        configurationFile = file;
        FFDConfiguration config = new FFDConfiguration(file);
        config.prepare();
        configuration = config;
        migrateSeparateConfigurations(config, file.getParentFile());
        int loadedConfigVersion = config.hasKey(CATEGORY_INTERNAL, "configVersion")
                ? config.get(CATEGORY_INTERNAL, "configVersion", CURRENT_CONFIG_VERSION).getInt()
                : 0;
        Property configVersion = config.get(CATEGORY_INTERNAL, "configVersion", CURRENT_CONFIG_VERSION,
                "内部配置迁移版本，请勿手动修改。")
                .setShowInGui(false);
        sweetBerryMode = readMode(config, "sweetBerryMode", "甜浆果丛内容开关");
        honeyMode = readMode(config, "honeyMode", "蜜蜂与蜂蜜内容开关");
        glowSquidMode = readMode(config, "glowSquidMode", "荧光鱿鱼内容开关");
        glowBerryMode = readMode(config, "glowBerryMode", "发光浆果内容开关");
        mossMode = readMode(config, "mossMode", "苔藓内容开关");
        lushCaveMode = readMode(config, "lushCaveMode", "繁茂洞穴生成开关");
        azaleaMode = readMode(config, "azaleaMode", "杜鹃与杜鹃树内容开关");
        dripleafMode = readMode(config, "dripleafMode", "垂滴叶内容开关");
        rootedDirtMode = readMode(config, "rootedDirtMode", "缠根泥土内容开关");
        hangingRootsMode = readMode(config, "hangingRootsMode", "垂根内容开关");
        sporeBlossomMode = readMode(config, "sporeBlossomMode", "孢子花内容开关");
        sporeBlossomParticlesEnabled = config.getBoolean("sporeBlossomParticlesEnabled", CATEGORY_PARTICLES,
                false, "是否让孢子花产生下落孢子粒子。默认关闭。");
        sporeBlossomParticleFrequency = config.getInt("sporeBlossomParticleFrequency", CATEGORY_PARTICLES,
                1, 1, 10000, "孢子花下落孢子粒子的生成频率分母。1 为每次显示随机刻生成，数值越大越稀疏。");
        sporeBlossomParticleDensity = config.getInt("sporeBlossomParticleDensity", CATEGORY_PARTICLES,
                15, 0, 256, "每次生成的下落孢子粒子数量。默认 15，保持原先 1 个主孢子与 14 个环境孢子。");
        glowLichenMode = readMode(config, "glowLichenMode", "发光地衣内容开关");
        kelpMode = readMode(config, "kelpMode", "海带内容开关");
        seagrassMode = readMode(config, "seagrassMode", "海草内容开关");
        seaPickleMode = readMode(config, "seaPickleMode", "海泡菜内容开关");
        shipwreckMode = readMode(config, "shipwreckMode", "沉船生成开关");
        coralMode = readMode(config, "coralMode", "珊瑚、珊瑚块与珊瑚扇内容开关");
        blueIceMode = readMode(config, "blueIceMode", "蓝冰内容开关");
        strippedWoodMode = readMode(config, "strippedWoodMode", "六面树皮木、去皮原木、去皮木及主世界木材装饰内容开关");
        pumpkinMode = readMode(config, "pumpkinMode", "无脸南瓜内容开关");
        prismarineDecorMode = readMode(config, "prismarineDecorMode", "海晶石楼梯与台阶内容开关");
        conduitMode = readMode(config, "conduitMode", "潮涌核心、鹦鹉螺壳与海洋之心内容开关");
        bubbleColumnMode = readMode(config, "bubbleColumnMode", "气泡柱内容开关");
        fishMode = readMode(config, "fishMode", "鳕鱼、鲑鱼、河豚、热带鱼及其鱼桶内容开关");
        dolphinMode = readMode(config, "dolphinMode", "海豚与海豚的恩惠内容开关");
        drownedMode = readMode(config, "drownedMode", "溺尸、自然生成与僵尸转化内容开关");
        tridentMode = readMode(config, "tridentMode", "三叉戟与对应投射物内容开关");
        crossbowMode = readMode(config, "crossbowMode", "弩与对应附魔内容开关");
        turtleMode = readMode(config, "turtleMode", "海龟内容开关");
        axolotlMode = readMode(config, "axolotlMode", "美西螈与美西螈桶内容开关");
        catMode = readMode(config, "catMode", "猫内容开关");
        foxMode = readMode(config, "foxMode", "狐狸内容开关");
        pandaMode = readMode(config, "pandaMode", "熊猫内容开关");
        pillagerMode = readMode(config, "pillagerMode", "掠夺者内容开关");
        ravagerMode = readMode(config, "ravagerMode", "劫掠兽内容开关");
        wanderingTraderMode = readMode(config, "wanderingTraderMode", "流浪商人与行商羊驼内容开关");
        wanderingTraderCheckInterval = config.getInt("wanderingTraderCheckInterval", CATEGORY_GAMEPLAY,
                1200, 20, 24000, "流浪商人生成检查间隔，单位为 tick。默认 1200。");
        wanderingTraderSpawnInterval = config.getInt("wanderingTraderSpawnInterval", CATEGORY_GAMEPLAY,
                24000, 1200, 240000, "流浪商人生成尝试间隔，单位为 tick。默认 24000。");
        wanderingTraderInitialChance = config.getInt("wanderingTraderInitialChance", CATEGORY_GAMEPLAY,
                25, 0, 100, "流浪商人生成概率的初始值，单位为百分比。默认 25。");
        wanderingTraderChanceStep = config.getInt("wanderingTraderChanceStep", CATEGORY_GAMEPLAY,
                25, 0, 100, "每次生成尝试未成功时生成概率增加的百分比。默认 25。");
        wanderingTraderMaximumChance = config.getInt("wanderingTraderMaximumChance", CATEGORY_GAMEPLAY,
                75, 0, 100, "流浪商人生成概率的上限，单位为百分比。默认 75。");
        if (wanderingTraderMaximumChance < wanderingTraderInitialChance) {
            wanderingTraderMaximumChance = wanderingTraderInitialChance;
            config.get(CATEGORY_GAMEPLAY, "wanderingTraderMaximumChance", 75).set(wanderingTraderMaximumChance);
        }
        wanderingTraderPositionChance = config.getInt("wanderingTraderPositionChance", CATEGORY_GAMEPLAY,
                10, 0, 100, "通过一次位置检查的概率，单位为百分比。默认 10。");
        wanderingTraderSpawnRadius = config.getInt("wanderingTraderSpawnRadius", CATEGORY_GAMEPLAY,
                48, 1, 128, "流浪商人相对参考点的生成半径，单位为方块。默认 48。");
        wanderingTraderMeetingPointRange = config.getInt("wanderingTraderMeetingPointRange", CATEGORY_GAMEPLAY,
                48, 1, 128, "流浪商人搜索钟作为参考点的范围，单位为方块。默认 48。");
        wanderingTraderSpawnAttempts = config.getInt("wanderingTraderSpawnAttempts", CATEGORY_GAMEPLAY,
                10, 1, 100, "流浪商人每次生成尝试检查的位置数量。默认 10。");
        wanderingTraderDespawnDelay = config.getInt("wanderingTraderDespawnDelay", CATEGORY_GAMEPLAY,
                48000, 1, 2400000, "流浪商人生成后的消失时间，单位为 tick。默认 48000。");
        wanderingTraderLlamaCount = config.getInt("wanderingTraderLlamaCount", CATEGORY_GAMEPLAY,
                2, 0, 4, "每名流浪商人生成的行商羊驼数量。默认 2。");
        wanderingTraderLlamaRadius = config.getInt("wanderingTraderLlamaRadius", CATEGORY_GAMEPLAY,
                4, 1, 16, "行商羊驼围绕流浪商人的生成半径，单位为方块。默认 4。");
        goatMode = readMode(config, "goatMode", "山羊与山羊角内容开关");
        phantomMode = readMode(config, "phantomMode", "幻翼与幻翼膜内容开关");
        allayMode = readMode(config, "allayMode", "悦灵内容开关");
        frogMode = readNonAvoidingMode(config, "frogMode", "青蛙内容开关 / Enable frogs");
        tadpoleMode = readNonAvoidingMode(config, "tadpoleMode", "蝌蚪内容开关 / Enable tadpoles");
        camelMode = readNonAvoidingMode(config, "camelMode", "骆驼内容开关 / Enable camels");
        wardenMode = readNonAvoidingMode(config, "wardenMode", "监守者内容开关 / Enable wardens");
        snifferMode = readNonAvoidingMode(config, "snifferMode", "嗅探兽内容开关 / Enable sniffers");
        bundleMode = readNonAvoidingMode(config, "bundleMode", "收纳袋内容开关 / Enable bundles");
        modernGoldenAppleRarity = config.getBoolean("modernGoldenAppleRarity", CATEGORY_GAMEPLAY, true,
                "是否使用新版金苹果和附魔金苹果的稀有度。修改后需重启游戏。");
        othersideMode = readMode(config, "othersideMode", "《otherside》音乐唱片内容开关");
        amethystMode = readMode(config, "amethystMode", "紫水晶与紫水晶晶洞内容开关");
        netheriteMode = readMode(config, "netheriteMode", "远古残骸与下界合金内容开关");
        hoglinMode = readMode(config, "hoglinMode", "疣猪兽内容开关");
        zoglinMode = readMode(config, "zoglinMode", "僵尸疣猪兽内容开关");
        striderMode = readMode(config, "striderMode", "炽足兽及诡异菌钓竿内容开关");
        piglinMode = readMode(config, "piglinMode", "猪灵内容开关");
        piglinBruteMode = readMode(config, "piglinBruteMode", "猪灵蛮兵内容开关");
        zombifiedPiglinMode = readMode(config, "zombifiedPiglinMode", "僵尸猪灵模型与声音开关");
        basaltMode = readMode(config, "basaltMode", "玄武岩与磨制玄武岩内容开关");
        netherGoldOreMode = readMode(config, "netherGoldOreMode", "下界金矿石内容开关");
        soulSpeedMode = readMode(config, "soulSpeedMode", "灵魂疾行附魔开关");
        blackstoneMode = readMode(config, "blackstoneMode", "黑石、黑石建筑方块与下界黑石矿团内容开关");
        quartzBricksMode = readMode(config, "quartzBricksMode", "石英砖内容开关");
        cryingObsidianMode = readMode(config, "cryingObsidianMode", "哭泣的黑曜石内容开关");
        netherBricksMode = readMode(config, "netherBricksMode", "錾制下界砖与裂纹下界砖内容开关");
        pigstepMode = readMode(config, "pigstepMode", "唱片 Pigstep 内容开关");
        targetMode = readMode(config, "targetMode", "标靶内容开关");
        lodestoneMode = readMode(config, "lodestoneMode", "磁石内容开关");
        respawnAnchorMode = readMode(config, "respawnAnchorMode", "重生锚内容开关");
        bastionRemnantMode = readMode(config, "bastionRemnantMode", "堡垒遗迹生成开关");
        ruinedPortalMode = readMode(config, "ruinedPortalMode", "废弃传送门生成开关");
        deepslateMode = readMode(config, "deepslateMode", "深板岩、凝灰岩与深层矿石内容开关");
        deepslateCompatToggles = config.getStringList(
                "deepslateCompatToggles", CATEGORY_FEATURES,
                new String[]{"mekanism:osmium=true", "mekanism:tin=true",
                        "mekanism:lead=true", "mekanism:uranium=true",
                        "thermalfoundation:tin=true", "thermalfoundation:silver=true",
                        "thermalfoundation:lead=true", "thermalfoundation:nickel=true",
                        "immersiveengineering:aluminium=true", "immersiveengineering:lead=true",
                        "immersiveengineering:silver=true", "immersiveengineering:nickel=true",
                        "immersiveengineering:uranium=true", "techreborn:aluminium=true",
                        "techreborn:iridium=true", "techreborn:lead=true",
                        "techreborn:silver=true", "techreborn:tin=true",
                        "simpleores:tin=true", "simpleores:mythril=true",
                        "simpleores:adamantium=true"},
                "逐个控制来源模组深层矿石兼容。格式为模组ID:材质=true或false；相同材质最终共用一个深层矿石对象；默认开启已确认的兼容对象，修改后需重启游戏。");
        deepslateCompatGenerationToggles = config.getStringList(
                "deepslateCompatGenerationToggles", CATEGORY_WORLDGEN,
                new String[]{"mekanism:osmium=4,8,-64,-1,uniform,0.0", "mekanism:tin=4,6,-64,-1,uniform,0.0",
                        "mekanism:lead=8,9,-88,64,trapezoid,0.25,0",
                        "mekanism:uranium#small=4,4,-64,8,trapezoid,0.0,0",
                        "mekanism:uranium#buried=7,9,-88,-8,trapezoid,0.75,16",
                        "thermalfoundation:tin=6,8,-64,-1,uniform,0.0", "thermalfoundation:silver=4,8,-64,-1,uniform,0.0",
                        "thermalfoundation:lead=6,8,-64,-1,uniform,0.0", "thermalfoundation:nickel=4,8,-64,-1,uniform,0.0",
                        "immersiveengineering:aluminium=6,8,-64,-1,uniform,0.0", "immersiveengineering:lead=6,8,-64,-1,uniform,0.0",
                        "immersiveengineering:silver=5,8,-64,-1,uniform,0.0", "immersiveengineering:nickel=4,6,-64,-1,uniform,0.0",
                        "immersiveengineering:uranium=5,6,-64,-1,uniform,0.0", "techreborn:aluminium=4,6,-64,-1,uniform,0.0",
                        "techreborn:iridium=2,3,-64,-1,uniform,0.0", "techreborn:lead=5,6,-64,-1,uniform,0.0",
                        "techreborn:silver=5,6,-64,-1,uniform,0.0", "techreborn:tin=6,8,-64,-1,uniform,0.0",
                        "simpleores:tin#intrusion=0,7,0,72,uniform,0.0",
                        "simpleores:mythril#deposit=8,4,-63,32,trapezoid,0.0",
                        "simpleores:mythril#intrusion=4,4,-64,35,uniform,0.0",
                        "simpleores:adamantium#deposit=4,4,-63,-16,trapezoid,0.0",
                        "simpleores:adamantium#intrusion=4,4,-64,20,uniform,0.0"},
                "逐个控制来源模组深层矿石生成次数、矿脉大小和分布。格式为模组ID:材质=次数,大小；也可写为次数,大小,最低高度,最高高度,uniform或trapezoid,空气暴露跳过概率；梯形分布还可在末尾填写平顶宽度；相同材质的来源规则会生成到同一个深层矿石对象；修改后需重启游戏。");
        rawOreMode = readMode(config, "rawOreMode", "粗铁、粗金及对应粗矿块内容开关");
        rawOreMaterialToggles = config.getStringList(
                "rawOreMaterialToggles", CATEGORY_FEATURES, defaultRawOreMaterialToggles(),
                "逐种控制粗矿及其粗矿块、掉落替换和联动配方。格式为材质内部名称=true或false；默认全部为true。缺少的材质按true处理，修改后需重启游戏。");
        rawOreMaterialStates = parseRawOreMaterialStates(rawOreMaterialToggles);
        copperMode = readMode(config, "copperMode", "铜矿石、粗铜与铜制内容开关");
        dripstoneMode = readMode(config, "dripstoneMode", "滴水石块与滴水石锥内容开关");
        ironChainMode = readMode(config, "ironChainMode", "铁链内容开关");
        lanternMode = readMode(config, "lanternMode", "灯笼内容开关");
        barrelMode = readMode(config, "barrelMode", "木桶内容开关");
        campfireMode = readMode(config, "campfireMode", "营火内容开关");
        soulFireMode = readMode(config, "soulFireMode", "灵魂火、灵魂土、灵魂火把与灵魂灯笼内容开关");
        soulCampfireMode = readMode(config, "soulCampfireMode", "灵魂营火内容开关");
        smokerMode = readMode(config, "smokerMode", "烟熏炉内容开关");
        blastFurnaceMode = readMode(config, "blastFurnaceMode", "高炉内容开关");
        composterMode = readMode(config, "composterMode", "堆肥桶内容开关");
        stonecutterMode = readMode(config, "stonecutterMode", "切石机内容开关");
        grindstoneMode = readMode(config, "grindstoneMode", "砂轮内容开关");
        cartographyTableMode = readMode(config, "cartographyTableMode", "制图台内容开关");
        loomMode = readMode(config, "loomMode", "织布机与旗帜图案内容开关");
        lecternMode = readMode(config, "lecternMode", "讲台内容开关");
        fletchingTableMode = readMode(config, "fletchingTableMode", "制箭台内容开关");
        smithingTableMode = readMode(config, "smithingTableMode", "锻造台基础内容开关");
        separateSmithingTrimRecipes = config.getBoolean("separateSmithingTrimRecipes", CATEGORY_GAMEPLAY,
                true, "在 JEI 中分别显示锻造台合成和盔甲纹饰。 / Split smithing and armor trimming in JEI.");
        moddedArmorTrims = config.getBoolean("moddedArmorTrims", CATEGORY_COMPATIBILITY,
                true, "允许使用锻造台为其他模组的标准盔甲添加纹饰。 / Allow smithing trims on standard modded armor.");
        armorTrimBlacklist = Arrays.stream(config.getStringList("armorTrimBlacklist", CATEGORY_COMPATIBILITY,
                new String[0], "禁止添加纹饰的盔甲物品注册名，每行一个。已有纹饰继续显示。"
                        + " / Armor item IDs excluded from new trims, one per line. Existing trims still display."))
                                   .map(String::trim).filter(id -> !id.isEmpty()).collect(Collectors.toCollection(ObjectOpenHashSet::new));
        sulfurCubeBlockArchetypes = config.getStringList("sulfurCubeBlockArchetypes", CATEGORY_COMPATIBILITY,
                new String[0], "硫方怪吸收方块后的行为预设。格式为 modid:block;预设 或 modid:block;元数据;预设，"
                        + "如 example:steel_block;slow_flat。省略元数据时匹配所有变种。重启后生效。"
                        + " / Sulfur cube block presets. Use modid:block;preset or modid:block;metadata;preset,"
                        + " e.g. example:steel_block;slow_flat. Omit metadata to match all variants. Restart to apply.");
        bellMode = readMode(config, "bellMode", "钟内容开关");
        bellRaidHighlightRange = config.getInt("bellRaidHighlightRange", CATEGORY_GAMEPLAY,
                48, 1, 128, "敲钟显示袭击者的范围，单位为方块。默认 48。修改后需重启游戏。");
        flowersMode = readMode(config, "flowersMode", "矢车菊、铃兰、凋灵玫瑰与对应盆栽内容开关");
        suspiciousStewMode = readMode(config, "suspiciousStewMode", "谜之炖菜内容开关");
        stoneDecorMode = readMode(config, "stoneDecorMode", "平滑石材及新增石材楼梯、台阶、墙内容开关");
        leatherHorseArmorMode = readMode(config, "leatherHorseArmorMode", "皮革马铠内容开关");
        bambooMode = readMode(config, "bambooMode", "竹子、竹笋与竹子盆栽内容开关");
        scaffoldingMode = readMode(config, "scaffoldingMode", "脚手架内容开关");
        candleMode = readMode(config, "candleMode", "蜡烛与蜡烛蛋糕内容开关");
        powderSnowMode = readMode(config, "powderSnowMode", "细雪与细雪桶内容开关");
        crimsonMode = readMode(config, "crimsonMode", "绯红植物内容开关");
        warpedMode = readMode(config, "warpedMode", "诡异植物内容开关");
        crimsonWoodMode = readMode(config, "crimsonWoodMode", "绯红木材内容开关");
        warpedWoodMode = readMode(config, "warpedWoodMode", "诡异木材内容开关");
        glowItemFrameMode = readMode(config, "glowItemFrameMode", "荧光物品展示框内容开关");
        signTextMode = readNonAvoidingMode(config, "signTextMode", "告示牌文字染色与发光功能开关");
        lightBlockMode = readMode(config, "lightBlockMode", "光源方块内容开关");
        waterloggingMode = readMode(config, "waterloggingMode",
                "通用含水系统开关。AUTO 在检测到 Fluidlogged API 时让位给它");
        fluidloggingScope = FluidloggingScope.parse(config.getString(
                "fluidloggingScope", CATEGORY_FEATURES, "WATER",
                "含水方块允许容纳的流体范围。WATER 仅允许水；ALL_FLUIDS 允许全部可放置流体；WHITELIST 仅允许 fluidloggingFluidList 中的流体；BLACKLIST 允许名单外的全部可放置流体。默认 WATER，修改后需重启游戏。",
                new String[]{"WATER", "ALL_FLUIDS", "WHITELIST", "BLACKLIST"}));
        fluidloggingFluidList = config.getStringList(
                "fluidloggingFluidList", CATEGORY_FEATURES, new String[0],
                "含水流体白名单或黑名单。每行填写 Forge 流体注册名，例如 water 或 lava；也可填写该流体方块的完整注册名，例如 minecraft:lava。仅在 fluidloggingScope 为 WHITELIST 或 BLACKLIST 时生效，修改后需重启游戏。");
        waterloggingAdditionalBlocks = config.getStringList(
                "waterloggingAdditionalBlocks", CATEGORY_FEATURES, new String[0],
                "额外允许含液的方块注册名。默认留空，使用 Java 26.3 对应范围。旧存档迁移选择转换时只加入所需方块，不改变其他方块的默认规则。");
        aquaAcrobaticsMode = readMode(config, "aquaAcrobaticsMode",
                "水游技艺兼容开关。ENABLED 或 AUTO 在检测到水游技艺时让位给它；DISABLED 保留未世之乐的游泳与水体实现");
        conduitFrameBlocks = config.getStringList(
                "conduitFrameBlocks", CATEGORY_FEATURES,
                new String[]{"minecraft:prismarine", "minecraft:sea_lantern"},
                "潮涌核心框架方块列表。格式为 namespace:block 或 namespace:block:metadata；不填写 metadata 时接受该方块的全部变体。默认包括海晶石全部变体和海晶灯，修改后需重启游戏。");
        commandCompletionMode = readMode(config, "commandCompletionMode",
                "高版本风格指令补全开关。ENABLED 使用本模组的补全界面；DISABLED 关闭；AUTO 在检测到 Cleanroom Loader 时让位给它。安装 Salutation 时，ENABLED 和 AUTO 均让位给 Salutation，避免聊天界面冲突");
        gameModeSwitcherMode = readMode(config, "gameModeSwitcherMode",
                "F3＋F4 游戏模式切换界面开关。ENABLED 使用本模组的切换界面；DISABLED 关闭；AUTO 在安装未来的 MC（Future MC）时让位给它，仅影响客户端，修改后需重启游戏");
        scheduledFunctionPermissionLevel = config.getInt("scheduledFunctionPermissionLevel",
                CATEGORY_COMMANDS, 2, 0, 4,
                "函数允许使用的最高指令权限等级，包含原版循环函数和本模组 /schedule 调度的函数。默认 2；范围 0-4，修改后需重启。");

        String[] defaultAutoCompatibilityToggles = FFDCompat.defaultAutoCompatibilityToggles();
        autoCompatibilityRules = readAutoCompatibility(config, defaultAutoCompatibilityToggles);
        Set<String> knownRules = enabledAutoCompatibilityRules(defaultAutoCompatibilityToggles);
        knownRules.addAll(autoCompatibilityRules);
        autoCompatibilityToggles = knownRules.stream()
                .map(rule -> rule + "=" + autoCompatibilityRules.contains(rule)).toArray(String[]::new);

        hostileMobsRequireZeroBlockLight = config.getBoolean(
                "hostileMobsRequireZeroBlockLight", CATEGORY_GAMEPLAY, true,
                "是否要求自然生成的敌对生物所在位置方块光照必须为 0。对所有世界类型生效，不影响刷怪笼。");
        cloudHeightMode = CloudHeightMode.parse(config.getString("cloudHeightMode",
                CATEGORY_GAMEPLAY, "CAVES_CLIFFS_ONLY",
                "高版本云层高度的作用范围。DISABLED 关闭；CAVES_CLIFFS_ONLY 仅作用于“洞穴与山崖”世界；ALL_WORLDS 作用于所有世界类型。",
                new String[]{"DISABLED", "CAVES_CLIFFS_ONLY", "ALL_WORLDS"}));
        modernClouds = config.getBoolean("modernClouds", CATEGORY_GAMEPLAY, true,
                "是否使用新版云层。云层模式和高度分别由原有云设置和 cloudHeightMode 控制。仅影响客户端显示。");
        endFlashes = config.getBoolean("endFlashes", CATEGORY_GAMEPLAY, false,
                "是否启用末地天空闪光、短时照明与轰鸣。仅在客户端生效，重新进入世界后应用。");
        cloudRenderDistance = config.getInt("cloudRenderDistance", CATEGORY_GAMEPLAY, 128, 2, 128,
                "新版云层的绘制距离，单位为区块。仅影响客户端显示。");
        smoothBiomeSkyColors = config.getBoolean("smoothBiomeSkyColors", CATEGORY_GAMEPLAY,
                true, "是否在群系边界平滑混合天空颜色。关闭时直接使用玩家所在位置群系的天空颜色。仅影响客户端显示。");
        modernSkyOcclusion = config.getBoolean("modernSkyOcclusion", CATEGORY_GAMEPLAY,
                true, "是否使用新版主世界雾色天空遮罩。仅影响客户端显示，修改后需重启游戏。");
        modernUnderwaterFog = config.getBoolean("modernUnderwaterFog", CATEGORY_GAMEPLAY,
                true, "是否使用新版水下雾色与逐步提升的水下能见度。独立于水体纹理和染色模式，升级旧配置后默认开启。仅影响客户端显示。");
        modernRenderDistanceFog = config.getBoolean("modernRenderDistanceFog", CATEGORY_GAMEPLAY,
                true, "是否使用新版圆柱形视距雾。仅影响客户端显示。");
        modernAtmosphericFog = config.getBoolean("modernAtmosphericFog", CATEGORY_GAMEPLAY,
                true, "是否使用会随天气变化的新版环境雾。仅影响客户端显示。");
        smoothBiomeFog = config.getBoolean("smoothBiomeFog", CATEGORY_GAMEPLAY,
                true, "是否平滑混合相邻群系的雾效。仅影响客户端显示。");
        improvedSkyFog = config.getBoolean("improvedSkyFog", CATEGORY_GAMEPLAY,
                true, "是否在地形雾的边缘混入天空背景。仅影响客户端显示。");
        improvedTransparency = config.getBoolean("improvedTransparency", CATEGORY_GAMEPLAY,
                false, "是否使用改进透明显示（实验性选项）。开启后可用 F3 + X 切换，仅影响客户端显示。");
        creativeInventoryMode = CreativeInventoryMode.parse(config.getString("creativeInventoryMode",
                CATEGORY_GAMEPLAY, "MODERN",
                "创造模式物品栏分类。MOD_TAB 使用未世之乐专属页签；CLASSIC 按旧版原版分类放入对应页签；MODERN 使用新版分类与排列。特殊内容保留在未世之乐页签。修改后需重启游戏。",
                new String[]{"MOD_TAB", "CLASSIC", "MODERN"}));
        waterVisualMode = WaterVisualMode.parse(config.getString("waterVisualMode",
                CATEGORY_GAMEPLAY, "MODERN",
                "水体视觉模式。MODERN 使用 1.13 风格灰度水纹理和群系染色；LEGACY 保留 1.12.2 水体纹理和染色。水下雾由 modernUnderwaterFog 单独控制。仅影响客户端显示，修改后需重启游戏。",
                new String[]{"MODERN", "LEGACY"}));
        modernWorldLoadingScreen = config.getBoolean("modernWorldLoadingScreen",
                CATEGORY_GAMEPLAY, false,
                "是否在创建或进入世界时使用高版本风格的加载画面。");
        modernMenuVisuals = config.getBoolean("modernMenuVisuals", CATEGORY_GAMEPLAY, false,
                "是否使用新版菜单背景、布局和维度过渡画面。修改后需重启游戏。");
        modernCreateWorldScreen = config.getBoolean("modernCreateWorldScreen", CATEGORY_GAMEPLAY, false,
                "是否使用新版创建世界页面和游戏规则编辑页面。修改后需重启游戏。");
        cookingRecipeBook = config.getBoolean("cookingRecipeBook", CATEGORY_GAMEPLAY, true,
                "是否显示高炉和烟熏炉的配方书及配方解锁提示。修改后需重启游戏。");
        modernVillagerSystem = config.getBoolean("modernVillagerSystem", CATEGORY_GAMEPLAY, true,
                "是否使用现代村民职业系统。开启后村民职业跟随工作方块绑定与变化；关闭后村民使用出生时职业。修改后需重启游戏。");
        mainMenuBackgroundBlur = config.getBoolean("mainMenuBackgroundBlur", CATEGORY_GAMEPLAY, true,
                "是否模糊主菜单全景图背景。");
        menuPanorama = config.getString("menuPanorama", CATEGORY_GAMEPLAY, "RESOURCE_PACK",
                "主菜单、菜单子页面和加载画面使用的全景图。RESOURCE_PACK 跟随当前资源包。填写 1.12.2 至 26.4 的正式版本号可使用 FFD 额外资源包提供的对应全景图。",
                MENU_PANORAMA_OPTIONS);
        modernBabyModels = config.getBoolean("modernBabyModels", CATEGORY_GAMEPLAY,
                true, "是否使用新版幼年生物模型。");
        modernLeashRendering = config.getBoolean("modernLeashRendering", CATEGORY_GAMEPLAY,
                true, "是否按新版规则计算栓绳挂点。");
        modernBedSpawn = config.getBoolean("modernBedSpawn", CATEGORY_GAMEPLAY,
                true, "是否在白天或附近有怪物时通过使用床设置重生点。");
        cavesAndCliffsBackgroundMusic = config.getBoolean("cavesAndCliffsBackgroundMusic",
                CATEGORY_GAMEPLAY, true,
                "是否将 1.18 的八首背景音乐加入所有世界类型的生存模式与主菜单音乐池。");
        shovelCreatesDirtPath = config.getBoolean("shovelCreatesDirtPath", CATEGORY_GAMEPLAY,
                true, "是否允许使用锹将泥土、砂土、灰化土和菌丝转化为土径。");
        shearsStopPlantGrowth = config.getBoolean("shearsStopPlantGrowth", CATEGORY_GAMEPLAY,
                true, "是否允许使用剪刀停止海带、洞穴藤蔓、垂泪藤和缠怨藤继续生长。");
        modernSaddleCrafting = config.getBoolean("modernSaddleCrafting", CATEGORY_GAMEPLAY, true,
                "是否允许合成鞍，并将对应结构箱中的鞍替换为 1～5 张皮革。修改后需重启游戏。");
        playerLocatorBar = config.getBoolean("playerLocatorBar", CATEGORY_GAMEPLAY, true,
                "是否启用多人游戏中的玩家定位栏。");
        berryHarvestToInventory = config.getBoolean("berryHarvestToInventory", CATEGORY_GAMEPLAY,
                false, "采收甜浆果和发光浆果时优先将产物放入背包，剩余物品掉落在玩家附近。");
        oresDropRawMaterials = config.getBoolean("oresDropRawMaterials", CATEGORY_GAMEPLAY,
                true, "是否让可识别的矿石掉落对应粗矿并支持时运；精准采集仍获得矿石方块，自动冶炼后的产物保持不变。对所有世界类型生效。");
        rawOreDropAmount = config.getInt("rawOreDropAmount", CATEGORY_COMPATIBILITY,
                1, 1, 64, "除铜外的所有受支持矿石被转换为粗矿时的基础掉落数量；Raw Ore 1.5.4 默认值为 1。");
        denseRawOreDrop = config.getBoolean("denseRawOreDrop", CATEGORY_COMPATIBILITY,
                true, "是否按 Dense Metals 的富集矿石倍率增加粗矿掉落；Raw Ore 1.5.4 默认开启。");
        osvDenseRawOreMultiplier = config.getInt("osvDenseRawOreMultiplier", CATEGORY_COMPATIBILITY,
                2, 1, 64, "矿石石材变种（osv）致密矿转换为粗矿时的掉落倍率，默认值为 2。");
        furnaceOutputAmount = config.getInt("furnaceOutputAmount", CATEGORY_COMPATIBILITY,
                1, 1, 64, "熔炉处理粗矿时的锭产物数量；Raw Ore 1.5.4 默认值为 1。");
        rawBlockSmelt = config.getBoolean("rawBlockSmelt", CATEGORY_COMPATIBILITY,
                false, "是否允许粗矿块直接熔炼为对应锭块；Raw Ore 1.5.4 默认关闭。");
        maceratorRawOutputAmount = config.getInt("maceratorRawOutputAmount",
                CATEGORY_COMPATIBILITY, 2, 1, 64,
                "工业时代粉碎机处理粗矿时的主产物数量；Raw Ore 1.5.4 默认值为 2。");
        ic2BlastFurnaceSteelOutputAmount = config.getInt(
                "ic2BlastFurnaceSteelOutputAmount", CATEGORY_COMPATIBILITY, 1, 1, 64,
                "工业时代工业高炉处理粗铁时的钢锭产物数量；Raw Ore 1.5.4 默认值为 1。");
        ic2BlastFurnaceSlagOutputAmount = config.getInt(
                "ic2BlastFurnaceSlagOutputAmount", CATEGORY_COMPATIBILITY, 1, 1, 64,
                "工业时代工业高炉处理粗铁时的炉渣副产物数量；Raw Ore 1.5.4 默认值为 1。");
        enrichmentOutputAmount = config.getInt("enrichmentOutputAmount",
                CATEGORY_COMPATIBILITY, 2, 1, 64,
                "通用机械富集室处理粗矿时的主产物数量；Raw Ore 1.5.4 默认值为 2。");
        purificationOutputAmount = config.getInt("purificationOutputAmount",
                CATEGORY_COMPATIBILITY, 3, 1, 64,
                "通用机械净化室处理粗矿时的主产物数量；Raw Ore 1.5.4 默认值为 3。");
        chemicalInjectionChamberOutputAmount = config.getInt(
                "chemicalInjectionChamberOutputAmount", CATEGORY_COMPATIBILITY, 4, 1, 64,
                "通用机械化学注入室处理粗矿时的主产物数量；Raw Ore 1.5.4 默认值为 4。");
        chemicalDissolutionChamberMultiple = config.getInt(
                "chemicalDissolutionChamberMultiple", CATEGORY_COMPATIBILITY, 1, 1, 64,
                "通用机械化学溶解室粗矿处理倍率；Raw Ore 1.5.4 默认值为 1。");
        pulverizerOutputAmount = config.getInt("pulverizerOutputAmount",
                CATEGORY_COMPATIBILITY, 2, 1, 64,
                "热力膨胀粉碎机处理粗矿时的主产物数量；Raw Ore 1.5.4 默认值为 2。");
        pulverizerSecondaryOutputAmount = config.getInt("pulverizerSecondaryOutputAmount",
                CATEGORY_COMPATIBILITY, 1, 1, 64,
                "热力膨胀粉碎机处理粗矿时的副产物数量；Raw Ore 1.5.4 默认值为 1。");
        magmaCrucibleOutputMultiple = config.getFloat("magmaCrucibleOutputMultiple",
                CATEGORY_COMPATIBILITY, 1.0F, 0.0F, 64.0F,
                "热力膨胀岩浆熔炉粗矿流体输出倍率；Raw Ore 1.5.4 默认值为 1。");
        fluidMultiple = config.getFloat("fluidMultiple", CATEGORY_COMPATIBILITY,
                1.0F, 0.0F, 64.0F,
                "匠魂粗矿熔融流体输出倍率；Raw Ore 1.5.4 默认值为 1。");
        inductionSmelterSandOutputAmount = config.getInt("inductionSmelterSandOutputAmount",
                CATEGORY_COMPATIBILITY, 2, 1, 64,
                "热力膨胀感应炉使用沙处理粗矿时的主产物数量；Raw Ore 1.5.4 默认值为 2。");
        inductionSmelterRichSlagOutputAmount = config.getInt(
                "inductionSmelterRichSlagOutputAmount", CATEGORY_COMPATIBILITY, 3, 1, 64,
                "热力膨胀感应炉使用富集炉渣处理粗矿时的主产物数量；Raw Ore 1.5.4 默认值为 3。");
        inductionSmelterCinnabarOutputAmount = config.getInt(
                "inductionSmelterCinnabarOutputAmount", CATEGORY_COMPATIBILITY, 3, 1, 64,
                "热力膨胀感应炉使用朱砂处理粗矿时的主产物数量；Raw Ore 1.5.4 默认值为 3。");
        metallurgyCrusherOutputAmount = config.getInt("metallurgyCrusherOutputAmount",
                CATEGORY_COMPATIBILITY, 2, 1, 64,
                "冶金4：重铸粉碎机处理粗矿时的产物数量；Raw Ore 1.5.4 默认值为 2。");
        galacticraftCompressedOutputAmount = config.getInt(
                "galacticraftCompressedOutputAmount", CATEGORY_COMPATIBILITY, 1, 1, 64,
                "星系压缩机处理两个锭时的压缩材料产物数量；Raw Ore 1.5.4 默认值为 1。");
        galacticraftPlateOutputAmount = config.getInt(
                "galacticraftPlateOutputAmount", CATEGORY_COMPATIBILITY, 1, 1, 64,
                "星系压缩机处理工业时代锭时的板材产物数量；Raw Ore 1.5.4 默认值为 1。");
        galaxySpaceModernStorageModuleOutputAmount = config.getInt(
                "galaxySpaceModernStorageModuleOutputAmount", CATEGORY_COMPATIBILITY, 1, 1, 64,
                "Galaxy Space 现代储能模块配方的产物数量；Raw Ore 1.5.4 默认值为 1。");
        rollingMachinePlateOutputAmount = config.getInt("rollingMachinePlateOutputAmount",
                CATEGORY_COMPATIBILITY, 1, 1, 64,
                "高级火箭轧制机处理粗矿时的板材产物数量；Raw Ore 1.5.4 默认值为 1。");
        smallPlatePressOutputAmount = config.getInt("smallPlatePressOutputAmount",
                CATEGORY_COMPATIBILITY, 4, 1, 64,
                "高级火箭小型板材压机处理粗矿块时的板材产物数量；Raw Ore 1.5.4 默认值为 4。");
        latheRodOutputAmount = config.getInt("latheRodOutputAmount",
                CATEGORY_COMPATIBILITY, 2, 1, 64,
                "高级火箭车床处理粗矿时的杆产物数量；Raw Ore 1.5.4 默认值为 2。");
        arcFurnaceTitaniumIridiumOutputAmount = config.getInt(
                "arcFurnaceTitaniumIridiumOutputAmount", CATEGORY_COMPATIBILITY, 2, 1, 64,
                "高级火箭电弧高炉钛铱合金配方的产物数量；Raw Ore 1.5.4 默认值为 2。");
        arcFurnaceTitaniumAluminideOutputAmount = config.getInt(
                "arcFurnaceTitaniumAluminideOutputAmount", CATEGORY_COMPATIBILITY, 3, 1, 64,
                "高级火箭电弧高炉钛铝合金配方的产物数量；Raw Ore 1.5.4 默认值为 3。");
        techgunsYellowcakeOutputAmount = config.getInt("techgunsYellowcakeOutputAmount",
                CATEGORY_COMPATIBILITY, 3, 1, 64,
                "科技枪化学实验室处理粗铀时的黄饼产物数量；Raw Ore 1.5.4 默认值为 3。");
        techgunsTitaniumOreOutputAmount = config.getInt("techgunsTitaniumOreOutputAmount",
                CATEGORY_COMPATIBILITY, 2, 1, 64,
                "科技枪反应室处理粗钛时的钛矿石产物数量；Raw Ore 1.5.4 默认值为 2。");
        techgunsRawIronOutputAmount = config.getInt("techgunsRawIronOutputAmount",
                CATEGORY_COMPATIBILITY, 1, 1, 64,
                "科技枪反应室处理粗钛时的粗铁副产物数量；Raw Ore 1.5.4 默认值为 1。");
        techgunsChemicalLabAcidAmount = config.getInt("techgunsChemicalLabAcidAmount",
                CATEGORY_COMPATIBILITY,
                250, 1, 16000,
                "科技枪化学实验室粗铀配方消耗的酸液数量，单位为 mB；Raw Ore 1.5.4 默认值为 250。");
        techgunsReactionChamberAcidAmount = config.getInt(
                "techgunsReactionChamberAcidAmount", CATEGORY_COMPATIBILITY,
                100, 1, 16000,
                "科技枪反应室粗钛配方消耗的酸液数量，单位为 mB；Raw Ore 1.5.4 默认值为 100。");
        cropariaRefinedOutputAmount = config.getInt("cropariaRefinedOutputAmount",
                CATEGORY_COMPATIBILITY, 2, 1, 64,
                "矿石作物果实配方的精炼产物数量；Raw Ore 1.5.4 默认值为 2。");
        mysticalAgricultureRefinedOutputAmount = config.getInt(
                "mysticalAgricultureRefinedOutputAmount", CATEGORY_COMPATIBILITY, 4, 1, 64,
                "神秘农业精华配方的精炼产物数量；Raw Ore 1.5.4 默认值为 4。");
        modernCauldronFeatures = config.getBoolean("modernCauldronFeatures", CATEGORY_GAMEPLAY,
                true, "是否启用熔岩炼药锅、细雪炼药锅、滴水石填充与降雪积累等高版本炼药锅行为。对所有世界类型生效。");
        enchantingTableEmitsLight = config.getBoolean("enchantingTableEmitsLight", CATEGORY_GAMEPLAY,
                true, "是否让附魔台发出 7 级方块光照。对所有世界类型生效。");
        pistonBreakParticles = config.getBoolean("pistonBreakParticles", CATEGORY_GAMEPLAY,
                true, "是否让活塞破坏方块时显示对应方块的破坏粒子。对所有世界类型生效。");
        infestedBlocksHalfBreakTime = config.getBoolean("infestedBlocksHalfBreakTime", CATEGORY_GAMEPLAY,
                true, "是否让虫蚀方块拥有对应普通方块一半的挖掘时间。对所有世界类型生效。");
        shulkerDuplication = config.getBoolean("shulkerDuplication", CATEGORY_GAMEPLAY,
                true, "是否允许潜影贝被潜影弹命中后按高版本规则复制。对所有世界类型生效。");
        experienceOrbMerging = config.getBoolean("experienceOrbMerging", CATEGORY_GAMEPLAY,
                true, "是否允许相同经验值的经验球按高版本规则合并，且拾取时不损失经验。对所有世界类型生效。");
        illagersIgnoreBabyVillagers = config.getBoolean("illagersIgnoreBabyVillagers", CATEGORY_GAMEPLAY,
                true, "是否让灾厄村民在选择攻击目标时跳过幼年村民。对所有世界类型生效。");
        villagerWorkstationLossParticles = config.getBoolean("villagerWorkstationLossParticles", CATEGORY_GAMEPLAY,
                true, "村民失去工作方块时显示生气粒子。");
        legacyDyeCompatibility = config.getBoolean("legacyDyeCompatibility", CATEGORY_GAMEPLAY,
                false, "是否允许骨粉、墨囊、青金石和可可豆作为对应白、黑、蓝、棕色染料使用。");
        gradualAirRecovery = config.getBoolean("gradualAirRecovery", CATEGORY_GAMEPLAY, true,
                "逐步恢复空气 / Regenerate air gradually");
        crossbowLoadOnRelease = config.getBoolean("crossbowLoadOnRelease", CATEGORY_GAMEPLAY,
                false, "弩的装填时机。false（默认）为按住右键蓄满时装填，true 为蓄满后松开右键时装填。重启生效。");
        beeAdditionalPollinationTargets = config.getStringList(
                "beeAdditionalPollinationTargets", CATEGORY_GAMEPLAY, new String[0],
                "蜜蜂可额外用于授粉的方块或方块状态。支持 模组ID:方块ID、模组ID:方块ID@metadata、模组ID:方块ID[属性=值,属性=值] 三种格式。");
        powderSnowMobTransformations = config.getStringList(
                "powderSnowMobTransformations", CATEGORY_GAMEPLAY,
                DEFAULT_POWDER_SNOW_TRANSFORMATIONS,
                "细雪中的生物转换规则。每项使用 源生物注册名;目标生物注册名。默认骷髅转化为流浪者，僵尸转化为冻尸，尸壳和溺尸转化为僵尸。");
        powderSnowMobImmunities = config.getStringList(
                "powderSnowMobImmunities", CATEGORY_GAMEPLAY,
                new String[]{"minecraft:stray", "minecraft:polar_bear", "minecraft:snowman", "minecraft:wither"},
                "免疫细雪冻结效果的生物注册名列表。旁观者和穿戴皮革盔甲的生物仍按独立规则处理。");
        powderSnowAdditionalDamage = config.getStringList(
                "powderSnowAdditionalDamage", CATEGORY_GAMEPLAY,
                new String[]{"minecraft:blaze;5.0", "minecraft:magma_cube;5.0"},
                "完全冻结后在细雪中受到额外伤害的生物规则。每项使用 生物注册名;伤害值，例如 minecraft:blaze;5.0。");
        powderSnowWalkableBoots = config.getStringList(
                "powderSnowWalkableBoots", CATEGORY_GAMEPLAY, new String[0],
                "穿戴后可在细雪表面行走而不陷入的靴子物品注册名列表，例如 twilightforest:yeti_boots。皮革靴仍始终有效。");
        powderSnowWalkableMobs = config.getStringList(
                "powderSnowWalkableMobs", CATEGORY_GAMEPLAY,
                new String[]{"minecraft:rabbit", "minecraft:endermite", "minecraft:silverfish"},
                "可在细雪表面行走而不陷入的生物注册名列表。默认包含兔子、末影螨和蠹虫；穿靴行走与冻结免疫规则独立生效。");
        powderSnowFreezingArmor = config.getStringList(
                "powderSnowFreezingArmor", CATEGORY_GAMEPLAY, new String[0],
                "穿戴后可免疫细雪冻结的盔甲物品注册名列表。任意装备栏中有一件匹配装备即可生效；原版皮革盔甲仍始终有效，例如 twilightforest:yeti_chestplate。");
        turtleEggDestroyingMobs = config.getStringList(
                "turtleEggDestroyingMobs", CATEGORY_GAMEPLAY, DEFAULT_TURTLE_EGG_DESTROYING_MOBS.clone(),
                "会主动寻找并踩碎海龟蛋的生物注册名列表。默认包含僵尸、尸壳、僵尸村民、溺尸和僵尸猪灵，受 mobGriefing 规则控制。");
        turtleBabyPredatorMobs = config.getStringList(
                "turtleBabyPredatorMobs", CATEGORY_GAMEPLAY,
                new String[]{"minecraft:zombie", "minecraft:husk", "minecraft:zombie_villager"},
                "会主动攻击离水幼年海龟的生物注册名列表。默认保持僵尸、尸壳和僵尸村民行为；无效注册名或不支持生物 AI 的实体会被安全忽略。");
        waterSinkingMobs = config.getStringList(
                "waterSinkingMobs", CATEGORY_GAMEPLAY,
                new String[]{"minecraft:zombie", "minecraft:zombie_villager", "minecraft:husk",
                        "minecraft:zombie_pigman", "minecraft:skeleton", "minecraft:stray",
                        "minecraft:wither_skeleton"},
                "在水中不能主动游泳、只会下沉的生物注册名列表。默认包含 26.3 中在 1.12.2 可对应的僵尸和骷髅变种；无效注册名不会产生效果。");
        waterSinkingItems = config.getStringList(
                "waterSinkingItems", CATEGORY_GAMEPLAY, new String[0],
                "在水中不获得浮力、会按正常重力下沉的物品列表。每行填写物品注册名或物品注册名:metadata；不填写 metadata 时接受该物品的全部变体。空列表表示所有物品继续使用浮力；无效注册名不会产生效果。修改后需重启游戏。");
        waterDrowningImmuneMobs = config.getStringList(
                "waterDrowningImmuneMobs", CATEGORY_GAMEPLAY,
                DEFAULT_WATER_DROWNING_IMMUNITIES,
                "不会溺水的生物注册名列表，默认包含 26.3 的不死生物和冻尸。");
        drownedTransformationMobs = config.getStringList(
                "drownedTransformationMobs", CATEGORY_GAMEPLAY,
                DEFAULT_DROWNED_TRANSFORMATIONS,
                "连续浸水后的生物转换规则。每行填写 来源生物注册名;目标生物注册名。默认僵尸转化为溺尸，冻尸转化为僵尸。旧版仅填写来源的条目会自动补上溺尸目标。链式转换的每一步都需要重新浸水计时，循环规则会被忽略。");
        drownedTransformationMobs = normalizeDrownedTransformationEntries(config,
                drownedTransformationMobs);
        suspiciousStewIngredients = config.getStringList(
                "suspiciousStewIngredients", CATEGORY_GAMEPLAY,
                DEFAULT_SUSPICIOUS_STEW_INGREDIENTS.clone(),
                "谜之炖菜的原料与效果，每行填写 物品注册名;元数据;药水效果注册名;持续刻数。20 刻为 1 秒；瞬时效果也填写正整数刻数。元数据可填写 * 匹配所有变种，精确元数据优先。同一规则同时用于合成和喂食棕色哞菇；删除条目可禁用对应原料，空名单禁用全部原料。支持模组物品和效果，未世之乐原料会按避让设置采用有效物品。无效或重复条目会跳过并记录日志，修改后重启游戏生效。");
        chiseledBookshelfBooks = parseChiseledBookshelfBooks(config.getStringList(
                "chiseledBookshelfBooks", CATEGORY_GAMEPLAY, DEFAULT_CHISELED_BOOKSHELF_BOOKS,
                "雕纹书架允许放入的物品。每行填写一个完整物品注册名，格式为 模组ID:物品ID，匹配该物品的全部变体。空列表禁止放入新书，已存放的书仍可取出。多人游戏请在客户端和服务端使用相同列表，修改后重启。"));
        impalingDamageMobs = config.getStringList(
                "impalingDamageMobs", CATEGORY_GAMEPLAY,
                new String[]{"minecraft:guardian", "minecraft:elder_guardian", "minecraft:squid",
                        "minecraft:glow_squid", "minecraft:cod", "minecraft:salmon",
                        "minecraft:pufferfish", "minecraft:puffer_fish", "minecraft:tropical_fish",
                        "minecraft:dolphin", "minecraft:turtle", "minecraft:axolotl",
                        "farmers_future_delight:glow_squid", "farmers_future_delight:cod",
                        "farmers_future_delight:salmon", "farmers_future_delight:pufferfish",
                        "farmers_future_delight:tropical_fish", "farmers_future_delight:dolphin",
                        "farmers_future_delight:turtle", "farmers_future_delight:axolotl",
                        "futuremc:cod", "futuremc:salmon", "futuremc:pufferfish",
                        "futuremc:tropical_fish", "oe:cod", "oe:salmon", "oe:pufferfish",
                        "oe:tropical_fish", "oe:dolphin", "oe:turtle", "oe:glow_squid"},
                "可受到穿刺附魔额外伤害的生物注册名列表。穿刺每级默认额外造成 2.5 点伤害。");
        logAutoCompatibilityDecisions = config.getBoolean("logAutoCompatibilityDecisions", CATEGORY_DEBUG,
                false, "是否在日志中逐项显示 AUTO 自动避让的内容与世界生成判定。默认关闭；仅建议排查兼容问题时开启。");

        goatScreamingChance = config.getFloat("goatScreamingChance", CATEGORY_GAMEPLAY,
                0.02F, 0.0F, 1.0F, "山羊生成或繁殖时成为尖叫山羊的基础概率，26.3 默认值为 0.02。");
        goatSingleHornChance = config.getFloat("goatSingleHornChance", CATEGORY_GAMEPLAY,
                0.1F, 0.0F, 1.0F, "成年山羊初次生成时随机缺少一只角的概率，26.3 默认值为 0.1。");
        goatLongJumpCooldownMinTicks = config.getInt("goatLongJumpCooldownMinTicks", CATEGORY_GAMEPLAY,
                600, 1, 72000, "山羊两次长跳之间的最短冷却，单位为 tick；26.3 默认值为 600。");
        goatLongJumpCooldownMaxTicks = Math.max(goatLongJumpCooldownMinTicks,
                config.getInt("goatLongJumpCooldownMaxTicks", CATEGORY_GAMEPLAY,
                        1200, 1, 72000, "山羊两次长跳之间的最长冷却，单位为 tick；26.3 默认值为 1200。"));
        goatLongJumpHorizontalRange = config.getInt("goatLongJumpHorizontalRange", CATEGORY_GAMEPLAY,
                5, 1, 16, "山羊寻找长跳落点时的最大水平范围，26.3 默认值为 5 格。");
        goatLongJumpVerticalRange = config.getInt("goatLongJumpVerticalRange", CATEGORY_GAMEPLAY,
                5, 1, 16, "山羊寻找长跳落点时的最大垂直范围，26.3 默认值为 5 格。");
        goatLongJumpPrepareTicks = config.getInt("goatLongJumpPrepareTicks", CATEGORY_GAMEPLAY,
                40, 0, 200, "山羊选定长跳落点后的准备时间，单位为 tick；26.3 默认值为 40。");
        goatLongJumpVelocityMultiplier = config.getFloat("goatLongJumpVelocityMultiplier",
                CATEGORY_GAMEPLAY, 3.5714288F, 0.1F, 10.0F,
                "山羊长跳最大起跳速度相对基础跳跃强度的倍率，26.3 默认值为 3.5714288。");
        goatRamCooldownMinTicks = config.getInt("goatRamCooldownMinTicks", CATEGORY_GAMEPLAY,
                600, 1, 72000, "普通山羊两次冲撞之间的最短冷却，单位为 tick；26.3 默认值为 600。");
        goatRamCooldownMaxTicks = Math.max(goatRamCooldownMinTicks,
                config.getInt("goatRamCooldownMaxTicks", CATEGORY_GAMEPLAY,
                        6000, 1, 72000, "普通山羊两次冲撞之间的最长冷却，单位为 tick；26.3 默认值为 6000。"));
        screamingGoatRamCooldownMinTicks = config.getInt("screamingGoatRamCooldownMinTicks",
                CATEGORY_GAMEPLAY, 100, 1, 72000,
                "尖叫山羊两次冲撞之间的最短冷却，单位为 tick；26.3 默认值为 100。");
        screamingGoatRamCooldownMaxTicks = Math.max(screamingGoatRamCooldownMinTicks,
                config.getInt("screamingGoatRamCooldownMaxTicks", CATEGORY_GAMEPLAY,
                        300, 1, 72000, "尖叫山羊两次冲撞之间的最长冷却，单位为 tick；26.3 默认值为 300。"));
        goatRamPrepareTicks = config.getInt("goatRamPrepareTicks", CATEGORY_GAMEPLAY,
                20, 0, 200, "山羊到达起跑点后低头准备冲撞的时间，单位为 tick；26.3 默认值为 20。");
        goatRamMinDistance = config.getInt("goatRamMinDistance", CATEGORY_GAMEPLAY,
                4, 1, 32, "山羊冲撞起跑点与目标之间的最短距离，26.3 默认值为 4 格。");
        goatRamMaxDistance = Math.max(goatRamMinDistance,
                config.getInt("goatRamMaxDistance", CATEGORY_GAMEPLAY,
                        7, 1, 32, "山羊冲撞起跑点与目标之间的最长距离，26.3 默认值为 7 格。"));
        goatRamSpeedMultiplier = config.getFloat("goatRamSpeedMultiplier", CATEGORY_GAMEPLAY,
                3.0F, 0.1F, 10.0F, "山羊正式冲撞阶段的移动速度倍率，26.3 默认值为 3.0。");
        goatAdultRamKnockback = config.getFloat("goatAdultRamKnockback", CATEGORY_GAMEPLAY,
                2.5F, 0.0F, 16.0F, "成年山羊冲撞的基础击退力，26.3 默认值为 2.5。");
        goatBabyRamKnockback = config.getFloat("goatBabyRamKnockback", CATEGORY_GAMEPLAY,
                1.0F, 0.0F, 16.0F, "幼年山羊冲撞的基础击退力，26.3 默认值为 1.0。");

        dripstoneGrowthChance = config.getFloat("dripstoneGrowthChance", CATEGORY_GROWTH,
                0.011377778F, 0.0F, 1.0F,
                "滴水石锥每次随机刻尝试自然生长的概率；26.3 默认值为 0.011377778。");
        dripstoneWaterTransferChance = config.getFloat("dripstoneWaterTransferChance", CATEGORY_GROWTH,
                0.17578125F, 0.0F, 1.0F,
                "钟乳石每次随机刻尝试把水滴入炼药锅的概率；26.3 默认值为 0.17578125。");
        dripstoneLavaTransferChance = config.getFloat("dripstoneLavaTransferChance", CATEGORY_GROWTH,
                0.05859375F, 0.0F, 1.0F,
                "钟乳石每次随机刻尝试把熔岩滴入炼药锅的概率；26.3 默认值为 0.05859375。");
        cauldronRainFillChance = config.getFloat("cauldronRainFillChance", CATEGORY_WORLDGEN,
                0.05F, 0.0F, 1.0F,
                "空炼药锅每次降水处理积累一级雨水的概率；26.3 默认值为 0.05。");
        cauldronSnowFillChance = config.getFloat("cauldronSnowFillChance", CATEGORY_WORLDGEN,
                0.1F, 0.0F, 1.0F,
                "空炼药锅或细雪炼药锅每次降雪处理积累一级细雪的概率；26.3 默认值为 0.1。");

        sweetBerryCommonRarity = config.getInt("sweetBerryCommonRarity", CATEGORY_WORLDGEN,
                32, 1, 10000, "普通针叶林与巨型针叶林生成甜浆果丛斑块的区块触发分母，26.3 默认为 32。");
        sweetBerryRareRarity = config.getInt("sweetBerryRareRarity", CATEGORY_WORLDGEN,
                384, 1, 10000, "积雪针叶林生成甜浆果丛斑块的区块触发分母，26.3 默认为 384。");
        sweetBerryPatchAttempts = config.getInt("sweetBerryPatchAttempts", CATEGORY_WORLDGEN,
                96, 0, 1000, "甜浆果丛斑块触发后的放置尝试次数，26.3 默认为 96。");
        sweetBerryHorizontalOffset = config.getInt("sweetBerryHorizontalOffset", CATEGORY_WORLDGEN,
                7, 0, 64, "甜浆果丛斑块水平三角分布的最大偏移，26.3 默认为 7。");
        sweetBerryVerticalOffset = config.getInt("sweetBerryVerticalOffset", CATEGORY_WORLDGEN,
                3, 0, 32, "甜浆果丛斑块垂直三角分布的最大偏移，26.3 默认为 3。");
        sweetBerryGrowthRoll = config.getInt("sweetBerryGrowthRoll", CATEGORY_GROWTH,
                5, 1, 1000, "甜浆果丛每次随机刻尝试生长的分母，默认与高版本的 1/5 尝试概率一致。");

        amethystGrowthRoll = config.getInt("amethystGrowthRoll", CATEGORY_GROWTH,
                5, 1, 1000, "紫水晶母岩每次随机刻尝试生长晶芽的分母，26.3 默认值为 5。");
        amethystGeodeRarity = config.getInt("amethystGeodeRarity", CATEGORY_WORLDGEN,
                24, 1, 100000, "紫水晶晶洞的区块触发分母，26.3 默认值为 24。");
        amethystGeodeMinY = config.getInt("amethystGeodeMinY", CATEGORY_WORLDGEN,
                -58, -64, 319, "紫水晶晶洞中心的最低生成高度，26.3 默认值为 -58。");
        amethystGeodeMaxY = config.getInt("amethystGeodeMaxY", CATEGORY_WORLDGEN,
                30, -64, 319, "紫水晶晶洞中心的最高生成高度，26.3 默认值为 30。");
        amethystGeodeMaxY = Math.max(amethystGeodeMinY, amethystGeodeMaxY);
        amethystGeodeLegacyMinY = config.getInt("amethystGeodeLegacyMinY", CATEGORY_WORLDGEN,
                16, 16, 240, "普通世界紫水晶晶洞中心的最低生成高度，不适用于洞穴与山崖世界。");
        amethystGeodeLegacyMaxY = config.getInt("amethystGeodeLegacyMaxY", CATEGORY_WORLDGEN,
                30, 16, 240, "普通世界紫水晶晶洞中心的最高生成高度，不适用于洞穴与山崖世界。");
        amethystGeodeLegacyMaxY = Math.max(amethystGeodeLegacyMinY, amethystGeodeLegacyMaxY);
        amethystGeodeOuterWallMin = config.getInt("amethystGeodeOuterWallMin", CATEGORY_WORLDGEN,
                4, 1, 20, "晶洞分布点到中心的最小外墙距离，26.3 默认值为 4。");
        amethystGeodeOuterWallMax = config.getInt("amethystGeodeOuterWallMax", CATEGORY_WORLDGEN,
                6, 1, 20, "晶洞分布点到中心的最大外墙距离，26.3 默认值为 6。");
        amethystGeodeOuterWallMax = Math.max(amethystGeodeOuterWallMin, amethystGeodeOuterWallMax);
        amethystGeodeDistributionMin = config.getInt("amethystGeodeDistributionMin", CATEGORY_WORLDGEN,
                3, 1, 20, "单个晶洞使用的最少分布点数量，26.3 默认值为 3。");
        amethystGeodeDistributionMax = config.getInt("amethystGeodeDistributionMax", CATEGORY_WORLDGEN,
                4, 1, 20, "单个晶洞使用的最多分布点数量，26.3 默认值为 4。");
        amethystGeodeDistributionMax = Math.max(amethystGeodeDistributionMin,
                amethystGeodeDistributionMax);
        amethystGeodePointOffsetMin = config.getInt("amethystGeodePointOffsetMin", CATEGORY_WORLDGEN,
                1, 0, 10, "晶洞分布点的最小形状偏移，26.3 默认值为 1。");
        amethystGeodePointOffsetMax = config.getInt("amethystGeodePointOffsetMax", CATEGORY_WORLDGEN,
                2, 0, 10, "晶洞分布点的最大形状偏移，26.3 默认值为 2。");
        amethystGeodePointOffsetMax = Math.max(amethystGeodePointOffsetMin, amethystGeodePointOffsetMax);
        amethystGeodeCrackChance = config.getFloat("amethystGeodeCrackChance", CATEGORY_WORLDGEN,
                0.95F, 0.0F, 1.0F, "紫水晶晶洞生成裂缝的概率，26.3 默认值为 0.95。");
        amethystGeodeBuddingChance = config.getFloat("amethystGeodeBuddingChance", CATEGORY_WORLDGEN,
                0.083F, 0.0F, 1.0F, "晶洞内层方块替换为紫水晶母岩的概率，26.3 默认值为 0.083。");
        amethystGeodeBudPlacementChance = config.getFloat("amethystGeodeBudPlacementChance",
                CATEGORY_WORLDGEN, 0.35F, 0.0F, 1.0F,
                "每个紫水晶母岩候选面生成晶芽或晶簇的概率，26.3 默认值为 0.35。");

        deepslateTransitionMinY = config.getInt("deepslateTransitionMinY", CATEGORY_WORLDGEN,
                0, -64, 319, "石头完全替换为深板岩的最高高度；默认在 Y=0 及以下全部使用深板岩。");
        deepCavesDimensionId = config.getInt("deepCavesDimensionId", CATEGORY_WORLDGEN,
                7452, 2, 32767, "深洞的维度 ID。客户端和服务端使用相同值，重启后生效。");
        deepslateTransitionMaxY = config.getInt("deepslateTransitionMaxY", CATEGORY_WORLDGEN,
                8, -64, 319, "石头与深板岩渐变过渡的最高高度；默认 Y=0 至 Y=8 逐渐减少深板岩。");
        deepslateTransitionMaxY = Math.max(deepslateTransitionMinY, deepslateTransitionMaxY);
        modernOreVeinSizePercent = config.getInt("modernOreVeinSizePercent", CATEGORY_WORLDGEN,
                100, 1, 1000, "现代矿脉和地下石材团簇尺寸的百分比；100 为 26.3 默认尺寸。");
        modernFossilRarity = config.getInt("modernFossilRarity", CATEGORY_WORLDGEN,
                64, 1, 100000, "ffd_cac 深层化石的区块触发分母；26.3 默认值为 64。");
        modernVillageGeneration = config.getBoolean("modernVillageGeneration", CATEGORY_WORLDGEN, true,
                "是否使用新版村庄布局。关闭后，新区块使用 1.12.2 或其他模组提供的村庄生成器。重启后生效。");
        paleGardenGenerationMode = FeatureMode.parse(config.getString("paleGardenGenerationMode", CATEGORY_WORLDGEN,
                "AUTO", "FFD 苍白之园生成。AUTO 优先使用已注册的 Pale Bloom 群系，ENABLED 启用 FFD 生成，"
                        + "DISABLED 关闭 FFD 生成。重启后影响新区块。"
                        + " / FFD Pale Garden generation. AUTO prefers Pale Bloom's registered biome, ENABLED uses FFD,"
                        + " and DISABLED stops FFD generation. Applies to new chunks after restart.",
                new String[]{"AUTO", "ENABLED", "DISABLED"}), FeatureMode.AUTO);
        modernVillageSpacing = config.getInt("modernVillageSpacing", CATEGORY_WORLDGEN,
                34, 9, 256, "ffd_cac 村庄随机扩散间距（区块）；26.3 默认值为 34，分离距离固定为 8。");
        cavesAndCliffsAdditionalBiomeCandidates = config.getStringList(
                "cavesAndCliffsAdditionalBiomeCandidates", CATEGORY_WORLDGEN, new String[0],
                "额外加入 ffd_cac 主世界候选池的群系注册名。仅用于未登记到 Forge 主世界群系表的群系，格式为模组ID:群系ID。");
        modernCoalUpperCount = oreCount(config, "modernCoalUpperCount", 30, "高层煤矿");
        modernCoalLowerCount = oreCount(config, "modernCoalLowerCount", 20, "低层煤矿");
        modernIronUpperCount = oreCount(config, "modernIronUpperCount", 90, "高层铁矿");
        modernIronMiddleCount = oreCount(config, "modernIronMiddleCount", 10, "中层铁矿");
        modernIronSmallCount = oreCount(config, "modernIronSmallCount", 10, "小型铁矿");
        modernGoldCount = oreCount(config, "modernGoldCount", 4, "金矿");
        modernGoldLowerMaxCount = oreCount(config, "modernGoldLowerMaxCount", 1, "底层额外金矿最大次数");
        modernGoldExtraCount = oreCount(config, "modernGoldExtraCount", 50, "恶地额外金矿");
        modernRedstoneCount = oreCount(config, "modernRedstoneCount", 4, "红石矿");
        modernRedstoneLowerCount = oreCount(config, "modernRedstoneLowerCount", 8, "底层额外红石矿");
        modernDiamondCount = oreCount(config, "modernDiamondCount", 7, "小型钻石矿");
        modernDiamondBuriedCount = oreCount(config, "modernDiamondBuriedCount", 4, "埋藏钻石矿");
        modernDiamondLargeRarity = config.getInt("modernDiamondLargeRarity", CATEGORY_WORLDGEN,
                9, 1, 100000, "大型钻石矿脉的区块触发分母；26.3 默认值为 9。");
        modernLapisCount = oreCount(config, "modernLapisCount", 2, "青金石矿");
        modernLapisBuriedCount = oreCount(config, "modernLapisBuriedCount", 4, "埋藏青金石矿");
        modernCopperCount = oreCount(config, "modernCopperCount", 16, "铜矿");
        modernCopperLargeCount = oreCount(config, "modernCopperLargeCount", 16, "滴水石洞穴大型铜矿");
        modernEmeraldCount = oreCount(config, "modernEmeraldCount", 100, "山地绿宝石矿");
        modernTuffCount = oreCount(config, "modernTuffCount", 2, "凝灰岩团簇");
        modernInfestedCount = oreCount(config, "modernInfestedCount", 14, "山地虫蚀石材");
        modernGraniteLowerCount = oreCount(config, "modernGraniteLowerCount", 2, "低层花岗岩团簇");
        modernGraniteUpperRarity = config.getInt("modernGraniteUpperRarity", CATEGORY_WORLDGEN,
                6, 1, 100000, "高层花岗岩团簇的区块触发分母；26.3 默认值为 6。");
        modernDioriteLowerCount = oreCount(config, "modernDioriteLowerCount", 2, "低层闪长岩团簇");
        modernDioriteUpperRarity = config.getInt("modernDioriteUpperRarity", CATEGORY_WORLDGEN,
                6, 1, 100000, "高层闪长岩团簇的区块触发分母；26.3 默认值为 6。");
        modernAndesiteLowerCount = oreCount(config, "modernAndesiteLowerCount", 2, "低层安山岩团簇");
        modernAndesiteUpperRarity = config.getInt("modernAndesiteUpperRarity", CATEGORY_WORLDGEN,
                6, 1, 100000, "高层安山岩团簇的区块触发分母；26.3 默认值为 6。");
        modernDirtCount = oreCount(config, "modernDirtCount", 7, "地下泥土团簇");
        modernGravelCount = oreCount(config, "modernGravelCount", 14, "地下沙砾团簇");

        glowSquidSpawnWeight = config.getInt("glowSquidSpawnWeight", CATEGORY_WORLDGEN,
                10, 0, 1000, "荧光鱿鱼生成权重，26.3 默认值为 10。");
        glowSquidMinGroupSize = config.getInt("glowSquidMinGroupSize", CATEGORY_WORLDGEN,
                4, 1, 64, "荧光鱿鱼生成群体的最小数量，26.3 默认值为 4。");
        glowSquidMaxGroupSize = config.getInt("glowSquidMaxGroupSize", CATEGORY_WORLDGEN,
                6, 1, 64, "荧光鱿鱼生成群体的最大数量，26.3 默认值为 6。");
        glowSquidMaxGroupSize = Math.max(glowSquidMinGroupSize, glowSquidMaxGroupSize);
        glowSquidDepthBelowSeaLevel = config.getInt("glowSquidDepthBelowSeaLevel", CATEGORY_WORLDGEN,
                33, 0, 255, "荧光鱿鱼最高生成位置低于海平面的格数，26.3 默认值为 33。");

        phantomSpawnMinIntervalSeconds = config.getInt("phantomSpawnMinIntervalSeconds",
                CATEGORY_WORLDGEN, 60, 1, 3600,
                "幻翼生成器两次检查之间的最短秒数，26.3 默认为 60 秒。");
        phantomSpawnMaxIntervalSeconds = config.getInt("phantomSpawnMaxIntervalSeconds",
                CATEGORY_WORLDGEN, 119, 1, 3600,
                "幻翼生成器两次检查之间的最长秒数，26.3 默认为 119 秒。");
        phantomInsomniaThresholdTicks = config.getInt("phantomInsomniaThresholdTicks",
                CATEGORY_WORLDGEN, 72000, 0, Integer.MAX_VALUE,
                "幻翼开始获得生成概率前所需的未休息时间，单位为 tick；26.3 默认为 72000 tick。");

        kelpColdNoiseRatio = config.getInt("kelpColdNoiseRatio", CATEGORY_WORLDGEN,
                120, 0, 1000, "海带普通与冷水海洋噪声密度比例，1.13.2 默认为 120。");
        kelpWarmNoiseRatio = config.getInt("kelpWarmNoiseRatio", CATEGORY_WORLDGEN,
                80, 0, 1000, "海带温水海洋噪声密度比例，1.13.2 默认为 80。");
        kelpNoiseScale = config.getInt("kelpNoiseScale", CATEGORY_WORLDGEN,
                80, 1, 10000, "海带噪声采样尺度，1.13.2 默认为 80。");
        kelpWorldgenMaxBodyHeight = config.getInt("kelpWorldgenMaxBodyHeight", CATEGORY_WORLDGEN,
                10, 0, 64, "海带世界生成时植株中段的最大高度；0 仅生成顶部，1.13.2 默认为 10。");
        kelpGrowthChance = config.getFloat("kelpGrowthChance", CATEGORY_GROWTH,
                0.14F, 0.0F, 1.0F, "海带每次随机刻生长的概率，1.13.2 默认为 0.14。");

        seagrassWarmAttempts = readSeagrassAttempts(config, "seagrassWarmAttempts", 80, "暖水海洋");
        seagrassNormalAttempts = readSeagrassAttempts(config, "seagrassNormalAttempts", 48, "普通海洋");
        seagrassColdAttempts = readSeagrassAttempts(config, "seagrassColdAttempts", 32, "冷水海洋");
        seagrassRiverAttempts = readSeagrassAttempts(config, "seagrassRiverAttempts", 48, "河流");
        seagrassSwampAttempts = readSeagrassAttempts(config, "seagrassSwampAttempts", 64, "沼泽");
        seagrassDeepWarmAttempts = readSeagrassAttempts(config, "seagrassDeepWarmAttempts", 80, "深暖水海洋");
        seagrassDeepAttempts = readSeagrassAttempts(config, "seagrassDeepAttempts", 48, "深海");
        seagrassDeepColdAttempts = readSeagrassAttempts(config, "seagrassDeepColdAttempts", 40, "深冷水海洋");

        seagrassWarmTallPercent = readTallPercent(config, "seagrassWarmTallPercent", 30, "暖水海洋");
        seagrassNormalTallPercent = readTallPercent(config, "seagrassNormalTallPercent", 30, "普通海洋");
        seagrassColdTallPercent = readTallPercent(config, "seagrassColdTallPercent", 30, "冷水海洋");
        seagrassRiverTallPercent = readTallPercent(config, "seagrassRiverTallPercent", 40, "河流");
        seagrassSwampTallPercent = readTallPercent(config, "seagrassSwampTallPercent", 60, "沼泽");
        seagrassDeepWarmTallPercent = readTallPercent(config, "seagrassDeepWarmTallPercent", 80, "深暖水海洋");
        seagrassDeepTallPercent = readTallPercent(config, "seagrassDeepTallPercent", 80, "深海");
        seagrassDeepColdTallPercent = readTallPercent(config, "seagrassDeepColdTallPercent", 80, "深冷水海洋");

        seaPickleRarity = config.getInt("seaPickleRarity", CATEGORY_WORLDGEN,
                16, 1, 10000, "暖水海洋中海泡菜区块生成触发概率的分母，1.13.2 默认为 16。");
        seaPickleWorldgenAttempts = config.getInt("seaPickleWorldgenAttempts", CATEGORY_WORLDGEN,
                20, 0, 1000, "海泡菜触发生成后进行的放置尝试次数，1.13.2 默认为 20。");
        seaPickleWorldgenOffsetRadius = config.getInt("seaPickleWorldgenOffsetRadius", CATEGORY_WORLDGEN,
                7, 0, 64, "海泡菜生成点相对区块内基点的三角分布半径，1.13.2 默认为 7。");
        seaPickleSpreadChanceRoll = config.getInt("seaPickleSpreadChanceRoll", CATEGORY_GROWTH,
                6, 1, 1000, "海泡菜使用骨粉时每个候选位置扩散成功概率的分母，26.3 默认为 6。");
        coralReefNoiseRatio = config.getInt("coralReefNoiseRatio", CATEGORY_WORLDGEN,
                20, 0, 1000, "暖水海洋珊瑚礁噪声密度比例，1.13.2 默认为 20。");
        coralReefNoiseScale = config.getInt("coralReefNoiseScale", CATEGORY_WORLDGEN,
                400, 1, 10000, "暖水海洋珊瑚礁噪声采样尺度，1.13.2 默认为 400。");

        dolphinSpawnWeight = config.getInt("dolphinSpawnWeight", CATEGORY_WORLDGEN,
                1, 0, 1000, "海豚在普通海洋中的生成权重；暖水与温水海洋会使用两倍权重，1.13.2 默认为 1。");
        dolphinMinGroupSize = config.getInt("dolphinMinGroupSize", CATEGORY_WORLDGEN,
                1, 1, 64, "海豚自然生成群体的最小数量，1.13.2 默认为 1。");
        dolphinMaxGroupSize = Math.max(dolphinMinGroupSize, config.getInt(
                "dolphinMaxGroupSize", CATEGORY_WORLDGEN, 2, 1, 64,
                "海豚自然生成群体的最大数量，1.13.2 默认为 2。"));
        drownedOceanSpawnWeight = config.getInt("drownedOceanSpawnWeight", CATEGORY_WORLDGEN,
                5, 0, 1000, "溺尸在海洋群系怪物生成表中的权重，26.3 默认为 5。");
        drownedRiverSpawnWeight = config.getInt("drownedRiverSpawnWeight", CATEGORY_WORLDGEN,
                100, 0, 1000, "溺尸在普通河流群系怪物生成表中的权重，26.3 默认为 100。");
        drownedFrozenRiverSpawnWeight = config.getInt("drownedFrozenRiverSpawnWeight", CATEGORY_WORLDGEN,
                1, 0, 1000, "溺尸在冻河群系怪物生成表中的权重，26.3 默认为 1。");
        drownedDripstoneCaveSpawnWeight = config.getInt("drownedDripstoneCaveSpawnWeight", CATEGORY_WORLDGEN,
                95, 0, 1000, "溺尸在滴水石洞穴本地怪物生成表中的权重，26.3 默认为 95。");

        turtleSpawnWeight = config.getInt("turtleSpawnWeight", CATEGORY_WORLDGEN,
                5, 0, 1000, "海龟在海滩生成的权重，26.3 默认为 5。");
        turtleMinGroupSize = config.getInt("turtleMinGroupSize", CATEGORY_WORLDGEN,
                2, 1, 64, "海龟生成群体最小数量，26.3 默认为 2。");
        turtleMaxGroupSize = config.getInt("turtleMaxGroupSize", CATEGORY_WORLDGEN,
                5, 1, 64, "海龟生成群体最大数量，26.3 默认为 5。");
        turtleEggHatchChance = config.getFloat("turtleEggHatchChance", CATEGORY_GROWTH,
                0.002F, 0.0F, 1.0F, "海龟蛋每次随机刻推进裂纹的概率，26.3 默认为 0.002。 ");

        axolotlSpawnCheckIntervalTicks = config.getInt("axolotlSpawnCheckIntervalTicks",
                CATEGORY_WORLDGEN, 400, 1, 72000,
                "美西螈自然生成器两次检查之间的 tick 数；默认 400，与高版本友好生物生成节奏一致。");
        axolotlSpawnAttemptsPerPlayer = config.getInt("axolotlSpawnAttemptsPerPlayer",
                CATEGORY_WORLDGEN, 16, 0, 128,
                "每名玩家每次美西螈生成检查选择繁茂洞穴位置的尝试次数。默认 16。");
        axolotlMinGroupSize = config.getInt("axolotlMinGroupSize", CATEGORY_WORLDGEN,
                4, 1, 64, "美西螈自然生成群体的最小数量，26.3 默认值为 4。");
        axolotlMaxGroupSize = Math.max(axolotlMinGroupSize, config.getInt(
                "axolotlMaxGroupSize", CATEGORY_WORLDGEN, 6, 1, 64,
                "美西螈自然生成群体的最大数量，26.3 默认值为 6。"));
        axolotlMobCap = config.getInt("axolotlMobCap", CATEGORY_WORLDGEN,
                5, 0, 256,
                "每 289 个有效区块允许自然存在的美西螈上限，26.3 默认值为 5；不占用 1.12 水生生物上限。");

        goatSpawnWeight = config.getInt("goatSpawnWeight", CATEGORY_WORLDGEN,
                5, 0, 1000, "山羊在现代山地群系中的生成权重，26.3 默认值为 5。");
        goatMinGroupSize = config.getInt("goatMinGroupSize", CATEGORY_WORLDGEN,
                1, 1, 64, "山羊自然生成群体的最小数量，26.3 默认值为 1。");
        goatMaxGroupSize = Math.max(goatMinGroupSize, config.getInt(
                "goatMaxGroupSize", CATEGORY_WORLDGEN, 3, 1, 64,
                "山羊自然生成群体的最大数量，26.3 默认值为 3。"));

        legacyCherryGroveGeneration = config.getBoolean("legacyCherryGroveGeneration", CATEGORY_WORLDGEN, true,
                "在非洞穴与山崖主世界的适宜山地生成樱花树林。修改后重启生效。");
        legacyMangroveSwampGeneration = config.getBoolean("legacyMangroveSwampGeneration", CATEGORY_WORLDGEN, true,
                "在普通主世界的温暖沼泽区域生成红树林沼泽。修改后重启生效。");
        legacyTrailRuinsGeneration = config.getBoolean("legacyTrailRuinsGeneration", CATEGORY_WORLDGEN, true,
                "在普通主世界的适宜群系生成古迹废墟。修改后重启生效。");
        extendedTrialChambersGeneration = config.getBoolean("extendedTrialChambersGeneration", CATEGORY_WORLDGEN, true,
                "在洞穴与山崖主世界生成试炼大厅。修改后重启生效。");
        deepCavesTrialChambersGeneration = config.getBoolean("deepCavesTrialChambersGeneration", CATEGORY_WORLDGEN, true,
                "在深洞维度生成试炼大厅。修改后重启生效。");
        legacyTrialChambersGeneration = config.getBoolean("legacyTrialChambersGeneration", CATEGORY_WORLDGEN, false,
                "在普通主世界生成试炼大厅。修改后重启生效。");
        beeNestAllowedLeaves = config.getStringList("beeNestAllowedLeaves", CATEGORY_WORLDGEN,
                DEFAULT_BEE_NEST_LEAVES.clone(),
                "允许生成天然蜂巢的树叶。支持 模组ID:方块ID、模组ID:方块ID@metadata、模组ID:方块ID[属性=值,属性=值]。修改后重启生效。");
        beeNestPlainsChance = config.getFloat("beeNestPlainsChance", CATEGORY_WORLDGEN,
                0.05F, 0.0F, 1.0F, "平原和向日葵平原中每棵合适树木生成蜂巢的概率，26.3 默认值为 0.05。");
        beeNestFlowerForestChance = config.getFloat("beeNestFlowerForestChance", CATEGORY_WORLDGEN,
                0.02F, 0.0F, 1.0F, "繁花森林中每棵合适树木生成蜂巢的概率，26.3 默认值为 0.02。");
        beeNestForestChance = config.getFloat("beeNestForestChance", CATEGORY_WORLDGEN,
                0.002F, 0.0F, 1.0F, "普通森林中每棵合适树木生成蜂巢的概率，26.3 默认值为 0.002。");
        beeNestMinBees = config.getInt("beeNestMinBees", CATEGORY_WORLDGEN,
                2, 0, 3, "自然生成蜂巢初始容纳蜜蜂的最小数量，26.3 默认值为 2。");
        beeNestMaxBees = Math.max(beeNestMinBees, config.getInt("beeNestMaxBees", CATEGORY_WORLDGEN,
                3, 0, 3, "自然生成蜂巢初始容纳蜜蜂的最大数量，26.3 默认值为 3。"));

        lushCaveMinY = config.getInt("lushCaveMinY", CATEGORY_WORLDGEN,
                8, 0, 255, "繁茂洞穴主生成带的最低 Y 坐标。1.12 无负高度，默认采用 Y=8-55。硫磺泉不在本项目移植范围内。");
        lushCaveMaxY = Math.max(lushCaveMinY, config.getInt("lushCaveMaxY", CATEGORY_WORLDGEN,
                55, 0, 255, "繁茂洞穴主生成带的最高 Y 坐标。1.12 无负高度，默认采用 Y=8-55。"));
        lushCaveRegionRarity = config.getInt("lushCaveRegionRarity", CATEGORY_WORLDGEN,
                24, 1, 10000, "每个 6x6 区块候选区域生成繁茂洞穴网络的触发分母，默认 1/24。");
        lushCaveCavernsPerRegion = config.getInt("lushCaveCavernsPerRegion", CATEGORY_WORLDGEN,
                1, 1, 16, "每个命中的 6x6 区块候选区域生成的独立连通洞穴网络数量。");
        lushCaveMinRadius = config.getInt("lushCaveMinRadius", CATEGORY_WORLDGEN,
                10, 2, 64, "繁茂洞穴洞室的最小水平半径。");
        lushCaveMaxRadius = Math.max(lushCaveMinRadius, config.getInt("lushCaveMaxRadius", CATEGORY_WORLDGEN,
                18, 2, 64, "繁茂洞穴洞室的最大水平半径。"));
        lushCaveMinVerticalRadius = config.getInt("lushCaveMinVerticalRadius", CATEGORY_WORLDGEN,
                8, 2, 32, "繁茂洞穴洞室的最小垂直半径。");
        lushCaveMaxVerticalRadius = Math.max(lushCaveMinVerticalRadius, config.getInt("lushCaveMaxVerticalRadius", CATEGORY_WORLDGEN,
                14, 2, 32, "繁茂洞穴洞室的最大垂直半径。"));
        lushCaveMinRegionRadius = config.getInt("lushCaveMinRegionRadius", CATEGORY_WORLDGEN,
                48, 16, 128, "繁茂洞穴地下群系区域的最小水平半径。区域内已有的原版洞穴也会获得繁茂装饰。");
        lushCaveMaxRegionRadius = Math.max(lushCaveMinRegionRadius,
                config.getInt("lushCaveMaxRegionRadius", CATEGORY_WORLDGEN,
                        72, 16, 128, "繁茂洞穴地下群系区域的最大水平半径。"));
        lushCaveMinBranches = config.getInt("lushCaveMinBranches", CATEGORY_WORLDGEN,
                4, 1, 16, "每个繁茂洞穴区域的最少连通分支数。" );
        lushCaveMaxBranches = Math.max(lushCaveMinBranches,
                config.getInt("lushCaveMaxBranches", CATEGORY_WORLDGEN,
                        7, 1, 16, "每个繁茂洞穴区域的最多连通分支数。"));
        lushCaveMinBranchLength = config.getInt("lushCaveMinBranchLength", CATEGORY_WORLDGEN,
                28, 8, 128, "繁茂洞穴连通分支的最小水平长度。" );
        lushCaveMaxBranchLength = Math.max(lushCaveMinBranchLength,
                config.getInt("lushCaveMaxBranchLength", CATEGORY_WORLDGEN,
                        52, 8, 128, "繁茂洞穴连通分支的最大水平长度。"));
        lushCaveMinTunnelRadius = config.getInt("lushCaveMinTunnelRadius", CATEGORY_WORLDGEN,
                3, 2, 16, "繁茂洞穴分支通道的最小半径。" );
        lushCaveMaxTunnelRadius = Math.max(lushCaveMinTunnelRadius,
                config.getInt("lushCaveMaxTunnelRadius", CATEGORY_WORLDGEN,
                        6, 2, 16, "繁茂洞穴分支通道的最大半径。"));
        lushCaveWaterPoolChance = config.getInt("lushCaveWaterPoolChance", CATEGORY_WORLDGEN,
                50, 0, 100, "繁茂洞穴黏土斑块生成浅水池的百分比。26.3 对应特征以等概率选择有水或无水版本。");
        lushCaveMossFloorAttempts = config.getInt("lushCaveMossFloorAttempts", CATEGORY_WORLDGEN,
                125, 0, 1000, "每个繁茂洞穴生成区域的地面苔藓装饰尝试次数，26.3 默认值为 125。");
        lushCaveMossCeilingAttempts = config.getInt("lushCaveMossCeilingAttempts", CATEGORY_WORLDGEN,
                125, 0, 1000, "每个繁茂洞穴生成区域的顶部苔藓装饰尝试次数，26.3 默认值为 125。");
        lushCaveTallGrassNoiseThreshold = config.getFloat("lushCaveTallGrassNoiseThreshold",
                CATEGORY_WORLDGEN, -0.8F, -1.0F, 1.0F,
                "繁茂洞穴地表高草斑块的群系信息噪声阈值，26.3 默认值为 -0.8；低于阈值时不生成。");
        lushCaveTallGrassAboveNoiseCount = config.getInt("lushCaveTallGrassAboveNoiseCount",
                CATEGORY_WORLDGEN, 7, 0, 256,
                "噪声达到阈值时，每个源区块的高草斑块候选次数，26.3 默认值为 7。");
        lushCaveTallGrassRarity = config.getInt("lushCaveTallGrassRarity", CATEGORY_WORLDGEN,
                32, 1, 10000, "每个高草斑块候选通过稀有度筛选的分母，26.3 默认值为 32。");
        lushCaveTallGrassPatchAttempts = config.getInt("lushCaveTallGrassPatchAttempts",
                CATEGORY_WORLDGEN, 96, 0, 4000,
                "每个繁茂洞穴地表高草斑块的放置尝试次数，26.3 默认值为 96。");
        lushCaveTallGrassHorizontalOffset = config.getInt("lushCaveTallGrassHorizontalOffset",
                CATEGORY_WORLDGEN, 7, 0, 64,
                "繁茂洞穴地表高草斑块的三角分布水平偏移半径，26.3 默认值为 7。");
        lushCaveTallGrassVerticalOffset = config.getInt("lushCaveTallGrassVerticalOffset",
                CATEGORY_WORLDGEN, 3, 0, 32,
                "繁茂洞穴地表高草斑块的三角分布垂直偏移半径，26.3 默认值为 3。");
        lushCaveMossPatchMinRadius = config.getInt("lushCaveMossPatchMinRadius", CATEGORY_WORLDGEN,
                4, 1, 32, "繁茂洞穴苔藓斑块的最小基础半径，26.3 默认范围为 4-7，实际生成时再加 1。");
        lushCaveMossPatchMaxRadius = Math.max(lushCaveMossPatchMinRadius,
                config.getInt("lushCaveMossPatchMaxRadius", CATEGORY_WORLDGEN,
                        7, 1, 32, "繁茂洞穴苔藓斑块的最大基础半径，26.3 默认范围为 4-7，实际生成时再加 1。"));
        lushCaveMossPatchVerticalRange = config.getInt("lushCaveMossPatchVerticalRange", CATEGORY_WORLDGEN,
                5, 1, 32, "苔藓斑块逐列寻找洞穴表面的垂直范围，26.3 默认值为 5。");
        lushCaveMossCeilingMinDepth = config.getInt("lushCaveMossCeilingMinDepth", CATEGORY_WORLDGEN,
                1, 1, 16, "顶部苔藓斑块的最小替换深度，26.3 默认范围为 1-2。");
        lushCaveMossCeilingMaxDepth = Math.max(lushCaveMossCeilingMinDepth,
                config.getInt("lushCaveMossCeilingMaxDepth", CATEGORY_WORLDGEN,
                        2, 1, 16, "顶部苔藓斑块的最大替换深度，26.3 默认范围为 1-2。"));
        lushCaveMossEdgeColumnChance = config.getFloat("lushCaveMossEdgeColumnChance", CATEGORY_WORLDGEN,
                0.3F, 0.0F, 1.0F, "苔藓斑块非角落边缘列的保留概率，26.3 默认值为 0.3。");
        lushCaveMossFloorVegetationChance = config.getFloat("lushCaveMossFloorVegetationChance", CATEGORY_WORLDGEN,
                0.8F, 0.0F, 1.0F, "地面苔藓表面生成植被的概率，26.3 默认值为 0.8。");
        lushCaveMossCeilingVineChance = config.getFloat("lushCaveMossCeilingVineChance", CATEGORY_WORLDGEN,
                0.08F, 0.0F, 1.0F, "顶部苔藓表面生成洞穴藤蔓的概率，26.3 默认值为 0.08。");
        lushCaveClayAttempts = config.getInt("lushCaveClayAttempts", CATEGORY_WORLDGEN,
                62, 0, 1000, "每个繁茂洞穴生成区域的黏土与垂滴叶斑块尝试次数，26.3 默认值为 62。");
        lushCaveVineAttempts = config.getInt("lushCaveVineAttempts", CATEGORY_WORLDGEN,
                188, 0, 1000, "每个繁茂洞穴生成区域的洞穴藤蔓装饰尝试次数，26.3 默认值为 188。");
        lushCaveSporeBlossomAttempts = config.getInt("lushCaveSporeBlossomAttempts", CATEGORY_WORLDGEN,
                25, 0, 1000, "每个繁茂洞穴生成区域的孢子花装饰尝试次数，26.3 默认值为 25。");
        lushCaveGlowLichenMinAttempts = config.getInt("lushCaveGlowLichenMinAttempts", CATEGORY_WORLDGEN,
                104, 0, 4000, "每个繁茂洞穴区块的发光地衣最少尝试次数，26.3 默认范围为 104-157。");
        lushCaveGlowLichenMaxAttempts = Math.max(lushCaveGlowLichenMinAttempts,
                config.getInt("lushCaveGlowLichenMaxAttempts", CATEGORY_WORLDGEN,
                        157, 0, 4000, "每个繁茂洞穴区块的发光地衣最多尝试次数，26.3 默认范围为 104-157。"));
        lushCaveGlowLichenSearchRange = config.getInt("lushCaveGlowLichenSearchRange", CATEGORY_WORLDGEN,
                20, 1, 64, "发光地衣特征寻找可附着位置的最大距离，26.3 默认值为 20。");
        lushCaveGlowLichenSpreadChance = config.getFloat("lushCaveGlowLichenSpreadChance", CATEGORY_WORLDGEN,
                0.5F, 0.0F, 1.0F, "自然生成的发光地衣额外扩散一次的概率，26.3 默认值为 0.5。");
        lushCaveClassicVineAttempts = config.getInt("lushCaveClassicVineAttempts", CATEGORY_WORLDGEN,
                256, 0, 4000, "每个繁茂洞穴区块的普通藤蔓尝试次数，26.3 默认值为 256。");
        lushCaveAzaleaTreeMin = config.getInt("lushCaveAzaleaTreeMin", CATEGORY_WORLDGEN,
                1, 0, 64, "每个繁茂洞穴生成区域的杜鹃树最少尝试次数，26.3 默认范围为 1-2。");
        lushCaveAzaleaTreeMax = Math.max(lushCaveAzaleaTreeMin, config.getInt("lushCaveAzaleaTreeMax", CATEGORY_WORLDGEN,
                2, 0, 64, "每个繁茂洞穴生成区域的杜鹃树最多尝试次数，26.3 默认范围为 1-2。"));
        lushCaveRootColumnMaxHeight = config.getInt("lushCaveRootColumnMaxHeight", CATEGORY_WORLDGEN,
                100, 1, 255, "缠根杜鹃树从洞穴顶部向上寻找树木落点的最大高度，26.3 默认值为 100。" );
        lushCaveRootPlacementAttempts = config.getInt("lushCaveRootPlacementAttempts", CATEGORY_WORLDGEN,
                20, 1, 256, "缠根泥土在根系每一层的放置尝试次数，26.3 默认值为 20。" );
        lushCaveRootRadius = config.getInt("lushCaveRootRadius", CATEGORY_WORLDGEN,
                3, 1, 64, "缠根泥土围绕根系中心的随机分布半径，26.3 默认值为 3。" );
        lushCaveHangingRootPlacementAttempts = config.getInt("lushCaveHangingRootPlacementAttempts", CATEGORY_WORLDGEN,
                20, 1, 256, "每套根系在洞穴侧放置垂根的尝试次数，26.3 默认值为 20。" );
        lushCaveHangingRootRadius = config.getInt("lushCaveHangingRootRadius", CATEGORY_WORLDGEN,
                3, 1, 64, "垂根围绕洞穴侧根系起点的随机分布半径，26.3 默认值为 3。" );
        lushCaveHangingRootsVerticalSpan = config.getInt("lushCaveHangingRootsVerticalSpan", CATEGORY_WORLDGEN,
                2, 1, 16, "垂根围绕洞穴侧根系起点的垂直随机跨度，26.3 默认值为 2。" );
        lushCaveRequiredVerticalSpaceForTree = config.getInt("lushCaveRequiredVerticalSpaceForTree", CATEGORY_WORLDGEN,
                3, 1, 64, "缠根杜鹃树候选落点必须具备的垂直空间，26.3 默认值为 3。" );
        lushCaveAllowedVerticalWaterForTree = config.getInt("lushCaveAllowedVerticalWaterForTree", CATEGORY_WORLDGEN,
                2, 1, 64, "缠根杜鹃树候选落点允许的垂直水层高度，26.3 默认值为 2。" );
        lushCaveClayPatchMinRadius = config.getInt("lushCaveClayPatchMinRadius", CATEGORY_WORLDGEN,
                4, 1, 32, "繁茂洞穴黏土斑块的最小水平半径，26.3 默认范围为 4-7。");
        lushCaveClayPatchMaxRadius = Math.max(lushCaveClayPatchMinRadius, config.getInt("lushCaveClayPatchMaxRadius", CATEGORY_WORLDGEN,
                7, 1, 32, "繁茂洞穴黏土斑块的最大水平半径，26.3 默认范围为 4-7。"));
        lushCaveClayPatchDepth = config.getInt("lushCaveClayPatchDepth", CATEGORY_WORLDGEN,
                3, 1, 16, "繁茂洞穴黏土斑块的向下覆盖深度，26.3 默认值为 3。");
        lushCaveDryClayVerticalRange = config.getInt("lushCaveDryClayVerticalRange", CATEGORY_WORLDGEN,
                2, 1, 32, "无水黏土斑块逐列寻找洞穴地面的垂直范围，26.3 默认值为 2。");
        lushCaveWaterClayVerticalRange = config.getInt("lushCaveWaterClayVerticalRange", CATEGORY_WORLDGEN,
                5, 1, 32, "含水黏土池逐列寻找洞穴地面的垂直范围，26.3 默认值为 5。");
        lushCaveClayExtraBottomChance = config.getFloat("lushCaveClayExtraBottomChance", CATEGORY_WORLDGEN,
                0.8F, 0.0F, 1.0F, "黏土斑块额外向下替换一层的概率，26.3 默认值为 0.8。");
        lushCaveClayEdgeColumnChance = config.getFloat("lushCaveClayEdgeColumnChance", CATEGORY_WORLDGEN,
                0.7F, 0.0F, 1.0F, "黏土斑块非角落边缘列的保留概率，26.3 默认值为 0.7。");
        lushCaveDryDripleafChance = config.getInt("lushCaveDryDripleafChance", CATEGORY_WORLDGEN,
                5, 0, 100, "无水黏土斑块中每个候选位置生成垂滴叶的百分比，26.3 默认值为 5。");
        lushCaveWaterDripleafChance = config.getInt("lushCaveWaterDripleafChance", CATEGORY_WORLDGEN,
                10, 0, 100, "浅水黏土斑块中每个候选位置生成垂滴叶的百分比，26.3 默认值为 10。");
        glowLichenSurfaceOffset = config.getInt("glowLichenSurfaceOffset", CATEGORY_WORLDGEN,
                13, 0, 255, "发光地衣候选位置必须低于当地海床或地表的最小格数，26.3 默认值为 13。");
        dripstoneLargeMinAttempts = config.getInt("dripstoneLargeMinAttempts", CATEGORY_WORLDGEN,
                10, 0, 4000, "每个滴水石洞穴区块生成大型滴水石的最少尝试次数，26.3 默认范围为 10-48。");
        dripstoneLargeMaxAttempts = Math.max(dripstoneLargeMinAttempts,
                config.getInt("dripstoneLargeMaxAttempts", CATEGORY_WORLDGEN,
                        48, 0, 4000, "每个滴水石洞穴区块生成大型滴水石的最多尝试次数，26.3 默认范围为 10-48。"));
        dripstoneClusterMinAttempts = config.getInt("dripstoneClusterMinAttempts", CATEGORY_WORLDGEN,
                48, 0, 4000, "每个滴水石洞穴区块生成滴水石簇的最少尝试次数，26.3 默认范围为 48-96。");
        dripstoneClusterMaxAttempts = Math.max(dripstoneClusterMinAttempts,
                config.getInt("dripstoneClusterMaxAttempts", CATEGORY_WORLDGEN,
                        96, 0, 4000, "每个滴水石洞穴区块生成滴水石簇的最多尝试次数，26.3 默认范围为 48-96。"));
        dripstonePointedMinAttempts = config.getInt("dripstonePointedMinAttempts", CATEGORY_WORLDGEN,
                192, 0, 4000, "每个滴水石洞穴区块生成零散滴水石锥的最少尝试次数，26.3 默认范围为 192-256。");
        dripstonePointedMaxAttempts = Math.max(dripstonePointedMinAttempts,
                config.getInt("dripstonePointedMaxAttempts", CATEGORY_WORLDGEN,
                        256, 0, 4000, "每个滴水石洞穴区块生成零散滴水石锥的最多尝试次数，26.3 默认范围为 192-256。"));

        modernNetherGenerationMode = FeatureMode.parse(config.getString("modernNetherGenerationMode", CATEGORY_WORLDGEN,
                "AUTO", "现代下界生成：ENABLED 使用现代生成器；DISABLED 使用原生成器；AUTO 为新下界采用现代生成器，并与已有下界区块和下界 API 生成器衔接。", new String[]{"ENABLED", "DISABLED", "AUTO"}), FeatureMode.AUTO);
        netherForestBiomeNoiseScale = config.getInt("netherForestBiomeNoiseScale", CATEGORY_WORLDGEN,
                192, 32, 4096, "原下界生成器的绯红森林与诡异森林区域噪声水平尺度。");
        netherForestBiomeThreshold = config.getFloat("netherForestBiomeThreshold", CATEGORY_WORLDGEN,
                0.20F, 0.0F, 1.0F, "区域噪声达到此阈值时生成绯红或诡异森林。数值越小，两种森林越常见。");
        crimsonForestVegetationAttempts = config.getInt("crimsonForestVegetationAttempts", CATEGORY_WORLDGEN,
                6, 0, 1000, "每个绯红森林洞穴层的植被特征尝试次数，26.3 默认值为 6。");
        crimsonFungiAttempts = config.getInt("crimsonFungiAttempts", CATEGORY_WORLDGEN,
                8, 0, 1000, "每个绯红森林洞穴层的巨型菌特征尝试次数，26.3 默认值为 8。");
        warpedForestVegetationAttempts = config.getInt("warpedForestVegetationAttempts", CATEGORY_WORLDGEN,
                5, 0, 1000, "每个诡异森林洞穴层的植被特征尝试次数，26.3 默认值为 5。");
        warpedFungiAttempts = config.getInt("warpedFungiAttempts", CATEGORY_WORLDGEN,
                8, 0, 1000, "每个诡异森林洞穴层的巨型菌特征尝试次数，26.3 默认值为 8。");
        netherSproutsAttempts = config.getInt("netherSproutsAttempts", CATEGORY_WORLDGEN,
                4, 0, 1000, "每个诡异森林洞穴层的下界苗特征尝试次数，26.3 默认值为 4。");
        netherHugeFungusChanceRoll = config.getInt("netherHugeFungusChanceRoll", CATEGORY_WORLDGEN,
                1, 1, 1000, "菌类生成尝试执行巨大菌生成的概率分母，26.3 默认每次都尝试，因此为 1。");
        netherVegetationSpreadWidth = config.getInt("netherVegetationSpreadWidth", CATEGORY_WORLDGEN,
                8, 1, 64, "下界森林植被和下界苗特征的水平扩散宽度，内部尝试次数为宽度平方；26.3 默认值为 8。");
        netherVegetationSpreadHeight = config.getInt("netherVegetationSpreadHeight", CATEGORY_WORLDGEN,
                4, 1, 32, "下界森林植被和下界苗特征的垂直扩散高度，26.3 默认值为 4。");
        weepingVinesAttempts = config.getInt("weepingVinesAttempts", CATEGORY_WORLDGEN,
                10, 0, 1000, "每个绯红森林区块的垂泪藤特征尝试次数，26.3 默认值为 10。");
        weepingVinesWartPatchAttempts = config.getInt("weepingVinesWartPatchAttempts", CATEGORY_WORLDGEN,
                200, 0, 4000, "单次垂泪藤特征扩散下界疣块的尝试次数，26.3 默认值为 200。");
        weepingVinesColumnAttempts = config.getInt("weepingVinesColumnAttempts", CATEGORY_WORLDGEN,
                100, 0, 4000, "单次垂泪藤特征生成藤蔓列的尝试次数，26.3 默认值为 100。");
        twistingVinesAttempts = config.getInt("twistingVinesAttempts", CATEGORY_WORLDGEN,
                10, 0, 1000, "每个诡异森林区块的扭曲藤特征尝试次数，26.3 默认值为 10。");
        twistingVinesSpreadWidth = config.getInt("twistingVinesSpreadWidth", CATEGORY_WORLDGEN,
                8, 1, 64, "扭曲藤特征的水平扩散宽度，内部尝试次数为宽度平方；26.3 默认值为 8。");
        twistingVinesSpreadHeight = config.getInt("twistingVinesSpreadHeight", CATEGORY_WORLDGEN,
                4, 1, 32, "扭曲藤特征的垂直扩散高度，26.3 默认值为 4。");
        twistingVinesMaxHeight = config.getInt("twistingVinesMaxHeight", CATEGORY_WORLDGEN,
                8, 1, 64, "扭曲藤特征单列的基础最大高度，26.3 默认值为 8。");

        if (!isCategoryEnabled("nether_update.generation")) modernNetherGenerationMode = FeatureMode.DISABLED;
        if (!isCategoryEnabled("garden_awakens.generation")) paleGardenGenerationMode = FeatureMode.DISABLED;
        migrateLegacyDefaults(config, loadedConfigVersion);
        reloadDrownedTransformationRules();
        FFDPowderSnowEvents.reloadConfig();
        configVersion.set(CURRENT_CONFIG_VERSION);
        boolean bilingualCommentsChanged = applyBilingualComments(config);

        if (config.hasChanged() || bilingualCommentsChanged) {
            config.save();
        }
        FFDCompat.refreshRegistries();
        configurationRevision++;
    }

    public static Map<ResourceLocation, ResourceLocation> parseDrownedTransformationTargets(
        String[] entries) {
        Map<ResourceLocation, ResourceLocation> targets = new Object2ObjectOpenHashMap<>();
        if (entries == null) {
            return targets;
        }
        for (String entry : entries) {
            if (entry == null) {
                continue;
            }
            String[] parts = entry.split(";", -1);
            if (parts.length != 2) {
                continue;
            }
            ResourceLocation source = parseEntityId(parts[0]);
            ResourceLocation target = parseEntityId(parts[1]);
            if (source != null && target != null && !source.equals(target)) {
                targets.put(source, target);
            }
        }
        for (ResourceLocation start : targets.keySet().toArray(new ResourceLocation[0])) {
            Object2IntOpenHashMap<ResourceLocation> visited = new Object2IntOpenHashMap<>();
            visited.defaultReturnValue(-1);
            ResourceLocation current = start;
            int order = 0;
            while (current != null && targets.containsKey(current)) {
                int previous = visited.put(current, order++);
                if (previous >= 0) {
                    for (ObjectIterator<Object2IntMap.Entry<ResourceLocation>> it =
                            visited.object2IntEntrySet().fastIterator(); it.hasNext(); ) {
                        Object2IntMap.Entry<ResourceLocation> entry = it.next();
                        if (entry.getIntValue() >= previous) {
                            targets.remove(entry.getKey());
                        }
                    }
                    break;
                }
                current = targets.get(current);
            }
        }
        return targets;
    }

    public static boolean isRawOreMaterialEnabled(String material) {
        if (material == null) {
            return false;
        }
        return rawOreMaterialStates.getBoolean(material.trim().toLowerCase(Locale.ROOT));
    }

    public static boolean isConduitFrameBlock(IBlockState state) {
        if (state == null || state.getBlock() == null
                || state.getBlock().getRegistryName() == null
                || conduitFrameBlocks == null) {
            return false;
        }
        ResourceLocation registryName = state.getBlock().getRegistryName();
        int metadata;
        try {
            metadata = state.getBlock().getMetaFromState(state);
        } catch (RuntimeException ignored) {
            metadata = -1;
        }
        for (String entry : conduitFrameBlocks) {
            if (entry == null) {
                continue;
            }
            String value = entry.trim();
            if (value.isEmpty()) {
                continue;
            }
            int separator = value.lastIndexOf(':');
            String id = value;
            int requestedMetadata = metadata;
            if (separator > 0 && separator < value.length() - 1) {
                String suffix = value.substring(separator + 1).trim();
                try {
                    requestedMetadata = Integer.parseInt(suffix);
                    id = value.substring(0, separator).trim();
                } catch (NumberFormatException ignored) {
                }
            }
            ResourceLocation configured;
            try {
                configured = new ResourceLocation(id);
            } catch (IllegalArgumentException ignored) {
                continue;
            }
            Block configuredBlock = ForgeRegistries.BLOCKS.getValue(configured);
            if (configuredBlock != state.getBlock()) {
                continue;
            }
            if (requestedMetadata == metadata) {
                return true;
            }
        }
        return false;
    }

    public static boolean isConfiguredEntity(String[] entries, Entity entity) {
        if (entries == null || entity == null) {
            return false;
        }
        ResourceLocation id = EntityList.getKey(entity);
        if (id == null) {
            return false;
        }
        String normalized = id.toString().toLowerCase(Locale.ROOT);
        for (String entry : entries) {
            if (entry != null && normalized.equals(entry.trim().toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    public static boolean isConfiguredItem(String[] entries, ItemStack stack) {
        if (entries == null || stack == null || stack.isEmpty()
                || stack.getItem() == null || stack.getItem().getRegistryName() == null) {
            return false;
        }
        int metadata = stack.getMetadata();
        for (String entry : entries) {
            if (entry == null) {
                continue;
            }
            String value = entry.trim();
            if (value.isEmpty()) {
                continue;
            }
            int separator = value.lastIndexOf(':');
            String configuredId = value;
            int requestedMetadata = metadata;
            if (separator > 0 && separator < value.length() - 1) {
                String suffix = value.substring(separator + 1).trim();
                try {
                    requestedMetadata = Integer.parseInt(suffix);
                    configuredId = value.substring(0, separator).trim();
                } catch (NumberFormatException ignored) {
                }
            }
            ResourceLocation configured;
            try {
                configured = new ResourceLocation(configuredId);
            } catch (IllegalArgumentException ignored) {
                continue;
            }
            Item configuredItem = ForgeRegistries.ITEMS.getValue(configured);
            if (configuredItem == stack.getItem()
                    && requestedMetadata == metadata) {
                return true;
            }
        }
        return false;
    }

    public static ResourceLocation getDrownedTransformationTarget(Entity entity) {
        if (entity == null) {
            return null;
        }
        ResourceLocation source = EntityList.getKey(entity);
        ResourceLocation target = source == null ? null : drownedTransformationTargets.get(source);
        Class<? extends Entity> targetClass = target == null ? null : EntityList.getClass(target);
        return targetClass != null && EntityLivingBase.class.isAssignableFrom(targetClass)
                ? target : null;
    }

    public static boolean isTurtleEntity(Entity entity) {
        if (entity == null) {
            return false;
        }
        ResourceLocation id = EntityList.getKey(entity);
        if (id == null) {
            return false;
        }
        String path = id.getResourcePath();
        return "turtle".equals(path) || "sea_turtle".equals(path);
    }

    public static boolean isFluidAllowed(Fluid fluid) {
        if (!isWaterloggingEnabled() || fluid == null || fluid.getBlock() == null) {
            return false;
        }
        FluidloggingScope scope = fluidloggingScope == null
                ? FluidloggingScope.WATER : fluidloggingScope;
        if (scope == FluidloggingScope.WATER) {
            return fluid == FluidRegistry.WATER;
        }
        if (scope == FluidloggingScope.ALL_FLUIDS) {
            return true;
        }
        boolean listed = isFluidListed(fluid);
        return (scope == FluidloggingScope.WHITELIST) == listed;
    }

    public static boolean isFluidListed(Fluid fluid) {
        if (fluidloggingFluidList == null) {
            return false;
        }
        String fluidName = fluid.getName();
        String blockName = fluid.getBlock() == null || fluid.getBlock().getRegistryName() == null
                ? null : fluid.getBlock().getRegistryName().toString();
        for (String entry : fluidloggingFluidList) {
            if (entry == null) {
                continue;
            }
            String normalized = entry.trim();
            if (normalized.equalsIgnoreCase(fluidName)
                || normalized.equalsIgnoreCase(blockName)) {
                return true;
            }
        }
        return false;
    }

    public static Set<String> parseChiseledBookshelfBooks(String[] entries) {
        return Arrays.stream(entries).map(String::trim).collect(Collectors.toCollection(ObjectOpenHashSet::new));
    }

    public static boolean isWaterloggingEnabled() {
        FeatureMode mode = waterloggingMode;
        return mode != FeatureMode.DISABLED && (mode != FeatureMode.AUTO || !FFDCompat.isFluidloggedApiLoaded());
    }

    public static boolean isAquaAcrobaticsCompatibilityEnabled() {
        if (!FFDCompat.isAquaAcrobaticsLoaded()) {
            return false;
        }
        return aquaAcrobaticsMode == FeatureMode.ENABLED
            || aquaAcrobaticsMode == FeatureMode.AUTO;
    }

    public static boolean isAdditionalWaterloggingBlock(Block block) {
        BlockNames index = globalBlockNames;
        if (index == null || index.source != waterloggingAdditionalBlocks) {
            refreshWaterloggingBlocks();
            index = globalBlockNames;
        }
        return index.contains(block);
    }

    public static synchronized long refreshWaterloggingBlocks() {
        String[] source = waterloggingAdditionalBlocks;
        BlockNames index = globalBlockNames;
        boolean changed = index == null || !Arrays.equals(index.snapshot, source);
        if (changed || index.source != source) globalBlockNames = new BlockNames(source);
        if (changed) blockNamesRevision++;
        return blockNamesRevision;
    }

    public static synchronized void receiveFluidPolicy(World world, NBTTagCompound policy) {
        if (!world.isRemote) return;
        RemotePolicy previous = remoteFluidPolicies.get(world);
        if (previous == null || !previous.source.equals(policy)) {
            remoteFluidPolicies.put(world, new RemotePolicy(policy));
        }
    }

    public static synchronized NBTTagCompound fluidPolicy() {
        refreshWaterloggingBlocks();
        NBTTagCompound policy = new NBTTagCompound();
        policy.setBoolean("Enabled", isWaterloggingEnabled());
        policy.setString("Scope", fluidloggingScope == null ? "WATER" : fluidloggingScope.name());
        NBTTagList blocks = new NBTTagList();
        for (String value : globalBlockNames.snapshot)
            blocks.appendTag(new NBTTagString(value));
        policy.setTag("Blocks", blocks);
        NBTTagList fluids = new NBTTagList();
        for (String value : fluidloggingFluidList)
            fluids.appendTag(new NBTTagString(value));
        policy.setTag("Fluids", fluids);
        return policy;
    }

    private static RemotePolicy remotePolicy(IBlockAccess access) {
        if (access instanceof FFDStoredFluidStates.Page) return null;
        World world = FFDFluidloggedData.resolveWorld(access);
        return world == null || !world.isRemote ? null : remoteFluidPolicies.get(world);
    }

    public static synchronized boolean isAdditionalWaterloggingBlock(IBlockAccess access, Block block) {
        RemotePolicy policy = remotePolicy(access);
        return policy == null ? isAdditionalWaterloggingBlock(block) : policy.enabled && policy.blocks.contains(block);
    }

    public static synchronized boolean isFluidAllowed(IBlockAccess access, Fluid fluid) {
        RemotePolicy policy = remotePolicy(access);
        if (policy == null) return isFluidAllowed(fluid);
        if (!policy.enabled || fluid == null || fluid.getBlock() == null) return false;
        if (policy.scope == FluidloggingScope.WATER) return fluid == FluidRegistry.WATER;
        if (policy.scope == FluidloggingScope.ALL_FLUIDS) return true;
        String fluidName = fluid.getName();
        String blockName = String.valueOf(fluid.getBlock().getRegistryName());
        for (String name : policy.fluids) {
            if (name.equalsIgnoreCase(fluidName) || name.equalsIgnoreCase(blockName)) {
                return policy.scope == FluidloggingScope.WHITELIST;
            }
        }
        return policy.scope == FluidloggingScope.BLACKLIST;
    }

    public static synchronized void allowMigratedFluid(Block host, Fluid fluid)
            throws IOException {
        if (configurationFile == null) {
            throw new IOException("Configuration path is unavailable");
        }
        ObjectLinkedOpenHashSet<String> blocks =
            new ObjectLinkedOpenHashSet<>(Arrays.asList(waterloggingAdditionalBlocks));
        if (!WaterloggedBlockApi
                .canBeWaterlogged(host.getDefaultState())) {
            blocks.add(host.getRegistryName().toString());
        }
        ObjectArrayList<String> fluids = new ObjectArrayList<>(Arrays.asList(fluidloggingFluidList));
        FluidloggingScope scope = fluidloggingScope == null
                ? FluidloggingScope.WATER : fluidloggingScope;
        if (scope == FluidloggingScope.WATER && fluid != FluidRegistry.WATER) {
            scope = FluidloggingScope.WHITELIST;
            fluids.clear();
            fluids.add("water");
            fluids.add(fluid.getName());
        } else if (scope == FluidloggingScope.WHITELIST && !isFluidListed(fluid)) {
            fluids.add(fluid.getName());
        } else if (scope == FluidloggingScope.BLACKLIST) {
            String blockName = fluid.getBlock().getRegistryName().toString();
            Object[] names = fluids.elements();
            int kept = 0;
            int count = fluids.size();
            for (int i = 0; i < count; i++) {
                String name = ((String) names[i]).trim();
                if (!name.equalsIgnoreCase(fluid.getName()) && !name.equalsIgnoreCase(blockName)) {
                    names[kept++] = names[i];
                }
            }
            fluids.size(kept);
        }
        String[] blockNames = blocks.toArray(new String[0]);
        String[] fluidNames = fluids.toArray(new String[0]);
        Path target = configurationFile.toPath().toAbsolutePath();
        Path staged = Files.createTempFile(
                target.getParent(), "ffd-migration-", ".cfg");
        try {
        if (Files.exists(target)) Files.copy(target, staged,
                StandardCopyOption.REPLACE_EXISTING);
        Configuration config = new FFDConfiguration(staged.toFile());
        config.get(CATEGORY_FEATURES, "waterloggingAdditionalBlocks", new String[0])
                .set(blockNames);
        config.get(CATEGORY_FEATURES, "fluidloggingScope", "WATER").set(scope.name());
        config.get(CATEGORY_FEATURES, "fluidloggingFluidList", new String[0])
                .set(fluidNames);
        if (waterloggingMode == FeatureMode.DISABLED) {
            config.get(CATEGORY_FEATURES, "waterloggingMode", "AUTO").set("AUTO");
        }
        config.save();
        Configuration verify = new FFDConfiguration(staged.toFile());
        if (!Arrays.equals(verify.get(CATEGORY_FEATURES, "waterloggingAdditionalBlocks",
                        new String[0]).getStringList(), blockNames)
                || !scope.name().equals(verify.get(CATEGORY_FEATURES,
                        "fluidloggingScope", "WATER").getString())
                || !Arrays.equals(verify.get(CATEGORY_FEATURES, "fluidloggingFluidList",
                        new String[0]).getStringList(), fluidNames)
                || "DISABLED".equals(verify.get(CATEGORY_FEATURES,
                        "waterloggingMode", "AUTO").getString())) {
            throw new IOException("Could not persist migration configuration");
        }
        try {
            Files.move(staged, target, StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException unsupported) {
            Files.move(staged, target, StandardCopyOption.REPLACE_EXISTING);
        }
        } finally {
            Files.deleteIfExists(staged);
        }
        configuration.get(CATEGORY_FEATURES, "waterloggingAdditionalBlocks", new String[0]).set(blockNames);
        configuration.get(CATEGORY_FEATURES, "fluidloggingScope", "WATER").set(scope.name());
        configuration.get(CATEGORY_FEATURES, "fluidloggingFluidList", new String[0]).set(fluidNames);
        waterloggingAdditionalBlocks = blockNames;
        fluidloggingScope = scope;
        fluidloggingFluidList = fluidNames;
        if (waterloggingMode == FeatureMode.DISABLED) {
            configuration.get(CATEGORY_FEATURES, "waterloggingMode", "AUTO").set("AUTO");
            if (isCategoryEnabled("aquatic.mechanics")) waterloggingMode = FeatureMode.AUTO;
        }
    }

    private static Set<String> readAutoCompatibility(Configuration config, String[] defaults) {
        ConfigCategory category = config.getCategory(FFDConfiguration.AUTO_COMPATIBILITY);
        String rulesKey = FFDConfiguration.AUTO_COMPATIBILITY_RULES;
        Set<String> defaultRules = enabledAutoCompatibilityRules(defaults);
        Set<String> rules = new ObjectLinkedOpenHashSet<>(defaultRules);
        if (config.hasKey(CATEGORY_FEATURES, "autoCompatibilityToggles")) {
            ConfigCategory legacy = config.getCategory(CATEGORY_FEATURES);
            String[] entries = legacy.remove("autoCompatibilityToggles").getStringList();
            for (ObjectIterator<Object2BooleanMap.Entry<String>> it =
                    FFDMapIterators.fastIterator(parseAutoCompatibilityStates(entries)); it.hasNext(); ) {
                Object2BooleanMap.Entry<String> entry = it.next();
                updateAutoCompatibilityRule(rules, entry.getKey(), entry.getBooleanValue());
            }
            if (legacy.isEmpty() && legacy.getChildren().isEmpty()) config.removeCategory(legacy);
        }
        for (String key : category.keySet().toArray(new String[0])) {
            if (!AUTO_COMPATIBILITY_RULE.matcher(key).matches()) continue;
            Property previous = category.remove(key);
            updateAutoCompatibilityRule(rules, key.toLowerCase(Locale.ROOT), previous.getBoolean(true));
        }
        boolean hasRules = category.containsKey(rulesKey);
        Property property = config.get(FFDConfiguration.AUTO_COMPATIBILITY, rulesKey,
                defaultRules.toArray(new String[0]), AUTO_COMPATIBILITY_COMMENT, AUTO_COMPATIBILITY_RULE);
        if (hasRules) {
            rules.clear();
            for (String entry : property.getStringList()) {
                String rule = entry.trim().toLowerCase(Locale.ROOT);
                if (AUTO_COMPATIBILITY_RULE.matcher(rule).matches()) rules.add(rule);
            }
        }
        String[] configured = rules.toArray(new String[0]);
        if (!Arrays.equals(configured, property.getStringList())) property.set(configured);
        return rules;
    }

    private static Set<String> enabledAutoCompatibilityRules(String[] entries) {
        Object2ObjectLinkedOpenHashMap<String, String> ordered = new Object2ObjectLinkedOpenHashMap<>();
        addAutoCompatibilityEntries(ordered, entries, true);
        Set<String> rules = new ObjectLinkedOpenHashSet<>();
        ObjectIterator<Object2ObjectMap.Entry<String, String>> it = ordered.object2ObjectEntrySet().fastIterator();
        while (it.hasNext()) {
            Object2ObjectMap.Entry<String, String> rule = it.next();
            String key = rule.getKey();
            String entry = rule.getValue();
            if (AUTO_COMPATIBILITY_RULE.matcher(key).matches()
                    && Boolean.parseBoolean(entry.substring(entry.indexOf('=') + 1).trim())) rules.add(key);
        }
        return rules;
    }

    private static void updateAutoCompatibilityRule(Set<String> rules, String key, boolean enabled) {
        if (!AUTO_COMPATIBILITY_RULE.matcher(key).matches()) return;
        if (enabled) rules.add(key);
        else rules.remove(key);
    }

    private static void migrateSeparateConfigurations(FFDConfiguration config, File directory) {
        File mod = new File(directory, "farmers_future_delight");
        migrateConfiguration(config, new File(mod, "deep_caves/enabled.cfg"), "general",
                FFDConfiguration.DEEP_CAVES, "enabled", "deepCavesEnabled");
        migrateConfiguration(config, new File(mod, "deep_caves/enabled.cfg"), "general",
                FFDConfiguration.DEEP_CAVES, "bedrockEntryEnabled", "deepCavesBedrockEntry");
        migrateConfiguration(config, new File(mod, "deep_caves/world_types.cfg"), "general",
                FFDConfiguration.DEEP_CAVES, "scope", "deepCavesEntryScope");
        File clientOptions = new File(mod, "client-options.cfg");
        File bravery = new File(directory, "ffd-client.cfg");
        for (String name : new String[]{"textBackgroundOpacity", "backgroundForChatOnly", "hideSkyFlashes"}) {
            migrateConfiguration(config, clientOptions, "accessibility", FFDConfiguration.CLIENT, name, name);
        }
        for (String name : new String[]{"toggleSneak", "toggleSprint"}) {
            migrateConfiguration(config, clientOptions, "controls", FFDConfiguration.CLIENT, name, name);
        }
        migrateConfiguration(config, clientOptions, "menus", FFDConfiguration.CLIENT, "menuBackgroundBlur", "menuBackgroundBlur");
        migrateConfiguration(config, clientOptions, "video", FFDConfiguration.CLIENT, "chunkSectionFadeInTime", "chunkSectionFadeInTime");
        for (String name : new String[]{"showSplash", "visibleBlockOutline", "highContrastTooltips"}) {
            migrateConfiguration(config, bravery, "accessibility", FFDConfiguration.CLIENT, name, name);
        }
        for (String name : new String[]{"limitWhileIdle", "showBraveryOptions"}) {
            migrateConfiguration(config, bravery, "video", FFDConfiguration.CLIENT, name, name);
        }
        File friends = new File(mod, "friends.cfg");
        for (String name : new String[]{"notifications", "sharePresence"}) {
            migrateConfiguration(config, friends, "local", FFDConfiguration.FRIENDS, name, name);
        }
        if (friends.isFile() && !config.hasCategory("internal.friend_accounts")) {
            Configuration previous = new Configuration(friends);
            if (previous.hasCategory("accounts")) {
                config.getCategory("internal.friend_accounts").putAll(previous.getCategory("accounts"));
            }
        }
    }

    private static void migrateConfiguration(Configuration config, File file, String category, String target,
                                             String key, String renamed) {
        if (!file.isFile() || config.hasKey(target, renamed)) return;
        Configuration previous = new Configuration(file);
        if (!previous.hasKey(category, key)) return;
        Property value = previous.getCategory(category).get(key);
        config.get(target, renamed, value.getString(), value.getComment(), value.getType()).set(value.getString());
    }

    public static synchronized int applyAgreedAutoCompatibilityPreset() throws IOException {
        if (configurationFile == null) {
            throw new IOException("Configuration path is unavailable");
        }
        String[] preset;
        try (InputStream stream = FFDConfig.class.getResourceAsStream(
                "/assets/farmers_future_delight/compatibility/agreed_auto_compatibility.json")) {
            if (stream == null) {
                throw new IOException("Compatibility preset is unavailable");
            }
            preset = new Gson().fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8),
                    String[].class);
        } catch (JsonParseException invalid) {
            throw new IOException("Invalid compatibility preset", invalid);
        }
        if (preset == null || preset.length == 0) {
            throw new IOException("Compatibility preset is empty");
        }
        for (String entry : preset) {
            if (autoCompatibilityKey(entry) == null) {
                throw new IOException("Invalid compatibility preset entry: " + entry);
            }
        }
        String[] configured = mergeAutoCompatibilityDefaults(FFDCompat.defaultAutoCompatibilityToggles(), preset);
        String[] rules = enabledAutoCompatibilityRules(configured).toArray(new String[0]);
        Path target = configurationFile.toPath().toAbsolutePath();
        Path staged = Files.createTempFile(target.getParent(), "ffd-compat-", ".cfg");
        try {
            if (Files.exists(target)) {
                Files.copy(target, staged, StandardCopyOption.REPLACE_EXISTING);
            }
            Configuration config = new FFDConfiguration(staged.toFile());
            config.getCategory(FFDConfiguration.AUTO_COMPATIBILITY).clear();
            if (config.hasCategory(CATEGORY_FEATURES)) {
                config.getCategory(CATEGORY_FEATURES).remove("autoCompatibilityToggles");
            }
            config.get(FFDConfiguration.AUTO_COMPATIBILITY, FFDConfiguration.AUTO_COMPATIBILITY_RULES,
                    rules, AUTO_COMPATIBILITY_COMMENT, AUTO_COMPATIBILITY_RULE).set(rules);
            config.save();
            Configuration verify = new Configuration(staged.toFile());
            if (!Arrays.equals(verify.get(FFDConfiguration.AUTO_COMPATIBILITY,
                    FFDConfiguration.AUTO_COMPATIBILITY_RULES, new String[0]).getStringList(), rules)) {
                throw new IOException("Could not persist compatibility preset");
            }
            try {
                Files.move(staged, target, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(staged, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(staged);
        }
        configuration.getCategory(FFDConfiguration.AUTO_COMPATIBILITY)
                .get(FFDConfiguration.AUTO_COMPATIBILITY_RULES).set(rules);
        return rules.length;
    }

    public static boolean isCommandCompletionEnabled() {
        if (commandCompletionMode == FeatureMode.DISABLED || Loader.isModLoaded("salutation")) {
            return false;
        }
        if (commandCompletionMode == FeatureMode.AUTO) {
            return !isCleanroomLoaderPresent();
        }
        return true;
    }

    public static boolean isGameModeSwitcherEnabled() {
        return gameModeSwitcherMode == FeatureMode.ENABLED
                || gameModeSwitcherMode == FeatureMode.AUTO && !Loader.isModLoaded("futuremc");
    }

    public static boolean isCleanroomLoaderPresent() {
        if (Loader.isModLoaded("cleanroomloader")) {
            return true;
        }
        try {
            Class.forName("com.cleanroommc.cleanmix.service.CleanMixService", false,
                    FFDConfig.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError ignored) {
            return false;
        }
    }

    public static boolean isAutoCompatibilityEnabled(String contentPath, String modId) {
        if (contentPath == null || contentPath.trim().isEmpty()
                || modId == null || modId.trim().isEmpty()) {
            return true;
        }
        String key = contentPath.trim().toLowerCase(Locale.ROOT)
                + "@" + modId.trim().toLowerCase(Locale.ROOT);
        return autoCompatibilityRules == null || autoCompatibilityRules.contains(key);
    }

    public static Object2BooleanMap<String> parseAutoCompatibilityStates(String[] entries) {
        Object2BooleanLinkedOpenHashMap<String> states = new Object2BooleanLinkedOpenHashMap<>();
        if (entries == null) {
            return states;
        }
        for (String entry : entries) {
            if (entry == null) {
                continue;
            }
            int separator = entry.indexOf('=');
            int providerSeparator = entry.lastIndexOf('@', separator < 0 ? entry.length() : separator);
            if (separator <= 0 || providerSeparator <= 0 || providerSeparator >= separator - 1
                    || separator >= entry.length() - 1) {
                continue;
            }
            String contentPath = entry.substring(0, providerSeparator).trim()
                    .toLowerCase(Locale.ROOT);
            String modId = entry.substring(providerSeparator + 1, separator).trim()
                    .toLowerCase(Locale.ROOT);
            String value = entry.substring(separator + 1).trim();
            if (contentPath.isEmpty() || modId.isEmpty()
                    || !("true".equalsIgnoreCase(value) || "false".equalsIgnoreCase(value))) {
                continue;
            }
            String key = contentPath + "@" + modId;
            states.put(key, Boolean.parseBoolean(value));
        }
        return states;
    }

    public static String[] mergeAutoCompatibilityDefaults(String[] defaults,
                                                          String[] configured) {
        Map<String, String> merged = new Object2ObjectLinkedOpenHashMap<>();
        addAutoCompatibilityEntries(merged, defaults, false);
        addAutoCompatibilityEntries(merged, configured, true);
        return merged.values().toArray(new String[0]);
    }

    public static Object2BooleanMap<String> defaultRawOreMaterialStates() {
        return parseRawOreMaterialStates(null);
    }

    public static void addAutoCompatibilityEntries(Map<String, String> entries,
                                                    String[] values, boolean override) {
        if (values == null) {
            return;
        }
        for (String value : values) {
            String key = autoCompatibilityKey(value);
            if (key == null) {
                continue;
            }
            if (override || !entries.containsKey(key)) {
                entries.put(key, value.trim());
            }
        }
    }

    public static String autoCompatibilityKey(String value) {
        if (value == null) {
            return null;
        }
        int separator = value.indexOf('=');
        int providerSeparator = value.lastIndexOf('@', separator < 0 ? value.length() : separator);
        if (separator <= 0 || providerSeparator <= 0 || providerSeparator >= separator - 1
                || separator >= value.length() - 1) {
            return null;
        }
        String contentPath = value.substring(0, providerSeparator).trim()
                .toLowerCase(Locale.ROOT);
        String modId = value.substring(providerSeparator + 1, separator).trim()
                .toLowerCase(Locale.ROOT);
        String setting = value.substring(separator + 1).trim();
        if (contentPath.isEmpty() || modId.isEmpty()
                || !("true".equalsIgnoreCase(setting) || "false".equalsIgnoreCase(setting))) {
            return null;
        }
        return contentPath + "@" + modId;
    }

    public static boolean isDeepslateCompatEnabled(String key) {
        if (key == null) {
            return true;
        }
        if (deepslateCompatToggles == null) {
            return true;
        }
        String normalized = key.trim().toLowerCase(Locale.ROOT);
        for (String entry : deepslateCompatToggles) {
            if (entry == null) {
                continue;
            }
            int separator = entry.indexOf('=');
            if (separator <= 0 || separator >= entry.length() - 1) {
                continue;
            }
            if (normalized.equals(entry.substring(0, separator).trim().toLowerCase(Locale.ROOT))) {
                return Boolean.parseBoolean(entry.substring(separator + 1).trim());
            }
        }
        return true;
    }

    public static DeepslateGeneration deepslateCompatGeneration(String key, int defaultCount,
                                                                int defaultSize, int defaultMinY,
                                                                int defaultMaxY, boolean defaultTrapezoid,
                                                                float defaultDiscardChance,
                                                                int defaultPlateau) {
        DeepslateGeneration result = new DeepslateGeneration(defaultCount, defaultSize,
                defaultMinY, defaultMaxY, defaultTrapezoid, defaultDiscardChance,
                defaultPlateau);
        if (key == null || deepslateCompatGenerationToggles == null) {
            return result;
        }
        String normalized = key.trim().toLowerCase(Locale.ROOT);
        for (String entry : deepslateCompatGenerationToggles) {
            if (entry == null) {
                continue;
            }
            int separator = entry.indexOf('=');
            if (separator <= 0 || separator >= entry.length() - 1
                    || !normalized.equals(entry.substring(0, separator).trim().toLowerCase(Locale.ROOT))) {
                continue;
            }
            String[] values = entry.substring(separator + 1).split(",");
            if (values.length != 2 && values.length != 5
                    && values.length != 6 && values.length != 7) {
                return result;
            }
            try {
                int count = Integer.parseInt(values[0].trim());
                int size = Integer.parseInt(values[1].trim());
                if (count >= 0 && count <= 1000 && size >= 1 && size <= 64) {
                    int minY = defaultMinY;
                    int maxY = defaultMaxY;
                    boolean trapezoid = defaultTrapezoid;
                    float discardChance = defaultDiscardChance;
                    int plateau = defaultPlateau;
                    if (values.length >= 5) {
                        minY = Integer.parseInt(values[2].trim());
                        maxY = Integer.parseInt(values[3].trim());
                        String distribution = values[4].trim().toLowerCase(Locale.ROOT);
                        if ("uniform".equals(distribution)) {
                            trapezoid = false;
                        } else if ("trapezoid".equals(distribution)) {
                            trapezoid = true;
                        } else {
                            return result;
                        }
                    }
                    if (values.length >= 6) {
                        discardChance = Float.parseFloat(values[5].trim());
                    }
                    if (values.length == 7) {
                        plateau = Integer.parseInt(values[6].trim());
                    }
                    if (minY < -320 || maxY > 319 || minY > maxY
                            || Float.isNaN(discardChance) || Float.isInfinite(discardChance)
                            || discardChance < 0.0F || discardChance > 1.0F
                            || plateau < 0 || !trapezoid && plateau != 0) {
                        return result;
                    }
                    return new DeepslateGeneration(count, size, minY, maxY,
                            trapezoid, discardChance, plateau);
                }
            } catch (NumberFormatException ignored) {
                return result;
            }
            return result;
        }
        return result;
    }

    public static final class DeepslateGeneration {
        private final int count;
        private final int size;
        private final int minY;
        private final int maxY;
        private final boolean trapezoid;
        private final float discardChance;
        private final int plateau;

        public DeepslateGeneration(int count, int size, int minY, int maxY,
                                   boolean trapezoid, float discardChance, int plateau) {
            this.count = count;
            this.size = size;
            this.minY = minY;
            this.maxY = maxY;
            this.trapezoid = trapezoid;
            this.discardChance = discardChance;
            this.plateau = plateau;
        }

        public int count() {
            return count;
        }

        public int size() {
            return size;
        }

        public int minY() {
            return minY;
        }

        public int maxY() {
            return maxY;
        }

        public boolean trapezoid() {
            return trapezoid;
        }

        public float discardChance() {
            return discardChance;
        }

        public int plateau() {
            return plateau;
        }
    }

    public static String[] defaultRawOreMaterialToggles() {
        String[] defaults = new String[FFDRawOres.NAMES.length];
        for (int i = 0; i < FFDRawOres.NAMES.length; i++) {
            defaults[i] = FFDRawOres.NAMES[i] + "=true";
        }
        return defaults;
    }

    public static Object2BooleanMap<String> parseRawOreMaterialStates(String[] entries) {
        Object2BooleanOpenHashMap<String> states = new Object2BooleanOpenHashMap<>();
        states.defaultReturnValue(true);
        for (String material : FFDRawOres.NAMES) {
            states.put(material, true);
        }
        if (entries == null) {
            return states;
        }
        for (String entry : entries) {
            if (entry == null) {
                continue;
            }
            int separator = entry.indexOf('=');
            if (separator <= 0 || separator >= entry.length() - 1) {
                continue;
            }
            String material = entry.substring(0, separator).trim().toLowerCase(Locale.ROOT);
            String value = entry.substring(separator + 1).trim().toLowerCase(Locale.ROOT);
            if (!material.matches("[a-z0-9][a-z0-9_]{0,47}")
                    || (!"true".equals(value) && !"false".equals(value))) {
                continue;
            }
            states.put(material, Boolean.parseBoolean(value));
        }
        return states;
    }

    private static final class BlockNames {
        final String[] source;
        final String[] snapshot;
        final ObjectOpenHashSet<String> names;

        BlockNames(String[] source) {
            this.source = source;
            snapshot = source.clone();
            names = new ObjectOpenHashSet<>(source.length);
            for (String value : snapshot) {
                if (value != null) names.add(value.trim());
            }
        }

        boolean contains(Block block) {
            if (names.isEmpty() || block == null) return false;
            ResourceLocation name = block.getRegistryName();
            return name != null && names.contains(name.toString());
        }
    }

    private static final class RemotePolicy {
        final NBTTagCompound source;
        final boolean enabled;
        final FluidloggingScope scope;
        final BlockNames blocks;
        final String[] fluids;

        RemotePolicy(NBTTagCompound policy) {
            source = policy.copy();
            enabled = source.getBoolean("Enabled");
            scope = FluidloggingScope.parse(source.getString("Scope"));
            blocks = new BlockNames(strings(source.getTagList("Blocks", 8)));
            fluids = strings(source.getTagList("Fluids", 8));
        }

        private static String[] strings(NBTTagList list) {
            String[] values = new String[list.tagCount()];
            for (int i = 0; i < values.length; i++) values[i] = list.getStringTagAt(i).trim();
            return values;
        }
    }

    public static int readSeagrassAttempts(Configuration config, String key, int defaultValue, String biome) {
        return config.getInt(key, CATEGORY_WORLDGEN, defaultValue, 0, 1000,
                biome + "每区块海草生成尝试次数，1.13.2 默认为 " + defaultValue + "。");
    }

    public static int readTallPercent(Configuration config, String key, int defaultValue, String biome) {
        return config.getInt(key, CATEGORY_WORLDGEN, defaultValue, 0, 100,
                biome + "生成高海草的百分比，1.13.2 默认为 " + defaultValue + "% 。");
    }

    public static int oreCount(Configuration config, String key, int defaultValue, String feature) {
        return config.getInt(key, CATEGORY_WORLDGEN, defaultValue, 0, 1000,
                feature + "每区块生成尝试次数；26.3 默认值为 " + defaultValue + "。");
    }
}
