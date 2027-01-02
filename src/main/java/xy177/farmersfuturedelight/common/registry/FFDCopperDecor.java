package xy177.farmersfuturedelight.common.registry;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.block.BlockCopperBars;
import xy177.farmersfuturedelight.common.block.BlockCopperChain;
import xy177.farmersfuturedelight.common.block.BlockCopperChest;
import xy177.farmersfuturedelight.common.block.BlockCopperBulb;
import xy177.farmersfuturedelight.common.block.BlockCopperDoor;
import xy177.farmersfuturedelight.common.block.BlockCopperGrate;
import xy177.farmersfuturedelight.common.block.BlockCopperGolemStatue;
import xy177.farmersfuturedelight.common.block.BlockCopperLantern;
import xy177.farmersfuturedelight.common.block.BlockCopperTorch;
import xy177.farmersfuturedelight.common.block.BlockCopperTrapDoor;
import xy177.farmersfuturedelight.common.block.BlockDisplayShelf;
import xy177.farmersfuturedelight.common.block.BlockWeatheringCopper;
import xy177.farmersfuturedelight.common.block.CopperWeathering.WeatherState;

public final class FFDCopperDecor {
    private static final String[] PREFIXES = {"", "exposed_", "weathered_", "oxidized_"};
    public static final BlockCopperChest[] CHESTS = chests(false);
    public static final BlockCopperChest[] WAXED_CHESTS = chests(true);
    public static final BlockCopperLantern[] LANTERNS = lanterns(false);
    public static final BlockCopperLantern[] WAXED_LANTERNS = lanterns(true);
    public static final Block[] CHISELED = family("chiseled_copper", false, BlockWeatheringCopper::new);
    public static final Block[] WAXED_CHISELED = family("chiseled_copper", true, BlockWeatheringCopper::new);
    public static final Block[] GRATES = family("copper_grate", false, BlockCopperGrate::new);
    public static final Block[] WAXED_GRATES = family("copper_grate", true, BlockCopperGrate::new);
    public static final Block[] BARS = family("copper_bars", false, BlockCopperBars::new);
    public static final Block[] WAXED_BARS = family("copper_bars", true, BlockCopperBars::new);
    public static final Block[] CHAINS = family("copper_chain", false, BlockCopperChain::new);
    public static final Block[] WAXED_CHAINS = family("copper_chain", true, BlockCopperChain::new);
    public static final Block[] GOLEM_STATUES = family("copper_golem_statue", false, BlockCopperGolemStatue::new);
    public static final Block[] WAXED_GOLEM_STATUES = family("copper_golem_statue", true, BlockCopperGolemStatue::new);
    public static final Block[] BULBS = family("copper_bulb", false, BlockCopperBulb::new);
    public static final Block[] WAXED_BULBS = family("copper_bulb", true, BlockCopperBulb::new);
    public static final Block[] DOORS = family("copper_door", false, BlockCopperDoor::new);
    public static final Block[] WAXED_DOORS = family("copper_door", true, BlockCopperDoor::new);
    public static final BlockCopperTrapDoor[][] TRAPDOORS = trapdoors(false);
    public static final BlockCopperTrapDoor[][] WAXED_TRAPDOORS = trapdoors(true);
    public static final BlockCopperTorch TORCH = new BlockCopperTorch();
    private static final BlockDisplayShelf[] SHELVES = shelves();
    public static final Item NUGGET = new Item().setRegistryName(FarmerFutureDelight.MODID, "copper_nugget")
            .setUnlocalizedName(FarmerFutureDelight.MODID + ".copper_nugget").setCreativeTab(FFDCreativeTab.INSTANCE);
    private static final List<Block> BLOCKS = new ArrayList<>();
    private static final List<Item> ITEMS = new ArrayList<>();

