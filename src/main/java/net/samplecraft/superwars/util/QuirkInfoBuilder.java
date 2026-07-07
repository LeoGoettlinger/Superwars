package net.samplecraft.superwars.util;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.quirk.base.Quirk;
import net.samplecraft.superwars.quirk.base.SubAbility;

import java.util.ArrayList;
import java.util.List;

/**
 * Generates a Written Book ItemStack containing full Quirk information
 * for the /quirk info command.
 *
 * Each book contains:
 *   Page 1: Overview (name, tier, level, description)
 *   Page 2: Primary ability stats (damage, mana, cooldown per level)
 *   Page 3-6: Sub-ability descriptions
 *   Page 7: Upgrade costs and current unlock status
 *
 * Delivered to the player's inventory and auto-opened.
 */
public class QuirkInfoBuilder {

    public static ItemStack build(ServerPlayer player) {
        QuirkComponent qc = QuirkComponent.get(player);
        ManaComponent mc  = ManaComponent.get(player);
        if (qc == null || qc.getQuirk() == null) return ItemStack.EMPTY;

        Quirk quirk = qc.getQuirk();
        int level   = qc.getQuirkLevel();
        int mp      = qc != null ? qc.getMagicPoints() : 0;

        List<String> pages = new ArrayList<>();

        // ── Page 1: Overview ──────────────────────────────────────────────
        { String p1 = "§l" + quirk.getDisplayName() + "\n\n" +
            "§8Tier: §f" + quirk.getTier().name() + "\n" +
            "§8Level: §e" + level + "§8/10\n" +
            "§8Magic Points: §6" + mp + "\n\n" +
            "§8Mana: §b" + String.format("%.0f", mc != null ? mc.getCurrentMana() : 0) +
            "§8/§b" + String.format("%.0f", mc != null ? mc.getMaxMana() : 100) + "\n" +
            "§8Regen: §b" + String.format("%.1f", mc != null ? mc.getRegenPerSecond() : 2) + "/s\n" +
            "§8Efficiency: §b" + (int)((mc != null ? mc.getEfficiencyModifier() : 0)*100) + "%\n\n" +
            "§8Press §fF §8for primary.\n" +
            "§8G/H/J/K §8for sub-abilities.";
          pages.add("\"" + p1.replace("\n","\\n").replace("\"","\\\"") + "\""); }

        // ── Page 2: Next level cost ───────────────────────────────────────
        StringBuilder upgradeInfo = new StringBuilder("§lUpgrade Path\n\n");
        if (level < 10) {
            int cost = quirk.getLevelUpCost(level);
            upgradeInfo.append("§8Next Level Cost:\n§6").append(cost).append(" MP\n\n");
        } else {
            upgradeInfo.append("§aMax Level!\n\n");
        }
        upgradeInfo.append("§lSub-Abilities:\n");
        for (SubAbility sa : quirk.getSubAbilities()) {
            int saLevel = qc.getSubAbilityLevel(sa.getId());
            boolean unlocked = saLevel >= 1;
            boolean available = level >= sa.getRequiredLevel();
            upgradeInfo.append(unlocked ? "§a✔ " : (available ? "§e○ " : "§c✗ "))
                .append(sa.getDisplayName())
                .append(" §8(Lv").append(sa.getRequiredLevel()).append(")\n");
        }
        pages.add("\"" + upgradeInfo.toString().replace("\n", "\\n").replace("\"", "\\\"") + "\"");

        // ── Pages 3+: Sub-ability details ─────────────────────────────────
        for (SubAbility sa : quirk.getSubAbilities()) {
            int saLevel = qc.getSubAbilityLevel(sa.getId());
            String status = saLevel >= 1 ? "§aLv" + saLevel + "/3" : "§cLocked";
            String content = "§l" + sa.getDisplayName() + "\n" +
                "§8Unlock: §eLv" + sa.getRequiredLevel() + " Quirk\n" +
                "§8Status: " + status + "\n\n" +
                sa.getDescription() + "\n\n" +
                "§8Mana: §b" + (int)sa.getManaCost(Math.max(1, saLevel)) + "\n" +
                "§8CD: §f" + sa.getCooldownTicks(Math.max(1, saLevel)) / 20 + "s\n" +
                (saLevel < 3 ? "§8Upgrade: §6" + sa.getMpUpgradeCost(saLevel + 1) + " MP" : "§a§lMAX");
            pages.add("\"" + content.replace("\n", "\\n").replace("\"", "\\\"") + "\"");
        }

        // ── Assemble Written Book NBT ──────────────────────────────────────
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        CompoundTag nbt = new CompoundTag(); // book data written via components
        nbt.putString("title", quirk.getDisplayName() + " — Quirk Guide");
        nbt.putString("author", "Superwars v3");
        nbt.putByte("resolved", (byte)1);

        ListTag pageList = new ListTag();
        pages.forEach(p -> pageList.add(StringTag.valueOf(p)));
        nbt.put("pages", pageList);

        return book;
    }
}
