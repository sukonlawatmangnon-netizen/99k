package com.kensei.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * Every Kensei-family chicken (Kensei, disciples, spirit, ancestor shadow) IS a vanilla
 * Chicken subclass, so the vanilla ChickenModel / texture / hitbox are used unchanged.
 */
public abstract class KenseiBase extends Chicken {
    /** animation ids (low 6 bits of the synced value); see ANIM_DUR */
    public static final int A_NONE = 0, A_SLASH1 = 1, A_SLASH2 = 2, A_SLASH3 = 3, A_CRESCENT = 4, A_STORM = 5,
            A_IAI = 6, A_SUMMON = 7, A_FORMATION = 8, A_ULTIMATE = 9, A_ROAR = 10, A_DAWN = 11,
            A_DEATH = 12, A_STEP = 13, A_COUNTER = 14, A_UNSEAL = 15;
    public static final int[] ANIM_DUR = {1, 10, 10, 12, 16, 24, 18, 30, 30, 44, 24, 30, 60, 6, 8, 40};

    protected static final EntityDataAccessor<Integer> ANIM = SynchedEntityData.defineId(KenseiBase.class, EntityDataSerializers.INT);
    protected static final EntityDataAccessor<Integer> PET = SynchedEntityData.defineId(KenseiBase.class, EntityDataSerializers.INT);
    protected static final EntityDataAccessor<Boolean> UNSEALED = SynchedEntityData.defineId(KenseiBase.class, EntityDataSerializers.BOOLEAN);

    private int animSeq = 0;
    private int clientAnimStart = -1;
    public int attackCd = 0;
    public int busy = 0;

    protected KenseiBase(EntityType<? extends Chicken> type, Level level) {
        super(type, level);
        this.eggTime = 1_000_000_000; // never lay eggs
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ANIM, 0);
        this.entityData.define(PET, 0);
        this.entityData.define(UNSEALED, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key == ANIM) clientAnimStart = this.tickCount;
    }

    // ---- animation (read on the client by the model) ----
    public void playAnim(int id) {
        animSeq = (animSeq + 1) & 0x3FF;
        this.entityData.set(ANIM, (animSeq << 6) | id);
    }

    public int getAnimId() { return this.entityData.get(ANIM) & 63; }

    /** 0..1 progress of the current animation, or -1 when idle. */
    public float getAnimProgress(float partial) {
        int id = getAnimId();
        if (id == 0 || clientAnimStart < 0) return -1F;
        float p = (this.tickCount + partial - clientAnimStart) / ANIM_DUR[Math.min(id, ANIM_DUR.length - 1)];
        return p > 1F ? -1F : Math.max(0F, p);
    }

    public boolean isPetting() { return this.entityData.get(PET) > 0; }
    public void startPetting(int ticks) { this.entityData.set(PET, ticks); }
    public boolean isUnsealed() { return this.entityData.get(UNSEALED); }
    public void setUnsealed(boolean b) { this.entityData.set(UNSEALED, b); }

    /** Item held across the beak (rendered by BeakItemLayer). */
    public abstract ItemStack getBeakItem();

    // ---- combat hooks used by ChickenMeleeGoal ----
    public boolean canFight() { return !isDeadOrDying(); }
    public double reach() { return 1.9D; }
    public double chaseSpeed() { return 1.4D; }
    public boolean canChase(LivingEntity t) { return true; }
    /** return true while casting something (movement/melee suspended) */
    public boolean combatTick(LivingEntity target, double dist) { return busy > 0; }
    public abstract void meleeHit(LivingEntity target);
    public LivingEntity pickTarget() { return null; }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (attackCd > 0) attackCd--;
        if (busy > 0) busy--;
        int p = this.entityData.get(PET);
        if (p > 0) this.entityData.set(PET, p - 1);
        this.eggTime = 1_000_000_000;
        if (tickCount % 8 == 0) {
            LivingEntity t = pickTarget();
            if (t != null && t != getTarget()) setTarget(t);
            else if (getTarget() != null && !getTarget().isAlive()) setTarget(null);
        }
    }

    // ---- never a farm animal ----
    @Override public boolean isFood(ItemStack s) { return false; }
    @Override public boolean canFallInLove() { return false; }
    @Override public InteractionResult mobInteract(Player p, InteractionHand h) { return InteractionResult.PASS; }
    @Override public boolean removeWhenFarAway(double d) { return false; }

    @Override
    public Chicken getBreedOffspring(ServerLevel l, AgeableMob o) { return null; }
}
