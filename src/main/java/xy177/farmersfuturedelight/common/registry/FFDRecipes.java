package xy177.farmersfuturedelight.common.registry;

import net.minecraft.item.ItemStack;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLeaves;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraftforge.fml.common.registry.GameRegistry;
import xy177.farmersfuturedelight.common.FFDCompat;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.FFDFutureMcRecipes;

public final class FFDRecipes {
    public static void registerLeafLitterSmelting() {
        for (Block leaves : ForgeRegistries.BLOCKS.getValuesCollection()) {
            if (leaves instanceof BlockLeaves) {
                Item item = Item.getItemFromBlock(leaves);
                if (item != Items.AIR && FurnaceRecipes.instance()
                        .getSmeltingResult(new ItemStack(item, 1, OreDictionary.WILDCARD_VALUE)).isEmpty()) {
                    GameRegistry.addSmelting(new ItemStack(item, 1, OreDictionary.WILDCARD_VALUE),
                            new ItemStack(FFDItems.LEAF_LITTER), 0.1F);
                }
            }
        }
    }

    private FFDRecipes() {
    }

    public static void init() {
        FFDStoneDecor.registerSmelting();
        registerLeafLitterSmelting();
        if (FFDItems.isItemRegistered(FFDItems.CRACKED_NETHER_BRICKS)) {
            GameRegistry.addSmelting(net.minecraft.init.Blocks.NETHER_BRICK,
                    new ItemStack(FFDItems.CRACKED_NETHER_BRICKS), 0.1F);
        }
        addSmelting(FFDItems.NETHER_GOLD_ORE,new ItemStack(Items.GOLD_INGOT),1.0F);
        addSmelting(FFDItems.BASALT,FFDItems.SMOOTH_BASALT,.1F);
        addSmelting(FFDItems.RESIN_CLUMP, FFDItems.RESIN_BRICK, 0.1F);
        if (FFDItems.isBlackstoneEnabled()) {
            addSmelting(FFDItems.POLISHED_BLACKSTONE_BRICKS, FFDItems.CRACKED_POLISHED_BLACKSTONE_BRICKS, 0.1F);
        }
        FFDRawOreOreDictionaryCompat.register();
        FFDRawOreCompat.registerCraftingRecipes();
        if (FFDItems.isStrippedWoodEnabled()) {
            ItemStack charcoal = new ItemStack(Items.COAL, 1, 1);
            for (Item wood : FFDItems.WOOD_ITEMS) {
                addSmelting(wood, charcoal, 0.15F);
            }
            for (Item log : FFDItems.STRIPPED_LOG_ITEMS) {
                addSmelting(log, charcoal, 0.15F);
            }
            for (Item wood : FFDItems.STRIPPED_WOOD_ITEMS) {
                addSmelting(wood, charcoal, 0.15F);
            }
            for (FFDCustomStrippedWoods.Entry entry : FFDCustomStrippedWoods.entries()) {
                ItemStack sourceOutput = FurnaceRecipes.instance().getSmeltingResult(entry.sourceStack());
                if (ItemStack.areItemsEqual(sourceOutput, charcoal)) {
                    addSmelting(entry.logItem(), charcoal, 0.15F);
                    addSmelting(entry.woodItem(), charcoal, 0.15F);
                }
            }
        }
        if (FFDItems.isKelpEnabled()) {
            addSmelting(FFDItems.KELP, FFDItems.DRIED_KELP, 0.1F);
        }
        if (FFDItems.isSeaPickleEnabled()) {
            ItemStack pickle = FFDItems.effectiveStack(FFDItems.SEA_PICKLE);
            if (!pickle.isEmpty()) {
                GameRegistry.addSmelting(pickle,
                        new ItemStack(Items.DYE, 1, EnumDyeColor.LIME.getDyeDamage()), 0.1F);
            }
        }
        if (FFDItems.isDeepslateEnabled()) {
            addSmelting(FFDItems.COBBLED_DEEPSLATE, FFDItems.DEEPSLATE, 0.1F);
            addSmelting(FFDItems.DEEPSLATE_BRICKS, FFDItems.CRACKED_DEEPSLATE_BRICKS, 0.1F);
            addSmelting(FFDItems.DEEPSLATE_TILES, FFDItems.CRACKED_DEEPSLATE_TILES, 0.1F);
            addSmelting(FFDItems.DEEPSLATE_COAL_ORE, new ItemStack(Items.COAL), 0.1F);
            addSmelting(FFDItems.DEEPSLATE_IRON_ORE, new ItemStack(Items.IRON_INGOT), 0.7F);
            addSmelting(FFDItems.DEEPSLATE_GOLD_ORE, new ItemStack(Items.GOLD_INGOT), 1.0F);
            addSmelting(FFDItems.DEEPSLATE_REDSTONE_ORE, new ItemStack(Items.REDSTONE), 0.7F);
            addSmelting(FFDItems.DEEPSLATE_LAPIS_ORE, new ItemStack(Items.DYE, 1,
                    net.minecraft.item.EnumDyeColor.BLUE.getDyeDamage()), 0.2F);
            addSmelting(FFDItems.DEEPSLATE_DIAMOND_ORE, new ItemStack(Items.DIAMOND), 1.0F);
            addSmelting(FFDItems.DEEPSLATE_EMERALD_ORE, new ItemStack(Items.EMERALD), 1.0F);
        }
        if (FFDItems.isRawOreEnabled()) {
            for (int i = 0; i < FFDRawOres.NAMES.length; i++) {
                if (!FFDRawOres.isCopper(FFDRawOres.NAMES[i])) {
                    addRawOreSmelting(i);
                }
            }
        }
        if (FFDItems.isCopperEnabled()) {
            ItemStack copper = FFDItems.effectiveStack(FFDItems.COPPER_INGOT,
                    FFDConfig.furnaceOutputAmount);
            addSmelting(FFDItems.RAW_COPPER, copper, 0.7F);
            addRawBlockSmelting(2, FFDItems.effectiveStack(FFDItems.COPPER_BLOCK));
            addSmelting(FFDItems.COPPER_ORE, FFDItems.COPPER_INGOT, 0.7F);
            if (FFDItems.isDeepslateEnabled()) {
                addSmelting(FFDItems.DEEPSLATE_COPPER_ORE, FFDItems.COPPER_INGOT, 0.7F);
            }
        }
        addCustomRawOreSmelting();
        FFDFutureMcRecipes.register();
    }

