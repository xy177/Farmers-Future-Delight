package xy177.farmersfuturedelight.common.registry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockColored;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDEnumValues;
import xy177.farmersfuturedelight.common.block.BlockFutureSlab;
import xy177.farmersfuturedelight.common.block.BlockFutureStairs;
import xy177.farmersfuturedelight.common.block.BlockStrawBed;
import xy177.farmersfuturedelight.common.item.ItemCushion;
import xy177.farmersfuturedelight.common.item.ItemStrawBed;

public final class FFDCampingContent {
    public static final BlockStrawBed STRAW_BED = new BlockStrawBed();
    public static final Item STRAW_BED_ITEM = new ItemStrawBed(STRAW_BED);
    private static final Item[] CUSHIONS = new Item[FFDEnumValues.DYE_COUNT];
    private static final Forms[] WOOL = new Forms[FFDEnumValues.DYE_COUNT];
    private static final Forms[] CONCRETE = new Forms[FFDEnumValues.DYE_COUNT];

    static {
        for (int dyeIndex = 0; dyeIndex < FFDEnumValues.DYE_COUNT; dyeIndex++) {
            EnumDyeColor color = FFDEnumValues.dyeColor(dyeIndex);
            int index = color.getMetadata();
            String name = colorName(color);
            CUSHIONS[index] = new ItemCushion(color, name + "_cushion");
            WOOL[index] = new Forms(Blocks.WOOL, color, name + "_wool", SoundType.CLOTH, .8F, null);
            CONCRETE[index] = new Forms(Blocks.CONCRETE, color, name + "_concrete", SoundType.STONE, 1.8F, "pickaxe");
        }
    }

    private FFDCampingContent() {}

    public static String colorName(EnumDyeColor color) {
        return color == EnumDyeColor.SILVER ? "light_gray" : color.getName();
    }

    public static Item cushion(EnumDyeColor color) {
        return CUSHIONS[color.getMetadata()];
    }

    public static Item concreteStairs(EnumDyeColor color) {
        return CONCRETE[color.getMetadata()].stairsItem;
    }

    public static Item concreteSlab(EnumDyeColor color) {
        return CONCRETE[color.getMetadata()].slabItem;
    }

    public static List<Block> blocks() {
        List<Block> blocks = new ArrayList<>();
        blocks.add(STRAW_BED);
        for (int i = 0; i < FFDEnumValues.DYE_COUNT; i++) {
            WOOL[i].addBlocks(blocks);
            CONCRETE[i].addBlocks(blocks);
        }
        return blocks;
    }

    public static List<Item> items() {
        List<Item> items = new ArrayList<>();
        items.add(STRAW_BED_ITEM);
        Collections.addAll(items, CUSHIONS);
        for (int i = 0; i < FFDEnumValues.DYE_COUNT; i++) {
            WOOL[i].addItems(items);
            CONCRETE[i].addItems(items);
        }
        return items;
    }

    public static boolean isWoolShape(Block block) {
        if (block.getMaterial(block.getDefaultState()) != Material.CLOTH) return false;
        for (Forms form : WOOL) {
            if (block == form.stairs || block == form.slab || block == form.doubleSlab) return true;
        }
        return false;
    }

    public static void registerFireInfo() {
        for (Forms form : WOOL) {
            FFDRegistryEvents.setFireInfoIfRegistered(form.stairs, 30, 60);
            FFDRegistryEvents.setFireInfoIfRegistered(form.slab, 30, 60);
            FFDRegistryEvents.setFireInfoIfRegistered(form.doubleSlab, 30, 60);
        }
        FFDRegistryEvents.setFireInfoIfRegistered(STRAW_BED, 30, 60);
    }

