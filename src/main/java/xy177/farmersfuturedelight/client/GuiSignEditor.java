package xy177.farmersfuturedelight.client;

import net.minecraft.block.Block;
import net.minecraft.block.BlockWallSign;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import org.lwjgl.input.Keyboard;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDSignText;
import xy177.farmersfuturedelight.common.block.IBlockWoodSign;
import xy177.farmersfuturedelight.common.network.FFDNetwork;
import xy177.farmersfuturedelight.common.network.PacketSignText;
import xy177.farmersfuturedelight.common.tile.TileEntityHangingSign;

public final class GuiSignEditor extends GuiScreen {
    private static final float TEXT_SCALE = 0.9765628F;
    private final TileEntitySign sign;
    private final boolean back;
    private final boolean hanging;
    private final String[] text = new String[4];
    private final TextFormatting[] colors = new TextFormatting[4];
    private final GuiTextField[] fields = new GuiTextField[4];
    private int line;
    private int updateCount;
    private boolean sent;

    public GuiSignEditor(TileEntitySign sign, boolean back) {
        this.sign = sign;
        this.back = back;
        this.hanging = sign instanceof TileEntityHangingSign;
        ITextComponent[] components = back ? FFDSignText.getBackText(sign) : sign.signText;
        for (int index = 0; index < text.length; index++) {
            ITextComponent component = components[index];
            text[index] = component == null ? "" : component.getUnformattedText();
            colors[index] = component == null ? null : component.getStyle().getColor();
        }
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();
        buttonList.add(new GuiModernButton(0, width / 2 - 100, height / 4 + 144,
                200, I18n.format("gui.done")));
        for (int index = 0; index < fields.length; index++) {
            int lineWidth = hanging ? 60 : 90;
            GuiTextField field = new GuiTextField(index, fontRenderer, 0, 0, lineWidth, 10);
            field.setMaxStringLength(90);
            field.setValidator(value -> fontRenderer.getStringWidth(value) <= lineWidth);
            field.setText(text[index]);
            field.setFocused(index == line);
            fields[index] = field;
        }
    }

    @Override
    public void updateScreen() {
        updateCount++;
        if (mc.player == null || sign.isInvalid()
                || mc.player.getDistanceSq(sign.getPos()) > 64.0D) mc.displayGuiScreen(null);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 0) mc.displayGuiScreen(null);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
        } else if (keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_DOWN
                || keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            fields[line].setFocused(false);
            line = (line + (keyCode == Keyboard.KEY_UP ? -1 : 1)) & 3;
            fields[line].setFocused(true);
            fields[line].setCursorPositionEnd();
            updateCount = 0;
        } else {
            fields[line].textboxKeyTyped(typedChar, keyCode);
            text[line] = fields[line].getText();
            updateCount = 0;
        }
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        if (!sent) {
            sent = true;
            FFDNetwork.sendSignText(new PacketSignText(sign.getPos(), back, text));
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRenderer, I18n.format(hanging ? "hanging_sign.edit" : "gui.farmers_future_delight.sign.edit"),
                width / 2, 40, 0xFFFFFF);
        Block block = mc.world.getBlockState(sign.getPos()).getBlock();
        IBlockWoodSign woodSign = block instanceof IBlockWoodSign ? (IBlockWoodSign) block : null;
        String wood = woodSign == null ? "oak" : woodSign.getWoodName();
        String namespace = woodSign == null ? FarmerFutureDelight.MODID : woodSign.getWoodNamespace();
        mc.getTextureManager().bindTexture(new ResourceLocation(namespace,
                "textures/gui/" + (hanging ? "hanging_signs/" : "signs/") + wood + ".png"));
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.pushMatrix();
        float signY = hanging ? 125.0F : 90.0F;
        GlStateManager.translate(width / 2.0F, signY + (hanging ? -13.0F : 27.0F), 0.0F);
        if (hanging) {
            GlStateManager.scale(4.5F, 4.5F, 1.0F);
            drawModalRectWithCustomSizedTexture(-8, -8, 0, 0, 16, 16, 16, 16);
        } else {
            GlStateManager.scale(3.9F, 3.9F, 1.0F);
            drawModalRectWithCustomSizedTexture(-12, -13, 0, 0, 24, block instanceof BlockWallSign ? 12 : 26, 24, 26);
        }
        GlStateManager.popMatrix();
        GlStateManager.pushMatrix();
        GlStateManager.translate(width / 2.0F, signY, 0.0F);
        if (!hanging) GlStateManager.scale(TEXT_SCALE, TEXT_SCALE, 1.0F);
        int lineHeight = hanging ? 9 : 10;
        for (int index = 0; index < text.length; index++) {
            int left = -fontRenderer.getStringWidth(text[index]) / 2;
            int top = (index - text.length / 2) * lineHeight;
            boolean glowing = FFDSignText.isGlowing(sign, back);
            int dyeColor = FFDSignText.getTextColor(sign, back);
            int color = glowing ? dyeColor : SignTextRendering.darkColor(dyeColor, false);
            SignTextRendering.draw(fontRenderer, text[index], left, top, dyeColor, glowing, true);
            if (index != line) continue;
            int cursor = fields[index].getCursorPosition();
            int selection = fields[index].getSelectionEnd();
            int cursorX = left + fontRenderer.getStringWidth(text[index].substring(0, cursor));
            if (updateCount / 6 % 2 == 0) {
                if (cursor < text[index].length()) drawRect(cursorX, top,
                        cursorX + 1, top + lineHeight, 0xFF000000 | color);
                else fontRenderer.drawString("_", cursorX, top, color);
            }
            if (cursor != selection) {
                int selectionX = left + fontRenderer.getStringWidth(text[index].substring(0, selection));
                GuiModernTextSelection.draw(Math.min(cursorX, selectionX), top,
                        Math.max(cursorX, selectionX), top + lineHeight);
            }
        }
        GlStateManager.popMatrix();
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
