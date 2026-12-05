package net.samplecraft.superwars.client.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * StatsScreen — client-side scrollable stat display.
 *
 * Renders a parchment/book style panel with multi-page scrolling.
 * Opened automatically when the server sends a STATS_RESPONSE packet.
 *
 * Layout:
 * ┌──────────────────────────────────────────────────┐
 * │  HEADER: "⚡ SUPERWARS STATS — PlayerName"        │
 * │  ▲ scroll                              scroll ▼  │
 * ├──────────────────────────────────────────────────┤
 * │                                                  │
 * │  (formatted stat lines)                          │
 * │                                                  │
 * │  ...                                             │
 * │                                                  │
 * ├──────────────────────────────────────────────────┤
 * │  [◀ Page 1/3 ▶]              [✕ Close]           │
 * └──────────────────────────────────────────────────┘
 *
 * Component is rendered directly from the formatted string sent by the server.
 * Colour codes (§e, §7, etc.) are parsed and rendered as Minecraft text.
 */
@Environment(EnvType.CLIENT)
public class StatsScreen extends Screen {

    private final String rawContent;
    private final boolean isAdminView;
    private final List<String> lines = new ArrayList<>();

    private static final int LINES_PER_PAGE = 22;
    private static final int PANEL_W        = 340;
    private static final int PANEL_H        = 220;
    private static final int LINE_HEIGHT    = 9;
    private static final int PADDING        = 10;

    private int currentPage = 0;
    private int totalPages  = 1;
    private int scrollOffset = 0;

    public StatsScreen(String content, boolean isAdminView) {
        super(Component.literal(isAdminView ? "⚠ Admin Stats" : "⚡ Player Stats"));
        this.rawContent  = content;
        this.isAdminView = isAdminView;

        // Split into lines, removing the border lines (━) for cleaner display
        String[] rawLines = content.split("\n");
        for (String line : rawLines) {
            // Wrap long lines
            if (line.length() > 55) {
                for (String wrapped : wrapLine(line, 55)) lines.add(wrapped);
            } else {
                lines.add(line);
            }
        }
        totalPages = Math.max(1, (lines.size() + LINES_PER_PAGE - 1) / LINES_PER_PAGE);
    }

    @Override
    protected void init() {
        int panelX = (this.width  - PANEL_W) / 2;
        int panelY = (this.height - PANEL_H) / 2;

        // Previous page
        addRenderableWidget(Button.builder(Component.literal("◀"), btn -> {
            if (currentPage > 0) currentPage--;
        }).bounds(panelX + 5, panelY + PANEL_H - 22, 30, 18).build());

        // Next page
        addRenderableWidget(Button.builder(Component.literal("▶"), btn -> {
            if (currentPage < totalPages - 1) currentPage++;
        }).bounds(panelX + 45, panelY + PANEL_H - 22, 30, 18).build());

        // Copy to chat (so players can share or read in chat)
        addRenderableWidget(Button.builder(Component.literal("📋 Copy"), btn -> {
            Minecraft client = Minecraft.getInstance();
            client.keyboardHandler.setClipboard(rawContent.replaceAll("§.", ""));
        }).bounds(panelX + PANEL_W / 2 - 30, panelY + PANEL_H - 22, 60, 18).build());

        // Close
        addRenderableWidget(Button.builder(Component.literal("✕ Close"), btn -> onClose())
            .bounds(panelX + PANEL_W - 70, panelY + PANEL_H - 22, 65, 18).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        Minecraft client = Minecraft.getInstance();

        int panelX = (this.width  - PANEL_W) / 2;
        int panelY = (this.height - PANEL_H) / 2;

        // ── Background panel ──────────────────────────────────────────────
        // Outer shadow
        ctx.fill(panelX - 2, panelY - 2, panelX + PANEL_W + 2, panelY + PANEL_H + 2, 0xAA000000);
        // Panel background — parchment or dark depending on view
        int bgColor  = isAdminView ? 0xEE1A0505 : 0xEE0A0A20;
        int bordColor= isAdminView ? 0xFF880000 : 0xFF334488;
        ctx.fill(panelX, panelY, panelX + PANEL_W, panelY + PANEL_H, bgColor);
        // Top accent strip
        ctx.fill(panelX, panelY, panelX + PANEL_W, panelY + 2, bordColor);
        ctx.fill(panelX, panelY + PANEL_H - 2, panelX + PANEL_W, panelY + PANEL_H, bordColor);
        ctx.fill(panelX, panelY, panelX + 2, panelY + PANEL_H, bordColor);
        ctx.fill(panelX + PANEL_W - 2, panelY, panelX + PANEL_W, panelY + PANEL_H, bordColor);

        // ── Header ─────────────────────────────────────────────────────────
        String header = isAdminView ? "§c⚠ ADMIN STATS" : "§6⚡ PLAYER STATS";
        String pageStr = " §8(Page " + (currentPage + 1) + "/" + totalPages + ")";
        ctx.text(client.font, Component.literal(header + pageStr),
            panelX + PANEL_W / 2 - client.font.width(header + pageStr) / 2,
            panelY + 4, 0xFFFFFFFF, true);

        // Divider under header
        ctx.fill(panelX + PADDING, panelY + 14, panelX + PANEL_W - PADDING, panelY + 15, bordColor);

        // ── Content lines ──────────────────────────────────────────────────
        int startLine = currentPage * LINES_PER_PAGE;
        int endLine   = Math.min(startLine + LINES_PER_PAGE, lines.size());
        int contentY  = panelY + 18;

        for (int i = startLine; i < endLine; i++) {
            String line = lines.get(i);
            ctx.text(client.font, Component.literal(line),
                panelX + PADDING, contentY, 0xFFDDDDDD, false);
            contentY += LINE_HEIGHT;
        }

        // ── Page indicator ─────────────────────────────────────────────────
        String pageLabel = "Page " + (currentPage+1) + " / " + totalPages;
        ctx.text(client.font, pageLabel,
            panelX + PANEL_W / 2 - client.font.width(pageLabel) / 2,
            panelY + PANEL_H - 20, 0xFF888888, false);

        // Draw buttons on top
        super.extractRenderState(ctx, mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount > 0 && currentPage > 0) currentPage--;
        if (verticalAmount < 0 && currentPage < totalPages - 1) currentPage++;
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        // Arrow key navigation
        if (event.key() == 265 /* UP */ || event.key() == 75 /* K */) {
            if (currentPage > 0) currentPage--;
            return true;
        }
        if (event.key() == 264 /* DOWN */ || event.key() == 74 /* J */) {
            if (currentPage < totalPages - 1) currentPage++;
            return true;
        }
        return super.keyPressed(event);
    }



    // ── Helpers ───────────────────────────────────────────────────────────

    private static List<String> wrapLine(String line, int maxLen) {
        List<String> result = new ArrayList<>();
        // Strip formatting codes for length calculation, re-add prefix
        if (line.length() <= maxLen + 4) { result.add(line); return result; }
        result.add(line.substring(0, maxLen));
        result.add("  " + line.substring(maxLen));
        return result;
    }

    /** Factory: create and open a StatsScreen from a server packet. */
    public static void open(String content, boolean isAdminView) {
        Minecraft.getInstance().setScreenAndShow(new StatsScreen(content, isAdminView));
    }
}
