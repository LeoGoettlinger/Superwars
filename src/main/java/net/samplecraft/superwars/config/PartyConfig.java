package net.samplecraft.superwars.config;

import com.google.gson.annotations.SerializedName;

/**
 * party.json — Party system configuration.
 */
public class PartyConfig {

    /** Maximum players per party. Range: 2–16. Default: 4. */
    @SerializedName("max_party_size")
    public int maxPartySize = 4;

    /** Seconds a party invite is valid before expiring. Default: 60. */
    @SerializedName("invite_expire_seconds")
    public int inviteExpireSeconds = 60;

    /** Minutes a party member can be offline before auto-removed. Default: 5. */
    @SerializedName("offline_grace_minutes")
    public int offlineGraceMinutes = 5;

    /** Bonus MP percentage per extra party member. Default: 15 (→ +15% per member). */
    @SerializedName("mp_bonus_percent_per_member")
    public int mpBonusPercentPerMember = 15;

    /** Maximum MP bonus from party size (caps the total bonus). Default: 75 (5-person: 4×15%). */
    @SerializedName("max_mp_bonus_percent")
    public int maxMpBonusPercent = 75;

    /** Enable shared Mana mode toggle for parties. Default: true. */
    @SerializedName("shared_mana_mode_enabled")
    public boolean sharedManaModeEnabled = true;

    /** Allow party members to teleport to each other (/party tp). Default: true. */
    @SerializedName("party_tp_enabled")
    public boolean partyTpEnabled = true;

    /** Anti-spam cooldown for party chat in milliseconds. Default: 500 (0.5s). */
    @SerializedName("party_chat_cooldown_ms")
    public int partyChatCooldownMs = 500;

    /** Whether parties persist across server restarts. Default: true. */
    @SerializedName("persistent_parties")
    public boolean persistentParties = true;

    /** Whether non-leaders can invite members. Default: false (leader only). */
    @SerializedName("any_member_can_invite")
    public boolean anyMemberCanInvite = false;

    /** Quest types that share progress to all party members. */
    @SerializedName("shared_quest_types")
    public String[] sharedQuestTypes = {
        "KILL_ELDER_GUARDIAN", "DEFEAT_WARDEN", "SURVIVE_RAID", "KILL_MOBS_WITH_QUIRK"
    };
}
