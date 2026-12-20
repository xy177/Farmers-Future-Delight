package xy177.farmersfuturedelight.common.registry;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import xy177.farmersfuturedelight.common.block.BlockBlackstone;
import xy177.farmersfuturedelight.common.block.BlockCryingObsidian;
import xy177.farmersfuturedelight.common.block.BlockDecoratedPot;
import xy177.farmersfuturedelight.common.block.BlockReinforcedDeepslate;
import xy177.farmersfuturedelight.common.block.BlockSculk;
import xy177.farmersfuturedelight.common.block.BlockSculkCatalyst;
import xy177.farmersfuturedelight.common.block.BlockSculkSensor;
import xy177.farmersfuturedelight.common.block.BlockSculkShrieker;
import xy177.farmersfuturedelight.common.block.BlockSculkVein;
import xy177.farmersfuturedelight.common.block.BlockSuspiciousSediment;
import xy177.farmersfuturedelight.common.block.BlockCherryLeaves;
import xy177.farmersfuturedelight.common.block.BlockCherrySapling;
import xy177.farmersfuturedelight.common.block.BlockEyeblossom;
import xy177.farmersfuturedelight.common.block.BlockPaleHangingMoss;
import xy177.farmersfuturedelight.common.block.BlockPaleMoss;
import xy177.farmersfuturedelight.common.block.BlockPaleMossCarpet;
import xy177.farmersfuturedelight.common.block.BlockPaleOakLeaves;
import xy177.farmersfuturedelight.common.block.BlockPoplarLeaves;
import xy177.farmersfuturedelight.common.worldgen.WorldGenPoplar;
import xy177.farmersfuturedelight.common.block.BlockPaleOakSapling;
import xy177.farmersfuturedelight.common.block.BlockMangroveLeaves;
import xy177.farmersfuturedelight.common.block.BlockMangrovePropagule;
import xy177.farmersfuturedelight.common.block.BlockMangroveRoots;
import xy177.farmersfuturedelight.common.block.BlockFlowerBed;
import xy177.farmersfuturedelight.common.block.BlockLeafLitter;
import xy177.farmersfuturedelight.common.block.BlockSpringVegetation;
import xy177.farmersfuturedelight.common.block.BlockPinkPetals;
import xy177.farmersfuturedelight.common.block.BlockSurfaceLog;
import xy177.farmersfuturedelight.common.block.BlockSurfacePlanks;
import xy177.farmersfuturedelight.common.block.BlockFutureFlower;
import xy177.farmersfuturedelight.common.block.BlockScaffolding;
import xy177.farmersfuturedelight.common.block.BlockWoodStandingSign;
import xy177.farmersfuturedelight.common.block.BlockWoodWallSign;
import net.minecraft.block.material.MapColor;

import xy177.farmersfuturedelight.api.IWaterloggableBlock;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.block.BlockAzalea;
import xy177.farmersfuturedelight.common.block.BlockAzaleaLeaves;
import xy177.farmersfuturedelight.common.block.BlockAmethyst;
import xy177.farmersfuturedelight.common.block.BlockAmethystCluster;
import xy177.farmersfuturedelight.common.block.BlockBrittleIce;
import xy177.farmersfuturedelight.common.block.BlockBeehive;
import xy177.farmersfuturedelight.common.block.BlockBigDripleaf;
import xy177.farmersfuturedelight.common.block.BlockBigDripleafStem;
import xy177.farmersfuturedelight.common.block.BlockBlueIce;
import xy177.farmersfuturedelight.common.block.BlockIceCrystal;
import xy177.farmersfuturedelight.common.block.BlockIcicle;
import xy177.farmersfuturedelight.common.block.BlockBubbleColumn;
import xy177.farmersfuturedelight.common.block.BlockBuddingAmethyst;
import xy177.farmersfuturedelight.common.block.BlockCandle;
import xy177.farmersfuturedelight.common.block.BlockCandleCake;
import xy177.farmersfuturedelight.common.block.BlockCaveVines;
import xy177.farmersfuturedelight.common.block.BlockCaveVinesPlant;
import xy177.farmersfuturedelight.common.block.BlockCoralBlock;
import xy177.farmersfuturedelight.common.block.BlockCoralPlant;
import xy177.farmersfuturedelight.common.block.BlockCoralWallFan;
import xy177.farmersfuturedelight.common.block.BlockConduit;
import xy177.farmersfuturedelight.common.block.BlockLightningRod;
import xy177.farmersfuturedelight.common.block.BlockLight;
import xy177.farmersfuturedelight.common.block.BlockDriedKelp;
import xy177.farmersfuturedelight.common.block.BlockDeepslate;
import xy177.farmersfuturedelight.common.block.BlockFutureCauldron;
import xy177.farmersfuturedelight.common.block.BlockFutureStone;
import xy177.farmersfuturedelight.common.block.BlockFutureMetal;
import xy177.farmersfuturedelight.common.block.BlockFutureOre;
import xy177.farmersfuturedelight.common.block.BlockFutureRedstoneOre;
import xy177.farmersfuturedelight.common.block.BlockFutureSlab;
import xy177.farmersfuturedelight.common.block.BlockFutureStairs;
import xy177.farmersfuturedelight.common.block.BlockFutureWall;
import xy177.farmersfuturedelight.common.block.BlockGlowLichen;
import xy177.farmersfuturedelight.common.block.BlockCreakingHeart;
import xy177.farmersfuturedelight.common.block.BlockHoney;
import xy177.farmersfuturedelight.common.block.BlockHangingRoots;
import xy177.farmersfuturedelight.common.block.BlockHoneycomb;
import xy177.farmersfuturedelight.common.block.BlockInfestedDeepslate;
import xy177.farmersfuturedelight.common.block.BlockIronChain;
import xy177.farmersfuturedelight.common.block.BlockLantern;
import xy177.farmersfuturedelight.common.block.BlockLoom;
import xy177.farmersfuturedelight.common.block.BlockLectern;
import xy177.farmersfuturedelight.common.block.BlockFletchingTable;
import xy177.farmersfuturedelight.common.block.BlockSmithingTable;
import xy177.farmersfuturedelight.common.block.BlockBell;
import xy177.farmersfuturedelight.common.block.BlockAncientDebris;
import xy177.farmersfuturedelight.common.block.BlockBamboo;
import xy177.farmersfuturedelight.common.block.BlockBambooSapling;
import xy177.farmersfuturedelight.common.block.BlockKelp;
import xy177.farmersfuturedelight.common.block.BlockKelpPlant;
import xy177.farmersfuturedelight.common.block.BlockKelpYoung;
import xy177.farmersfuturedelight.common.block.BlockMoss;
import xy177.farmersfuturedelight.common.block.BlockMossCarpet;
import xy177.farmersfuturedelight.common.block.BlockNetherBlock;
import xy177.farmersfuturedelight.common.block.BlockNetherFungus;
import xy177.farmersfuturedelight.common.block.BlockNetherNylium;
import xy177.farmersfuturedelight.common.block.BlockNetherPlant;
import xy177.farmersfuturedelight.common.block.BlockPottedNetherPlant;
import xy177.farmersfuturedelight.common.block.BlockPointedDripstone;
import xy177.farmersfuturedelight.common.block.BlockPowderSnow;
import xy177.farmersfuturedelight.common.block.BlockNetherStem;
import xy177.farmersfuturedelight.common.block.BlockNetherPlanks;
import xy177.farmersfuturedelight.common.block.BlockNetherStairs;
import xy177.farmersfuturedelight.common.block.BlockNetherSlab;
import xy177.farmersfuturedelight.common.block.BlockNetherFence;
import xy177.farmersfuturedelight.common.block.BlockNetherFenceGate;
import xy177.farmersfuturedelight.common.block.BlockNetherDoor;
import xy177.farmersfuturedelight.common.block.BlockNetherTrapDoor;
import xy177.farmersfuturedelight.common.block.BlockNetherButton;
import xy177.farmersfuturedelight.common.block.BlockNetherPressurePlate;
import xy177.farmersfuturedelight.common.block.BlockNetherVine;
import xy177.farmersfuturedelight.common.block.BlockNetherVinePlant;
import xy177.farmersfuturedelight.common.block.BlockNoFacePumpkin;
import xy177.farmersfuturedelight.common.block.BlockOverworldButton;
import xy177.farmersfuturedelight.common.block.BlockOverworldPressurePlate;
import xy177.farmersfuturedelight.common.block.BlockOverworldTrapDoor;
import xy177.farmersfuturedelight.common.block.BlockRootedDirt;
import xy177.farmersfuturedelight.common.block.BlockMud;
import xy177.farmersfuturedelight.common.block.BlockFrogspawn;
import xy177.farmersfuturedelight.common.block.BlockPitcherCrop;
import xy177.farmersfuturedelight.common.block.BlockPitcherPlant;
import xy177.farmersfuturedelight.common.block.BlockSnifferEgg;
import xy177.farmersfuturedelight.common.block.BlockTorchflowerCrop;
import xy177.farmersfuturedelight.common.block.BlockFroglight;
import xy177.farmersfuturedelight.common.block.BlockModernWall;
import xy177.farmersfuturedelight.common.block.BlockSporeBlossom;
import xy177.farmersfuturedelight.common.block.BlockStrippedLog;
import xy177.farmersfuturedelight.common.block.BlockSeagrass;
import xy177.farmersfuturedelight.common.block.BlockSeaPickle;
import xy177.farmersfuturedelight.common.block.BlockSmallDripleaf;
import xy177.farmersfuturedelight.common.block.BlockSweetBerryBush;
import xy177.farmersfuturedelight.common.block.BlockTallSeagrass;
import xy177.farmersfuturedelight.common.block.BlockTintedGlass;
import xy177.farmersfuturedelight.common.block.BlockTurtleEgg;
import xy177.farmersfuturedelight.common.block.BlockWeatheringCopper;
import xy177.farmersfuturedelight.common.block.BlockWeatheringCopperSlab;
import xy177.farmersfuturedelight.common.block.BlockWeatheringCopperStairs;
import xy177.farmersfuturedelight.common.block.CopperWeathering;

