package net.samplecraft.superwars.permission;

/**
 * SuperwarsPermission — all permission nodes used by Superwars v3.
 *
 * ════════════════════════════════════════════════════════════════════════
 *  PERMISSION NODE REFERENCE
 * ════════════════════════════════════════════════════════════════════════
 *
 *  FORMAT:  superwars.<category>.<action>
 *
 *  ── PLAYER PERMISSIONS (granted to all players by default) ──────────
 *
 *  superwars.use                   Use your assigned Quirk
 *  superwars.quests                View and complete quests (/quests)
 *  superwars.stats                 View your own stats (/stats)
 *  superwars.stats.others          View other players' public stats
 *  superwars.duel                  Challenge players to duels (/duel)
 *  superwars.duel.bet              Place MP bets in duels
 *  superwars.duel.ranked           Participate in ranked ELO duels
 *  superwars.duel.spectate         Spectate active duels
 *  superwars.party                 Use the party system (/party)
 *  superwars.training              Spawn Training Dummies (/training spawn)
 *  superwars.training.types.boss   Spawn aggressive/boss type dummies
 *  superwars.quirk.reroll          Use Quirk Crystal to reroll Quirk
 *  superwars.upgrades              Spend MP on upgrades (Quest Menu)
 *  superwars.universal.rasengan    Unlock Rasengan
 *  superwars.universal.chidori     Unlock Chidori
 *  superwars.universal.shadow_clone Unlock Shadow Clone Jutsu
 *  superwars.universal.infinite_void Unlock Domain: Infinite Void
 *  superwars.universal.malevolent_shrine Unlock Domain: Malevolent Shrine
 *
 *  ── ADMIN PERMISSIONS (granted to OPs by default) ────────────────────
 *
 *  superwars.admin                 All admin permissions (wildcard)
 *  superwars.admin.quirk.assign    /quirk <player> <id|random>
 *  superwars.admin.quirk.setlevel  /quirk setlevel <player> <1-10>
 *  superwars.admin.quirk.lock      /quirk lock/unlock <player>
 *  superwars.admin.quirk.ban       /quirk ban/unban/banlist
 *  superwars.admin.quirk.inspect   /quirk inspect <player>
 *  superwars.admin.mana            /mana set/restore <player>
 *  superwars.admin.mp.give         /mp give <player|all> <amount>
 *  superwars.admin.mp.take         /mp take <player> <amount>
 *  superwars.admin.mp.set          /mp set <player> <amount>
 *  superwars.admin.mp.history      /mp history <player>
 *  superwars.admin.quest           /quest reset/complete/give <player>
 *  superwars.admin.ability         /ability give/take/reset <player>
 *  superwars.admin.duel.force      /duel force <p1> <p2>
 *  superwars.admin.duel.end        /duel end <player>
 *  superwars.admin.party           /party disband/listall (admin)
 *  superwars.admin.ban             /superwars ban/unban/banlist
 *  superwars.admin.event           /superwars event <type> <minutes>
 *  superwars.admin.broadcast       /superwars broadcast <msg>
 *  superwars.admin.stats           /stats admin <player>
 *  superwars.admin.training        /training remove all (admin)
 *  superwars.admin.reload          /superwars reload
 *  superwars.admin.backup          /superwars backup
 *  superwars.admin.debug           /superwars debug <player>
 *  superwars.admin.reset           /superwars reset <player>
 *  superwars.admin.tps             /superwars tps
 *  superwars.admin.db              /superwars db (database status)
 *
 *  ── SUPERADMIN ───────────────────────────────────────────────────────
 *  superwars.*                     All permissions
 */
public final class SuperwarsPermission {

    private SuperwarsPermission() {}

    // ── Player permissions ────────────────────────────────────────────────
    public static final String USE                     = "superwars.use";
    public static final String QUESTS                  = "superwars.quests";
    public static final String STATS                   = "superwars.stats";
    public static final String STATS_OTHERS            = "superwars.stats.others";
    public static final String DUEL                    = "superwars.duel";
    public static final String DUEL_BET                = "superwars.duel.bet";
    public static final String DUEL_RANKED             = "superwars.duel.ranked";
    public static final String DUEL_SPECTATE           = "superwars.duel.spectate";
    public static final String PARTY                   = "superwars.party";
    public static final String TRAINING                = "superwars.training";
    public static final String TRAINING_BOSS           = "superwars.training.types.boss";
    public static final String QUIRK_REROLL            = "superwars.quirk.reroll";
    public static final String UPGRADES                = "superwars.upgrades";
    public static final String UNIVERSAL_RASENGAN      = "superwars.universal.rasengan";
    public static final String UNIVERSAL_CHIDORI       = "superwars.universal.chidori";
    public static final String UNIVERSAL_SHADOW_CLONE  = "superwars.universal.shadow_clone";
    public static final String UNIVERSAL_INFINITE_VOID = "superwars.universal.infinite_void";
    public static final String UNIVERSAL_MAL_SHRINE    = "superwars.universal.malevolent_shrine";

    // ── Admin permissions ─────────────────────────────────────────────────
    public static final String ADMIN                   = "superwars.admin";
    public static final String ADMIN_QUIRK_ASSIGN      = "superwars.admin.quirk.assign";
    public static final String ADMIN_QUIRK_SETLEVEL    = "superwars.admin.quirk.setlevel";
    public static final String ADMIN_QUIRK_LOCK        = "superwars.admin.quirk.lock";
    public static final String ADMIN_QUIRK_BAN         = "superwars.admin.quirk.ban";
    public static final String ADMIN_QUIRK_INSPECT     = "superwars.admin.quirk.inspect";
    public static final String ADMIN_MANA              = "superwars.admin.mana";
    public static final String ADMIN_MP_GIVE           = "superwars.admin.mp.give";
    public static final String ADMIN_MP_TAKE           = "superwars.admin.mp.take";
    public static final String ADMIN_MP_SET            = "superwars.admin.mp.set";
    public static final String ADMIN_MP_HISTORY        = "superwars.admin.mp.history";
    public static final String ADMIN_QUEST             = "superwars.admin.quest";
    public static final String ADMIN_ABILITY           = "superwars.admin.ability";
    public static final String ADMIN_DUEL_FORCE        = "superwars.admin.duel.force";
    public static final String ADMIN_DUEL_END          = "superwars.admin.duel.end";
    public static final String ADMIN_PARTY             = "superwars.admin.party";
    public static final String ADMIN_BAN               = "superwars.admin.ban";
    public static final String ADMIN_EVENT             = "superwars.admin.event";
    public static final String ADMIN_BROADCAST         = "superwars.admin.broadcast";
    public static final String ADMIN_STATS             = "superwars.admin.stats";
    public static final String ADMIN_TRAINING          = "superwars.admin.training";
    public static final String ADMIN_RELOAD            = "superwars.admin.reload";
    public static final String ADMIN_BACKUP            = "superwars.admin.backup";
    public static final String ADMIN_DEBUG             = "superwars.admin.debug";
    public static final String ADMIN_RESET             = "superwars.admin.reset";
    public static final String ADMIN_TPS               = "superwars.admin.tps";
    public static final String ADMIN_DB                = "superwars.admin.db";

    /** Superadmin wildcard. */
    public static final String ALL                     = "superwars.*";
}
