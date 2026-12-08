package com.kensei.net;

import com.kensei.KenseiMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class ModNet {
    private static final String PROTOCOL = "1";
    public static SimpleChannel CH;

    public static void init() {
        CH = NetworkRegistry.newSimpleChannel(new ResourceLocation(KenseiMod.MODID, "main"),
                () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);
        int id = 0;
        CH.messageBuilder(FxPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FxPacket::encode).decoder(FxPacket::decode).consumerMainThread(FxPacket::handle).add();
        CH.messageBuilder(QuestPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(QuestPacket::encode).decoder(QuestPacket::decode).consumerMainThread(QuestPacket::handle).add();
        CH.messageBuilder(CutscenePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CutscenePacket::encode).decoder(CutscenePacket::decode).consumerMainThread(CutscenePacket::handle).add();
    }

    public static void toPlayer(ServerPlayer p, Object msg) {
        CH.send(PacketDistributor.PLAYER.with(() -> p), msg);
    }
}
