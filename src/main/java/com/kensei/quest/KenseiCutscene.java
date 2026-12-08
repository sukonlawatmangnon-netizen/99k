package com.kensei.quest;

import com.kensei.entity.KenseiBase;
import com.kensei.entity.KenseiEntity;
import com.kensei.entity.SlashWaveEntity;
import com.kensei.net.CutscenePacket;
import com.kensei.net.ModNet;
import com.kensei.registry.ModSounds;
import com.kensei.util.KenseiUtil;
import com.kensei.util.Scheduler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Death cutscene (permanent death). 160 ticks:
 *  - Kensei + players nearby take NO damage
 *  - client: camera on Kensei + zoom, letterbox, sad music, subtitles
 *  - nearby hostile mobs are frozen ("slow time" emulation, see README)
 *  - t=130..150: giant slash wave 1000 dmg (20% armor piercing), not hurting friends
 */
public final class KenseiCutscene {
    private KenseiCutscene() {}

    public static final int LENGTH = 160;
    private static final Set<UUID> PROTECTED = new HashSet<>();

    public static boolean protectedPlayer(UUID id) { return PROTECTED.contains(id); }
    public static void clear() { PROTECTED.clear(); }

    private static final String[] LINES = {
            "ศิษย์เอ๋ย...",
            "ดาบไม่ได้คมเพราะเหล็ก",
            "มันคมเพราะมีสิ่งที่อยากปกป้อง",
            "ฝากด้วยนะ"
    };
    private static final int[] LINE_AT = {20, 48, 78, 112};

    public static void start(KenseiEntity k) {
        if (k.dying || !(k.level() instanceof ServerLevel sl)) return;
        k.dying = true;
        k.setHealth(1F);
        k.setTarget(null);
        k.getNavigation().stop();
        k.setUnsealed(true);

        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer p : sl.players()) if (p.distanceToSqr(k) < 64 * 64) players.add(p);
        for (ServerPlayer p : players) {
            PROTECTED.add(p.getUUID());
            ModNet.toPlayer(p, new CutscenePacket(CutscenePacket.START, k.getId(), LENGTH, ""));
        }

        // freeze hostile mobs around (time-slow emulation)
        List<Mob> frozen = new ArrayList<>();
        for (Mob m : sl.getEntitiesOfClass(Mob.class, k.getBoundingBox().inflate(40), e -> KenseiUtil.isEnemy(e))) {
            if (!m.isNoAi()) { m.setNoAi(true); frozen.add(m); }
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, LENGTH, 9, false, false));
        }

        for (int i = 0; i < LINES.length; i++) {
            final String line = LINES[i];
            Scheduler.later(LINE_AT[i], () -> {
                for (ServerPlayer p : players) {
                    ModNet.toPlayer(p, new CutscenePacket(CutscenePacket.SUBTITLE, k.getId(), 50, line));
                    KenseiUtil.say(p, line);
                }
            });
        }

        // slow rotation + animation
        Scheduler.later(2, () -> { if (k.isAlive()) k.playAnim(KenseiBase.A_DEATH); });
        for (int t = 0; t < LENGTH; t += 2) {
            Scheduler.later(t, () -> {
                if (!k.isAlive()) return;
                k.getNavigation().stop();
                k.setDeltaMovement(0, Math.min(0, k.getDeltaMovement().y), 0);
                k.setYRot(k.getYRot() + 1.2F);
                k.setYBodyRot(k.getYRot());
                k.setYHeadRot(k.getYRot());
            });
        }

        // giant wave 1000 (20% pierce): expanding ring, hits each enemy once
        Scheduler.later(128, () -> {
            if (!k.isAlive()) return;
            KenseiUtil.sound(k, ModSounds.DEATH_WAVE.get(), 2F, 0.8F);
            KenseiUtil.fx(sl, "giant_wave", k.getX(), k.getY() + 0.5, k.getZ(), k.getYRot(), 0F, 3F, k.hasAurorakan());
        });
        Set<Integer> hit = new HashSet<>();
        for (int i = 0; i < 12; i++) {
            final double radius = 3 + i * 2.2;
            Scheduler.later(130 + i * 2, () -> {
                if (!k.isAlive()) return;
                AABB box = new AABB(k.position(), k.position()).inflate(radius);
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box, KenseiUtil::isEnemy)) {
                    if (!hit.add(e.getId())) continue;
                    // armor-piercing 20%, full damage vs true_guardian (exception to the 25% rule)
                    KenseiUtil.hit(k, e, 1000F, 0.20F, true);
                }
            });
        }

        Scheduler.later(LENGTH, () -> finish(k, sl, players, frozen));
    }

    private static void finish(KenseiEntity k, ServerLevel sl, List<ServerPlayer> players, List<Mob> frozen) {
        for (Mob m : frozen) if (m.isAlive()) m.setNoAi(false);
        for (ServerPlayer p : players) {
            ModNet.toPlayer(p, new CutscenePacket(CutscenePacket.END, k.getId(), 0, ""));
        }
        Scheduler.later(20, () -> { for (ServerPlayer p : players) PROTECTED.remove(p.getUUID()); });
        if (!k.isAlive()) return;
        k.giveBack();                // charm + Aurorakan -> player (invulnerable drop if inventory is full)
        k.finalDeath = true;
        k.hurt(sl.damageSources().genericKill(), Float.MAX_VALUE);
    }
}
