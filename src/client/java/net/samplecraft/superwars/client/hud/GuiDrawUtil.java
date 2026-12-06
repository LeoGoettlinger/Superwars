package net.samplecraft.superwars.client.hud;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Small drawing helpers shared by the custom client HUD and screens. */
public final class GuiDrawUtil {
    private GuiDrawUtil() {}

    public static void drawBorder(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
        if (width <= 0 || height <= 0) return;
        graphics.fill(x, y, x + width, y + 1, color);
        graphics.fill(x, y + height - 1, x + width, y + height, color);
        graphics.fill(x, y + 1, x + 1, y + height - 1, color);
        graphics.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
    }
}
