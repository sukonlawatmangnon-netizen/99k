package com.kensei.net;

import com.kensei.client.ClientHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: death cutscene control. action 0=start, 1=subtitle, 2=end. */
public class CutscenePacket {
    public static final int START = 0, SUBTITLE = 1, END = 2;
    public final int action, entityId, duration;
    public final String text;

    public CutscenePacket(int action, int entityId, int duration, String text) {
        this.action = action; this.entityId = entityId; this.duration = duration; this.text = text;
    }

    public static void encode(CutscenePacket m, FriendlyByteBuf b) {
        b.writeVarInt(m.action); b.writeVarInt(m.entityId); b.writeVarInt(m.duration); b.writeUtf(m.text);
    }

    public static CutscenePacket decode(FriendlyByteBuf b) {
        return new CutscenePacket(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readUtf());
    }

    public static void handle(CutscenePacket m, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.cutscene(m));
    }
}
