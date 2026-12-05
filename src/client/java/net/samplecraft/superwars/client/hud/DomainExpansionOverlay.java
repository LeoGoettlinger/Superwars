package net.samplecraft.superwars.client.hud;

import net.samplecraft.superwars.client.hud.GuiDrawUtil;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.DeltaTracker;
import net.samplecraft.superwars.client.animation.AbilityAnimationState;
import net.samplecraft.superwars.client.state.ClientState;

/**
 * DomainExpansionOverlay — full-screen visual effect for Domain Expansions.
 *
 * ── INFINITE VOID ─────────────────────────────────────────────────────────
 *   Screen gradually washes to white-blue (void) with:
 *   - Radial gradient from center: dark → blinding white at peak
 *   - Animated rotating void lines (thin arcs)
 *   - Pulsing vignette border (alternating)
 *   - Title: "Domain Expansion: INFINITE VOID" with glow
 *   - Particle streaks toward center (simulated with scanlines)
 *
 * ── MALEVOLENT SHRINE ─────────────────────────────────────────────────────
 *   Dark crimson with:
 *   - Slash-mark diagonal streaks flashing across screen
 *   - Corner vignette in deep red
 *   - Animated blood-crack lines from edges
 *   - Title: "Domain Expansion: MALEVOLENT SHRINE" in dark red
 *   - Periodic full-screen red flash on slash events
 */
@Environment(EnvType.CLIENT)
public class DomainExpansionOverlay {

    private static int  frameCount    = 0;
    private static float slashTimer   = 0f;
    private static float lastSlash    = 0f;

    public static void render(GuiGraphicsExtractor ctx, DeltaTracker ticker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        float delta = ticker.getRealtimeDeltaTicks();
        frameCount++;
        slashTimer += delta;

        String domain = ClientState.activeDomainEffect;

        // ── INFINITE VOID ──────────────────────────────────────────────────
        if ("infinite_void".equals(domain) && ClientState.voidWhiteIntensity > 0.01f) {
            renderInfiniteVoid(ctx, mc, delta);
        }

        // ── MALEVOLENT SHRINE ──────────────────────────────────────────────
        if ("malevolent_shrine".equals(domain)) {
            renderMalevolentShrine(ctx, mc, delta);
        }

        // ── SCREEN FLASH EFFECTS ────────────────────────────────────────────
        renderFlashes(ctx);
    }

