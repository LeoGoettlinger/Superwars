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
 * QuirkHud — renders Quirk name, level, MP, and ability cooldown slots.
 *
 * Layout (bottom-right corner, above hotbar):
 *
 *  ✦ 340 MP          ← Magic Points (top right)
 *  ⚡ Explosion | Lv4  ← Quirk name pill
 *  [P] [1] [2] [3] [4] ← Ability slots with cooldown arcs
 *
 * Each slot:
 *   - Background: dark rounded square
 *   - Coloured border matching ability type
 *   - Cooldown: dark overlay + seconds text + animated sweep arc
 *   - Ready: bright green bottom bar + glow effect
 *   - Locked: grey with lock icon
 *
 * The cooldown arc is drawn as a series of filled triangles radiating
 * from the slot center, simulating a clock-sweep overlay.
 */
@Environment(EnvType.CLIENT)
public class QuirkHud {

    private static final int SLOT_SIZE = 20;
    private static final int SLOT_GAP  = 3;

    // Ability slot colours by index
    private static final int[] SLOT_COLORS = {
        0xFF4488FF,   // primary — blue
        0xFF9944FF,   // sub 1 — purple
        0xFF9944FF,   // sub 2
        0xFF9944FF,   // sub 3
        0xFF9944FF,   // sub 4
    };

    private static float animPhase = 0f;

    public static void render(GuiGraphicsExtractor ctx, DeltaTracker ticker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || ClientState.quirkId == null) return;

        float delta = ticker.getRealtimeDeltaTicks();
        animPhase = (animPhase + delta * 0.06f) % (2 * (float)Math.PI);

        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();

        // Anchor: above hotbar (hotbar ~22px, so start at sh-45)
        int baseX = sw - 6;
        int baseY = sh - 48;

        // ── Magic Points ─────────────────────────────────────────────────
        String mpStr = "✦ " + ClientState.magicPoints + " MP";
        int mpW = mc.font.getWidth(mpStr);
        int mpX = baseX - mpW;
        int mpY = baseY - 28;
        // Shadow + text
        ctx.text(mc.font, mpStr, mpX + 1, mpY + 1, 0x55000000, false);
        ctx.text(mc.font, mpStr, mpX, mpY, 0xFFFFAA00, false);

        // ── Quirk Name Pill ───────────────────────────────────────────────
        String quirkName = ClientState.quirkName != null ? ClientState.quirkName : ClientState.quirkId;
        if (quirkName != null && quirkName.length() > 16) quirkName = quirkName.substring(0, 16) + "…";
        String quirkLabel = "⚡ " + quirkName + "  Lv" + ClientState.quirkLevel;
        int pillW = mc.font.getWidth(quirkLabel) + 10;
        int pillX = baseX - pillW;
        int pillY = mpY + 10;

        // Pill background
        ctx.fill(pillX - 1, pillY - 1, baseX + 1, pillY + 10, 0xAA000000);
        ctx.fill(pillX, pillY, baseX, pillY + 9, 0xCC101530);
        GuiDrawUtil.drawBorder(ctx, pillX, pillY, pillW, 9, 0x88224488);
        // Pill text
        ctx.text(mc.font, quirkLabel, pillX + 5, pillY + 1,
            ClientState.quirkLevel >= 10 ? 0xFFFFCC44 : 0xFFDDCC55, false);

        // ── Ability Slots ─────────────────────────────────────────────────
        // Primary slot at right, sub-abilities extending left
        int slotY = pillY - SLOT_SIZE - 4;
        int primaryX = baseX - SLOT_SIZE;

        // Draw primary slot
        drawAbilitySlot(ctx, mc, primaryX, slotY, 0,
            "F", ClientState.primaryCooldownTicks, true, SLOT_COLORS[0], animPhase);

        // Draw sub-ability slots
        String[] subKeys = {"G","H","J","K"};
        for (int i = 0; i < 4; i++) {
            if (ClientState.subAbilityIds[i] == null) break;
            int slotX = primaryX - (SLOT_SIZE + SLOT_GAP) * (i + 1);
            boolean unlocked = ClientState.subAbilityLevels[i] > 0;
            drawAbilitySlot(ctx, mc, slotX, slotY, i + 1,
                subKeys[i], ClientState.subAbilityCooldowns[i], unlocked, SLOT_COLORS[1], animPhase);
        }

