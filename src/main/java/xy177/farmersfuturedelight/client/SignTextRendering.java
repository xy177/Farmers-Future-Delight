package xy177.farmersfuturedelight.client;

import net.minecraft.client.gui.FontRenderer;

public final class SignTextRendering {
    private SignTextRendering() {
    }

    public static int darkColor(int color, boolean glowing) {
        if (color == 0 && glowing) return 0xF0EBCC;
        return (int) ((color >> 16 & 255) * 0.4F) << 16
                | (int) ((color >> 8 & 255) * 0.4F) << 8
                | (int) ((color & 255) * 0.4F);
    }

    public static void draw(FontRenderer font, String text, int left, int top,
                            int color, boolean glowing, boolean outline) {
        int dark = darkColor(color, glowing);
        if (glowing && outline) {
            for (int offsetX = -1; offsetX <= 1; offsetX++) {
                for (int offsetY = -1; offsetY <= 1; offsetY++) {
                    if (offsetX != 0 || offsetY != 0) {
                        font.drawString(text, left + offsetX, top + offsetY, 0xFF000000 | dark);
                    }
                }
            }
        }
        font.drawString(text, left, top, 0xFF000000 | (glowing ? color : dark));
    }
}
