package net.samplecraft.superwars.client.hud;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.DeltaTracker;
import net.samplecraft.superwars.client.animation.AbilityAnimationState;

/**
 * AbilityChargeHud — displays charge progress for held abilities near the crosshair.
 *
 * When F (or any chargeable key) is held, this renders:
 *
 *   ┌─────────────────────────────────────────┐
 *   │  CHIDORI ▶▶▶▶▶▶▶▶▶▶░░░░ 73%            │
 *   └─────────────────────────────────────────┘
 *
 * Visual design:
 *   - Segmented bar (10 segments) below crosshair
 *   - Colour: blue (0-50%) → yellow (50-75%) → red flash (75-100%)
 *   - Arc radiates outward from crosshair as charge increases
 *   - Ability name shown above bar with background
 *   - When fully charged: bright pulse + "RELEASE!" text
 *   - Mana-locked state shows red "✗ MANA LOCKED" instead
 */
@Environment(EnvType.CLIENT)
public class AbilityChargeHud {

    private static float flashPhase = 0f;

    public static void render(GuiGraphics ctx, DeltaTracker ticker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;

        float delta = ticker.getLastFrameDuration();
        flashPhase = (flashPhase + delta * 0.12f) % (2 * (float)Math.PI);

        int sw = mc.getWindow().getScaledWidth();
        int sh = mc.getWindow().getScaledHeight();
        int cx = sw / 2;
        int cy = sh / 2;

        // ── Mana locked indicator (always shown when locked) ──────────────
        if (net.samplecraft.superwars.client.state.ClientState.manaLocked) {
            String lockMsg = "§c✗ MANA LOCKED";
            int lw = mc.textRenderer.getWidth(lockMsg);
            int lx = cx - lw / 2;
            int ly = cy + 14;
            ctx.fill(lx - 3, ly - 1, lx + lw + 3, ly + 9, 0xAA200000);
            ctx.drawText(mc.textRenderer, lockMsg, lx + 1, ly + 1, 0x44000000, false);
            ctx.drawText(mc.textRenderer, lockMsg, lx, ly, 0xFFFF3333, false);
        }

        // ── Charge bar (only shown while charging) ────────────────────────
        if (!AbilityAnimationState.isCharging) return;

        float progress = Math.min(1f, AbilityAnimationState.chargeProgress);
        if (progress < 0.03f) return;

        // ── Ability name label ────────────────────────────────────────────
        String abilityName = formatAbilityName(AbilityAnimationState.chargingAbilityId);
        int nameW = mc.textRenderer.getWidth(abilityName);
        int nameX = cx - nameW / 2;
        int nameY = cy + 18;

        ctx.fill(nameX - 4, nameY - 2, nameX + nameW + 4, nameY + 10, 0xBB000000);
        ctx.drawBorder(nameX - 4, nameY - 2, nameW + 8, 12, 0x44336688);
        ctx.drawText(mc.textRenderer, abilityName, nameX + 1, nameY + 1, 0x44000000, false);
        ctx.drawText(mc.textRenderer, abilityName, nameX, nameY, 0xFFDDEEFF, false);

        // ── Segmented charge bar ──────────────────────────────────────────
        int SEGS = 10;
        int SEG_W = 8;
        int SEG_H = 6;
        int SEG_GAP = 2;
        int totalW = SEGS * (SEG_W + SEG_GAP) - SEG_GAP;
        int barX = cx - totalW / 2;
        int barY = nameY + 13;

        // Background track
        ctx.fill(barX - 2, barY - 2, barX + totalW + 2, barY + SEG_H + 2, 0xAA000000);

        int filledSegs = (int)(progress * SEGS);
        float partialFrac = (progress * SEGS) - filledSegs;

        for (int s = 0; s < SEGS; s++) {
            int sx = barX + s * (SEG_W + SEG_GAP);

            if (s < filledSegs) {
                // Full segment — colour by progress
                int color = getChargeColor(progress, s, SEGS);
                ctx.fill(sx, barY, sx + SEG_W, barY + SEG_H, color);
                // Highlight top
                ctx.fill(sx, barY, sx + SEG_W, barY + 1,
                    0x55FFFFFF);
            } else if (s == filledSegs && partialFrac > 0.05f) {
                // Partial segment
                int pw = (int)(SEG_W * partialFrac);
                int color = getChargeColor(progress, s, SEGS);
                ctx.fill(sx, barY, sx + pw, barY + SEG_H,
                    (color & 0xFFFFFF) | 0xAA000000);
                // Empty part
                ctx.fill(sx + pw, barY, sx + SEG_W, barY + SEG_H, 0x55111122);
            } else {
                // Empty segment
                ctx.fill(sx, barY, sx + SEG_W, barY + SEG_H, 0x44111122);
            }

            // Segment divider
            if (s < SEGS - 1) {
                ctx.fill(sx + SEG_W, barY, sx + SEG_W + SEG_GAP, barY + SEG_H, 0x22000000);
            }
        }

        // ── Percentage text ───────────────────────────────────────────────
        int pct = (int)(progress * 100);
        String pctStr = pct + "%";
        int pw = mc.textRenderer.getWidth(pctStr);
        int textColor = progress >= 1f
            ? (int)(0xFF000000 | (0xFF << 16) | ((int)(100 + 155 * Math.abs(Math.sin(flashPhase))) << 8) | 0x44)
            : getChargeColorInt(progress);
        ctx.drawText(mc.textRenderer, pctStr, cx - pw / 2 + 1, barY + SEG_H + 3, 0x44000000, false);
        ctx.drawText(mc.textRenderer, pctStr, cx - pw / 2, barY + SEG_H + 2, textColor, false);

        // ── Full charge PULSE ─────────────────────────────────────────────
        if (progress >= 1f) {
            float pulse = (float)(0.5 + 0.5 * Math.sin(flashPhase * 5));
            int pulseAlpha = (int)(pulse * 60);
            ctx.fill(barX - 4, barY - 4, barX + totalW + 4, barY + SEG_H + 4,
                (pulseAlpha << 24) | 0xFF8800);

            String readyMsg = "§e§l▶ RELEASE! ◀";
            int rw = mc.textRenderer.getWidth(readyMsg);
            ctx.drawText(mc.textRenderer, readyMsg, cx - rw / 2, barY - 11, 0xFFFF8800, false);
        }
    }

    private static int getChargeColor(float progress, int seg, int total) {
        float t = (float) seg / total;
        if (t < 0.5f) {
            // Blue
            return 0xFF2266FF;
        } else if (t < 0.8f) {
            // Yellow
            return 0xFFFFCC00;
        } else {
            // Red-orange
            return 0xFFFF4400;
        }
    }

    private static int getChargeColorInt(float progress) {
        if (progress < 0.5f) return 0xFF4488FF;
        if (progress < 0.8f) return 0xFFFFCC00;
        return 0xFFFF6600;
    }

    private static String formatAbilityName(String id) {
        if (id == null) return "Charging…";
        return switch (id) {
            case "primary" -> "§b⚡ Quirk Primary";
            case "ua0"     -> "§b🌀 Rasengan";
            case "ua1"     -> "§b⚡ Chidori";
            case "ua2"     -> "§7👤 Shadow Clone";
            case "ua3"     -> "§d∞ Infinite Void";
            case "ua4"     -> "§4✖ Malevolent Shrine";
            default        -> "§7" + id;
        };
    }
}