public final class FFDBlocks {
    public static final xy177.farmersfuturedelight.common.block.BlockCampfire CAMPFIRE =
            new xy177.farmersfuturedelight.common.block.BlockCampfire();
    public static final xy177.farmersfuturedelight.common.block.BlockCookingFurnace SMOKER =
            new xy177.farmersfuturedelight.common.block.BlockCookingFurnace(true);
    public static final xy177.farmersfuturedelight.common.block.BlockCookingFurnace BLAST_FURNACE =
            new xy177.farmersfuturedelight.common.block.BlockCookingFurnace(false);
    public static final xy177.farmersfuturedelight.common.block.BlockBarrel BARREL =
            new xy177.farmersfuturedelight.common.block.BlockBarrel();
    public static final xy177.farmersfuturedelight.common.block.BlockComposter COMPOSTER =
            new xy177.farmersfuturedelight.common.block.BlockComposter();
    public static final xy177.farmersfuturedelight.common.block.BlockStonecutter STONECUTTER =
            new xy177.farmersfuturedelight.common.block.BlockStonecutter();
    public static final xy177.farmersfuturedelight.common.block.BlockDriedGhast DRIED_GHAST =
            new xy177.farmersfuturedelight.common.block.BlockDriedGhast(false);
    public static final xy177.farmersfuturedelight.common.block.BlockDriedGhast DRIED_GHAST_WATERLOGGED =
            new xy177.farmersfuturedelight.common.block.BlockDriedGhast(true);
    public static final xy177.farmersfuturedelight.common.block.BlockCrafter CRAFTER =
            new xy177.farmersfuturedelight.common.block.BlockCrafter();
    public static final Block HEAVY_CORE = new xy177.farmersfuturedelight.common.block.BlockHeavyCore();
    public static final Block TRIAL_SPAWNER = new xy177.farmersfuturedelight.common.block.BlockTrialSpawner();
    public static final Block VAULT = new xy177.farmersfuturedelight.common.block.BlockVault();
    public static final xy177.farmersfuturedelight.common.block.BlockGrindstone GRINDSTONE =
            new xy177.farmersfuturedelight.common.block.BlockGrindstone();
    public static final xy177.farmersfuturedelight.common.block.BlockCartographyTable CARTOGRAPHY_TABLE =
            new xy177.farmersfuturedelight.common.block.BlockCartographyTable();
    public static final BlockLoom LOOM = new BlockLoom();
    public static final BlockLectern LECTERN = new BlockLectern();
    public static final BlockFletchingTable FLETCHING_TABLE = new BlockFletchingTable();
    public static final BlockSmithingTable SMITHING_TABLE = new BlockSmithingTable();
    public static final BlockAncientDebris ANCIENT_DEBRIS = new BlockAncientDebris();
    public static final xy177.farmersfuturedelight.common.block.BlockNetheriteBlock NETHERITE_BLOCK =
            new xy177.farmersfuturedelight.common.block.BlockNetheriteBlock();
    public static final BlockFutureStone QUARTZ_BRICKS = new BlockFutureStone(
            "quartz_bricks", 0.8F, 4.0F, SoundType.STONE).setMapColor(MapColor.QUARTZ);
    public static final BlockMud MUD = new BlockMud();
    public static final BlockSuspiciousSediment SUSPICIOUS_SAND = new BlockSuspiciousSediment(
            "suspicious_sand", Blocks.SAND, MapColor.SAND, FFDSounds.SUSPICIOUS_SAND,
            FFDSounds.BRUSH_SAND, FFDSounds.BRUSH_SAND_COMPLETE);
    public static final BlockSuspiciousSediment SUSPICIOUS_GRAVEL = new BlockSuspiciousSediment(
            "suspicious_gravel", Blocks.GRAVEL, MapColor.STONE, FFDSounds.SUSPICIOUS_GRAVEL,
            FFDSounds.BRUSH_GRAVEL, FFDSounds.BRUSH_GRAVEL_COMPLETE);
    public static final BlockSnifferEgg SNIFFER_EGG = new BlockSnifferEgg();
    public static final BlockDecoratedPot DECORATED_POT = new BlockDecoratedPot();
    public static final BlockFutureFlower TORCHFLOWER = new BlockFutureFlower("torchflower", false);
    public static final BlockPottedNetherPlant POTTED_TORCHFLOWER = flowerPot("potted_torchflower", TORCHFLOWER);
    public static final BlockTorchflowerCrop TORCHFLOWER_CROP = new BlockTorchflowerCrop();
    public static final BlockPitcherPlant PITCHER_PLANT = new BlockPitcherPlant();
    public static final BlockPitcherCrop PITCHER_CROP = new BlockPitcherCrop();
    public static final BlockFrogspawn FROGSPAWN = new BlockFrogspawn();
    public static final BlockSculk SCULK = new BlockSculk("sculk", MapColor.BLACK, 0.2F, FFDSounds.SCULK, 1);
    public static final BlockSculkCatalyst SCULK_CATALYST = new BlockSculkCatalyst();
    public static final BlockSculkVein SCULK_VEIN = new BlockSculkVein(0);
    public static final BlockSculkVein[] SCULK_VEINS = {
            SCULK_VEIN, new BlockSculkVein(1), new BlockSculkVein(2), new BlockSculkVein(3)
    };
    public static final BlockSculkSensor SCULK_SENSOR = new BlockSculkSensor();
    public static final BlockSculkShrieker SCULK_SHRIEKER = new BlockSculkShrieker();
    public static final BlockSculkSensor CALIBRATED_SCULK_SENSOR = new BlockSculkSensor.Calibrated();
    public static final BlockReinforcedDeepslate REINFORCED_DEEPSLATE = new BlockReinforcedDeepslate();
    public static final BlockFutureStone CHISELED_SOULSHALE =
            new BlockFutureStone("chiseled_soulshale", 2.0F, 6.0F, FFDSounds.CHISELED_SOULSHALE);
    public static final BlockFroglight OCHRE_FROGLIGHT = new BlockFroglight("ochre_froglight", MapColor.SAND);
    public static final BlockFroglight VERDANT_FROGLIGHT = new BlockFroglight("verdant_froglight", MapColor.LIME);
    public static final BlockFroglight PEARLESCENT_FROGLIGHT = new BlockFroglight("pearlescent_froglight", MapColor.PINK);
    public static final BlockSurfaceLog CHERRY_LOG = new BlockSurfaceLog("cherry_log", MapColor.BROWN,
            FFDSounds.CHERRY_WOOD);
    public static final BlockSurfaceLog CHERRY_WOOD = new BlockSurfaceLog("cherry_wood", MapColor.BROWN,
            FFDSounds.CHERRY_WOOD);
    public static final BlockSurfaceLog STRIPPED_CHERRY_LOG = new BlockSurfaceLog("stripped_cherry_log", MapColor.PINK,
            FFDSounds.CHERRY_WOOD);
    public static final BlockSurfaceLog STRIPPED_CHERRY_WOOD = new BlockSurfaceLog("stripped_cherry_wood", MapColor.PINK,
            FFDSounds.CHERRY_WOOD);
    public static final BlockSurfacePlanks CHERRY_PLANKS = new BlockSurfacePlanks("cherry_planks", MapColor.PINK,
            FFDSounds.CHERRY_WOOD);
    public static final BlockFutureStairs CHERRY_STAIRS = new BlockFutureStairs("cherry_stairs",
            CHERRY_PLANKS.getDefaultState(), FFDSounds.CHERRY_WOOD, 2.0F, 5.0F, "axe");
    public static final BlockFutureSlab.Half CHERRY_SLAB = new BlockFutureSlab.Half("cherry_slab",
            FFDSounds.CHERRY_WOOD, MapColor.PINK);
    public static final BlockFutureSlab.Double CHERRY_DOUBLE_SLAB = new BlockFutureSlab.Double("cherry_double_slab",
            FFDSounds.CHERRY_WOOD, CHERRY_SLAB, MapColor.PINK);
    public static final BlockNetherFence CHERRY_FENCE = new BlockNetherFence("cherry_fence", MapColor.PINK,
            FFDSounds.CHERRY_WOOD);
    public static final BlockNetherFenceGate CHERRY_FENCE_GATE = new BlockNetherFenceGate("cherry_fence_gate",
            FFDSounds.CHERRY_WOOD, FFDSounds.CHERRY_WOOD_FENCE_GATE_OPEN, FFDSounds.CHERRY_WOOD_FENCE_GATE_CLOSE);
    public static final BlockNetherDoor CHERRY_DOOR = new BlockNetherDoor("cherry_door", FFDSounds.CHERRY_WOOD,
            FFDSounds.CHERRY_WOOD_DOOR_OPEN, FFDSounds.CHERRY_WOOD_DOOR_CLOSE);
    public static final BlockNetherTrapDoor CHERRY_TRAPDOOR = cherryTrapdoor(false);
    public static final BlockNetherTrapDoor CHERRY_TRAPDOOR_WATERLOGGED = cherryTrapdoor(true);
    public static final BlockNetherButton CHERRY_BUTTON = new BlockNetherButton("cherry_button", FFDSounds.CHERRY_WOOD,
            FFDSounds.CHERRY_WOOD_BUTTON_CLICK_ON, FFDSounds.CHERRY_WOOD_BUTTON_CLICK_OFF);
    public static final BlockOverworldPressurePlate CHERRY_PRESSURE_PLATE = new BlockOverworldPressurePlate(
            "cherry_pressure_plate", FFDSounds.CHERRY_WOOD);
    public static final BlockWoodStandingSign CHERRY_SIGN = new BlockWoodStandingSign("cherry", FFDSounds.CHERRY_WOOD);
    public static final BlockWoodWallSign CHERRY_WALL_SIGN = new BlockWoodWallSign("cherry", FFDSounds.CHERRY_WOOD);
    public static final BlockCherrySapling CHERRY_SAPLING = new BlockCherrySapling();
    public static final BlockCherryLeaves CHERRY_LEAVES = new BlockCherryLeaves();
    public static final BlockSurfaceLog PALE_OAK_LOG = new BlockSurfaceLog("pale_oak_log", MapColor.CLOTH,
            SoundType.WOOD);
    public static final BlockSurfaceLog PALE_OAK_WOOD = new BlockSurfaceLog("pale_oak_wood", MapColor.CLOTH,
            SoundType.WOOD);
    public static final BlockSurfaceLog STRIPPED_PALE_OAK_LOG = new BlockSurfaceLog("stripped_pale_oak_log", MapColor.SAND,
            SoundType.WOOD);
    public static final BlockSurfaceLog STRIPPED_PALE_OAK_WOOD = new BlockSurfaceLog("stripped_pale_oak_wood", MapColor.SAND,
            SoundType.WOOD);
    public static final BlockSurfacePlanks PALE_OAK_PLANKS = new BlockSurfacePlanks("pale_oak_planks", MapColor.SAND,
            SoundType.WOOD);
    public static final BlockFutureStairs PALE_OAK_STAIRS = new BlockFutureStairs("pale_oak_stairs",
            PALE_OAK_PLANKS.getDefaultState(), SoundType.WOOD, 2.0F, 5.0F, "axe");
    public static final BlockFutureSlab.Half PALE_OAK_SLAB = new BlockFutureSlab.Half("pale_oak_slab",
            SoundType.WOOD, MapColor.SAND);
    public static final BlockFutureSlab.Double PALE_OAK_DOUBLE_SLAB = new BlockFutureSlab.Double("pale_oak_double_slab",
            SoundType.WOOD, PALE_OAK_SLAB, MapColor.SAND);
    public static final BlockNetherFence PALE_OAK_FENCE = new BlockNetherFence("pale_oak_fence", MapColor.SAND,
            SoundType.WOOD);
    public static final BlockNetherFenceGate PALE_OAK_FENCE_GATE = new BlockNetherFenceGate("pale_oak_fence_gate",
            SoundType.WOOD, SoundEvents.BLOCK_FENCE_GATE_OPEN, SoundEvents.BLOCK_FENCE_GATE_CLOSE);
    public static final BlockNetherDoor PALE_OAK_DOOR = new BlockNetherDoor("pale_oak_door", SoundType.WOOD,
            SoundEvents.BLOCK_WOODEN_DOOR_OPEN, SoundEvents.BLOCK_WOODEN_DOOR_CLOSE);
    public static final BlockNetherTrapDoor PALE_OAK_TRAPDOOR = paleOakTrapdoor(false);
    public static final BlockNetherTrapDoor PALE_OAK_TRAPDOOR_WATERLOGGED = paleOakTrapdoor(true);
    public static final BlockNetherButton PALE_OAK_BUTTON = new BlockNetherButton("pale_oak_button", SoundType.WOOD,
            SoundEvents.BLOCK_WOOD_BUTTON_CLICK_ON, SoundEvents.BLOCK_WOOD_BUTTON_CLICK_OFF);
    public static final BlockOverworldPressurePlate PALE_OAK_PRESSURE_PLATE = new BlockOverworldPressurePlate(
            "pale_oak_pressure_plate", SoundType.WOOD);
    public static final BlockWoodStandingSign PALE_OAK_SIGN = new BlockWoodStandingSign("pale_oak", SoundType.WOOD);
    public static final BlockWoodWallSign PALE_OAK_WALL_SIGN = new BlockWoodWallSign("pale_oak", SoundType.WOOD);
    public static final BlockPaleOakSapling PALE_OAK_SAPLING = new BlockPaleOakSapling();
    public static final BlockPaleOakLeaves PALE_OAK_LEAVES = new BlockPaleOakLeaves();
    public static final BlockPottedNetherPlant POTTED_PALE_OAK_SAPLING = flowerPot("potted_pale_oak_sapling", PALE_OAK_SAPLING);
    public static final BlockSurfaceLog POPLAR_LOG = new BlockSurfaceLog("poplar_log", MapColor.BROWN,
            SoundType.WOOD);
    public static final BlockSurfaceLog POPLAR_WOOD = new BlockSurfaceLog("poplar_wood", MapColor.BROWN,
            SoundType.WOOD);
    public static final BlockSurfaceLog STRIPPED_POPLAR_LOG = new BlockSurfaceLog("stripped_poplar_log", MapColor.WOOD,
            SoundType.WOOD);
    public static final BlockSurfaceLog STRIPPED_POPLAR_WOOD = new BlockSurfaceLog("stripped_poplar_wood", MapColor.WOOD,
            SoundType.WOOD);
    public static final BlockSurfacePlanks POPLAR_PLANKS = new BlockSurfacePlanks("poplar_planks", MapColor.WOOD,
            SoundType.WOOD);
    public static final BlockFutureStairs POPLAR_STAIRS = new BlockFutureStairs("poplar_stairs",
            POPLAR_PLANKS.getDefaultState(), SoundType.WOOD, 2.0F, 5.0F, "axe");
    public static final BlockFutureSlab.Half POPLAR_SLAB = new BlockFutureSlab.Half("poplar_slab",
            SoundType.WOOD, MapColor.WOOD);
    public static final BlockFutureSlab.Double POPLAR_DOUBLE_SLAB = new BlockFutureSlab.Double("poplar_double_slab",
            SoundType.WOOD, POPLAR_SLAB, MapColor.WOOD);
    public static final BlockNetherFence POPLAR_FENCE = new BlockNetherFence("poplar_fence", MapColor.WOOD,
            SoundType.WOOD);
    public static final BlockNetherFenceGate POPLAR_FENCE_GATE = new BlockNetherFenceGate("poplar_fence_gate",
            SoundType.WOOD, SoundEvents.BLOCK_FENCE_GATE_OPEN, SoundEvents.BLOCK_FENCE_GATE_CLOSE);
    public static final BlockNetherDoor POPLAR_DOOR = new BlockNetherDoor("poplar_door", SoundType.WOOD,
            SoundEvents.BLOCK_WOODEN_DOOR_OPEN, SoundEvents.BLOCK_WOODEN_DOOR_CLOSE);
    public static final BlockNetherTrapDoor POPLAR_TRAPDOOR = poplarTrapdoor(false);
    public static final BlockNetherTrapDoor POPLAR_TRAPDOOR_WATERLOGGED = poplarTrapdoor(true);
    public static final BlockNetherButton POPLAR_BUTTON = new BlockNetherButton("poplar_button", SoundType.WOOD,
            SoundEvents.BLOCK_WOOD_BUTTON_CLICK_ON, SoundEvents.BLOCK_WOOD_BUTTON_CLICK_OFF);
    public static final BlockOverworldPressurePlate POPLAR_PRESSURE_PLATE = new BlockOverworldPressurePlate(
            "poplar_pressure_plate", SoundType.WOOD);
    public static final BlockWoodStandingSign POPLAR_SIGN = new BlockWoodStandingSign("poplar", SoundType.WOOD);
    public static final BlockWoodWallSign POPLAR_WALL_SIGN = new BlockWoodWallSign("poplar", SoundType.WOOD);
    public static final BlockPaleOakSapling POPLAR_SAPLING = new BlockPaleOakSapling("poplar_sapling", WorldGenPoplar::growSapling);
    public static final BlockPoplarLeaves RED_POPLAR_LEAVES = new BlockPoplarLeaves("red", MapColor.RED);
    public static final BlockPoplarLeaves ORANGE_POPLAR_LEAVES = new BlockPoplarLeaves("orange", MapColor.ADOBE);
    public static final BlockPoplarLeaves YELLOW_POPLAR_LEAVES = new BlockPoplarLeaves("yellow", MapColor.YELLOW);
    public static final BlockPottedNetherPlant POTTED_POPLAR_SAPLING = flowerPot("potted_poplar_sapling", POPLAR_SAPLING);
    public static final BlockSpringVegetation.Growing RED_SHRUB = BlockSpringVegetation.redShrub();
    public static final xy177.farmersfuturedelight.common.block.BlockShelfMushroom SHELF_MUSHROOM =
            new xy177.farmersfuturedelight.common.block.BlockShelfMushroom();
    public static final BlockPinkPetals PINK_PETALS = new BlockPinkPetals();
    public static final BlockFlowerBed WILDFLOWERS = new BlockFlowerBed("wildflowers", FFDSounds.WILDFLOWERS);
    public static final BlockLeafLitter LEAF_LITTER = new BlockLeafLitter();
    public static final BlockSpringVegetation.Growing BUSH = BlockSpringVegetation.bush();
    public static final BlockSpringVegetation.Growing SHORT_DRY_GRASS = BlockSpringVegetation.dryGrass(false);
    public static final BlockSpringVegetation.Growing TALL_DRY_GRASS = BlockSpringVegetation.dryGrass(true);
    public static final BlockSpringVegetation CACTUS_FLOWER = BlockSpringVegetation.cactusFlower();
    public static final BlockSpringVegetation.FireflyBush FIREFLY_BUSH = BlockSpringVegetation.fireflyBush();
    public static final BlockPottedNetherPlant POTTED_CHERRY_SAPLING = flowerPot("potted_cherry_sapling", CHERRY_SAPLING);
    public static final BlockSurfaceLog MANGROVE_LOG = new BlockSurfaceLog("mangrove_log", MapColor.BROWN);
    public static final BlockSurfaceLog MANGROVE_WOOD = new BlockSurfaceLog("mangrove_wood", MapColor.BROWN);
    public static final BlockSurfaceLog STRIPPED_MANGROVE_LOG = new BlockSurfaceLog("stripped_mangrove_log", MapColor.RED);
    public static final BlockSurfaceLog STRIPPED_MANGROVE_WOOD = new BlockSurfaceLog("stripped_mangrove_wood", MapColor.RED);
    public static final BlockSurfacePlanks MANGROVE_PLANKS = new BlockSurfacePlanks("mangrove_planks", MapColor.RED,
            SoundType.WOOD);
    public static final BlockFutureStairs MANGROVE_STAIRS = new BlockFutureStairs("mangrove_stairs",
            MANGROVE_PLANKS.getDefaultState(), SoundType.WOOD, 2.0F, 5.0F, "axe");
    public static final BlockFutureSlab.Half MANGROVE_SLAB = new BlockFutureSlab.Half("mangrove_slab",
            SoundType.WOOD, MapColor.RED);
    public static final BlockFutureSlab.Double MANGROVE_DOUBLE_SLAB = new BlockFutureSlab.Double("mangrove_double_slab",
            SoundType.WOOD, MANGROVE_SLAB, MapColor.RED);
    public static final BlockNetherFence MANGROVE_FENCE = new BlockNetherFence("mangrove_fence", MapColor.RED,
            SoundType.WOOD);
    public static final BlockNetherFenceGate MANGROVE_FENCE_GATE = new BlockNetherFenceGate("mangrove_fence_gate",
            SoundType.WOOD, SoundEvents.BLOCK_FENCE_GATE_OPEN, SoundEvents.BLOCK_FENCE_GATE_CLOSE);
    public static final BlockNetherDoor MANGROVE_DOOR = new BlockNetherDoor("mangrove_door", SoundType.WOOD,
            SoundEvents.BLOCK_WOODEN_DOOR_OPEN, SoundEvents.BLOCK_WOODEN_DOOR_CLOSE);
    public static final BlockNetherTrapDoor MANGROVE_TRAPDOOR = mangroveTrapdoor(false);
    public static final BlockNetherTrapDoor MANGROVE_TRAPDOOR_WATERLOGGED = mangroveTrapdoor(true);
    public static final BlockNetherButton MANGROVE_BUTTON = new BlockNetherButton("mangrove_button", SoundType.WOOD,
            SoundEvents.BLOCK_WOOD_BUTTON_CLICK_ON, SoundEvents.BLOCK_WOOD_BUTTON_CLICK_OFF);
    public static final BlockOverworldPressurePlate MANGROVE_PRESSURE_PLATE = new BlockOverworldPressurePlate(
            "mangrove_pressure_plate", SoundType.WOOD);
    public static final BlockWoodStandingSign MANGROVE_SIGN = new BlockWoodStandingSign("mangrove");
    public static final BlockWoodWallSign MANGROVE_WALL_SIGN = new BlockWoodWallSign("mangrove");
    public static final BlockMangrovePropagule MANGROVE_PROPAGULE = new BlockMangrovePropagule();
    public static final BlockMangroveLeaves MANGROVE_LEAVES = new BlockMangroveLeaves();
    public static final BlockMangroveRoots MANGROVE_ROOTS = new BlockMangroveRoots();
    public static final BlockMangroveRoots.Muddy MUDDY_MANGROVE_ROOTS = new BlockMangroveRoots.Muddy();
    public static final BlockPottedNetherPlant POTTED_MANGROVE_PROPAGULE =
            flowerPot("potted_mangrove_propagule", MANGROVE_PROPAGULE);
    public static final BlockSurfaceLog BAMBOO_BLOCK = new BlockSurfaceLog("bamboo_block", MapColor.YELLOW,
            FFDSounds.BAMBOO_WOOD);
    public static final BlockSurfaceLog STRIPPED_BAMBOO_BLOCK = new BlockSurfaceLog("stripped_bamboo_block",
            MapColor.YELLOW, FFDSounds.BAMBOO_WOOD);
    public static final BlockSurfacePlanks BAMBOO_PLANKS = new BlockSurfacePlanks("bamboo_planks", MapColor.YELLOW,
            FFDSounds.BAMBOO_WOOD);
    public static final BlockSurfacePlanks BAMBOO_MOSAIC = new BlockSurfacePlanks("bamboo_mosaic", MapColor.YELLOW,
            FFDSounds.BAMBOO_WOOD);
    public static final BlockFutureStairs BAMBOO_STAIRS = new BlockFutureStairs("bamboo_stairs",
            BAMBOO_PLANKS.getDefaultState(), FFDSounds.BAMBOO_WOOD, 2.0F, 5.0F, "axe");
    public static final BlockFutureStairs BAMBOO_MOSAIC_STAIRS = new BlockFutureStairs("bamboo_mosaic_stairs",
            BAMBOO_MOSAIC.getDefaultState(), FFDSounds.BAMBOO_WOOD, 2.0F, 5.0F, "axe");
    public static final BlockFutureSlab.Half BAMBOO_SLAB = new BlockFutureSlab.Half("bamboo_slab",
            FFDSounds.BAMBOO_WOOD, MapColor.YELLOW);
    public static final BlockFutureSlab.Double BAMBOO_DOUBLE_SLAB = new BlockFutureSlab.Double("bamboo_double_slab",
            FFDSounds.BAMBOO_WOOD, BAMBOO_SLAB, MapColor.YELLOW);
    public static final BlockFutureSlab.Half BAMBOO_MOSAIC_SLAB = new BlockFutureSlab.Half("bamboo_mosaic_slab",
            FFDSounds.BAMBOO_WOOD, MapColor.YELLOW);
    public static final BlockFutureSlab.Double BAMBOO_MOSAIC_DOUBLE_SLAB = new BlockFutureSlab.Double(
            "bamboo_mosaic_double_slab", FFDSounds.BAMBOO_WOOD, BAMBOO_MOSAIC_SLAB, MapColor.YELLOW);
    public static final BlockNetherFence BAMBOO_FENCE = new BlockNetherFence("bamboo_fence", MapColor.YELLOW,
            FFDSounds.BAMBOO_WOOD);
    public static final BlockNetherFenceGate BAMBOO_FENCE_GATE = new BlockNetherFenceGate("bamboo_fence_gate",
            FFDSounds.BAMBOO_WOOD, FFDSounds.BAMBOO_WOOD_FENCE_GATE_OPEN, FFDSounds.BAMBOO_WOOD_FENCE_GATE_CLOSE);
    public static final BlockNetherDoor BAMBOO_DOOR = new BlockNetherDoor("bamboo_door", FFDSounds.BAMBOO_WOOD,
            FFDSounds.BAMBOO_WOOD_DOOR_OPEN, FFDSounds.BAMBOO_WOOD_DOOR_CLOSE);
    public static final BlockNetherTrapDoor BAMBOO_TRAPDOOR = bambooTrapdoor(false);
    public static final BlockNetherTrapDoor BAMBOO_TRAPDOOR_WATERLOGGED = bambooTrapdoor(true);
    public static final BlockNetherButton BAMBOO_BUTTON = new BlockNetherButton("bamboo_button", FFDSounds.BAMBOO_WOOD,
            FFDSounds.BAMBOO_WOOD_BUTTON_CLICK_ON, FFDSounds.BAMBOO_WOOD_BUTTON_CLICK_OFF);
    public static final BlockNetherPressurePlate BAMBOO_PRESSURE_PLATE = new BlockNetherPressurePlate(
            "bamboo_pressure_plate", FFDSounds.BAMBOO_WOOD, FFDSounds.BAMBOO_WOOD_PRESSURE_PLATE_CLICK_ON,
            FFDSounds.BAMBOO_WOOD_PRESSURE_PLATE_CLICK_OFF);
    public static final BlockWoodStandingSign BAMBOO_SIGN = new BlockWoodStandingSign("bamboo", FFDSounds.BAMBOO_WOOD);
    public static final BlockWoodWallSign BAMBOO_WALL_SIGN = new BlockWoodWallSign("bamboo", FFDSounds.BAMBOO_WOOD);
    public static final BlockFutureStone PACKED_MUD = new BlockFutureStone(
            "packed_mud", 1.0F, 3.0F, FFDSounds.PACKED_MUD).setMapColor(MapColor.DIRT);
    public static final BlockFutureStone MUD_BRICKS = new BlockFutureStone(
            "mud_bricks", 1.5F, 3.0F, FFDSounds.MUD_BRICKS).setMapColor(MapColor.SAND);
    public static final BlockFutureStairs MUD_BRICK_STAIRS = new BlockFutureStairs(
            "mud_brick_stairs", MUD_BRICKS.getDefaultState(), FFDSounds.MUD_BRICKS);
    public static final BlockFutureSlab.Half MUD_BRICK_SLAB = new BlockFutureSlab.Half("mud_brick_slab", FFDSounds.MUD_BRICKS);
    public static final BlockFutureSlab.Double MUD_BRICK_DOUBLE_SLAB = new BlockFutureSlab.Double(
            "mud_brick_double_slab", FFDSounds.MUD_BRICKS, MUD_BRICK_SLAB);
    public static final BlockModernWall MUD_BRICK_WALL = new BlockModernWall(
            "mud_brick_wall", MUD_BRICKS.getDefaultState(), 1.5F, 3.0F, FFDSounds.MUD_BRICKS);

