package xy177.farmersfuturedelight.client;

import java.util.List;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.inventory.ContainerJukeboxPlaylist;

public final class GuiJukeboxPlaylist extends GuiContainer {
    private static final ResourceLocation TEXTURE = new ResourceLocation(FarmerFutureDelight.MODID,
            "textures/gui/jukebox_playlist.png");
    private final EntityPlayer player;
    private final TileEntityChest chest;

    public GuiJukeboxPlaylist(EntityPlayer player, TileEntityChest chest) {
        super(new ContainerJukeboxPlaylist(player, chest, null));
        ySize = 168;
        this.player = player;
        this.chest = chest;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        super.drawScreen(mouseX, mouseY, partialTicks);
        renderHoveredToolTip(mouseX, mouseY);
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        GlStateManager.color(1, 1, 1, 1);
        mc.getTextureManager().bindTexture(TEXTURE);
        drawTexturedModalRect(guiLeft, guiTop, 0, 0, xSize, 71);
        drawTexturedModalRect(guiLeft, guiTop + 71, 0, 126, xSize, 96);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        fontRenderer.drawString(chest.getDisplayName().getUnformattedText(), 8, 6, 4210752);
        fontRenderer.drawString(player.inventory.getDisplayName().getUnformattedText(), 8, 74, 4210752);
    }

    @Override
    protected void renderToolTip(ItemStack stack, int x, int y) {
        Slot slot = getSlotUnderMouse();
        if (slot == null || slot.slotNumber != ((ContainerJukeboxPlaylist) inventorySlots).nextSlot()) {
            super.renderToolTip(stack, x, y);
            return;
        }
        List<String> text = getItemToolTip(stack);
        text.add(I18n.format("record.playingNext"));
        drawHoveringText(text, x, y);
    }
}
