package com.kensei.util;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** "หยุด" effect of Roar skill: freezes AI + horizontal movement for N ticks, then restores. */
public final class StunManager {
    private StunManager() {}

    private static final class Stun {
        final Mob mob; long end; final boolean hadNoAi;
        Stun(Mob m, long end) { this.mob = m; this.end = end; this.hadNoAi = m.isNoAi(); }
    }

    private static final List<Stun> STUNS = new ArrayList<>();
    private static long now = 0;

    public static void stun(LivingEntity e, int ticks) {
        if (!(e instanceof Mob m)) return;
        for (Stun s : STUNS) {
            if (s.mob == m) { s.end = Math.max(s.end, now + ticks); return; }
        }
        STUNS.add(new Stun(m, now + ticks));
        m.setNoAi(true);
        m.setTarget(null);
    }

    public static void tick() {
        now++;
        if (STUNS.isEmpty()) return;
        for (Iterator<Stun> it = STUNS.iterator(); it.hasNext(); ) {
            Stun s = it.next();
            if (!s.mob.isAlive() || s.mob.isRemoved()) { it.remove(); continue; }
            if (now >= s.end) {
                s.mob.setNoAi(s.hadNoAi);
                it.remove();
            } else {
                Vec3 v = s.mob.getDeltaMovement();
                s.mob.setDeltaMovement(0, Math.min(0, v.y), 0);
            }
        }
    }

    public static void clear() {
        for (Stun s : STUNS) s.mob.setNoAi(s.hadNoAi);
        STUNS.clear();
    }
}