    static {
        MUD_BRICK_STAIRS.setHardness(1.5F).setResistance(1.0F);
        MUD_BRICK_SLAB.setHardness(1.5F).setResistance(1.0F);
        MUD_BRICK_SLAB.setMapColor(MapColor.SAND);
        MUD_BRICK_DOUBLE_SLAB.setHardness(1.5F).setResistance(1.0F);
        MUD_BRICK_DOUBLE_SLAB.setMapColor(MapColor.SAND);
    }
    public static final BlockCryingObsidian CRYING_OBSIDIAN = new BlockCryingObsidian();
    public static final BlockFutureStone CHISELED_NETHER_BRICKS = netherBricks("chiseled_nether_bricks");
    public static final BlockFutureStone CRACKED_NETHER_BRICKS = netherBricks("cracked_nether_bricks");
    public static final xy177.farmersfuturedelight.common.block.BlockTarget TARGET =
            new xy177.farmersfuturedelight.common.block.BlockTarget();
    public static final xy177.farmersfuturedelight.common.block.BlockLodestone LODESTONE =
            new xy177.farmersfuturedelight.common.block.BlockLodestone();
    public static final xy177.farmersfuturedelight.common.block.BlockRespawnAnchor RESPAWN_ANCHOR =
            new xy177.farmersfuturedelight.common.block.BlockRespawnAnchor();
    public static final BlockBell BELL = new BlockBell();
    public static final xy177.farmersfuturedelight.common.block.BlockJigsaw JIGSAW =
            new xy177.farmersfuturedelight.common.block.BlockJigsaw();

