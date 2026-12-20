package xy177.farmersfuturedelight.compat.jei;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import mezz.jei.api.IGuiHelper;
import mezz.jei.api.IModRegistry;
import mezz.jei.api.gui.IDrawable;
import mezz.jei.api.gui.IGuiItemStackGroup;
import mezz.jei.api.gui.IRecipeLayout;
import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.ingredients.VanillaTypes;
import mezz.jei.api.recipe.IRecipeCategory;
import mezz.jei.api.recipe.IRecipeCategoryRegistration;
import mezz.jei.api.recipe.IRecipeWrapper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.Items;
import net.minecraft.item.ItemMonsterPlacer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDEntityLootTables;
import xy177.farmersfuturedelight.common.registry.FFDEntities;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.worldgen.FFDArchaeology;

final class FFDJeiLootCategory implements IRecipeCategory<FFDJeiLootCategory.Page> {
    private static final String LANG = "jei.farmers_future_delight.";
    private static final String DESERT_WELL = "archaeology_desert_well";
    private static final String DESERT_PYRAMID = "archaeology_desert_pyramid";
    private static final String OCEAN_RUINS = "archaeology_ocean_ruins";
    private static final String TRAIL_RUINS = "archaeology_trail_ruins";
    private static final String SNIFFER_DIGGING = "sniffer_digging";
    private static final String TRIAL_REWARDS = "trial_rewards";
    private static final String OMINOUS_TRIAL_REWARDS = "ominous_trial_rewards";
    private static final int COLUMNS = 3;
    private static final int ROW_HEIGHT = 18;
    private static final int ITEMS_PER_PAGE = COLUMNS * 6;
    private static final int VAULT_ROWS = 6;
    private static final int VAULT_ITEMS_PER_PAGE = COLUMNS * VAULT_ROWS;
    private static final int TEXT_COLOR = 0x404040;

    private final String category;
    private final IDrawable icon;
    private final IDrawable background;

    private FFDJeiLootCategory(IGuiHelper helper, String category, IDrawable icon) {
        this.category = category;
        this.icon = icon;
        boolean vault = TRIAL_REWARDS.equals(category) || OMINOUS_TRIAL_REWARDS.equals(category);
        this.background = vault ? helper.createBlankDrawable(166, VAULT_ROWS * ROW_HEIGHT + 10)
                : helper.createBlankDrawable(160, 125);
    }

