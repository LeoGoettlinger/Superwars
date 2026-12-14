package net.samplecraft.superwars.network;

import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.samplecraft.superwars.SuperwarsMain;
import net.samplecraft.superwars.admin.ModBanManager;
import net.samplecraft.superwars.admin.QuirkLockManager;
import net.samplecraft.superwars.database.*;
import net.samplecraft.superwars.stats.PlayerStatsFormatter;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static net.samplecraft.superwars.network.SuperwarsNetwork.BytePayload;

public class StatsPackets {
    public static final Identifier STATS_REQUEST       = Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, "stats_request");
    public static final Identifier STATS_RESPONSE      = Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, "stats_response");
    public static final Identifier LEADERBOARD_REQUEST  = Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, "lb_request");
    public static final Identifier LEADERBOARD_RESPONSE = Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, "lb_response");

    private record StatsRequest(String targetUuid, boolean adminView) {}
    private record LeaderboardRequest(String column, String title, String unit, boolean divideByTen, int limit) {}
    private static final RequestRateLimiter REQUEST_LIMITER =
        new RequestRateLimiter(TimeUnit.MILLISECONDS.toNanos(500));

    public static void registerPayloadTypes() {
        // C2S
        PayloadTypeRegistry.serverboundPlay().register(SuperwarsNetwork.type(STATS_REQUEST),      SuperwarsNetwork.codec(STATS_REQUEST));
        PayloadTypeRegistry.serverboundPlay().register(SuperwarsNetwork.type(LEADERBOARD_REQUEST), SuperwarsNetwork.codec(LEADERBOARD_REQUEST));
        // S2C
        PayloadTypeRegistry.clientboundPlay().register(SuperwarsNetwork.type(STATS_RESPONSE),      SuperwarsNetwork.codec(STATS_RESPONSE));
        PayloadTypeRegistry.clientboundPlay().register(SuperwarsNetwork.type(LEADERBOARD_RESPONSE),SuperwarsNetwork.codec(LEADERBOARD_RESPONSE));
    }

    public static void registerServerPackets() {
        ServerPlayNetworking.registerGlobalReceiver(SuperwarsNetwork.type(STATS_REQUEST), (payload, ctx) ->
            SuperwarsNetwork.decodePayload(payload.data(), buf -> new StatsRequest(buf.readUtf(36), SuperwarsNetwork.readStrictBoolean(buf)))
                .ifPresent(request -> {
                    final UUID targetId;
                    try {
                        targetId = UUID.fromString(request.targetUuid());
                    } catch (IllegalArgumentException malformedUuid) {
                        return;
                    }
                    if (!targetId.toString().equalsIgnoreCase(request.targetUuid())) return;

                    ServerPlayer requester = ctx.player();
                    if (!REQUEST_LIMITER.tryAcquire(requester.getUUID(), System.nanoTime())) return;
                    ctx.server().execute(() -> {
                        if (request.adminView() && !net.samplecraft.superwars.permission.provider.VanillaPermissionProvider
                                .hasVanillaCommandLevel(requester.permissions(), 2)) {
                            requester.sendSystemMessage(Component.literal("§cInsufficient permissions."));
                            return;
                        }
                        Optional<PlayerStatsRow> rowOpt = PlayerStatsTable.get(targetId.toString());
                        if (rowOpt.isEmpty()) {
                            requester.sendSystemMessage(Component.literal("§cNo stats found."));
                            return;
                        }
                        PlayerStatsRow row = rowOpt.get();
                        int totalPlayers = PlayerStatsTable.getTotalPlayers();
                        String formatted;
                        if (request.adminView()) {
                            boolean locked = QuirkLockManager.isLocked(targetId);
                            String lockMsg = QuirkLockManager.getLockReason(targetId);
                            boolean banned = ModBanManager.isBanned(targetId);
                            var banEntry = ModBanManager.getBanEntry(targetId).orElse(null);
                            formatted = PlayerStatsFormatter.formatAdminView(row, totalPlayers, locked, lockMsg,
                                banned, banEntry != null ? banEntry.reason() : "", banEntry);
                        } else {
                            formatted = PlayerStatsFormatter.formatPlayerView(row, totalPlayers);
                        }
                        sendStats(requester, STATS_RESPONSE, formatted, request.adminView());
                    });
                }));

        ServerPlayNetworking.registerGlobalReceiver(SuperwarsNetwork.type(LEADERBOARD_REQUEST), (payload, ctx) ->
            SuperwarsNetwork.decodePayload(payload.data(), buf -> new LeaderboardRequest(
                    buf.readUtf(32), buf.readUtf(64), buf.readUtf(16), SuperwarsNetwork.readStrictBoolean(buf), buf.readInt()))
                .ifPresent(request -> {
                    int limit = Math.max(0, Math.min(request.limit(), 20));
                    ServerPlayer requester = ctx.player();
                    if (!REQUEST_LIMITER.tryAcquire(requester.getUUID(), System.nanoTime())) return;
                    ctx.server().execute(() -> {
                        List<PlayerStatsRow> rows = PlayerStatsTable.getTopBy(request.column(), limit);
                        String formatted = PlayerStatsFormatter.formatLeaderboard(
                            request.title(), request.column(), request.unit(), rows, request.divideByTen());
                        FriendlyByteBuf resp = new FriendlyByteBuf(Unpooled.buffer());
                        resp.writeUtf(formatted);
                        SuperwarsNetwork.sendS2C(requester, LEADERBOARD_RESPONSE, resp);
                    });
                }));

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
            REQUEST_LIMITER.clear(handler.player.getUUID()));
    }

    private static void sendStats(ServerPlayer target, Identifier channel, String formatted, boolean adminView) {
        FriendlyByteBuf buf=new FriendlyByteBuf(Unpooled.buffer()); buf.writeUtf(formatted); buf.writeBoolean(adminView);
        SuperwarsNetwork.sendS2C(target, channel, buf);
    }

    public static void pushPlayerStats(ServerPlayer target, boolean adminView) {
        PlayerStatsRow row=PlayerStatsTable.get(target.getStringUUID()).orElse(null); if(row==null)return;
        String formatted=adminView?PlayerStatsFormatter.formatAdminView(row,PlayerStatsTable.getTotalPlayers(),false,"",false,"",null):PlayerStatsFormatter.formatPlayerView(row,PlayerStatsTable.getTotalPlayers());
        sendStats(target, STATS_RESPONSE, formatted, adminView);
    }
    public static void pushServerStats(ServerPlayer target) {
        String formatted=PlayerStatsFormatter.formatServerStats(PlayerStatsTable.getAggregates(),PlayerStatsTable.getTotalPlayers());
        sendStats(target, STATS_RESPONSE, formatted, true);
    }
}