    public static BlockFutureStone netherBricks(String name) {
        BlockFutureStone block = new BlockFutureStone(name, 2.0F, 6.0F, FFDSounds.NETHER_BRICKS);
        block.setResistance(10.0F);
        block.setMapColor(MapColor.NETHERRACK);
        return block;
    }
    public static final String[] CANDLE_NAMES = {
            "candle", "white_candle", "orange_candle", "magenta_candle",
            "light_blue_candle", "yellow_candle", "lime_candle", "pink_candle",
            "gray_candle", "light_gray_candle", "cyan_candle", "purple_candle",
            "blue_candle", "brown_candle", "green_candle", "red_candle", "black_candle"
    };
    public static final String[] OVERWORLD_WOOD_NAMES = {
            "oak", "spruce", "birch", "jungle", "acacia", "dark_oak"
    };
    public static final String[] WOOD_SIGN_NAMES = {
            "spruce", "birch", "jungle", "acacia", "dark_oak"
    };
    public static final String[] HANGING_SIGN_NAMES = {
            "oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "crimson", "warped",
            "mangrove", "cherry", "bamboo", "pale_oak", "poplar"
    };
    public static final xy177.farmersfuturedelight.common.block.BlockChiseledBookshelf CHISELED_BOOKSHELF =
            new xy177.farmersfuturedelight.common.block.BlockChiseledBookshelf();
    public static final xy177.farmersfuturedelight.common.block.BlockPiglinHead PIGLIN_HEAD =
            new xy177.farmersfuturedelight.common.block.BlockPiglinHead();
    public static final BlockWoodStandingSign[] WOOD_STANDING_SIGNS = standingWoodSigns();
    public static final BlockWoodWallSign[] WOOD_WALL_SIGNS = wallWoodSigns();
    public static final xy177.farmersfuturedelight.common.block.BlockHangingSign[] HANGING_SIGNS = hangingSigns(false);
    public static final xy177.farmersfuturedelight.common.block.BlockHangingSign[] WALL_HANGING_SIGNS = hangingSigns(true);
    public static final BlockWoodStandingSign CRIMSON_SIGN = new BlockWoodStandingSign("crimson");
    public static final BlockWoodWallSign CRIMSON_WALL_SIGN = new BlockWoodWallSign("crimson");
    public static final BlockWoodStandingSign WARPED_SIGN = new BlockWoodStandingSign("warped");
    public static final BlockWoodWallSign WARPED_WALL_SIGN = new BlockWoodWallSign("warped");
    private static final MapColor[] STRIPPED_WOOD_MAP_COLORS = {
            MapColor.WOOD, MapColor.OBSIDIAN, MapColor.SAND,
            MapColor.DIRT, MapColor.ADOBE, MapColor.BROWN
    };
    public static final String[] CORAL_NAMES = {
            "tube", "brain", "bubble", "fire", "horn"
    };

    public static final BlockSweetBerryBush SWEET_BERRY_BUSH = new BlockSweetBerryBush();
    public static final BlockMoss MOSS_BLOCK = new BlockMoss();
    public static final BlockMossCarpet MOSS_CARPET = new BlockMossCarpet();
    public static final BlockPaleMoss PALE_MOSS_BLOCK = new BlockPaleMoss();
    public static final BlockPaleMossCarpet PALE_MOSS_CARPET = new BlockPaleMossCarpet();
    public static final BlockPaleHangingMoss PALE_HANGING_MOSS = new BlockPaleHangingMoss();
    public static final BlockEyeblossom OPEN_EYEBLOSSOM = new BlockEyeblossom(true);
    public static final BlockEyeblossom CLOSED_EYEBLOSSOM = new BlockEyeblossom(false);
    public static final BlockPottedNetherPlant POTTED_OPEN_EYEBLOSSOM =
            flowerPot("potted_open_eyeblossom", OPEN_EYEBLOSSOM);
    public static final BlockPottedNetherPlant POTTED_CLOSED_EYEBLOSSOM =
            flowerPot("potted_closed_eyeblossom", CLOSED_EYEBLOSSOM);
    public static final BlockCaveVines CAVE_VINES = new BlockCaveVines();
    public static final BlockCaveVinesPlant CAVE_VINES_PLANT = new BlockCaveVinesPlant();
    public static final BlockAzalea AZALEA = new BlockAzalea(false);
    public static final BlockAzalea FLOWERING_AZALEA = new BlockAzalea(true);
    public static final BlockPottedNetherPlant POTTED_AZALEA_BUSH =
            new BlockPottedNetherPlant("potted_azalea_bush", AZALEA);
    public static final BlockPottedNetherPlant POTTED_FLOWERING_AZALEA_BUSH =
            new BlockPottedNetherPlant("potted_flowering_azalea_bush", FLOWERING_AZALEA);
    public static final BlockAzaleaLeaves AZALEA_LEAVES = new BlockAzaleaLeaves(false);
    public static final BlockAzaleaLeaves FLOWERING_AZALEA_LEAVES = new BlockAzaleaLeaves(true);
    public static final BlockSmallDripleaf SMALL_DRIPLEAF = new BlockSmallDripleaf();
    public static final BlockBigDripleafStem BIG_DRIPLEAF_STEM = new BlockBigDripleafStem();
    public static final BlockBigDripleaf BIG_DRIPLEAF = new BlockBigDripleaf("big_dripleaf", false);
    public static final BlockBigDripleaf BIG_DRIPLEAF_WATERLOGGED =
            new BlockBigDripleaf("big_dripleaf_waterlogged", true);
    public static final BlockRootedDirt ROOTED_DIRT = new BlockRootedDirt();
    public static final BlockHangingRoots HANGING_ROOTS = new BlockHangingRoots();
    public static final BlockSporeBlossom SPORE_BLOSSOM = new BlockSporeBlossom();
    public static final BlockGlowLichen GLOW_LICHEN = new BlockGlowLichen("glow_lichen", 0);
    public static final BlockGlowLichen[] GLOW_LICHEN_VARIANTS = new BlockGlowLichen[] {
            GLOW_LICHEN,
            new BlockGlowLichen("glow_lichen_1", 1),
            new BlockGlowLichen("glow_lichen_2", 2),
            new BlockGlowLichen("glow_lichen_3", 3),
            new BlockGlowLichen("glow_lichen_4", 4),
            new BlockGlowLichen("glow_lichen_5", 5),
            new BlockGlowLichen("glow_lichen_6", 6),
            new BlockGlowLichen("glow_lichen_7", 7)
    };
    public static final BlockCreakingHeart CREAKING_HEART = new BlockCreakingHeart();
    public static final BlockGlowLichen RESIN_CLUMP = new BlockGlowLichen("resin_clump", 0, true);
    public static final BlockGlowLichen[] RESIN_CLUMP_VARIANTS = {
            RESIN_CLUMP,
            new BlockGlowLichen("resin_clump_1", 1, true),
            new BlockGlowLichen("resin_clump_2", 2, true),
            new BlockGlowLichen("resin_clump_3", 3, true),
            new BlockGlowLichen("resin_clump_4", 4, true),
            new BlockGlowLichen("resin_clump_5", 5, true),
            new BlockGlowLichen("resin_clump_6", 6, true),
            new BlockGlowLichen("resin_clump_7", 7, true)
    };
    public static final BlockFutureStone RESIN_BLOCK = new BlockFutureStone("resin_block", 0.0F, 0.0F, FFDSounds.RESIN) {
        @Override
        public boolean canHarvestBlock(net.minecraft.world.IBlockAccess world, net.minecraft.util.math.BlockPos pos,
                                       net.minecraft.entity.player.EntityPlayer player) {
            return true;
        }
    }.setMapColor(MapColor.ADOBE);
    public static final BlockFutureStone RESIN_BRICKS = new BlockFutureStone("resin_bricks", 1.5F, 6.0F, FFDSounds.RESIN_BRICKS)
            .setMapColor(MapColor.ADOBE);
    public static final BlockFutureStone CHISELED_RESIN_BRICKS =
            new BlockFutureStone("chiseled_resin_bricks", 1.5F, 6.0F, FFDSounds.RESIN_BRICKS).setMapColor(MapColor.ADOBE);
    public static final BlockFutureStairs RESIN_BRICK_STAIRS = new BlockFutureStairs(
            "resin_brick_stairs", RESIN_BRICKS.getDefaultState(), FFDSounds.RESIN_BRICKS, 1.5F, 6.0F, "pickaxe");
    public static final BlockFutureSlab.Half RESIN_BRICK_SLAB = new BlockFutureSlab.Half(
            "resin_brick_slab", FFDSounds.RESIN_BRICKS, MapColor.ADOBE);
    public static final BlockFutureSlab.Double RESIN_BRICK_DOUBLE_SLAB = new BlockFutureSlab.Double(
            "resin_brick_double_slab", FFDSounds.RESIN_BRICKS, RESIN_BRICK_SLAB, MapColor.ADOBE);
    public static final BlockFutureWall RESIN_BRICK_WALL = new BlockFutureWall("resin_brick_wall", RESIN_BRICKS);
    public static final BlockAmethyst AMETHYST_BLOCK =
            new BlockAmethyst("amethyst_block", FFDSounds.AMETHYST);
    public static final BlockBuddingAmethyst BUDDING_AMETHYST = new BlockBuddingAmethyst();
    public static final BlockAmethystCluster SMALL_AMETHYST_BUD =
            new BlockAmethystCluster("small_amethyst_bud", 3.0F, 8.0F, 1,
                    FFDSounds.SMALL_AMETHYST_BUD, false);
    public static final BlockAmethystCluster MEDIUM_AMETHYST_BUD =
            new BlockAmethystCluster("medium_amethyst_bud", 4.0F, 10.0F, 2,
                    FFDSounds.MEDIUM_AMETHYST_BUD, false);
    public static final BlockAmethystCluster LARGE_AMETHYST_BUD =
            new BlockAmethystCluster("large_amethyst_bud", 5.0F, 10.0F, 4,
                    FFDSounds.LARGE_AMETHYST_BUD, false);
    public static final BlockAmethystCluster AMETHYST_CLUSTER =
            new BlockAmethystCluster("amethyst_cluster", 7.0F, 10.0F, 5,
                    FFDSounds.AMETHYST_CLUSTER, true);
    public static final BlockIceCrystal ICE_CRYSTAL = new BlockIceCrystal();
    public static final BlockFutureStone CALCITE =
            new BlockFutureStone("calcite", 0.75F, 0.75F, FFDSounds.CALCITE)
                    .setMapColor(MapColor.WHITE_STAINED_HARDENED_CLAY);
    public static final xy177.farmersfuturedelight.common.block.BlockBasalt BASALT = new xy177.farmersfuturedelight.common.block.BlockBasalt("basalt");
    public static final xy177.farmersfuturedelight.common.block.BlockBasalt POLISHED_BASALT = new xy177.farmersfuturedelight.common.block.BlockBasalt("polished_basalt");
    public static final xy177.farmersfuturedelight.common.block.BlockNetherGoldOre NETHER_GOLD_ORE = new xy177.farmersfuturedelight.common.block.BlockNetherGoldOre();
    public static final BlockFutureStone SMOOTH_BASALT =
            new BlockFutureStone("smooth_basalt", 1.25F, 4.2F, FFDSounds.BASALT);
    public static final BlockTintedGlass TINTED_GLASS = new BlockTintedGlass();
    public static final BlockFutureStone DRIPSTONE_BLOCK =
            new BlockFutureStone("dripstone_block", 1.5F, 1.0F, FFDSounds.DRIPSTONE_BLOCK);
    public static final BlockPointedDripstone POINTED_DRIPSTONE = new BlockPointedDripstone();
    public static final BlockIcicle ICICLE = new BlockIcicle();
    public static final BlockBrittleIce BRITTLE_ICE = new BlockBrittleIce();
    public static final BlockIronChain IRON_CHAIN = new BlockIronChain();
    public static final BlockLantern LANTERN = new BlockLantern();
    public static final xy177.farmersfuturedelight.common.block.BlockSoulSoil SOUL_SOIL =
            new xy177.farmersfuturedelight.common.block.BlockSoulSoil();
    public static final xy177.farmersfuturedelight.common.block.BlockSoulFire SOUL_FIRE =
            new xy177.farmersfuturedelight.common.block.BlockSoulFire();
    public static final xy177.farmersfuturedelight.common.block.BlockSoulTorch SOUL_TORCH =
            new xy177.farmersfuturedelight.common.block.BlockSoulTorch();
    public static final BlockLantern SOUL_LANTERN = new BlockLantern(true);
    public static final xy177.farmersfuturedelight.common.block.BlockCampfire SOUL_CAMPFIRE =
            new xy177.farmersfuturedelight.common.block.BlockCampfire(true);
    public static final BlockFutureFlower CORNFLOWER = new BlockFutureFlower("cornflower", false);
    public static final BlockFutureFlower LILY_OF_THE_VALLEY = new BlockFutureFlower("lily_of_the_valley", false);
    public static final BlockFutureFlower WITHER_ROSE = new BlockFutureFlower("wither_rose", true);
    public static final BlockFutureFlower GOLDEN_DANDELION = new BlockFutureFlower("golden_dandelion", false);
    public static final BlockPottedNetherPlant POTTED_GOLDEN_DANDELION = flowerPot("potted_golden_dandelion", GOLDEN_DANDELION);
    public static final BlockPottedNetherPlant POTTED_CORNFLOWER = flowerPot("potted_cornflower", CORNFLOWER);
    public static final BlockPottedNetherPlant POTTED_LILY_OF_THE_VALLEY = flowerPot("potted_lily_of_the_valley", LILY_OF_THE_VALLEY);
    public static final BlockPottedNetherPlant POTTED_WITHER_ROSE = flowerPot("potted_wither_rose", WITHER_ROSE);
    public static final BlockBamboo BAMBOO = new BlockBamboo();
    public static final BlockScaffolding SCAFFOLDING = new BlockScaffolding();
    public static final BlockBambooSapling BAMBOO_SAPLING = new BlockBambooSapling();
    public static final BlockPottedNetherPlant POTTED_BAMBOO = new BlockPottedNetherPlant("potted_bamboo", BAMBOO) {
        @Override
        protected net.minecraft.item.ItemStack plantStack() {
            return FFDItems.effectiveStack(FFDItems.BAMBOO);
        }
    };
    public static final BlockLight LIGHT = new BlockLight();
    public static final BlockCandle[] CANDLES = candles();
    public static final BlockCandleCake[] CANDLE_CAKES = candleCakes(CANDLES);
    public static final BlockCandle CANDLE = CANDLES[0];
    public static final BlockCandleCake CANDLE_CAKE = CANDLE_CAKES[0];
    public static final BlockPowderSnow POWDER_SNOW = new BlockPowderSnow();
    public static final BlockFutureCauldron LAVA_CAULDRON = new BlockFutureCauldron(
            "lava_cauldron", BlockFutureCauldron.Content.LAVA);
    public static final BlockFutureCauldron POWDER_SNOW_CAULDRON = new BlockFutureCauldron(
            "powder_snow_cauldron", BlockFutureCauldron.Content.POWDER_SNOW);
    public static final BlockBlackstone BLACKSTONE =
            new BlockBlackstone("blackstone", 1.5F, SoundType.STONE);
    public static final BlockBlackstone POLISHED_BLACKSTONE =
            new BlockBlackstone("polished_blackstone", 2.0F, SoundType.STONE);
    public static final BlockBlackstone POLISHED_BLACKSTONE_BRICKS =
            new BlockBlackstone("polished_blackstone_bricks", 1.5F, SoundType.STONE);
    public static final BlockBlackstone CRACKED_POLISHED_BLACKSTONE_BRICKS =
            new BlockBlackstone("cracked_polished_blackstone_bricks", 1.5F, SoundType.STONE);
    public static final BlockBlackstone CHISELED_POLISHED_BLACKSTONE =
            new BlockBlackstone("chiseled_polished_blackstone", 1.5F, SoundType.STONE);
    public static final BlockBlackstone.Gilded GILDED_BLACKSTONE =
            new BlockBlackstone.Gilded(FFDSounds.GILDED_BLACKSTONE);
    public static final BlockFutureStairs BLACKSTONE_STAIRS = blackstoneProperties(
            new BlockFutureStairs("blackstone_stairs", BLACKSTONE.getDefaultState(), SoundType.STONE), 1.5F);
    public static final BlockFutureSlab.Half BLACKSTONE_SLAB = blackstoneProperties(
            new BlockFutureSlab.Half("blackstone_slab", SoundType.STONE), 2.0F);
    public static final BlockFutureSlab.Double BLACKSTONE_DOUBLE_SLAB = blackstoneProperties(
            new BlockFutureSlab.Double("blackstone_double_slab", SoundType.STONE, BLACKSTONE_SLAB), 2.0F);
    public static final xy177.farmersfuturedelight.common.block.BlockModernWall BLACKSTONE_WALL =
            new xy177.farmersfuturedelight.common.block.BlockModernWall("blackstone_wall", BLACKSTONE.getDefaultState(), 1.5F, 6.0F);
    public static final BlockFutureStairs POLISHED_BLACKSTONE_STAIRS = blackstoneProperties(
            new BlockFutureStairs("polished_blackstone_stairs", POLISHED_BLACKSTONE.getDefaultState(), SoundType.STONE), 2.0F);
    public static final BlockFutureSlab.Half POLISHED_BLACKSTONE_SLAB = blackstoneProperties(
            new BlockFutureSlab.Half("polished_blackstone_slab", SoundType.STONE), 2.0F);
    public static final BlockFutureSlab.Double POLISHED_BLACKSTONE_DOUBLE_SLAB = blackstoneProperties(
            new BlockFutureSlab.Double("polished_blackstone_double_slab", SoundType.STONE, POLISHED_BLACKSTONE_SLAB), 2.0F);
    public static final xy177.farmersfuturedelight.common.block.BlockModernWall POLISHED_BLACKSTONE_WALL =
            new xy177.farmersfuturedelight.common.block.BlockModernWall("polished_blackstone_wall", POLISHED_BLACKSTONE.getDefaultState(), 2.0F, 6.0F);
    public static final BlockFutureStairs POLISHED_BLACKSTONE_BRICK_STAIRS = blackstoneProperties(
            new BlockFutureStairs("polished_blackstone_brick_stairs", POLISHED_BLACKSTONE_BRICKS.getDefaultState(), SoundType.STONE), 1.5F);
    public static final BlockFutureSlab.Half POLISHED_BLACKSTONE_BRICK_SLAB = blackstoneProperties(
            new BlockFutureSlab.Half("polished_blackstone_brick_slab", SoundType.STONE), 2.0F);
    public static final BlockFutureSlab.Double POLISHED_BLACKSTONE_BRICK_DOUBLE_SLAB = blackstoneProperties(
            new BlockFutureSlab.Double("polished_blackstone_brick_double_slab", SoundType.STONE, POLISHED_BLACKSTONE_BRICK_SLAB), 2.0F);
    public static final xy177.farmersfuturedelight.common.block.BlockModernWall POLISHED_BLACKSTONE_BRICK_WALL =
            new xy177.farmersfuturedelight.common.block.BlockModernWall("polished_blackstone_brick_wall", POLISHED_BLACKSTONE_BRICKS.getDefaultState(), 1.5F, 6.0F);
    public static final BlockBlackstone.Button POLISHED_BLACKSTONE_BUTTON = new BlockBlackstone.Button();
    public static final BlockBlackstone.PressurePlate POLISHED_BLACKSTONE_PRESSURE_PLATE = new BlockBlackstone.PressurePlate();

