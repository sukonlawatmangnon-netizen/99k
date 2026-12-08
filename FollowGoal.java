package com.kensei.entity.ai;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

public class FollowGoal extends Goal {
    private final PathfinderMob mob;
    private final Supplier<LivingEntity> leader;
    private final BooleanSupplier enabled;
    private final double speed, startDist, stopDist;
    private LivingEntity target;
    private int repath;

    public FollowGoal(PathfinderMob mob, Supplier<LivingEntity> leader, BooleanSupplier enabled,
                      double speed, double startDist, double stopDist) {
        this.mob = mob; this.leader = leader; this.enabled = enabled;
        this.speed = speed; this.startDist = startDist; this.stopDist = stopDist;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!enabled.getAsBoolean()) return false;
        LivingEntity l = leader.get();
        if (l == null || !l.isAlive() || l.level() != mob.level() || l.isSpectator()) return false;
        if (mob.distanceToSqr(l) < startDist * startDist) return false;
        target = l;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return enabled.getAsBoolean() && target != null && target.isAlive()
                && target.level() == mob.level() && mob.distanceToSqr(target) > stopDist * stopDist;
    }

    @Override
    public void start() { repath = 0; }

    @Override
    public void stop() { mob.getNavigation().stop(); target = null; }

    @Override
    public void tick() {
        mob.getLookControl().setLookAt(target, 10F, mob.getMaxHeadXRot());
        if (--repath <= 0) {
            repath = 8;
            mob.getNavigation().moveTo(target, speed);
        }
    }
}