        // ── GCD indicator (tiny bar under slots) ─────────────────────────
        // Global cooldown: brief flash under all slots
        // (communicated via ClientState if we add gcdTicks)
    }

    private static void drawAbilitySlot(GuiGraphicsExtractor ctx, Minecraft mc,
                                         int x, int y, int index,
                                         String keyLabel, int cooldownTicks,
                                         boolean unlocked, int borderColor, float phase) {
        int S = SLOT_SIZE;

        // ── Outer shadow ─────────────────────────────────────────────────
        ctx.fill(x - 1, y - 1, x + S + 1, y + S + 1, 0xAA000000);

        // ── Background ───────────────────────────────────────────────────
        int bgColor = unlocked ? 0xCC0F1228 : 0xCC0A0A18;
        ctx.fill(x, y, x + S, y + S, bgColor);

        if (!unlocked) {
            // Locked slot: grey cross-hatch pattern
            ctx.fill(x, y, x + S, y + S, 0x44666666);
            // Lock icon
            ctx.text(mc.font, "§7🔒", x + 5, y + 6, 0xAA888888, false);
            // Grey border
            GuiDrawUtil.drawBorder(ctx, x, y, S, S, 0x44666666);
            return;
        }

        // ── Coloured border ───────────────────────────────────────────────
        int br = (borderColor >> 16) & 0xFF;
        int bg_ = (borderColor >> 8) & 0xFF;
        int bb = borderColor & 0xFF;
        GuiDrawUtil.drawBorder(ctx, x, y, S, S, borderColor | 0xCC000000);

        // ── Inner colour tint ─────────────────────────────────────────────
        ctx.fill(x + 1, y + 1, x + S - 1, y + S - 1,
            0x22000000 | (br/3 << 16) | (bg_/3 << 8) | bb/3);

        // ── Key label (top-left) ──────────────────────────────────────────
        ctx.text(mc.font, "§8" + keyLabel, x + 2, y + 1, 0xAA888888, false);

        if (cooldownTicks > 0) {
            // ── COOLDOWN SWEEP ────────────────────────────────────────────
            // Dark overlay
            ctx.fill(x + 1, y + 1, x + S - 1, y + S - 1, 0xBB000000);

            // Animated cooldown sweep arc (clockwise fill)
            float maxCD = Math.max(1, 200f); // approx 10s max display
            float fraction = Math.min(1f, cooldownTicks / maxCD);
            drawCooldownSweep(ctx, x, y, S, fraction);

            // Cooldown seconds text (large, centered)
            int secs = cooldownTicks / 20 + 1;
            String cdStr = secs >= 10 ? String.valueOf(secs) : String.valueOf(secs);
            int tw = mc.font.getWidth(cdStr);
            ctx.text(mc.font, cdStr,
                x + S/2 - tw/2 + 1, y + S/2 - 3 + 1, 0x66000000, false);
            ctx.text(mc.font, cdStr,
                x + S/2 - tw/2, y + S/2 - 3, 0xFFFF5555, false);

        } else {
            // ── READY state ───────────────────────────────────────────────
            // Subtle glow pulse
            float glow = (float)(0.3 + 0.3 * Math.sin(phase * 2 + index * 0.7));
            int glowAlpha = (int)(glow * 60);
            ctx.fill(x + 1, y + 1, x + S - 1, y + S - 1,
                (glowAlpha << 24) | (br << 16) | (bg_ << 8) | bb);

            // Ready indicator: bright green bottom bar
            ctx.fill(x + 2, y + S - 3, x + S - 2, y + S - 1, 0xFF33DD55);
            ctx.fill(x + 3, y + S - 3, x + S - 3, y + S - 2, 0xFF88FFAA);

            // Top highlight
            ctx.fill(x + 1, y + 1, x + S - 1, y + 2,
                0x44000000 | (Math.min(255, br + 80) << 16) | (Math.min(255, bg_ + 80) << 8) | Math.min(255, bb + 80));
        }
    }

    /**
     * Draw a clock-sweep cooldown overlay.
     * Fills a clockwise arc from top, covering `fraction` of the slot.
     */
    private static void drawCooldownSweep(GuiGraphicsExtractor ctx, int x, int y, int size, float fraction) {
        if (fraction <= 0) return;
        int cx = x + size / 2;
        int cy = y + size / 2;
        int r  = size / 2 - 1;

        // We approximate the arc sweep using horizontal scanlines
        // Starting at top (angle = -PI/2), sweeping clockwise
        double startAngle = -Math.PI / 2;
        double sweepAngle = fraction * 2 * Math.PI;

        for (int py = y + 1; py < y + size - 1; py++) {
            for (int px = x + 1; px < x + size - 1; px++) {
                double dx = px - cx;
                double dy = py - cy;
                if (dx*dx + dy*dy > r*r) continue;

                double angle = Math.atan2(dy, dx) - startAngle;
                if (angle < 0) angle += 2 * Math.PI;

                if (angle < sweepAngle) {
                    ctx.fill(px, py, px + 1, py + 1, 0xBB000010);
                }
            }
        }

        // Sweep edge line
        if (fraction < 1f) {
            double edgeAngle = startAngle + sweepAngle;
            for (int d = 0; d < r; d++) {
                int ex = (int)(cx + d * Math.cos(edgeAngle));
                int ey = (int)(cy + d * Math.sin(edgeAngle));
                ctx.fill(ex, ey, ex + 1, ey + 1, 0xCCFFFFFF);
            }
        }
    }
}
