package net.samplecraft.superwars.network;

import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.component.ManaComponent;
import net.samplecraft.superwars.component.QuirkComponent;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

public class SuperwarsNetwork {
    private static final RequestRateLimiter QUEST_MENU_LIMITER =
        new RequestRateLimiter(TimeUnit.MILLISECONDS.toNanos(500));

    /** Simple payload that wraps a channel ID + raw bytes. */
    public record BytePayload(CustomPacketPayload.Type<BytePayload> type, byte[] data)
            implements CustomPacketPayload {
        @Override public CustomPacketPayload.Type<BytePayload> type() { return type; }
    }

    // ---- Channel IDs ----
    public static final Identifier SYNC_MANA           = id("sync_mana");
    public static final Identifier SYNC_QUIRK           = id("sync_quirk");
    public static final Identifier ABILITY_ACTIVATE      = id("ability_activate");
    public static final Identifier DOMAIN_EFFECT         = id("domain_effect");
    public static final Identifier SCREEN_EFFECT         = id("screen_effect");
    public static final Identifier OPEN_QUEST_MENU       = id("open_quest_menu");
    public static final Identifier QUEST_COMPLETE        = id("quest_complete");
    public static final Identifier MANA_UPGRADE_REQUEST  = id("mana_upgrade_request");
    public static final Identifier QUIRK_UPGRADE_REQUEST = id("quirk_upgrade_request");
    public static final Identifier UA_UPGRADE_REQUEST    = id("ua_upgrade_request");

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, path);
    }

    public static CustomPacketPayload.Type<BytePayload> type(Identifier id) {
        return new CustomPacketPayload.Type<>(id);
    }

    public static StreamCodec<FriendlyByteBuf, BytePayload> codec(Identifier id) {
        CustomPacketPayload.Type<BytePayload> t = type(id);
        return StreamCodec.of(
            (buf, p) -> buf.writeBytes(p.data()),
            buf -> { byte[] bytes = new byte[buf.readableBytes()]; buf.readBytes(bytes); return new BytePayload(t, bytes); }
        );
    }

    public static BytePayload payload(Identifier id, FriendlyByteBuf buf) {
        byte[] bytes = new byte[buf.readableBytes()];
        buf.readBytes(bytes);
        return new BytePayload(type(id), bytes);
    }

    /** Decode an entire untrusted C2S payload, rejecting oversize, truncated, and trailing data. */
    public static <T> Optional<T> decodePayload(byte[] data, Function<FriendlyByteBuf, T> decoder) {
        if (data == null || data.length > 512) return Optional.empty();
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
        try {
            T decoded = decoder.apply(buf);
            return buf.isReadable() ? Optional.empty() : Optional.ofNullable(decoded);
        } catch (RuntimeException malformedPayload) {
            return Optional.empty();
        } finally {
            buf.release();
        }
    }

    /** Register C2S payload types on client side — call from ClientModInitializer. */
    public static void registerClientC2STypes() {
        // C2S types must also be registered on the client for sending
        // They're already registered on server; this registers the same types for client sending
    }

    /** Register payload types — call ONCE during mod init. */
    public static void registerPayloadTypes() {
        // S2C
        PayloadTypeRegistry.clientboundPlay().register(type(SYNC_MANA),         codec(SYNC_MANA));
        PayloadTypeRegistry.clientboundPlay().register(type(SYNC_QUIRK),        codec(SYNC_QUIRK));
        PayloadTypeRegistry.clientboundPlay().register(type(DOMAIN_EFFECT),     codec(DOMAIN_EFFECT));
        PayloadTypeRegistry.clientboundPlay().register(type(SCREEN_EFFECT),     codec(SCREEN_EFFECT));
        PayloadTypeRegistry.clientboundPlay().register(type(OPEN_QUEST_MENU),   codec(OPEN_QUEST_MENU));
        PayloadTypeRegistry.clientboundPlay().register(type(QUEST_COMPLETE),    codec(QUEST_COMPLETE));
        // C2S
        PayloadTypeRegistry.serverboundPlay().register(type(OPEN_QUEST_MENU),       codec(OPEN_QUEST_MENU));
        PayloadTypeRegistry.serverboundPlay().register(type(ABILITY_ACTIVATE),     codec(ABILITY_ACTIVATE));
        PayloadTypeRegistry.serverboundPlay().register(type(MANA_UPGRADE_REQUEST),  codec(MANA_UPGRADE_REQUEST));
        PayloadTypeRegistry.serverboundPlay().register(type(QUIRK_UPGRADE_REQUEST), codec(QUIRK_UPGRADE_REQUEST));
        PayloadTypeRegistry.serverboundPlay().register(type(UA_UPGRADE_REQUEST),    codec(UA_UPGRADE_REQUEST));
    }

    public static boolean readStrictBoolean(FriendlyByteBuf buf) {
        int encoded = buf.readUnsignedByte();
        if (encoded > 1) throw new IllegalArgumentException("Boolean payload must be 0 or 1");
        return encoded == 1;
    }

    private record AbilityInput(String type, boolean pressed) {}
    private record UpgradeInput(String id) {}

    /** Register server-side receivers — call during mod init. */
    public static void registerServerPackets() {
        ServerPlayNetworking.registerGlobalReceiver(type(ABILITY_ACTIVATE), (payload, ctx) ->
            decodePayload(payload.data(), buf -> new AbilityInput(buf.readUtf(16), readStrictBoolean(buf)))
                .ifPresent(input -> ctx.server().execute(() -> AbilityActivationHandler.handleInput(
                    ctx.player(), input.type(), input.pressed(), ctx.server().getTickCount()))));

        ServerPlayNetworking.registerGlobalReceiver(type(OPEN_QUEST_MENU), (payload, ctx) ->
            decodePayload(payload.data(), buf -> Boolean.TRUE)
                .ifPresent(ignored -> {
                    if (!QUEST_MENU_LIMITER.tryAcquire(ctx.player().getUUID(), System.nanoTime())) return;
                    ctx.server().execute(() -> sendQuestMenuData(ctx.player()));
                }));

        ServerPlayNetworking.registerGlobalReceiver(type(MANA_UPGRADE_REQUEST), (payload, ctx) ->
            decodePayload(payload.data(), buf -> buf.readUtf(32))
                .ifPresent(upgradeId -> ctx.server().execute(() ->
                    net.samplecraft.superwars.upgrade.UpgradeHandler.handleManaUpgrade(ctx.player(), upgradeId))));

        ServerPlayNetworking.registerGlobalReceiver(type(QUIRK_UPGRADE_REQUEST), (payload, ctx) ->
            decodePayload(payload.data(), buf -> new UpgradeInput(buf.readUtf(32)))
                .ifPresent(input -> ctx.server().execute(() ->
                    net.samplecraft.superwars.upgrade.UpgradeHandler.handleQuirkUpgrade(
                        ctx.player(), input.id()))));

        ServerPlayNetworking.registerGlobalReceiver(type(UA_UPGRADE_REQUEST), (payload, ctx) ->
            decodePayload(payload.data(), buf -> new UpgradeInput(buf.readUtf(32)))
                .ifPresent(input -> ctx.server().execute(() ->
                    net.samplecraft.superwars.upgrade.UpgradeHandler.handleUniversalUpgrade(
                        ctx.player(), input.id()))));

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID playerId = handler.player.getUUID();
            server.execute(() -> AbilityChargeTracker.clear(playerId));
            QUEST_MENU_LIMITER.clear(playerId);
        });
    }

    // ---- S2C senders ----

    public static void sendS2C(ServerPlayer player, Identifier channel, FriendlyByteBuf buf) {
        byte[] bytes = new byte[buf.readableBytes()];
        buf.readBytes(bytes);
        ServerPlayNetworking.send(player, new BytePayload(type(channel), bytes));
    }

    public static void syncManaToClient(ServerPlayer player) {
        ManaComponent mana = ManaComponent.get(player); if (mana == null) return;
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeFloat(mana.getCurrentMana()); buf.writeFloat(mana.getMaxMana()); buf.writeBoolean(mana.isLockedOut());
        sendS2C(player, SYNC_MANA, buf);
    }

    public static void syncQuirkToClient(ServerPlayer player) {
        QuirkComponent quirk = QuirkComponent.get(player); if (quirk == null) return;
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeUtf(quirk.getQuirkId() != null ? quirk.getQuirkId() : "");
        buf.writeUtf(quirk.getQuirk() != null ? quirk.getQuirk().getDisplayName() : "");
        buf.writeInt(quirk.getQuirkLevel()); buf.writeInt(quirk.getMagicPoints());
        buf.writeInt(quirk.getCooldownTicks("primary"));
        var subs = quirk.getAvailableSubAbilities(); buf.writeInt(subs.size());
        for (var sa : subs) { buf.writeUtf(sa.getId()); buf.writeInt(quirk.getCooldownTicks("sub_"+sa.getId())); buf.writeInt(quirk.getSubAbilityLevel(sa.getId())); }
        sendS2C(player, SYNC_QUIRK, buf);
    }

    public static void sendDomainExpansionEffect(ServerPlayer source, String type, float radius) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeUtf(type); buf.writeFloat((float)source.getX()); buf.writeFloat((float)source.getY()); buf.writeFloat((float)source.getZ()); buf.writeFloat(radius);
        byte[] bytes = new byte[buf.readableBytes()]; buf.readBytes(bytes);
        ((net.minecraft.server.level.ServerLevel)source.level()).getServer().getPlayerList().getPlayers().forEach(p -> {
            if (p.distanceToSqr(source) <= (radius+10)*(radius+10))
                ServerPlayNetworking.send(p, new BytePayload(type(DOMAIN_EFFECT), bytes));
        });
    }

    public static void sendScreenEffect(ServerPlayer player, String effectId, float intensity) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeUtf(effectId); buf.writeFloat(intensity); sendS2C(player, SCREEN_EFFECT, buf);
    }

    public static void sendQuestMenuData(ServerPlayer player) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        QuirkComponent qc = QuirkComponent.get(player); ManaComponent mc = ManaComponent.get(player);
        buf.writeInt(qc != null ? qc.getMagicPoints() : 0);
        buf.writeFloat(mc != null ? mc.getCurrentMana() : 0); buf.writeFloat(mc != null ? mc.getMaxMana() : 100);
        var quests = net.samplecraft.superwars.quest.QuestManager.getPlayerQuests(player);
        buf.writeInt(quests.size());
        for (var q : quests) { buf.writeUtf(q.getId()); buf.writeUtf(q.getDisplayName()); buf.writeUtf(q.getDescription()); buf.writeInt(q.getProgress()); buf.writeInt(q.getTarget()); buf.writeInt(q.getRewardMp()); buf.writeBoolean(q.isComplete()); buf.writeBoolean(q.isWeekly()); }
        if (qc != null) { buf.writeUtf(qc.getQuirkId()!=null?qc.getQuirkId():""); buf.writeUtf(qc.getQuirk()!=null?qc.getQuirk().getDisplayName():""); buf.writeInt(qc.getQuirkLevel()); buf.writeInt(mc!=null?mc.getPoolLevel():0); buf.writeInt(mc!=null?mc.getRegenLevel():0); buf.writeInt(mc!=null?mc.getEfficiencyLevel():0); }
        sendS2C(player, OPEN_QUEST_MENU, buf);
    }
}
