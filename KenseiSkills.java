package com.kensei.skill;

import com.kensei.entity.AllyChickenEntity;
import com.kensei.entity.KenseiBase;
import com.kensei.entity.KenseiEntity;
import com.kensei.entity.SlashWaveEntity;
import com.kensei.registry.ModEntities;
import com.kensei.registry.ModSounds;
import com.kensei.util.KenseiUtil;
import com.kensei.util.Scheduler;
import com.kensei.util.StunManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * All active skills of Kensei. Each skill has its own animation id (KenseiBase.A_*),
 * its own sound event and its own effect id (assets/kensei/effeks/<id>.efkefc).
 * "Old" skills get x2.5 damage and -25% cooldown when Kensei owns Aurorakan.
 */
public final class KenseiSkills {
    private KenseiSkills() {}

    public enum Skill {
        CRESCENT(160, true), STORM(240, true), IAI(300, true), SUMMON(1200, true),
        FORMATION(900, true), ULTIMATE(2400, true), ROAR(600, false), DAWN(900, false);
        public final int cd; public final boolean old;
        Skill(int cd, boolean old) { this.cd = cd; this.old = old; }
    }

    public static int cooldown(KenseiEntity k, Skill s) {
        return (int) (s.cd * (s.old && k.hasAurorakan() ? 0.75 : 1.0));
    }

    private static boolean alive(KenseiEntity k) { return k.isAlive() && !k.isRemoved() && !k.dying; }

    public static Skill choose(KenseiEntity k, LivingEntity t, double dist) {
        if (k.ready(Skill.ULTIMATE) && k.getHealth() < k.getMaxHealth() * 0.30F) return Skill.ULTIMATE;
        if (k.hasAurorakan()) {
            if (k.ready(Skill.ROAR)) {
                List<LivingEntity> near = KenseiUtil.enemiesNear(k.level(), k.position(), 8);
                boolean boss = near.stream().anyMatch(KenseiUtil::isBoss);
                if (near.size() >= 3 || (boss && !near.isEmpty())) return Skill.ROAR;
            }
            if (k.ready(Skill.DAWN) && dist < 24) return Skill.DAWN;
        }
        int ds = k.liveDisciples().size();
        if (k.ready(Skill.FORMATION) && ds > 0 && dist < 16) return Skill.FORMATION;
        if (k.ready(Skill.SUMMON) && ds == 0 && dist < 20) return Skill.SUMMON;
        if (k.ready(Skill.STORM) && dist < 4.5) return Skill.STORM;
        if (k.ready(Skill.IAI) && dist > 4 && dist < 14) return Skill.IAI;
        if (k.ready(Skill.CRESCENT) && dist > 3 && dist < 18) return Skill.CRESCENT;
        return null;
    }

    public static void cast(KenseiEntity k, LivingEntity t, Skill s) {
        k.setCd(s, cooldown(k, s));
        k.setGcd(30);
        k.faceEntity(t);
        switch (s) {
            case CRESCENT -> crescent(k, t);
            case STORM -> storm(k);
            case IAI -> iai(k, t);
            case SUMMON -> summon(k);
            case FORMATION -> formation(k, t);
            case ULTIMATE -> ultimate(k);
            case ROAR -> roar(k);
            case DAWN -> dawn(k, t);
        }
    }

    // 4. คลื่นจันทร์เสี้ยว - 60
    private static void crescent(KenseiEntity k, LivingEntity t) {
        k.busy = 16;
        k.playAnim(KenseiBase.A_CRESCENT);
        KenseiUtil.sound(k, ModSounds.CRESCENT.get(), 1F, 1F);
        Scheduler.later(7, () -> {
            if (!alive(k)) return;
            Vec3 eye = k.getEyePosition();
            Vec3 dir = t.getEyePosition().subtract(eye).normalize();
            SlashWaveEntity w = SlashWaveEntity.create(k.level(), k, 60F * k.mul(), dir, k.hasAurorakan(), 1.2F, 0F, false, 26, 1.0);
            w.setPos(eye.add(dir.scale(0.8)));
            k.level().addFreshEntity(w);
            KenseiUtil.fx(k.level(), "crescent_cast", eye.x, eye.y, eye.z, k.getYRot(), 0F, 1F, k.hasAurorakan());
        });
    }

