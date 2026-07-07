package net.samplecraft.superwars.client.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.network.SuperwarsNetwork;
import net.samplecraft.superwars.registry.AbilityRegistry;
import net.samplecraft.superwars.registry.QuirkRegistry;

import java.util.List;

/**
 * QuestMenuScreen — fully redesigned Quest Menu GUI.
 *
 * ┌──────────────────────────────────────────────────────────────────┐
 * │  ⚡ SUPERWARS V3           [Mana ████░░░░] 74/100   ✦ 340 MP  ✕ │
 * ├──────┬──────────┬───────────┬──────┬────────────────────────────┤
 * │Quests│   Quirk  │ Universal │ Mana │           Info             │
 * ├──────┴──────────┴───────────┴──────┴────────────────────────────┤
 * │                                                                  │
 * │  ── DAILY QUESTS ──────────────────── Resets in: 06:42:11 ──   │
 * │                                                                  │
 * │  ✔  Deal Quirk damage 20×          ██████████████████  40 MP   │
 * │  ○  Explore 3 biomes               ████████░░░░░░░░░░  25 MP   │
 * │     2 / 3                                                        │
 * │                                                                  │
 * │  ── WEEKLY QUESTS ─────────────────── Resets in: 3d 14h ──     │
 * │                                                                  │
 * │  ★  Defeat the Elder Guardian      ░░░░░░░░░░░░░░░░░░ 100 MP  │
 * │                                                                  │
 * └──────────────────────────────────────────────────────────────────┘
 */
@Environment(EnvType.CLIENT)
public class QuestMenuScreen extends Screen {

    // ── Constants ──────────────────────────────────────────────────────────
    private static final int PANEL_MIN_W = 440;
    private static final int PANEL_MIN_H = 290;
    private static final int TAB_H       = 18;
    private static final int CONTENT_PAD = 8;

    // Tab colours — one per tab
    private static final int[] TAB_COL = {
        0xFF2255CC, // Quests — blue
        0xFFCC8800, // Quirk  — gold
        0xFF8833CC, // Uni    — purple
        0xFF0099AA, // Mana   — teal
        0xFF445566  // Info   — slate
    };
    private static final String[] TAB_LABELS = {
        "⚔  Quests", "⚡ Quirk", "🌀 Universal", "💧 Mana", "ℹ  Info"
    };

    // ── Data ──────────────────────────────────────────────────────────────
    private final int    magicPoints;
    private final float  mana, maxMana;
    private final List<QuestData> quests;
    private final String quirkId, quirkDisplayName;
    private final int    quirkLevel, poolLevel, regenLevel, effLevel;

    // ── Layout ────────────────────────────────────────────────────────────
    private int pX, pY, pW, pH;
    private int activeTab  = 0;
    private int hoveredTab = -1;
    private int scrollY    = 0;         // quest list scroll offset (px)
    private int contentMaxY = 0;        // measured height of quest content

    // ── Animation ─────────────────────────────────────────────────────────
    private float animTick  = 0f;
    private float[] tabPulse = new float[5]; // per-tab glow intensity
    private int    hoveredQuest = -1;