    static {
        java.util.Collections.addAll(BLOCKS, CHESTS);
        java.util.Collections.addAll(BLOCKS, WAXED_CHESTS);
        java.util.Collections.addAll(BLOCKS, LANTERNS);
        java.util.Collections.addAll(BLOCKS, WAXED_LANTERNS);
        java.util.Collections.addAll(BLOCKS, CHISELED);
        java.util.Collections.addAll(BLOCKS, WAXED_CHISELED);
        java.util.Collections.addAll(BLOCKS, GRATES);
        java.util.Collections.addAll(BLOCKS, WAXED_GRATES);
        java.util.Collections.addAll(BLOCKS, BARS);
        java.util.Collections.addAll(BLOCKS, WAXED_BARS);
        java.util.Collections.addAll(BLOCKS, CHAINS);
        java.util.Collections.addAll(BLOCKS, WAXED_CHAINS);
        java.util.Collections.addAll(BLOCKS, GOLEM_STATUES);
        java.util.Collections.addAll(BLOCKS, WAXED_GOLEM_STATUES);
        java.util.Collections.addAll(BLOCKS, BULBS);
        java.util.Collections.addAll(BLOCKS, WAXED_BULBS);
        java.util.Collections.addAll(BLOCKS, DOORS);
        java.util.Collections.addAll(BLOCKS, WAXED_DOORS);
        for (int state = 0; state < TRAPDOORS.length; state++) {
            java.util.Collections.addAll(BLOCKS, TRAPDOORS[state]);
            java.util.Collections.addAll(BLOCKS, WAXED_TRAPDOORS[state]);
        }
        BLOCKS.add(TORCH);
        for (Block block : BLOCKS) {
            if (block instanceof BlockCopperDoor) ITEMS.add(FFDItems.doorItem(block));
            else if (!(block instanceof BlockCopperTrapDoor)
                    || ((BlockCopperTrapDoor) block).modelName().equals(block.getRegistryName())) {
                ITEMS.add(FFDItems.blockItem(block));
            }
        }
        ITEMS.add(NUGGET);
        for (int i = 0; i < SHELVES.length; i++) {
            BLOCKS.add(SHELVES[i]);
            ITEMS.add(FFDItems.blockItem(SHELVES[i], i < SHELVES.length - 2 ? 300 : 0));
        }
    }

    private FFDCopperDecor() {}

    public static BlockDisplayShelf[] shelves() {
        Block[] logs = { FFDBlocks.STRIPPED_LOGS[0], FFDBlocks.STRIPPED_LOGS[1], FFDBlocks.STRIPPED_LOGS[2],
                FFDBlocks.STRIPPED_LOGS[3], FFDBlocks.STRIPPED_LOGS[4], FFDBlocks.STRIPPED_LOGS[5],
                FFDBlocks.STRIPPED_MANGROVE_LOG, FFDBlocks.STRIPPED_CHERRY_LOG, FFDBlocks.STRIPPED_PALE_OAK_LOG,
                FFDBlocks.STRIPPED_BAMBOO_BLOCK, FFDBlocks.STRIPPED_CRIMSON_STEM, FFDBlocks.STRIPPED_WARPED_STEM };
        String[] woods = { "oak", "spruce", "birch", "jungle", "acacia", "dark_oak",
                "mangrove", "cherry", "pale_oak", "bamboo", "crimson", "warped" };
        BlockDisplayShelf[] shelves = new BlockDisplayShelf[woods.length];
        for (int i = 0; i < woods.length; i++) {
            MapColor color = logs[i].getMapColor(logs[i].getDefaultState(), null, BlockPos.ORIGIN);
            shelves[i] = new BlockDisplayShelf(woods[i] + "_shelf", color, i < woods.length - 2);
        }
        return shelves;
    }

    public static BlockCopperChest[] chests(boolean waxed) {
        BlockCopperChest[] blocks = new BlockCopperChest[PREFIXES.length];
        for (int index = 0; index < WeatherState.COUNT; index++) {
            WeatherState age = WeatherState.byOrdinal(index);
            blocks[index] = new BlockCopperChest(name(age, waxed, "chest"), age, waxed);
        }
        return blocks;
    }

    public static BlockCopperLantern[] lanterns(boolean waxed) {
        BlockCopperLantern[] blocks = new BlockCopperLantern[PREFIXES.length];
        for (int index = 0; index < WeatherState.COUNT; index++) {
            WeatherState age = WeatherState.byOrdinal(index);
            blocks[index] = new BlockCopperLantern(name(age, waxed, "lantern"), age, waxed);
        }
        return blocks;
    }

    public static String name(WeatherState age, boolean waxed, String kind) {
        return (waxed ? "waxed_" : "") + PREFIXES[age.ordinal()] + "copper_" + kind;
    }

    public static Block[] family(String path, boolean waxed, CopperFactory make) {
        Block[] blocks = new Block[PREFIXES.length];
        for (int index = 0; index < WeatherState.COUNT; index++) {
            WeatherState age = WeatherState.byOrdinal(index);
            blocks[index] = make.create((waxed ? "waxed_" : "") + PREFIXES[index] + path, age, waxed);
        }
        return blocks;
    }

    private interface CopperFactory {
        Block create(String name, WeatherState age, boolean waxed);
    }

    public static BlockCopperTrapDoor[][] trapdoors(boolean waxed) {
        BlockCopperTrapDoor[][] blocks = new BlockCopperTrapDoor[4][PREFIXES.length];
        for (int state = 0; state < blocks.length; state++) {
            for (int index = 0; index < WeatherState.COUNT; index++) {
                WeatherState age = WeatherState.byOrdinal(index);
                blocks[state][index] = new BlockCopperTrapDoor(name(age, waxed, "trapdoor"), age, waxed,
                        (state & 1) != 0, (state & 2) != 0);
            }
        }
        return blocks;
    }

