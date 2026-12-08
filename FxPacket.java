package com.kensei.net;

import com.kensei.client.ClientHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: play a named visual effect (Effekseer file or code fallback). */
public class FxPacket {
    public final String id;
    public final double x, y, z;
    public final float yaw, pitch, scale;
    public final boolean aurora;

    public FxPacket(String id, double x, double y, double z, float yaw, float pitch, float scale, boolean aurora) {
        this.id = id; this.x = x; this.y = y; this.z = z;
        this.yaw = yaw; this.pitch = pitch; this.scale = scale; this.aurora = aurora;
    }

    public static void encode(FxPacket m, FriendlyByteBuf b) {
        b.writeUtf(m.id);
        b.writeDouble(m.x); b.writeDouble(m.y); b.writeDouble(m.z);
        b.writeFloat(m.yaw); b.writeFloat(m.pitch); b.writeFloat(m.scale);
        b.writeBoolean(m.aurora);
    }

    public static FxPacket decode(FriendlyByteBuf b) {
        return new FxPacket(b.readUtf(), b.readDouble(), b.readDouble(), b.readDouble(),
                b.readFloat(), b.readFloat(), b.readFloat(), b.readBoolean());
    }

    public static void handle(FxPacket m, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.fx(m));
    }
}