    // 5. พายุขนนก - 55 (spin around self)
    private static void storm(KenseiEntity k) {
        k.busy = 24;
        k.playAnim(KenseiBase.A_STORM);
        KenseiUtil.sound(k, ModSounds.STORM.get(), 1F, 1F);
        for (int i = 0; i < 3; i++) {
            final int n = i;
            Scheduler.later(4 + i * 6, () -> {
                if (!alive(k)) return;
                KenseiUtil.fx(k.level(), "storm_spin", k.getX(), k.getY() + 0.4, k.getZ(), k.getYRot() + n * 120F, 0F, 1F, k.hasAurorakan());
            });
        }
        Scheduler.later(10, () -> {
            if (!alive(k)) return;
            for (LivingEntity e : KenseiUtil.enemiesNear(k.level(), k.position(), 4.5)) {
                KenseiUtil.hit(k, e, 55F * k.mul());
            }
        });
    }

    // 6. อิไอผ่าฟ้า - dash through target, 100
    private static void iai(KenseiEntity k, LivingEntity t) {
        k.busy = 18;
        k.playAnim(KenseiBase.A_IAI);
        KenseiUtil.sound(k, ModSounds.IAI.get(), 1F, 1F);
        Scheduler.later(6, () -> {
            if (!alive(k) || !t.isAlive()) return;
            Vec3 start = k.position();
            Vec3 d = t.position().subtract(start);
            Vec3 dir = new Vec3(d.x, 0, d.z);
            double horiz = dir.length();
            dir = horiz < 1.0E-4 ? Vec3.directionFromRotation(0, k.getYRot()) : dir.normalize();
            double len = Math.min(horiz + 3.0, 16.0);
            Vec3 end = start.add(dir.scale(len));
            for (int i = 0; i < 12; i++) {
                if (k.level().noCollision(k, k.getBoundingBox().move(end.x - start.x, 0, end.z - start.z))) break;
                len -= 1.0;
                if (len < 1.0) { end = start; break; }
                end = start.add(dir.scale(len));
            }
            final Vec3 fEnd = end, fStart = start;
            float yaw = KenseiUtil.horizontalYaw(start, end);
            KenseiUtil.fx(k.level(), "iai_line", start.x, start.y + 0.5, start.z, yaw, 0F, (float) Math.max(1.0, len / 6.0), k.hasAurorakan());
            List<LivingEntity> hits = k.level().getEntitiesOfClass(LivingEntity.class,
                    new AABB(start, end).inflate(2.0), KenseiUtil::isEnemy);
            for (LivingEntity e : hits) {
                if (distToSegment(e.position(), fStart, fEnd) < 1.9) KenseiUtil.hit(k, e, 100F * k.mul());
            }
            k.getNavigation().stop();
            k.teleportTo(end.x, end.y, end.z);
            KenseiUtil.fx(k.level(), "iai_afterimage", start.x, start.y + 0.3, start.z, yaw, 0F, 1F, k.hasAurorakan());
        });
    }

