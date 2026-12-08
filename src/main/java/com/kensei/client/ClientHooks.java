package com.kensei.client;

import com.kensei.client.fx.Fx;
import com.kensei.entity.SlashWaveEntity;
import com.kensei.net.CutscenePacket;
import com.kensei.net.FxPacket;
import com.kensei.net.QuestPacket;
import com.kensei.registry.ModSounds;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.world.entity.Entity;

/** Client-side state + packet handlers (only ever loaded on the client). */
public final class ClientHooks {
    private ClientHooks() {}

    // quest HUD
    public static boolean questActive;
    public static int kills, goal = 100;

    // cutscene
    public static boolean cutsceneActive;
    public static long cutsceneStart;
    public static int cutsceneLen;
    public static String subtitle = "";
    public static long subtitleUntil;
    private static Entity prevCamera;
    private static CameraType prevType;

    public static void fx(FxPacket m) {
        Fx.play(m.id, m.x, m.y, m.z, m.yaw, m.pitch, m.scale, m.aurora);
    }

    public static void quest(QuestPacket m) {
        questActive = m.active; kills = m.kills; goal = m.goal;
    }

    public static void waveTrail(SlashWaveEntity w) {
        Fx.play("crescent_wave", w.getX(), w.getY() + 0.3, w.getZ(), w.getYRot(), w.getXRot(), w.getWaveScale(), w.isAurora());
    }

    public static void cutscene(CutscenePacket m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        switch (m.action) {
            case CutscenePacket.START -> {
                Entity e = mc.level.getEntity(m.entityId);
                if (e == null) return;
                prevCamera = mc.getCameraEntity();
                prevType = mc.options.getCameraType();
                mc.setCameraEntity(e);                                   // camera follows Kensei
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                cutsceneActive = true;
                cutsceneStart = mc.level.getGameTime();
                cutsceneLen = m.duration;
                mc.getMusicManager().stopPlaying();
                mc.getSoundManager().play(SimpleSoundInstance.forMusic(ModSounds.DEATH_MUSIC.get()));
            }
            case CutscenePacket.SUBTITLE -> {
                subtitle = m.text;
                subtitleUntil = mc.level.getGameTime() + m.duration;
            }
            case CutscenePacket.END -> endCutscene();
            default -> { }
        }
    }

    public static void endCutscene() {
        Minecraft mc = Minecraft.getInstance();
        if (cutsceneActive) {
            mc.setCameraEntity(prevCamera != null && prevCamera.isAlive() ? prevCamera : mc.player);
            if (prevType != null) mc.options.setCameraType(prevType);
        }
        cutsceneActive = false;
        subtitle = "";
        prevCamera = null;
    }
}