    public static final BlockDeepslate DEEPSLATE = new BlockDeepslate();
    public static final BlockFutureStone COBBLED_DEEPSLATE =
            new BlockFutureStone("cobbled_deepslate", 3.5F, 6.0F, FFDSounds.DEEPSLATE);
    public static final BlockFutureStone POLISHED_DEEPSLATE =
            new BlockFutureStone("polished_deepslate", 3.5F, 6.0F, FFDSounds.DEEPSLATE_BRICKS);
    public static final BlockFutureStone DEEPSLATE_BRICKS =
            new BlockFutureStone("deepslate_bricks", 3.5F, 6.0F, FFDSounds.DEEPSLATE_BRICKS);
    public static final BlockFutureStone CRACKED_DEEPSLATE_BRICKS =
            new BlockFutureStone("cracked_deepslate_bricks", 3.5F, 6.0F, FFDSounds.DEEPSLATE_BRICKS);
    public static final BlockFutureStone DEEPSLATE_TILES =
            new BlockFutureStone("deepslate_tiles", 3.5F, 6.0F, FFDSounds.DEEPSLATE_BRICKS);
    public static final BlockFutureStone CRACKED_DEEPSLATE_TILES =
            new BlockFutureStone("cracked_deepslate_tiles", 3.5F, 6.0F, FFDSounds.DEEPSLATE_BRICKS);
    public static final BlockFutureStone CHISELED_DEEPSLATE =
            new BlockFutureStone("chiseled_deepslate", 3.5F, 6.0F, FFDSounds.DEEPSLATE_BRICKS);
    public static final BlockFutureStone TUFF =
            new BlockFutureStone("tuff", 1.5F, 6.0F, FFDSounds.TUFF)
                    .setMapColor(MapColor.GRAY_STAINED_HARDENED_CLAY);
    public static final BlockInfestedDeepslate INFESTED_DEEPSLATE = new BlockInfestedDeepslate();

    public static final BlockFutureStairs COBBLED_DEEPSLATE_STAIRS = new BlockFutureStairs(
            "cobbled_deepslate_stairs", COBBLED_DEEPSLATE.getDefaultState(), FFDSounds.DEEPSLATE);
    public static final BlockFutureStairs POLISHED_DEEPSLATE_STAIRS = new BlockFutureStairs(
            "polished_deepslate_stairs", POLISHED_DEEPSLATE.getDefaultState(), FFDSounds.DEEPSLATE_BRICKS);
    public static final BlockFutureStairs DEEPSLATE_BRICK_STAIRS = new BlockFutureStairs(
            "deepslate_brick_stairs", DEEPSLATE_BRICKS.getDefaultState(), FFDSounds.DEEPSLATE_BRICKS);
    public static final BlockFutureStairs DEEPSLATE_TILE_STAIRS = new BlockFutureStairs(
            "deepslate_tile_stairs", DEEPSLATE_TILES.getDefaultState(), FFDSounds.DEEPSLATE_BRICKS);

    public static final BlockFutureSlab.Half COBBLED_DEEPSLATE_SLAB =
            new BlockFutureSlab.Half("cobbled_deepslate_slab", FFDSounds.DEEPSLATE);
    public static final BlockFutureSlab.Double COBBLED_DEEPSLATE_DOUBLE_SLAB =
            new BlockFutureSlab.Double("cobbled_deepslate_double_slab", FFDSounds.DEEPSLATE,
                    COBBLED_DEEPSLATE_SLAB);
    public static final BlockFutureSlab.Half POLISHED_DEEPSLATE_SLAB =
            new BlockFutureSlab.Half("polished_deepslate_slab", FFDSounds.DEEPSLATE_BRICKS);
    public static final BlockFutureSlab.Double POLISHED_DEEPSLATE_DOUBLE_SLAB =
            new BlockFutureSlab.Double("polished_deepslate_double_slab", FFDSounds.DEEPSLATE_BRICKS,
                    POLISHED_DEEPSLATE_SLAB);
    public static final BlockFutureSlab.Half DEEPSLATE_BRICK_SLAB =
            new BlockFutureSlab.Half("deepslate_brick_slab", FFDSounds.DEEPSLATE_BRICKS);
    public static final BlockFutureSlab.Double DEEPSLATE_BRICK_DOUBLE_SLAB =
            new BlockFutureSlab.Double("deepslate_brick_double_slab", FFDSounds.DEEPSLATE_BRICKS,
                    DEEPSLATE_BRICK_SLAB);
    public static final BlockFutureSlab.Half DEEPSLATE_TILE_SLAB =
            new BlockFutureSlab.Half("deepslate_tile_slab", FFDSounds.DEEPSLATE_BRICKS);
    public static final BlockFutureSlab.Double DEEPSLATE_TILE_DOUBLE_SLAB =
            new BlockFutureSlab.Double("deepslate_tile_double_slab", FFDSounds.DEEPSLATE_BRICKS,
                    DEEPSLATE_TILE_SLAB);

    public static final BlockFutureWall COBBLED_DEEPSLATE_WALL =
            new BlockFutureWall("cobbled_deepslate_wall", COBBLED_DEEPSLATE);
    public static final BlockFutureWall POLISHED_DEEPSLATE_WALL =
            new BlockFutureWall("polished_deepslate_wall", POLISHED_DEEPSLATE);
    public static final BlockFutureWall DEEPSLATE_BRICK_WALL =
            new BlockFutureWall("deepslate_brick_wall", DEEPSLATE_BRICKS);
    public static final BlockFutureWall DEEPSLATE_TILE_WALL =
            new BlockFutureWall("deepslate_tile_wall", DEEPSLATE_TILES);

