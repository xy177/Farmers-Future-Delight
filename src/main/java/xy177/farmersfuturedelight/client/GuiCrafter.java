package xy177.farmersfuturedelight.client;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Slot;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.inventory.ContainerCrafter;
import xy177.farmersfuturedelight.common.tile.TileEntityCrafter;

public final class GuiCrafter extends GuiContainer {
    private static final ResourceLocation BACKGROUND = texture("container/crafter.png");
    private static final ResourceLocation DISABLED = texture("sprites/container/crafter/disabled_slot.png");
    private static final ResourceLocation POWERED = texture("sprites/container/crafter/powered_redstone.png");
    private static final ResourceLocation UNPOWERED = texture("sprites/container/crafter/unpowered_redstone.png");
    private final InventoryPlayer player;
    private final TileEntityCrafter tile;
    private final ContainerCrafter crafter;

    public GuiCrafter(InventoryPlayer player, TileEntityCrafter tile) {
        super(new ContainerCrafter(player, tile));
        this.player = player;
        this.tile = tile;
        crafter = (ContainerCrafter) inventorySlots;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        super.drawScreen(mouseX, mouseY, partialTicks);
        Slot hovered = getSlotUnderMouse();
        if (hovered != null && hovered.slotNumber < TileEntityCrafter.SLOTS && !hovered.getHasStack()
                && !crafter.isDisabled(hovered.slotNumber) && !player.player.isSpectator()
                && player.getItemStack().isEmpty()) {
            drawHoveringText(I18n.format("gui.togglable_slot"), mouseX, mouseY);
        } else {
            renderHoveredToolTip(mouseX, mouseY);
        }
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        GlStateManager.color(1, 1, 1, 1);
        mc.getTextureManager().bindTexture(BACKGROUND);
        drawTexturedModalRect(guiLeft, guiTop, 0, 0, xSize, ySize);
        mc.getTextureManager().bindTexture(crafter.isPowered() ? POWERED : UNPOWERED);
        Gui.drawModalRectWithCustomSizedTexture(width / 2 + 9, height / 2 - 48, 0, 0, 16, 16, 16, 16);
        mc.getTextureManager().bindTexture(DISABLED);
        for (int i = 0; i < TileEntityCrafter.SLOTS; i++) {
            if (!crafter.isDisabled(i)) continue;
            Slot slot = crafter.getSlot(i);
            Gui.drawModalRectWithCustomSizedTexture(guiLeft + slot.xPos - 1, guiTop + slot.yPos - 1,
                    0, 0, 18, 18, 18, 18);
        }
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        String title = tile.getDisplayName().getUnformattedText();
        fontRenderer.drawString(title, (xSize - fontRenderer.getStringWidth(title)) / 2, 6, 0x404040);
        fontRenderer.drawString(player.getDisplayName().getUnformattedText(), 8, 72, 0x404040);
    }

    @Override
    protected void handleMouseClick(Slot slot, int slotId, int button, ClickType type) {
        if (slotId >= 0 && slotId < TileEntityCrafter.SLOTS && slot != null && !slot.getHasStack()) {
            boolean disabled = crafter.isDisabled(slotId);
            boolean enable = disabled && (type == ClickType.PICKUP
                    || type == ClickType.SWAP && !player.getStackInSlot(button).isEmpty());
            boolean disable = !disabled && type == ClickType.PICKUP && player.getItemStack().isEmpty();
            if (enable || disable) {
                int action = slotId + (enable ? TileEntityCrafter.SLOTS : 0);
                if (crafter.enchantItem(player.player, action)) {
                    mc.playerController.sendEnchantPacket(crafter.windowId, action);
                }
            }
        }
        super.handleMouseClick(slot, slotId, button, type);
    }

    public static ResourceLocation texture(String name) {
        return new ResourceLocation(FarmerFutureDelight.MODID, "textures/gui/" + name);
    }
}
