package xy177.farmersfuturedelight.client;

import java.io.IOException;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

public final class GuiModernCreativeInventory extends GuiContainerCreative {
    private long layoutGeneration = -1;
    private CreativeTabs selectedTabSnapshot;

    public GuiModernCreativeInventory(EntityPlayer player) {
        super(player);
    }

    public static void restoreSelection(CreativeTabs[] previousTabs) {
        int selected = selectedTabIndex;
        CreativeTabs tab = selected >= 0 && selected < previousTabs.length ? previousTabs[selected] : null;
        selectedTabIndex = tab == null ? -1 : tab.getTabIndex();
    }

    @Override
    public void initGui() {
        if (layoutGeneration < 0) FFDCreativeInventory.initialize(this::initializeLayout);
        else initializeLayout();
    }

    public void initializeLayout() {
        tabPage = Math.max(0, Math.min(page(), FFDCreativeInventory.maxPage()));
        if (!selectedTabVisible()) selectedTabIndex = FFDCreativeInventory.firstTab(page()).getTabIndex();
        super.initGui();
        selectedTabSnapshot = selectedTab();
        synchronizeLayout();
    }

    @Override
    public void updateScreen() {
        if (layoutGeneration != FFDCreativeInventory.tabSnapshotGeneration()) synchronizeLayout();
        super.updateScreen();
        selectedTabSnapshot = selectedTab();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        if (layoutGeneration != FFDCreativeInventory.tabSnapshotGeneration()) synchronizeLayout();
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    public CreativeTabs selectedTab() {
        int selected = getSelectedTabIndex();
        return selected >= 0 && selected < CreativeTabs.CREATIVE_TAB_ARRAY.length
                ? CreativeTabs.CREATIVE_TAB_ARRAY[selected] : null;
    }

    public boolean selectedTabVisible() {
        return FFDCreativeInventory.pageOf(selectedTab()) >= 0;
    }

    public void synchronizeLayout() {
        int pages = FFDCreativeInventory.maxPage();
        maxPages = pages;
        tabPage = Math.max(0, Math.min(page(), pages));
        if (!selectedTabVisible()) setCurrentCreativeTab(FFDCreativeInventory.firstTab(page()));
        else if (selectedTabSnapshot != selectedTab()) setCurrentCreativeTab(selectedTab());
        selectedTabSnapshot = selectedTab();
        buttonList.removeIf(button -> button.id == 101 || button.id == 102);
        if (pages > 0) {
            buttonList.add(new GuiButton(101, guiLeft, guiTop - 50, 20, 20, "<"));
            buttonList.add(new GuiButton(102, guiLeft + xSize - 20, guiTop - 50, 20, 20, ">"));
        }
        layoutGeneration = FFDCreativeInventory.tabSnapshotGeneration();
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (layoutGeneration != FFDCreativeInventory.tabSnapshotGeneration()) synchronizeLayout();
        super.actionPerformed(button);
    }

    public int page() {
        return tabPage;
    }

    public static int column(CreativeTabs tab) {
        if (!FFDCreativeInventory.modern() && FFDCreativeInventory.pageOf(tab) == 0) return tab.getTabColumn();
        int index = FFDCreativeInventory.modernIndex(tab);
        if (index >= 0) return index < 5 ? index : index - 5;
        if (tab == CreativeTabs.HOTBAR) return 5;
        if (tab == CreativeTabs.SEARCH || tab == CreativeTabs.INVENTORY) return 6;
        int extra = FFDCreativeInventory.extraIndex(tab);
        return extra < 0 ? -1 : extra % 5;
    }

    public static boolean top(CreativeTabs tab) {
        if (!FFDCreativeInventory.modern() && FFDCreativeInventory.pageOf(tab) == 0) return tab.isTabInFirstRow();
        int index = FFDCreativeInventory.modernIndex(tab);
        if (index >= 0) return index < 5;
        if (tab == CreativeTabs.HOTBAR || tab == CreativeTabs.SEARCH) return true;
        if (tab == CreativeTabs.INVENTORY) return false;
        int extra = FFDCreativeInventory.extraIndex(tab);
        return extra >= 0 && extra % 10 < 5;
    }

    public boolean visible(CreativeTabs tab) {
        return FFDCreativeInventory.pageOf(tab) >= 0 && (tab == CreativeTabs.SEARCH || tab == CreativeTabs.INVENTORY
                || FFDCreativeInventory.pageOf(tab) == page());
    }

    public int tabX(CreativeTabs tab) {
        int column = column(tab);
        if (!FFDCreativeInventory.modern()) {
            return tab.isAlignedRight() ? xSize - 28 * (6 - column) + 2 : column * 29;
        }
        return column >= 5 ? xSize - 27 * (7 - column) + 1 : column * 27;
    }

    @Override
    protected boolean isMouseOverTab(CreativeTabs tab, int mouseX, int mouseY) {
        if (!visible(tab)) return false;
        int x = tabX(tab);
        int y = top(tab) ? -32 : ySize;
        return mouseX >= x && mouseX <= x + (FFDCreativeInventory.modern() ? 26 : 28)
                && mouseY >= y && mouseY <= y + 32;
    }

    @Override
    protected boolean renderCreativeInventoryHoveringText(CreativeTabs tab, int mouseX, int mouseY) {
        if (!visible(tab)) return false;
        int x = tabX(tab);
        int y = top(tab) ? -32 : ySize;
        if (!isPointInRegion(x + 3, y + 3, FFDCreativeInventory.modern() ? 21 : 23, 27, mouseX, mouseY)) return false;
        drawHoveringText(net.minecraft.client.resources.I18n.format(tab.getTranslatedTabLabel()), mouseX, mouseY);
        return true;
    }

    @Override
    protected void drawTab(CreativeTabs tab) {
        if (!visible(tab)) return;
        boolean selected = tab.getTabIndex() == getSelectedTabIndex();
        boolean top = top(tab);
        int column = column(tab);
        boolean modern = FFDCreativeInventory.modern();
        int x = guiLeft + tabX(tab) - (!modern && tab.isAlignedRight() ? 2 : 0);
        int y = guiTop + (top ? -28 : ySize - 4);
        int textureX = (modern ? column == 0 ? 0 : column == 6 ? 5 : 1 : column) * 28;
        int textureY = (selected ? 32 : 0) + (top ? 0 : 64);
        GlStateManager.disableLighting();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableBlend();
        drawScaledCustomSizeModalRect(x, y, textureX, textureY, 28, 32, modern ? 26 : 28, 32, 256, 256);
        zLevel = 100;
        itemRender.zLevel = 100;
        GlStateManager.enableLighting();
        GlStateManager.enableRescaleNormal();
        ItemStack icon = tab.getIconItemStack();
        itemRender.renderItemAndEffectIntoGUI(icon, x + (modern ? 5 : 6), y + (top ? 9 : 7));
        itemRender.renderItemOverlays(fontRenderer, icon, x + (modern ? 5 : 6), y + (top ? 9 : 7));
        GlStateManager.disableLighting();
        itemRender.zLevel = 0;
        zLevel = 0;
    }
}