    public static BlockCopperTrapDoor copperTrapdoor(WeatherState age, boolean waxed, boolean powered, boolean wet) {
        return (waxed ? WAXED_TRAPDOORS : TRAPDOORS)[(powered ? 1 : 0) | (wet ? 2 : 0)][age.ordinal()];
    }

    public static List<Block> blocks() {
        return BLOCKS;
    }

    public static List<Item> items() {
        return ITEMS;
    }

    static void registerWaterloggedRendering() {
        for (int i = 0; i < SHELVES.length; i++) {
            BlockDisplayShelf shelf = SHELVES[i];
            WaterloggedBlockApi.registerRenderedBlock(shelf);
            WaterloggedBlockApi.registerWaterColorBlock(shelf);
            if (i < SHELVES.length - 2) Blocks.FIRE.setFireInfo(shelf, 30, 20);
        }
        for (Block[] family : new Block[][] { GRATES, WAXED_GRATES, BARS, WAXED_BARS, CHAINS, WAXED_CHAINS,
                TRAPDOORS[2], TRAPDOORS[3],
                WAXED_TRAPDOORS[2], WAXED_TRAPDOORS[3] }) {
            for (Block block : family) {
                WaterloggedBlockApi.registerRenderedBlock(block);
                WaterloggedBlockApi.registerWaterColorBlock(block);
            }
        }
    }

    static void addRecipes(List<IRecipe> recipes) {
        recipes.add(shaped("copper_chest", new ItemStack(CHESTS[0]), "###", "#X#", "###",
                '#', "ingotCopper", 'X', Blocks.CHEST));
        recipes.add(shaped("copper_lantern", new ItemStack(LANTERNS[0]), "###", "#X#", "###",
                '#', "nuggetCopper", 'X', TORCH));
        recipes.add(shaped("copper_torch", new ItemStack(TORCH, 4), "C", "X", "#",
                'C', "nuggetCopper", 'X', Ingredient.fromStacks(new ItemStack(Items.COAL),
                        new ItemStack(Items.COAL, 1, 1)), '#', Items.STICK));
        Item copperDoor = ForgeRegistries.ITEMS.getValue(DOORS[0].getRegistryName());
        recipes.add(shaped("copper_door", new ItemStack(copperDoor, 3), "##", "##", "##",
                '#', "ingotCopper"));
        recipes.add(shaped("copper_trapdoor", new ItemStack(TRAPDOORS[0][0]), "##", "##", '#', "ingotCopper"));
        recipes.add(shaped("copper_bars", new ItemStack(BARS[0], 16), "###", "###", '#', "ingotCopper"));
        recipes.add(shaped("copper_chain", new ItemStack(CHAINS[0]), "N", "I", "N",
                'I', "ingotCopper", 'N', "nuggetCopper"));
        recipes.add(new ShapelessOreRecipe(null, new ItemStack(NUGGET, 9), "ingotCopper")
                .setRegistryName(NUGGET.getRegistryName()));
        ItemStack ingot = FFDModernItemLookup.resolve("minecraft:copper_ingot");
        if (!ingot.isEmpty()) {
            recipes.add(shaped("copper_ingot_from_nuggets", ingot, "###", "###", "###", '#', "nuggetCopper"));
        }
        for (int stage = 0; stage < PREFIXES.length; stage++) {
            recipes.add(wax(CHESTS[stage], WAXED_CHESTS[stage]));
            recipes.add(wax(LANTERNS[stage], WAXED_LANTERNS[stage]));
            recipes.add(wax(BARS[stage], WAXED_BARS[stage], "_from_honeycomb"));
            recipes.add(wax(CHAINS[stage], WAXED_CHAINS[stage], "_from_honeycomb"));
            recipes.add(wax(GOLEM_STATUES[stage], WAXED_GOLEM_STATUES[stage], "_from_honeycomb"));
        }
    }

    public static IRecipe shaped(String path, ItemStack output, Object... inputs) {
        return new ShapedOreRecipe(null, output, inputs).setRegistryName(new ResourceLocation(FarmerFutureDelight.MODID, path));
    }

    public static IRecipe wax(Block input, Block output) {
        return wax(input, output, "");
    }

    public static IRecipe wax(Block input, Block output, String suffix) {
        return new ShapelessOreRecipe(null, new ItemStack(output), input, FFDItems.HONEYCOMB)
                .setRegistryName(FarmerFutureDelight.MODID, output.getRegistryName().getResourcePath() + suffix);
    }
}
