package net.samplecraft.superwars.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.samplecraft.superwars.client.screen.QuestMenuScreen;
import net.samplecraft.superwars.client.state.ClientState;
import net.samplecraft.superwars.network.SuperwarsNetwork;
import net.samplecraft.superwars.quest.Quest;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Handles all server → client packets on the client side.
 */
@Environment(EnvType.CLIENT)
public class ClientNetworkHandlers {

    public static void register() {


        // Mana sync
        ClientPlayNetworking.registerGlobalReceiver(SuperwarsNetwork.type(SuperwarsNetwork.SYNC_MANA), (payload, ctx) -> {
            FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(payload.data()));
            net.minecraft.client.Minecraft client = ctx.client();
            float current = buf.readFloat();
            float max     = buf.readFloat();
            boolean locked= buf.readBoolean();
            client.execute(() -> {
                boolean wasEmpty = ClientState.currentMana <= 0;
                ClientState.currentMana  = current;
                ClientState.maxMana      = max;
                ClientState.manaLocked   = locked;
                // Trigger full flash if restored from empty
                if (wasEmpty && current >= max) ClientState.manaBarFullFlash = true;
            });
        });

        // Quirk sync
        ClientPlayNetworking.registerGlobalReceiver(SuperwarsNetwork.type(SuperwarsNetwork.SYNC_QUIRK), (payload, ctx) -> {
            FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(payload.data()));
            net.minecraft.client.Minecraft client = ctx.client();
            String quirkId    = buf.readString(32767, StandardCharsets.UTF_8);
            String quirkName  = buf.readString(32767, StandardCharsets.UTF_8); // ← now populated
            int    quirkLevel = buf.readInt();
            int    magicPoints= buf.readInt();
            int    primaryCd  = buf.readInt();
            int    subCount   = buf.readInt();
            String[] subIds   = new String[subCount];
            int[]    subCds   = new int[subCount];
            int[]    subLvls  = new int[subCount];
            for (int i = 0; i < subCount; i++) {
                subIds[i]  = buf.readString(32767, StandardCharsets.UTF_8);
                subCds[i]  = buf.readInt();
                subLvls[i] = buf.readInt();
            }
            client.execute(() -> {
                ClientState.quirkId    = quirkId.isEmpty() ? null : quirkId;
                ClientState.quirkName  = quirkName.isEmpty() ? null : quirkName; // ← fixed!
                ClientState.quirkLevel = quirkLevel;
                ClientState.magicPoints= magicPoints;
                ClientState.primaryCooldownTicks = primaryCd;
                for (int i = 0; i < 4; i++) {
                    if (i < subCount) {
                        ClientState.subAbilityIds[i]      = subIds[i];
                        ClientState.subAbilityCooldowns[i] = subCds[i];
                        ClientState.subAbilityLevels[i]   = subLvls[i];
                    } else {
                        ClientState.subAbilityIds[i] = null;
                    }
                }
            });
        });

        // Domain expansion visual effect
        ClientPlayNetworking.registerGlobalReceiver(SuperwarsNetwork.type(SuperwarsNetwork.DOMAIN_EFFECT), (payload, ctx) -> {
            FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(payload.data()));
            net.minecraft.client.Minecraft client = ctx.client();
            String type   = buf.readString(32767, StandardCharsets.UTF_8);
            float x       = buf.readFloat();
            float y       = buf.readFloat();
            float z       = buf.readFloat();
            float radius  = buf.readFloat();
            client.execute(() -> {
                ClientState.activeDomainEffect = type;
                // Apply screen overlay
                if ("infinite_void".equals(type)) {
                    ClientState.voidWhiteIntensity = 0.6f;
                }
            });
        });

        // Screen effect (void white wash, etc.)
        ClientPlayNetworking.registerGlobalReceiver(SuperwarsNetwork.type(SuperwarsNetwork.SCREEN_EFFECT), (payload, ctx) -> {
            FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(payload.data()));
            net.minecraft.client.Minecraft client = ctx.client();
            String effectId = buf.readString(32767, StandardCharsets.UTF_8);
            float intensity = buf.readFloat();
            client.execute(() -> {
                if ("void_white".equals(effectId)) {
                    ClientState.voidWhiteIntensity = Math.min(1f, ClientState.voidWhiteIntensity + intensity);
                } else if ("mana_empty".equals(effectId)) {
                    ClientState.manaBarFlashTimer = 0.5f;
                }
            });
        });

        // Stats response — open StatsScreen
        ClientPlayNetworking.registerGlobalReceiver(SuperwarsNetwork.type(net.samplecraft.superwars.network.StatsPackets.STATS_RESPONSE), (payload, ctx) -> {
            FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(payload.data()));
            net.minecraft.client.Minecraft client = ctx.client();
            String content    = buf.readString(32767, StandardCharsets.UTF_8);
            boolean adminView = buf.readBoolean();
            client.execute(() ->
                net.samplecraft.superwars.client.screen.StatsScreen.open(content, adminView));
        });

        // Leaderboard response — also show in StatsScreen
        ClientPlayNetworking.registerGlobalReceiver(SuperwarsNetwork.type(net.samplecraft.superwars.network.StatsPackets.LEADERBOARD_RESPONSE), (payload, ctx) -> {
            FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(payload.data()));
            net.minecraft.client.Minecraft client = ctx.client();
            String content = buf.readString(32767, StandardCharsets.UTF_8);
            client.execute(() ->
                net.samplecraft.superwars.client.screen.StatsScreen.open(content, false));
        });

        // Quest menu open — receive data and open screen
        ClientPlayNetworking.registerGlobalReceiver(SuperwarsNetwork.type(SuperwarsNetwork.OPEN_QUEST_MENU), (payload, ctx) -> {
            FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(payload.data()));
            net.minecraft.client.Minecraft client = ctx.client();
            // Read all quest data from the packet
            int mp          = buf.readInt();
            float mana      = buf.readFloat();
            float maxMana   = buf.readFloat();
            int questCount  = buf.readInt();

            List<QuestMenuScreen.QuestData> quests = new ArrayList<>();
            for (int i = 0; i < questCount; i++) {
                String id      = buf.readString(32767, StandardCharsets.UTF_8);
                String name    = buf.readString(32767, StandardCharsets.UTF_8);
                String desc    = buf.readString(32767, StandardCharsets.UTF_8);
                int progress   = buf.readInt();
                int target     = buf.readInt();
                int reward     = buf.readInt();
                boolean done   = buf.readBoolean();
                boolean weekly = buf.readBoolean();
                quests.add(new QuestMenuScreen.QuestData(id,name,desc,progress,target,reward,done,weekly));
            }

            String quirkId  = buf.readString(32767, StandardCharsets.UTF_8);
            int quirkLevel  = buf.readInt();
            int poolLv      = buf.readInt();
            int regenLv     = buf.readInt();
            int effLv       = buf.readInt();

            client.execute(() -> {
                client.setScreenAndShow(new QuestMenuScreen(mp, mana, maxMana, quests,
                    quirkId, quirkLevel, poolLv, regenLv, effLv));
            });
        });
    }
}
