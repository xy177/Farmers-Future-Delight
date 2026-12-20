package xy177.farmersfuturedelight.compat.jei;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.IModRegistry;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.recipe.IRecipeCategoryRegistration;
import mezz.jei.api.recipe.transfer.IRecipeTransferInfo;
import mezz.jei.api.ingredients.VanillaTypes;
import net.minecraft.block.Block;
import net.minecraft.init.Items;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import xy177.farmersfuturedelight.api.WorkstationRecipes;
import xy177.farmersfuturedelight.client.GuiLoom;
import xy177.farmersfuturedelight.client.GuiCrafter;
import xy177.farmersfuturedelight.client.GuiSmithingTable;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.inventory.ContainerCrafter;
import xy177.farmersfuturedelight.common.inventory.ContainerCookingFurnace;
import xy177.farmersfuturedelight.common.inventory.ContainerSmithingTable;
import xy177.farmersfuturedelight.common.item.ItemArmorTrimTemplate;
import xy177.farmersfuturedelight.common.registry.FFDArmorTrims;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.tile.TileEntityCrafter;

@JEIPlugin
public final class FFDJeiPlugin implements IModPlugin {
    static final String SMITHING = "smithing";
    static final String ARMOR_TRIMS = "armor_trims";
    private final Map<String, FFDJeiCategory> categories = new LinkedHashMap<>();

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        categories.clear();
        category(registration, SMITHING, FFDBlocks.SMITHING_TABLE);
        if (FFDConfig.separateSmithingTrimRecipes && categories.containsKey(SMITHING)) {
            ItemArmorTrimTemplate icon = FFDArmorTrims.items()[0];
            categories.put(ARMOR_TRIMS, new FFDJeiCategory(registration.getJeiHelpers().getGuiHelper(),
                    ARMOR_TRIMS, new ItemStack(icon)));
        }
        category(registration, "smoking", FFDBlocks.SMOKER);
        category(registration, "blasting", FFDBlocks.BLAST_FURNACE);
        category(registration, "campfire_cooking", FFDItems.isBlockRegistered(FFDBlocks.CAMPFIRE)
                ? FFDBlocks.CAMPFIRE : FFDBlocks.SOUL_CAMPFIRE);
        category(registration, "stonecutting", FFDBlocks.STONECUTTER);
        category(registration, "composting", FFDBlocks.COMPOSTER);
        category(registration, "loom", FFDBlocks.LOOM);
        FFDJeiCategory trades = new FFDJeiCategory(registration.getJeiHelpers().getGuiHelper(),
                "trades", new ItemStack(Items.EMERALD));
        categories.put("trades", trades);
        FFDJeiCategory professions = new FFDJeiCategory(registration.getJeiHelpers().getGuiHelper(),
                "professions", new ItemStack(Items.EMERALD));
        categories.put("professions", professions);
        registration.addRecipeCategories(categories.values().toArray(new FFDJeiCategory[0]));
        FFDJeiLootCategory.registerCategories(registration);
    }

    public void category(IRecipeCategoryRegistration registration, String name, Block block) {
        if (FFDItems.isBlockRegistered(block)) {
            categories.put(name, new FFDJeiCategory(registration.getJeiHelpers().getGuiHelper(), name,
                    new ItemStack(block)));
        }
    }

    @Override
    public void register(IModRegistry registry) {
        mezz.jei.api.recipe.IStackHelper stacks = registry.getJeiHelpers().getStackHelper();
        register(registry, "smoking", FFDJeiRecipes.workstation(WorkstationRecipes.Type.SMOKING, stacks), FFDBlocks.SMOKER);
        register(registry, "blasting", FFDJeiRecipes.workstation(WorkstationRecipes.Type.BLASTING, stacks), FFDBlocks.BLAST_FURNACE);
        register(registry, "campfire_cooking", FFDJeiRecipes.workstation(WorkstationRecipes.Type.CAMPFIRE_COOKING, stacks),
                FFDItems.isBlockRegistered(FFDBlocks.CAMPFIRE) ? FFDBlocks.CAMPFIRE : FFDBlocks.SOUL_CAMPFIRE);
        if (categories.containsKey("campfire_cooking") && FFDItems.isItemRegistered(FFDItems.CAMPFIRE)
                && FFDItems.isItemRegistered(FFDItems.SOUL_CAMPFIRE)) {
            registry.addRecipeCatalyst(new ItemStack(FFDItems.SOUL_CAMPFIRE), uid("campfire_cooking"));
        }
        register(registry, "stonecutting", FFDJeiRecipes.workstation(WorkstationRecipes.Type.STONECUTTING, stacks), FFDBlocks.STONECUTTER);
        if (categories.containsKey(SMITHING)) {
            register(registry, SMITHING, FFDJeiRecipes.workstation(WorkstationRecipes.Type.SMITHING, stacks),
                    FFDBlocks.SMITHING_TABLE);
            String trimCategory = categories.containsKey(ARMOR_TRIMS) ? ARMOR_TRIMS : SMITHING;
            ItemStack smithingTable = new ItemStack(FFDBlocks.SMITHING_TABLE);
            if (ARMOR_TRIMS.equals(trimCategory)) registry.addRecipeCatalyst(smithingTable, uid(trimCategory));
            registry.addRecipeRegistryPlugin(new FFDJeiTrimRecipes(uid(trimCategory), smithingTable, stacks));
        }
        register(registry, "composting", FFDJeiRecipes.composting(), FFDBlocks.COMPOSTER);
        register(registry, "loom", FFDJeiRecipes.loom(), FFDBlocks.LOOM);
        register(registry, "trades", FFDJeiRecipes.trades(), null);
        register(registry, "professions", FFDJeiRecipes.professions(), null);
        FFDJeiLootCategory.register(registry);
        for (ItemArmorTrimTemplate item : FFDArmorTrims.items()) {
            FFDArmorTrims.Template template = FFDArmorTrims.getTemplate(item.pattern);
            registry.addIngredientInfo(new ItemStack(item), VanillaTypes.ITEM,
                    "jei.farmers_future_delight.armor_trim.source." + template.source);
        }
        if (categories.containsKey("smoking")) {
            registry.getRecipeTransferRegistry().addRecipeTransferHandler(new CookingTransfer(true, false));
            registry.addRecipeCatalyst(new ItemStack(FFDBlocks.SMOKER), "minecraft.fuel");
        }
        if (categories.containsKey("blasting")) {
            registry.getRecipeTransferRegistry().addRecipeTransferHandler(new CookingTransfer(false, false));
            registry.addRecipeCatalyst(new ItemStack(FFDBlocks.BLAST_FURNACE), "minecraft.fuel");
        }
        if (categories.containsKey("smoking") || categories.containsKey("blasting")) {
            registry.getRecipeTransferRegistry().addRecipeTransferHandler(new CookingTransfer(false, true));
        }
        if (categories.containsKey(SMITHING)) {
            String[] smithingCategories = categories.containsKey(ARMOR_TRIMS)
                    ? new String[]{uid(SMITHING), uid(ARMOR_TRIMS)} : new String[]{uid(SMITHING)};
            for (String category : smithingCategories) {
                registry.getRecipeTransferRegistry().addRecipeTransferHandler(ContainerSmithingTable.class,
                        category, 0, 3, 4, 36);
            }
            registry.addRecipeClickArea(GuiSmithingTable.class, 65, 46, 28, 21, smithingCategories);
        }
        if (categories.containsKey("loom")) {
            registry.addRecipeClickArea(GuiLoom.class, 138, 8, 26, 42, uid("loom"));
        }
        if (FFDItems.isItemRegistered(FFDItems.CRAFTER)) {
            registry.addRecipeCatalyst(new ItemStack(FFDItems.CRAFTER), "minecraft.crafting");
            registry.addRecipeClickArea(GuiCrafter.class, 92, 31, 30, 24, "minecraft.crafting");
            registry.getRecipeTransferRegistry().addRecipeTransferHandler(ContainerCrafter.class,
                    "minecraft.crafting", 0, TileEntityCrafter.SLOTS, TileEntityCrafter.SLOTS, 36);
        }
    }

    public void register(IModRegistry registry, String name, List<FFDJeiRecipe> recipes, Block catalyst) {
        if (!categories.containsKey(name)) return;
        registry.addRecipes(recipes, uid(name));
        if (catalyst != null) registry.addRecipeCatalyst(new ItemStack(catalyst), uid(name));
    }

    public static String uid(String name) {
        return "farmers_future_delight:" + name;
    }

    private static final class CookingTransfer implements IRecipeTransferInfo<ContainerCookingFurnace> {
        private final boolean smoking;
        private final boolean fuel;

        private CookingTransfer(boolean smoking, boolean fuel) {
            this.smoking = smoking;
            this.fuel = fuel;
        }

        @Override
        public Class<ContainerCookingFurnace> getContainerClass() {
            return ContainerCookingFurnace.class;
        }

        @Override
        public String getRecipeCategoryUid() {
            return fuel ? "minecraft.fuel" : uid(smoking ? "smoking" : "blasting");
        }

        @Override
        public boolean canHandle(ContainerCookingFurnace container) {
            return fuel || container.getFurnace().isSmoking() == smoking;
        }

        @Override
        public List<Slot> getRecipeSlots(ContainerCookingFurnace container) {
            return java.util.Collections.singletonList(container.getSlot(fuel ? 1 : 0));
        }

        @Override
        public List<Slot> getInventorySlots(ContainerCookingFurnace container) {
            return new ArrayList<>(container.inventorySlots.subList(3, 39));
        }
    }
}
