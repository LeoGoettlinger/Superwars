package net.samplecraft.superwars.network;

import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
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

import static net.samplecraft.superwars.network.SuperwarsNetwork.BytePayload;

public class StatsPackets {
    public static final Identifier STATS_REQUEST       = Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, "stats_request");
    public static final Identifier STATS_RESPONSE      = Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, "stats_response");
    public static final Identifier LEADERBOARD_REQUEST  = Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, "lb_request");
    public static final Identifier LEADERBOARD_RESPONSE = Identifier.fromNamespaceAndPath(SuperwarsMain.MOD_ID, "lb_response");

    public static void registerPayloadTypes() {
        // C2S
        PayloadTypeRegistry.serverboundPlay().register(SuperwarsNetwork.type(STATS_REQUEST),      SuperwarsNetwork.codec(STATS_REQUEST));
        PayloadTypeRegistry.serverboundPlay().register(SuperwarsNetwork.type(LEADERBOARD_REQUEST), SuperwarsNetwork.codec(LEADERBOARD_REQUEST));
        // S2C
        PayloadTypeRegistry.clientboundPlay().register(SuperwarsNetwork.type(STATS_RESPONSE),      SuperwarsNetwork.codec(STATS_RESPONSE));
        PayloadTypeRegistry.clientboundPlay().register(SuperwarsNetwork.type(LEADERBOARD_RESPONSE),SuperwarsNetwork.codec(LEADERBOARD_RESPONSE));
    }

    public static void registerServerPackets() {
        ServerPlayNetworking.registerGlobalReceiver(SuperwarsNetwork.type(STATS_REQUEST), (payload, ctx) -> {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(payload.data()));
            String targetUuid = buf.readUtf(36);
            boolean adminView = buf.readBoolean();
            ServerPlayer requester = ctx.player();
            ctx.server().execute(() -> {
                if (adminView && !net.samplecraft.superwars.permission.provider.VanillaPermissionProvider.hasVanillaCommandLevel(requester.permissions(), 2)) { requester.sendSystemMessage(Component.literal("§cInsufficient permissions.")); return; }
                Optional<PlayerStatsRow> rowOpt = PlayerStatsTable.get(targetUuid);
                if (rowOpt.isEmpty()) { requester.sendSystemMessage(Component.literal("§cNo stats found.")); return; }
                PlayerStatsRow row = rowOpt.get(); int totalPlayers = PlayerStatsTable.getTotalPlayers(); String formatted;
                if (adminView) {
                    boolean locked=QuirkLockManager.isLocked(java.util.UUID.fromString(targetUuid)); String lockMsg=QuirkLockManager.getLockReason(java.util.UUID.fromString(targetUuid));
                    boolean banned=ModBanManager.isBanned(java.util.UUID.fromString(targetUuid)); var banEntry=ModBanManager.getBanEntry(java.util.UUID.fromString(targetUuid)).orElse(null);
                    formatted=PlayerStatsFormatter.formatAdminView(row,totalPlayers,locked,lockMsg,banned,banEntry!=null?banEntry.reason():"",banEntry);
                } else { formatted=PlayerStatsFormatter.formatPlayerView(row,totalPlayers); }
                sendStats(requester, STATS_RESPONSE, formatted, adminView);
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(SuperwarsNetwork.type(LEADERBOARD_REQUEST), (payload, ctx) -> {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(payload.data()));
            String column=buf.readUtf(32); String title=buf.readUtf(64); String unit=buf.readUtf(16); boolean div10=buf.readBoolean(); int limit=Math.min(buf.readInt(),20);
            ServerPlayer requester = ctx.player();
            ctx.server().execute(() -> {
                List<PlayerStatsRow> rows=PlayerStatsTable.getTopBy(column,limit);
                String formatted=PlayerStatsFormatter.formatLeaderboard(title,column,unit,rows,div10);
                FriendlyByteBuf resp=new FriendlyByteBuf(Unpooled.buffer()); resp.writeUtf(formatted);
                SuperwarsNetwork.sendS2C(requester, LEADERBOARD_RESPONSE, resp);
            });
        });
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
