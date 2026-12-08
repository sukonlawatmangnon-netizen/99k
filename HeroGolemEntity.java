package com.kensei.entity;

import com.kensei.entity.ai.FollowGoal;
import com.kensei.registry.ModSounds;
import com.kensei.util.KenseiUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * โกเล็มวีรบุรุษ (tank): 1000 HP, takes 50% damage (all damage types), 80 melee,
 * ground slam 100, taunt roar (pulls enemies + bosses), launches Kensei at flyers,
 * explodes on death for 2000 (bosses only 100). Uses the vanilla iron golem model.
 */
public class HeroGolemEntity extends IronGolem {
    private UUID owner;
    private int attackCd, slamCd, tauntCd, throwCd;
    private long tauntUntil;
    private boolean exploded;

    public HeroGolemEntity(EntityType<? extends IronGolem> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public UUID getOwnerId() { return owner; }
    public void setOwnerId(UUID id) { owner = id; }

    private Player ownerPlayer() { return owner == null ? null : level().getPlayerByUUID(owner); }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new CombatGoal());
        this.goalSelector.addGoal(2, new FollowGoal(this, this::ownerPlayer, () -> true, 1.1D, 7.0D, 4.0D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
    }

    // ---------------- 50% damage reduction (includes armor-piercing damage) ----------------
    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide) return super.hurt(src, amount);
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        Entity att = src.getEntity();
        if (att != null && KenseiUtil.isTeam(att)) return false;
        return super.hurt(src, amount * 0.5F);
    }

    // ---------------- combat ----------------
    private LivingEntity pick() {
        LivingEntity cur = getTarget();
        if (cur != null && cur.isAlive() && KenseiUtil.isEnemy(cur) && distanceToSqr(cur) < 30 * 30) return cur;
        Player o = ownerPlayer();
        Vec3 c = o != null ? o.position() : position();
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (LivingEntity e : KenseiUtil.enemiesNear(level(), c, 18)) {
            double d = distanceToSqr(e);
            if (d < bd) { bd = d; best = e; }
        }
        return best;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (attackCd > 0) attackCd--;
        if (slamCd > 0) slamCd--;
        if (tauntCd > 0) tauntCd--;
        if (throwCd > 0) throwCd--;
        if (tickCount % 8 == 0) setTarget(pick());

        if (level().getGameTime() < tauntUntil && tickCount % 10 == 0) {
            for (LivingEntity e : KenseiUtil.enemiesNear(level(), position(), 24)) {
                if (e instanceof Mob m) m.setTarget(this);
            }
        }
        Player o = ownerPlayer();
        if (o != null && tickCount % 20 == 0 && distanceToSqr(o) > 40 * 40) teleportTo(o.getX(), o.getY(), o.getZ());

        LivingEntity t = getTarget();
        if (t == null) return;
        double d = Math.sqrt(distanceToSqr(t));
        if (tauntCd <= 0 && !KenseiUtil.enemiesNear(level(), position(), 22).isEmpty() && d < 22) taunt();
        else if (slamCd <= 0 && d < 5 && !KenseiUtil.enemiesNear(level(), position(), 4.5).isEmpty()) slam();
        if (throwCd <= 0) launchKensei();
    }

    /** คำรามท้าทาย: pulls every enemy and boss toward the golem and forces them to target it. */
    private void taunt() {
        tauntCd = 300;
        tauntUntil = level().getGameTime() + 120;
        KenseiUtil.sound(this, ModSounds.GOLEM_ROAR.get(), 2F, 0.7F);
        KenseiUtil.fx(level(), "golem_roar", getX(), getY() + 1.5, getZ(), 0F, 0F, 1.5F, false);
        for (LivingEntity e : KenseiUtil.enemiesNear(level(), position(), 22)) {
            if (e instanceof Mob m) m.setTarget(this);
            Vec3 dir = position().subtract(e.position());
            Vec3 h = new Vec3(dir.x, 0, dir.z);
            if (h.lengthSqr() > 6.25) {
                h = h.normalize().scale(1.1);
                e.setDeltaMovement(h.x, 0.35, h.z);
                e.hurtMarked = true;
            }
        }
    }

    /** สกิลทุบพื้น 100. */
    private void slam() {
        slamCd = 200;
        level().broadcastEntityEvent(this, (byte) 4);
        KenseiUtil.sound(this, ModSounds.GOLEM_SLAM.get(), 2F, 0.8F);
        KenseiUtil.fx(level(), "golem_slam", getX(), getY() + 0.05, getZ(), 0F, 0F, 1.4F, false);
        for (LivingEntity e : KenseiUtil.enemiesNear(level(), position(), 5.0)) {
            if (KenseiUtil.hit(this, e, 100F)) {
                e.setDeltaMovement(e.getDeltaMovement().add(0, 0.7, 0));
                e.hurtMarked = true;
            }
        }
    }

    private static boolean isFlyer(LivingEntity e) {
        return e instanceof FlyingMob || e instanceof FlyingAnimal || e instanceof Blaze || e instanceof Vex
                || e instanceof EnderDragon || e instanceof WitherBoss || e.isNoGravity();
    }

    /** ส่ง Kensei ขึ้นฟ้าไปหาศัตรูที่บิน. */
    private void launchKensei() {
        if (owner == null || !(level() instanceof ServerLevel sl)) return;
        List<KenseiEntity> ks = sl.getEntitiesOfClass(KenseiEntity.class, getBoundingBox().inflate(7),
                k -> owner.equals(k.getOwnerId()) && !k.dying && !k.dueling);
        if (ks.isEmpty()) return;
        KenseiEntity k = ks.get(0);
        LivingEntity fly = null;
        double bd = Double.MAX_VALUE;
        for (LivingEntity e : KenseiUtil.enemiesNear(level(), position(), 30)) {
            if (!isFlyer(e) || e.onGround() || e.getY() - getY() < 4) continue;
            double d = distanceToSqr(e);
            if (d < bd) { bd = d; fly = e; }
        }
        if (fly == null) return;
        throwCd = 160;
        Vec3 d = fly.position().add(0, fly.getBbHeight() * 0.5, 0).subtract(k.position());
        double len = d.length();
        Vec3 v = d.normalize().scale(Math.min(2.4, 0.9 + len * 0.1));
        k.getNavigation().stop();
        k.setDeltaMovement(v.x, v.y + 0.45, v.z);
        k.hasImpulse = true;
        k.hurtMarked = true;
        k.setTarget(fly);
        KenseiUtil.sound(this, ModSounds.GOLEM_THROW.get(), 1.5F, 1F);
        KenseiUtil.fx(level(), "golem_throw", k.getX(), k.getY() + 0.3, k.getZ(), 0F, 0F, 1F, false);
    }

    /** Normal attack: 80. */
    private void meleeHit(LivingEntity t) {
        attackCd = 25;
        level().broadcastEntityEvent(this, (byte) 4);
        KenseiUtil.sound(this, net.minecraft.sounds.SoundEvents.IRON_GOLEM_ATTACK, 1F, 1F);
        if (KenseiUtil.hit(this, t, 80F)) {
            t.setDeltaMovement(t.getDeltaMovement().add(0, 0.4, 0));
            t.hurtMarked = true;
        }
    }

    private class CombatGoal extends Goal {
        private int repath;

        CombatGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override public boolean canUse() { LivingEntity t = getTarget(); return t != null && t.isAlive(); }
        @Override public boolean canContinueToUse() { return canUse(); }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            if (t == null) return;
            getLookControl().setLookAt(t, 30F, 30F);
            if (--repath <= 0) { repath = 6; getNavigation().moveTo(t, 1.2D); }
            if (distanceToSqr(t) <= Math.pow(2.6D + t.getBbWidth() / 2D, 2) && attackCd <= 0) meleeHit(t);
        }

        @Override public void stop() { getNavigation().stop(); }
    }

    // ---------------- death explosion: 2000 (boss: 100), no block damage, no friendly fire ----------------
    @Override
    public void die(DamageSource src) {
        if (!level().isClientSide && !exploded) {
            exploded = true;
            KenseiUtil.sound(this, ModSounds.GOLEM_EXPLODE.get(), 3F, 0.8F);
            KenseiUtil.fx(level(), "golem_explosion", getX(), getY() + 1.0, getZ(), 0F, 0F, 2.5F, false);
            for (LivingEntity e : KenseiUtil.enemiesNear(level(), position(), 8.0)) {
                float dmg = KenseiUtil.isBoss(e) ? 100F : 2000F;
                KenseiUtil.hit(this, e, dmg, 0F, true);
            }
        }
        super.die(src);
    }

    @Override protected void dropAllDeathLoot(DamageSource s) { }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        if (owner != null) t.putUUID("Owner", owner);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        if (t.hasUUID("Owner")) owner = t.getUUID("Owner");
    }
}