    public static void addRecipes(List<IRecipe> recipes) {
        recipes.add(shaped(null, new ItemStack(STRAW_BED_ITEM, 4), "###", '#', Blocks.HAY_BLOCK));
        for (int dyeIndex = 0; dyeIndex < FFDEnumValues.DYE_COUNT; dyeIndex++) {
            EnumDyeColor color = FFDEnumValues.dyeColor(dyeIndex);
            int index = color.getMetadata();
            Item cushion = CUSHIONS[index];
            if (FFDItems.isItemRegistered(WOOL[index].slabItem)) {
                recipes.add(shaped("cushion", new ItemStack(cushion), "###", '#', WOOL[index].slabItem));
            }
            WOOL[index].addRecipes(recipes, "woolen");
            CONCRETE[index].addRecipes(recipes, "concrete");
            Ingredient dye = FFDRegistryEvents.dyeIngredient(color);
            List<ItemStack> otherCushions = new ArrayList<>();
            List<ItemStack> otherWoolStairs = new ArrayList<>();
            List<ItemStack> otherWoolSlabs = new ArrayList<>();
            for (int otherOrdinal = 0; otherOrdinal < FFDEnumValues.DYE_COUNT; otherOrdinal++) {
                EnumDyeColor other = FFDEnumValues.dyeColor(otherOrdinal);
                if (other == color) continue;
                int otherIndex = other.getMetadata();
                addColor(otherCushions, CUSHIONS[otherIndex]);
                addColor(otherWoolStairs, WOOL[otherIndex].stairsItem);
                addColor(otherWoolSlabs, WOOL[otherIndex].slabItem);
            }
            if (!otherCushions.isEmpty()) recipes.add(dye(cushion, "cushion_dye", dye, otherCushions));
            if (!otherWoolStairs.isEmpty()) recipes.add(dye(WOOL[index].stairsItem, "wool_stairs", dye, otherWoolStairs));
            if (!otherWoolSlabs.isEmpty()) recipes.add(dye(WOOL[index].slabItem, "wool_slabs", dye, otherWoolSlabs));
        }
    }

    private static void addColor(List<ItemStack> colors, Item item) {
        if (FFDItems.isItemRegistered(item)) colors.add(new ItemStack(item));
    }

    public static IRecipe shaped(String group, ItemStack output, Object... ingredients) {
        ResourceLocation id = output.getItem().getRegistryName();
        return new ShapedOreRecipe(group == null ? null : new ResourceLocation(FarmerFutureDelight.MODID, group),
                output, ingredients).setRegistryName(id);
    }

    public static IRecipe dye(Item item, String group, Ingredient dye, List<ItemStack> previousColors) {
        return new ShapelessOreRecipe(new ResourceLocation(FarmerFutureDelight.MODID, group), new ItemStack(item),
                dye, Ingredient.fromStacks(previousColors.toArray(new ItemStack[0])))
                .setRegistryName(FarmerFutureDelight.MODID, "dye_" + item.getRegistryName().getResourcePath());
    }

    private static final class Forms {
        final Block base;
        final EnumDyeColor color;
        final BlockFutureStairs stairs;
        final BlockFutureSlab.Half slab;
        final BlockFutureSlab.Double doubleSlab;
        final Item stairsItem;
        final Item slabItem;

        Forms(Block base, EnumDyeColor color, String name, SoundType sound, float strength, String tool) {
            this.base = base;
            this.color = color;
            IBlockState model = base.getDefaultState().withProperty(BlockColored.COLOR, color);
            Material material = model.getMaterial();
            float resistance = strength * 5.0F / 3.0F;
            stairs = new BlockFutureStairs(name + "_stairs", model, sound, strength, resistance, tool);
            MapColor mapColor = MapColor.getBlockColor(color);
            slab = new BlockFutureSlab.Half(name + "_slab", sound, material, mapColor);
            doubleSlab = new BlockFutureSlab.Double(name + "_double_slab", sound, slab, material, mapColor);
            for (Block block : new Block[]{slab, doubleSlab}) {
                block.setHardness(strength).setResistance(resistance).setHarvestLevel(tool, 0);
            }
            stairsItem = FFDItems.blockItem(stairs);
            slabItem = FFDItems.slabItem(slab, doubleSlab);
        }

        void addBlocks(List<Block> blocks) {
            Collections.addAll(blocks, stairs, slab, doubleSlab);
        }

        void addItems(List<Item> items) {
            Collections.addAll(items, stairsItem, slabItem);
        }

        void addRecipes(List<IRecipe> recipes, String group) {
            ItemStack input = new ItemStack(base, 1, color.getMetadata());
            recipes.add(shaped(group + "_stairs", new ItemStack(stairsItem, 4), "#  ", "## ", "###", '#', input));
            recipes.add(shaped(group + "_slab", new ItemStack(slabItem, 6), "###", '#', input));
        }
    }
}

