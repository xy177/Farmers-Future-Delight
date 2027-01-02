package xy177.farmersfuturedelight.common.registry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.init.Items;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraft.potion.Potion;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.NonNullList;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDCompat;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.FFDEnumValues;
import xy177.farmersfuturedelight.common.block.CopperWeathering;
import xy177.farmersfuturedelight.common.entity.EntityChestBoat;
import xy177.farmersfuturedelight.common.entity.EntityFutureBoat;
import xy177.farmersfuturedelight.common.entity.EntityFutureBoat.Wood;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDRegistryEvents {
    private FFDRegistryEvents() {
    }

    @SubscribeEvent
    public static void registerEnchantments(
            RegistryEvent.Register<net.minecraft.enchantment.Enchantment> event) {
        FFDEnchantments.register(event.getRegistry());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void registerBlocks(RegistryEvent.Register<net.minecraft.block.Block> event) {
        List<net.minecraft.block.Block> blocks = new ArrayList<>();
        if (FFDItems.isFlowersEnabled()) {
            Collections.addAll(blocks, FFDBlocks.CORNFLOWER, FFDBlocks.LILY_OF_THE_VALLEY, FFDBlocks.WITHER_ROSE,
                    FFDBlocks.POTTED_CORNFLOWER, FFDBlocks.POTTED_LILY_OF_THE_VALLEY, FFDBlocks.POTTED_WITHER_ROSE,
                    FFDBlocks.GOLDEN_DANDELION, FFDBlocks.POTTED_GOLDEN_DANDELION);
        }
        if (FFDItems.isBambooEnabled()) {
            Collections.addAll(blocks, FFDBlocks.BAMBOO, FFDBlocks.BAMBOO_SAPLING, FFDBlocks.POTTED_BAMBOO);
        }
        if (FFDItems.isScaffoldingEnabled()) {
            blocks.add(FFDBlocks.SCAFFOLDING);
        }
        if (FFDItems.isSweetBerryEnabled()) {
            blocks.add(FFDBlocks.SWEET_BERRY_BUSH);
        }
        if (FFDItems.isMossEnabled()) {
            blocks.add(FFDBlocks.MOSS_BLOCK);
            blocks.add(FFDBlocks.MOSS_CARPET);
        }
        if (FFDItems.isGlowBerryEnabled()) {
            blocks.add(FFDBlocks.CAVE_VINES);
            blocks.add(FFDBlocks.CAVE_VINES_PLANT);
        }
        if (FFDItems.isAzaleaEnabled()) {
            blocks.add(FFDBlocks.AZALEA);
            blocks.add(FFDBlocks.FLOWERING_AZALEA);
            blocks.add(FFDBlocks.POTTED_AZALEA_BUSH);
            blocks.add(FFDBlocks.POTTED_FLOWERING_AZALEA_BUSH);
            blocks.add(FFDBlocks.AZALEA_LEAVES);
            blocks.add(FFDBlocks.FLOWERING_AZALEA_LEAVES);
        }
        if (FFDItems.isDripleafEnabled()) {
            blocks.add(FFDBlocks.SMALL_DRIPLEAF);
            blocks.add(FFDBlocks.BIG_DRIPLEAF_STEM);
            blocks.add(FFDBlocks.BIG_DRIPLEAF);
            blocks.add(FFDBlocks.BIG_DRIPLEAF_WATERLOGGED);
        }
        if (FFDItems.isRootedDirtEnabled()) {
            blocks.add(FFDBlocks.ROOTED_DIRT);
        }
        if (FFDItems.isHangingRootsEnabled()) {
            blocks.add(FFDBlocks.HANGING_ROOTS);
        }
        if (FFDItems.isSporeBlossomEnabled()) {
            blocks.add(FFDBlocks.SPORE_BLOSSOM);
        }
        if (FFDItems.isGlowLichenEnabled()) {
            for (net.minecraft.block.Block block : FFDBlocks.GLOW_LICHEN_VARIANTS) {
                blocks.add(block);
            }
        }
        if (FFDItems.isAmethystEnabled()) {
            blocks.add(FFDBlocks.AMETHYST_BLOCK);
            blocks.add(FFDBlocks.BUDDING_AMETHYST);
            blocks.add(FFDBlocks.SMALL_AMETHYST_BUD);
            blocks.add(FFDBlocks.MEDIUM_AMETHYST_BUD);
            blocks.add(FFDBlocks.LARGE_AMETHYST_BUD);
            blocks.add(FFDBlocks.AMETHYST_CLUSTER);
            blocks.add(FFDBlocks.CALCITE);
            blocks.add(FFDBlocks.SMOOTH_BASALT);
            blocks.add(FFDBlocks.TINTED_GLASS);
        }
        if (FFDItems.isNetheriteEnabled()) {
            blocks.add(FFDBlocks.ANCIENT_DEBRIS);
            blocks.add(FFDBlocks.NETHERITE_BLOCK);
        }
        if (FFDItems.isDripstoneEnabled()) {
            blocks.add(FFDBlocks.DRIPSTONE_BLOCK);
            blocks.add(FFDBlocks.POINTED_DRIPSTONE);
        }
        if (FFDItems.isIronChainEnabled()) {
            blocks.add(FFDBlocks.IRON_CHAIN);
        }
        if (FFDItems.isLanternEnabled()) {
            blocks.add(FFDBlocks.LANTERN);
        }
        if (FFDItems.isLightEnabled()) {
            blocks.add(FFDBlocks.LIGHT);
        }
        if (FFDItems.isCandleEnabled()) {
            Collections.addAll(blocks, FFDBlocks.CANDLES);
            Collections.addAll(blocks, FFDBlocks.CANDLE_CAKES);
        }
        if (FFDItems.isPowderSnowEnabled()) {
            blocks.add(FFDBlocks.POWDER_SNOW);
        }
        blocks.add(FFDBlocks.LAVA_CAULDRON);
        blocks.add(FFDBlocks.POWDER_SNOW_CAULDRON);
        if (FFDItems.isDeepslateEnabled()) {
            addDeepslateBlocks(blocks);
            FFDDeepslateOreCompat.prepare(event.getRegistry());
            blocks.addAll(FFDDeepslateOreCompat.blocks());
        }
        if (FFDItems.isRawOreEnabled()) {
            addRawOreBlocks(blocks, false);
        }
        if (FFDItems.isCopperEnabled()) {
            blocks.add(FFDBlocks.COPPER_ORE);
            addRawOreBlocks(blocks, true);
            Collections.addAll(blocks, FFDBlocks.COPPER_BLOCKS);
            Collections.addAll(blocks, FFDBlocks.WAXED_COPPER_BLOCKS);
            Collections.addAll(blocks, FFDBlocks.CUT_COPPER_BLOCKS);
            Collections.addAll(blocks, FFDBlocks.WAXED_CUT_COPPER_BLOCKS);
            Collections.addAll(blocks, FFDBlocks.CUT_COPPER_STAIRS);
            Collections.addAll(blocks, FFDBlocks.WAXED_CUT_COPPER_STAIRS);
            Collections.addAll(blocks, FFDBlocks.CUT_COPPER_SLABS);
            Collections.addAll(blocks, FFDBlocks.WAXED_CUT_COPPER_SLABS);
            Collections.addAll(blocks, FFDBlocks.CUT_COPPER_DOUBLE_SLABS);
            Collections.addAll(blocks, FFDBlocks.WAXED_CUT_COPPER_DOUBLE_SLABS);
            Collections.addAll(blocks, FFDBlocks.LIGHTNING_RODS);
            Collections.addAll(blocks, FFDBlocks.WAXED_LIGHTNING_RODS);
            Collections.addAll(blocks, FFDBlocks.LIGHTNING_RODS_WATERLOGGED);
            Collections.addAll(blocks, FFDBlocks.WAXED_LIGHTNING_RODS_WATERLOGGED);
            if (FFDItems.isDeepslateEnabled()) {
                blocks.add(FFDBlocks.DEEPSLATE_COPPER_ORE);
            }
        }
        if (FFDItems.isKelpEnabled()) {
            blocks.add(FFDBlocks.KELP_YOUNG);
            blocks.add(FFDBlocks.KELP);
            blocks.add(FFDBlocks.KELP_PLANT);
            blocks.add(FFDBlocks.DRIED_KELP_BLOCK);
        }
        if (FFDItems.isSeagrassEnabled()) {
            blocks.add(FFDBlocks.SEAGRASS);
            blocks.add(FFDBlocks.TALL_SEAGRASS);
        }
        if (FFDItems.isSeaPickleEnabled()) {
            blocks.add(FFDBlocks.SEA_PICKLE);
        }
        if (FFDItems.isCoralEnabled()) {
            Collections.addAll(blocks, FFDBlocks.CORAL_BLOCKS);
            Collections.addAll(blocks, FFDBlocks.DEAD_CORAL_BLOCKS);
            Collections.addAll(blocks, FFDBlocks.CORALS);
            Collections.addAll(blocks, FFDBlocks.DEAD_CORALS);
            Collections.addAll(blocks, FFDBlocks.CORAL_FANS);
            Collections.addAll(blocks, FFDBlocks.DEAD_CORAL_FANS);
            Collections.addAll(blocks, FFDBlocks.CORAL_WALL_FANS);
            Collections.addAll(blocks, FFDBlocks.DEAD_CORAL_WALL_FANS);
        }
        if (FFDItems.isBlueIceEnabled()) {
            blocks.add(FFDBlocks.BLUE_ICE);
        }
        if (FFDItems.isConduitEnabled()) {
            blocks.add(FFDBlocks.CONDUIT);
        }
        if (FFDItems.isBubbleColumnEnabled()) {
            blocks.add(FFDBlocks.BUBBLE_COLUMN);
        }
        if (FFDItems.isStrippedWoodEnabled()) {
            FFDCustomStrippedWoods.prepare(event.getRegistry());
            FFDBlocks.OVERWORLD_TRAPDOORS[0].setCreativeTab(null);
            FFDBlocks.OVERWORLD_BUTTONS[0].setCreativeTab(null);
            FFDBlocks.OVERWORLD_PRESSURE_PLATES[0].setCreativeTab(null);
            Collections.addAll(blocks, FFDBlocks.WOODS);
            Collections.addAll(blocks, FFDBlocks.STRIPPED_LOGS);
            Collections.addAll(blocks, FFDBlocks.STRIPPED_WOODS);
            Collections.addAll(blocks, FFDBlocks.OVERWORLD_TRAPDOORS);
            Collections.addAll(blocks, FFDBlocks.OVERWORLD_TRAPDOORS_WATERLOGGED);
            Collections.addAll(blocks, FFDBlocks.OVERWORLD_BUTTONS);
            Collections.addAll(blocks, FFDBlocks.OVERWORLD_PRESSURE_PLATES);
            Collections.addAll(blocks, FFDBlocks.WOOD_STANDING_SIGNS);
            Collections.addAll(blocks, FFDBlocks.WOOD_WALL_SIGNS);
            for (FFDCustomStrippedWoods.Entry entry : FFDCustomStrippedWoods.entries()) {
                if (entry.isEnabled()) {
                    if (entry.logBlock() != null) {
                        blocks.add(entry.logBlock());
                    }
                    if (entry.woodBlock() != null) {
                        blocks.add(entry.woodBlock());
                    }
                }
            }
        }
        if (FFDItems.isPumpkinEnabled()) {
            blocks.add(FFDBlocks.PUMPKIN);
        }
        if (FFDItems.isPrismarineDecorEnabled()) {
            Collections.addAll(blocks, FFDBlocks.PRISMARINE_STAIRS);
            Collections.addAll(blocks, FFDBlocks.PRISMARINE_SLABS);
            Collections.addAll(blocks, FFDBlocks.PRISMARINE_DOUBLE_SLABS);
        }
        if (FFDItems.isTurtleEnabled()) {
            blocks.add(FFDBlocks.TURTLE_EGG);
        }
        if (FFDItems.isHoneyEnabled()) {
            blocks.add(FFDBlocks.HONEY_BLOCK);
            blocks.add(FFDBlocks.HONEYCOMB_BLOCK);
            blocks.add(FFDBlocks.BEE_NEST);
            blocks.add(FFDBlocks.BEEHIVE);
        }
        if (FFDItems.isCrimsonEnabled()) {
            blocks.add(FFDBlocks.CRIMSON_NYLIUM);
            blocks.add(FFDBlocks.CRIMSON_FUNGUS);
            blocks.add(FFDBlocks.CRIMSON_ROOTS);
            blocks.add(FFDBlocks.POTTED_CRIMSON_FUNGUS);
            blocks.add(FFDBlocks.POTTED_CRIMSON_ROOTS);
            blocks.add(FFDBlocks.WEEPING_VINES);
            blocks.add(FFDBlocks.WEEPING_VINES_PLANT);
        }
        if (FFDItems.isWarpedEnabled()) {
            blocks.add(FFDBlocks.WARPED_NYLIUM);
            blocks.add(FFDBlocks.WARPED_FUNGUS);
            blocks.add(FFDBlocks.WARPED_ROOTS);
            blocks.add(FFDBlocks.POTTED_WARPED_FUNGUS);
            blocks.add(FFDBlocks.POTTED_WARPED_ROOTS);
            blocks.add(FFDBlocks.NETHER_SPROUTS);
            blocks.add(FFDBlocks.TWISTING_VINES);
            blocks.add(FFDBlocks.TWISTING_VINES_PLANT);
        }
        if (FFDItems.isCrimsonWoodEnabled()) {
            blocks.add(FFDBlocks.CRIMSON_STEM);
            blocks.add(FFDBlocks.STRIPPED_CRIMSON_STEM);
            blocks.add(FFDBlocks.CRIMSON_HYPHAE);
            blocks.add(FFDBlocks.STRIPPED_CRIMSON_HYPHAE);
            blocks.add(FFDBlocks.CRIMSON_PLANKS);
            blocks.add(FFDBlocks.CRIMSON_STAIRS);
            blocks.add(FFDBlocks.CRIMSON_SLAB);
            blocks.add(FFDBlocks.CRIMSON_DOUBLE_SLAB);
            blocks.add(FFDBlocks.CRIMSON_FENCE);
            blocks.add(FFDBlocks.CRIMSON_FENCE_GATE);
            blocks.add(FFDBlocks.CRIMSON_DOOR);
            blocks.add(FFDBlocks.CRIMSON_TRAPDOOR);
            blocks.add(FFDBlocks.CRIMSON_TRAPDOOR_WATERLOGGED);
            blocks.add(FFDBlocks.CRIMSON_BUTTON);
            blocks.add(FFDBlocks.CRIMSON_PRESSURE_PLATE);
            blocks.add(FFDBlocks.CRIMSON_SIGN);
            blocks.add(FFDBlocks.CRIMSON_WALL_SIGN);
        }
        if (FFDItems.isWarpedWoodEnabled()) {
            blocks.add(FFDBlocks.WARPED_STEM);
            blocks.add(FFDBlocks.STRIPPED_WARPED_STEM);
            blocks.add(FFDBlocks.WARPED_HYPHAE);
            blocks.add(FFDBlocks.STRIPPED_WARPED_HYPHAE);
            blocks.add(FFDBlocks.WARPED_WART_BLOCK);
            blocks.add(FFDBlocks.WARPED_PLANKS);
            blocks.add(FFDBlocks.WARPED_STAIRS);
            blocks.add(FFDBlocks.WARPED_SLAB);
            blocks.add(FFDBlocks.WARPED_DOUBLE_SLAB);
            blocks.add(FFDBlocks.WARPED_FENCE);
            blocks.add(FFDBlocks.WARPED_FENCE_GATE);
            blocks.add(FFDBlocks.WARPED_DOOR);
            blocks.add(FFDBlocks.WARPED_TRAPDOOR);
            blocks.add(FFDBlocks.WARPED_TRAPDOOR_WATERLOGGED);
            blocks.add(FFDBlocks.WARPED_BUTTON);
            blocks.add(FFDBlocks.WARPED_PRESSURE_PLATE);
            blocks.add(FFDBlocks.WARPED_SIGN);
            blocks.add(FFDBlocks.WARPED_WALL_SIGN);
        }
        if (FFDItems.isCrimsonWoodEnabled() || FFDItems.isWarpedWoodEnabled()) {
            blocks.add(FFDBlocks.SHROOMLIGHT);
        }
        for (FFDCustomRawOres.Entry entry : FFDCustomRawOres.entries()) {
            if (entry.isEnabled()) {
                blocks.add(entry.block());
            }
        }
        blocks.add(FFDBlocks.BARREL);
        blocks.add(FFDBlocks.CAMPFIRE);
        Collections.addAll(blocks, FFDBlocks.SOUL_SOIL, FFDBlocks.SOUL_FIRE,
                FFDBlocks.SOUL_TORCH, FFDBlocks.SOUL_LANTERN, FFDBlocks.SOUL_CAMPFIRE);
        blocks.add(FFDBlocks.SMOKER);
        blocks.add(FFDBlocks.BLAST_FURNACE);
        blocks.add(FFDBlocks.COMPOSTER);
        blocks.add(FFDBlocks.STONECUTTER);
        blocks.add(FFDBlocks.CRAFTER);
        blocks.add(FFDBlocks.HEAVY_CORE);
        blocks.add(FFDBlocks.TRIAL_SPAWNER);
        blocks.add(FFDBlocks.VAULT);
        Collections.addAll(blocks, FFDBlocks.DRIED_GHAST, FFDBlocks.DRIED_GHAST_WATERLOGGED);
        blocks.add(FFDBlocks.GRINDSTONE);
        blocks.add(FFDBlocks.CARTOGRAPHY_TABLE);
        blocks.add(FFDBlocks.LOOM);
        blocks.add(FFDBlocks.LECTERN);
        blocks.add(FFDBlocks.FLETCHING_TABLE);
        blocks.add(FFDBlocks.SMITHING_TABLE);
        blocks.add(FFDBlocks.BELL);
        blocks.add(FFDBlocks.JIGSAW);
        blocks.addAll(FFDStoneDecor.blocks());
        if (FFDItems.isBlackstoneEnabled()) {
            Collections.addAll(blocks, FFDBlocks.BLACKSTONE, FFDBlocks.POLISHED_BLACKSTONE, FFDBlocks.POLISHED_BLACKSTONE_BRICKS, FFDBlocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, FFDBlocks.CHISELED_POLISHED_BLACKSTONE, FFDBlocks.GILDED_BLACKSTONE, FFDBlocks.BLACKSTONE_STAIRS, FFDBlocks.POLISHED_BLACKSTONE_STAIRS, FFDBlocks.POLISHED_BLACKSTONE_BRICK_STAIRS, FFDBlocks.BLACKSTONE_WALL, FFDBlocks.POLISHED_BLACKSTONE_WALL, FFDBlocks.POLISHED_BLACKSTONE_BRICK_WALL, FFDBlocks.POLISHED_BLACKSTONE_BUTTON, FFDBlocks.POLISHED_BLACKSTONE_PRESSURE_PLATE, FFDBlocks.BLACKSTONE_SLAB, FFDBlocks.POLISHED_BLACKSTONE_SLAB, FFDBlocks.POLISHED_BLACKSTONE_BRICK_SLAB, FFDBlocks.BLACKSTONE_DOUBLE_SLAB, FFDBlocks.POLISHED_BLACKSTONE_DOUBLE_SLAB, FFDBlocks.POLISHED_BLACKSTONE_BRICK_DOUBLE_SLAB);
        }
        if (FFDItems.isQuartzBricksEnabled()) {
            blocks.add(FFDBlocks.QUARTZ_BRICKS);
        }
        Collections.addAll(blocks, FFDBlocks.MUD, FFDBlocks.PACKED_MUD, FFDBlocks.MUD_BRICKS,
                FFDBlocks.MUD_BRICK_STAIRS, FFDBlocks.MUD_BRICK_SLAB,
                FFDBlocks.MUD_BRICK_DOUBLE_SLAB, FFDBlocks.MUD_BRICK_WALL);
        Collections.addAll(blocks, FFDBlocks.FROGSPAWN, FFDBlocks.OCHRE_FROGLIGHT,
                FFDBlocks.VERDANT_FROGLIGHT, FFDBlocks.PEARLESCENT_FROGLIGHT);
        Collections.addAll(blocks, FFDBlocks.SCULK, FFDBlocks.SCULK_SENSOR, FFDBlocks.SCULK_SHRIEKER,
                FFDBlocks.CALIBRATED_SCULK_SENSOR, FFDBlocks.REINFORCED_DEEPSLATE,
                FFDBlocks.CHISELED_SOULSHALE, FFDBlocks.SCULK_CATALYST);
        Collections.addAll(blocks, FFDBlocks.SCULK_VEINS);
        Collections.addAll(blocks, FFDBlocks.SUSPICIOUS_SAND, FFDBlocks.SUSPICIOUS_GRAVEL);
        Collections.addAll(blocks, FFDBlocks.SNIFFER_EGG, FFDBlocks.TORCHFLOWER, FFDBlocks.POTTED_TORCHFLOWER,
                FFDBlocks.TORCHFLOWER_CROP, FFDBlocks.PITCHER_PLANT, FFDBlocks.PITCHER_CROP, FFDBlocks.DECORATED_POT);
        Collections.addAll(blocks, FFDBlocks.CHISELED_BOOKSHELF, FFDBlocks.PIGLIN_HEAD);
        Collections.addAll(blocks, FFDBlocks.HANGING_SIGNS);
        Collections.addAll(blocks, FFDBlocks.WALL_HANGING_SIGNS);
        Collections.addAll(blocks, FFDBlocks.CHERRY_LOG, FFDBlocks.CHERRY_WOOD, FFDBlocks.STRIPPED_CHERRY_LOG,
                FFDBlocks.STRIPPED_CHERRY_WOOD, FFDBlocks.CHERRY_PLANKS, FFDBlocks.CHERRY_SAPLING,
                FFDBlocks.CHERRY_LEAVES, FFDBlocks.PINK_PETALS, FFDBlocks.POTTED_CHERRY_SAPLING,
                FFDBlocks.CHERRY_STAIRS, FFDBlocks.CHERRY_SLAB, FFDBlocks.CHERRY_DOUBLE_SLAB,
                FFDBlocks.CHERRY_FENCE, FFDBlocks.CHERRY_FENCE_GATE, FFDBlocks.CHERRY_DOOR,
                FFDBlocks.CHERRY_TRAPDOOR, FFDBlocks.CHERRY_TRAPDOOR_WATERLOGGED,
                FFDBlocks.CHERRY_BUTTON, FFDBlocks.CHERRY_PRESSURE_PLATE, FFDBlocks.CHERRY_SIGN,
                FFDBlocks.CHERRY_WALL_SIGN);
        Collections.addAll(blocks, FFDBlocks.PALE_OAK_LOG, FFDBlocks.PALE_OAK_WOOD, FFDBlocks.STRIPPED_PALE_OAK_LOG,
                FFDBlocks.STRIPPED_PALE_OAK_WOOD, FFDBlocks.PALE_OAK_PLANKS, FFDBlocks.PALE_OAK_SAPLING,
                FFDBlocks.PALE_OAK_LEAVES, FFDBlocks.POTTED_PALE_OAK_SAPLING,
                FFDBlocks.PALE_OAK_STAIRS, FFDBlocks.PALE_OAK_SLAB, FFDBlocks.PALE_OAK_DOUBLE_SLAB,
                FFDBlocks.PALE_OAK_FENCE, FFDBlocks.PALE_OAK_FENCE_GATE, FFDBlocks.PALE_OAK_DOOR,
                FFDBlocks.PALE_OAK_TRAPDOOR, FFDBlocks.PALE_OAK_TRAPDOOR_WATERLOGGED,
                FFDBlocks.PALE_OAK_BUTTON, FFDBlocks.PALE_OAK_PRESSURE_PLATE, FFDBlocks.PALE_OAK_SIGN,
                FFDBlocks.PALE_OAK_WALL_SIGN);
        Collections.addAll(blocks, FFDBlocks.PALE_MOSS_BLOCK, FFDBlocks.PALE_MOSS_CARPET,
                FFDBlocks.PALE_HANGING_MOSS, FFDBlocks.OPEN_EYEBLOSSOM, FFDBlocks.CLOSED_EYEBLOSSOM,
                FFDBlocks.POTTED_OPEN_EYEBLOSSOM, FFDBlocks.POTTED_CLOSED_EYEBLOSSOM);
        Collections.addAll(blocks, FFDBlocks.RESIN_CLUMP_VARIANTS);
        Collections.addAll(blocks, FFDBlocks.CREAKING_HEART, FFDBlocks.RESIN_BLOCK, FFDBlocks.RESIN_BRICKS,
                FFDBlocks.CHISELED_RESIN_BRICKS, FFDBlocks.RESIN_BRICK_STAIRS, FFDBlocks.RESIN_BRICK_SLAB,
                FFDBlocks.RESIN_BRICK_DOUBLE_SLAB, FFDBlocks.RESIN_BRICK_WALL);
        Collections.addAll(blocks, FFDBlocks.POPLAR_LOG, FFDBlocks.POPLAR_WOOD, FFDBlocks.STRIPPED_POPLAR_LOG,
                FFDBlocks.STRIPPED_POPLAR_WOOD, FFDBlocks.POPLAR_PLANKS, FFDBlocks.POPLAR_SAPLING,
                FFDBlocks.RED_POPLAR_LEAVES, FFDBlocks.ORANGE_POPLAR_LEAVES, FFDBlocks.YELLOW_POPLAR_LEAVES, FFDBlocks.POTTED_POPLAR_SAPLING,
                FFDBlocks.POPLAR_STAIRS, FFDBlocks.POPLAR_SLAB, FFDBlocks.POPLAR_DOUBLE_SLAB,
                FFDBlocks.POPLAR_FENCE, FFDBlocks.POPLAR_FENCE_GATE, FFDBlocks.POPLAR_DOOR,
                FFDBlocks.POPLAR_TRAPDOOR, FFDBlocks.POPLAR_TRAPDOOR_WATERLOGGED,
                FFDBlocks.POPLAR_BUTTON, FFDBlocks.POPLAR_PRESSURE_PLATE, FFDBlocks.POPLAR_SIGN,
                FFDBlocks.POPLAR_WALL_SIGN, FFDBlocks.RED_SHRUB, FFDBlocks.SHELF_MUSHROOM);
        Collections.addAll(blocks, FFDBlocks.WILDFLOWERS, FFDBlocks.LEAF_LITTER, FFDBlocks.BUSH,
                FFDBlocks.SHORT_DRY_GRASS, FFDBlocks.TALL_DRY_GRASS, FFDBlocks.CACTUS_FLOWER, FFDBlocks.FIREFLY_BUSH);
        Collections.addAll(blocks, FFDBlocks.MANGROVE_LOG, FFDBlocks.MANGROVE_WOOD, FFDBlocks.STRIPPED_MANGROVE_LOG,
                FFDBlocks.STRIPPED_MANGROVE_WOOD, FFDBlocks.MANGROVE_PLANKS, FFDBlocks.MANGROVE_PROPAGULE,
                FFDBlocks.MANGROVE_LEAVES, FFDBlocks.MANGROVE_ROOTS, FFDBlocks.MUDDY_MANGROVE_ROOTS,
                FFDBlocks.POTTED_MANGROVE_PROPAGULE, FFDBlocks.MANGROVE_STAIRS, FFDBlocks.MANGROVE_SLAB,
                FFDBlocks.MANGROVE_DOUBLE_SLAB, FFDBlocks.MANGROVE_FENCE, FFDBlocks.MANGROVE_FENCE_GATE,
                FFDBlocks.MANGROVE_DOOR, FFDBlocks.MANGROVE_TRAPDOOR, FFDBlocks.MANGROVE_TRAPDOOR_WATERLOGGED,
                FFDBlocks.MANGROVE_BUTTON, FFDBlocks.MANGROVE_PRESSURE_PLATE, FFDBlocks.MANGROVE_SIGN,
                FFDBlocks.MANGROVE_WALL_SIGN);
        Collections.addAll(blocks, FFDBlocks.BAMBOO_BLOCK, FFDBlocks.STRIPPED_BAMBOO_BLOCK,
                FFDBlocks.BAMBOO_PLANKS, FFDBlocks.BAMBOO_MOSAIC, FFDBlocks.BAMBOO_STAIRS, FFDBlocks.BAMBOO_MOSAIC_STAIRS,
                FFDBlocks.BAMBOO_SLAB, FFDBlocks.BAMBOO_DOUBLE_SLAB, FFDBlocks.BAMBOO_MOSAIC_SLAB,
                FFDBlocks.BAMBOO_MOSAIC_DOUBLE_SLAB, FFDBlocks.BAMBOO_FENCE, FFDBlocks.BAMBOO_FENCE_GATE,
                FFDBlocks.BAMBOO_DOOR, FFDBlocks.BAMBOO_TRAPDOOR, FFDBlocks.BAMBOO_TRAPDOOR_WATERLOGGED,
                FFDBlocks.BAMBOO_BUTTON, FFDBlocks.BAMBOO_PRESSURE_PLATE, FFDBlocks.BAMBOO_SIGN,
                FFDBlocks.BAMBOO_WALL_SIGN);
        if (FFDItems.isCryingObsidianEnabled()) {
            blocks.add(FFDBlocks.CRYING_OBSIDIAN);
        }
        Collections.addAll(blocks, FFDBlocks.CHISELED_NETHER_BRICKS, FFDBlocks.CRACKED_NETHER_BRICKS);
        Collections.addAll(blocks, FFDBlocks.TARGET, FFDBlocks.LODESTONE, FFDBlocks.RESPAWN_ANCHOR);
        Collections.addAll(blocks,FFDBlocks.BASALT,FFDBlocks.POLISHED_BASALT,FFDBlocks.NETHER_GOLD_ORE);
        blocks.addAll(FFDCampingContent.blocks());
        blocks.removeIf(block -> !FFDItems.shouldRegisterBlock(block));
        blocks.addAll(FFDCopperDecor.blocks());
        blocks.addAll(FFDSulfurContent.blocks());
        blocks.addAll(FFDDeepFreezeDecor.blocks());
        blocks.add(FFDBlocks.ICE_CRYSTAL);
        blocks.add(FFDBlocks.ICICLE);
        blocks.add(FFDBlocks.BRITTLE_ICE);
        blocks.removeIf(block -> !FFDItems.isConfiguredContent(block));
        event.getRegistry().registerAll(blocks.toArray(new net.minecraft.block.Block[0]));
        FFDCopperDecor.registerWaterloggedRendering();
        WaterloggedBlockApi.prepareUniversalStateCarriers(event.getRegistry());
        CopperWeathering.rebuildEffectiveMappings();
        registerFlammability();
        FFDCampingContent.registerFireInfo();
    }

    @SubscribeEvent
    public static void remapRawOreBlocks(
            RegistryEvent.MissingMappings<net.minecraft.block.Block> event) {
        for (RegistryEvent.MissingMappings.Mapping<net.minecraft.block.Block> mapping
                : event.getAllMappings()) {
            Block log = replacementStrippedLog(mapping.key);
            if (log != null) {
                mapping.remap(log);
                continue;
            }
            if (isLegacyNetherWartBlock(mapping.key)) {
                mapping.remap(net.minecraft.init.Blocks.NETHER_WART_BLOCK);
                continue;
            }
            net.minecraft.block.Block legacyDeepslate = FFDDeepslateOreCompat.legacyBlock(mapping.key);
            if (legacyDeepslate != null) {
                mapping.remap(legacyDeepslate);
            }
        }
        if (Loader.isModLoaded("suikerawore")) {
            return;
        }
        for (RegistryEvent.MissingMappings.Mapping<net.minecraft.block.Block> mapping
                : event.getAllMappings()) {
            int index = rawOreMigrationIndex(mapping.key, "raw_block_");
            if (index >= 0 && FFDItems.isBlockRegistered(FFDBlocks.RAW_ORE_BLOCKS[index])) {
                mapping.remap(FFDBlocks.RAW_ORE_BLOCKS[index]);
            }
        }
    }

    @SubscribeEvent
    public static void remapRawOreItems(
            RegistryEvent.MissingMappings<net.minecraft.item.Item> event) {
        for (RegistryEvent.MissingMappings.Mapping<net.minecraft.item.Item> mapping : event.getAllMappings()) {
            Block log = replacementStrippedLog(mapping.key);
            if (log != null) {
                Item item = Item.getItemFromBlock(log);
                if (item != net.minecraft.init.Items.AIR && FFDItems.isItemRegistered(item)) {
                    mapping.remap(item);
                    continue;
                }
            }
            net.minecraft.block.Block legacyOak = legacyOakBlock(mapping.key);
            if (legacyOak != null) {
                mapping.remap(net.minecraft.item.Item.getItemFromBlock(legacyOak));
                continue;
            }
            if (isLegacyNetherWartBlock(mapping.key)) {
                mapping.remap(net.minecraft.item.Item.getItemFromBlock(
                        net.minecraft.init.Blocks.NETHER_WART_BLOCK));
                continue;
            }
            net.minecraft.item.Item legacyDeepslate = FFDDeepslateOreCompat.legacyItem(mapping.key);
            if (legacyDeepslate != null) {
                mapping.remap(legacyDeepslate);
            }
        }
        if (Loader.isModLoaded("suikerawore")) {
            return;
        }
        for (RegistryEvent.MissingMappings.Mapping<net.minecraft.item.Item> mapping
                : event.getAllMappings()) {
            int rawIndex = rawOreMigrationIndex(mapping.key, "raw_");
            if (rawIndex >= 0 && FFDItems.isItemRegistered(FFDItems.RAW_ORE_ITEMS[rawIndex])) {
                mapping.remap(FFDItems.RAW_ORE_ITEMS[rawIndex]);
                continue;
            }
            int blockIndex = rawOreMigrationIndex(mapping.key, "raw_block_");
            if (blockIndex >= 0
                    && FFDItems.isItemRegistered(FFDItems.RAW_ORE_BLOCK_ITEMS[blockIndex])) {
                mapping.remap(FFDItems.RAW_ORE_BLOCK_ITEMS[blockIndex]);
            }
        }
    }

    public static Block replacementStrippedLog(ResourceLocation key) {
        if (FFDConfig.strippedWoodMode != FFDConfig.FeatureMode.AUTO) return null;
        String domain = key.getResourceDomain();
        if (!FarmerFutureDelight.MODID.equals(domain) && !"futuremc".equals(domain)) return null;
        for (Block local : FFDBlocks.STRIPPED_LOGS) {
            if (!local.getRegistryName().getResourcePath().equals(key.getResourcePath())) continue;
            Block target = FFDItems.effectiveBlock(local);
            if (target == null || !FFDItems.isBlockRegistered(target)) return null;
            String provider = FarmerFutureDelight.MODID.equals(domain) ? "futuremc" : FarmerFutureDelight.MODID;
            return provider.equals(target.getRegistryName().getResourceDomain()) ? target : null;
        }
        return null;
    }

    public static net.minecraft.block.Block legacyOakBlock(ResourceLocation key) {
        if (!FarmerFutureDelight.MODID.equals(key.getResourceDomain())) {
            return null;
        }
        switch (key.getResourcePath()) {
            case "oak_button": return net.minecraft.init.Blocks.WOODEN_BUTTON;
            case "oak_pressure_plate": return net.minecraft.init.Blocks.WOODEN_PRESSURE_PLATE;
            case "oak_trapdoor": return net.minecraft.init.Blocks.TRAPDOOR;
            default: return null;
        }
    }

    public static int rawOreMigrationIndex(ResourceLocation key, String prefix) {
        if (key == null || !"suikerawore".equals(key.getResourceDomain())
                || !key.getResourcePath().startsWith(prefix)) {
            return -1;
        }
        String name = key.getResourcePath().substring(prefix.length());
        for (int i = 0; i < FFDRawOres.NAMES.length; i++) {
            if (FFDRawOres.NAMES[i].equals(name)) {
                return i;
            }
        }
        return -1;
    }

    public static boolean isLegacyNetherWartBlock(ResourceLocation key) {
        return key != null && FarmerFutureDelight.MODID.equals(key.getResourceDomain())
                && "nether_wart_block".equals(key.getResourcePath());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void registerEntities(RegistryEvent.Register<EntityEntry> event) {
        FFDDataParameterBootstrap.initializeNautilusHierarchy();
        List<EntityEntry> entities = new ArrayList<>();
        if (FFDEntities.isLocalGlowSquidEnabled()) {
            entities.add(entity(FFDEntities.GLOW_SQUID_ID,
                    xy177.farmersfuturedelight.common.entity.EntityGlowSquid.class,
                    "glow_squid", 0, 64, 1, 0x095B71, 0x85F1FF));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityGlowSquid.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.IN_WATER);
        }
        if (FFDEntities.isLocalTurtleEnabled()) {
            entities.add(entity(FFDEntities.TURTLE_ID,
                    xy177.farmersfuturedelight.common.entity.EntityTurtle.class,
                    "turtle", 1, 80, 3, 0x3B6C55, 0xA6E8AD));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityTurtle.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.ON_GROUND);
        }
        if (FFDEntities.isLocalAxolotlEnabled()) {
            entities.add(entity(FFDEntities.AXOLOTL_ID,
                    xy177.farmersfuturedelight.common.entity.EntityAxolotl.class,
                    "axolotl", 5, 80, 3, 0xFBC1E3, 0xA62D74));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityAxolotl.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.IN_WATER);
        }
        if (FFDEntities.isLocalGoatEnabled()) {
            entities.add(entity(FFDEntities.GOAT_ID,
                    xy177.farmersfuturedelight.common.entity.EntityGoat.class,
                    "goat", 6, 80, 3, 0xAFAFAD, 0x876C57));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityGoat.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.ON_GROUND);
        }
        if (FFDEntities.isLocalBeeEnabled()) {
            entities.add(entity(FFDEntities.BEE_ID,
                    xy177.farmersfuturedelight.common.entity.EntityBee.class,
                    "bee", 2, 64, 3, 0xE5D5A0, 0xA45E32));
        }
        if (FFDEntities.isLocalPhantomEnabled()) {
            entities.add(entity(FFDEntities.PHANTOM_ID,
                    xy177.farmersfuturedelight.common.entity.EntityPhantom.class,
                    "phantom", 3, 80, 1, 0x43518A, 0x88FF00));
        }
        if (FFDEntities.isLocalAllayEnabled()) {
            entities.add(entity(FFDEntities.ALLAY_ID,
                    xy177.farmersfuturedelight.common.entity.EntityAllay.class,
                    "allay", 35, 64, 3, 0xA9F3F3, 0x7054A4));
        }
        if (FFDEntities.isLocalGlowItemFrameEnabled()) {
            entities.add(entity(FFDEntities.GLOW_ITEM_FRAME_ID,
                    xy177.farmersfuturedelight.common.entity.EntityGlowItemFrame.class,
                    "glow_item_frame", 4, 64, 1));
        }
        if (FFDEntities.isLocalCodEnabled()) {
            entities.add(entity(FFDEntities.COD_ID,
                    xy177.farmersfuturedelight.common.entity.EntityCod.class,
                    "cod", 7, 64, 3, 0xC1A76A, 0xE5D5EB));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityCod.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.IN_WATER);
        }
        if (FFDEntities.isLocalSalmonEnabled()) {
            entities.add(entity(FFDEntities.SALMON_ID,
                    xy177.farmersfuturedelight.common.entity.EntitySalmon.class,
                    "salmon", 8, 64, 3, 0xA02E30, 0x0E1215));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntitySalmon.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.IN_WATER);
        }
        if (FFDEntities.isLocalPufferfishEnabled()) {
            entities.add(entity(FFDEntities.PUFFERFISH_ID,
                    xy177.farmersfuturedelight.common.entity.EntityPufferfish.class,
                    "pufferfish", 9, 64, 3, 0xF6A25A, 0x37C9D2));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityPufferfish.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.IN_WATER);
        }
        if (FFDEntities.isLocalTropicalFishEnabled()) {
            entities.add(entity(FFDEntities.TROPICAL_FISH_ID,
                    xy177.farmersfuturedelight.common.entity.EntityTropicalFish.class,
                    "tropical_fish", 10, 64, 3, 0xEF6915, 0xFFF9EF));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityTropicalFish.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.IN_WATER);
        }
        if (FFDEntities.isLocalDolphinEnabled()) {
            entities.add(entity(FFDEntities.DOLPHIN_ID,
                    xy177.farmersfuturedelight.common.entity.EntityDolphin.class,
                    "dolphin", 11, 80, 3, 0x223B4D, 0xF9F9F9));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityDolphin.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.IN_WATER);
        }
        if (FFDEntities.isLocalDrownedEnabled()) {
            entities.add(entity(FFDEntities.DROWNED_ID,
                    xy177.farmersfuturedelight.common.entity.EntityDrowned.class,
                    "drowned", 12, 80, 3, 0x8FF1D7, 0x799C65));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityDrowned.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.IN_WATER);
        }
        if (FFDEntities.isLocalCatEnabled()) {
            entities.add(entity(FFDEntities.CAT_ID,
                    xy177.farmersfuturedelight.common.entity.EntityCat.class,
                    "cat", 14, 80, 3, 0x3B3834, 0xD6C6A8));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityCat.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.ON_GROUND);
        }
        if (FFDEntities.isLocalFoxEnabled()) {
            entities.add(entity(FFDEntities.FOX_ID,
                    xy177.farmersfuturedelight.common.entity.EntityFox.class,
                    "fox", 15, 80, 3, 0xC86732, 0xE7E4DD));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityFox.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.ON_GROUND);
        }
        if (FFDEntities.isLocalPandaEnabled()) {
            entities.add(entity(FFDEntities.PANDA_ID,
                    xy177.farmersfuturedelight.common.entity.EntityPanda.class,
                    "panda", 16, 80, 3, 0xD9D9D9, 0x302B2B));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityPanda.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.ON_GROUND);
        }
        if (FFDEntities.isLocalPillagerEnabled()) {
            entities.add(entity(FFDEntities.PILLAGER_ID,
                    xy177.farmersfuturedelight.common.entity.EntityPillager.class,
                    "pillager", 18, 80, 3, 0x532E2E, 0x6D7F82));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityPillager.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.ON_GROUND);
        }
        if (FFDEntities.isLocalRavagerEnabled()) {
            entities.add(entity(FFDEntities.RAVAGER_ID,
                    xy177.farmersfuturedelight.common.entity.EntityRavager.class,
                    "ravager", 19, 80, 3, 0x756B5B, 0x463B2E));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityRavager.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.ON_GROUND);
        }
        if (FFDEntities.isLocalWanderingTraderEnabled()) {
            entities.add(entity(FFDEntities.WANDERING_TRADER_ID,
                    xy177.farmersfuturedelight.common.entity.EntityWanderingTrader.class,
                    "wandering_trader", 20, 80, 3, 0x456296, 0xAB8D50));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityWanderingTrader.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.ON_GROUND);
        }
        if (FFDEntities.isLocalTraderLlamaEnabled()) {
            entities.add(entity(FFDEntities.TRADER_LLAMA_ID,
                    xy177.farmersfuturedelight.common.entity.EntityTraderLlama.class,
                    "trader_llama", 21, 80, 3, 0xEAA430, 0x456296));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityTraderLlama.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.ON_GROUND);
        }
        if (FFDEntities.isLocalPiglinEnabled()) {
            entities.add(entity(FFDEntities.PIGLIN_ID, xy177.farmersfuturedelight.common.entity.EntityPiglin.class,
                    "piglin", 25, 80, 3, 0x995F40, 0xF9F3A4));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityPiglin.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.ON_GROUND);
        }
        if (FFDEntities.isLocalPiglinBruteEnabled()) {
            entities.add(entity(FFDEntities.PIGLIN_BRUTE_ID, xy177.farmersfuturedelight.common.entity.EntityPiglinBrute.class,
                    "piglin_brute", 26, 80, 3, 0x592A10, 0xF9F3A4));
        }
        if (FFDEntities.isLocalStriderEnabled()) {
            entities.add(entity(FFDEntities.STRIDER_ID,
                    xy177.farmersfuturedelight.common.entity.EntityStrider.class,
                    "strider", 24, 100, 3, 0x9C3436, 0x4D494D));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityStrider.class,
                    xy177.farmersfuturedelight.common.world.nether.NetherSpawns.lavaPlacement());
        }
        if (FFDEntities.isLocalHoglinEnabled()) {
            entities.add(entity(FFDEntities.HOGLIN_ID,
                    xy177.farmersfuturedelight.common.entity.EntityHoglin.class,
                    "hoglin", 22, 80, 3, 0xC66E55, 0x5F6464));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityHoglin.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.ON_GROUND);
        }
        if (FFDEntities.isLocalZoglinEnabled()) {
            entities.add(entity(FFDEntities.ZOGLIN_ID,
                    xy177.farmersfuturedelight.common.entity.EntityZoglin.class,
                    "zoglin", 23, 80, 3, 0xC66E55, 0xE6E6E6));
            net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                    xy177.farmersfuturedelight.common.entity.EntityZoglin.class,
                    net.minecraft.entity.EntityLiving.SpawnPlacementType.ON_GROUND);
        }
        if (FFDEntities.isLocalTridentProjectileEnabled()) {
            entities.add(entity(FFDEntities.TRIDENT_ID,
                    xy177.farmersfuturedelight.common.entity.EntityTrident.class,
                    "trident", 13, 64, 10));
        }
        if (FFDItems.isLocalCrossbowEnabled()) {
            entities.add(EntityEntryBuilder.<xy177.farmersfuturedelight.common.entity.EntityCrossbowArrow>create()
                    .entity(xy177.farmersfuturedelight.common.entity.EntityCrossbowArrow.class)
                    .id(FFDEntities.CROSSBOW_ARROW_ID, 17)
                    .name(FarmerFutureDelight.MODID + ".crossbow_arrow")
                    .tracker(64, 20, false)
                    .build());
        }
        entities.add(entity(new ResourceLocation(FarmerFutureDelight.MODID, "boat"), EntityFutureBoat.class,
                "boat", 28, 80, 3));
        entities.add(entity(new ResourceLocation(FarmerFutureDelight.MODID, "chest_boat"), EntityChestBoat.class,
                "chest_boat", 29, 80, 3));
        if (FFDConfig.frogMode != FFDConfig.FeatureMode.DISABLED) {
            entities.add(entity(FFDEntities.FROG_ID, xy177.farmersfuturedelight.common.entity.EntityFrog.class,
                    "frog", 30, 80, 3, 0xD07444, 0xFFC77C));
        }
        if (FFDConfig.tadpoleMode != FFDConfig.FeatureMode.DISABLED) {
            entities.add(entity(FFDEntities.TADPOLE_ID, xy177.farmersfuturedelight.common.entity.EntityTadpole.class,
                    "tadpole", 31, 80, 3, 0x6D533D, 0x160A00));
        }
        if (FFDConfig.wardenMode != FFDConfig.FeatureMode.DISABLED) {
            entities.add(entity(FFDEntities.WARDEN_ID, xy177.farmersfuturedelight.common.entity.EntityWarden.class,
                    "warden", 32, 80, 3, 0x0F4649, 0x39D6E0));
        }
        if (FFDConfig.snifferMode != FFDConfig.FeatureMode.DISABLED) {
            entities.add(entity(FFDEntities.SNIFFER_ID, xy177.farmersfuturedelight.common.entity.EntitySniffer.class,
                    "sniffer", 33, 80, 3, 0x871E09, 0x25A498));
        }
        if (FFDConfig.camelMode != FFDConfig.FeatureMode.DISABLED) {
            entities.add(entity(FFDEntities.CAMEL_ID, xy177.farmersfuturedelight.common.entity.EntityCamel.class,
                    "camel", 34, 80, 3, 0xFCC369, 0xCB9337));
        }
        entities.add(entity(new ResourceLocation(FarmerFutureDelight.MODID, "colored_egg"),
                xy177.farmersfuturedelight.common.entity.EntityColoredEgg.class, "colored_egg", 36, 64, 10));
        entities.add(entity(new ResourceLocation(FarmerFutureDelight.MODID, "creaking"),
                xy177.farmersfuturedelight.common.entity.EntityCreaking.class, "creaking", 37, 80, 3, 0x5F5F5F, 0xFC7812));
        entities.add(entity(new ResourceLocation(FarmerFutureDelight.MODID, "cushion"),
                xy177.farmersfuturedelight.common.entity.EntityCushion.class, "cushion", 38, 64, 20));
        entities.add(entity(new ResourceLocation(FarmerFutureDelight.MODID, "sulfur_cube"),
                xy177.farmersfuturedelight.common.entity.EntitySulfurCube.class, "sulfur_cube",
                39, 80, 3, 0xE3B828, 0x886B21));
        entities.add(entity(new ResourceLocation(FarmerFutureDelight.MODID, "ice_ball"),
                xy177.farmersfuturedelight.common.entity.EntityIceBall.class, "ice_ball", 40, 64, 10));
        entities.add(entity(new ResourceLocation(FarmerFutureDelight.MODID, "frostbite"),
                xy177.farmersfuturedelight.common.entity.EntityFrostbite.class, "frostbite", 41, 80, 3,
                0xA6C9D4, 0x385B6C));
        entities.add(entity(FFDEntities.ARMADILLO_ID, xy177.farmersfuturedelight.common.entity.EntityArmadillo.class,
                "armadillo", 42, 80, 3, 0xAD716D, 0x824848));
        entities.add(entity(new ResourceLocation(FarmerFutureDelight.MODID, "happy_ghast"),
                xy177.farmersfuturedelight.common.entity.EntityHappyGhast.class, "happy_ghast",
                43, 160, 3, 0xF2F2F2, 0xCBBFB8));
        entities.add(entity(FFDEntities.BOGGED_ID, xy177.farmersfuturedelight.common.entity.EntityBogged.class,
                "bogged", 44, 80, 3, 0x8A9C72, 0x314D1B));
        entities.add(entity(new ResourceLocation(FarmerFutureDelight.MODID, "wind_charge"),
                xy177.farmersfuturedelight.common.entity.EntityWindCharge.class, "wind_charge", 45, 64, 2));
        entities.add(entity(new ResourceLocation(FarmerFutureDelight.MODID, "breeze_wind_charge"),
                xy177.farmersfuturedelight.common.entity.EntityWindCharge.BreezeCharge.class, "breeze_wind_charge", 46, 64, 2));
        entities.add(entity(FFDEntities.BREEZE_ID, xy177.farmersfuturedelight.common.entity.EntityBreeze.class,
                "breeze", 47, 160, 3, 0xB4A8B2, 0x9166DF));
        entities.add(entity(new ResourceLocation(FarmerFutureDelight.MODID, "ominous_item_spawner"),
                xy177.farmersfuturedelight.common.entity.EntityOminousItemSpawner.class, "ominous_item_spawner", 48, 64, 3));
        if (FFDItems.isCopperEnabled()) {
            entities.add(entity(new ResourceLocation(FarmerFutureDelight.MODID, "copper_golem"),
                    xy177.farmersfuturedelight.common.entity.EntityCopperGolem.class, "copper_golem", 49, 80, 3, 0xBF623C, 0x73D9BC));
            net.minecraft.world.storage.loot.LootTableList.register(new ResourceLocation(FarmerFutureDelight.MODID,
                    "entities/copper_golem"));
        }
        entities.add(entity(FFDEntities.NAUTILUS_ID, xy177.farmersfuturedelight.common.entity.EntityNautilus.class,
                "nautilus", 50, 160, 3, 0x764B43, 0xC59075));
        entities.add(entity(FFDEntities.CAMEL_HUSK_ID, xy177.farmersfuturedelight.common.entity.EntityCamelHusk.class,
                "camel_husk", 53, 80, 3, 0x75674B, 0xA89464));
        entities.add(entity(FFDEntities.PARCHED_ID, xy177.farmersfuturedelight.common.entity.EntityParched.class,
                "parched", 52, 80, 3, 0xC5A779, 0x745739));
        net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                xy177.farmersfuturedelight.common.entity.EntityParched.class,
                net.minecraft.entity.EntityLiving.SpawnPlacementType.ON_GROUND);
        entities.add(entity(FFDEntities.ZOMBIE_NAUTILUS_ID, xy177.farmersfuturedelight.common.entity.EntityZombieNautilus.class,
                "zombie_nautilus", 51, 160, 3, 0x406344, 0x9E715E));
        net.minecraft.world.storage.loot.LootTableList.register(
                xy177.farmersfuturedelight.common.entity.EntityNautilus.LOOT);
        net.minecraft.world.storage.loot.LootTableList.register(
                xy177.farmersfuturedelight.common.entity.EntityZombieNautilus.LOOT);
        net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                xy177.farmersfuturedelight.common.entity.EntityNautilus.class,
                net.minecraft.entity.EntityLiving.SpawnPlacementType.IN_WATER);
        net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                xy177.farmersfuturedelight.common.entity.EntityBreeze.class,
                net.minecraft.entity.EntityLiving.SpawnPlacementType.ON_GROUND);
        net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                xy177.farmersfuturedelight.common.entity.EntityBogged.class,
                net.minecraft.entity.EntityLiving.SpawnPlacementType.ON_GROUND);
        net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                xy177.farmersfuturedelight.common.entity.EntityArmadillo.class,
                net.minecraft.entity.EntityLiving.SpawnPlacementType.ON_GROUND);
        net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                xy177.farmersfuturedelight.common.entity.EntityFrostbite.class,
                net.minecraft.entity.EntityLiving.SpawnPlacementType.ON_GROUND);
        net.minecraft.entity.EntitySpawnPlacementRegistry.setPlacementType(
                xy177.farmersfuturedelight.common.entity.EntitySulfurCube.class,
                net.minecraft.entity.EntityLiving.SpawnPlacementType.ON_GROUND);
        entities.removeIf(entry -> !FFDItems.isConfiguredContent(entry));
        event.getRegistry().registerAll(entities.toArray(new EntityEntry[0]));
    }

    public static <E extends net.minecraft.entity.Entity> EntityEntry entity(
            ResourceLocation id, Class<? extends E> type, String name, int networkId,
            int trackingRange, int updateFrequency) {
        return EntityEntryBuilder.<E>create()
                .entity(type)
                .id(id, networkId)
                .name(FarmerFutureDelight.MODID + "." + name)
                .tracker(trackingRange, updateFrequency, true)
                .build();
    }

    public static <E extends net.minecraft.entity.Entity> EntityEntry entity(
            ResourceLocation id, Class<? extends E> type, String name, int networkId,
            int trackingRange, int updateFrequency, int primaryEgg, int secondaryEgg) {
        return EntityEntryBuilder.<E>create()
                .entity(type)
                .id(id, networkId)
                .name(FarmerFutureDelight.MODID + "." + name)
                .tracker(trackingRange, updateFrequency, true)
                .egg(primaryEgg, secondaryEgg)
                .build();
    }

    public static void addDeepslateBlocks(List<net.minecraft.block.Block> blocks) {
        blocks.add(FFDBlocks.DEEPSLATE);
        blocks.add(FFDBlocks.COBBLED_DEEPSLATE);
        blocks.add(FFDBlocks.POLISHED_DEEPSLATE);
        blocks.add(FFDBlocks.DEEPSLATE_BRICKS);
        blocks.add(FFDBlocks.CRACKED_DEEPSLATE_BRICKS);
        blocks.add(FFDBlocks.DEEPSLATE_TILES);
        blocks.add(FFDBlocks.CRACKED_DEEPSLATE_TILES);
        blocks.add(FFDBlocks.CHISELED_DEEPSLATE);
        blocks.add(FFDBlocks.TUFF);
        blocks.add(FFDBlocks.INFESTED_DEEPSLATE);
        blocks.add(FFDBlocks.COBBLED_DEEPSLATE_STAIRS);
        blocks.add(FFDBlocks.POLISHED_DEEPSLATE_STAIRS);
        blocks.add(FFDBlocks.DEEPSLATE_BRICK_STAIRS);
        blocks.add(FFDBlocks.DEEPSLATE_TILE_STAIRS);
        blocks.add(FFDBlocks.COBBLED_DEEPSLATE_SLAB);
        blocks.add(FFDBlocks.COBBLED_DEEPSLATE_DOUBLE_SLAB);
        blocks.add(FFDBlocks.POLISHED_DEEPSLATE_SLAB);
        blocks.add(FFDBlocks.POLISHED_DEEPSLATE_DOUBLE_SLAB);
        blocks.add(FFDBlocks.DEEPSLATE_BRICK_SLAB);
        blocks.add(FFDBlocks.DEEPSLATE_BRICK_DOUBLE_SLAB);
        blocks.add(FFDBlocks.DEEPSLATE_TILE_SLAB);
        blocks.add(FFDBlocks.DEEPSLATE_TILE_DOUBLE_SLAB);
        blocks.add(FFDBlocks.COBBLED_DEEPSLATE_WALL);
        blocks.add(FFDBlocks.POLISHED_DEEPSLATE_WALL);
        blocks.add(FFDBlocks.DEEPSLATE_BRICK_WALL);
        blocks.add(FFDBlocks.DEEPSLATE_TILE_WALL);
        blocks.add(FFDBlocks.DEEPSLATE_COAL_ORE);
        blocks.add(FFDBlocks.DEEPSLATE_IRON_ORE);
        blocks.add(FFDBlocks.DEEPSLATE_GOLD_ORE);
        blocks.add(FFDBlocks.DEEPSLATE_REDSTONE_ORE);
        blocks.add(FFDBlocks.DEEPSLATE_LAPIS_ORE);
        blocks.add(FFDBlocks.DEEPSLATE_DIAMOND_ORE);
        blocks.add(FFDBlocks.DEEPSLATE_EMERALD_ORE);
    }

    public static void registerFlammability() {
        setFireInfoIfRegistered(FFDBlocks.CHERRY_LOG, 5, 5);
        setFireInfoIfRegistered(FFDBlocks.CHERRY_WOOD, 5, 5);
        setFireInfoIfRegistered(FFDBlocks.STRIPPED_CHERRY_LOG, 5, 5);
        setFireInfoIfRegistered(FFDBlocks.STRIPPED_CHERRY_WOOD, 5, 5);
        setFireInfoIfRegistered(FFDBlocks.CHERRY_PLANKS, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.CHERRY_STAIRS, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.CHERRY_SLAB, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.CHERRY_DOUBLE_SLAB, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.CHERRY_FENCE, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.CHERRY_FENCE_GATE, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.CHERRY_LEAVES, 30, 60);
        setFireInfoIfRegistered(FFDBlocks.PALE_OAK_LOG, 5, 5);
        setFireInfoIfRegistered(FFDBlocks.PALE_OAK_WOOD, 5, 5);
        setFireInfoIfRegistered(FFDBlocks.STRIPPED_PALE_OAK_LOG, 5, 5);
        setFireInfoIfRegistered(FFDBlocks.STRIPPED_PALE_OAK_WOOD, 5, 5);
        setFireInfoIfRegistered(FFDBlocks.PALE_OAK_PLANKS, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.PALE_OAK_STAIRS, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.PALE_OAK_SLAB, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.PALE_OAK_DOUBLE_SLAB, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.PALE_OAK_FENCE, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.PALE_OAK_FENCE_GATE, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.PALE_OAK_LEAVES, 30, 60);
        setFireInfoIfRegistered(FFDBlocks.POPLAR_LOG, 5, 5);
        setFireInfoIfRegistered(FFDBlocks.POPLAR_WOOD, 5, 5);
        setFireInfoIfRegistered(FFDBlocks.STRIPPED_POPLAR_LOG, 5, 5);
        setFireInfoIfRegistered(FFDBlocks.STRIPPED_POPLAR_WOOD, 5, 5);
        setFireInfoIfRegistered(FFDBlocks.POPLAR_PLANKS, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.POPLAR_STAIRS, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.POPLAR_SLAB, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.POPLAR_DOUBLE_SLAB, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.POPLAR_FENCE, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.POPLAR_FENCE_GATE, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.RED_POPLAR_LEAVES, 30, 60);
        setFireInfoIfRegistered(FFDBlocks.ORANGE_POPLAR_LEAVES, 30, 60);
        setFireInfoIfRegistered(FFDBlocks.YELLOW_POPLAR_LEAVES, 30, 60);
        setFireInfoIfRegistered(FFDBlocks.MANGROVE_LOG, 5, 5);
        setFireInfoIfRegistered(FFDBlocks.MANGROVE_WOOD, 5, 5);
        setFireInfoIfRegistered(FFDBlocks.STRIPPED_MANGROVE_LOG, 5, 5);
        setFireInfoIfRegistered(FFDBlocks.STRIPPED_MANGROVE_WOOD, 5, 5);
        setFireInfoIfRegistered(FFDBlocks.MANGROVE_PLANKS, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.MANGROVE_STAIRS, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.MANGROVE_SLAB, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.MANGROVE_DOUBLE_SLAB, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.MANGROVE_FENCE, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.MANGROVE_FENCE_GATE, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.MANGROVE_LEAVES, 30, 60);
        setFireInfoIfRegistered(FFDBlocks.MANGROVE_ROOTS, 5, 20);
        setFireInfoIfRegistered(FFDBlocks.BAMBOO_BLOCK, 5, 5);
        setFireInfoIfRegistered(FFDBlocks.STRIPPED_BAMBOO_BLOCK, 5, 5);
        for (Block block : new Block[] {FFDBlocks.BAMBOO_PLANKS, FFDBlocks.BAMBOO_MOSAIC, FFDBlocks.BAMBOO_STAIRS,
                FFDBlocks.BAMBOO_MOSAIC_STAIRS, FFDBlocks.BAMBOO_SLAB, FFDBlocks.BAMBOO_DOUBLE_SLAB,
                FFDBlocks.BAMBOO_MOSAIC_SLAB, FFDBlocks.BAMBOO_MOSAIC_DOUBLE_SLAB,
                FFDBlocks.BAMBOO_FENCE, FFDBlocks.BAMBOO_FENCE_GATE}) {
            setFireInfoIfRegistered(block, 5, 20);
        }
        setFireInfoIfRegistered(FFDBlocks.SWEET_BERRY_BUSH, 60, 100);
        setFireInfoIfRegistered(FFDBlocks.CAVE_VINES, 15, 60);
        setFireInfoIfRegistered(FFDBlocks.CAVE_VINES_PLANT, 15, 60);
        setFireInfoIfRegistered(FFDBlocks.AZALEA, 30, 60);
        setFireInfoIfRegistered(FFDBlocks.FLOWERING_AZALEA, 30, 60);
        setFireInfoIfRegistered(FFDBlocks.AZALEA_LEAVES, 30, 60);
        setFireInfoIfRegistered(FFDBlocks.FLOWERING_AZALEA_LEAVES, 30, 60);
        setFireInfoIfRegistered(FFDBlocks.SMALL_DRIPLEAF, 60, 100);
        setFireInfoIfRegistered(FFDBlocks.BIG_DRIPLEAF_STEM, 60, 100);
        setFireInfoIfRegistered(FFDBlocks.BIG_DRIPLEAF, 60, 100);
        setFireInfoIfRegistered(FFDBlocks.HANGING_ROOTS, 30, 60);
        setFireInfoIfRegistered(FFDBlocks.SPORE_BLOSSOM, 60, 100);
        setFireInfoIfRegistered(FFDBlocks.BEE_NEST, 30, 20);
        setFireInfoIfRegistered(FFDBlocks.BEEHIVE, 5, 20);
        for (net.minecraft.block.Block block : FFDBlocks.WOODS) {
            setFireInfoIfRegistered(block, 5, 5);
        }
        for (net.minecraft.block.Block block : FFDBlocks.STRIPPED_LOGS) {
            setFireInfoIfRegistered(block, 5, 5);
        }
        for (net.minecraft.block.Block block : FFDBlocks.STRIPPED_WOODS) {
            setFireInfoIfRegistered(block, 5, 5);
        }
        for (net.minecraft.block.Block block : FFDBlocks.OVERWORLD_TRAPDOORS) {
            setFireInfoIfRegistered(block, 5, 20);
        }
        for (net.minecraft.block.Block block : FFDBlocks.OVERWORLD_BUTTONS) {
            setFireInfoIfRegistered(block, 5, 20);
        }
        for (net.minecraft.block.Block block : FFDBlocks.OVERWORLD_PRESSURE_PLATES) {
            setFireInfoIfRegistered(block, 5, 20);
        }
    }

    public static void setFireInfoIfRegistered(net.minecraft.block.Block block,
                                                int encouragement, int flammability) {
        if (FFDItems.isBlockRegistered(block)) {
            net.minecraft.init.Blocks.FIRE.setFireInfo(block, encouragement, flammability);
        }
    }

    @SubscribeEvent
    public static void registerBiomes(RegistryEvent.Register<Biome> event) {
        event.getRegistry().register(FFDBiomes.BAMBOO_JUNGLE);
        event.getRegistry().register(FFDBiomes.CHERRY_GROVE);
        event.getRegistry().register(FFDBiomes.PALE_GARDEN);
        event.getRegistry().register(FFDBiomes.DAPPLED_FOREST);
        BiomeDictionary.addTypes(FFDBiomes.DAPPLED_FOREST, BiomeDictionary.Type.FOREST, BiomeDictionary.Type.DENSE);
        BiomeDictionary.addTypes(FFDBiomes.PALE_GARDEN, BiomeDictionary.Type.FOREST, BiomeDictionary.Type.DENSE);
        event.getRegistry().register(FFDBiomes.MANGROVE_SWAMP);
        BiomeDictionary.addTypes(FFDBiomes.MANGROVE_SWAMP, BiomeDictionary.Type.SWAMP,
                BiomeDictionary.Type.HOT, BiomeDictionary.Type.WET);
        event.getRegistry().registerAll(FFDBiomes.MOUNTAIN_BIOMES);
        event.getRegistry().registerAll(FFDBiomes.OCEAN_BIOMES);
        BiomeDictionary.addTypes(FFDBiomes.BAMBOO_JUNGLE, BiomeDictionary.Type.JUNGLE,
                BiomeDictionary.Type.FOREST, BiomeDictionary.Type.HOT,
                BiomeDictionary.Type.WET);
        BiomeDictionary.addTypes(FFDBiomes.CHERRY_GROVE, BiomeDictionary.Type.FOREST,
                BiomeDictionary.Type.HILLS, BiomeDictionary.Type.LUSH);
        BiomeDictionary.addTypes(FFDBiomes.MEADOW, BiomeDictionary.Type.MOUNTAIN,
                BiomeDictionary.Type.PLAINS, BiomeDictionary.Type.LUSH);
        BiomeDictionary.addTypes(FFDBiomes.GROVE, BiomeDictionary.Type.MOUNTAIN,
                BiomeDictionary.Type.FOREST, BiomeDictionary.Type.CONIFEROUS,
                BiomeDictionary.Type.COLD, BiomeDictionary.Type.SNOWY);
        BiomeDictionary.addTypes(FFDBiomes.SNOWY_SLOPES, BiomeDictionary.Type.MOUNTAIN,
                BiomeDictionary.Type.COLD, BiomeDictionary.Type.SNOWY, BiomeDictionary.Type.SPARSE);
        BiomeDictionary.addTypes(FFDBiomes.JAGGED_PEAKS, BiomeDictionary.Type.MOUNTAIN,
                BiomeDictionary.Type.COLD, BiomeDictionary.Type.SNOWY, BiomeDictionary.Type.SPARSE);
        BiomeDictionary.addTypes(FFDBiomes.FROZEN_PEAKS, BiomeDictionary.Type.MOUNTAIN,
                BiomeDictionary.Type.COLD, BiomeDictionary.Type.SNOWY, BiomeDictionary.Type.SPARSE);
        BiomeDictionary.addTypes(FFDBiomes.STONY_PEAKS, BiomeDictionary.Type.MOUNTAIN,
                BiomeDictionary.Type.HOT, BiomeDictionary.Type.DRY, BiomeDictionary.Type.SPARSE);
        BiomeDictionary.addTypes(FFDBiomes.WARM_OCEAN, BiomeDictionary.Type.OCEAN,
                BiomeDictionary.Type.HOT, BiomeDictionary.Type.WET);
        BiomeDictionary.addTypes(FFDBiomes.LUKEWARM_OCEAN, BiomeDictionary.Type.OCEAN,
                BiomeDictionary.Type.WET);
        BiomeDictionary.addTypes(FFDBiomes.COLD_OCEAN, BiomeDictionary.Type.OCEAN,
                BiomeDictionary.Type.COLD, BiomeDictionary.Type.WET);
        BiomeDictionary.addTypes(FFDBiomes.FROZEN_OCEAN, BiomeDictionary.Type.OCEAN,
                BiomeDictionary.Type.COLD, BiomeDictionary.Type.SNOWY, BiomeDictionary.Type.WET);
        BiomeDictionary.addTypes(FFDBiomes.DEEP_LUKEWARM_OCEAN, BiomeDictionary.Type.OCEAN,
                BiomeDictionary.Type.WET);
        BiomeDictionary.addTypes(FFDBiomes.DEEP_COLD_OCEAN, BiomeDictionary.Type.OCEAN,
                BiomeDictionary.Type.COLD, BiomeDictionary.Type.WET);
        BiomeDictionary.addTypes(FFDBiomes.DEEP_FROZEN_OCEAN, BiomeDictionary.Type.OCEAN,
                BiomeDictionary.Type.COLD, BiomeDictionary.Type.SNOWY, BiomeDictionary.Type.WET);
        if (FFDItems.isCrimsonEnabled()) {
            event.getRegistry().register(FFDBiomes.CRIMSON_FOREST);
            BiomeDictionary.addTypes(FFDBiomes.CRIMSON_FOREST, BiomeDictionary.Type.NETHER,
                    BiomeDictionary.Type.HOT, BiomeDictionary.Type.DRY, BiomeDictionary.Type.SPOOKY);
        }
        if (FFDItems.isWarpedEnabled()) {
            event.getRegistry().register(FFDBiomes.WARPED_FOREST);
            BiomeDictionary.addTypes(FFDBiomes.WARPED_FOREST, BiomeDictionary.Type.NETHER,
                    BiomeDictionary.Type.HOT, BiomeDictionary.Type.DRY, BiomeDictionary.Type.SPOOKY);
        }
        event.getRegistry().registerAll(FFDBiomes.SOUL_SAND_VALLEY, FFDBiomes.BASALT_DELTAS);
        BiomeDictionary.addTypes(FFDBiomes.SOUL_SAND_VALLEY, BiomeDictionary.Type.NETHER,
                BiomeDictionary.Type.HOT, BiomeDictionary.Type.DRY, BiomeDictionary.Type.SPARSE);
        BiomeDictionary.addTypes(FFDBiomes.BASALT_DELTAS, BiomeDictionary.Type.NETHER,
                BiomeDictionary.Type.HOT, BiomeDictionary.Type.DRY, BiomeDictionary.Type.SPARSE);
        for (Biome biome : new Biome[]{FFDBiomes.END_HIGHLANDS, FFDBiomes.END_MIDLANDS,
                FFDBiomes.SMALL_END_ISLANDS, FFDBiomes.END_BARRENS}) {
            event.getRegistry().register(biome);
            BiomeDictionary.addTypes(biome, BiomeDictionary.Type.END,
                    BiomeDictionary.Type.COLD, BiomeDictionary.Type.DRY);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void registerItems(RegistryEvent.Register<net.minecraft.item.Item> event) {
        FFDRawOreOreDictionaryCompat.register();
        FFDDeepslateOreCompat.registerItems();
        List<net.minecraft.item.Item> items = new ArrayList<>();
        if (FFDItems.isFlowersEnabled()) {
            Collections.addAll(items, FFDItems.CORNFLOWER, FFDItems.LILY_OF_THE_VALLEY, FFDItems.WITHER_ROSE,
                    FFDItems.GOLDEN_DANDELION);
        }
        Collections.addAll(items, FFDItems.WHITE_DYE, FFDItems.BLACK_DYE,
                FFDItems.BLUE_DYE, FFDItems.BROWN_DYE);
        items.add(FFDItems.SUSPICIOUS_STEW);
        if (FFDConfig.bundleMode != FFDConfig.FeatureMode.DISABLED) items.add(FFDItems.BUNDLE);
        items.add(FFDItems.WARPED_FUNGUS_ON_A_STICK);
        items.add(FFDItems.LEATHER_HORSE_ARMOR);
        if (FFDItems.isBambooEnabled()) {
            items.add(FFDItems.BAMBOO);
        }
        if (FFDItems.isScaffoldingEnabled()) {
            items.add(FFDItems.SCAFFOLDING);
        }
        if (FFDItems.isSweetBerryEnabled()) {
            items.add(FFDItems.SWEET_BERRIES);
        }
        if (FFDItems.isMossEnabled()) {
            items.add(FFDItems.MOSS_BLOCK);
            items.add(FFDItems.MOSS_CARPET);
        }
        if (FFDItems.isGlowBerryEnabled()) {
            items.add(FFDItems.GLOW_BERRIES);
        }
        if (FFDItems.isAzaleaEnabled()) {
            items.add(FFDItems.AZALEA);
            items.add(FFDItems.FLOWERING_AZALEA);
            items.add(FFDItems.AZALEA_LEAVES);
            items.add(FFDItems.FLOWERING_AZALEA_LEAVES);
        }
        if (FFDItems.isDripleafEnabled()) {
            items.add(FFDItems.SMALL_DRIPLEAF);
            items.add(FFDItems.BIG_DRIPLEAF);
        }
        if (FFDItems.isRootedDirtEnabled()) {
            items.add(FFDItems.ROOTED_DIRT);
        }
        if (FFDItems.isHangingRootsEnabled()) {
            items.add(FFDItems.HANGING_ROOTS);
        }
        if (FFDItems.isSporeBlossomEnabled()) {
            items.add(FFDItems.SPORE_BLOSSOM);
        }
        if (FFDItems.isGlowLichenEnabled()) {
            items.add(FFDItems.GLOW_LICHEN);
        }
        if (FFDEntities.isGlowSquidEnabled()) {
            items.add(FFDItems.GLOW_INK_SAC);
        }
        if (FFDItems.isGlowItemFrameEnabled()) {
            items.add(FFDItems.GLOW_ITEM_FRAME);
        }
        if (FFDItems.isKelpEnabled()) {
            items.add(FFDItems.KELP);
            items.add(FFDItems.DRIED_KELP);
            items.add(FFDItems.DRIED_KELP_BLOCK);
        }
        if (FFDItems.isSeagrassEnabled()) {
            items.add(FFDItems.SEAGRASS);
        }
        if (FFDItems.isSeaPickleEnabled()) {
            items.add(FFDItems.SEA_PICKLE);
        }
        if (FFDItems.isCoralEnabled()) {
            Collections.addAll(items, FFDItems.CORAL_BLOCK_ITEMS);
            Collections.addAll(items, FFDItems.DEAD_CORAL_BLOCK_ITEMS);
            Collections.addAll(items, FFDItems.CORAL_ITEMS);
            Collections.addAll(items, FFDItems.DEAD_CORAL_ITEMS);
            Collections.addAll(items, FFDItems.CORAL_FAN_ITEMS);
            Collections.addAll(items, FFDItems.DEAD_CORAL_FAN_ITEMS);
        }
        if (FFDItems.isBlueIceEnabled()) {
            items.add(FFDItems.BLUE_ICE);
        }
        if (FFDItems.isStrippedWoodEnabled()) {
            Collections.addAll(items, FFDItems.WOOD_ITEMS);
            Collections.addAll(items, FFDItems.STRIPPED_LOG_ITEMS);
            Collections.addAll(items, FFDItems.STRIPPED_WOOD_ITEMS);
            items.addAll(java.util.Arrays.asList(FFDItems.OVERWORLD_TRAPDOOR_ITEMS).subList(1,
                    FFDItems.OVERWORLD_TRAPDOOR_ITEMS.length));
            items.addAll(java.util.Arrays.asList(FFDItems.OVERWORLD_BUTTON_ITEMS).subList(1,
                    FFDItems.OVERWORLD_BUTTON_ITEMS.length));
            items.addAll(java.util.Arrays.asList(FFDItems.OVERWORLD_PRESSURE_PLATE_ITEMS).subList(1,
                    FFDItems.OVERWORLD_PRESSURE_PLATE_ITEMS.length));
            Collections.addAll(items, FFDItems.WOOD_SIGN_ITEMS);
            for (FFDCustomStrippedWoods.Entry entry : FFDCustomStrippedWoods.entries()) {
                if (entry.isEnabled()) {
                    if (entry.logItem() != null) {
                        items.add(entry.logItem());
                    }
                    if (entry.woodItem() != null) {
                        items.add(entry.woodItem());
                    }
                }
            }
        }
        if (FFDItems.isPumpkinEnabled()) {
            items.add(FFDItems.PUMPKIN);
        }
        if (FFDItems.isPrismarineDecorEnabled()) {
            Collections.addAll(items, FFDItems.PRISMARINE_STAIR_ITEMS);
            Collections.addAll(items, FFDItems.PRISMARINE_SLAB_ITEMS);
        }
        if (FFDItems.isConduitEnabled()) {
            items.add(FFDItems.NAUTILUS_SHELL);
            items.add(FFDItems.HEART_OF_THE_SEA);
            items.add(FFDItems.CONDUIT);
        }
        if (FFDItems.isTridentEnabled()) {
            items.add(FFDItems.TRIDENT);
        }
        if (FFDItems.isLocalCrossbowEnabled()) {
            items.add(FFDItems.CROSSBOW);
        }
        if (FFDItems.isFishEnabled()) {
            Collections.addAll(items, FFDItems.FISH_BUCKETS);
        }
        if (FFDItems.isTurtleEnabled()) {
            items.add(FFDItems.TURTLE_EGG);
            items.add(FFDItems.TURTLE_SCUTE);
            items.add(FFDItems.TURTLE_HELMET);
        }
        if (FFDItems.isAxolotlEnabled()) {
            items.add(FFDItems.AXOLOTL_BUCKET);
        }
        if (FFDItems.isGoatEnabled()) {
            items.add(FFDItems.GOAT_HORN);
        }
        if (FFDItems.isPhantomEnabled()) {
            items.add(FFDItems.PHANTOM_MEMBRANE);
        }
        if (FFDItems.isOthersideEnabled()) {
            items.add(FFDItems.MUSIC_DISC_OTHERSIDE);
        }
        if (FFDItems.isAmethystEnabled()) {
            items.add(FFDItems.AMETHYST_BLOCK);
            items.add(FFDItems.BUDDING_AMETHYST);
            items.add(FFDItems.SMALL_AMETHYST_BUD);
            items.add(FFDItems.MEDIUM_AMETHYST_BUD);
            items.add(FFDItems.LARGE_AMETHYST_BUD);
            items.add(FFDItems.AMETHYST_CLUSTER);
            items.add(FFDItems.CALCITE);
            items.add(FFDItems.SMOOTH_BASALT);
            items.add(FFDItems.TINTED_GLASS);
            items.add(FFDItems.AMETHYST_SHARD);
        }
        if (FFDItems.isNetheriteEnabled()) {
            Collections.addAll(items, FFDItems.NETHERITE_ITEMS);
        }
        if (FFDItems.isDripstoneEnabled()) {
            items.add(FFDItems.DRIPSTONE_BLOCK);
            items.add(FFDItems.POINTED_DRIPSTONE);
        }
        if (FFDItems.isIronChainEnabled()) {
            items.add(FFDItems.IRON_CHAIN);
        }
        if (FFDItems.isLanternEnabled()) {
            items.add(FFDItems.LANTERN);
        }
        if (FFDItems.isLightEnabled()) {
            items.add(FFDItems.LIGHT);
        }
        if (FFDItems.isCandleEnabled()) {
            Collections.addAll(items, FFDItems.CANDLE_ITEMS);
        }
        if (FFDItems.isPowderSnowEnabled()) {
            items.add(FFDItems.POWDER_SNOW);
            items.add(FFDItems.POWDER_SNOW_BUCKET);
        }
        if (FFDItems.isDeepslateEnabled()) {
            addDeepslateItems(items);
            items.addAll(FFDDeepslateOreCompat.items());
        }
        if (FFDItems.isRawOreEnabled()) {
            addRawOreItems(items, false);
        }
        if (FFDItems.isCopperEnabled()) {
            items.add(FFDItems.COPPER_ORE);
            addRawOreItems(items, true);
            items.add(FFDItems.COPPER_INGOT);
            Collections.addAll(items, FFDItems.COPPER_BLOCK_ITEMS);
            Collections.addAll(items, FFDItems.WAXED_COPPER_BLOCK_ITEMS);
            Collections.addAll(items, FFDItems.CUT_COPPER_ITEMS);
            Collections.addAll(items, FFDItems.WAXED_CUT_COPPER_ITEMS);
            Collections.addAll(items, FFDItems.CUT_COPPER_STAIR_ITEMS);
            Collections.addAll(items, FFDItems.WAXED_CUT_COPPER_STAIR_ITEMS);
            Collections.addAll(items, FFDItems.CUT_COPPER_SLAB_ITEMS);
            Collections.addAll(items, FFDItems.WAXED_CUT_COPPER_SLAB_ITEMS);
            Collections.addAll(items, FFDItems.LIGHTNING_ROD_ITEMS);
            Collections.addAll(items, FFDItems.WAXED_LIGHTNING_ROD_ITEMS);
            items.add(FFDItems.SPYGLASS);
            if (FFDItems.isDeepslateEnabled()) {
                items.add(FFDItems.DEEPSLATE_COPPER_ORE);
            }
        }
        if (FFDItems.isHoneyEnabled()) {
            items.add(FFDItems.HONEY_BOTTLE);
            items.add(FFDItems.HONEYCOMB);
            items.add(FFDItems.HONEY_BLOCK);
            items.add(FFDItems.HONEYCOMB_BLOCK);
            items.add(FFDItems.BEE_NEST);
            items.add(FFDItems.BEEHIVE);
        }
        if (FFDItems.isCrimsonEnabled()) {
            items.add(FFDItems.CRIMSON_NYLIUM);
            items.add(FFDItems.CRIMSON_FUNGUS);
            items.add(FFDItems.CRIMSON_ROOTS);
            items.add(FFDItems.WEEPING_VINES);
        }
        if (FFDItems.isWarpedEnabled()) {
            items.add(FFDItems.WARPED_NYLIUM);
            items.add(FFDItems.WARPED_FUNGUS);
            items.add(FFDItems.WARPED_ROOTS);
            items.add(FFDItems.NETHER_SPROUTS);
            items.add(FFDItems.TWISTING_VINES);
        }
        if (FFDItems.isCrimsonWoodEnabled()) {
            items.add(FFDItems.CRIMSON_STEM);
            items.add(FFDItems.STRIPPED_CRIMSON_STEM);
            items.add(FFDItems.CRIMSON_HYPHAE);
            items.add(FFDItems.STRIPPED_CRIMSON_HYPHAE);
            items.add(FFDItems.CRIMSON_PLANKS);
            items.add(FFDItems.CRIMSON_STAIRS);
            items.add(FFDItems.CRIMSON_SLAB);
            items.add(FFDItems.CRIMSON_FENCE);
            items.add(FFDItems.CRIMSON_FENCE_GATE);
            items.add(FFDItems.CRIMSON_DOOR);
            items.add(FFDItems.CRIMSON_TRAPDOOR);
            items.add(FFDItems.CRIMSON_BUTTON);
            items.add(FFDItems.CRIMSON_PRESSURE_PLATE);
            items.add(FFDItems.CRIMSON_SIGN);
        }
        if (FFDItems.isWarpedWoodEnabled()) {
            items.add(FFDItems.WARPED_STEM);
            items.add(FFDItems.STRIPPED_WARPED_STEM);
            items.add(FFDItems.WARPED_HYPHAE);
            items.add(FFDItems.STRIPPED_WARPED_HYPHAE);
            items.add(FFDItems.WARPED_WART_BLOCK);
            items.add(FFDItems.WARPED_PLANKS);
            items.add(FFDItems.WARPED_STAIRS);
            items.add(FFDItems.WARPED_SLAB);
            items.add(FFDItems.WARPED_FENCE);
            items.add(FFDItems.WARPED_FENCE_GATE);
            items.add(FFDItems.WARPED_DOOR);
            items.add(FFDItems.WARPED_TRAPDOOR);
            items.add(FFDItems.WARPED_BUTTON);
            items.add(FFDItems.WARPED_PRESSURE_PLATE);
            items.add(FFDItems.WARPED_SIGN);
        }
        if (FFDItems.isCrimsonWoodEnabled() || FFDItems.isWarpedWoodEnabled()) {
            items.add(FFDItems.SHROOMLIGHT);
        }
        for (FFDCustomRawOres.Entry entry : FFDCustomRawOres.entries()) {
            if (entry.isEnabled()) {
                items.add(entry.item());
                items.add(entry.blockItem());
            }
        }
        items.add(FFDItems.BARREL);
        items.add(FFDItems.CAMPFIRE);
        Collections.addAll(items, FFDItems.SOUL_SOIL, FFDItems.SOUL_TORCH,
                FFDItems.SOUL_LANTERN, FFDItems.SOUL_CAMPFIRE);
        items.add(FFDItems.SMOKER);
        items.add(FFDItems.BLAST_FURNACE);
        items.add(FFDItems.COMPOSTER);
        items.add(FFDItems.STONECUTTER);
        items.add(FFDItems.CRAFTER);
        items.add(FFDItems.HEAVY_CORE);
        items.add(FFDItems.TRIAL_SPAWNER);
        items.add(FFDItems.VAULT);
        items.add(FFDItems.TRIAL_KEY);
        items.add(FFDItems.OMINOUS_TRIAL_KEY);
        items.add(FFDItems.WIND_CHARGE);
        items.add(FFDItems.MACE);
        java.util.Collections.addAll(items, FFDItems.SPEARS);
        Collections.addAll(items, FFDItems.NAUTILUS_ARMOR);
        items.add(FFDItems.BREEZE_ROD);
        items.add(FFDItems.DRIED_GHAST);
        Collections.addAll(items, FFDItems.HARNESSES);
        items.add(FFDItems.GRINDSTONE);
        items.add(FFDItems.CARTOGRAPHY_TABLE);
        items.add(FFDItems.LOOM);
        items.add(FFDItems.LECTERN);
        items.add(FFDItems.FLETCHING_TABLE);
        items.add(FFDItems.SMITHING_TABLE);
        items.add(FFDItems.BELL);
        items.add(FFDItems.JIGSAW);
        items.add(FFDItems.FLOWER_BANNER_PATTERN);
        items.add(FFDItems.CREEPER_BANNER_PATTERN);
        items.add(FFDItems.SKULL_BANNER_PATTERN);
        items.add(FFDItems.MOJANG_BANNER_PATTERN);
        items.add(FFDItems.GLOBE_BANNER_PATTERN);
        items.add(FFDItems.PIGLIN_BANNER_PATTERN);
        items.add(FFDItems.FLOW_BANNER_PATTERN);
        items.add(FFDItems.GUSTER_BANNER_PATTERN);
        items.add(FFDItems.FIELD_MASONED_BANNER_PATTERN);
        items.add(FFDItems.BORDURE_INDENTED_BANNER_PATTERN);
        java.util.Collections.addAll(items, FFDItems.STONE_DECOR_ITEMS);
        if (FFDItems.isBlackstoneEnabled()) {
            Collections.addAll(items, FFDItems.BLACKSTONE, FFDItems.POLISHED_BLACKSTONE, FFDItems.POLISHED_BLACKSTONE_BRICKS, FFDItems.CRACKED_POLISHED_BLACKSTONE_BRICKS, FFDItems.CHISELED_POLISHED_BLACKSTONE, FFDItems.GILDED_BLACKSTONE, FFDItems.BLACKSTONE_STAIRS, FFDItems.POLISHED_BLACKSTONE_STAIRS, FFDItems.POLISHED_BLACKSTONE_BRICK_STAIRS, FFDItems.BLACKSTONE_WALL, FFDItems.POLISHED_BLACKSTONE_WALL, FFDItems.POLISHED_BLACKSTONE_BRICK_WALL, FFDItems.POLISHED_BLACKSTONE_BUTTON, FFDItems.POLISHED_BLACKSTONE_PRESSURE_PLATE, FFDItems.BLACKSTONE_SLAB, FFDItems.POLISHED_BLACKSTONE_SLAB, FFDItems.POLISHED_BLACKSTONE_BRICK_SLAB);
        }
        if (FFDItems.isQuartzBricksEnabled()) {
            items.add(FFDItems.QUARTZ_BRICKS);
        }
        Collections.addAll(items, FFDItems.MUD, FFDItems.PACKED_MUD, FFDItems.MUD_BRICKS,
                FFDItems.MUD_BRICK_STAIRS, FFDItems.MUD_BRICK_SLAB, FFDItems.MUD_BRICK_WALL);
        Collections.addAll(items, FFDItems.FROGSPAWN, FFDItems.TADPOLE_BUCKET, FFDItems.OCHRE_FROGLIGHT,
                FFDItems.VERDANT_FROGLIGHT, FFDItems.PEARLESCENT_FROGLIGHT);
        Collections.addAll(items, FFDItems.SCULK, FFDItems.SCULK_SENSOR, FFDItems.SCULK_SHRIEKER,
                FFDItems.CALIBRATED_SCULK_SENSOR, FFDItems.REINFORCED_DEEPSLATE, FFDItems.CHISELED_SOULSHALE,
                FFDItems.SCULK_CATALYST, FFDItems.SCULK_VEIN, FFDItems.ECHO_SHARD, FFDItems.RECOVERY_COMPASS);
        Collections.addAll(items, FFDItems.BRUSH, FFDItems.SUSPICIOUS_SAND, FFDItems.SUSPICIOUS_GRAVEL);
        Collections.addAll(items, FFDItems.SNIFFER_EGG, FFDItems.TORCHFLOWER, FFDItems.TORCHFLOWER_SEEDS,
                FFDItems.PITCHER_PLANT, FFDItems.PITCHER_POD, FFDItems.DECORATED_POT);
        Collections.addAll(items, FFDItems.POTTERY_SHERDS);
        Collections.addAll(items, FFDArmorTrims.items());
        Collections.addAll(items, FFDItems.CHISELED_BOOKSHELF, FFDItems.PIGLIN_HEAD);
        Collections.addAll(items, FFDItems.HANGING_SIGNS);
        Collections.addAll(items, FFDItems.CHERRY_LOG, FFDItems.CHERRY_WOOD, FFDItems.STRIPPED_CHERRY_LOG,
                FFDItems.STRIPPED_CHERRY_WOOD, FFDItems.CHERRY_PLANKS, FFDItems.CHERRY_SAPLING,
                FFDItems.CHERRY_LEAVES, FFDItems.PINK_PETALS, FFDItems.CHERRY_STAIRS, FFDItems.CHERRY_SLAB,
                FFDItems.CHERRY_FENCE, FFDItems.CHERRY_FENCE_GATE, FFDItems.CHERRY_DOOR, FFDItems.CHERRY_TRAPDOOR,
                FFDItems.CHERRY_BUTTON, FFDItems.CHERRY_PRESSURE_PLATE, FFDItems.CHERRY_SIGN);
        Collections.addAll(items, FFDItems.PALE_OAK_LOG, FFDItems.PALE_OAK_WOOD, FFDItems.STRIPPED_PALE_OAK_LOG,
                FFDItems.STRIPPED_PALE_OAK_WOOD, FFDItems.PALE_OAK_PLANKS, FFDItems.PALE_OAK_SAPLING,
                FFDItems.PALE_OAK_LEAVES, FFDItems.PALE_OAK_STAIRS, FFDItems.PALE_OAK_SLAB,
                FFDItems.PALE_OAK_FENCE, FFDItems.PALE_OAK_FENCE_GATE, FFDItems.PALE_OAK_DOOR, FFDItems.PALE_OAK_TRAPDOOR,
                FFDItems.PALE_OAK_BUTTON, FFDItems.PALE_OAK_PRESSURE_PLATE, FFDItems.PALE_OAK_SIGN);
        Collections.addAll(items, FFDItems.PALE_MOSS_BLOCK, FFDItems.PALE_MOSS_CARPET,
                FFDItems.PALE_HANGING_MOSS, FFDItems.OPEN_EYEBLOSSOM, FFDItems.CLOSED_EYEBLOSSOM);
        Collections.addAll(items, FFDItems.CREAKING_HEART, FFDItems.RESIN_CLUMP, FFDItems.RESIN_BRICK,
                FFDItems.RESIN_BLOCK, FFDItems.RESIN_BRICKS, FFDItems.CHISELED_RESIN_BRICKS,
                FFDItems.RESIN_BRICK_STAIRS, FFDItems.RESIN_BRICK_SLAB, FFDItems.RESIN_BRICK_WALL);
        Collections.addAll(items, FFDItems.POPLAR_LOG, FFDItems.POPLAR_WOOD, FFDItems.STRIPPED_POPLAR_LOG,
                FFDItems.STRIPPED_POPLAR_WOOD, FFDItems.POPLAR_PLANKS, FFDItems.POPLAR_SAPLING,
                FFDItems.RED_POPLAR_LEAVES, FFDItems.ORANGE_POPLAR_LEAVES, FFDItems.YELLOW_POPLAR_LEAVES, FFDItems.POPLAR_STAIRS, FFDItems.POPLAR_SLAB,
                FFDItems.POPLAR_FENCE, FFDItems.POPLAR_FENCE_GATE, FFDItems.POPLAR_DOOR, FFDItems.POPLAR_TRAPDOOR,
                FFDItems.POPLAR_BUTTON, FFDItems.POPLAR_PRESSURE_PLATE, FFDItems.POPLAR_SIGN,
                FFDItems.RED_SHRUB, FFDItems.SHELF_MUSHROOM);
        Collections.addAll(items, FFDItems.WILDFLOWERS, FFDItems.LEAF_LITTER, FFDItems.BUSH,
                FFDItems.SHORT_DRY_GRASS, FFDItems.TALL_DRY_GRASS, FFDItems.CACTUS_FLOWER, FFDItems.FIREFLY_BUSH);
        Collections.addAll(items, FFDItems.BLUE_EGG, FFDItems.BROWN_EGG, FFDItems.ARMADILLO_SCUTE, FFDItems.WOLF_ARMOR);
        Collections.addAll(items, FFDItems.MANGROVE_LOG, FFDItems.MANGROVE_WOOD, FFDItems.STRIPPED_MANGROVE_LOG,
                FFDItems.STRIPPED_MANGROVE_WOOD, FFDItems.MANGROVE_PLANKS, FFDItems.MANGROVE_PROPAGULE,
                FFDItems.MANGROVE_LEAVES, FFDItems.MANGROVE_ROOTS, FFDItems.MUDDY_MANGROVE_ROOTS,
                FFDItems.MANGROVE_STAIRS, FFDItems.MANGROVE_SLAB, FFDItems.MANGROVE_FENCE, FFDItems.MANGROVE_FENCE_GATE,
                FFDItems.MANGROVE_DOOR, FFDItems.MANGROVE_TRAPDOOR, FFDItems.MANGROVE_BUTTON,
                FFDItems.MANGROVE_PRESSURE_PLATE, FFDItems.MANGROVE_SIGN);
        Collections.addAll(items, FFDItems.BAMBOO_BLOCK, FFDItems.STRIPPED_BAMBOO_BLOCK, FFDItems.BAMBOO_PLANKS,
                FFDItems.BAMBOO_MOSAIC, FFDItems.BAMBOO_STAIRS, FFDItems.BAMBOO_MOSAIC_STAIRS, FFDItems.BAMBOO_SLAB,
                FFDItems.BAMBOO_MOSAIC_SLAB, FFDItems.BAMBOO_FENCE, FFDItems.BAMBOO_FENCE_GATE, FFDItems.BAMBOO_DOOR,
                FFDItems.BAMBOO_TRAPDOOR, FFDItems.BAMBOO_BUTTON, FFDItems.BAMBOO_PRESSURE_PLATE, FFDItems.BAMBOO_SIGN);
        Collections.addAll(items, FFDItems.FUTURE_BOATS);
        if (FFDItems.isCryingObsidianEnabled()) {
            items.add(FFDItems.CRYING_OBSIDIAN);
        }
        Collections.addAll(items,FFDItems.BASALT,FFDItems.POLISHED_BASALT,FFDItems.NETHER_GOLD_ORE);
        Collections.addAll(items, FFDItems.CHISELED_NETHER_BRICKS, FFDItems.CRACKED_NETHER_BRICKS,
                FFDItems.MUSIC_DISC_PIGSTEP, FFDItems.MUSIC_DISC_5, FFDItems.MUSIC_DISC_RELIC, FFDItems.DISC_FRAGMENT_5,
                FFDItems.ICE_BALL, FFDItems.MUSIC_DISC_FLURRY, FFDItems.MUSIC_DISC_TEARS, FFDItems.MUSIC_DISC_LAVA_CHICKEN,
                FFDItems.MUSIC_DISC_CREATOR, FFDItems.MUSIC_DISC_CREATOR_MUSIC_BOX, FFDItems.MUSIC_DISC_PRECIPICE);
        Collections.addAll(items, FFDItems.TARGET, FFDItems.LODESTONE, FFDItems.RESPAWN_ANCHOR);
        items.removeIf(item -> !FFDItems.shouldRegisterItem(item));
        items.addAll(FFDCampingContent.items());
        items.addAll(FFDCopperDecor.items());
        Collections.addAll(items, FFDCopperEquipment.ITEMS);
        items.addAll(FFDSulfurContent.items());
        items.addAll(FFDDeepFreezeDecor.items());
        items.add(FFDItems.ICE_CRYSTAL);
        items.add(FFDItems.ICICLE);
        items.add(FFDItems.BRITTLE_ICE);
        items.removeIf(item -> !FFDItems.isConfiguredContent(item));
        event.getRegistry().registerAll(items.toArray(new net.minecraft.item.Item[0]));
        FFDDeepslateOreCompat.registerOreDictionary();
        registerOre("logWood", FFDItems.CHERRY_LOG);
        registerOre("logWood", FFDItems.CHERRY_WOOD);
        registerOre("logWood", FFDItems.STRIPPED_CHERRY_LOG);
        registerOre("logWood", FFDItems.STRIPPED_CHERRY_WOOD);
        registerOre("plankWood", FFDItems.CHERRY_PLANKS);
        registerOre("stairWood", FFDItems.CHERRY_STAIRS);
        registerOre("slabWood", FFDItems.CHERRY_SLAB);
        registerOre("fenceWood", FFDItems.CHERRY_FENCE);
        registerOre("fenceGateWood", FFDItems.CHERRY_FENCE_GATE);
        registerOre("doorWood", FFDItems.CHERRY_DOOR);
        registerOre("trapdoorWood", FFDItems.CHERRY_TRAPDOOR);
        registerOre("buttonWood", FFDItems.CHERRY_BUTTON);
        registerOre("pressurePlateWood", FFDItems.CHERRY_PRESSURE_PLATE);
        registerOre("treeSapling", FFDItems.CHERRY_SAPLING);
        registerOre("treeLeaves", FFDItems.CHERRY_LEAVES);
        registerOre("logWood", FFDItems.PALE_OAK_LOG);
        registerOre("logWood", FFDItems.PALE_OAK_WOOD);
        registerOre("logWood", FFDItems.STRIPPED_PALE_OAK_LOG);
        registerOre("logWood", FFDItems.STRIPPED_PALE_OAK_WOOD);
        registerOre("plankWood", FFDItems.PALE_OAK_PLANKS);
        registerOre("stairWood", FFDItems.PALE_OAK_STAIRS);
        registerOre("slabWood", FFDItems.PALE_OAK_SLAB);
        registerOre("fenceWood", FFDItems.PALE_OAK_FENCE);
        registerOre("fenceGateWood", FFDItems.PALE_OAK_FENCE_GATE);
        registerOre("doorWood", FFDItems.PALE_OAK_DOOR);
        registerOre("trapdoorWood", FFDItems.PALE_OAK_TRAPDOOR);
        registerOre("buttonWood", FFDItems.PALE_OAK_BUTTON);
        registerOre("pressurePlateWood", FFDItems.PALE_OAK_PRESSURE_PLATE);
        registerOre("treeSapling", FFDItems.PALE_OAK_SAPLING);
        registerOre("treeLeaves", FFDItems.PALE_OAK_LEAVES);
        registerOre("logWood", FFDItems.POPLAR_LOG);
        registerOre("logWood", FFDItems.POPLAR_WOOD);
        registerOre("logWood", FFDItems.STRIPPED_POPLAR_LOG);
        registerOre("logWood", FFDItems.STRIPPED_POPLAR_WOOD);
        registerOre("plankWood", FFDItems.POPLAR_PLANKS);
        registerOre("nuggetCopper", FFDCopperDecor.NUGGET);
        registerOre("stairWood", FFDItems.POPLAR_STAIRS);
        registerOre("slabWood", FFDItems.POPLAR_SLAB);
        registerOre("fenceWood", FFDItems.POPLAR_FENCE);
        registerOre("fenceGateWood", FFDItems.POPLAR_FENCE_GATE);
        registerOre("doorWood", FFDItems.POPLAR_DOOR);
        registerOre("trapdoorWood", FFDItems.POPLAR_TRAPDOOR);
        registerOre("buttonWood", FFDItems.POPLAR_BUTTON);
        registerOre("pressurePlateWood", FFDItems.POPLAR_PRESSURE_PLATE);
        registerOre("treeSapling", FFDItems.POPLAR_SAPLING);
        registerOre("treeLeaves", FFDItems.RED_POPLAR_LEAVES);
        registerOre("treeLeaves", FFDItems.ORANGE_POPLAR_LEAVES);
        registerOre("treeLeaves", FFDItems.YELLOW_POPLAR_LEAVES);
        registerOre("listAllflower", FFDItems.OPEN_EYEBLOSSOM);
        registerOre("listAllflower", FFDItems.CLOSED_EYEBLOSSOM);
        registerOre("logWood", FFDItems.MANGROVE_LOG);
        registerOre("logWood", FFDItems.MANGROVE_WOOD);
        registerOre("logWood", FFDItems.STRIPPED_MANGROVE_LOG);
        registerOre("logWood", FFDItems.STRIPPED_MANGROVE_WOOD);
        registerOre("plankWood", FFDItems.MANGROVE_PLANKS);
        registerOre("stairWood", FFDItems.MANGROVE_STAIRS);
        registerOre("slabWood", FFDItems.MANGROVE_SLAB);
        registerOre("fenceWood", FFDItems.MANGROVE_FENCE);
        registerOre("fenceGateWood", FFDItems.MANGROVE_FENCE_GATE);
        registerOre("doorWood", FFDItems.MANGROVE_DOOR);
        registerOre("trapdoorWood", FFDItems.MANGROVE_TRAPDOOR);
        registerOre("buttonWood", FFDItems.MANGROVE_BUTTON);
        registerOre("pressurePlateWood", FFDItems.MANGROVE_PRESSURE_PLATE);
        registerOre("treeSapling", FFDItems.MANGROVE_PROPAGULE);
        registerOre("treeLeaves", FFDItems.MANGROVE_LEAVES);
        registerOre("logWood", FFDItems.BAMBOO_BLOCK);
        registerOre("logWood", FFDItems.STRIPPED_BAMBOO_BLOCK);
        registerOre("plankWood", FFDItems.BAMBOO_PLANKS);
        registerOre("stairWood", FFDItems.BAMBOO_STAIRS);
        registerOre("slabWood", FFDItems.BAMBOO_SLAB);
        registerOre("fenceWood", FFDItems.BAMBOO_FENCE);
        registerOre("fenceGateWood", FFDItems.BAMBOO_FENCE_GATE);
        registerOre("doorWood", FFDItems.BAMBOO_DOOR);
        registerOre("trapdoorWood", FFDItems.BAMBOO_TRAPDOOR);
        registerOre("buttonWood", FFDItems.BAMBOO_BUTTON);
        registerOre("pressurePlateWood", FFDItems.BAMBOO_PRESSURE_PLATE);
        registerOre("stoneBasalt",FFDItems.BASALT);
        registerOre("stoneBasalt",FFDItems.POLISHED_BASALT);
        registerOre("oreGold",FFDItems.NETHER_GOLD_ORE);
        registerOre("oreNetherGold",FFDItems.NETHER_GOLD_ORE);
        registerOre("oreNetherrackGold",FFDItems.NETHER_GOLD_ORE);
        if (FFDItems.isNetheriteEnabled()) {
            registerOre("ingotNetherite", FFDItems.NETHERITE_INGOT);
            registerOre("scrapNetherite", FFDItems.NETHERITE_SCRAP);
            registerOre("ingotAncientDebris", FFDItems.NETHERITE_SCRAP);
            registerOre("oreAncientDebris", FFDItems.ANCIENT_DEBRIS);
        }
        if (FFDItems.isBambooEnabled()) {
            registerOre("cropBamboo", FFDItems.BAMBOO);
        }
        registerOre("dyeWhite", FFDItems.WHITE_DYE);
        registerOre("dyeBlack", FFDItems.BLACK_DYE);
        registerOre("dyeBlue", FFDItems.BLUE_DYE);
        registerOre("dyeBrown", FFDItems.BROWN_DYE);
        if (FFDItems.isSweetBerryEnabled()) {
            registerOre("seedSweetBerry", FFDItems.SWEET_BERRIES);
            registerOre("cropSweetBerry", FFDItems.SWEET_BERRIES);
            registerOre("cropBerrySweet", FFDItems.SWEET_BERRIES);
            registerOre("processedFruit", FFDItems.SWEET_BERRIES);
            registerOre("listAllfruit", FFDItems.SWEET_BERRIES);
            registerOre("listAllberry", FFDItems.SWEET_BERRIES);
        }
        if (FFDItems.isGlowBerryEnabled()) {
            registerOre("cropGlowBerry", FFDItems.GLOW_BERRIES);
            registerOre("cropGlowberry", FFDItems.GLOW_BERRIES);
            registerOre("listAllfruit", FFDItems.GLOW_BERRIES);
            registerOre("listAllberry", FFDItems.GLOW_BERRIES);
        }
        if (FFDItems.isAzaleaEnabled()) {
            registerOre("listAllflower", FFDItems.FLOWERING_AZALEA);
        }
        if (FFDItems.isSporeBlossomEnabled()) {
            registerOre("listAllflower", FFDItems.SPORE_BLOSSOM);
        }
        if (FFDItems.isKelpEnabled()) {
            registerOre("cropKelp", FFDItems.KELP);
            registerOre("cropSeaweed", FFDItems.KELP);
            registerOre("listAllveggie", FFDItems.KELP);
            registerOre("foodKelp", FFDItems.DRIED_KELP);
            registerOre("foodSeaweed", FFDItems.DRIED_KELP);
            registerOre("listAllveggie", FFDItems.DRIED_KELP);
        }
        if (FFDItems.isSeagrassEnabled()) {
            registerOre("cropSeaweed", FFDItems.SEAGRASS);
        }
        if (FFDItems.isBlueIceEnabled()) {
            registerOre("blockBlueIce", FFDItems.BLUE_ICE);
        }
        if (FFDItems.isStrippedWoodEnabled()) {
            for (net.minecraft.item.Item item : FFDItems.WOOD_ITEMS) {
                registerOre("logWood", item);
            }
            for (net.minecraft.item.Item item : FFDItems.STRIPPED_LOG_ITEMS) {
                registerOre("logWood", item);
            }
            for (net.minecraft.item.Item item : FFDItems.STRIPPED_WOOD_ITEMS) {
                registerOre("logWood", item);
            }
            for (net.minecraft.item.Item item : FFDItems.OVERWORLD_TRAPDOOR_ITEMS) {
                registerOre("trapdoorWood", item);
            }
            for (net.minecraft.item.Item item : FFDItems.OVERWORLD_BUTTON_ITEMS) {
                registerOre("buttonWood", item);
            }
            for (net.minecraft.item.Item item : FFDItems.OVERWORLD_PRESSURE_PLATE_ITEMS) {
                registerOre("pressurePlateWood", item);
            }
        }
        if (FFDItems.isHoneyEnabled()) {
            registerOre("wax", FFDItems.HONEYCOMB);
        }
        if (FFDItems.isCrimsonWoodEnabled()) {
            registerNetherWoodOreDictionary(true);
        }
        if (FFDItems.isWarpedWoodEnabled()) {
            registerNetherWoodOreDictionary(false);
        }
        registerModernOreDictionary();
        registerCustomRawOreDictionary();
        FFDCompat.registerItemAliases();
    }

    public static void addDeepslateItems(List<net.minecraft.item.Item> items) {
        items.add(FFDItems.DEEPSLATE);
        items.add(FFDItems.COBBLED_DEEPSLATE);
        items.add(FFDItems.POLISHED_DEEPSLATE);
        items.add(FFDItems.DEEPSLATE_BRICKS);
        items.add(FFDItems.CRACKED_DEEPSLATE_BRICKS);
        items.add(FFDItems.DEEPSLATE_TILES);
        items.add(FFDItems.CRACKED_DEEPSLATE_TILES);
        items.add(FFDItems.CHISELED_DEEPSLATE);
        items.add(FFDItems.TUFF);
        items.add(FFDItems.INFESTED_DEEPSLATE);
        items.add(FFDItems.COBBLED_DEEPSLATE_STAIRS);
        items.add(FFDItems.POLISHED_DEEPSLATE_STAIRS);
        items.add(FFDItems.DEEPSLATE_BRICK_STAIRS);
        items.add(FFDItems.DEEPSLATE_TILE_STAIRS);
        items.add(FFDItems.COBBLED_DEEPSLATE_SLAB);
        items.add(FFDItems.POLISHED_DEEPSLATE_SLAB);
        items.add(FFDItems.DEEPSLATE_BRICK_SLAB);
        items.add(FFDItems.DEEPSLATE_TILE_SLAB);
        items.add(FFDItems.COBBLED_DEEPSLATE_WALL);
        items.add(FFDItems.POLISHED_DEEPSLATE_WALL);
        items.add(FFDItems.DEEPSLATE_BRICK_WALL);
        items.add(FFDItems.DEEPSLATE_TILE_WALL);
        items.add(FFDItems.DEEPSLATE_COAL_ORE);
        items.add(FFDItems.DEEPSLATE_IRON_ORE);
        items.add(FFDItems.DEEPSLATE_GOLD_ORE);
        items.add(FFDItems.DEEPSLATE_REDSTONE_ORE);
        items.add(FFDItems.DEEPSLATE_LAPIS_ORE);
        items.add(FFDItems.DEEPSLATE_DIAMOND_ORE);
        items.add(FFDItems.DEEPSLATE_EMERALD_ORE);
    }

    public static void registerModernOreDictionary() {
        if (FFDItems.isAmethystEnabled()) {
            registerOre("gemAmethyst", FFDItems.AMETHYST_SHARD);
            registerOre("blockAmethyst", FFDItems.AMETHYST_BLOCK);
            registerOre("blockCalcite", FFDItems.CALCITE);
            registerOre("stoneCalcite", FFDItems.CALCITE);
        }
        if (FFDItems.isDeepslateEnabled()) {
            registerOre("blockDeepslate", FFDItems.DEEPSLATE);
            registerOre("stoneDeepslate", FFDItems.DEEPSLATE);
            registerOre("stone", FFDItems.DEEPSLATE);
            registerOre("cobblestoneDeepslate", FFDItems.COBBLED_DEEPSLATE);
            registerOre("cobblestone", FFDItems.COBBLED_DEEPSLATE);
            registerOre("blockTuff", FFDItems.TUFF);
            registerOre("stoneTuff", FFDItems.TUFF);
            registerOre("stone", FFDItems.TUFF);
            registerOre("oreCoal", FFDItems.DEEPSLATE_COAL_ORE);
            registerOre("oreIron", FFDItems.DEEPSLATE_IRON_ORE);
            registerOre("oreGold", FFDItems.DEEPSLATE_GOLD_ORE);
            registerOre("oreRedstone", FFDItems.DEEPSLATE_REDSTONE_ORE);
            registerOre("oreLapis", FFDItems.DEEPSLATE_LAPIS_ORE);
            registerOre("oreDiamond", FFDItems.DEEPSLATE_DIAMOND_ORE);
            registerOre("oreEmerald", FFDItems.DEEPSLATE_EMERALD_ORE);
        }
        if (FFDItems.isBlackstoneEnabled()) {
            registerOre("blockBlackstone", FFDItems.BLACKSTONE);
            registerOre("stoneBlackstone", FFDItems.BLACKSTONE);
            registerOre("blockPolishedBlackstone", FFDItems.POLISHED_BLACKSTONE);
            registerOre("stonePolishedBlackstone", FFDItems.POLISHED_BLACKSTONE);
            registerOre("blockPolishedBlackstoneBricks", FFDItems.POLISHED_BLACKSTONE_BRICKS);
            registerOre("stonePolishedBlackstoneBricks", FFDItems.POLISHED_BLACKSTONE_BRICKS);
            registerOre("cobblestoneBlackstone", FFDItems.BLACKSTONE);
        }
        if (FFDItems.isRawOreEnabled()) {
            registerRawOreDictionary(false);
        }
        if (FFDItems.isCopperEnabled()) {
            registerOre("oreCopper", FFDItems.COPPER_ORE);
            registerOre("ingotCopper", FFDItems.COPPER_INGOT);
            registerRawOreDictionary(true);
            for (net.minecraft.item.Item item : FFDItems.COPPER_BLOCK_ITEMS) {
                registerOre("blockCopper", item);
            }
            for (net.minecraft.item.Item item : FFDItems.WAXED_COPPER_BLOCK_ITEMS) {
                registerOre("blockCopper", item);
            }
            for (net.minecraft.item.Item item : FFDItems.CUT_COPPER_ITEMS) {
                registerOre("blockCopperCut", item);
            }
            for (net.minecraft.item.Item item : FFDItems.WAXED_CUT_COPPER_ITEMS) {
                registerOre("blockCopperCut", item);
            }
            if (FFDItems.isDeepslateEnabled()) {
                registerOre("oreCopper", FFDItems.DEEPSLATE_COPPER_ORE);
            }
        }
    }

    public static void registerNetherWoodOreDictionary(boolean crimson) {
        net.minecraft.item.Item stem = crimson ? FFDItems.CRIMSON_STEM : FFDItems.WARPED_STEM;
        net.minecraft.item.Item strippedStem = crimson ? FFDItems.STRIPPED_CRIMSON_STEM
                : FFDItems.STRIPPED_WARPED_STEM;
        net.minecraft.item.Item hyphae = crimson ? FFDItems.CRIMSON_HYPHAE : FFDItems.WARPED_HYPHAE;
        net.minecraft.item.Item strippedHyphae = crimson ? FFDItems.STRIPPED_CRIMSON_HYPHAE
                : FFDItems.STRIPPED_WARPED_HYPHAE;
        registerOre("logWood", stem);
        registerOre("logWood", strippedStem);
        registerOre("logWood", hyphae);
        registerOre("logWood", strippedHyphae);
        registerOre("plankWood", crimson ? FFDItems.CRIMSON_PLANKS : FFDItems.WARPED_PLANKS);
        registerOre("stairWood", crimson ? FFDItems.CRIMSON_STAIRS : FFDItems.WARPED_STAIRS);
        registerOre("slabWood", crimson ? FFDItems.CRIMSON_SLAB : FFDItems.WARPED_SLAB);
        registerOre("fenceWood", crimson ? FFDItems.CRIMSON_FENCE : FFDItems.WARPED_FENCE);
        registerOre("fenceGateWood",
                crimson ? FFDItems.CRIMSON_FENCE_GATE : FFDItems.WARPED_FENCE_GATE);
        registerOre("doorWood", crimson ? FFDItems.CRIMSON_DOOR : FFDItems.WARPED_DOOR);
        registerOre("trapdoorWood",
                crimson ? FFDItems.CRIMSON_TRAPDOOR : FFDItems.WARPED_TRAPDOOR);
        registerOre("buttonWood", crimson ? FFDItems.CRIMSON_BUTTON : FFDItems.WARPED_BUTTON);
        registerOre("pressurePlateWood",
                crimson ? FFDItems.CRIMSON_PRESSURE_PLATE : FFDItems.WARPED_PRESSURE_PLATE);
    }

    public static void registerOre(String name, net.minecraft.item.Item local) {
        ItemStack stack = FFDItems.effectiveStack(local);
        if (!stack.isEmpty()) {
            OreDictionary.registerOre(name, stack);
        }
    }

    @SubscribeEvent
    public static void registerSounds(RegistryEvent.Register<SoundEvent> event) {
        event.getRegistry().registerAll(FFDSounds.all());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void registerWorkstationDefaults(RegistryEvent.Register<IRecipe> event) {
        FFDCompat.registerLootEnchantmentAliases();
        FFDWorkstationDefaults.register();
    }

    public static void addHangingSignRecipes(List<IRecipe> recipes) {
        ItemStack chain = FFDItems.effectiveStack(FFDItems.IRON_CHAIN);
        if (chain.isEmpty()) return;
        ResourceLocation group = new ResourceLocation(FarmerFutureDelight.MODID, "wooden_hanging_sign");
        for (int index = 0; index < FFDItems.HANGING_SIGNS.length; index++) {
            Item sign = FFDItems.HANGING_SIGNS[index];
            Item log;
            switch (FFDBlocks.HANGING_SIGN_NAMES[index]) {
                case "crimson": log = FFDItems.STRIPPED_CRIMSON_STEM; break;
                case "warped": log = FFDItems.STRIPPED_WARPED_STEM; break;
                case "mangrove": log = FFDItems.STRIPPED_MANGROVE_LOG; break;
                case "cherry": log = FFDItems.STRIPPED_CHERRY_LOG; break;
                case "pale_oak": log = FFDItems.STRIPPED_PALE_OAK_LOG; break;
                case "poplar": log = FFDItems.STRIPPED_POPLAR_LOG; break;
                case "bamboo": log = FFDItems.STRIPPED_BAMBOO_BLOCK; break;
                default: log = FFDItems.STRIPPED_LOG_ITEMS[index]; break;
            }
            ItemStack stripped = FFDItems.effectiveStack(log);
            if (stripped.isEmpty()) continue;
            recipes.add(new ShapedOreRecipe(group, new ItemStack(sign, 6), "C C", "LLL", "LLL",
                    'C', chain, 'L', stripped).setRegistryName(sign.getRegistryName()));
        }
    }

    @SubscribeEvent
    public static void registerRecipes(RegistryEvent.Register<IRecipe> event) {
        FFDCompat.registerHoneycombCompatibility();
        FFDCompat.registerGlowInkCompatibility();
        List<IRecipe> recipes = new ArrayList<>();
        if (FFDItems.isItemRegistered(FFDItems.DECORATED_POT)) recipes.add(new RecipeDecoratedPot());
        recipes.add(new ShapedOreRecipe(null, new ItemStack(Items.LEAD, 2), "SS ", "SS ", "  S",
                'S', Items.STRING).setRegistryName(Items.LEAD.getRegistryName()));
        FFDCampingContent.addRecipes(recipes);
        FFDCopperDecor.addRecipes(recipes);
        FFDCopperEquipment.registerSmelting();
        if (FFDConfig.modernSaddleCrafting) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(Items.SADDLE), " L ", "LIL",
                    'L', Items.LEATHER, 'I', Items.IRON_INGOT).setRegistryName(FarmerFutureDelight.MODID, "saddle"));
        }
        if (FFDConfig.bundleMode != FFDConfig.FeatureMode.DISABLED) {
            for (int dyeIndex = 0; dyeIndex < FFDEnumValues.DYE_COUNT; dyeIndex++) {
                recipes.add(new RecipeBundleDyeing(FFDEnumValues.dyeColor(dyeIndex)));
            }
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.BUNDLE), "S", "L",
                    'S', Items.STRING, 'L', Items.LEATHER).setRegistryName(FFDItems.BUNDLE.getRegistryName()));
        }
        FFDArmorTrims.addCopyRecipes(recipes);
        recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.CHISELED_BOOKSHELF),
                "PPP", "SSS", "PPP", 'P', "plankWood", 'S', "slabWood")
                .setRegistryName(FFDItems.CHISELED_BOOKSHELF.getRegistryName()));
        addHangingSignRecipes(recipes);
        recipes.add(new ShapelessOreRecipe(null, new ItemStack(Items.DYE, 1, EnumDyeColor.ORANGE.getDyeDamage()),
                FFDItems.TORCHFLOWER).setRegistryName(FarmerFutureDelight.MODID, "orange_dye_from_torchflower"));
        recipes.add(new ShapelessOreRecipe(null, new ItemStack(Items.DYE, 2, EnumDyeColor.CYAN.getDyeDamage()),
                FFDItems.PITCHER_PLANT).setRegistryName(FarmerFutureDelight.MODID, "cyan_dye_from_pitcher_plant"));
        ItemStack warpedFungus = FFDItems.effectiveStack(FFDItems.WARPED_FUNGUS);
        if (FFDItems.isItemRegistered(FFDItems.WARPED_FUNGUS_ON_A_STICK) && !warpedFungus.isEmpty()) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.WARPED_FUNGUS_ON_A_STICK),
                    "# ", " X", '#', new ItemStack(Items.FISHING_ROD, 1, net.minecraftforge.oredict.OreDictionary.WILDCARD_VALUE), 'X', warpedFungus)
                    .setRegistryName(FarmerFutureDelight.MODID, "warped_fungus_on_a_stick"));
        }
        recipes.add(new ShapedOreRecipe(null, new ItemStack(Items.NAME_TAG),
                " X", "# ", '#', Items.PAPER, 'X', new FFDMetalNuggetIngredient())
                .setRegistryName(FarmerFutureDelight.MODID, "name_tag"));
        ItemStack goldenDandelion = FFDItems.effectiveStack(FFDItems.GOLDEN_DANDELION);
        if (!goldenDandelion.isEmpty()) {
            recipes.add(new ShapedOreRecipe(null, goldenDandelion,
                    "###", "#I#", "###", '#', "nuggetGold", 'I', Blocks.YELLOW_FLOWER)
                    .setRegistryName(FarmerFutureDelight.MODID, "golden_dandelion"));
            recipes.add(new ShapelessOreRecipe(null, new ItemStack(Items.DYE, 1, 11), goldenDandelion)
                    .setRegistryName(FarmerFutureDelight.MODID, "yellow_dye_from_golden_dandelion"));
        }
        if (FFDItems.isNetheriteEnabled()
                && FFDItems.isItemRegistered(FFDItems.NETHERITE_INGOT)
                && FFDItems.isItemRegistered(FFDItems.NETHERITE_SCRAP)
                && FFDItems.isItemRegistered(FFDItems.ANCIENT_DEBRIS)) {
            ResourceLocation netheriteGroup = new ResourceLocation(
                    FarmerFutureDelight.MODID, "netherite");
            recipes.add(new ShapelessOreRecipe(netheriteGroup,
                    new ItemStack(FFDItems.NETHERITE_INGOT),
                    new ItemStack(FFDItems.NETHERITE_SCRAP),
                    new ItemStack(FFDItems.NETHERITE_SCRAP),
                    new ItemStack(FFDItems.NETHERITE_SCRAP),
                    new ItemStack(FFDItems.NETHERITE_SCRAP),
                    new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.GOLD_INGOT),
                    new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.GOLD_INGOT))
                    .setRegistryName(FarmerFutureDelight.MODID, "netherite_ingot"));
            recipes.add(new ShapedOreRecipe(netheriteGroup,
                    new ItemStack(FFDItems.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 2),
                    "#S#", "#C#", "###", '#', Items.DIAMOND,
                    'S', FFDItems.NETHERITE_UPGRADE_SMITHING_TEMPLATE,
                    'C', Blocks.NETHERRACK)
                    .setRegistryName(FarmerFutureDelight.MODID,
                            "netherite_upgrade_smithing_template"));
            net.minecraftforge.fml.common.registry.GameRegistry.addSmelting(
                    FFDItems.ANCIENT_DEBRIS, new ItemStack(FFDItems.NETHERITE_SCRAP), 2.0F);
            if (FFDItems.isItemRegistered(FFDItems.NETHERITE_BLOCK)) {
                recipes.add(new ShapedOreRecipe(netheriteGroup,
                        new ItemStack(FFDItems.NETHERITE_BLOCK),
                        "###", "###", "###", '#', "ingotNetherite")
                        .setRegistryName(FarmerFutureDelight.MODID, "netherite_block"));
                recipes.add(new ShapelessOreRecipe(netheriteGroup,
                        new ItemStack(FFDItems.NETHERITE_INGOT, 9), FFDItems.NETHERITE_BLOCK)
                        .setRegistryName(FarmerFutureDelight.MODID,
                                "netherite_ingot_from_netherite_block"));
            }
        }
        ItemStack bamboo = FFDItems.effectiveStack(FFDItems.BAMBOO);
        if (!bamboo.isEmpty() && FFDItems.isItemRegistered(FFDItems.SCAFFOLDING)) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.SCAFFOLDING, 6),
                    "BSB", "B B", "B B", 'B', bamboo, 'S', Items.STRING)
                    .setRegistryName(FarmerFutureDelight.MODID, "scaffolding"));
        }
        if (!bamboo.isEmpty()) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(Items.STICK), "B", "B", 'B', bamboo)
                    .setRegistryName(FarmerFutureDelight.MODID, "stick_from_bamboo"));
        }
        if (FFDItems.isMossEnabled()) {
            ResourceLocation mossGroup = new ResourceLocation(FarmerFutureDelight.MODID, "moss");
            ItemStack moss = FFDItems.effectiveStack(FFDItems.MOSS_BLOCK);
            if (!moss.isEmpty() && FFDItems.isItemRegistered(FFDItems.MOSS_CARPET)) {
                recipes.add(new ShapedOreRecipe(mossGroup,
                        new ItemStack(FFDItems.MOSS_CARPET, 3), "##", '#', moss)
                        .setRegistryName(FarmerFutureDelight.MODID, "moss_carpet"));
            }
            if (!moss.isEmpty()) {
                recipes.add(new ShapelessOreRecipe(mossGroup,
                        new ItemStack(net.minecraft.init.Blocks.MOSSY_COBBLESTONE),
                        net.minecraft.init.Blocks.COBBLESTONE, moss)
                        .setRegistryName(FarmerFutureDelight.MODID, "mossy_cobblestone"));
                recipes.add(new ShapelessOreRecipe(mossGroup,
                        new ItemStack(net.minecraft.init.Blocks.STONEBRICK, 1, 1),
                        new ItemStack(net.minecraft.init.Blocks.STONEBRICK), moss)
                        .setRegistryName(FarmerFutureDelight.MODID, "mossy_stone_bricks"));
            }
        }
        if (FFDItems.isAmethystEnabled()) {
            ResourceLocation amethystGroup = new ResourceLocation(FarmerFutureDelight.MODID, "amethyst");
            if (FFDItems.isItemRegistered(FFDItems.AMETHYST_BLOCK)) {
                recipes.add(new ShapedOreRecipe(amethystGroup,
                        new ItemStack(FFDItems.AMETHYST_BLOCK), "##", "##", '#', "gemAmethyst")
                        .setRegistryName(FarmerFutureDelight.MODID, "amethyst_block"));
            }
            if (FFDItems.isItemRegistered(FFDItems.TINTED_GLASS)) {
                recipes.add(new ShapedOreRecipe(amethystGroup,
                        new ItemStack(FFDItems.TINTED_GLASS, 2),
                        " S ", "SGS", " S ", 'S', "gemAmethyst",
                        'G', net.minecraft.init.Blocks.GLASS)
                        .setRegistryName(FarmerFutureDelight.MODID, "tinted_glass"));
            }
        }
        if (FFDItems.isDripstoneEnabled()) {
            ResourceLocation dripstoneGroup =
                    new ResourceLocation(FarmerFutureDelight.MODID, "dripstone");
            ItemStack pointed = FFDItems.effectiveStack(FFDItems.POINTED_DRIPSTONE);
            if (FFDItems.isItemRegistered(FFDItems.DRIPSTONE_BLOCK) && !pointed.isEmpty()) {
                recipes.add(new ShapedOreRecipe(dripstoneGroup,
                        new ItemStack(FFDItems.DRIPSTONE_BLOCK),
                        "##", "##", '#', pointed)
                        .setRegistryName(FarmerFutureDelight.MODID, "dripstone_block"));
            }
        }
        if (FFDItems.isItemRegistered(FFDItems.IRON_CHAIN)) {
            ResourceLocation chainGroup =
                    new ResourceLocation(FarmerFutureDelight.MODID, "iron_chain");
            recipes.add(new ShapedOreRecipe(chainGroup, new ItemStack(FFDItems.IRON_CHAIN),
                    "N", "I", "N", 'N', Items.IRON_NUGGET, 'I', Items.IRON_INGOT)
                    .setRegistryName(FarmerFutureDelight.MODID, "iron_chain"));
        }
        if (FFDItems.isItemRegistered(FFDItems.LANTERN)) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.LANTERN),
                    "NNN", "NTN", "NNN", 'N', "nuggetIron", 'T', net.minecraft.init.Blocks.TORCH)
                    .setRegistryName(FarmerFutureDelight.MODID, "lantern"));
        }
        if (FFDItems.isCandleEnabled()) {
            addCandleRecipes(recipes);
        }
        if (FFDItems.isItemRegistered(FFDItems.BARREL)) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.BARREL),
                    "PSP", "P P", "PSP", 'P', "plankWood", 'S', "slabWood")
                    .setRegistryName(FarmerFutureDelight.MODID, "barrel"));
        }
        if (FFDItems.isItemRegistered(FFDItems.COMPOSTER)) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.COMPOSTER),
                    "S S", "S S", "SSS", 'S', "slabWood")
                    .setRegistryName(FarmerFutureDelight.MODID, "composter"));
        }
        if (FFDItems.isItemRegistered(FFDItems.CAMPFIRE)) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.CAMPFIRE),
                    " S ", "SCS", "LLL", 'S', "stickWood", 'L', "logWood",
                    'C', Ingredient.fromStacks(new ItemStack(Items.COAL, 1, 0),
                    new ItemStack(Items.COAL, 1, 1)))
                    .setRegistryName(FarmerFutureDelight.MODID, "campfire"));
        }
        List<ItemStack> soulBases = new ArrayList<>();
        soulBases.add(new ItemStack(Blocks.SOUL_SAND));
        ItemStack soulSoil = FFDItems.effectiveStack(FFDItems.SOUL_SOIL);
        if (!soulSoil.isEmpty()) soulBases.add(soulSoil);
        Ingredient soulBase = Ingredient.fromStacks(soulBases.toArray(new ItemStack[0]));
        if (FFDItems.isItemRegistered(FFDItems.SOUL_TORCH)) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.SOUL_TORCH, 4),
                    "C", "S", "B", 'C', Ingredient.fromStacks(new ItemStack(Items.COAL, 1, 0),
                    new ItemStack(Items.COAL, 1, 1)), 'S', "stickWood", 'B', soulBase)
                    .setRegistryName(FarmerFutureDelight.MODID, "soul_torch"));
        }
        ItemStack soulTorch = FFDItems.effectiveStack(FFDItems.SOUL_TORCH);
        if (FFDItems.isItemRegistered(FFDItems.SOUL_LANTERN) && !soulTorch.isEmpty()) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.SOUL_LANTERN),
                    "NNN", "NTN", "NNN", 'N', "nuggetIron", 'T', soulTorch)
                    .setRegistryName(FarmerFutureDelight.MODID, "soul_lantern"));
        }
        if (FFDItems.isItemRegistered(FFDItems.SOUL_CAMPFIRE)) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.SOUL_CAMPFIRE),
                    " S ", "SBS", "LLL", 'S', "stickWood", 'L', "logWood", 'B', soulBase)
                    .setRegistryName(FarmerFutureDelight.MODID, "soul_campfire"));
        }
        if (FFDItems.isItemRegistered(FFDItems.SMOKER)) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.SMOKER),
                    " L ", "LFL", " L ", 'L', "logWood", 'F', net.minecraft.init.Blocks.FURNACE)
                    .setRegistryName(FarmerFutureDelight.MODID, "smoker"));
        }
        ItemStack smoothStone = FFDModernItemLookup.resolve("minecraft:smooth_stone");
        if (FFDItems.isItemRegistered(FFDItems.BLAST_FURNACE) && !smoothStone.isEmpty()) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.BLAST_FURNACE),
                    "III", "IFI", "SSS", 'I', "ingotIron", 'F', net.minecraft.init.Blocks.FURNACE,
                    'S', smoothStone).setRegistryName(FarmerFutureDelight.MODID, "blast_furnace"));
        }
        if (FFDItems.isItemRegistered(FFDItems.STONECUTTER)) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.STONECUTTER),
                    " I ", "SSS", 'I', Items.IRON_INGOT,
                    'S', new ItemStack(Blocks.STONE, 1, 0))
                    .setRegistryName(FarmerFutureDelight.MODID, "stonecutter"));
        }
        if (FFDItems.isItemRegistered(FFDItems.GRINDSTONE)) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.GRINDSTONE),
                    "xbx", "a a", 'x', "stickWood",
                    'a', "plankWood", 'b', new ItemStack(
                    net.minecraft.init.Blocks.STONE_SLAB, 1, 0))
                    .setRegistryName(FarmerFutureDelight.MODID, "grindstone"));
        }
        if (FFDItems.isItemRegistered(FFDItems.CARTOGRAPHY_TABLE)) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.CARTOGRAPHY_TABLE),
                    "xx", "aa", "aa", 'x', Items.PAPER, 'a', "plankWood")
                    .setRegistryName(FarmerFutureDelight.MODID, "cartography_table"));
        }
        if (FFDItems.isItemRegistered(FFDItems.LOOM)) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.LOOM),
                    "SS", "PP", 'S', Items.STRING, 'P', "plankWood")
                    .setRegistryName(FarmerFutureDelight.MODID, "loom"));
        }
        if (FFDItems.isItemRegistered(FFDItems.LECTERN)) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.LECTERN),
                    "SSS", " B ", " S ", 'S', "slabWood", 'B', Blocks.BOOKSHELF)
                    .setRegistryName(FarmerFutureDelight.MODID, "lectern"));
        }
        if (FFDItems.isItemRegistered(FFDItems.FLETCHING_TABLE)) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.FLETCHING_TABLE),
                    "FF", "PP", "PP", 'F', Items.FLINT, 'P', "plankWood")
                    .setRegistryName(FarmerFutureDelight.MODID, "fletching_table"));
        }
        if (FFDItems.isItemRegistered(FFDItems.SMITHING_TABLE)) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.SMITHING_TABLE),
                    "II", "PP", "PP", 'I', Items.IRON_INGOT, 'P', "plankWood")
                    .setRegistryName(FarmerFutureDelight.MODID, "smithing_table"));
        }
        addBannerPatternRecipe(recipes, FFDItems.FLOWER_BANNER_PATTERN,
                "flower_banner_pattern", new ItemStack(net.minecraft.init.Blocks.RED_FLOWER,
                        1, net.minecraft.block.BlockFlower.EnumFlowerType.OXEYE_DAISY.getMeta()));
        addBannerPatternRecipe(recipes, FFDItems.CREEPER_BANNER_PATTERN,
                "creeper_banner_pattern", new ItemStack(Items.SKULL, 1, 4));
        addBannerPatternRecipe(recipes, FFDItems.SKULL_BANNER_PATTERN,
                "skull_banner_pattern", new ItemStack(Items.SKULL, 1, 1));
        addBannerPatternRecipe(recipes, FFDItems.MOJANG_BANNER_PATTERN,
                "mojang_banner_pattern", new ItemStack(Items.GOLDEN_APPLE, 1, 1));
        addBannerPatternRecipe(recipes, FFDItems.FIELD_MASONED_BANNER_PATTERN,
                "field_masoned_banner_pattern", new ItemStack(Blocks.BRICK_BLOCK));
        addBannerPatternRecipe(recipes, FFDItems.BORDURE_INDENTED_BANNER_PATTERN,
                "bordure_indented_banner_pattern", new ItemStack(Blocks.VINE));
        addDyeRecipes(recipes);
        addSuspiciousStewRecipes(recipes);
        if (FFDItems.isItemRegistered(FFDItems.GLOW_ITEM_FRAME)
                && FFDCompat.hasCompatibleGlowInkSac()) {
            ResourceLocation frameGroup = new ResourceLocation(
                    FarmerFutureDelight.MODID, "glow_item_frame");
            recipes.add(new ShapelessOreRecipe(frameGroup,
                    new ItemStack(FFDItems.GLOW_ITEM_FRAME), Items.ITEM_FRAME,
                    FFDCompat.GLOW_INK_SAC_ORE_DICTIONARY)
                    .setRegistryName(FarmerFutureDelight.MODID, "glow_item_frame"));
        }
        if (FFDItems.isBlackstoneEnabled()) {
            addBlackstoneRecipes(recipes);
            addBlackstoneVanillaRecipes(recipes);
        }
        if (FFDConfig.basaltMode != FFDConfig.FeatureMode.DISABLED) {
            addTwoByTwoRecipe(recipes,new ResourceLocation(FarmerFutureDelight.MODID,"basalt"),"polished_basalt",FFDItems.BASALT,FFDItems.POLISHED_BASALT);
        }
        if (FFDItems.isQuartzBricksEnabled()) {
            addQuartzBricksRecipes(recipes);
        }
        addMudRecipes(recipes);
        addCherryRecipes(recipes);
        recipes.add(new ShapedOreRecipe(new ResourceLocation(FarmerFutureDelight.MODID, "pale_moss_carpet"),
                new ItemStack(FFDItems.PALE_MOSS_CARPET, 3), "##", '#', FFDItems.PALE_MOSS_BLOCK)
                .setRegistryName(FarmerFutureDelight.MODID, "pale_moss_carpet"));
        recipes.add(new ShapelessOreRecipe(null, new ItemStack(Items.DYE, 1, 14), FFDItems.OPEN_EYEBLOSSOM)
                .setRegistryName(FarmerFutureDelight.MODID, "orange_dye_from_open_eyeblossom"));
        recipes.add(new ShapelessOreRecipe(null, new ItemStack(Items.DYE, 1, 8), FFDItems.CLOSED_EYEBLOSSOM)
                .setRegistryName(FarmerFutureDelight.MODID, "gray_dye_from_closed_eyeblossom"));
        addSurfaceWoodRecipes(recipes, "pale_oak", FFDItems.PALE_OAK_PLANKS, FFDItems.PALE_OAK_LOG, FFDItems.PALE_OAK_WOOD,
                FFDItems.STRIPPED_PALE_OAK_LOG, FFDItems.STRIPPED_PALE_OAK_WOOD, FFDItems.PALE_OAK_SIGN,
                FFDItems.PALE_OAK_STAIRS, FFDItems.PALE_OAK_SLAB, FFDItems.PALE_OAK_FENCE,
                FFDItems.PALE_OAK_FENCE_GATE, FFDItems.PALE_OAK_DOOR, FFDItems.PALE_OAK_TRAPDOOR,
                FFDItems.PALE_OAK_BUTTON, FFDItems.PALE_OAK_PRESSURE_PLATE);
        recipes.add(new ShapelessOreRecipe(null, new ItemStack(Items.DYE, 1, EnumDyeColor.YELLOW.getDyeDamage()),
                FFDItems.WILDFLOWERS).setRegistryName(FarmerFutureDelight.MODID, "yellow_dye_from_wildflowers"));
        recipes.add(new ShapelessOreRecipe(null, new ItemStack(Items.DYE, 1, EnumDyeColor.PINK.getDyeDamage()),
                FFDItems.CACTUS_FLOWER).setRegistryName(FarmerFutureDelight.MODID, "pink_dye_from_cactus_flower"));
        addSurfaceWoodRecipes(recipes, "poplar", FFDItems.POPLAR_PLANKS, FFDItems.POPLAR_LOG, FFDItems.POPLAR_WOOD,
                FFDItems.STRIPPED_POPLAR_LOG, FFDItems.STRIPPED_POPLAR_WOOD, FFDItems.POPLAR_SIGN,
                FFDItems.POPLAR_STAIRS, FFDItems.POPLAR_SLAB, FFDItems.POPLAR_FENCE,
                FFDItems.POPLAR_FENCE_GATE, FFDItems.POPLAR_DOOR, FFDItems.POPLAR_TRAPDOOR,
                FFDItems.POPLAR_BUTTON, FFDItems.POPLAR_PRESSURE_PLATE);
        if (FFDItems.isItemRegistered(FFDItems.SHELF_MUSHROOM)) {
            recipes.add(new ShapelessOreRecipe(new ResourceLocation("minecraft", "rabbit_stew"),
                    new ItemStack(Items.RABBIT_STEW), Items.BAKED_POTATO, Items.COOKED_RABBIT,
                    Items.BOWL, Items.CARROT, FFDItems.SHELF_MUSHROOM)
                    .setRegistryName(FarmerFutureDelight.MODID, "rabbit_stew_from_shelf_mushroom"));
        }
        addMangroveRecipes(recipes);
        addBambooWoodRecipes(recipes);
        addBoatRecipes(recipes);
        if (FFDItems.isItemRegistered(FFDItems.CHISELED_NETHER_BRICKS)) {
            recipes.add(new ShapedOreRecipe(new ResourceLocation(FarmerFutureDelight.MODID, "nether_bricks"),
                    new ItemStack(FFDItems.CHISELED_NETHER_BRICKS), "#", "#",
                    '#', new ItemStack(Blocks.STONE_SLAB, 1, 6))
                    .setRegistryName(FarmerFutureDelight.MODID, "chiseled_nether_bricks"));
        }
        if (FFDItems.isItemRegistered(FFDItems.TARGET)) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.TARGET), " R ", "RHR", " R ",
                    'R', "dustRedstone", 'H', Blocks.HAY_BLOCK).setRegistryName(FarmerFutureDelight.MODID, "target"));
        }
        if (FFDItems.isItemRegistered(FFDItems.LODESTONE)) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.LODESTONE), "SSS", "SIS", "SSS",
                    'S', new ItemStack(Blocks.STONEBRICK, 1, 3), 'I', "ingotIron")
                    .setRegistryName(FarmerFutureDelight.MODID, "lodestone"));
        }
        ItemStack cryingObsidian = FFDItems.effectiveStack(FFDItems.CRYING_OBSIDIAN);
        if (FFDItems.isItemRegistered(FFDItems.RESPAWN_ANCHOR) && !cryingObsidian.isEmpty()) {
            recipes.add(new ShapedOreRecipe(null, new ItemStack(FFDItems.RESPAWN_ANCHOR), "OOO", "GGG", "OOO",
                    'O', cryingObsidian, 'G', Blocks.GLOWSTONE).setRegistryName(FarmerFutureDelight.MODID, "respawn_anchor"));
        }
        if (FFDItems.isDeepslateEnabled()) {
            addDeepslateRecipes(recipes);
        }
        if (FFDItems.isRawOreEnabled()) {
            addRawMaterialRecipes(recipes, false);
        }
        if (FFDItems.isCopperEnabled()) {
            addRawMaterialRecipes(recipes, true);
            addCopperRecipes(recipes);
        }
        addCustomRawMaterialRecipes(recipes);
        if (FFDItems.isKelpEnabled()) {
            ResourceLocation kelpGroup = new ResourceLocation(FarmerFutureDelight.MODID, "kelp");
            ItemStack dried = FFDItems.effectiveStack(FFDItems.DRIED_KELP);
            ItemStack driedBlock = FFDItems.effectiveStack(FFDItems.DRIED_KELP_BLOCK);
            if (FFDItems.isItemRegistered(FFDItems.DRIED_KELP_BLOCK) && !dried.isEmpty()) {
                recipes.add(new ShapedOreRecipe(kelpGroup,
                        new ItemStack(FFDItems.DRIED_KELP_BLOCK),
                        "###", "###", "###", '#', dried)
                        .setRegistryName(FarmerFutureDelight.MODID, "dried_kelp_block"));
            }
            if (FFDItems.isItemRegistered(FFDItems.DRIED_KELP) && !driedBlock.isEmpty()) {
                recipes.add(new ShapelessOreRecipe(kelpGroup,
                        new ItemStack(FFDItems.DRIED_KELP, 9), driedBlock)
                        .setRegistryName(FarmerFutureDelight.MODID, "dried_kelp"));
            }
        }
        addAquaticDecorRecipes(recipes);
        if (FFDItems.isHoneyEnabled()) {
            ResourceLocation honeyGroup = new ResourceLocation(FarmerFutureDelight.MODID, "honey");
            ItemStack bottle = FFDItems.effectiveStack(FFDItems.HONEY_BOTTLE);
            ItemStack honeyBlock = FFDItems.effectiveStack(FFDItems.HONEY_BLOCK);
            ItemStack honeycomb = FFDItems.effectiveStack(FFDItems.HONEYCOMB);
            if (FFDItems.isItemRegistered(FFDItems.HONEY_BLOCK) && !bottle.isEmpty()) {
                recipes.add(new ShapedOreRecipe(honeyGroup, new ItemStack(FFDItems.HONEY_BLOCK),
                        "##", "##", '#', bottle)
                        .setRegistryName(FarmerFutureDelight.MODID, "honey_block"));
            }
            if (FFDItems.isItemRegistered(FFDItems.HONEY_BOTTLE) && !honeyBlock.isEmpty()) {
                recipes.add(new ShapelessOreRecipe(honeyGroup,
                        new ItemStack(FFDItems.HONEY_BOTTLE, 4), honeyBlock,
                        Items.GLASS_BOTTLE, Items.GLASS_BOTTLE,
                        Items.GLASS_BOTTLE, Items.GLASS_BOTTLE)
                        .setRegistryName(FarmerFutureDelight.MODID, "honey_bottles"));
            }
            if (FFDItems.isItemRegistered(FFDItems.HONEYCOMB_BLOCK) && !honeycomb.isEmpty()) {
                recipes.add(new ShapedOreRecipe(honeyGroup,
                        new ItemStack(FFDItems.HONEYCOMB_BLOCK),
                        "##", "##", '#', honeycomb)
                        .setRegistryName(FarmerFutureDelight.MODID, "honeycomb_block"));
            }
            if (!bottle.isEmpty()) {
                recipes.add(new ShapelessOreRecipe(honeyGroup, new ItemStack(Items.SUGAR, 3),
                        bottle).setRegistryName(FarmerFutureDelight.MODID,
                        "sugar_from_honey_bottle"));
            }
            if (FFDItems.isItemRegistered(FFDItems.BEEHIVE) && !honeycomb.isEmpty()) {
                recipes.add(new ShapedOreRecipe(honeyGroup, new ItemStack(FFDItems.BEEHIVE),
                        "PPP", "HHH", "PPP", 'P', "plankWood", 'H', honeycomb)
                        .setRegistryName(FarmerFutureDelight.MODID, "beehive"));
            }
        }
        if (FFDItems.isItemRegistered(FFDItems.TURTLE_HELMET)) {
            ResourceLocation turtleGroup = new ResourceLocation(FarmerFutureDelight.MODID, "turtle_helmet");
            ItemStack scute = FFDItems.effectiveStack(FFDItems.TURTLE_SCUTE);
            if (!scute.isEmpty()) {
                recipes.add(new ShapedOreRecipe(turtleGroup,
                        new ItemStack(FFDItems.TURTLE_HELMET),
                        "XXX", "X X", 'X', scute)
                        .setRegistryName(FarmerFutureDelight.MODID, "turtle_helmet"));
            }
        }
        if (FFDItems.isCrimsonWoodEnabled()) {
            addNetherWoodRecipes(recipes, "crimson", FFDItems.CRIMSON_STEM,
                    FFDItems.STRIPPED_CRIMSON_STEM, FFDItems.CRIMSON_HYPHAE,
                    FFDItems.STRIPPED_CRIMSON_HYPHAE, FFDItems.CRIMSON_PLANKS,
                    FFDItems.CRIMSON_STAIRS, FFDItems.CRIMSON_SLAB, FFDItems.CRIMSON_FENCE,
                    FFDItems.CRIMSON_FENCE_GATE, FFDItems.CRIMSON_DOOR, FFDItems.CRIMSON_TRAPDOOR,
                    FFDItems.CRIMSON_BUTTON, FFDItems.CRIMSON_PRESSURE_PLATE);
        }
        if (FFDItems.isWarpedWoodEnabled()) {
            addNetherWoodRecipes(recipes, "warped", FFDItems.WARPED_STEM,
                    FFDItems.STRIPPED_WARPED_STEM, FFDItems.WARPED_HYPHAE,
                    FFDItems.STRIPPED_WARPED_HYPHAE, FFDItems.WARPED_PLANKS,
                    FFDItems.WARPED_STAIRS, FFDItems.WARPED_SLAB, FFDItems.WARPED_FENCE,
                    FFDItems.WARPED_FENCE_GATE, FFDItems.WARPED_DOOR, FFDItems.WARPED_TRAPDOOR,
                    FFDItems.WARPED_BUTTON, FFDItems.WARPED_PRESSURE_PLATE);
        }
        FFDStoneDecor.addRecipes(recipes);
        if (FFDItems.isItemRegistered(FFDItems.WOLF_ARMOR)) {
            recipes.add(new FFDRecipeArmorDyes(FFDItems.WOLF_ARMOR)
                .setRegistryName(FarmerFutureDelight.MODID, "wolf_armor_dyed"));
        }
        if (FFDItems.isItemRegistered(FFDItems.LEATHER_HORSE_ARMOR)) {
            recipes.add(new ShapedOreRecipe(new ResourceLocation(FarmerFutureDelight.MODID, "leather_horse_armor"),
                    new ItemStack(FFDItems.LEATHER_HORSE_ARMOR),
                    "X X", "XXX", "X X", 'X', "leather")
                    .setRegistryName(FarmerFutureDelight.MODID, "leather_horse_armor"));
            recipes.add(new FFDRecipeArmorDyes(true)
                    .setRegistryName(FarmerFutureDelight.MODID, "leather_horse_armor_dyed"));
        }
        if (!recipes.isEmpty()) {
            recipes.removeIf(recipe -> {
                ItemStack output = recipe.getRecipeOutput();
                return !output.isEmpty() && !FFDItems.isItemRegistered(output.getItem());
            });
            event.getRegistry().registerAll(recipes.toArray(new IRecipe[0]));
        }
    }

    public static void addBannerPatternRecipe(List<IRecipe> recipes, net.minecraft.item.Item output,
                                              String name, ItemStack ingredient) {
        if (FFDItems.isItemRegistered(output)) {
            recipes.add(new ShapelessOreRecipe(null, new ItemStack(output), Items.PAPER, ingredient)
                    .setRegistryName(FarmerFutureDelight.MODID, name));
        }
    }

    public static void addSuspiciousStewRecipes(List<IRecipe> recipes) {
        if (!FFDItems.isItemRegistered(FFDItems.SUSPICIOUS_STEW)) {
            return;
        }
        net.minecraft.item.ItemStack mushrooms = new net.minecraft.item.ItemStack(net.minecraft.init.Blocks.BROWN_MUSHROOM);
        Ingredient mushroom = Ingredient.fromStacks(mushrooms,
                new net.minecraft.item.ItemStack(net.minecraft.init.Blocks.RED_MUSHROOM));
        for (FFDSuspiciousStewIngredients.Rule rule : FFDSuspiciousStewIngredients.getRules()) {
            net.minecraft.potion.PotionEffect effect = rule.createEffect();
            ItemStack stew = ((xy177.farmersfuturedelight.common.item.ItemSuspiciousStew)
                    FFDItems.SUSPICIOUS_STEW).createStack(effect.getPotion(), effect.getDuration());
            NonNullList<Ingredient> ingredients = NonNullList.create();
            ingredients.add(Ingredient.fromItem(Items.BOWL));
            String recipeName = rule.getRecipeName();
            if ("open_eyeblossom".equals(recipeName) || "closed_eyeblossom".equals(recipeName)) {
                ingredients.add(Ingredient.fromStacks(new ItemStack(Blocks.BROWN_MUSHROOM)));
                ingredients.add(Ingredient.fromStacks(new ItemStack(Blocks.RED_MUSHROOM)));
            } else {
                ingredients.add(mushroom);
                ingredients.add(mushroom);
            }
            ingredients.add(rule.ingredient());
            recipes.add(new ShapelessRecipes("suspicious_stew", stew, ingredients)
                    .setRegistryName(FarmerFutureDelight.MODID, "suspicious_stew_from_" + recipeName));
        }
    }

    public static void addAquaticDecorRecipes(List<IRecipe> recipes) {
        ResourceLocation group = new ResourceLocation(FarmerFutureDelight.MODID, "aquatic_decor");
        if (FFDItems.isItemRegistered(FFDItems.BLUE_ICE)) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(FFDItems.BLUE_ICE),
                    "III", "III", "III", 'I', net.minecraft.init.Blocks.PACKED_ICE)
                    .setRegistryName(FarmerFutureDelight.MODID, "blue_ice"));
        }
        if (FFDItems.isItemRegistered(FFDItems.CONDUIT)) {
            ItemStack shell = FFDItems.effectiveStack(FFDItems.NAUTILUS_SHELL);
            ItemStack heart = FFDItems.effectiveStack(FFDItems.HEART_OF_THE_SEA);
            if (!shell.isEmpty() && !heart.isEmpty()) {
                recipes.add(new ShapedOreRecipe(group, new ItemStack(FFDItems.CONDUIT),
                        "SSS", "SHS", "SSS", 'S', shell, 'H', heart)
                        .setRegistryName(FarmerFutureDelight.MODID, "conduit"));
            }
        }
        for (int i = 0; i < FFDBlocks.OVERWORLD_WOOD_NAMES.length; i++) {
            ItemStack strippedLog = FFDItems.effectiveStack(FFDItems.STRIPPED_LOG_ITEMS[i]);
            ItemStack strippedWood = FFDItems.effectiveStack(FFDItems.STRIPPED_WOOD_ITEMS[i]);
            String wood = FFDBlocks.OVERWORLD_WOOD_NAMES[i];
            if (FFDItems.isItemRegistered(FFDItems.WOOD_ITEMS[i])) {
                ItemStack log = new ItemStack(i < 4 ? net.minecraft.init.Blocks.LOG
                        : net.minecraft.init.Blocks.LOG2, 1, i < 4 ? i : i - 4);
                recipes.add(new ShapedOreRecipe(group, new ItemStack(FFDItems.WOOD_ITEMS[i], 3),
                        "LL", "LL", 'L', log)
                        .setRegistryName(FarmerFutureDelight.MODID, wood + "_wood"));
                recipes.add(new ShapelessOreRecipe(group,
                        new ItemStack(net.minecraft.init.Blocks.PLANKS, 4, i),
                        new ItemStack(FFDItems.WOOD_ITEMS[i]))
                        .setRegistryName(FarmerFutureDelight.MODID,
                                "planks_from_" + wood + "_wood"));
            }
            if (FFDItems.isItemRegistered(FFDItems.STRIPPED_WOOD_ITEMS[i])
                    && !strippedLog.isEmpty()) {
                recipes.add(new ShapedOreRecipe(group,
                        new ItemStack(FFDItems.STRIPPED_WOOD_ITEMS[i], 3),
                        "LL", "LL", 'L', strippedLog)
                        .setRegistryName(FarmerFutureDelight.MODID,
                                "stripped_" + wood + "_wood"));
            }
            if (!strippedLog.isEmpty()) {
                recipes.add(new ShapelessOreRecipe(group,
                        new ItemStack(net.minecraft.init.Blocks.PLANKS, 4, i), strippedLog)
                        .setRegistryName(FarmerFutureDelight.MODID,
                                "planks_from_stripped_" + wood + "_log"));
            }
            if (!strippedWood.isEmpty()) {
                recipes.add(new ShapelessOreRecipe(group,
                        new ItemStack(net.minecraft.init.Blocks.PLANKS, 4, i), strippedWood)
                        .setRegistryName(FarmerFutureDelight.MODID,
                                "planks_from_stripped_" + wood + "_wood"));
            }
        }
        addOverworldWoodRecipes(recipes);
        if (FFDItems.isItemRegistered(FFDItems.PUMPKIN)) {
            net.minecraft.init.Blocks.PUMPKIN.setUnlocalizedName(
                    FarmerFutureDelight.MODID + ".carved_pumpkin");
            recipes.add(new ShapelessOreRecipe(null, new ItemStack(Items.PUMPKIN_SEEDS, 4),
                    new ItemStack(FFDItems.PUMPKIN)).setRegistryName("minecraft", "pumpkin_seeds"));
            recipes.add(new ShapelessOreRecipe(null, new ItemStack(Items.PUMPKIN_PIE),
                    new ItemStack(FFDItems.PUMPKIN), Items.SUGAR, Items.EGG)
                    .setRegistryName("minecraft", "pumpkin_pie"));
        }
        for (int i = 0; i < FFDItems.PRISMARINE_STAIR_ITEMS.length; i++) {
            ItemStack material = new ItemStack(net.minecraft.init.Blocks.PRISMARINE, 1, i);
            if (FFDItems.isItemRegistered(FFDItems.PRISMARINE_STAIR_ITEMS[i])) {
                recipes.add(new ShapedOreRecipe(group,
                        new ItemStack(FFDItems.PRISMARINE_STAIR_ITEMS[i], 4),
                        "P  ", "PP ", "PPP", 'P', material)
                        .setRegistryName(FarmerFutureDelight.MODID,
                                FFDBlocks.PRISMARINE_STAIRS[i].getRegistryName().getResourcePath()));
            }
            if (FFDItems.isItemRegistered(FFDItems.PRISMARINE_SLAB_ITEMS[i])) {
                recipes.add(new ShapedOreRecipe(group,
                        new ItemStack(FFDItems.PRISMARINE_SLAB_ITEMS[i], 6),
                        "PPP", 'P', material)
                        .setRegistryName(FarmerFutureDelight.MODID,
                                FFDBlocks.PRISMARINE_SLABS[i].getRegistryName().getResourcePath()));
            }
        }
    }

    public static void addOverworldWoodRecipes(List<IRecipe> recipes) {
        ResourceLocation group = new ResourceLocation(FarmerFutureDelight.MODID,
                "overworld_wood");
        for (int i = 0; i < FFDBlocks.OVERWORLD_WOOD_NAMES.length; i++) {
            String prefix = FFDBlocks.OVERWORLD_WOOD_NAMES[i];
            ItemStack planks = new ItemStack(net.minecraft.init.Blocks.PLANKS, 1, i);
            if (FFDItems.isItemRegistered(FFDItems.OVERWORLD_TRAPDOOR_ITEMS[i])) {
                recipes.add(new ShapedOreRecipe(group,
                        new ItemStack(FFDItems.OVERWORLD_TRAPDOOR_ITEMS[i], 2),
                        "PPP", "PPP", 'P', planks)
                        .setRegistryName(FarmerFutureDelight.MODID, prefix + "_trapdoor"));
            }
            if (FFDItems.isItemRegistered(FFDItems.OVERWORLD_BUTTON_ITEMS[i])) {
                recipes.add(new ShapelessOreRecipe(group,
                        new ItemStack(FFDItems.OVERWORLD_BUTTON_ITEMS[i]), planks)
                        .setRegistryName(FarmerFutureDelight.MODID, prefix + "_button"));
            }
            if (FFDItems.isItemRegistered(FFDItems.OVERWORLD_PRESSURE_PLATE_ITEMS[i])) {
                recipes.add(new ShapedOreRecipe(group,
                        new ItemStack(FFDItems.OVERWORLD_PRESSURE_PLATE_ITEMS[i]),
                        "PP", 'P', planks)
                        .setRegistryName(FarmerFutureDelight.MODID,
                                prefix + "_pressure_plate"));
            }
        }
        for (int i = 0; i < FFDBlocks.WOOD_SIGN_NAMES.length; i++) {
            if (FFDItems.isItemRegistered(FFDItems.WOOD_SIGN_ITEMS[i])) {
                String wood = FFDBlocks.WOOD_SIGN_NAMES[i];
                recipes.add(new ShapedOreRecipe(group,
                        new ItemStack(FFDItems.WOOD_SIGN_ITEMS[i], 3),
                        "PPP", "PPP", " S ",
                        'P', new ItemStack(Blocks.PLANKS, 1, i + 1),
                        'S', Items.STICK)
                        .setRegistryName(FarmerFutureDelight.MODID, wood + "_sign"));
            }
        }
    }

    public static void addCandleRecipes(List<IRecipe> recipes) {
        ResourceLocation group = new ResourceLocation(FarmerFutureDelight.MODID, "candle");
        if (FFDItems.isItemRegistered(FFDItems.CANDLE)) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(FFDItems.CANDLE),
                    "S", "H", 'S', Items.STRING,
                    'H', FFDCompat.HONEYCOMB_ORE_DICTIONARY)
                    .setRegistryName(FarmerFutureDelight.MODID, "candle"));
        }

        EnumDyeColor[] colors = {
                EnumDyeColor.WHITE, EnumDyeColor.ORANGE, EnumDyeColor.MAGENTA,
                EnumDyeColor.LIGHT_BLUE, EnumDyeColor.YELLOW, EnumDyeColor.LIME,
                EnumDyeColor.PINK, EnumDyeColor.GRAY, EnumDyeColor.SILVER,
                EnumDyeColor.CYAN, EnumDyeColor.PURPLE, EnumDyeColor.BLUE,
                EnumDyeColor.BROWN, EnumDyeColor.GREEN, EnumDyeColor.RED,
                EnumDyeColor.BLACK
        };
        ItemStack candle = FFDItems.effectiveStack(FFDItems.CANDLE);
        for (int i = 1; i < FFDItems.CANDLE_ITEMS.length; i++) {
            if (!FFDItems.isItemRegistered(FFDItems.CANDLE_ITEMS[i]) || candle.isEmpty()) {
                continue;
            }
            EnumDyeColor color = colors[i - 1];
            ItemStack dye = dyeStack(color);
            recipes.add(new ShapelessOreRecipe(group,
                    new ItemStack(FFDItems.CANDLE_ITEMS[i]), candle,
                    dye)
                    .setRegistryName(FarmerFutureDelight.MODID, FFDBlocks.CANDLE_NAMES[i]));
            ItemStack legacyDye = legacyDyeStack(color);
            if (FFDConfig.legacyDyeCompatibility && !legacyDye.isEmpty()
                    && !ItemStack.areItemsEqual(dye, legacyDye)) {
                recipes.add(new ShapelessOreRecipe(group,
                        new ItemStack(FFDItems.CANDLE_ITEMS[i]), candle, legacyDye)
                        .setRegistryName(FarmerFutureDelight.MODID,
                                FFDBlocks.CANDLE_NAMES[i] + "_legacy_dye"));
            }
        }
    }

    public static void addDyeRecipes(List<IRecipe> recipes) {
        addDyeRecipe(recipes, "white_dye_from_bone_meal", new ItemStack(Items.DYE, 1, 15),
                FFDItems.WHITE_DYE);
        addDyeRecipe(recipes, "black_dye_from_ink_sac", new ItemStack(Items.DYE, 1, 0),
                FFDItems.BLACK_DYE);
        addDyeRecipe(recipes, "blue_dye_from_lapis_lazuli", new ItemStack(Items.DYE, 1, 4),
                FFDItems.BLUE_DYE);
        addDyeRecipe(recipes, "brown_dye_from_cocoa_beans", new ItemStack(Items.DYE, 1, 3),
                FFDItems.BROWN_DYE);
        addDyeRecipe(recipes, "white_dye_from_lily_of_the_valley",
                FFDItems.effectiveStack(FFDItems.LILY_OF_THE_VALLEY), FFDItems.WHITE_DYE);
        addDyeRecipe(recipes, "black_dye_from_wither_rose",
                FFDItems.effectiveStack(FFDItems.WITHER_ROSE), FFDItems.BLACK_DYE);
        addDyeRecipe(recipes, "blue_dye_from_cornflower",
                FFDItems.effectiveStack(FFDItems.CORNFLOWER), FFDItems.BLUE_DYE);
    }

    public static void addDyeRecipe(List<IRecipe> recipes, String name, ItemStack input,
                                     net.minecraft.item.Item output) {
        if (input.isEmpty()) return;
        ResourceLocation group = new ResourceLocation(FarmerFutureDelight.MODID, "dye");
        recipes.add(new ShapelessOreRecipe(group, new ItemStack(output), input)
                .setRegistryName(FarmerFutureDelight.MODID, name));
    }

    public static ItemStack dyeStack(EnumDyeColor color) {
        if (color == EnumDyeColor.WHITE) return new ItemStack(FFDItems.WHITE_DYE);
        if (color == EnumDyeColor.BLACK) return new ItemStack(FFDItems.BLACK_DYE);
        if (color == EnumDyeColor.BLUE) return new ItemStack(FFDItems.BLUE_DYE);
        if (color == EnumDyeColor.BROWN) return new ItemStack(FFDItems.BROWN_DYE);
        return new ItemStack(Items.DYE, 1, color.getDyeDamage());
    }

    static Ingredient dyeIngredient(EnumDyeColor color) {
        return Ingredient.fromStacks(dyeStack(color), legacyDyeStack(color));
    }

    public static ItemStack legacyDyeStack(EnumDyeColor color) {
        if (!FFDConfig.legacyDyeCompatibility) return ItemStack.EMPTY;
        if (color == EnumDyeColor.WHITE) return new ItemStack(Items.DYE, 1, color.getDyeDamage());
        if (color == EnumDyeColor.BLACK) return new ItemStack(Items.DYE, 1, color.getDyeDamage());
        if (color == EnumDyeColor.BLUE) return new ItemStack(Items.DYE, 1, color.getDyeDamage());
        if (color == EnumDyeColor.BROWN) return new ItemStack(Items.DYE, 1, color.getDyeDamage());
        return ItemStack.EMPTY;
    }

    public static void addBlackstoneRecipes(List<IRecipe> recipes) {
        ResourceLocation group = new ResourceLocation(FarmerFutureDelight.MODID, "blackstone");
        addTwoByTwoRecipe(recipes, group, "polished_blackstone", FFDItems.BLACKSTONE, FFDItems.POLISHED_BLACKSTONE);
        addTwoByTwoRecipe(recipes, group, "polished_blackstone_bricks", FFDItems.POLISHED_BLACKSTONE, FFDItems.POLISHED_BLACKSTONE_BRICKS);
        addStoneFamilyRecipes(recipes, group, "blackstone", FFDItems.BLACKSTONE,
                FFDItems.BLACKSTONE_STAIRS, FFDItems.BLACKSTONE_SLAB, FFDItems.BLACKSTONE_WALL);
        addStoneFamilyRecipes(recipes, group, "polished_blackstone", FFDItems.POLISHED_BLACKSTONE,
                FFDItems.POLISHED_BLACKSTONE_STAIRS, FFDItems.POLISHED_BLACKSTONE_SLAB, FFDItems.POLISHED_BLACKSTONE_WALL);
        addStoneFamilyRecipes(recipes, group, "polished_blackstone_brick", FFDItems.POLISHED_BLACKSTONE_BRICKS,
                FFDItems.POLISHED_BLACKSTONE_BRICK_STAIRS, FFDItems.POLISHED_BLACKSTONE_BRICK_SLAB, FFDItems.POLISHED_BLACKSTONE_BRICK_WALL);
        if (FFDItems.isItemRegistered(FFDItems.CHISELED_POLISHED_BLACKSTONE) && !FFDItems.effectiveStack(FFDItems.POLISHED_BLACKSTONE_SLAB).isEmpty()) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(FFDItems.CHISELED_POLISHED_BLACKSTONE, 1),
                    "#", "#", '#', FFDItems.effectiveStack(FFDItems.POLISHED_BLACKSTONE_SLAB))
                    .setRegistryName(FarmerFutureDelight.MODID, "chiseled_polished_blackstone"));
        }
        if (FFDItems.isItemRegistered(FFDItems.POLISHED_BLACKSTONE_BUTTON) && !FFDItems.effectiveStack(FFDItems.POLISHED_BLACKSTONE).isEmpty()) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(FFDItems.POLISHED_BLACKSTONE_BUTTON, 1),
                    "#", '#', FFDItems.effectiveStack(FFDItems.POLISHED_BLACKSTONE))
                    .setRegistryName(FarmerFutureDelight.MODID, "polished_blackstone_button"));
        }
        if (FFDItems.isItemRegistered(FFDItems.POLISHED_BLACKSTONE_PRESSURE_PLATE) && !FFDItems.effectiveStack(FFDItems.POLISHED_BLACKSTONE).isEmpty()) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(FFDItems.POLISHED_BLACKSTONE_PRESSURE_PLATE, 1),
                    "##", '#', FFDItems.effectiveStack(FFDItems.POLISHED_BLACKSTONE))
                    .setRegistryName(FarmerFutureDelight.MODID, "polished_blackstone_pressure_plate"));
        }
    }

    public static void addBlackstoneVanillaRecipes(List<IRecipe> recipes) {
        ResourceLocation group = new ResourceLocation(FarmerFutureDelight.MODID, "blackstone");
        ItemStack material = FFDItems.effectiveStack(FFDItems.BLACKSTONE);
        if (material.isEmpty()) return;
        recipes.add(new ShapedOreRecipe(group, new ItemStack(Items.STONE_SWORD),
                "#", "#", "S", '#', material, 'S', "stickWood")
                .setRegistryName(FarmerFutureDelight.MODID, "stone_sword_from_blackstone"));
        recipes.add(new ShapedOreRecipe(group, new ItemStack(Items.STONE_PICKAXE),
                "###", " S ", " S ", '#', material, 'S', "stickWood")
                .setRegistryName(FarmerFutureDelight.MODID, "stone_pickaxe_from_blackstone"));
        recipes.add(new ShapedOreRecipe(group, new ItemStack(Items.STONE_AXE),
                "##", "#S", " S", '#', material, 'S', "stickWood")
                .setRegistryName(FarmerFutureDelight.MODID, "stone_axe_from_blackstone"));
        recipes.add(new ShapedOreRecipe(group, new ItemStack(Items.STONE_SHOVEL),
                "#", "S", "S", '#', material, 'S', "stickWood")
                .setRegistryName(FarmerFutureDelight.MODID, "stone_shovel_from_blackstone"));
        recipes.add(new ShapedOreRecipe(group, new ItemStack(Items.STONE_HOE),
                "##", " S", " S", '#', material, 'S', "stickWood")
                .setRegistryName(FarmerFutureDelight.MODID, "stone_hoe_from_blackstone"));
        recipes.add(new ShapedOreRecipe(group, new ItemStack(Blocks.FURNACE),
                "###", "# #", "###", '#', material)
                .setRegistryName(FarmerFutureDelight.MODID, "furnace_from_blackstone"));
        recipes.add(new ShapedOreRecipe(group, new ItemStack(Items.BREWING_STAND),
                " B ", "###", '#', material, 'B', Items.BLAZE_ROD)
                .setRegistryName(FarmerFutureDelight.MODID, "brewing_stand_from_blackstone"));
    }

    public static void addCherryRecipes(List<IRecipe> recipes) {
        addSurfaceWoodRecipes(recipes, "cherry", FFDItems.CHERRY_PLANKS, FFDItems.CHERRY_LOG, FFDItems.CHERRY_WOOD,
                FFDItems.STRIPPED_CHERRY_LOG, FFDItems.STRIPPED_CHERRY_WOOD, FFDItems.CHERRY_SIGN,
                FFDItems.CHERRY_STAIRS, FFDItems.CHERRY_SLAB, FFDItems.CHERRY_FENCE,
                FFDItems.CHERRY_FENCE_GATE, FFDItems.CHERRY_DOOR, FFDItems.CHERRY_TRAPDOOR,
                FFDItems.CHERRY_BUTTON, FFDItems.CHERRY_PRESSURE_PLATE);
        recipes.add(new ShapelessOreRecipe(new ResourceLocation(FarmerFutureDelight.MODID, "cherry_wood"), new ItemStack(Items.DYE, 1,
                net.minecraft.item.EnumDyeColor.PINK.getDyeDamage()), FFDItems.PINK_PETALS)
                .setRegistryName(FarmerFutureDelight.MODID, "pink_dye_from_petals"));
    }

    public static void addMangroveRecipes(List<IRecipe> recipes) {
        addSurfaceWoodRecipes(recipes, "mangrove", FFDItems.MANGROVE_PLANKS, FFDItems.MANGROVE_LOG, FFDItems.MANGROVE_WOOD,
                FFDItems.STRIPPED_MANGROVE_LOG, FFDItems.STRIPPED_MANGROVE_WOOD, FFDItems.MANGROVE_SIGN,
                FFDItems.MANGROVE_STAIRS, FFDItems.MANGROVE_SLAB, FFDItems.MANGROVE_FENCE,
                FFDItems.MANGROVE_FENCE_GATE, FFDItems.MANGROVE_DOOR, FFDItems.MANGROVE_TRAPDOOR,
                FFDItems.MANGROVE_BUTTON, FFDItems.MANGROVE_PRESSURE_PLATE);
        recipes.add(new ShapelessOreRecipe(null, new ItemStack(FFDItems.MUDDY_MANGROVE_ROOTS), FFDItems.MANGROVE_ROOTS,
                FFDItems.MUD).setRegistryName(FarmerFutureDelight.MODID, "muddy_mangrove_roots"));
    }

    public static void addBoatRecipes(List<IRecipe> recipes) {
        ResourceLocation boatGroup = new ResourceLocation(FarmerFutureDelight.MODID, "boat");
        ResourceLocation chestGroup = new ResourceLocation(FarmerFutureDelight.MODID, "chest_boat");
        for (int i = 0; i < Wood.COUNT; i++) {
            Wood wood = Wood.byOrdinal(i);
            Item boat = wood.item(false);
            if (boat == null) continue;
            if (wood.legacyBoat == null) {
                Item planks = wood == Wood.MANGROVE ? FFDItems.MANGROVE_PLANKS
                        : wood == Wood.CHERRY ? FFDItems.CHERRY_PLANKS
                        : wood == Wood.PALE_OAK ? FFDItems.PALE_OAK_PLANKS
                        : wood == Wood.POPLAR ? FFDItems.POPLAR_PLANKS : FFDItems.BAMBOO_PLANKS;
                if (FFDItems.isItemRegistered(planks)) {
                    recipes.add(new ShapedOreRecipe(boatGroup, new ItemStack(boat), "P P", "PPP", 'P', planks)
                            .setRegistryName(FarmerFutureDelight.MODID, wood.path(false)));
                }
            }
            Item chestBoat = wood.item(true);
            if (chestBoat != null) {
                recipes.add(new ShapelessOreRecipe(chestGroup, new ItemStack(chestBoat), boat, Blocks.CHEST)
                        .setRegistryName(FarmerFutureDelight.MODID, wood.path(true)));
            }
        }
    }

    public static void addBambooWoodRecipes(List<IRecipe> recipes) {
        ResourceLocation group = new ResourceLocation(FarmerFutureDelight.MODID, "bamboo_wood");
        ItemStack bamboo = FFDItems.effectiveStack(FFDItems.BAMBOO);
        if (!bamboo.isEmpty()) {
            recipes.add(new ShapelessOreRecipe(group, new ItemStack(FFDItems.BAMBOO_BLOCK),
                    bamboo, bamboo, bamboo, bamboo, bamboo, bamboo, bamboo, bamboo, bamboo)
                    .setRegistryName(FarmerFutureDelight.MODID, "bamboo_block"));
        }
        addShapelessConversion(recipes, group, FFDItems.BAMBOO_PLANKS, 2, new ItemStack(FFDItems.BAMBOO_BLOCK),
                "bamboo_planks");
        addShapelessConversion(recipes, group, FFDItems.BAMBOO_PLANKS, 2,
                FFDItems.effectiveStack(FFDItems.STRIPPED_BAMBOO_BLOCK), "bamboo_planks_from_stripped_block");
        ItemStack planks = new ItemStack(FFDItems.BAMBOO_PLANKS);
        addWoodShapeRecipes(recipes, group, "bamboo", planks, FFDItems.BAMBOO_STAIRS, FFDItems.BAMBOO_SLAB,
                FFDItems.BAMBOO_FENCE, FFDItems.BAMBOO_FENCE_GATE, FFDItems.BAMBOO_DOOR, FFDItems.BAMBOO_TRAPDOOR,
                FFDItems.BAMBOO_BUTTON, FFDItems.BAMBOO_PRESSURE_PLATE);
        recipes.add(new ShapedOreRecipe(group, new ItemStack(FFDItems.BAMBOO_SIGN, 3),
                "PPP", "PPP", " S ", 'P', planks, 'S', Items.STICK)
                .setRegistryName(FarmerFutureDelight.MODID, "bamboo_sign"));
        recipes.add(new ShapedOreRecipe(group, new ItemStack(FFDItems.BAMBOO_MOSAIC),
                "S", "S", 'S', FFDItems.BAMBOO_SLAB)
                .setRegistryName(FarmerFutureDelight.MODID, "bamboo_mosaic"));
        ItemStack mosaic = new ItemStack(FFDItems.BAMBOO_MOSAIC);
        recipes.add(new ShapedOreRecipe(group, new ItemStack(FFDItems.BAMBOO_MOSAIC_STAIRS, 4),
                "M  ", "MM ", "MMM", 'M', mosaic)
                .setRegistryName(FarmerFutureDelight.MODID, "bamboo_mosaic_stairs"));
        recipes.add(new ShapedOreRecipe(group, new ItemStack(FFDItems.BAMBOO_MOSAIC_SLAB, 6), "MMM", 'M', mosaic)
                .setRegistryName(FarmerFutureDelight.MODID, "bamboo_mosaic_slab"));
    }

    public static void addSurfaceWoodRecipes(List<IRecipe> recipes, String name, Item plankItem,
                                               Item log, Item wood, Item strippedLog, Item strippedWood, Item sign,
                                               Item stairs, Item slab, Item fence, Item gate, Item door, Item trapdoor,
                                               Item button, Item pressurePlate) {
        ResourceLocation group = new ResourceLocation(FarmerFutureDelight.MODID, name + "_wood");
        if (FFDItems.isItemRegistered(plankItem)) {
            ItemStack planks = new ItemStack(plankItem);
            addWoodShapeRecipes(recipes, group, name, planks, stairs, slab, fence, gate, door, trapdoor, button, pressurePlate);
            recipes.add(new ShapedOreRecipe(group, new ItemStack(sign, 3), "PPP", "PPP", " S ", 'P', planks, 'S', Items.STICK)
                    .setRegistryName(FarmerFutureDelight.MODID, name + "_sign"));
        }
        addShapelessConversion(recipes, group, plankItem, 4, FFDItems.effectiveStack(log), name + "_planks_from_log");
        addShapelessConversion(recipes, group, plankItem, 4, FFDItems.effectiveStack(wood), name + "_planks_from_wood");
        ItemStack strippedLogStack = FFDItems.effectiveStack(strippedLog);
        addShapelessConversion(recipes, group, plankItem, 4, strippedLogStack, name + "_planks_from_stripped_log");
        addShapelessConversion(recipes, group, plankItem, 4, FFDItems.effectiveStack(strippedWood),
                name + "_planks_from_stripped_wood");
        if (FFDItems.isItemRegistered(log)) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(wood, 3), "LL", "LL", 'L', log)
                    .setRegistryName(FarmerFutureDelight.MODID, name + "_wood"));
        }
        if (FFDItems.isItemRegistered(strippedWood) && !strippedLogStack.isEmpty()) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(strippedWood, 3), "LL", "LL", 'L', strippedLogStack)
                    .setRegistryName(FarmerFutureDelight.MODID, "stripped_" + name + "_wood"));
        }
    }

    public static void addMudRecipes(List<IRecipe> recipes) {
        ResourceLocation group = new ResourceLocation(FarmerFutureDelight.MODID, "mud_bricks");
        recipes.add(new ShapelessOreRecipe(group, new ItemStack(FFDItems.PACKED_MUD), FFDItems.MUD, Items.WHEAT)
                .setRegistryName(FarmerFutureDelight.MODID, "packed_mud"));
        addTwoByTwoRecipe(recipes, group, "mud_bricks", FFDItems.PACKED_MUD, FFDItems.MUD_BRICKS);
        addStoneFamilyRecipes(recipes, group, "mud_brick", FFDItems.MUD_BRICKS,
                FFDItems.MUD_BRICK_STAIRS, FFDItems.MUD_BRICK_SLAB, FFDItems.MUD_BRICK_WALL);
    }

    public static void addQuartzBricksRecipes(List<IRecipe> recipes) {
        ItemStack output = FFDItems.effectiveStack(FFDItems.QUARTZ_BRICKS, 4);
        if (output.isEmpty()) return;
        ResourceLocation group = new ResourceLocation(FarmerFutureDelight.MODID, "quartz_bricks");
        recipes.add(new ShapedOreRecipe(group, output, "##", "##", '#', new ItemStack(Blocks.QUARTZ_BLOCK))
                .setRegistryName(FarmerFutureDelight.MODID, "quartz_bricks"));
    }

    public static void addDeepslateRecipes(List<IRecipe> recipes) {
        ResourceLocation group = new ResourceLocation(FarmerFutureDelight.MODID, "deepslate");
        addTwoByTwoRecipe(recipes, group, "polished_deepslate", FFDItems.COBBLED_DEEPSLATE,
                FFDItems.POLISHED_DEEPSLATE);
        addTwoByTwoRecipe(recipes, group, "deepslate_bricks", FFDItems.POLISHED_DEEPSLATE,
                FFDItems.DEEPSLATE_BRICKS);
        addTwoByTwoRecipe(recipes, group, "deepslate_tiles", FFDItems.DEEPSLATE_BRICKS,
                FFDItems.DEEPSLATE_TILES);
        ItemStack cobbledSlab = FFDItems.effectiveStack(FFDItems.COBBLED_DEEPSLATE_SLAB);
        if (FFDItems.isItemRegistered(FFDItems.CHISELED_DEEPSLATE)
                && !cobbledSlab.isEmpty()) {
            recipes.add(new ShapedOreRecipe(group,
                    new ItemStack(FFDItems.CHISELED_DEEPSLATE),
                    "S", "S", 'S', cobbledSlab)
                    .setRegistryName(FarmerFutureDelight.MODID, "chiseled_deepslate"));
        }
        addStoneFamilyRecipes(recipes, group, "cobbled_deepslate", FFDItems.COBBLED_DEEPSLATE,
                FFDItems.COBBLED_DEEPSLATE_STAIRS, FFDItems.COBBLED_DEEPSLATE_SLAB,
                FFDItems.COBBLED_DEEPSLATE_WALL);
        addStoneFamilyRecipes(recipes, group, "polished_deepslate", FFDItems.POLISHED_DEEPSLATE,
                FFDItems.POLISHED_DEEPSLATE_STAIRS, FFDItems.POLISHED_DEEPSLATE_SLAB,
                FFDItems.POLISHED_DEEPSLATE_WALL);
        addStoneFamilyRecipes(recipes, group, "deepslate_brick", FFDItems.DEEPSLATE_BRICKS,
                FFDItems.DEEPSLATE_BRICK_STAIRS, FFDItems.DEEPSLATE_BRICK_SLAB,
                FFDItems.DEEPSLATE_BRICK_WALL);
        addStoneFamilyRecipes(recipes, group, "deepslate_tile", FFDItems.DEEPSLATE_TILES,
                FFDItems.DEEPSLATE_TILE_STAIRS, FFDItems.DEEPSLATE_TILE_SLAB,
                FFDItems.DEEPSLATE_TILE_WALL);
    }

    public static void addTwoByTwoRecipe(List<IRecipe> recipes, ResourceLocation group,
                                           String name, net.minecraft.item.Item input,
                                           net.minecraft.item.Item output) {
        ItemStack effectiveInput = FFDItems.effectiveStack(input);
        if (FFDItems.isItemRegistered(output) && !effectiveInput.isEmpty()) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(output, 4),
                    "##", "##", '#', effectiveInput)
                    .setRegistryName(FarmerFutureDelight.MODID, name));
        }
    }

    public static void addStoneFamilyRecipes(List<IRecipe> recipes, ResourceLocation group,
                                               String name, net.minecraft.item.Item material,
                                               net.minecraft.item.Item stairs,
                                               net.minecraft.item.Item slab,
                                               net.minecraft.item.Item wall) {
        ItemStack effectiveMaterial = FFDItems.effectiveStack(material);
        if (effectiveMaterial.isEmpty()) {
            return;
        }
        if (FFDItems.isItemRegistered(stairs)) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(stairs, 4),
                    "#  ", "## ", "###", '#', effectiveMaterial)
                    .setRegistryName(FarmerFutureDelight.MODID, name + "_stairs"));
        }
        if (FFDItems.isItemRegistered(slab)) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(slab, 6),
                    "###", '#', effectiveMaterial)
                    .setRegistryName(FarmerFutureDelight.MODID, name + "_slab"));
        }
        if (FFDItems.isItemRegistered(wall)) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(wall, 6),
                    "###", "###", '#', effectiveMaterial)
                    .setRegistryName(FarmerFutureDelight.MODID, name + "_wall"));
        }
    }

    public static void addRawMaterialRecipes(List<IRecipe> recipes, boolean copperOnly) {
        ResourceLocation group = new ResourceLocation(FarmerFutureDelight.MODID, "raw_materials");
        for (int i = 0; i < FFDRawOres.NAMES.length; i++) {
            if (FFDRawOres.isCopper(FFDRawOres.NAMES[i]) != copperOnly) {
                continue;
            }
            net.minecraft.item.Item raw = FFDItems.RAW_ORE_ITEMS[i];
            net.minecraft.item.Item block = FFDItems.RAW_ORE_BLOCK_ITEMS[i];
            ItemStack effectiveRaw = FFDItems.effectiveStack(raw);
            ItemStack effectiveBlock = FFDItems.effectiveStack(block);
            if (FFDItems.isItemRegistered(block) && !effectiveRaw.isEmpty()) {
                recipes.add(new ShapedOreRecipe(group, new ItemStack(block),
                        "###", "###", "###", '#', effectiveRaw)
                        .setRegistryName(FarmerFutureDelight.MODID,
                                FFDRawOres.rawBlockName(FFDRawOres.NAMES[i])));
            }
            if (FFDItems.isItemRegistered(raw) && !effectiveBlock.isEmpty()) {
                recipes.add(new ShapelessOreRecipe(group, new ItemStack(raw, 9), effectiveBlock)
                        .setRegistryName(FarmerFutureDelight.MODID,
                                FFDRawOres.rawItemName(FFDRawOres.NAMES[i])));
            }
        }
    }

    public static void addCustomRawMaterialRecipes(List<IRecipe> recipes) {
        ResourceLocation group = new ResourceLocation(FarmerFutureDelight.MODID,
                "custom_raw_materials");
        for (FFDCustomRawOres.Entry entry : FFDCustomRawOres.entries()) {
            ItemStack raw = entry.rawStack();
            ItemStack block = entry.blockStack();
            if (raw.isEmpty() || block.isEmpty()) {
                continue;
            }
            recipes.add(new ShapedOreRecipe(group, block.copy(),
                    "###", "###", "###", '#', raw.copy())
                    .setRegistryName(FarmerFutureDelight.MODID,
                            "custom_raw_" + entry.material() + "_block"));
            recipes.add(new ShapelessOreRecipe(group, copyWithCount(raw, 9), block.copy())
                    .setRegistryName(FarmerFutureDelight.MODID,
                            "custom_raw_" + entry.material()));
        }
    }

    public static ItemStack copyWithCount(ItemStack stack, int count) {
        ItemStack copy = stack.copy();
        copy.setCount(count);
        return copy;
    }

    public static void registerCustomRawOreDictionary() {
        for (FFDCustomRawOres.Entry entry : FFDCustomRawOres.entries()) {
            ItemStack raw = entry.rawStack();
            ItemStack block = entry.blockStack();
            if (!raw.isEmpty()) {
                OreDictionary.registerOre(entry.rawOreName(), raw);
            }
            if (!block.isEmpty()) {
                OreDictionary.registerOre(entry.rawBlockOreName(), block);
            }
        }
    }

    public static void addRawOreBlocks(List<net.minecraft.block.Block> blocks,
                                        boolean copperOnly) {
        for (int i = 0; i < FFDRawOres.NAMES.length; i++) {
            String material = FFDRawOres.NAMES[i];
            if (FFDItems.isRawOreMaterialEnabled(material)
                    && FFDRawOres.isCopper(material) == copperOnly
                    && (copperOnly
                    || FFDRawOreOreDictionaryCompat.hasSourceOre(material))) {
                blocks.add(FFDBlocks.RAW_ORE_BLOCKS[i]);
            }
        }
    }

    public static void addRawOreItems(List<net.minecraft.item.Item> items,
                                       boolean copperOnly) {
        for (int i = 0; i < FFDRawOres.NAMES.length; i++) {
            String material = FFDRawOres.NAMES[i];
            if (FFDItems.isRawOreMaterialEnabled(material)
                    && FFDRawOres.isCopper(material) == copperOnly
                    && (copperOnly
                    || FFDRawOreOreDictionaryCompat.hasSourceOre(material))) {
                items.add(FFDItems.RAW_ORE_ITEMS[i]);
                items.add(FFDItems.RAW_ORE_BLOCK_ITEMS[i]);
            }
        }
    }

    public static void registerRawOreDictionary(boolean copperOnly) {
        for (int i = 0; i < FFDRawOres.NAMES.length; i++) {
            if (FFDRawOres.isCopper(FFDRawOres.NAMES[i]) != copperOnly) {
                continue;
            }
            if (FFDItems.isItemRegistered(FFDItems.RAW_ORE_ITEMS[i])) {
                registerOre(FFDRawOres.rawOreName(FFDRawOres.NAMES[i]),
                        FFDItems.RAW_ORE_ITEMS[i]);
            }
            if (FFDItems.isItemRegistered(FFDItems.RAW_ORE_BLOCK_ITEMS[i])) {
                registerOre(FFDRawOres.rawBlockOreName(FFDRawOres.NAMES[i]),
                        FFDItems.RAW_ORE_BLOCK_ITEMS[i]);
            }
        }
    }

    public static void addCopperRecipes(List<IRecipe> recipes) {
        ResourceLocation group = new ResourceLocation(FarmerFutureDelight.MODID, "copper");
        if (FFDItems.isItemRegistered(FFDItems.COPPER_BLOCK)) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(FFDItems.COPPER_BLOCK),
                    "###", "###", "###", '#', "ingotCopper")
                    .setRegistryName(FarmerFutureDelight.MODID, "copper_block"));
        }
        ItemStack copperBlock = FFDItems.effectiveStack(FFDItems.COPPER_BLOCK);
        ItemStack waxedCopperBlock = FFDItems.effectiveStack(
                FFDItems.WAXED_COPPER_BLOCK_ITEMS[0]);
        if (FFDItems.isItemRegistered(FFDItems.COPPER_INGOT) && !copperBlock.isEmpty()) {
            recipes.add(new ShapelessOreRecipe(group,
                    new ItemStack(FFDItems.COPPER_INGOT, 9), copperBlock)
                    .setRegistryName(FarmerFutureDelight.MODID, "copper_ingot"));
        }
        if (FFDItems.isItemRegistered(FFDItems.COPPER_INGOT)
                && !waxedCopperBlock.isEmpty()) {
            recipes.add(new ShapelessOreRecipe(group,
                    new ItemStack(FFDItems.COPPER_INGOT, 9), waxedCopperBlock)
                    .setRegistryName(FarmerFutureDelight.MODID,
                            "copper_ingot_from_waxed_copper_block"));
        }

        for (int i = 0; i < FFDItems.COPPER_BLOCK_ITEMS.length; i++) {
            addCutCopperRecipes(recipes, group, FFDItems.COPPER_BLOCK_ITEMS[i],
                    FFDItems.CUT_COPPER_ITEMS[i], FFDItems.CUT_COPPER_STAIR_ITEMS[i],
                    FFDItems.CUT_COPPER_SLAB_ITEMS[i]);
            addCutCopperRecipes(recipes, group, FFDItems.WAXED_COPPER_BLOCK_ITEMS[i],
                    FFDItems.WAXED_CUT_COPPER_ITEMS[i],
                    FFDItems.WAXED_CUT_COPPER_STAIR_ITEMS[i],
                    FFDItems.WAXED_CUT_COPPER_SLAB_ITEMS[i]);
        }

        if (FFDItems.isItemRegistered(FFDItems.LIGHTNING_ROD)) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(FFDItems.LIGHTNING_ROD),
                    "#", "#", "#", '#', "ingotCopper")
                    .setRegistryName(FarmerFutureDelight.MODID, "lightning_rod"));
        }
        if (FFDItems.isItemRegistered(FFDItems.SPYGLASS)) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(FFDItems.SPYGLASS),
                    " A ", " C ", " C ", 'A', "gemAmethyst", 'C', "ingotCopper")
                    .setRegistryName(FarmerFutureDelight.MODID, "spyglass"));
        }

        if (FFDCompat.hasCompatibleHoneycomb()) {
            addWaxingRecipes(recipes, group, FFDItems.COPPER_BLOCK_ITEMS,
                    FFDItems.WAXED_COPPER_BLOCK_ITEMS);
            addWaxingRecipes(recipes, group, FFDItems.CUT_COPPER_ITEMS,
                    FFDItems.WAXED_CUT_COPPER_ITEMS);
            addWaxingRecipes(recipes, group, FFDItems.CUT_COPPER_STAIR_ITEMS,
                    FFDItems.WAXED_CUT_COPPER_STAIR_ITEMS);
            addWaxingRecipes(recipes, group, FFDItems.CUT_COPPER_SLAB_ITEMS,
                    FFDItems.WAXED_CUT_COPPER_SLAB_ITEMS);
            addWaxingRecipes(recipes, group, FFDItems.LIGHTNING_ROD_ITEMS,
                    FFDItems.WAXED_LIGHTNING_ROD_ITEMS);
        }
    }

    public static void addCutCopperRecipes(List<IRecipe> recipes, ResourceLocation group,
                                             net.minecraft.item.Item block,
                                             net.minecraft.item.Item cut,
                                             net.minecraft.item.Item stairs,
                                             net.minecraft.item.Item slab) {
        ItemStack effectiveBlock = FFDItems.effectiveStack(block);
        ItemStack effectiveCut = FFDItems.effectiveStack(cut);
        if (FFDItems.isItemRegistered(cut) && !effectiveBlock.isEmpty()) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(cut, 4),
                    "##", "##", '#', effectiveBlock)
                    .setRegistryName(FarmerFutureDelight.MODID,
                            cut.getRegistryName().getResourcePath()));
        }
        if (FFDItems.isItemRegistered(stairs) && !effectiveCut.isEmpty()) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(stairs, 4),
                    "#  ", "## ", "###", '#', effectiveCut)
                    .setRegistryName(FarmerFutureDelight.MODID,
                            stairs.getRegistryName().getResourcePath()));
        }
        if (FFDItems.isItemRegistered(slab) && !effectiveCut.isEmpty()) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(slab, 6),
                    "###", '#', effectiveCut)
                    .setRegistryName(FarmerFutureDelight.MODID,
                            slab.getRegistryName().getResourcePath()));
        }
    }

    public static void addWaxingRecipes(List<IRecipe> recipes, ResourceLocation group,
                                          net.minecraft.item.Item[] unwaxed,
                                          net.minecraft.item.Item[] waxed) {
        for (int i = 0; i < unwaxed.length; i++) {
            ItemStack effectiveUnwaxed = FFDItems.effectiveStack(unwaxed[i]);
            if (FFDItems.isItemRegistered(waxed[i]) && !effectiveUnwaxed.isEmpty()) {
                recipes.add(new ShapelessOreRecipe(group, new ItemStack(waxed[i]),
                        effectiveUnwaxed, FFDCompat.HONEYCOMB_ORE_DICTIONARY)
                        .setRegistryName(FarmerFutureDelight.MODID,
                                waxed[i].getRegistryName().getResourcePath()
                                        + "_from_honeycomb"));
            }
        }
    }

    public static void addNetherWoodRecipes(List<IRecipe> recipes, String prefix,
                                              net.minecraft.item.Item stem,
                                              net.minecraft.item.Item strippedStem,
                                              net.minecraft.item.Item hyphae,
                                              net.minecraft.item.Item strippedHyphae,
                                              net.minecraft.item.Item planks,
                                              net.minecraft.item.Item stairs,
                                              net.minecraft.item.Item slab,
                                              net.minecraft.item.Item fence,
                                              net.minecraft.item.Item fenceGate,
                                              net.minecraft.item.Item door,
                                              net.minecraft.item.Item trapdoor,
                                              net.minecraft.item.Item button,
                                              net.minecraft.item.Item pressurePlate) {
        ResourceLocation group = new ResourceLocation(FarmerFutureDelight.MODID, prefix + "_wood");
        ItemStack stemStack = FFDItems.effectiveStack(stem);
        ItemStack strippedStemStack = FFDItems.effectiveStack(strippedStem);
        ItemStack hyphaeStack = FFDItems.effectiveStack(hyphae);
        ItemStack strippedHyphaeStack = FFDItems.effectiveStack(strippedHyphae);
        ItemStack plankStack = FFDItems.effectiveStack(planks);
        if (FFDItems.isItemRegistered(planks)) {
            addShapelessConversion(recipes, group, planks, 4, stemStack,
                    prefix + "_planks_from_stem");
            addShapelessConversion(recipes, group, planks, 4, strippedStemStack,
                    prefix + "_planks_from_stripped_stem");
            addShapelessConversion(recipes, group, planks, 4, hyphaeStack,
                    prefix + "_planks_from_hyphae");
            addShapelessConversion(recipes, group, planks, 4, strippedHyphaeStack,
                    prefix + "_planks_from_stripped_hyphae");
        }
        if (FFDItems.isItemRegistered(hyphae) && !stemStack.isEmpty()) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(hyphae, 3),
                    "SS", "SS", 'S', stemStack)
                    .setRegistryName(FarmerFutureDelight.MODID, prefix + "_hyphae"));
        }
        if (FFDItems.isItemRegistered(strippedHyphae) && !strippedStemStack.isEmpty()) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(strippedHyphae, 3),
                    "SS", "SS", 'S', strippedStemStack)
                    .setRegistryName(FarmerFutureDelight.MODID,
                            "stripped_" + prefix + "_hyphae"));
        }
        if (plankStack.isEmpty()) {
            return;
        }
        addWoodShapeRecipes(recipes, group, prefix, plankStack, stairs, slab, fence,
                fenceGate, door, trapdoor, button, pressurePlate);
        net.minecraft.item.Item sign = "crimson".equals(prefix) ? FFDItems.CRIMSON_SIGN : FFDItems.WARPED_SIGN;
        if (FFDItems.isItemRegistered(sign)) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(sign, 3),
                    "PPP", "PPP", " S ", 'P', plankStack, 'S', Items.STICK)
                    .setRegistryName(FarmerFutureDelight.MODID, prefix + "_sign"));
        }
    }

    public static void addShapelessConversion(List<IRecipe> recipes, ResourceLocation group,
                                                net.minecraft.item.Item output, int count,
                                                ItemStack input, String name) {
        if (!input.isEmpty()) {
            recipes.add(new ShapelessOreRecipe(group, new ItemStack(output, count), input)
                    .setRegistryName(FarmerFutureDelight.MODID, name));
        }
    }

    public static void addWoodShapeRecipes(List<IRecipe> recipes, ResourceLocation group,
                                            String prefix, ItemStack planks,
                                            net.minecraft.item.Item stairs,
                                            net.minecraft.item.Item slab,
                                            net.minecraft.item.Item fence,
                                            net.minecraft.item.Item fenceGate,
                                            net.minecraft.item.Item door,
                                            net.minecraft.item.Item trapdoor,
                                            net.minecraft.item.Item button,
                                            net.minecraft.item.Item pressurePlate) {
        if (FFDItems.isItemRegistered(stairs)) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(stairs, 4),
                    "P  ", "PP ", "PPP", 'P', planks)
                    .setRegistryName(FarmerFutureDelight.MODID, prefix + "_stairs"));
        }
        if (FFDItems.isItemRegistered(slab)) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(slab, 6),
                    "PPP", 'P', planks)
                    .setRegistryName(FarmerFutureDelight.MODID, prefix + "_slab"));
        }
        if (FFDItems.isItemRegistered(fence)) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(fence, 3),
                    "PSP", "PSP", 'P', planks, 'S', Items.STICK)
                    .setRegistryName(FarmerFutureDelight.MODID, prefix + "_fence"));
        }
        if (FFDItems.isItemRegistered(fenceGate)) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(fenceGate),
                    "SPS", "SPS", 'P', planks, 'S', Items.STICK)
                    .setRegistryName(FarmerFutureDelight.MODID, prefix + "_fence_gate"));
        }
        if (FFDItems.isItemRegistered(door)) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(door, 3),
                    "PP", "PP", "PP", 'P', planks)
                    .setRegistryName(FarmerFutureDelight.MODID, prefix + "_door"));
        }
        if (FFDItems.isItemRegistered(trapdoor)) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(trapdoor, 2),
                    "PPP", "PPP", 'P', planks)
                    .setRegistryName(FarmerFutureDelight.MODID, prefix + "_trapdoor"));
        }
        if (FFDItems.isItemRegistered(button)) {
            recipes.add(new ShapelessOreRecipe(group, new ItemStack(button), planks)
                    .setRegistryName(FarmerFutureDelight.MODID, prefix + "_button"));
        }
        if (FFDItems.isItemRegistered(pressurePlate)) {
            recipes.add(new ShapedOreRecipe(group, new ItemStack(pressurePlate),
                    "PP", 'P', planks)
                    .setRegistryName(FarmerFutureDelight.MODID,
                            prefix + "_pressure_plate"));
        }
    }
}