    public static final BlockFutureOre DEEPSLATE_COAL_ORE =
            new BlockFutureOre("deepslate_coal_ore", BlockFutureOre.Drop.COAL, 0);
    public static final BlockFutureOre DEEPSLATE_IRON_ORE =
            new BlockFutureOre("deepslate_iron_ore", BlockFutureOre.Drop.IRON, 1);
    public static final BlockFutureOre DEEPSLATE_COPPER_ORE =
            new BlockFutureOre("deepslate_copper_ore", BlockFutureOre.Drop.COPPER, 1);
    public static final BlockFutureOre DEEPSLATE_GOLD_ORE =
            new BlockFutureOre("deepslate_gold_ore", BlockFutureOre.Drop.GOLD, 2);
    public static final BlockFutureRedstoneOre DEEPSLATE_REDSTONE_ORE =
            new BlockFutureRedstoneOre();
    public static final BlockFutureOre DEEPSLATE_LAPIS_ORE =
            new BlockFutureOre("deepslate_lapis_ore", BlockFutureOre.Drop.LAPIS, 1);
    public static final BlockFutureOre DEEPSLATE_DIAMOND_ORE =
            new BlockFutureOre("deepslate_diamond_ore", BlockFutureOre.Drop.DIAMOND, 2);
    public static final BlockFutureOre DEEPSLATE_EMERALD_ORE =
            new BlockFutureOre("deepslate_emerald_ore", BlockFutureOre.Drop.EMERALD, 2);
    public static final BlockFutureOre COPPER_ORE = new BlockFutureOre(
            "copper_ore", BlockFutureOre.Drop.COPPER, 1, 3.0F, net.minecraft.block.SoundType.STONE);

    public static final BlockFutureMetal RAW_IRON_BLOCK = new BlockFutureMetal("raw_iron_block", 1);
    public static final BlockFutureMetal RAW_GOLD_BLOCK = new BlockFutureMetal("raw_gold_block", 2);
    public static final BlockFutureMetal RAW_COPPER_BLOCK = new BlockFutureMetal("raw_copper_block", 1);
    public static final BlockFutureMetal[] RAW_ORE_BLOCKS = rawOreBlocks();

    public static final BlockWeatheringCopper[] COPPER_BLOCKS = new BlockWeatheringCopper[] {
            copperBlock("copper_block", CopperWeathering.WeatherState.UNAFFECTED, false),
            copperBlock("exposed_copper", CopperWeathering.WeatherState.EXPOSED, false),
            copperBlock("weathered_copper", CopperWeathering.WeatherState.WEATHERED, false),
            copperBlock("oxidized_copper", CopperWeathering.WeatherState.OXIDIZED, false)
    };
    public static final BlockWeatheringCopper[] WAXED_COPPER_BLOCKS = new BlockWeatheringCopper[] {
            copperBlock("waxed_copper_block", CopperWeathering.WeatherState.UNAFFECTED, true),
            copperBlock("waxed_exposed_copper", CopperWeathering.WeatherState.EXPOSED, true),
            copperBlock("waxed_weathered_copper", CopperWeathering.WeatherState.WEATHERED, true),
            copperBlock("waxed_oxidized_copper", CopperWeathering.WeatherState.OXIDIZED, true)
    };
    public static final BlockWeatheringCopper[] CUT_COPPER_BLOCKS = new BlockWeatheringCopper[] {
            copperBlock("cut_copper", CopperWeathering.WeatherState.UNAFFECTED, false),
            copperBlock("exposed_cut_copper", CopperWeathering.WeatherState.EXPOSED, false),
            copperBlock("weathered_cut_copper", CopperWeathering.WeatherState.WEATHERED, false),
            copperBlock("oxidized_cut_copper", CopperWeathering.WeatherState.OXIDIZED, false)
    };
    public static final BlockWeatheringCopper[] WAXED_CUT_COPPER_BLOCKS = new BlockWeatheringCopper[] {
            copperBlock("waxed_cut_copper", CopperWeathering.WeatherState.UNAFFECTED, true),
            copperBlock("waxed_exposed_cut_copper", CopperWeathering.WeatherState.EXPOSED, true),
            copperBlock("waxed_weathered_cut_copper", CopperWeathering.WeatherState.WEATHERED, true),
            copperBlock("waxed_oxidized_cut_copper", CopperWeathering.WeatherState.OXIDIZED, true)
    };
    public static final BlockWeatheringCopperStairs[] CUT_COPPER_STAIRS = copperStairs(
            new String[] {"cut_copper_stairs", "exposed_cut_copper_stairs",
                    "weathered_cut_copper_stairs", "oxidized_cut_copper_stairs"},
            CUT_COPPER_BLOCKS, false);
    public static final BlockWeatheringCopperStairs[] WAXED_CUT_COPPER_STAIRS = copperStairs(
            new String[] {"waxed_cut_copper_stairs", "waxed_exposed_cut_copper_stairs",
                    "waxed_weathered_cut_copper_stairs", "waxed_oxidized_cut_copper_stairs"},
            WAXED_CUT_COPPER_BLOCKS, true);
    public static final BlockWeatheringCopperSlab.Half[] CUT_COPPER_SLABS = copperSlabs(
            new String[] {"cut_copper_slab", "exposed_cut_copper_slab",
                    "weathered_cut_copper_slab", "oxidized_cut_copper_slab"}, false);
    public static final BlockWeatheringCopperSlab.Half[] WAXED_CUT_COPPER_SLABS = copperSlabs(
            new String[] {"waxed_cut_copper_slab", "waxed_exposed_cut_copper_slab",
                    "waxed_weathered_cut_copper_slab", "waxed_oxidized_cut_copper_slab"}, true);
    public static final BlockWeatheringCopperSlab.Double[] CUT_COPPER_DOUBLE_SLABS = copperDoubleSlabs(
            new String[] {"cut_copper_double_slab", "exposed_cut_copper_double_slab",
                    "weathered_cut_copper_double_slab", "oxidized_cut_copper_double_slab"},
            CUT_COPPER_SLABS, false);
    public static final BlockWeatheringCopperSlab.Double[] WAXED_CUT_COPPER_DOUBLE_SLABS =
            copperDoubleSlabs(new String[] {"waxed_cut_copper_double_slab",
                            "waxed_exposed_cut_copper_double_slab",
                            "waxed_weathered_cut_copper_double_slab",
                            "waxed_oxidized_cut_copper_double_slab"},
                    WAXED_CUT_COPPER_SLABS, true);

    public static final BlockLightningRod[] LIGHTNING_RODS = lightningRods(
            new String[] {"lightning_rod", "exposed_lightning_rod",
                    "weathered_lightning_rod", "oxidized_lightning_rod"}, false);
    public static final BlockLightningRod[] WAXED_LIGHTNING_RODS = lightningRods(
            new String[] {"waxed_lightning_rod", "waxed_exposed_lightning_rod",
                    "waxed_weathered_lightning_rod", "waxed_oxidized_lightning_rod"}, true);
    public static final BlockLightningRod[] LIGHTNING_RODS_WATERLOGGED = lightningRods(
            new String[] {"lightning_rod", "exposed_lightning_rod",
                    "weathered_lightning_rod", "oxidized_lightning_rod"}, false, true);
    public static final BlockLightningRod[] WAXED_LIGHTNING_RODS_WATERLOGGED = lightningRods(
            new String[] {"waxed_lightning_rod", "waxed_exposed_lightning_rod",
                    "waxed_weathered_lightning_rod", "waxed_oxidized_lightning_rod"}, true, true);

    public static final BlockWeatheringCopper COPPER_BLOCK = COPPER_BLOCKS[0];
    public static final BlockWeatheringCopper CUT_COPPER = CUT_COPPER_BLOCKS[0];
    public static final BlockWeatheringCopperStairs CUT_COPPER_STAIR = CUT_COPPER_STAIRS[0];
    public static final BlockWeatheringCopperSlab.Half CUT_COPPER_SLAB = CUT_COPPER_SLABS[0];
    public static final BlockWeatheringCopperSlab.Double CUT_COPPER_DOUBLE_SLAB =
            CUT_COPPER_DOUBLE_SLABS[0];
    public static final BlockLightningRod LIGHTNING_ROD = LIGHTNING_RODS[0];
    public static final BlockKelpYoung KELP_YOUNG = new BlockKelpYoung();
    public static final BlockKelp KELP = new BlockKelp();
    public static final BlockKelpPlant KELP_PLANT = new BlockKelpPlant();
    public static final BlockDriedKelp DRIED_KELP_BLOCK = new BlockDriedKelp();
    public static final BlockSeagrass SEAGRASS = new BlockSeagrass();
    public static final BlockTallSeagrass TALL_SEAGRASS = new BlockTallSeagrass();
    public static final BlockSeaPickle SEA_PICKLE = new BlockSeaPickle();
    public static final BlockCoralBlock[] DEAD_CORAL_BLOCKS = coralBlocks(null);
    public static final BlockCoralBlock[] CORAL_BLOCKS = coralBlocks(DEAD_CORAL_BLOCKS);
    public static final BlockCoralPlant[] DEAD_CORALS = corals(false, null);
    public static final BlockCoralPlant[] CORALS = corals(false, DEAD_CORALS);
    public static final BlockCoralWallFan[] DEAD_CORAL_WALL_FANS = coralWallFans(null);
    public static final BlockCoralWallFan[] CORAL_WALL_FANS = coralWallFans(DEAD_CORAL_WALL_FANS);
    public static final BlockCoralPlant[] DEAD_CORAL_FANS = corals(true, null);
    public static final BlockCoralPlant[] CORAL_FANS = corals(true, DEAD_CORAL_FANS);
    public static final BlockTurtleEgg TURTLE_EGG = new BlockTurtleEgg();
    public static final BlockBlueIce BLUE_ICE = new BlockBlueIce();
    public static final BlockConduit CONDUIT = new BlockConduit();
    public static final BlockBubbleColumn BUBBLE_COLUMN = new BlockBubbleColumn();
    public static final BlockStrippedLog[] WOODS = overworldWoods();
    public static final BlockStrippedLog[] STRIPPED_LOGS = strippedLogs(false);
    public static final BlockStrippedLog[] STRIPPED_WOODS = strippedLogs(true);
    public static final BlockOverworldTrapDoor[] OVERWORLD_TRAPDOORS = overworldTrapdoors(false);
    public static final BlockOverworldTrapDoor[] OVERWORLD_TRAPDOORS_WATERLOGGED = overworldTrapdoors(true);
    public static final BlockOverworldButton[] OVERWORLD_BUTTONS = overworldButtons();
    public static final BlockOverworldPressurePlate[] OVERWORLD_PRESSURE_PLATES = overworldPressurePlates();
    public static final BlockNoFacePumpkin PUMPKIN = new BlockNoFacePumpkin();
    public static final BlockFutureStairs[] PRISMARINE_STAIRS = prismarineStairs();
    public static final BlockFutureSlab.Half[] PRISMARINE_SLABS = prismarineSlabs();
    public static final BlockFutureSlab.Double[] PRISMARINE_DOUBLE_SLABS =
            prismarineDoubleSlabs(PRISMARINE_SLABS);
    public static final BlockHoney HONEY_BLOCK = new BlockHoney();
    public static final BlockHoneycomb HONEYCOMB_BLOCK = new BlockHoneycomb();
    public static final BlockBeehive BEE_NEST = new BlockBeehive(true);
    public static final BlockBeehive BEEHIVE = new BlockBeehive(false);
    public static final BlockNetherNylium CRIMSON_NYLIUM = new BlockNetherNylium(false);
    public static final BlockNetherNylium WARPED_NYLIUM = new BlockNetherNylium(true);
    public static final BlockNetherFungus CRIMSON_FUNGUS = new BlockNetherFungus(false);
    public static final BlockNetherFungus WARPED_FUNGUS = new BlockNetherFungus(true);
    public static final BlockNetherPlant CRIMSON_ROOTS = new BlockNetherPlant("crimson_roots");
    public static final BlockNetherPlant WARPED_ROOTS = new BlockNetherPlant("warped_roots");
    public static final BlockNetherPlant NETHER_SPROUTS =
            new BlockNetherPlant("nether_sprouts", 12.0D, 3.0D);
    public static final BlockPottedNetherPlant POTTED_CRIMSON_FUNGUS =
            new BlockPottedNetherPlant("potted_crimson_fungus", CRIMSON_FUNGUS);
    public static final BlockPottedNetherPlant POTTED_WARPED_FUNGUS =
            new BlockPottedNetherPlant("potted_warped_fungus", WARPED_FUNGUS);
    public static final BlockPottedNetherPlant POTTED_CRIMSON_ROOTS =
            new BlockPottedNetherPlant("potted_crimson_roots", CRIMSON_ROOTS);
    public static final BlockPottedNetherPlant POTTED_WARPED_ROOTS =
            new BlockPottedNetherPlant("potted_warped_roots", WARPED_ROOTS);
    public static final BlockNetherVine WEEPING_VINES = new BlockNetherVine("weeping_vines", false, false);
    public static final BlockNetherVinePlant WEEPING_VINES_PLANT = new BlockNetherVinePlant("weeping_vines_plant", false);
    public static final BlockNetherVine TWISTING_VINES = new BlockNetherVine("twisting_vines", true, true);
    public static final BlockNetherVinePlant TWISTING_VINES_PLANT = new BlockNetherVinePlant("twisting_vines_plant", true);
    public static final BlockNetherStem CRIMSON_STEM = new BlockNetherStem("crimson_stem");
    public static final BlockNetherStem STRIPPED_CRIMSON_STEM = new BlockNetherStem("stripped_crimson_stem");
    public static final BlockNetherStem CRIMSON_HYPHAE = new BlockNetherStem("crimson_hyphae");
    public static final BlockNetherStem STRIPPED_CRIMSON_HYPHAE = new BlockNetherStem("stripped_crimson_hyphae");
    public static final BlockNetherStem WARPED_STEM = new BlockNetherStem("warped_stem");
    public static final BlockNetherStem STRIPPED_WARPED_STEM = new BlockNetherStem("stripped_warped_stem");
    public static final BlockNetherStem WARPED_HYPHAE = new BlockNetherStem("warped_hyphae");
    public static final BlockNetherStem STRIPPED_WARPED_HYPHAE = new BlockNetherStem("stripped_warped_hyphae");
    public static final BlockNetherBlock WARPED_WART_BLOCK = new BlockNetherBlock("warped_wart_block",
            net.minecraft.block.material.Material.GRASS, FFDSounds.WART_BLOCK, 1.0F);
    public static final BlockNetherBlock SHROOMLIGHT = new BlockNetherBlock("shroomlight",
            net.minecraft.block.material.Material.GLASS, FFDSounds.SHROOMLIGHT, 1.0F);
    public static final BlockNetherPlanks CRIMSON_PLANKS = new BlockNetherPlanks("crimson_planks");
    public static final BlockNetherPlanks WARPED_PLANKS = new BlockNetherPlanks("warped_planks");
    public static final BlockNetherStairs CRIMSON_STAIRS = new BlockNetherStairs("crimson_stairs",
            CRIMSON_PLANKS.getDefaultState());
    public static final BlockNetherStairs WARPED_STAIRS = new BlockNetherStairs("warped_stairs",
            WARPED_PLANKS.getDefaultState());
    public static final BlockNetherSlab.Half CRIMSON_SLAB = new BlockNetherSlab.Half("crimson_slab", true);
    public static final BlockNetherSlab.Double CRIMSON_DOUBLE_SLAB = new BlockNetherSlab.Double("crimson_double_slab", true);
    public static final BlockNetherSlab.Half WARPED_SLAB = new BlockNetherSlab.Half("warped_slab", false);
    public static final BlockNetherSlab.Double WARPED_DOUBLE_SLAB = new BlockNetherSlab.Double("warped_double_slab", false);
    public static final BlockNetherFence CRIMSON_FENCE = new BlockNetherFence("crimson_fence");
    public static final BlockNetherFence WARPED_FENCE = new BlockNetherFence("warped_fence");
    public static final BlockNetherFenceGate CRIMSON_FENCE_GATE = new BlockNetherFenceGate("crimson_fence_gate");
    public static final BlockNetherFenceGate WARPED_FENCE_GATE = new BlockNetherFenceGate("warped_fence_gate");
    public static final BlockNetherDoor CRIMSON_DOOR = new BlockNetherDoor("crimson_door");
    public static final BlockNetherDoor WARPED_DOOR = new BlockNetherDoor("warped_door");
    public static final BlockNetherTrapDoor CRIMSON_TRAPDOOR = new BlockNetherTrapDoor("crimson_trapdoor");
    public static final BlockNetherTrapDoor WARPED_TRAPDOOR = new BlockNetherTrapDoor("warped_trapdoor");
    public static final BlockNetherTrapDoor CRIMSON_TRAPDOOR_WATERLOGGED =
            new BlockNetherTrapDoor("crimson_trapdoor", true);
    public static final BlockNetherTrapDoor WARPED_TRAPDOOR_WATERLOGGED =
            new BlockNetherTrapDoor("warped_trapdoor", true);
    public static final BlockNetherButton CRIMSON_BUTTON = new BlockNetherButton("crimson_button");
    public static final BlockNetherButton WARPED_BUTTON = new BlockNetherButton("warped_button");
    public static final BlockNetherPressurePlate CRIMSON_PRESSURE_PLATE = new BlockNetherPressurePlate("crimson_pressure_plate");
    public static final BlockNetherPressurePlate WARPED_PRESSURE_PLATE = new BlockNetherPressurePlate("warped_pressure_plate");