    private static double distToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double l2 = ab.lengthSqr();
        double t = l2 < 1.0E-6 ? 0 : Math.max(0, Math.min(1, p.subtract(a).dot(ab) / l2));
        Vec3 c = a.add(ab.scale(t));
        double dx = p.x - c.x, dz = p.z - c.z;
        return Math.sqrt(dx * dx + dz * dz) + Math.abs(p.y - c.y) * 0.25;
    }

    // 7. เรียกศิษย์ - 6 chickens with diamond swords, 60 HP, 12 dmg, 30 s, no drops
    private static void summon(KenseiEntity k) {
        k.busy = 30;
        k.playAnim(KenseiBase.A_SUMMON);
        KenseiUtil.sound(k, ModSounds.SUMMON.get(), 1F, 1F);
        KenseiUtil.fx(k.level(), "summon_circle", k.getX(), k.getY() + 0.05, k.getZ(), 0F, 0F, 1F, k.hasAurorakan());
        Scheduler.later(10, () -> {
            if (!alive(k) || !(k.level() instanceof ServerLevel sl)) return;
            for (AllyChickenEntity old : k.liveDisciples()) old.discard();
            k.disciples.clear();
            for (int i = 0; i < 6; i++) {
                double a = Math.PI * 2 * i / 6.0;
                AllyChickenEntity d = new AllyChickenEntity(ModEntities.DISCIPLE.get(), sl);
                d.moveTo(k.getX() + Math.cos(a) * 2.5, k.getY(), k.getZ() + Math.sin(a) * 2.5, k.getYRot(), 0F);
                d.setMaster(k);
                d.setPersistenceRequired();
                sl.addFreshEntity(d);
                k.disciples.add(d.getUUID());
                KenseiUtil.fx(sl, "summon_poof", d.getX(), d.getY() + 0.3, d.getZ(), 0F, 0F, 1F, k.hasAurorakan());
            }
        });
    }

    // 8. ค่ายกลเซียน - disciples surround and slash at the same time (total 150)
    private static void formation(KenseiEntity k, LivingEntity t) {
        k.busy = 30;
        k.playAnim(KenseiBase.A_FORMATION);
        KenseiUtil.sound(k, ModSounds.FORMATION.get(), 1F, 1F);
        Scheduler.later(6, () -> {
            if (!alive(k) || !t.isAlive()) return;
            List<AllyChickenEntity> ds = k.liveDisciples();
            int n = ds.size();
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 2 * i / Math.max(1, n);
                AllyChickenEntity d = ds.get(i);
                d.getNavigation().stop();
                d.teleportTo(t.getX() + Math.cos(a) * 3.0, t.getY(), t.getZ() + Math.sin(a) * 3.0);
                d.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, t.getEyePosition());
                d.busy = 20;
                d.playAnim(KenseiBase.A_FORMATION);
            }
            KenseiUtil.fx(k.level(), "formation_array", t.getX(), t.getY() + 0.05, t.getZ(), 0F, 0F, 1F, k.hasAurorakan());
        });
        Scheduler.later(18, () -> {
            if (!alive(k)) return;
            List<AllyChickenEntity> ds = k.liveDisciples();
            int n = ds.size();
            if (n == 0) return;
            float per = 150F * k.mul() / n;
            for (AllyChickenEntity d : ds) {
                float yaw = d.getYRot();
                KenseiUtil.fx(k.level(), "formation_slash", t.getX(), t.getY() + 0.6, t.getZ(), yaw, 0F, 1F, k.hasAurorakan());
                for (LivingEntity e : KenseiUtil.enemiesNear(k.level(), t.position(), 3.0)) {
                    KenseiUtil.hit(d, e, per);
                }
            }
        });
    }

    // 9. ดาบเดียวสยบฟ้า - below 30% HP, 250
    private static void ultimate(KenseiEntity k) {
        k.busy = 44;
        k.playAnim(KenseiBase.A_ULTIMATE);
        KenseiUtil.sound(k, ModSounds.ULTIMATE.get(), 1.4F, 1F);
        KenseiUtil.fx(k.level(), "ultimate_sky", k.getX(), k.getY(), k.getZ(), k.getYRot(), 0F, 1.6F, k.hasAurorakan());
        Scheduler.later(22, () -> {
            if (!alive(k)) return;
            KenseiUtil.fx(k.level(), "ultimate_slash", k.getX(), k.getY() + 0.5, k.getZ(), k.getYRot(), 0F, 2.4F, k.hasAurorakan());
            for (LivingEntity e : KenseiUtil.enemiesNear(k.level(), k.position(), 14)) {
                KenseiUtil.hit(k, e, 250F * k.mul());
            }
        });
    }

    // 10. เสียงขันสยบทัพ (Aurorakan) - enemies freeze 3 s, bosses 1 s
    private static void roar(KenseiEntity k) {
        k.busy = 24;
        k.playAnim(KenseiBase.A_ROAR);
        KenseiUtil.sound(k, ModSounds.ROAR.get(), 1.6F, 1F);
        KenseiUtil.fx(k.level(), "roar_shout", k.getX(), k.getY() + 0.4, k.getZ(), 0F, 0F, 1F, true);
        Scheduler.later(8, () -> {
            if (!alive(k)) return;
            for (LivingEntity e : KenseiUtil.enemiesNear(k.level(), k.position(), 12)) {
                StunManager.stun(e, KenseiUtil.isBoss(e) ? 20 : 60);
            }
        });
    }

    // 11. อรุณเบิกฟ้า (Aurorakan) - red pillar of light from the sky, 400
    private static void dawn(KenseiEntity k, LivingEntity t) {
        k.busy = 30;
        k.playAnim(KenseiBase.A_DAWN);
        KenseiUtil.sound(k, ModSounds.DAWN.get(), 1.4F, 1F);
        Vec3 p = t.position();
        KenseiUtil.fx(k.level(), "dawn_warning", p.x, p.y + 0.05, p.z, 0F, 0F, 1F, true);
        Scheduler.later(16, () -> {
            if (!alive(k)) return;
            Vec3 c = t.isAlive() ? t.position() : p;
            KenseiUtil.fx(k.level(), "dawn_pillar", c.x, c.y, c.z, 0F, 0F, 1F, true);
            KenseiUtil.sound(k.level(), ModSounds.DAWN.get(), c.x, c.y, c.z, 1.6F, 0.8F);
            for (LivingEntity e : KenseiUtil.enemiesNear(k.level(), c, 3.5)) {
                KenseiUtil.hit(k, e, 400F);
            }
        });
    }
}
