package net.samplecraft.superwars.config;

import com.google.gson.annotations.SerializedName;

/**
 * messages.json — Customise every player-facing message in the mod.
 *
 * All messages support Minecraft colour codes (§e, §a, §c, etc.)
 * and the following placeholders (replaced at runtime):
 *
 *   {player}   — The player's name
 *   {quirk}    — The Quirk display name
 *   {level}    — The Quirk level
 *   {mp}       — Magic Points amount
 *   {mana}     — Mana amount
 *   {cooldown} — Cooldown remaining in seconds
 *   {quest}    — Quest display name
 *   {opponent} — Opponent's name (duel messages)
 *   {result}   — Duel result (WIN/LOSS/DRAW)
 *   {elo}      — ELO value
 *
 * Set any message to "" to suppress it entirely.
 */
public class MessagesConfig {

    // ── Welcome messages ──────────────────────────────────────────────────

    @SerializedName("welcome_new_player")
    public String welcomeNewPlayer =
        "\n§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
        "§e§l   ⚡ WELCOME TO SUPERWARS V3 ⚡\n" +
        "§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
        "§7You have been assigned the Quirk:\n" +
        "§b  ➤ §e{quirk}\n" +
        "§7Press §fF §7to use it! Type §f/quests §7for missions.\n" +
        "§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━";

    @SerializedName("welcome_returning_player")
    public String welcomeReturningPlayer =
        "§7[Superwars] Welcome back, §e{player}§7! Quirk: §e{quirk} §7(Lv{level}) | MP: §6{mp}";

    // ── Ability messages ──────────────────────────────────────────────────

    @SerializedName("not_enough_mana")
    public String notEnoughMana = "§bNot enough Mana!";

    @SerializedName("mana_locked")
    public String manaLocked = "§c⚡ MANA LOCKED — wait for recovery";

    @SerializedName("ability_on_cooldown")
    public String abilityOnCooldown = "§cAbility on cooldown! ({cooldown}s)";

    @SerializedName("quirk_erased")
    public String quirkErased = "§cYour Quirk is being erased!";

    @SerializedName("quirk_locked")
    public String quirkLocked = "§c🔒 Your Quirk is locked by an admin.";

    @SerializedName("mod_banned")
    public String modBanned = "§c[Superwars] You are banned from mod features.";

    // ── Quest messages ────────────────────────────────────────────────────

    @SerializedName("quest_complete")
    public String questComplete = "§a✔ Quest Complete: §f{quest} §a(+{mp} MP)";

    @SerializedName("streak_bonus")
    public String streakBonus = "§6⭐ {level}-day streak bonus! +{mp} MP";

    @SerializedName("daily_refresh")
    public String dailyRefresh = "§6Daily quests refreshed! Type §f/quests §6to view them.";

    @SerializedName("weekly_refresh")
    public String weeklyRefresh = "§5Weekly quests refreshed! Type §f/quests §5to view them.";

    // ── Duel messages ─────────────────────────────────────────────────────

    @SerializedName("duel_challenge_sent")
    public String duelChallengeSent = "§6⚔ Challenge sent to §e{opponent}§6!";

    @SerializedName("duel_challenge_received")
    public String duelChallengeReceived =
        "\n§6§l⚔ QUIRK DUEL CHALLENGE ⚔\n§e{player} §7challenges you!\n§7Type §f/duel accept §7to fight.";

    @SerializedName("duel_start")
    public String duelStart = "§6§l⚔ FIGHT! ⚔";

    @SerializedName("duel_countdown_3")
    public String duelCountdown3 = "§e§l3...";

    @SerializedName("duel_countdown_2")
    public String duelCountdown2 = "§e§l2...";

    @SerializedName("duel_countdown_1")
    public String duelCountdown1 = "§c§l1...";

    @SerializedName("duel_win")
    public String duelWin = "§a§l⚔ YOU WIN! §r§f(+{mp} MP)";

    @SerializedName("duel_loss")
    public String duelLoss = "§c§l⚔ DEFEAT. §r§7(+{mp} MP)";

    @SerializedName("duel_draw")
    public String duelDraw = "§e§l⚔ DRAW! §r§7(+{mp} MP)";

    @SerializedName("duel_broadcast")
    public String duelBroadcast = "§6⚔ §eDuel Result: §f{player} §6defeats §f{opponent}";

    @SerializedName("duel_warning_30s")
    public String duelWarning30s = "§e⚔ 30 seconds remaining!";

    @SerializedName("duel_warning_10s")
    public String duelWarning10s = "§c⚔ 10 seconds remaining!";

    // ── Party messages ────────────────────────────────────────────────────

    @SerializedName("party_created")
    public String partyCreated = "§6§l⚡ Party Created! Invite: §f/party invite <name>";

    @SerializedName("party_joined")
    public String partyJoined = "§e{player} §7joined the party! ({level}/{mp})";

    @SerializedName("party_left")
    public String partyLeft = "§e{player} §7left the party.";

    @SerializedName("party_kicked")
    public String partyKicked = "§cYou have been kicked from the party.";

    @SerializedName("party_chat_format")
    public String partyChatFormat = "§6[Party] §f{player}§8: §7{quest}";

    // ── Upgrade messages ──────────────────────────────────────────────────

    @SerializedName("quirk_leveled_up")
    public String quirkLeveledUp = "§e{quirk} §aupgraded to §eLv{level}§a!";

    @SerializedName("quirk_max_level")
    public String quirkMaxLevel = "§a{quirk} §eis at maximum level!";

    @SerializedName("not_enough_mp")
    public String notEnoughMp = "§cNot enough Magic Points! Need §f{mp}§c.";

    @SerializedName("free_upgrade_active")
    public String freeUpgradeActive = "§a✦ Free Upgrades event active — no MP cost!";

    // ── System messages ───────────────────────────────────────────────────

    @SerializedName("adrenaline_surge")
    public String adrenalineSurge = "§c⚡ ADRENALINE SURGE! +30%% speed & attack for 3s";

    @SerializedName("quirk_assigned_to_you")
    public String quirkAssignedToYou = "§7[Admin] Your Quirk was changed to: §e{quirk}";

    @SerializedName("config_reloaded")
    public String configReloaded = "§aSuperwars configs reloaded successfully.";

    @SerializedName("data_saved")
    public String dataSaved = "§aAll Superwars data saved.";

    /** Replace {placeholder} in a message string. */
    public static String fmt(String template, Object... keyValuePairs) {
        String result = template;
        for (int i = 0; i + 1 < keyValuePairs.length; i += 2) {
            result = result.replace("{" + keyValuePairs[i] + "}", String.valueOf(keyValuePairs[i+1]));
        }
        return result;
    }
}
