package net.samplecraft.superwars.party;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;
import net.samplecraft.superwars.config.ConfigManager;
import net.samplecraft.superwars.config.PartyConfig;
import net.samplecraft.superwars.config.SuperwarsConfig;
import net.samplecraft.superwars.quest.Quest;
import net.samplecraft.superwars.quest.QuestManager;
import net.samplecraft.superwars.util.SoundUtil;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * PartyManager — fully featured group system for Superwars.
 *
 * ┌─────────────────────────────────────────────────────────────────┐
 * │  PARTY FEATURES                                                 │
 * │                                                                 │
 * │  Formation                                                      │
 * │    /party create          — Create a party (you are leader)     │
 * │    /party invite <player> — Send invite (leader only)           │
 * │    /party accept          — Join the party                      │
 * │    /party leave           — Leave the party                     │
 * │    /party disband         — Disband (leader only)               │
 * │    /party kick <player>   — Remove a member (leader only)       │
 * │    /party promote <player>— Transfer leadership                 │
 * │    /party list            — Show all members with HP/Quirk      │
 * │                                                                 │
 * │  Communication                                                  │
 * │    /pc <message>          — Party chat channel                  │
 * │    /party tp              — Teleport to party leader            │
 * │    /party tp <player>     — Teleport to specific member         │
 * │                                                                 │
 * │  Mechanics                                                      │
 * │    +15% MP bonus per extra member (max +45% at 4 members)       │
 * │    Boss/combat quest credit shared to all online members        │
 * │    Party boss bar showing all members' HP                       │
 * │    Persistent party (survives member disconnect up to 5 min)    │
 * │    Shared Mana Mode toggle: pool all Mana into one shared bank  │
 * │    Party exp boost: +10% xp from kills per extra member         │
 * │                                                                 │
 * │  Persistence                                                    │
 * │    Parties survive server restart IF all members listed online  │
 * │    Saved to world/data/superwars_parties.nbt                    │
 * └─────────────────────────────────────────────────────────────────┘
 */
public class PartyManager {

    // ── Constants ──────────────────────────────────────────────────────────
    private static final int DEFAULT_INVITE_EXPIRE_SECONDS = 60;
    private static final int DEFAULT_OFFLINE_GRACE_MINUTES = 5;
    private static final int DEFAULT_CHAT_COOLDOWN_MS = 500;

    // ── Party record ───────────────────────────────────────────────────────
    public static class Party {
        public final UUID   id;
        public UUID         leaderUuid;
        public final List<UUID>         members       = new ArrayList<>();
        public final Map<UUID, String>  memberNames   = new LinkedHashMap<>();
        public final Map<UUID, Integer> offlineTicks  = new HashMap<>();
        public boolean      sharedManaMode = false;
        public float        sharedManaPool = 0f;

        public Party(UUID leaderUuid, String leaderName) {
            this(UUID.randomUUID(), leaderUuid, leaderName);
        }

        private Party(UUID id, UUID leaderUuid, String leaderName) {
            this.id = id;
            this.leaderUuid = leaderUuid;
            members.add(leaderUuid);
            memberNames.put(leaderUuid, leaderName);
        }

        public boolean isFull()         { return members.size() >= maxPartySize(); }
        public boolean isLeader(UUID u) { return leaderUuid.equals(u); }
        public boolean isMember(UUID u) { return members.contains(u); }
        public int size()               { return members.size(); }

        /** Bonus MP multiplier, respecting the configured per-member amount and total cap. */
        public float mpBonus() {
            return mpBonusForSize(members.size());
        }

        int mpBonusPercentForSize(int partySize) {
            PartyConfig config = ConfigManager.getParty();
            int perMember = config != null ? config.mpBonusPercentPerMember
                : SuperwarsConfig.get().partyMpBonusPerMemberPercent;
            int maximum = config != null ? config.maxMpBonusPercent : 75;
            return PartyBonusPolicy.bonusPercent(partySize, perMember, maximum);
        }

        private float mpBonusForSize(int partySize) {
            return 1f + mpBonusPercentForSize(partySize) / 100f;
        }

