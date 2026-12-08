package com.kensei.entity.ai;

import com.kensei.entity.KenseiBase;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** Chase + skill/melee driver shared by Kensei, disciples, spirit and the ancestor shadow. */
public class ChickenMeleeGoal extends Goal {
    private final KenseiBase mob;
    private int repath;

    public ChickenMeleeGoal(KenseiBase mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity t = mob.getTarget();
        return t != null && t.isAlive() && mob.canFight();
    }

    @Override
    public boolean canContinueToUse() { return canUse(); }

    @Override
    public void tick() {
        LivingEntity t = mob.getTarget();
        if (t == null) return;
        mob.getLookControl().setLookAt(t, 40F, 40F);
        double d = Math.sqrt(mob.distanceToSqr(t));
        if (mob.combatTick(t, d)) { mob.getNavigation().stop(); return; }
        if (mob.canChase(t) && --repath <= 0) {
            repath = 5;
            mob.getNavigation().moveTo(t, mob.chaseSpeed());
        }
        if (d <= mob.reach() + t.getBbWidth() / 2D && mob.attackCd <= 0) mob.meleeHit(t);
    }

    @Override
    public void stop() { mob.getNavigation().stop(); }
}