    static void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper helper = registration.getJeiHelpers().getGuiHelper();
        if (FFDItems.isItemRegistered(FFDItems.BRUSH)) {
            registration.addRecipeCategories(
                    archaeology(helper, DESERT_WELL, "desert_well"),
                    archaeology(helper, DESERT_PYRAMID, "desert_pyramid"),
                    archaeology(helper, OCEAN_RUINS, "ocean_ruins"),
                    archaeology(helper, TRAIL_RUINS, "trail_ruins"));
        }
        if (ForgeRegistries.ENTITIES.containsKey(FFDEntities.SNIFFER_ID)) {
            registration.addRecipeCategories(new FFDJeiLootCategory(helper, SNIFFER_DIGGING,
                    helper.createDrawableIngredient(new ItemStack(FFDItems.SNIFFER_EGG))));
        }
        if (FFDItems.isItemRegistered(FFDItems.VAULT) && FFDItems.isItemRegistered(FFDItems.TRIAL_KEY)) {
            registration.addRecipeCategories(new FFDJeiLootCategory(helper, TRIAL_REWARDS,
                    helper.createDrawableIngredient(new ItemStack(FFDItems.VAULT))));
        }
        if (FFDItems.isItemRegistered(FFDItems.VAULT) && FFDItems.isItemRegistered(FFDItems.OMINOUS_TRIAL_KEY)) {
            registration.addRecipeCategories(new FFDJeiLootCategory(helper, OMINOUS_TRIAL_REWARDS,
                    helper.createDrawableIngredient(new ItemStack(FFDItems.VAULT))));
        }
    }

    public static FFDJeiLootCategory archaeology(IGuiHelper helper, String category, String iconName) {
        ResourceLocation texture = new ResourceLocation(FarmerFutureDelight.MODID,
                "textures/gui/jei/cherry_on/" + iconName + ".png");
        return new FFDJeiLootCategory(helper, category, helper.createDrawable(texture, 0, 0, 16, 16, 16, 16));
    }

    static void register(IModRegistry registry) {
        if (FFDItems.isItemRegistered(FFDItems.BRUSH)) {
            ItemStack sand = new ItemStack(FFDItems.SUSPICIOUS_SAND);
            ItemStack gravel = new ItemStack(FFDItems.SUSPICIOUS_GRAVEL);
            addPages(registry, DESERT_WELL, FFDArchaeology.DESERT_WELL_LOOT, sand, "");
            addPages(registry, DESERT_PYRAMID, FFDArchaeology.DESERT_PYRAMID_LOOT, sand, "");
            addPages(registry, OCEAN_RUINS, FFDArchaeology.WARM_OCEAN_RUIN_LOOT, sand, "warm");
            addPages(registry, OCEAN_RUINS, FFDArchaeology.COLD_OCEAN_RUIN_LOOT, gravel, "cold");
            addPages(registry, TRAIL_RUINS, FFDArchaeology.TRAIL_RUINS_COMMON_LOOT, gravel, "common");
            addPages(registry, TRAIL_RUINS, FFDArchaeology.TRAIL_RUINS_RARE_LOOT, gravel, "rare");
            ItemStack brush = new ItemStack(FFDItems.BRUSH);
            registry.addRecipeCatalyst(brush, uid(DESERT_WELL), uid(DESERT_PYRAMID), uid(OCEAN_RUINS), uid(TRAIL_RUINS));
        }
        if (ForgeRegistries.ENTITIES.containsKey(FFDEntities.SNIFFER_ID)) {
            ItemStack egg = new ItemStack(Items.SPAWN_EGG);
            ItemMonsterPlacer.applyEntityIdToItemStack(egg, FFDEntities.SNIFFER_ID);
            addPages(registry, SNIFFER_DIGGING, FFDEntityLootTables.SNIFFER_DIGGING, egg, "");
        }
        if (FFDItems.isItemRegistered(FFDItems.VAULT)) {
            ItemStack vault = new ItemStack(FFDItems.VAULT);
            if (FFDItems.isItemRegistered(FFDItems.TRIAL_KEY)) {
                ItemStack key = new ItemStack(FFDItems.TRIAL_KEY);
                addVaultRewards(registry, TRIAL_REWARDS, key, "");
                registry.addRecipeCatalyst(key, uid(TRIAL_REWARDS));
                registry.addRecipeCatalyst(vault, uid(TRIAL_REWARDS));
            }
            if (FFDItems.isItemRegistered(FFDItems.OMINOUS_TRIAL_KEY)) {
                ItemStack key = new ItemStack(FFDItems.OMINOUS_TRIAL_KEY);
                addVaultRewards(registry, OMINOUS_TRIAL_REWARDS, key, "_ominous");
                registry.addRecipeCatalyst(key, uid(OMINOUS_TRIAL_REWARDS));
                registry.addRecipeCatalyst(vault, uid(OMINOUS_TRIAL_REWARDS));
            }
        }
    }

    public static void addVaultRewards(IModRegistry registry, String category, ItemStack key, String suffix) {
        ResourceLocation table = new ResourceLocation(FarmerFutureDelight.MODID, "chests/trial_chambers/reward" + suffix);
        addPages(registry, category, key, "", FFDJeiLootTable.readVaultRewards(table), true);
    }

    public static void addPages(IModRegistry registry, String category, ResourceLocation table,
                                ItemStack source, String variant) {
        addPages(registry, category, source, variant, FFDJeiLootTable.read(table), false);
    }

    public static void addPages(IModRegistry registry, String category, ItemStack source, String variant,
                                 List<FFDJeiLootTable.Drop> drops, boolean vault) {
        List<Page> pages = new ArrayList<>();
        int pageSize = vault ? VAULT_ITEMS_PER_PAGE : ITEMS_PER_PAGE;
        int pageCount = (drops.size() + pageSize - 1) / pageSize;
        for (int start = 0; start < drops.size(); start += pageSize) {
            pages.add(new Page(source, variant, start / pageSize + 1, pageCount,
                    drops.subList(start, Math.min(start + pageSize, drops.size())), vault));
        }
        registry.addRecipes(pages, uid(category));
    }

    public static String uid(String category) {
        return FarmerFutureDelight.MODID + ":" + category;
    }

    @Override
    public String getUid() {
        return uid(category);
    }

    @Override
    public String getTitle() {
        return I18n.format(LANG + category);
    }

    @Override
    public String getModName() {
        return FarmerFutureDelight.NAME;
    }

    @Override
    public IDrawable getBackground() {
        return background;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayout layout, Page page, IIngredients ingredients) {
        IGuiItemStackGroup slots = layout.getItemStacks();
        for (int index = 0; index < page.drops.size(); index++) {
            slots.init(index, false, x(index), y(index));
            slots.set(index, page.drops.get(index).stack);
        }
    }

    public static int x(int index) {
        return index % COLUMNS * 55;
    }

    public static int y(int index) {
        return 5 + index / COLUMNS * ROW_HEIGHT;
    }

    static final class Page implements IRecipeWrapper {
        private final ItemStack source;
        private final String variant;
        private final int page;
        private final int pageCount;
        private final List<FFDJeiLootTable.Drop> drops;
        private final boolean vault;

        private Page(ItemStack source, String variant, int page, int pageCount, List<FFDJeiLootTable.Drop> drops,
                     boolean vault) {
            this.source = source;
            this.variant = variant;
            this.page = page;
            this.pageCount = pageCount;
            this.drops = drops;
            this.vault = vault;
        }

        @Override
        public void getIngredients(IIngredients ingredients) {
            ingredients.setInput(VanillaTypes.ITEM, source);
            List<ItemStack> outputs = new ArrayList<>(drops.size());
            for (FFDJeiLootTable.Drop drop : drops) outputs.add(drop.stack);
            ingredients.setOutputs(VanillaTypes.ITEM, outputs);
        }

        @Override
        public void drawInfo(Minecraft minecraft, int width, int height, int mouseX, int mouseY) {
            for (int index = 0; index < drops.size(); index++) {
                minecraft.fontRenderer.drawString(drops.get(index).chance, x(index) + 20, y(index) + 6, TEXT_COLOR);
            }
            if (vault) return;
            if (!variant.isEmpty()) {
                String label = I18n.format(LANG + "loot_" + variant);
                minecraft.fontRenderer.drawString(label, 0, 116, TEXT_COLOR);
            }
            if (pageCount > 1) {
                String pageNumber = String.format(Locale.ROOT, "%d/%d", page, pageCount);
                minecraft.fontRenderer.drawString(pageNumber, 142, 116, TEXT_COLOR);
            }
        }

        @Override
        public List<String> getTooltipStrings(int mouseX, int mouseY) {
            if (!variant.isEmpty() && mouseY >= 116 && mouseY < 125 && mouseX >= 0) {
                String label = I18n.format(LANG + "loot_" + variant);
                if (mouseX < Minecraft.getMinecraft().fontRenderer.getStringWidth(label)) {
                    return Collections.singletonList(source.getDisplayName());
                }
            }
            return Collections.emptyList();
        }
    }
}