        /** Remove a member's saved membership data and return their name for notifications. */
        String removeMemberRecord(UUID memberId) {
            String name = memberNames.getOrDefault(memberId, "A member");
            members.remove(memberId);
            memberNames.remove(memberId);
            offlineTicks.remove(memberId);
            return name;
        }
    }

    // ── Storage ───────────────────────────────────────────────────────────
    private static final Map<UUID, Party> PARTIES       = new ConcurrentHashMap<>();
    private static final Map<UUID, UUID>  PLAYER_PARTY  = new ConcurrentHashMap<>();
    private static final Map<UUID, UUID>  PENDING_INVITE= new ConcurrentHashMap<>(); // invitee → partyId
    private static final Map<UUID, Integer> INVITE_TICKS= new ConcurrentHashMap<>();
    private static final Map<UUID, Long>  CHAT_COOLDOWN = new ConcurrentHashMap<>();

    private static Path dataFile;
    private static MinecraftServer serverRef;

    private static PartyConfig partyConfig() {
        return ConfigManager.getParty();
    }

    private static int maxPartySize() {
        PartyConfig config = partyConfig();
        int configured = config != null ? config.maxPartySize : SuperwarsConfig.get().maxPartySize;
        return configured >= 2 && configured <= 16 ? configured : 4;
    }

    private static int inviteExpireSeconds() {
        PartyConfig config = partyConfig();
        int seconds = config != null ? config.inviteExpireSeconds : DEFAULT_INVITE_EXPIRE_SECONDS;
        return seconds >= 1 && seconds <= 3_600 ? seconds : DEFAULT_INVITE_EXPIRE_SECONDS;
    }

    private static int inviteExpireTicks() {
        return inviteExpireSeconds() * 20;
    }

    private static int offlineExpireTicks() {
        PartyConfig config = partyConfig();
        int minutes = config != null ? config.offlineGraceMinutes : DEFAULT_OFFLINE_GRACE_MINUTES;
        if (minutes < 1 || minutes > 1_440) minutes = DEFAULT_OFFLINE_GRACE_MINUTES;
        return minutes * 60 * 20;
    }

    private static long chatCooldownNanos() {
        PartyConfig config = partyConfig();
        int milliseconds = config != null ? config.partyChatCooldownMs : DEFAULT_CHAT_COOLDOWN_MS;
        if (milliseconds < 0 || milliseconds > 60_000) milliseconds = DEFAULT_CHAT_COOLDOWN_MS;
        return milliseconds * 1_000_000L;
    }

    private static boolean partyPersistenceEnabled() {
        PartyConfig config = partyConfig();
        return config == null || config.persistentParties;
    }

    private static boolean sharedManaEnabled() {
        PartyConfig config = partyConfig();
        return config == null || config.sharedManaModeEnabled;
    }

    public static void init(MinecraftServer server) {
        clearAllState();
        serverRef = server;
        dataFile  = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
            .resolve("data").resolve("superwars_parties.nbt");
        if (partyPersistenceEnabled()) load(server);
    }

    // ══════════════════════════════════════════════════════════════════════
    //  CREATE
    // ══════════════════════════════════════════════════════════════════════

