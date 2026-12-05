package net.samplecraft.superwars.client.hud;

import net.samplecraft.superwars.client.hud.GuiDrawUtil;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.DeltaTracker;
import net.minecraft.resources.Identifier;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.client.state.ClientState;

/**
 * ManaHud — renders the Superwars Mana bar below the hunger bar.
 *
 * Visual layout:
 * ┌─────────────────────────────────────────────────────┐
 * │ Mana  [████████████████████░░░░░░]  74 / 100        │
 * └─────────────────────────────────────────────────────┘
 *
 * - Bar uses texture atlas (mana_bar_bg + mana_bar_fill) for clean look
 * - Colour shifts: blue (high) → yellow (medium) → red (low/locked)
 * - Pulsing glow when near-empty
 * - Flash red on failed ability activation
 * - Flash white on full restore
 * - Bar scales correctly with all GUI scale settings
 * - Tick counter used for smooth animations
 */
@Environment(EnvType.CLIENT)
public class ManaHud {

    private static final Identifier BAR_BG   = Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, "textures/hud/mana_bar_bg.png");
    private static final Identifier BAR_FILL = Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, "textures/hud/mana_bar_fill.png");

    // Bar dimensions (in scaled pixels)
    private static final int BAR_W  = 91;   // matches vanilla hunger bar width
    private static final int BAR_H  = 9;

    // Pulse animation state
    private static float pulsePhase = 0f;
    private static float flashTimer = 0f;
    private static boolean flashWhite = false;
    private static float prevMana = -1;

    public static void render(GuiGraphicsExtractor ctx, DeltaTracker ticker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        float delta = ticker.getRealtimeDeltaTicks();
        pulsePhase = (pulsePhase + delta * 0.08f) % (2 * (float)Math.PI);
        if (flashTimer > 0) flashTimer = Math.max(0, flashTimer - delta);

        // Detect mana restore
        float cur = ClientState.currentMana;
        float max = ClientState.maxMana;
        if (prevMana >= 0 && cur > prevMana + 5) { flashWhite = true; flashTimer = 0.4f; }
        prevMana = cur;

        float pct = max > 0 ? Math.min(1f, cur / max) : 0f;

        int sw = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        int sh = Minecraft.getInstance().getWindow().getGuiScaledHeight();

        // Position: right-aligned below hunger bar (matches vanilla HUD anchor)
        // Vanilla hunger: x = sw/2 + 10,  y = sh - 49
        int barX = sw / 2 + 10;
        int barY = sh - 39;   // 10px below hunger bar

        // ── Background track ──────────────────────────────────────────────
        renderBarBg(ctx, barX, barY);

        // ── Fill bar ──────────────────────────────────────────────────────
        int fillW = (int)(BAR_W * pct);
        if (fillW > 0) {
            renderBarFill(ctx, barX, barY, fillW, pct);
        }

        // ── Shimmer/highlight on top of fill ─────────────────────────────
        if (fillW > 4) {
            int shimmerAlpha = (int)(30 + 20 * Math.sin(pulsePhase));
            ctx.fill(barX + 1, barY + 1, barX + fillW - 1, barY + 2,
                (shimmerAlpha << 24) | 0xAADDFF);
        }

        // ── Flash overlays ────────────────────────────────────────────────
        if (flashTimer > 0) {
            int alpha = (int)(flashTimer * 300);
            int color = flashWhite ? 0xFFFFFF : 0xFF2222;
            ctx.fill(barX, barY, barX + BAR_W, barY + BAR_H,
                Math.min(180, alpha) << 24 | color);
            if (flashTimer <= 0) flashWhite = false;
        }

        // Flash red border when locked
        if (ClientState.manaLocked) {
            float pulse = (float)(0.5 + 0.5 * Math.sin(pulsePhase * 3));
            int lockAlpha = (int)(pulse * 180);
            GuiDrawUtil.drawBorder(ctx, barX - 1, barY - 1, BAR_W + 2, BAR_H + 2,
                (lockAlpha << 24) | 0xFF3333);
        }

        // ── Numerical label ───────────────────────────────────────────────
        String numText = (int)cur + "/" + (int)max;
        int textX = barX + BAR_W / 2 - mc.font.getWidth(numText) / 2;
        int textY = barY + (BAR_H / 2) - 3;
        // Shadow
        ctx.text(mc.font, numText, textX + 1, textY + 1, 0x66000000, false);
        // Component colour: white normally, red when locked, yellow when low
        int textColor = ClientState.manaLocked ? 0xFFFF4444 : (pct < 0.25f ? 0xFFFFCC44 : 0xFFDDEEFF);
        ctx.text(mc.font, numText, textX, textY, textColor, false);

        // ── "MANA" label ──────────────────────────────────────────────────
        String label = ClientState.manaLocked ? "§cLOCKED" : "Mana";
        int labelW = mc.font.getWidth(label);
        ctx.text(mc.font, label, barX - labelW - 4, textY,
            ClientState.manaLocked ? 0xFFFF4444 : 0xFF88AADD, false);

        // ── Low mana warning pulse (below 20%) ────────────────────────────
        if (pct < 0.2f && !ClientState.manaLocked) {
            float warnPulse = (float)(0.4 + 0.4 * Math.sin(pulsePhase * 4));
            int warnAlpha = (int)(warnPulse * 100);
            ctx.fill(barX, barY, barX + BAR_W, barY + BAR_H,
                (warnAlpha << 24) | 0xFF6600);
        }
    }

    private static void renderBarBg(GuiGraphicsExtractor ctx, int x, int y) {
        // Dark rounded track
        ctx.fill(x - 1, y - 1, x + BAR_W + 1, y + BAR_H + 1, 0xAA000000);
        ctx.fill(x, y, x + BAR_W, y + BAR_H, 0xCC0A0F2A);
        // Inner border
        GuiDrawUtil.drawBorder(ctx, x, y, BAR_W, BAR_H, 0x66334488);
    }

    private static void renderBarFill(GuiGraphicsExtractor ctx, int x, int y, int fillW, float pct) {
        // Colour transitions by percentage
        int r, g, b;
        if (ClientState.manaLocked) {
            r = 60;  g = 60;  b = 120;
        } else if (pct > 0.5f) {
            // Blue → brighter blue
            float t = (pct - 0.5f) * 2f;
            r = (int)(30 + 10*t);  g = (int)(100 + 60*t);  b = (int)(220 + 35*t);
        } else if (pct > 0.25f) {
            // Blue → yellow-orange
            float t = (pct - 0.25f) * 4f;
            r = (int)(200 - 170*t);  g = (int)(160 - 60*t);  b = (int)(30 + 190*t);
        } else {
            // Red-orange (critical)
            r = 220;  g = 60;  b = 30;
        }

        // Main fill
        ctx.fill(x + 1, y + 1, x + fillW, y + BAR_H - 1,
            0xFF000000 | (r << 16) | (g << 8) | b);

        // Bright highlight stripe at top
        int hr = Math.min(255, r + 80);
        int hg = Math.min(255, g + 80);
        int hb = Math.min(255, b + 80);
        ctx.fill(x + 1, y + 1, x + fillW, y + 2,
            0xAA000000 | (hr << 16) | (hg << 8) | hb);

        // Dark shadow at bottom
        ctx.fill(x + 1, y + BAR_H - 2, x + fillW, y + BAR_H - 1,
            0x660A0A20);

        // Tip glow
        if (fillW > 2) {
            ctx.fill(x + fillW - 1, y + 1, x + fillW, y + BAR_H - 1,
                0xCC000000 | (Math.min(255, r + 120) << 16) | (Math.min(255, g + 120) << 8) | Math.min(255, b + 120));
        }
    }

    /** Called externally to trigger the red flash when mana is insufficient. */
    public static void triggerEmptyFlash() {
        flashTimer = 0.5f;
        flashWhite = false;
    }
}