    static {
        registerWaterloggedRendering(FFDStoneDecor.blocks().toArray(new Block[0]));
        registerWaterloggedRendering(FFDDeepFreezeDecor.blocks().toArray(new Block[0]));
        registerWaterloggedRendering(FFDSulfurContent.blocks().stream()
                .filter(IWaterloggableBlock.class::isInstance).toArray(Block[]::new));
        SHROOMLIGHT.setLightLevel(1.0F);
        registerCopperFamily(COPPER_BLOCKS, WAXED_COPPER_BLOCKS);
        registerCopperFamily(CUT_COPPER_BLOCKS, WAXED_CUT_COPPER_BLOCKS);
        registerCopperFamily(CUT_COPPER_STAIRS, WAXED_CUT_COPPER_STAIRS);
        registerCopperFamily(CUT_COPPER_SLABS, WAXED_CUT_COPPER_SLABS);
        registerCopperFamily(CUT_COPPER_DOUBLE_SLABS, WAXED_CUT_COPPER_DOUBLE_SLABS);
        registerCopperFamily(LIGHTNING_RODS, WAXED_LIGHTNING_RODS);
        registerCopperFamily(LIGHTNING_RODS_WATERLOGGED,
                WAXED_LIGHTNING_RODS_WATERLOGGED);
        registerWaterloggedRendering(AZALEA_LEAVES, FLOWERING_AZALEA_LEAVES,
                KELP_YOUNG, KELP, KELP_PLANT, SEAGRASS,
                TALL_SEAGRASS, SEA_PICKLE, SMALL_DRIPLEAF, BIG_DRIPLEAF_STEM,
                BIG_DRIPLEAF, BIG_DRIPLEAF_WATERLOGGED, HANGING_ROOTS,
                SMALL_AMETHYST_BUD, MEDIUM_AMETHYST_BUD, LARGE_AMETHYST_BUD,
                AMETHYST_CLUSTER, IRON_CHAIN, LANTERN);
        registerWaterloggedRendering(BLACKSTONE_STAIRS, POLISHED_BLACKSTONE_STAIRS,
                POLISHED_BLACKSTONE_BRICK_STAIRS, BLACKSTONE_SLAB, BLACKSTONE_DOUBLE_SLAB,
                POLISHED_BLACKSTONE_SLAB, POLISHED_BLACKSTONE_DOUBLE_SLAB,
                POLISHED_BLACKSTONE_BRICK_SLAB, POLISHED_BLACKSTONE_BRICK_DOUBLE_SLAB,
                BLACKSTONE_WALL, POLISHED_BLACKSTONE_WALL, POLISHED_BLACKSTONE_BRICK_WALL);
        registerWaterloggedRendering(COBBLED_DEEPSLATE_WALL, POLISHED_DEEPSLATE_WALL,
                DEEPSLATE_BRICK_WALL, DEEPSLATE_TILE_WALL);
        registerWaterloggedRendering(CANDLES);
        registerWaterloggedRendering(GLOW_LICHEN_VARIANTS);
        registerWaterloggedRendering(RESIN_CLUMP_VARIANTS);
        registerWaterloggedRendering(RESIN_BRICK_STAIRS, RESIN_BRICK_SLAB, RESIN_BRICK_DOUBLE_SLAB, RESIN_BRICK_WALL);
        registerWaterloggedRendering(DEAD_CORALS);
        registerWaterloggedRendering(CORALS);
        registerWaterloggedRendering(DEAD_CORAL_FANS);
        registerWaterloggedRendering(CORAL_FANS);
        registerWaterloggedRendering(DEAD_CORAL_WALL_FANS);
        registerWaterloggedRendering(CORAL_WALL_FANS);
        registerWaterloggedRendering(CONDUIT);
        registerWaterloggedRendering(BUBBLE_COLUMN);
        registerWaterloggedRendering(PRISMARINE_STAIRS);
        registerWaterloggedRendering(PRISMARINE_SLABS);
        registerWaterloggedRendering(PRISMARINE_DOUBLE_SLABS);
        registerWaterloggedRendering(COBBLED_DEEPSLATE_STAIRS, POLISHED_DEEPSLATE_STAIRS,
                DEEPSLATE_BRICK_STAIRS, DEEPSLATE_TILE_STAIRS,
                COBBLED_DEEPSLATE_SLAB, POLISHED_DEEPSLATE_SLAB,
                DEEPSLATE_BRICK_SLAB, DEEPSLATE_TILE_SLAB,
                COBBLED_DEEPSLATE_DOUBLE_SLAB, POLISHED_DEEPSLATE_DOUBLE_SLAB,
                DEEPSLATE_BRICK_DOUBLE_SLAB, DEEPSLATE_TILE_DOUBLE_SLAB);
        registerWaterloggedRenderingArrays(CUT_COPPER_STAIRS, WAXED_CUT_COPPER_STAIRS,
                CUT_COPPER_SLABS, WAXED_CUT_COPPER_SLABS,
                CUT_COPPER_DOUBLE_SLABS, WAXED_CUT_COPPER_DOUBLE_SLABS);
        registerWaterloggedRendering(CRIMSON_STAIRS, WARPED_STAIRS,
                CRIMSON_SLAB, WARPED_SLAB, CRIMSON_FENCE, WARPED_FENCE,
                CRIMSON_TRAPDOOR, WARPED_TRAPDOOR,
                CRIMSON_TRAPDOOR_WATERLOGGED, WARPED_TRAPDOOR_WATERLOGGED);
        registerWaterloggedRenderingArrays(LIGHTNING_RODS, WAXED_LIGHTNING_RODS,
                LIGHTNING_RODS_WATERLOGGED, WAXED_LIGHTNING_RODS_WATERLOGGED);
        registerWaterloggedRenderingArrays(OVERWORLD_TRAPDOORS, OVERWORLD_TRAPDOORS_WATERLOGGED);
        registerWaterloggedRendering(CHERRY_STAIRS, CHERRY_SLAB, CHERRY_FENCE,
                CHERRY_TRAPDOOR, CHERRY_TRAPDOOR_WATERLOGGED);
        registerWaterloggedRendering(SCULK_SENSOR, SCULK_SHRIEKER, CALIBRATED_SCULK_SENSOR);
        registerWaterloggedRendering(DECORATED_POT);
        registerWaterloggedRendering(DRIED_GHAST, DRIED_GHAST_WATERLOGGED);
        registerWaterloggedRenderingArrays(HANGING_SIGNS, WALL_HANGING_SIGNS);
        registerWaterloggedRendering(SCULK_VEINS);
        registerWaterloggedRendering(MANGROVE_STAIRS, MANGROVE_SLAB, MANGROVE_FENCE,
                MANGROVE_TRAPDOOR, MANGROVE_TRAPDOOR_WATERLOGGED, MANGROVE_LEAVES,
                MANGROVE_PROPAGULE, MANGROVE_ROOTS);
        registerWaterloggedRendering(BAMBOO_STAIRS, BAMBOO_SLAB, BAMBOO_MOSAIC_STAIRS, BAMBOO_MOSAIC_SLAB,
                BAMBOO_FENCE, BAMBOO_TRAPDOOR, BAMBOO_TRAPDOOR_WATERLOGGED);
    }

    public static BlockNetherTrapDoor bambooTrapdoor(boolean waterlogged) {
        return new BlockNetherTrapDoor("bamboo_trapdoor", waterlogged,
                wet -> wet ? BAMBOO_TRAPDOOR_WATERLOGGED : BAMBOO_TRAPDOOR, FFDSounds.BAMBOO_WOOD,
                FFDSounds.BAMBOO_WOOD_TRAPDOOR_OPEN, FFDSounds.BAMBOO_WOOD_TRAPDOOR_CLOSE);
    }

    public static BlockNetherTrapDoor mangroveTrapdoor(boolean waterlogged) {
        return new BlockNetherTrapDoor("mangrove_trapdoor", waterlogged,
                wet -> wet ? MANGROVE_TRAPDOOR_WATERLOGGED : MANGROVE_TRAPDOOR, SoundType.WOOD,
                SoundEvents.BLOCK_WOODEN_TRAPDOOR_OPEN, SoundEvents.BLOCK_WOODEN_TRAPDOOR_CLOSE);
    }

    public static BlockNetherTrapDoor cherryTrapdoor(boolean waterlogged) {
        return new BlockNetherTrapDoor("cherry_trapdoor", waterlogged,
                wet -> wet ? CHERRY_TRAPDOOR_WATERLOGGED : CHERRY_TRAPDOOR,
                FFDSounds.CHERRY_WOOD, FFDSounds.CHERRY_WOOD_TRAPDOOR_OPEN, FFDSounds.CHERRY_WOOD_TRAPDOOR_CLOSE);
    }

    public static BlockNetherTrapDoor paleOakTrapdoor(boolean waterlogged) {
        return new BlockNetherTrapDoor("pale_oak_trapdoor", waterlogged,
                wet -> wet ? PALE_OAK_TRAPDOOR_WATERLOGGED : PALE_OAK_TRAPDOOR,
                SoundType.WOOD, SoundEvents.BLOCK_WOODEN_TRAPDOOR_OPEN, SoundEvents.BLOCK_WOODEN_TRAPDOOR_CLOSE);
    }

    public static BlockNetherTrapDoor poplarTrapdoor(boolean waterlogged) {
        return new BlockNetherTrapDoor("poplar_trapdoor", waterlogged,
                wet -> wet ? POPLAR_TRAPDOOR_WATERLOGGED : POPLAR_TRAPDOOR,
                SoundType.WOOD, SoundEvents.BLOCK_WOODEN_TRAPDOOR_OPEN, SoundEvents.BLOCK_WOODEN_TRAPDOOR_CLOSE);
    }