    // ═══════════════════════════════════════════════════════════════════════
    //  INFINITE VOID
    // ═══════════════════════════════════════════════════════════════════════
    private static void renderInfiniteVoid(GuiGraphicsExtractor ctx, Minecraft mc, float delta) {
        float intensity = ClientState.voidWhiteIntensity;
        ClientState.voidWhiteIntensity = Math.max(0f, intensity - delta * 0.005f);

        int W = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        int H = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        int cx = W / 2, cy = H / 2;

        // ── Radial void fog (white-blue gradient from center) ────────────
        // We approximate with concentric rectangles of increasing opacity
        int rings = 20;
        for (int r = rings; r >= 0; r--) {
            float t = (float) r / rings;  // 0 = center, 1 = edge
            // Center bright, edges slightly dim but still white
            float brightness = intensity * (1f - t * 0.3f);
            int alpha = (int)(Math.min(1f, brightness * 1.2f) * 220);
            int blue  = (int)(200 + 55 * (1f - t));
            int color = (alpha << 24) | (0xCC << 16) | (0xDD << 8) | Math.min(255, blue);
            int margin = (int)((1f - t) * Math.min(W, H) / 2);
            if (margin < W/2 && margin < H/2) {
                ctx.fill(cx - margin, cy - margin, cx + margin, cy + margin, color);
            }
        }

        // ── Full screen base tint ────────────────────────────────────────
        int baseAlpha = (int)(intensity * 160);
        ctx.fill(0, 0, W, H, (baseAlpha << 24) | 0xCCDDFF);

        // ── Animated rotating lines (void streaks) ───────────────────────
        if (intensity > 0.3f) {
            double rotAngle = frameCount * 0.02;
            int lineAlpha = (int)(intensity * 80);
            for (int i = 0; i < 8; i++) {
                double angle = rotAngle + i * Math.PI / 4;
                int x1 = (int)(cx + Math.cos(angle) * 10);
                int y1 = (int)(cy + Math.sin(angle) * 10);
                int x2 = (int)(cx + Math.cos(angle) * (Math.min(W, H) / 2));
                int y2 = (int)(cy + Math.sin(angle) * (Math.min(W, H) / 2));
                // Thin line approximation via fill rectangles
                ctx.fill(Math.min(x1,x2), Math.min(y1,y2),
                         Math.max(x1,x2)+1, Math.max(y1,y2)+1,
                         (lineAlpha << 24) | 0xAADDFF);
            }
        }

        // ── Pulsing border vignette ──────────────────────────────────────
        double pulse = 0.5 + 0.5 * Math.sin(frameCount * 0.05);
        int vigAlpha = (int)(intensity * pulse * 120);
        int bw = 40;  // border width
        ctx.fill(0, 0, W, bw, (vigAlpha << 24) | 0x88CCFF);
        ctx.fill(0, H - bw, W, H, (vigAlpha << 24) | 0x88CCFF);
        ctx.fill(0, 0, bw, H, (vigAlpha << 24) | 0x88CCFF);
        ctx.fill(W - bw, 0, W, H, (vigAlpha << 24) | 0x88CCFF);

        // ── Title text ───────────────────────────────────────────────────
        if (intensity > 0.25f) {
            renderDomainTitle(ctx, mc, W, H, "§fDomain Expansion:", "§bINFINITE VOID",
                (int)(intensity * 255), 0x88CCFF);
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    //  MALEVOLENT SHRINE
    // ═══════════════════════════════════════════════════════════════════════
    private static void renderMalevolentShrine(GuiGraphicsExtractor ctx, Minecraft mc, float delta) {
        int W = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        int H = Minecraft.getInstance().getWindow().getGuiScaledHeight();

        // ── Corner vignette (crimson) ────────────────────────────────────
        double vigPulse = 0.5 + 0.5 * Math.sin(frameCount * 0.04);
        int vigAlpha = (int)(vigPulse * 90);
        // Four gradient corners
        for (int i = 0; i < 60; i++) {
            int a = vigAlpha - i * vigAlpha / 60;
            if (a <= 0) continue;
            ctx.fill(0, 0, 60 - i, 60 - i, (a << 24) | 0x880000);
            ctx.fill(W - 60 + i, 0, W, 60 - i, (a << 24) | 0x880000);
            ctx.fill(0, H - 60 + i, 60 - i, H, (a << 24) | 0x880000);
            ctx.fill(W - 60 + i, H - 60 + i, W, H, (a << 24) | 0x880000);
        }

        // ── Blood ground crack (bottom edge) ────────────────────────────
        ctx.fill(0, H - 8, W, H, 0x66440000);
        ctx.fill(0, H - 4, W, H, 0x99660000);
        ctx.fill(0, H - 2, W, H, 0xBB880000);

        // ── Slash streaks (periodic) ──────────────────────────────────────
        if (slashTimer - lastSlash > 1.5f) {
            lastSlash = slashTimer;
        }
        float timeSinceSlash = slashTimer - lastSlash;
        if (timeSinceSlash < 0.15f) {
            float slashFade = 1f - (timeSinceSlash / 0.15f);
            int slashAlpha = (int)(slashFade * 180);

            // Diagonal slash lines
            ctx.fill(0, H / 3, W, H / 3 + 3, (slashAlpha << 24) | 0xFF0000);
            ctx.fill(0, H * 2/3, W, H * 2/3 + 3, ((slashAlpha/2) << 24) | 0xCC0000);

            // Full red flash at slash moment
            if (timeSinceSlash < 0.05f) {
                ctx.fill(0, 0, W, H, (slashAlpha/3 << 24) | 0xFF0000);
            }
        }

        // ── Dark overlay with red tint ────────────────────────────────────
        double darkPulse = 0.3 + 0.1 * Math.sin(frameCount * 0.03);
        ctx.fill(0, 0, W, H, (int)(darkPulse * 255) << 24 | 0x110000);

        // ── Title text ────────────────────────────────────────────────────
        renderDomainTitle(ctx, mc, W, H, "§cDomain Expansion:", "§4MALEVOLENT SHRINE",
            200, 0x880000);
    }

    // ═══════════════════════════════════════════════════════════════════════
    //  SHARED TITLE RENDERING
    // ═══════════════════════════════════════════════════════════════════════
    private static void renderDomainTitle(GuiGraphicsExtractor ctx, Minecraft mc,
                                           int W, int H,
                                           String line1, String line2,
                                           int alpha, int glowColor) {
        // Title positioned 1/3 from top
        int ty = H / 3 - 16;

        int w1 = mc.font.getWidth(line1);
        int w2 = mc.font.getWidth(line2);
        int maxW = Math.max(w1, w2);

        // Background panel
        int panelAlpha = Math.min(200, alpha);
        ctx.fill(W/2 - maxW/2 - 8, ty - 4,
                 W/2 + maxW/2 + 8, ty + 22,
                 (panelAlpha/3 << 24) | 0x000000);
        GuiDrawUtil.drawBorder(ctx, W/2 - maxW/2 - 8, ty - 4,
                       maxW + 16, 26,
                       ((panelAlpha/2) << 24) | glowColor);

        // Glow backdrop for text
        ctx.fill(W/2 - maxW/2 - 2, ty,
                 W/2 + maxW/2 + 2, ty + 18,
                 ((alpha/6) << 24) | glowColor);

        // Line 1 (subtitle)
        ctx.text(mc.font, line1, W/2 - w1/2 + 1, ty + 1, 0x44000000, false);
        ctx.text(mc.font, line1, W/2 - w1/2, ty, 0xFFDDDDDD, false);

        // Line 2 (main title — larger via bold Minecraft text)
        ctx.text(mc.font, line2, W/2 - w2/2 + 1, ty + 11, 0x55000000, false);
        ctx.text(mc.font, line2, W/2 - w2/2, ty + 10, 0xFFFFFFFF, false);
    }

    // ═══════════════════════════════════════════════════════════════════════
    //  SCREEN FLASH EFFECTS
    // ═══════════════════════════════════════════════════════════════════════
    private static void renderFlashes(GuiGraphicsExtractor ctx) {
        int W = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        int H = Minecraft.getInstance().getWindow().getGuiScaledHeight();

        if (AbilityAnimationState.flashWhite > 0.01f) {
            int a = (int)(AbilityAnimationState.flashWhite * 150);
            ctx.fill(0, 0, W, H, (a << 24) | 0xFFFFFF);
        }
        if (AbilityAnimationState.flashRed > 0.01f) {
            int a = (int)(AbilityAnimationState.flashRed * 100);
            ctx.fill(0, 0, W, H, (a << 24) | 0xFF2222);
        }
        if (AbilityAnimationState.flashBlue > 0.01f) {
            int a = (int)(AbilityAnimationState.flashBlue * 80);
            ctx.fill(0, 0, W, H, (a << 24) | 0x2244FF);
        }

        // Screen shake: jitter the border briefly
        if (AbilityAnimationState.shakeIntensity > 0 && AbilityAnimationState.shakeTicksLeft > 0) {
            int sa = (int)(AbilityAnimationState.shakeIntensity * 30);
            ctx.fill(0, 0, W, 2, (sa << 24) | 0xFFFFFF);
            ctx.fill(0, H - 2, W, H, (sa << 24) | 0xFFFFFF);
            ctx.fill(0, 0, 2, H, (sa << 24) | 0xFFFFFF);
            ctx.fill(W - 2, 0, W, H, (sa << 24) | 0xFFFFFF);
        }
    }
}
