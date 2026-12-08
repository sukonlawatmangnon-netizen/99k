package com.kensei.net;

import com.kensei.client.ClientHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: kill counter for the recruit quest HUD. */
public class QuestPacket {
    public final boolean active;
    public final int kills, goal;

    public QuestPacket(boolean active, int kills, int goal) {
        this.active = active; this.kills = kills; this.goal = goal;
    }

    public static void encode(QuestPacket m, FriendlyByteBuf b) {
        b.writeBoolean(m.active); b.writeVarInt(m.kills); b.writeVarInt(m.goal);
    }

    public static QuestPacket decode(FriendlyByteBuf b) {
        return new QuestPacket(b.readBoolean(), b.readVarInt(), b.readVarInt());
    }

    public static void handle(QuestPacket m, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.quest(m));
    }
}