    // ─────────────────────────────────────────────────────────────────────
    public QuestMenuScreen(int mp, float mana, float maxMana, List<QuestData> quests,
                            String quirkId, int quirkLevel,
                            int poolLevel, int regenLevel, int effLevel) {
        super(Component.literal("Quest Menu"));
        this.magicPoints      = mp;
        this.mana             = mana;
        this.maxMana          = maxMana;
        this.quests           = quests;
        this.quirkId          = quirkId;
        this.quirkDisplayName = formatQuirkName(quirkId);
        this.quirkLevel       = quirkLevel;
        this.poolLevel        = poolLevel;
        this.regenLevel       = regenLevel;
        this.effLevel         = effLevel;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  INIT
    // ══════════════════════════════════════════════════════════════════════
    @Override
    protected void init() {
        pW = Math.max(PANEL_MIN_W, Math.min(this.width  - 40, 500));
        pH = Math.max(PANEL_MIN_H, Math.min(this.height - 40, 320));
        pX = (this.width  - pW) / 2;
        pY = (this.height - pH) / 2;

        int tabW = (pW - CONTENT_PAD * 2) / TAB_LABELS.length;
        for (int i = 0; i < TAB_LABELS.length; i++) {
            final int ti = i;
            addDrawableChild(Button.builder(Component.literal(TAB_LABELS[i]), b -> {
                activeTab = ti; scrollY = 0; clearChildren(); init();
            }).dimensions(pX + CONTENT_PAD + ti * tabW, pY + 22, tabW - 1, TAB_H).build());
        }

        // Close button
        addDrawableChild(Button.builder(Component.literal("✕"), b -> close())
            .dimensions(pX + pW - 16, pY + 3, 14, 12).build());

        // Upgrade buttons per tab
        int cy = pY + 22 + TAB_H + CONTENT_PAD + 4;
        switch (activeTab) {
            case 1 -> addQuirkButtons(cy);
            case 2 -> addUniversalButtons(cy);
            case 3 -> addManaButtons(cy);
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  RENDER
    // ══════════════════════════════════════════════════════════════════════
    @Override
    public void render(GuiGraphics ctx, int mx, int my, float delta) {
        animTick += delta;
        // Decay tab pulses
        for (int i = 0; i < 5; i++) tabPulse[i] = Math.max(0f, tabPulse[i] - delta * 0.04f);
        if (activeTab < 5) tabPulse[activeTab] = Math.min(1f, tabPulse[activeTab] + delta * 0.05f);

        renderBackground(ctx, mx, my, delta);
        renderPanel(ctx);
        renderHeader(ctx);
        renderTabs(ctx, mx, my);
        renderContent(ctx, mx, my);
        super.render(ctx, mx, my, delta);
    }

    // ── Panel ─────────────────────────────────────────────────────────────
    private void renderPanel(GuiGraphics ctx) {
        // Drop shadow
        ctx.fill(pX+4, pY+4, pX+pW+4, pY+pH+4, 0xBB000000);
        // Main background
        ctx.fill(pX, pY, pX+pW, pY+pH, 0xF20B0E22);
        // Subtle inner border
        drawBorder(ctx, pX, pY, pW, pH, 0xFF1A2244);
        drawBorder(ctx, pX+1, pY+1, pW-2, pH-2, 0x33334466);
        // Top accent bar
        ctx.fill(pX, pY, pX+pW, pY+21, 0xFF0E1330);
        ctx.fill(pX, pY+19, pX+pW, pY+21, 0xFF2244AA);
        // Bottom bar
        ctx.fill(pX, pY+pH-18, pX+pW, pY+pH, 0xFF080C1A);
        ctx.fill(pX, pY+pH-18, pX+pW, pY+pH-17, 0xFF1A2244);
    }

    // ── Header ────────────────────────────────────────────────────────────
    private void renderHeader(GuiGraphics ctx) {
        Minecraft mc = Minecraft.getInstance();

        // Title
        String title = "§b⚡ §e§lSUPERWARS V3";
        ctx.drawText(mc.textRenderer, title, pX + CONTENT_PAD, pY + 5, 0xFFFFFFFF, true);

        // Mini mana bar
        int mbW = 70, mbH = 7;
        int mbX = pX + pW - 200, mbY = pY + 7;
        float mpct = maxMana > 0 ? Math.min(1f, mana/maxMana) : 0f;
        ctx.fill(mbX, mbY, mbX+mbW, mbY+mbH, 0x55001122);
        drawBorder(ctx, mbX, mbY, mbW, mbH, 0x33224466);
        if (mpct > 0) {
            int mfc = manaColor(mpct);
            ctx.fill(mbX+1, mbY+1, mbX+1+(int)((mbW-2)*mpct), mbY+mbH-1, mfc);
            ctx.fill(mbX+1, mbY+1, mbX+1+(int)((mbW-2)*mpct), mbY+2, mixA(mfc, 0xFFFFFFFF, 0.3f));
        }
        String manaStr = (int)mana + "/" + (int)maxMana;
        ctx.drawText(mc.textRenderer, "§7" + manaStr,
            mbX + mbW/2 - mc.textRenderer.getWidth(manaStr)/2, mbY, 0xFFCCCCCC, false);

        // MP display
        String mpStr = "§6✦ §f" + magicPoints + " §8MP";
        ctx.drawText(mc.textRenderer, mpStr, mbX + mbW + 6, pY + 6, 0xFFFFAA00, true);
    }

    // ── Tabs ──────────────────────────────────────────────────────────────
    private void renderTabs(GuiGraphics ctx, int mx, int my) {
        Minecraft mc = Minecraft.getInstance();
        int tabW = (pW - CONTENT_PAD*2) / TAB_LABELS.length;

        for (int i = 0; i < TAB_LABELS.length; i++) {
            int tx = pX + CONTENT_PAD + i * tabW;
            int ty = pY + 22;
            boolean active  = i == activeTab;
            boolean hovered = mx >= tx && mx < tx+tabW && my >= ty && my < ty+TAB_H;
            if (hovered) hoveredTab = i; // track for tooltip

            int col  = TAB_COL[i];
            int r    = (col>>16)&0xFF, g = (col>>8)&0xFF, b = col&0xFF;

            // Background
            int bgA = active ? 0xCC : (hovered ? 0x88 : 0x44);
            ctx.fill(tx, ty, tx+tabW-1, ty+TAB_H, (bgA<<24)|(r<<16)|(g<<8)|b);

            // Active: bright top strip + bottom glow bar
            if (active) {
                float pulse = 0.7f + 0.3f * (float)Math.sin(animTick * 0.05f * Math.PI);
                ctx.fill(tx, ty, tx+tabW-1, ty+2, 0xCCFFFFFF);
                int glowA = (int)(pulse * 200);
                ctx.fill(tx, ty+TAB_H-2, tx+tabW-1, ty+TAB_H, (glowA<<24)|(col&0xFFFFFF));
            }

            // Side borders
            ctx.fill(tx, ty, tx+1, ty+TAB_H, (active?0xFF:0x66)<<24|(col&0xFFFFFF));
            ctx.fill(tx+tabW-2, ty, tx+tabW-1, ty+TAB_H, (active?0xFF:0x33)<<24|(col&0xFFFFFF));

            // Label
            String label = TAB_LABELS[i];
            int lw = mc.textRenderer.getWidth(label);
            int lx = tx + tabW/2 - lw/2;
            ctx.drawText(mc.textRenderer, label, lx, ty + 4,
                active ? 0xFFFFFFFF : (hovered ? 0xFFDDDDDD : 0xFFAAAAAA), false);
        }

        // Tab separator line
        ctx.fill(pX, pY+22+TAB_H, pX+pW, pY+22+TAB_H+1, 0x44334488);
    }

    // ── Content dispatch ──────────────────────────────────────────────────
    private void renderContent(GuiGraphics ctx, int mx, int my) {
        int cy = pY + 22 + TAB_H + CONTENT_PAD;
        int maxH = pY + pH - 20;
        // Clip content to panel interior
        switch (activeTab) {
            case 0 -> renderQuestsTab(ctx, cx(), cy, cw(), maxH, mx, my);
            case 1 -> renderQuirkTab(ctx, cx(), cy, cw(), maxH);
            case 2 -> renderUniversalTab(ctx, cx(), cy, cw(), maxH);
            case 3 -> renderManaTab(ctx, cx(), cy, cw(), maxH);
            case 4 -> renderInfoTab(ctx, cx(), cy, cw(), maxH);
        }

        // Bottom hint bar
        String hint = switch (activeTab) {
            case 0 -> "§8Scroll: §fMouseWheel  │  /qstats  │  /duel  │  /party";
            case 1 -> "§8Upgrade your Quirk level and unlock Sub-Abilities";
            case 2 -> "§8Unlock Naruto + JJK abilities usable by all Quirks";
            case 3 -> "§8Increase your Mana pool, regen rate, and efficiency";
            case 4 -> "§8Keybinds: §fF §8Primary  §fG/H/J/K §8Sub  §fV/B/N/,/. §8Universal";
            default -> "";
        };
        Minecraft mc = Minecraft.getInstance();
        ctx.drawText(mc.textRenderer, hint, pX + CONTENT_PAD, pY + pH - 14, 0xFF556688, false);
    }

    private int cx() { return pX + CONTENT_PAD; }
    private int cw() { return pW - CONTENT_PAD * 2; }

    // ══════════════════════════════════════════════════════════════════════
    //  TAB 0 — QUESTS
    // ══════════════════════════════════════════════════════════════════════
    private void renderQuestsTab(GuiGraphics ctx, int x, int y, int w, int maxY,
                                  int mx, int my) {
        Minecraft mc = Minecraft.getInstance();
        List<QuestData> daily  = quests.stream().filter(q -> !q.weekly()).toList();
        List<QuestData> weekly = quests.stream().filter(QuestData::weekly).toList();

        int oy = y - scrollY;   // offset y for scrolling
        int qi = 0;

        // Daily section
        oy = renderSectionHeader(ctx, mc, x, oy, w, "DAILY QUESTS",
            "§8Resets in: §f--:--:--", TAB_COL[0], maxY);

        for (QuestData q : daily) {
            boolean hovered = mx >= x && mx <= x+w && my >= oy && my < oy+34;
            if (hovered) hoveredQuest = qi;
            oy = renderQuestRow(ctx, mc, x, oy, w, q, hovered, maxY);
            qi++;
        }
        if (daily.isEmpty()) {
            if (oy < maxY) ctx.drawText(mc.textRenderer, "§8No daily quests assigned.", x+4, oy+4, 0xFF556677, false);
            oy += 14;
        }

        oy += 4;

        // Weekly section
        if (oy < maxY + 20) {
            oy = renderSectionHeader(ctx, mc, x, oy, w, "WEEKLY QUESTS",
                "§8Resets in: §f--d --h", TAB_COL[1], maxY);

            for (QuestData q : weekly) {
                boolean hovered = mx >= x && mx <= x+w && my >= oy && my < oy+34;
                if (hovered) hoveredQuest = qi;
                oy = renderQuestRow(ctx, mc, x, oy, w, q, hovered, maxY);
                qi++;
            }
            if (weekly.isEmpty()) {
                if (oy < maxY) ctx.drawText(mc.textRenderer, "§8No weekly quests assigned.", x+4, oy+4, 0xFF556677, false);
                oy += 14;
            }
        }

        contentMaxY = oy;

        // Scrollbar
        int totalH = contentMaxY - (y - scrollY) + scrollY;
        int viewH  = maxY - y;
        if (totalH > viewH) {
            int sbX  = pX + pW - 6;
            int sbH  = maxY - y;
            float ratio = (float) viewH / totalH;
            int barH = Math.max(20, (int)(sbH * ratio));
            int barY = y + (int)((float)scrollY / totalH * sbH);
            ctx.fill(sbX, y, sbX+4, y+sbH, 0x22FFFFFF);
            ctx.fill(sbX, barY, sbX+4, barY+barH, 0x88AACCFF);
        }
    }

    private int renderSectionHeader(GuiGraphics ctx, Minecraft mc,
                                     int x, int y, int w, String title, String right,
                                     int col, int maxY) {
        if (y + 14 > maxY + scrollY) return y + 14;
        int r=(col>>16)&0xFF, g=(col>>8)&0xFF, b=col&0xFF;
        ctx.fill(x, y, x+w, y+13, 0x33000000|(r/4<<16)|(g/4<<8)|b/4);
        ctx.fill(x, y+11, x+w, y+13, (0xCC<<24)|(r<<16)|(g<<8)|b);
        ctx.fill(x, y, x+3, y+13, (0xFF<<24)|(r<<16)|(g<<8)|b);
        ctx.drawText(mc.textRenderer, "§l"+title, x+6, y+2, col|0xFF000000, false);
        int rw = mc.textRenderer.getWidth(right);
        ctx.drawText(mc.textRenderer, right, x+w-rw, y+2, 0xFF778899, false);
        return y + 16;
    }

    private int renderQuestRow(GuiGraphics ctx, Minecraft mc,
                                int x, int y, int w, QuestData q,
                                boolean hovered, int maxY) {
        int rowH = 34;
        if (y + rowH > maxY + rowH) return y + rowH; // below visible area
        if (y + rowH < pY + 22 + TAB_H) return y + rowH; // above visible area

        // Background
        int bgAlpha = q.done() ? 0x20 : (hovered ? 0x30 : 0x18);
        int bgCol   = q.done() ? 0x002200 : (q.weekly() ? 0x110022 : 0x001122);
        ctx.fill(x, y, x+w, y+rowH-1, (bgAlpha<<24)|bgCol);
        if (hovered) ctx.fill(x, y, x+1, y+rowH-1, 0x99AACCFF);
        if (q.done()) ctx.fill(x, y, x+1, y+rowH-1, 0x9922CC44);

        // Status icon
        String icon   = q.done() ? "§a✔" : (q.weekly() ? "§d★" : "§8○");
        ctx.drawText(mc.textRenderer, icon, x+4, y+3, 0xFFFFFFFF, false);

        // Name
        String nameCol = q.done() ? "§a" : (hovered ? "§f" : "§e");
        String name = q.name().length() > 38 ? q.name().substring(0,38)+"…" : q.name();
        ctx.drawText(mc.textRenderer, nameCol + name, x+16, y+3, 0xFFFFFFFF, false);

        // Reward
        String reward = "§6+" + q.reward() + " MP";
        int rw = mc.textRenderer.getWidth(reward);
        ctx.drawText(mc.textRenderer, reward, x+w-rw-2, y+3, 0xFFFFAA00, false);

        // Progress bar
        int bx = x+16, by = y+14, bw = w-20;
        float pct = q.target() > 0 ? Math.min(1f, (float)q.progress()/q.target()) : 0f;

        // Track
        ctx.fill(bx, by, bx+bw, by+7, 0x44001122);
        drawBorder(ctx, bx, by, bw, 7, 0x22334466);

        // Fill
        if (pct > 0) {
            int fillCol = q.done() ? 0xFF22CC44 : (q.weekly() ? 0xFFAA44FF : 0xFF3366FF);
            int fillW = (int)((bw-2)*pct);
            ctx.fill(bx+1, by+1, bx+1+fillW, by+6, fillCol);
            // Highlight
            ctx.fill(bx+1, by+1, bx+1+fillW, by+2, mixA(fillCol, 0xFFFFFFFF, 0.4f));
            // Tip glow
            if (fillW > 2)
                ctx.fill(bx+fillW, by+1, bx+fillW+2, by+6, mixA(fillCol, 0xFFFFFFFF, 0.6f));
        }

        // Completion flash when done
        if (q.done()) {
            float flash = 0.15f + 0.08f*(float)Math.sin(animTick*0.08f*Math.PI);
            ctx.fill(bx+1, by+1, bx+bw-1, by+6, (int)(flash*255)<<24|0x44FF88);
        }

        // Progress text
        String progText = q.done() ? "§aDONE" : "§7" + q.progress() + " §8/ §7" + q.target();
        ctx.drawText(mc.textRenderer, progText, bx, by+9, 0xFF888888, false);

        // Category badge
        String cat = q.weekly() ? "§5[WEEKLY]" : "§3[DAILY]";
        ctx.drawText(mc.textRenderer, cat,
            x+w - mc.textRenderer.getWidth(cat) - 2, by+9, 0xFF667799, false);

        return y + rowH;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  TAB 1 — QUIRK
    // ══════════════════════════════════════════════════════════════════════
    private void renderQuirkTab(GuiGraphics ctx, int x, int y, int w, int maxY) {
        Minecraft mc = Minecraft.getInstance();

        // Quirk title
        String qTitle = quirkDisplayName.isEmpty() ? "No Quirk Assigned" : quirkDisplayName;
        ctx.drawText(mc.textRenderer, "§e§l" + qTitle, x, y, 0xFFFFDD44, true);
        y += 13;

        // Level bar
        ctx.drawText(mc.textRenderer, "§7Level: §e" + quirkLevel + " §8/ §710", x, y, 0xFFCCCCCC, false);
        y += 9;
        y = renderLevelBar(ctx, x, y, w, quirkLevel, 10, TAB_COL[1]);
        y += 5;

        // XP-to-next
        if (quirkLevel < 10) {
            int nextCost = levelCost(quirkLevel);
            ctx.drawText(mc.textRenderer, "§8Next level: §6" + nextCost + " MP", x, y, 0xFF667799, false);
        } else {
            ctx.drawText(mc.textRenderer, "§a§lMAX LEVEL REACHED", x, y, 0xFF22DD44, true);
        }
        y += 12;

        // Sub-abilities section header
        renderSubHeader(ctx, mc, x, y, w, "Sub-Abilities", 0xFF8833CC);
        y += 14;

        if (quirkId != null && QuirkRegistry.exists(quirkId)) {
            var quirk = QuirkRegistry.get(quirkId);
            for (var sa : quirk.getSubAbilities()) {
                if (y + 22 > maxY) break;
                boolean avail    = quirkLevel >= sa.getRequiredLevel();
                boolean unlocked = avail; // simplified
                int dotCol = unlocked ? 0xFF22CC44 : (avail ? 0xFFFFAA00 : 0xFF555555);
                String prefix = unlocked ? "§a▶ " : (avail ? "§e◈ " : "§8▷ ");

                ctx.fill(x, y, x+w, y+20, unlocked ? 0x12002200 : 0x0A000011);
                drawBorder(ctx, x, y, w, 20, unlocked ? 0x2222AA44 : 0x11223344);

                ctx.drawText(mc.textRenderer, prefix+"§f"+sa.getDisplayName(), x+4, y+2, 0xFFFFFFFF, false);
                String req = "§8Lv"+sa.getRequiredLevel()+" req";
                ctx.drawText(mc.textRenderer, req,
                    x+w-mc.textRenderer.getWidth(req)-4, y+2, 0xFF445566, false);
                ctx.drawText(mc.textRenderer, "§8"+sa.getDescription().substring(0,
                    Math.min(sa.getDescription().length(), 55)),
                    x+4, y+11, 0xFF556677, false);
                y += 22;
            }
        } else {
            ctx.drawText(mc.textRenderer, "§8Assign a Quirk first.", x+4, y+4, 0xFF445566, false);
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  TAB 2 — UNIVERSAL ABILITIES
    // ══════════════════════════════════════════════════════════════════════
    private void renderUniversalTab(GuiGraphics ctx, int x, int y, int w, int maxY) {
        Minecraft mc = Minecraft.getInstance();
        ctx.drawText(mc.textRenderer, "§d§lUniversal Abilities §8— §7Available to ALL Quirks",
            x, y, 0xFFCC88FF, true);
        y += 13;
        ctx.drawText(mc.textRenderer, "§8Unlock abilities from Naruto and Jujutsu Kaisen.",
            x, y, 0xFF556677, false);
        y += 12;

        String[] names  = {"Rasengan","Chidori","Shadow Clone Jutsu","Infinite Void","Malevolent Shrine"};
        String[] descs  = {
            "Spiralling chakra sphere — hold V to charge",
            "Lightning thrust dash — hold B for 0.75s",
            "Summons AI clones that fight for you",
            "Paralyses all enemies in range — hold , for 2s",
            "Continuous slashing AoE — hold . for 2s"
        };
        String[] icons  = {"🌀","⚡","👤","∞","✖"};
        int[]    costs  = {100,100,120,250,250};
        int[]    icols  = {0xFF3366FF,0xFF55AAFF,0xFFCCCCCC,0xFF6644FF,0xFFAA2222};

        for (int i = 0; i < names.length; i++) {
            if (y + 28 > maxY) break;
            int col = icols[i];
            ctx.fill(x, y, x+w, y+26, 0x15000011);
            ctx.fill(x, y, x+3, y+26, (0xCC<<24)|(col&0xFFFFFF));
            drawBorder(ctx, x, y, w, 26, (0x44<<24)|(col&0xFFFFFF));

            ctx.drawText(mc.textRenderer, "§f" + icons[i] + " §l" + names[i],
                x+6, y+2, col|0xFF000000, true);
            ctx.drawText(mc.textRenderer, "§8" + descs[i], x+6, y+12, 0xFF556677, false);

            String costStr = "§6" + costs[i] + " MP";
            ctx.drawText(mc.textRenderer, costStr,
                x+w-mc.textRenderer.getWidth(costStr)-4, y+7, 0xFFFFAA00, false);

            y += 29;
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  TAB 3 — MANA
    // ══════════════════════════════════════════════════════════════════════
    private void renderManaTab(GuiGraphics ctx, int x, int y, int w, int maxY) {
        Minecraft mc = Minecraft.getInstance();
        ctx.drawText(mc.textRenderer, "§b§lMana System", x, y, 0xFF44BBDD, true);
        y += 13;

        // Current mana large display
        String manaDisp = String.format("§b%.0f §8/ §b%.0f", mana, maxMana);
        ctx.drawText(mc.textRenderer, "§7Current Mana: " + manaDisp, x, y, 0xFFCCCCCC, false);
        y += 10;
        y = renderLevelBar(ctx, x, y, w, (int)mana, (int)maxMana, 0xFF2266CC);
        y += 10;

        // Three upgrade rows
        String[][] upgrades = {
            {"Pool",       "§7Max Mana per tier: 100 → 125 → 150 → 200 → 250 → 300",
             ""+poolLevel, "5", "§b"},
            {"Regen",      "§7Regen/s per tier: 2.0 → 3.0 → 4.0 → 6.0",
             ""+regenLevel, "3", "§3"},
            {"Efficiency", "§7Cost reduction per tier: 0% → 8% → 16% → 26%",
             ""+effLevel, "3", "§a"},
        };

        for (String[] u : upgrades) {
            if (y + 36 > maxY) break;
            int lv = Integer.parseInt(u[2]), max = Integer.parseInt(u[3]);
            ctx.fill(x, y, x+w, y+34, 0x15000011);
            drawBorder(ctx, x, y, w, 34, 0x22334466);

            ctx.drawText(mc.textRenderer, u[4] + "§l" + u[0] + " §8Lv"+lv+"/"+max,
                x+4, y+3, 0xFFCCCCCC, true);
            ctx.drawText(mc.textRenderer, u[1], x+4, y+14, 0xFF556677, false);

            // Mini level bar
            renderLevelBar(ctx, x+4, y+24, w-8, lv, max,
                u[0].equals("Pool") ? 0xFF2266CC :
                u[0].equals("Regen") ? 0xFF22AACC : 0xFF22CC88);
            y += 37;
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  TAB 4 — INFO
    // ══════════════════════════════════════════════════════════════════════
    private void renderInfoTab(GuiGraphics ctx, int x, int y, int w, int maxY) {
        Minecraft mc = Minecraft.getInstance();

        String[][] sections = {
            {"§e§lYOUR PROFILE", null},
            {"§7Quirk:",    "§e" + (quirkDisplayName.isEmpty() ? "None" : quirkDisplayName)},
            {"§7Level:",    "§e" + quirkLevel + " §8/ 10"},
            {"§7MP:",       "§6" + magicPoints},
            {"§7Mana:",     "§b" + (int)mana + " §8/ §b" + (int)maxMana},
            {null, null},
            {"§b§lKEYBINDS", null},
            {"§fF",         "§7Primary Ability"},
            {"§fG H J K",   "§7Sub-Abilities 1–4"},
            {"§fV",         "§7Rasengan     §fB §7Chidori"},
            {"§fN",         "§7Shadow Clone"},
            {"§f,",         "§7Infinite Void     §f. §7Malevolent Shrine"},
            {"§fM",         "§7Open this menu"},
            {null, null},
            {"§a§lCOMMANDS", null},
            {"§f/quests",   "§7Open this menu"},
            {"§f/qstats",   "§7Your personal stats"},
            {"§f/stats",    "§7Stats screen GUI"},
            {"§f/duel",     "§7Challenge a player"},
            {"§f/party",    "§7Party system"},
            {"§f/training", "§7Spawn training dummy"},
        };

        for (String[] row : sections) {
            if (y + 9 > maxY) break;
            if (row[0] == null) { y += 5; continue; }
            if (row[1] == null) {
                ctx.fill(x, y, x+w, y+11, 0x22112233);
                ctx.fill(x, y+9, x+w, y+11, 0x44334488);
                ctx.drawText(mc.textRenderer, row[0], x+2, y+1, 0xFFFFFFFF, false);
                y += 13;
            } else {
                ctx.drawText(mc.textRenderer, row[0], x+4, y, 0xFFCCCCCC, false);
                int kw = mc.textRenderer.getWidth(row[0]);
                ctx.drawText(mc.textRenderer, row[1], x+4+kw+6, y, 0xFFFFFFFF, false);
                y += 10;
            }
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  UPGRADE BUTTONS
    // ══════════════════════════════════════════════════════════════════════
    private void addQuirkButtons(int startY) {
        int y = startY + 60; // below the rendered quirk info
        if (quirkLevel < 10) {
            int cost = levelCost(quirkLevel);
            addBtn("§e▲ Level Up Quirk  §8(" + cost + " MP)", y, () -> {
                sendPkt(SuperwarsNetwork.QUIRK_UPGRADE_REQUEST, b -> { b.writeUtf("level"); b.writeInt(quirkLevel+1); });
                close();
            });
            y += 20;
        }
        if (quirkId != null && QuirkRegistry.exists(quirkId)) {
            for (var sa : QuirkRegistry.get(quirkId).getSubAbilities()) {
                if (y + 16 > pY+pH-22) break;
                if (quirkLevel >= sa.getRequiredLevel()) {
                    final String saId = sa.getId();
                    addBtn("§a▲ " + sa.getDisplayName() + "  §8(80 MP)", y, () -> {
                        sendPkt(SuperwarsNetwork.QUIRK_UPGRADE_REQUEST, b -> { b.writeUtf(saId); b.writeInt(2); });
                        close();
                    });
                    y += 18;
                }
            }
        }
    }

    private void addUniversalButtons(int startY) {
        int y = startY + 55;
        for (var ability : AbilityRegistry.getAll()) {
            if (y + 16 > pY+pH-22) break;
            addBtn("§d▲ Unlock " + ability.getDisplayName() + "  §8(" + ability.getUnlockCost() + " MP)", y, () -> {
                sendPkt(SuperwarsNetwork.UA_UPGRADE_REQUEST, b -> { b.writeUtf(ability.getId()); b.writeInt(1); });
                close();
            });
            y += 18;
        }
    }

    private void addManaButtons(int startY) {
        int y = startY + 120;
        String[][] upgrades = {{"pool","§b▲ Pool","60"},{"regen","§3▲ Regen","80"},{"efficiency","§a▲ Efficiency","150"}};
        for (String[] u : upgrades) {
            if (y + 16 > pY+pH-22) break;
            final String uid = u[0];
            addBtn(u[1] + " Upgrade  §8(" + u[2] + " MP)", y, () -> {
                sendPkt(SuperwarsNetwork.MANA_UPGRADE_REQUEST, b -> b.writeUtf(uid));
                close();
            });
            y += 18;
        }
    }

    private void addBtn(String label, int y, Runnable action) {
        addDrawableChild(Button.builder(Component.literal(label), b -> action.run())
            .dimensions(pX + CONTENT_PAD, y, pW - CONTENT_PAD*2, 15).build());
    }

    private void sendPkt(Identifier id, java.util.function.Consumer<net.minecraft.network.FriendlyByteBuf> writer) {
        net.minecraft.network.FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        writer.accept(buf);
        byte[] bytes = new byte[buf.readableBytes()]; buf.readBytes(bytes);
        ClientPlayNetworking.send(new SuperwarsNetwork.BytePayload(SuperwarsNetwork.type(id), bytes));
    }

    // ══════════════════════════════════════════════════════════════════════
    //  SHARED DRAWING HELPERS
    // ══════════════════════════════════════════════════════════════════════
    private int renderLevelBar(GuiGraphics ctx, int x, int y, int w, int cur, int max, int col) {
        float pct = max > 0 ? (float) cur / max : 0f;
        int h = 8;
        ctx.fill(x, y, x+w, y+h, 0x44001122);
        drawBorder(ctx, x, y, w, h, 0x22334466);
        if (pct > 0) {
            int fw = (int)((w-2)*pct);
            ctx.fill(x+1, y+1, x+1+fw, y+h-1, col);
            ctx.fill(x+1, y+1, x+1+fw, y+2, mixA(col, 0xFFFFFFFF, 0.35f));
            if (fw > 2) ctx.fill(x+fw, y+1, x+fw+2, y+h-1, mixA(col, 0xFFFFFFFF, 0.5f));
        }
        // Tick marks
        for (int i = 1; i < max; i++) {
            int tx = x + (int)(w * (float)i/max);
            ctx.fill(tx, y+2, tx+1, y+h-2, 0x22000000);
        }
        return y + h;
    }

    private void renderSubHeader(GuiGraphics ctx, Minecraft mc,
                                  int x, int y, int w, String text, int col) {
        ctx.fill(x, y, x+w, y+12, 0x22000011);
        ctx.fill(x, y+10, x+w, y+12, (0x88<<24)|(col&0xFFFFFF));
        ctx.drawText(mc.textRenderer, "§8── §7"+text+" §8──", x+4, y+1, 0xFF667799, false);
    }

    private void drawBorder(GuiGraphics ctx, int x, int y, int w, int h, int col) {
        ctx.fill(x,   y,   x+w, y+1,   col);
        ctx.fill(x,   y+h-1, x+w, y+h, col);
        ctx.fill(x,   y,   x+1, y+h,   col);
        ctx.fill(x+w-1, y, x+w, y+h,   col);
    }

    private int manaColor(float pct) {
        if (pct > 0.5f) return 0xFF2266FF;
        if (pct > 0.25f) return 0xFFFFCC00;
        return 0xFFFF4400;
    }

    private int mixA(int a, int b, float t) {
        int ar=(a>>16)&0xFF,ag=(a>>8)&0xFF,ab=a&0xFF;
        int br=(b>>16)&0xFF,bg=(b>>8)&0xFF,bb=b&0xFF;
        return 0xFF000000|(((int)(ar+(br-ar)*t))<<16)|(((int)(ag+(bg-ag)*t))<<8)|((int)(ab+(bb-ab)*t));
    }

    private static String formatQuirkName(String id) {
        if (id == null || id.isEmpty()) return "";
        return java.util.Arrays.stream(id.split("_"))
            .map(w -> w.isEmpty() ? "" : Character.toUpperCase(w.charAt(0)) + w.substring(1))
            .reduce("", (a,b) -> a.isEmpty() ? b : a+" "+b);
    }

    private static int levelCost(int fromLevel) {
        int[] costs = {0,0,50,70,100,150,200,250,300,350,400};
        return fromLevel < costs.length ? costs[fromLevel] : 400;
    }

    // ── Input ─────────────────────────────────────────────────────────────
    @Override
    public boolean mouseScrolled(double mx, double my, double hAmount, float vAmount) {
        if (activeTab == 0) {
            scrollY = Math.max(0, scrollY - (int)(vAmount * 12));
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 265 /* UP */)   { scrollY = Math.max(0, scrollY-14); return true; }
        if (key == 264 /* DOWN */) { scrollY += 14; return true; }
        if (key == 258 /* TAB */)  { activeTab = (activeTab+1)%5; scrollY=0; clearChildren(); init(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override public boolean shouldPause() { return false; }

    // ── Record ────────────────────────────────────────────────────────────
    public record QuestData(String id, String name, String description,
                             int progress, int target, int reward,
                             boolean done, boolean weekly) {}
}