    public static void addSmelting(net.minecraft.item.Item input,
                                    net.minecraft.item.Item output, float experience) {
        if (FFDItems.isItemRegistered(output)) {
            addSmelting(input, new ItemStack(output), experience);
        }
    }

    public static void addSmelting(net.minecraft.item.Item input,
                                    ItemStack output, float experience) {
        if (input != null && FFDItems.isItemRegistered(input) && output != null && !output.isEmpty()) {
            GameRegistry.addSmelting(new ItemStack(input), output, experience);
        }
    }

    public static void addRawOreSmelting(int index) {
        net.minecraft.item.Item raw = FFDItems.RAW_ORE_ITEMS[index];
        if (!FFDItems.isItemRegistered(raw)) {
            return;
        }
        String name = FFDRawOres.NAMES[index];
        ItemStack output;
        if ("iron".equals(name)) {
            output = new ItemStack(Items.IRON_INGOT);
        } else if ("gold".equals(name)) {
            output = new ItemStack(Items.GOLD_INGOT);
        } else if ("copper".equals(name)) {
            output = FFDItems.effectiveStack(FFDItems.COPPER_INGOT);
        } else {
            output = firstOreStack(FFDRawOres.refinedOreNames(name));
        }
        if (output.isEmpty()) {
            return;
        }
        output.setCount(FFDConfig.furnaceOutputAmount);
        addSmelting(raw, output, "gold".equals(name) ? 1.0F : 0.7F);
        addRawBlockSmelting(index, refinedBlockStack(name));
    }

    public static ItemStack firstOreStack(String[] names) {
        for (String name : names) {
            ItemStack stack = FFDCompat.firstOreDictionaryStack(name);
            if (!stack.isEmpty()) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    public static ItemStack refinedBlockStack(String name) {
        if ("iron".equals(name)) {
            return new ItemStack(net.minecraft.init.Blocks.IRON_BLOCK);
        }
        if ("gold".equals(name)) {
            return new ItemStack(net.minecraft.init.Blocks.GOLD_BLOCK);
        }
        String[] refinedNames = FFDRawOres.refinedOreNames(name);
        for (String refinedName : refinedNames) {
            String suffix = refinedName.startsWith("ingot")
                    ? refinedName.substring("ingot".length()) : FFDRawOres.capitalize(name);
            ItemStack stack = FFDCompat.firstOreDictionaryStack("block" + suffix);
            if (!stack.isEmpty()) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    public static void addRawBlockSmelting(int index, ItemStack output) {
        if (!FFDConfig.rawBlockSmelt || output.isEmpty()
                || !FFDItems.isItemRegistered(FFDItems.RAW_ORE_BLOCK_ITEMS[index])) {
            return;
        }
        GameRegistry.addSmelting(new ItemStack(FFDItems.RAW_ORE_BLOCK_ITEMS[index]),
                output, "gold".equals(FFDRawOres.NAMES[index]) ? 1.0F : 0.7F);
    }

    public static void addCustomRawOreSmelting() {
        for (FFDCustomRawOres.Entry entry : FFDCustomRawOres.entries()) {
            ItemStack raw = entry.rawStack();
            ItemStack output = entry.resolveSmeltResult();
            if (raw.isEmpty() || output.isEmpty()) {
                continue;
            }
            output.setCount(FFDConfig.furnaceOutputAmount);
            GameRegistry.addSmelting(raw, output, 0.7F);
            if (FFDConfig.rawBlockSmelt) {
                ItemStack rawBlock = entry.blockStack();
                ItemStack refinedBlock = entry.resolveRefinedBlock();
                if (!rawBlock.isEmpty() && !refinedBlock.isEmpty()) {
                    GameRegistry.addSmelting(rawBlock, refinedBlock, 0.7F);
                }
            }
        }
    }
}