    public static boolean create(ServerPlayer leader) {
        if (PLAYER_PARTY.containsKey(leader.getUUID())) {
            leader.sendSystemMessage(Component.literal("§cYou are already in a party! Use §f/party leave §cfirst."));
            return false;
        }
        Party party = new Party(leader.getUUID(), leader.getName().getString());
        PARTIES.put(party.id, party);
        PLAYER_PARTY.put(leader.getUUID(), party.id);

        leader.sendSystemMessage(Component.literal(
            "§6§l⚡ Party Created!\n" +
            "§7Invite players: §f/party invite <name>\n" +
            "§7Party chat: §f/pc <message>\n" +
            "§7Bonus: §a+15% MP §7per extra member"), false);
        SoundUtil.questComplete(leader);
        save();
        return true;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  INVITE
    // ══════════════════════════════════════════════════════════════════════

    public static boolean invite(ServerPlayer leader, ServerPlayer invitee) {
        UUID partyId = PLAYER_PARTY.get(leader.getUUID());
        if (partyId == null) {
            leader.sendSystemMessage(Component.literal("§cYou are not in a party! Use §f/party create §cfirst.")); return false; }

        Party party = PARTIES.get(partyId);
        PartyConfig config = partyConfig();
        if (!party.isLeader(leader.getUUID()) && (config == null || !config.anyMemberCanInvite)) {
            leader.sendSystemMessage(Component.literal("§cOnly the party leader can invite players.")); return false; }
        if (party.isFull()) {
            leader.sendSystemMessage(Component.literal("§cParty is full! (Max " + maxPartySize() + " members)")); return false; }
        if (PLAYER_PARTY.containsKey(invitee.getUUID())) {
            leader.sendSystemMessage(Component.literal("§c" + invitee.getName().getString() + " is already in a party.")); return false; }
        if (PENDING_INVITE.containsKey(invitee.getUUID())) {
            leader.sendSystemMessage(Component.literal("§c" + invitee.getName().getString() + " already has a pending invite.")); return false; }

        PENDING_INVITE.put(invitee.getUUID(), partyId);
        INVITE_TICKS.put(invitee.getUUID(), inviteExpireTicks());

        leader.sendSystemMessage(Component.literal("§aInvite sent to §f" + invitee.getName().getString()
            + "§a! (" + inviteExpireSeconds() + "s)"));
        invitee.sendSystemMessage(Component.literal(
            "\n§6§l⚡ PARTY INVITE ⚡\n" +
            "§e" + leader.getName().getString() + " §7invites you to their party!\n" +
            "§7Members: §f" + party.size() + "§7/§f" + maxPartySize() + "\n" +
            "§7MP Bonus: §a+" + party.mpBonusPercentForSize(party.size() + 1) + "%\n" +
            "§7Type §f/party accept §7to join. §8(" + inviteExpireSeconds() + "s)"), false);
        SoundUtil.questComplete(invitee);
        return true;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  ACCEPT
    // ══════════════════════════════════════════════════════════════════════

    public static boolean accept(ServerPlayer player, MinecraftServer server) {
        UUID partyId = PENDING_INVITE.remove(player.getUUID());
        INVITE_TICKS.remove(player.getUUID());
        if (partyId == null) {
            player.sendSystemMessage(Component.literal("§cNo pending party invite!")); return false; }

        Party party = PARTIES.get(partyId);
        if (party == null) {
            player.sendSystemMessage(Component.literal("§cParty no longer exists.")); return false; }
        boolean alreadyInParty = PLAYER_PARTY.containsKey(player.getUUID());
        boolean partyFull = party.isFull();
        if (!PartyInvitePolicy.canJoin(alreadyInParty, partyFull)) {
            if (alreadyInParty) {
                player.sendSystemMessage(Component.literal("§cYou are already in a party; the invite was cancelled."));
            } else {
                player.sendSystemMessage(Component.literal("§cParty is now full!"));
            }
            return false;
        }

        party.members.add(player.getUUID());
        party.memberNames.put(player.getUUID(), player.getName().getString());
        PLAYER_PARTY.put(player.getUUID(), partyId);

        // Notify all current members
        broadcastParty(party, "§e" + player.getName().getString() + " §7joined the party! §8(" +
            party.size() + "/" + maxPartySize() + ")", server);

        // Show party info to joiner
        player.sendSystemMessage(Component.literal(
            "§6§l⚡ Joined Party!\n" +
            "§7Members: §f" + getMembersString(party) + "\n" +
            "§7MP Bonus: §a+" + (int)((party.mpBonus() - 1) * 100) + "%\n" +
            "§7Party chat: §f/pc <message>"), false);
        SoundUtil.questComplete(player);
        save();
        return true;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  LEAVE
    // ══════════════════════════════════════════════════════════════════════

    public static boolean leave(ServerPlayer player, MinecraftServer server) {
        UUID partyId = PLAYER_PARTY.remove(player.getUUID());
        if (partyId == null) {
            player.sendSystemMessage(Component.literal("§cYou are not in a party!")); return false; }

        Party party = PARTIES.get(partyId);
        if (party == null) return false;
        party.members.remove(player.getUUID());
        party.memberNames.remove(player.getUUID());
        party.offlineTicks.remove(player.getUUID());

        player.sendSystemMessage(Component.literal("§7You left the party."));

        if (party.members.isEmpty()) {
            PARTIES.remove(partyId);
        } else if (party.leaderUuid.equals(player.getUUID())) {
            // Transfer leadership
            UUID newLeader = party.members.get(0);
            party.leaderUuid = newLeader;
            broadcastParty(party,
                "§e" + player.getName().getString() + " §7left. Leadership transferred to §e" +
                party.memberNames.getOrDefault(newLeader, "Unknown") + "§7.", server);
        } else {
            broadcastParty(party, "§e" + player.getName().getString() + " §7left the party.", server);
        }
        save();
        return true;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  DISBAND
    // ══════════════════════════════════════════════════════════════════════

    public static boolean disband(ServerPlayer leader, MinecraftServer server) {
        UUID partyId = PLAYER_PARTY.get(leader.getUUID());
        if (partyId == null) {
            leader.sendSystemMessage(Component.literal("§cYou are not in a party!")); return false; }
        Party party = PARTIES.get(partyId);
        if (!party.isLeader(leader.getUUID())) {
            leader.sendSystemMessage(Component.literal("§cOnly the party leader can disband the party!")); return false; }

        broadcastParty(party, "§c" + leader.getName().getString() + " disbanded the party.", server);
        party.members.forEach(PLAYER_PARTY::remove);
        PARTIES.remove(partyId);
        save();
        return true;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  KICK
    // ══════════════════════════════════════════════════════════════════════

    public static boolean kick(ServerPlayer leader, ServerPlayer target, MinecraftServer server) {
        UUID partyId = PLAYER_PARTY.get(leader.getUUID());
        if (partyId == null) { leader.sendSystemMessage(Component.literal("§cYou are not in a party!")); return false; }
        Party party = PARTIES.get(partyId);
        if (!party.isLeader(leader.getUUID())) {
            leader.sendSystemMessage(Component.literal("§cOnly the party leader can kick members.")); return false; }
        if (target.getUUID().equals(leader.getUUID())) {
            leader.sendSystemMessage(Component.literal("§cYou cannot kick yourself. Use §f/party disband§c.")); return false; }
        if (!party.isMember(target.getUUID())) {
            leader.sendSystemMessage(Component.literal("§c" + target.getName().getString() + " is not in your party.")); return false; }

        party.members.remove(target.getUUID());
        party.memberNames.remove(target.getUUID());
        PLAYER_PARTY.remove(target.getUUID());
        target.sendSystemMessage(Component.literal("§cYou have been kicked from the party."));
        broadcastParty(party, "§e" + target.getName().getString() + " §7was kicked from the party.", server);
        save();
        return true;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  PROMOTE
    // ══════════════════════════════════════════════════════════════════════

    public static boolean promote(ServerPlayer leader, ServerPlayer target, MinecraftServer server) {
        UUID partyId = PLAYER_PARTY.get(leader.getUUID());
        if (partyId == null) { leader.sendSystemMessage(Component.literal("§cYou are not in a party!")); return false; }
        Party party = PARTIES.get(partyId);
        if (!party.isLeader(leader.getUUID())) {
            leader.sendSystemMessage(Component.literal("§cOnly the leader can promote.")); return false; }
        if (!party.isMember(target.getUUID())) {
            leader.sendSystemMessage(Component.literal("§c" + target.getName().getString() + " is not in your party.")); return false; }

        party.leaderUuid = target.getUUID();
        broadcastParty(party, "§e" + target.getName().getString() + " §6is now the party leader!", server);
        save();
        return true;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  PARTY LIST (with HP bars)
    // ══════════════════════════════════════════════════════════════════════

    public static void list(ServerPlayer player, MinecraftServer server) {
        UUID partyId = PLAYER_PARTY.get(player.getUUID());
        if (partyId == null) { player.sendSystemMessage(Component.literal("§7You are not in a party.")); return; }
        Party party = PARTIES.get(partyId);

        StringBuilder sb = new StringBuilder(
            "§6§l━━━━━━ ⚡ Party (" + party.size() + "/" +
            maxPartySize() + ") ━━━━━━\n");

        party.members.forEach(uuid -> {
            boolean isLeader = party.isLeader(uuid);
            boolean offline  = !PLAYER_PARTY.containsKey(uuid)
                || server.getPlayerList().getPlayer(uuid) == null;
            String name = party.memberNames.getOrDefault(uuid, "?");

            String prefix = isLeader ? "§6★ " : "§7  ";
            String status;
            if (offline) {
                status = "§8(offline)";
            } else {
                ServerPlayer member = server.getPlayerList().getPlayer(uuid);
                if (member != null) {
                    float hpFrac = member.getHealth() / member.getMaxHealth();
                    String hpBar = hpBar(hpFrac, 6);
                    QuirkComponent qc = QuirkComponent.get(member);
                    String quirkName = qc != null && qc.getQuirk() != null
                        ? "§8[§e" + shortenName(qc.getQuirk().getDisplayName(), 10) + "§8]"
                        : "";
                    ManaComponent mc = ManaComponent.get(member);
                    String manaStr = mc != null
                        ? " §b" + (int) mc.getCurrentMana() + "✦"
                        : "";
                    status = hpBar + manaStr + " " + quirkName;
                } else {
                    status = "§8(offline)";
                }
            }
            sb.append(prefix).append("§f").append(name).append(" ").append(status).append("\n");
        });

        sb.append("§7MP Bonus: §a+").append((int)((party.mpBonus() - 1) * 100)).append("%");
        if (party.sharedManaMode) sb.append(" §b| Shared Mana: ON");
        sb.append("\n§6§l━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        player.sendSystemMessage(Component.literal(sb.toString()));
    }

    // ══════════════════════════════════════════════════════════════════════
    //  PARTY CHAT
    // ══════════════════════════════════════════════════════════════════════

    public static boolean chat(ServerPlayer sender, String message, MinecraftServer server) {
        UUID partyId = PLAYER_PARTY.get(sender.getUUID());
        if (partyId == null) {
            sender.sendSystemMessage(Component.literal("§cYou are not in a party!")); return false; }

        // Anti-spam uses a monotonic clock so wall-clock adjustments cannot bypass the cooldown.
        long now = System.nanoTime();
        Long last = CHAT_COOLDOWN.get(sender.getUUID());
        long cooldown = chatCooldownNanos();
        if (last != null) {
            long elapsed = now - last;
            if (elapsed < 0 || elapsed < cooldown) {
                sender.sendSystemMessage(Component.literal("§cPlease wait before chatting again.")); return false;
            }
        }
        CHAT_COOLDOWN.put(sender.getUUID(), now);

        Party party = PARTIES.get(partyId);
        String formatted = "§6[Party] §f" + sender.getName().getString() + "§8: §7" + message;
        broadcastParty(party, formatted, server);
        return true;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  TELEPORT
    // ══════════════════════════════════════════════════════════════════════

    public static boolean tp(ServerPlayer player, String targetName, MinecraftServer server) {
        PartyConfig config = partyConfig();
        if (config != null && !config.partyTpEnabled) {
            player.sendSystemMessage(Component.literal("§cParty teleport is disabled on this server."));
            return false;
        }
        UUID partyId = PLAYER_PARTY.get(player.getUUID());
        if (partyId == null) { player.sendSystemMessage(Component.literal("§cYou are not in a party!")); return false; }
        Party party = PARTIES.get(partyId);

        // Find target by name (leader if no name given)
        UUID targetUuid = targetName == null ? party.leaderUuid : party.members.stream()
            .filter(u -> party.memberNames.getOrDefault(u, "").equalsIgnoreCase(targetName))
            .findFirst().orElse(null);

        if (targetUuid == null) {
            player.sendSystemMessage(Component.literal("§cMember §f" + targetName + " §cnot found in your party.")); return false; }

        ServerPlayer target = server.getPlayerList().getPlayer(targetUuid);
        if (target == null) {
            player.sendSystemMessage(Component.literal("§cThat party member is offline.")); return false; }
        if (target.getUUID().equals(player.getUUID())) {
            player.sendSystemMessage(Component.literal("§cYou can't teleport to yourself!")); return false; }

        player.teleportTo((net.minecraft.server.level.ServerLevel) target.level(),
            target.getX(), target.getY(), target.getZ(), java.util.Set.of(),
            target.getYRot(), target.getXRot(), false);
        player.sendSystemMessage(Component.literal("§7Teleported to §e" + target.getName().getString() + "§7."));
        target.sendSystemMessage(Component.literal("§7" + player.getName().getString() + " §7teleported to you."));
        return true;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  SHARED MANA MODE
    // ══════════════════════════════════════════════════════════════════════

    public static void toggleSharedMana(ServerPlayer leader, MinecraftServer server) {
        if (!sharedManaEnabled()) {
            leader.sendSystemMessage(Component.literal("§cShared Mana Mode is disabled on this server."));
            return;
        }
        UUID partyId = PLAYER_PARTY.get(leader.getUUID());
        if (partyId == null) { leader.sendSystemMessage(Component.literal("§cYou are not in a party!")); return; }
        Party party = PARTIES.get(partyId);
        if (!party.isLeader(leader.getUUID())) {
            leader.sendSystemMessage(Component.literal("§cOnly the leader can toggle Shared Mana Mode.")); return; }

        party.sharedManaMode = !party.sharedManaMode;
        String state = party.sharedManaMode ? "§aON" : "§cOFF";
        broadcastParty(party, "§bShared Mana Mode: " + state +
            (party.sharedManaMode ? "\n§7All party members share a combined Mana pool." : ""), server);
        save();
    }

    // ══════════════════════════════════════════════════════════════════════
    //  TICK
    // ══════════════════════════════════════════════════════════════════════

    public static void tick() {
        // Tick invite expiry
        INVITE_TICKS.entrySet().removeIf(e -> {
            int t = e.getValue() - 1;
            INVITE_TICKS.put(e.getKey(), t);
            if (t <= 0) { PENDING_INVITE.remove(e.getKey()); return true; }
            return false;
        });

        if (serverRef == null) return;

        // Tick offline member cleanup + shared mana sync
        PARTIES.forEach((partyId, party) -> {
            tickOfflineMembers(party, serverRef);
            if (!sharedManaEnabled()) party.sharedManaMode = false;
            if (party.sharedManaMode) tickSharedMana(party, serverRef);
        });
    }

    private static void tickOfflineMembers(Party party, MinecraftServer server) {
        List<UUID> toRemove = new ArrayList<>();
        for (UUID uuid : party.members) {
            ServerPlayer p = server.getPlayerList().getPlayer(uuid);
            if (p == null) {
                // Offline — increment offline timer
                int offTicks = party.offlineTicks.merge(uuid, 1, Integer::sum);
                if (offTicks >= offlineExpireTicks()) toRemove.add(uuid);
            } else {
                party.offlineTicks.remove(uuid);
            }
        }
        toRemove.forEach(uuid -> {
            String memberName = party.removeMemberRecord(uuid);
            PLAYER_PARTY.remove(uuid);
            if (party.members.isEmpty()) {
                PARTIES.remove(party.id);
            } else if (party.leaderUuid.equals(uuid)) {
                party.leaderUuid = party.members.get(0);
            }
            broadcastParty(party, "§8" + memberName +
                " was removed from the party (offline too long).", server);
        });
        if (!toRemove.isEmpty()) save();
    }

    private static void tickSharedMana(Party party, MinecraftServer server) {
        // Collect all mana from online members into the shared pool
        // Then distribute evenly
        if (serverRef == null || party.members.size() < 2) return;

        List<ManaComponent> manaComps = new ArrayList<>();
        for (UUID uuid : party.members) {
            ServerPlayer p = server.getPlayerList().getPlayer(uuid);
            if (p != null) {
                ManaComponent mc = ManaComponent.get(p);
                if (mc != null) manaComps.add(mc);
            }
        }
        if (manaComps.isEmpty()) return;

        float[] maximums = new float[manaComps.size()];
        double total = 0d;
        for (int i = 0; i < manaComps.size(); i++) {
            ManaComponent component = manaComps.get(i);
            maximums[i] = component.getMaxMana();
            float current = component.getCurrentMana();
            if (Float.isFinite(current) && current > 0f) total += current;
        }
        float[] shares = SharedManaPolicy.distribute(total, maximums);
        for (int i = 0; i < manaComps.size(); i++) {
            manaComps.get(i).syncSharedMana(shares[i]);
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  QUEST CREDIT SHARING
    // ══════════════════════════════════════════════════════════════════════

    public static void shareQuestCredit(ServerPlayer player, Quest.Type type,
                                         int amount, MinecraftServer server) {
        UUID partyId = PLAYER_PARTY.get(player.getUUID());
        if (partyId == null) return;
        Party party = PARTIES.get(partyId);
        if (party == null || party.size() <= 1) return;

        PartyConfig config = partyConfig();
        String[] configuredTypes = config != null ? config.sharedQuestTypes : null;
        if (!PartyQuestPolicy.isShareable(type != null ? type.name() : null, configuredTypes)) return;

        for (UUID memberId : party.members) {
            if (memberId.equals(player.getUUID())) continue;
            ServerPlayer member = server.getPlayerList().getPlayer(memberId);
            if (member != null) {
                QuestManager.progressSharedQuest(member, type, amount);
                member.sendSystemMessage(Component.literal("§6[Party] §7Quest credit shared from §e" +
                    player.getName().getString()), true);
            }
        }
    }

    public static int applyPartyBonus(ServerPlayer player, int baseMp) {
        UUID partyId = PLAYER_PARTY.get(player.getUUID());
        if (partyId == null) return baseMp;
        Party party = PARTIES.get(partyId);
        if (party == null || party.size() <= 1) return baseMp;
        return (int)(baseMp * party.mpBonus());
    }

    // ══════════════════════════════════════════════════════════════════════
    //  UTILITIES
    // ══════════════════════════════════════════════════════════════════════

    /** Clear connection-scoped state without removing the member from their persistent party. */
    public static void onPlayerDisconnect(UUID playerId) {
        if (playerId == null) return;
        PENDING_INVITE.remove(playerId);
        INVITE_TICKS.remove(playerId);
        CHAT_COOLDOWN.remove(playerId);
    }

    public static boolean isInParty(UUID uuid) { return PLAYER_PARTY.containsKey(uuid); }

    public static Optional<Party> getParty(UUID playerUuid) {
        UUID partyId = PLAYER_PARTY.get(playerUuid);
        return partyId != null ? Optional.ofNullable(PARTIES.get(partyId)) : Optional.empty();
    }

    public static Collection<Party> getAllParties() { return PARTIES.values(); }

    /** Save this world's party data, then release all world and server references. */
    public static void shutdown() {
        save();
        clearAllState();
    }

    public static void clearAllState() {
        PARTIES.clear();
        PLAYER_PARTY.clear();
        PENDING_INVITE.clear();
        INVITE_TICKS.clear();
        CHAT_COOLDOWN.clear();
        dataFile = null;
        serverRef = null;
    }

    private static void broadcastParty(Party party, String message, MinecraftServer server) {
        party.members.forEach(uuid -> {
            ServerPlayer member = server.getPlayerList().getPlayer(uuid);
            if (member != null) member.sendSystemMessage(Component.literal(message));
        });
    }

    private static String getMembersString(Party party) {
        return party.memberNames.values().stream().collect(Collectors.joining("§8, §f"));
    }

    private static String hpBar(float fraction, int segments) {
        int filled = (int)(fraction * segments);
        String color = fraction > 0.5f ? "§a" : fraction > 0.25f ? "§e" : "§c";
        return color + "█".repeat(Math.max(0, filled)) + "§8" + "░".repeat(Math.max(0, segments - filled));
    }

    private static String shortenName(String s, int max) {
        return s.length() > max ? s.substring(0, max) + "…" : s;
    }

    // ══════════════════════════════════════════════════════════════════════
    //  PERSISTENCE
    // ══════════════════════════════════════════════════════════════════════

    private static void save() {
        if (dataFile == null || !partyPersistenceEnabled()) return;
        try {
            Files.createDirectories(dataFile.getParent());
            CompoundTag root = new CompoundTag();
            ListTag list = new ListTag();
            PARTIES.forEach((id, party) -> {
                CompoundTag p = new CompoundTag();
                p.putString("id", party.id.toString());
                p.putString("leader", party.leaderUuid.toString());
                p.putBoolean("sharedMana", party.sharedManaMode);
                ListTag members = new ListTag();
                party.members.forEach(uuid -> {
                    CompoundTag m = new CompoundTag();
                    m.putString("uuid", uuid.toString());
                    m.putString("name", party.memberNames.getOrDefault(uuid, "Unknown"));
                    members.add(m);
                });
                p.put("members", members);
                list.add(p);
            });
            root.put("parties", list);
            net.minecraft.nbt.NbtIo.writeCompressed(root, dataFile);
        } catch (Exception e) {
            net.samplecraft.superwars.SuperwarsMain.LOGGER.error("[Superwars] Failed to save parties: {}", e.getMessage());
        }
    }

    static Party restoreParty(CompoundTag tag) {
        UUID leaderUuid;
        try {
            leaderUuid = UUID.fromString(tag.getString("leader").orElse(""));
        } catch (IllegalArgumentException invalidLeader) {
            leaderUuid = null;
        }

        UUID partyId;
        try {
            partyId = UUID.fromString(tag.getString("id").orElse(""));
        } catch (IllegalArgumentException missingOrInvalidId) {
            // Older saves without an id remain loadable; new saves always preserve it.
            partyId = UUID.randomUUID();
        }

        ListTag savedMembers = tag.getList("members").orElse(new ListTag());
        LinkedHashMap<UUID, String> restoredMembers = new LinkedHashMap<>();
        for (int i = 0; i < savedMembers.size(); i++) {
            CompoundTag member = savedMembers.getCompound(i).orElse(null);
            if (member == null) continue;
            try {
                UUID memberId = UUID.fromString(member.getString("uuid").orElse(""));
                restoredMembers.putIfAbsent(memberId, member.getString("name").orElse("Unknown"));
            } catch (IllegalArgumentException malformedMember) {
                // Ignore an invalid member record without losing the rest of the party.
            }
        }
        if (restoredMembers.isEmpty()) return null;
        if (leaderUuid == null || !restoredMembers.containsKey(leaderUuid)) {
            leaderUuid = restoredMembers.keySet().iterator().next();
        }

        Party party = new Party(partyId, leaderUuid, restoredMembers.get(leaderUuid));
        party.members.clear();
        party.memberNames.clear();
        restoredMembers.forEach((uuid, name) -> {
            party.members.add(uuid);
            party.memberNames.put(uuid, name);
        });
        party.sharedManaMode = tag.getBoolean("sharedMana").orElse(false);
        return party;
    }

    private static void load(MinecraftServer server) {
        if (dataFile == null || !Files.exists(dataFile)) return;
        try {
            CompoundTag root = net.minecraft.nbt.NbtIo.readCompressed(dataFile,
                net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            ListTag list = root.getList("parties").orElse(new ListTag());
            for (int i = 0; i < list.size(); i++) {
                try {
                    CompoundTag tag = list.getCompound(i).orElse(null);
                    if (tag == null) continue;
                    Party party = restoreParty(tag);
                    if (party == null || PARTIES.containsKey(party.id)
                            || party.members.stream().anyMatch(PLAYER_PARTY::containsKey)) {
                        continue;
                    }
                    PARTIES.put(party.id, party);
                    party.members.forEach(uuid -> PLAYER_PARTY.put(uuid, party.id));
                } catch (RuntimeException malformedParty) {
                    net.samplecraft.superwars.SuperwarsMain.LOGGER.warn(
                        "[Superwars] Skipping malformed party record {}: {}", i, malformedParty.getMessage());
                }
            }
            net.samplecraft.superwars.SuperwarsMain.LOGGER.info("[Superwars] Loaded {} parties.", PARTIES.size());
        } catch (Exception e) {
            net.samplecraft.superwars.SuperwarsMain.LOGGER.warn("[Superwars] Could not load parties: {}", e.getMessage());
        }
    }
}