    public static BlockPottedNetherPlant flowerPot(String name, Block flower) {
        return new BlockPottedNetherPlant(name, flower) {
            @Override
            protected net.minecraft.item.ItemStack plantStack() {
                Block effective = FFDItems.effectiveBlock(flower);
                return effective == null ? net.minecraft.item.ItemStack.EMPTY
                        : new net.minecraft.item.ItemStack(net.minecraft.item.Item.getItemFromBlock(effective));
            }
        };
    }

    public static BlockCoralBlock[] coralBlocks(BlockCoralBlock[] deadVariants) {
        BlockCoralBlock[] blocks = new BlockCoralBlock[CORAL_NAMES.length];
        for (int i = 0; i < blocks.length; i++) {
            String prefix = deadVariants == null ? "dead_" : "";
            blocks[i] = new BlockCoralBlock(prefix + CORAL_NAMES[i] + "_coral_block", i,
                    deadVariants == null ? null : deadVariants[i]);
        }
        return blocks;
    }

    public static BlockCoralPlant[] corals(boolean fan, BlockCoralPlant[] deadVariants) {
        BlockCoralPlant[] blocks = new BlockCoralPlant[CORAL_NAMES.length];
        for (int i = 0; i < blocks.length; i++) {
            String prefix = deadVariants == null ? "dead_" : "";
            String suffix = fan ? "_coral_fan" : "_coral";
            blocks[i] = new BlockCoralPlant(prefix + CORAL_NAMES[i] + suffix, i, fan,
                    deadVariants == null ? null : deadVariants[i]);
        }
        return blocks;
    }

    public static <T extends Block> T blackstoneProperties(T block, float hardness) {
        block.setHardness(hardness);
        block.setResistance(6.0F / 3.0F);
        if (block instanceof BlockFutureSlab) ((BlockFutureSlab) block).setMapColor(MapColor.BLACK);
        return block;
    }

    public static BlockCoralWallFan[] coralWallFans(BlockCoralWallFan[] deadVariants) {
        BlockCoralWallFan[] blocks = new BlockCoralWallFan[CORAL_NAMES.length];
        for (int i = 0; i < blocks.length; i++) {
            String prefix = deadVariants == null ? "dead_" : "";
            blocks[i] = new BlockCoralWallFan(prefix + CORAL_NAMES[i]
                    + "_coral_wall_fan", i, deadVariants == null ? null : deadVariants[i]);
        }
        return blocks;
    }

    public static BlockWeatheringCopper copperBlock(String name,
                                                      CopperWeathering.WeatherState age,
                                                      boolean waxed) {
        return new BlockWeatheringCopper(name, age, waxed);
    }

    public static BlockStrippedLog[] overworldWoods() {
        BlockStrippedLog[] blocks = new BlockStrippedLog[OVERWORLD_WOOD_NAMES.length];
        for (int i = 0; i < blocks.length; i++) {
            blocks[i] = new BlockStrippedLog(OVERWORLD_WOOD_NAMES[i] + "_wood",
                    i == 4 ? MapColor.GRAY : STRIPPED_WOOD_MAP_COLORS[i]);
        }
        return blocks;
    }

    public static BlockStrippedLog[] strippedLogs(boolean wood) {
        BlockStrippedLog[] blocks = new BlockStrippedLog[OVERWORLD_WOOD_NAMES.length];
        for (int i = 0; i < blocks.length; i++) {
            blocks[i] = new BlockStrippedLog("stripped_" + OVERWORLD_WOOD_NAMES[i]
                    + (wood ? "_wood" : "_log"), STRIPPED_WOOD_MAP_COLORS[i]);
        }
        return blocks;
    }

    public static BlockOverworldTrapDoor[] overworldTrapdoors(boolean waterlogged) {
        BlockOverworldTrapDoor[] blocks = new BlockOverworldTrapDoor[OVERWORLD_WOOD_NAMES.length];
        for (int i = 0; i < blocks.length; i++) {
            blocks[i] = new BlockOverworldTrapDoor(OVERWORLD_WOOD_NAMES[i] + "_trapdoor", i,
                    waterlogged);
        }
        return blocks;
    }

    public static BlockOverworldButton[] overworldButtons() {
        BlockOverworldButton[] blocks = new BlockOverworldButton[OVERWORLD_WOOD_NAMES.length];
        for (int i = 0; i < blocks.length; i++) {
            blocks[i] = new BlockOverworldButton(OVERWORLD_WOOD_NAMES[i] + "_button");
        }
        return blocks;
    }

    public static BlockOverworldPressurePlate[] overworldPressurePlates() {
        BlockOverworldPressurePlate[] blocks =
                new BlockOverworldPressurePlate[OVERWORLD_WOOD_NAMES.length];
        for (int i = 0; i < blocks.length; i++) {
            blocks[i] = new BlockOverworldPressurePlate(
                    OVERWORLD_WOOD_NAMES[i] + "_pressure_plate");
        }
        return blocks;
    }

    public static BlockWoodStandingSign[] standingWoodSigns() {
        BlockWoodStandingSign[] signs = new BlockWoodStandingSign[WOOD_SIGN_NAMES.length];
        for (int i = 0; i < signs.length; i++) {
            signs[i] = new BlockWoodStandingSign(WOOD_SIGN_NAMES[i]);
        }
        return signs;
    }

    public static BlockWoodWallSign[] wallWoodSigns() {
        BlockWoodWallSign[] signs = new BlockWoodWallSign[WOOD_SIGN_NAMES.length];
        for (int i = 0; i < signs.length; i++) {
            signs[i] = new BlockWoodWallSign(WOOD_SIGN_NAMES[i]);
        }
        return signs;
    }

    public static xy177.farmersfuturedelight.common.block.BlockHangingSign[] hangingSigns(boolean wall) {
        xy177.farmersfuturedelight.common.block.BlockHangingSign[] signs =
                new xy177.farmersfuturedelight.common.block.BlockHangingSign[HANGING_SIGN_NAMES.length];
        for (int index = 0; index < signs.length; index++) {
            String wood = HANGING_SIGN_NAMES[index];
            net.minecraft.block.SoundType sound = "crimson".equals(wood) || "warped".equals(wood)
                    ? xy177.farmersfuturedelight.common.registry.FFDSounds.NETHER_WOOD_HANGING_SIGN
                    : "cherry".equals(wood) ? xy177.farmersfuturedelight.common.registry.FFDSounds.CHERRY_WOOD_HANGING_SIGN
                    : "bamboo".equals(wood) ? xy177.farmersfuturedelight.common.registry.FFDSounds.BAMBOO_WOOD_HANGING_SIGN
                    : xy177.farmersfuturedelight.common.registry.FFDSounds.HANGING_SIGN;
            signs[index] = wall ? new xy177.farmersfuturedelight.common.block.BlockHangingSign.Wall(wood, sound)
                    : new xy177.farmersfuturedelight.common.block.BlockHangingSign(wood, sound);
        }
        return signs;
    }

    public static BlockFutureStairs[] prismarineStairs() {
        net.minecraft.block.state.IBlockState[] states = {
                net.minecraft.init.Blocks.PRISMARINE.getStateFromMeta(0),
                net.minecraft.init.Blocks.PRISMARINE.getStateFromMeta(1),
                net.minecraft.init.Blocks.PRISMARINE.getStateFromMeta(2)
        };
        String[] names = {"prismarine_stairs", "prismarine_brick_stairs",
                "dark_prismarine_stairs"};
        BlockFutureStairs[] stairs = new BlockFutureStairs[names.length];
        for (int i = 0; i < names.length; i++) {
            stairs[i] = new BlockFutureStairs(names[i], states[i], net.minecraft.block.SoundType.STONE);
            stairs[i].setHardness(1.5F);
            stairs[i].setResistance(10.0F);
        }
        return stairs;
    }

    public static BlockFutureSlab.Half[] prismarineSlabs() {
        String[] names = {"prismarine_slab", "prismarine_brick_slab",
                "dark_prismarine_slab"};
        BlockFutureSlab.Half[] slabs = new BlockFutureSlab.Half[names.length];
        for (int i = 0; i < names.length; i++) {
            slabs[i] = new BlockFutureSlab.Half(names[i], net.minecraft.block.SoundType.STONE);
            slabs[i].setHardness(1.5F);
            slabs[i].setResistance(10.0F);
        }
        return slabs;
    }

    public static BlockFutureSlab.Double[] prismarineDoubleSlabs(
            BlockFutureSlab.Half[] itemSlabs) {
        String[] names = {"prismarine_double_slab", "prismarine_brick_double_slab",
                "dark_prismarine_double_slab"};
        BlockFutureSlab.Double[] slabs = new BlockFutureSlab.Double[names.length];
        for (int i = 0; i < names.length; i++) {
            slabs[i] = new BlockFutureSlab.Double(names[i], net.minecraft.block.SoundType.STONE,
                    itemSlabs[i]);
            slabs[i].setHardness(1.5F);
            slabs[i].setResistance(10.0F);
        }
        return slabs;
    }

    public static BlockFutureMetal[] rawOreBlocks() {
        BlockFutureMetal[] blocks = new BlockFutureMetal[FFDRawOres.NAMES.length];
        blocks[0] = RAW_GOLD_BLOCK;
        blocks[1] = RAW_IRON_BLOCK;
        blocks[2] = RAW_COPPER_BLOCK;
        for (int i = 3; i < blocks.length; i++) {
            blocks[i] = new BlockFutureMetal(FFDRawOres.rawBlockName(FFDRawOres.NAMES[i]), 1);
        }
        return blocks;
    }

    public static BlockWeatheringCopperStairs[] copperStairs(String[] names,
                                                               BlockWeatheringCopper[] modelBlocks,
                                                               boolean waxed) {
        BlockWeatheringCopperStairs[] stairs = new BlockWeatheringCopperStairs[names.length];
        CopperWeathering.WeatherState[] ages = CopperWeathering.WeatherState.values();
        for (int i = 0; i < names.length; i++) {
            stairs[i] = new BlockWeatheringCopperStairs(names[i], modelBlocks[i].getDefaultState(),
                    ages[i], waxed);
        }
        return stairs;
    }

    public static BlockWeatheringCopperSlab.Half[] copperSlabs(String[] names, boolean waxed) {
        BlockWeatheringCopperSlab.Half[] slabs =
                new BlockWeatheringCopperSlab.Half[names.length];
        CopperWeathering.WeatherState[] ages = CopperWeathering.WeatherState.values();
        for (int i = 0; i < names.length; i++) {
            slabs[i] = new BlockWeatheringCopperSlab.Half(names[i], ages[i], waxed);
        }
        return slabs;
    }

    public static BlockWeatheringCopperSlab.Double[] copperDoubleSlabs(
            String[] names, BlockWeatheringCopperSlab.Half[] itemSlabs, boolean waxed) {
        BlockWeatheringCopperSlab.Double[] slabs =
                new BlockWeatheringCopperSlab.Double[names.length];
        CopperWeathering.WeatherState[] ages = CopperWeathering.WeatherState.values();
        for (int i = 0; i < names.length; i++) {
            slabs[i] = new BlockWeatheringCopperSlab.Double(names[i], itemSlabs[i], ages[i], waxed);
        }
        return slabs;
    }

    public static BlockLightningRod[] lightningRods(String[] names, boolean waxed) {
        return lightningRods(names, waxed, false);
    }

    public static BlockLightningRod[] lightningRods(String[] names, boolean waxed,
                                                      boolean waterlogged) {
        BlockLightningRod[] rods = new BlockLightningRod[names.length];
        CopperWeathering.WeatherState[] ages = CopperWeathering.WeatherState.values();
        for (int i = 0; i < names.length; i++) {
            rods[i] = new BlockLightningRod(names[i], ages[i], waxed, waterlogged);
        }
        return rods;
    }

    public static BlockCandle[] candles() {
        BlockCandle[] candles = new BlockCandle[CANDLE_NAMES.length];
        for (int i = 0; i < CANDLE_NAMES.length; i++) {
            candles[i] = new BlockCandle(CANDLE_NAMES[i]);
        }
        return candles;
    }

    public static BlockCandleCake[] candleCakes(BlockCandle[] candles) {
        BlockCandleCake[] cakes = new BlockCandleCake[candles.length];
        for (int i = 0; i < candles.length; i++) {
            cakes[i] = new BlockCandleCake(CANDLE_NAMES[i] + "_cake", candles[i]);
        }
        return cakes;
    }

    public static void registerCopperFamily(Block[] unwaxed, Block[] waxed) {
        CopperWeathering.registerWeatheringSequence(unwaxed);
        for (int i = 0; i < unwaxed.length; i++) {
            CopperWeathering.registerWaxedPair(unwaxed[i], waxed[i]);
        }
    }

    public static void registerWaterloggedRendering(Block... blocks) {
        for (Block block : blocks) {
            WaterloggedBlockApi.registerRenderedBlock(block);
            WaterloggedBlockApi.registerWaterColorBlock(block);
        }
    }

    public static void registerWaterloggedRenderingArrays(Block[]... groups) {
        for (Block[] group : groups) {
            registerWaterloggedRendering(group);
        }
    }

    private FFDBlocks() {
    }
}
