package com.kensei.entity;

import com.kensei.data.KenseiWorldData;
import com.kensei.entity.ai.ChickenMeleeGoal;
import com.kensei.entity.ai.FollowGoal;
import com.kensei.item.AurorakanItem;
import com.kensei.quest.KenseiCutscene;
import com.kensei.quest.KenseiQuests;
import com.kensei.registry.ModItems;
import com.kensei.registry.ModSounds;
import com.kensei.skill.KenseiSkills;
import com.kensei.skill.KenseiSkills.Skill;
import com.kensei.util.KenseiUtil;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.ITeleporter;
import net.minecraft.world.level.portal.PortalInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * Kensei: a completely vanilla-looking chicken (model/size/texture untouched)
 * with a dark wooden katana across its beak.
 */
public class KenseiEntity extends KenseiBase {
    private static final EntityDataAccessor<Boolean> AURORA = SynchedEntityData.defineId(KenseiEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CHARMED = SynchedEntityData.defineId(KenseiEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> WAITING = SynchedEntityData.defineId(KenseiEntity.class, EntityDataSerializers.BOOLEAN);

    private UUID owner;
    public final List<Long> petDays = new ArrayList<>();
    public int storyStage = 0;              // 0 = none, 1 = Aurorakan quest started
    public final List<UUID> disciples = new ArrayList<>();

    private final int[] cd = new int[Skill.values().length];
    private int gcd, combo, comboReset, airJumps, airStepCd, stepCd;
    public boolean dying, finalDeath, returned;
    public boolean dueling;
    public UUID duelShadow, duelPlayer;
    public long duelStart;

    public KenseiEntity(EntityType<? extends Chicken> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(AURORA, false);
        this.entityData.define(CHARMED, false);
        this.entityData.define(WAITING, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new ChickenMeleeGoal(this));
        this.goalSelector.addGoal(2, new FollowGoal(this, this::ownerPlayer,
                () -> isRecruited() && !isWaiting() && !dying && !dueling, 1.25D, 5.0D, 3.0D));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7D) {
            @Override public boolean canUse() { return !isRecruited() && !dying && super.canUse(); }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6.0F));
    }

    // ---------------- state ----------------
    public UUID getOwnerId() { return owner; }
    public void setOwnerId(UUID id) { owner = id; }
    public boolean isRecruited() { return owner != null; }
    public boolean hasAurorakan() { return this.entityData.get(AURORA); }
    public void setAurorakan(boolean b) { this.entityData.set(AURORA, b); }
    public boolean isCharmed() { return this.entityData.get(CHARMED); }
    public void setCharmed(boolean b) { this.entityData.set(CHARMED, b); }
    public boolean isWaiting() { return this.entityData.get(WAITING); }
    public void setWaiting(boolean b) { this.entityData.set(WAITING, b); }
    public float mul() { return hasAurorakan() ? 2.5F : 1F; }
    public float baseDamage() { return hasAurorakan() ? 110F : 35F; }

    public Player ownerPlayer() {
        return owner == null ? null : level().getPlayerByUUID(owner);
    }

    public boolean ready(Skill s) { return cd[s.ordinal()] <= 0; }
    public void setCd(Skill s, int ticks) { cd[s.ordinal()] = ticks; }

    public List<AllyChickenEntity> liveDisciples() {
        List<AllyChickenEntity> out = new ArrayList<>();
        if (!(level() instanceof ServerLevel sl)) return out;
        disciples.removeIf(id -> !(sl.getEntity(id) instanceof AllyChickenEntity a && a.isAlive()));
        for (UUID id : disciples) out.add((AllyChickenEntity) sl.getEntity(id));
        return out;
    }

    @Override
    public ItemStack getBeakItem() {
        return hasAurorakan() ? AurorakanItem.display(isUnsealed()) : new ItemStack(ModItems.OLD_KATANA.get());
    }

    // ---------------- targeting / combat ----------------
    @Override
    public LivingEntity pickTarget() {
        if (dying || !(level() instanceof ServerLevel sl)) return null;
        if (dueling) {
            Entity s = duelShadow == null ? null : sl.getEntity(duelShadow);
            return s instanceof LivingEntity l && l.isAlive() ? l : null;
        }
        LivingEntity cur = getTarget();
        if (cur != null && cur.isAlive() && KenseiUtil.isEnemy(cur) && distanceToSqr(cur) < 30 * 30) return cur;
        Player o = ownerPlayer();
        double r = isWaiting() ? 10 : 18;
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        List<LivingEntity> list = new ArrayList<>();
        list.addAll(level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r), KenseiUtil::isEnemy));
        if (o != null && !isWaiting()) {
            list.addAll(level().getEntitiesOfClass(LivingEntity.class, o.getBoundingBox().inflate(r), KenseiUtil::isEnemy));
        }
        for (LivingEntity e : list) {
            double d = distanceToSqr(e);
            if (d < bd) { bd = d; best = e; }
        }
        return best;
    }

    @Override public boolean canChase(LivingEntity t) { return !(isWaiting() && distanceToSqr(t) > 49); }
    @Override public boolean canFight() { return !dying && super.canFight(); }

    @Override
    public boolean combatTick(LivingEntity t, double dist) {
        if (busy > 0) return true;
        if (gcd > 0) return false;
        Skill s = KenseiSkills.choose(this, t, dist);
        if (s == null) return false;
        KenseiSkills.cast(this, t, s);
        return true;
    }

    @Override
    public void meleeHit(LivingEntity t) {
        if (comboReset <= 0) combo = 0;
        int idx = combo % 3;
        combo++;
        comboReset = 40;
        attackCd = idx == 2 ? 22 : 12; // >= 10 ticks between hits
        faceEntity(t);
        playAnim(A_SLASH1 + idx);
        Vec3 f = Vec3.directionFromRotation(0, getYRot()).scale(0.9);
        String id = "slash_" + (idx + 1);
        KenseiUtil.fx(level(), id, getX() + f.x, getY() + 0.5, getZ() + f.z, getYRot(), 0F, 1F, hasAurorakan());
        KenseiUtil.sound(this, idx == 0 ? ModSounds.SLASH1.get() : idx == 1 ? ModSounds.SLASH2.get() : ModSounds.SLASH3.get(), 1F, 1F);
        KenseiUtil.hit(this, t, baseDamage());
    }

    public void faceEntity(Entity e) {
        lookAt(EntityAnchorArgument.Anchor.EYES, e.getEyePosition());
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
    }

    // ---------------- dodge (65%, includes armor-piercing damage) ----------------
    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide) return false;
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount); // /kill, void
        if (dying) return false;
        Entity att = src.getEntity();
        if (att != null && KenseiUtil.isTeam(att)) return false;           // no friendly fire
        if (random.nextFloat() < 0.65F) { onDodge(att); return false; }
        if (dueling && getHealth() - amount <= getMaxHealth() * 0.05F) { endDuel(false); return false; }
        if (!dueling && getHealth() - amount <= 0.5F) { KenseiCutscene.start(this); return false; }
        boolean r = super.hurt(src, amount);
        if (r && att instanceof LivingEntity le && KenseiUtil.isEnemy(le)) setTarget(le);
        return r;
    }

    private void onDodge(Entity att) {
        KenseiUtil.fx(level(), "dodge_afterimage", getX(), getY() + 0.3, getZ(), getYRot(), 0F, 1F, hasAurorakan());
        KenseiUtil.sound(this, ModSounds.SHADOW_STEP.get(), 0.8F, 1.2F);
        if (!(att instanceof LivingEntity la) || !KenseiUtil.isEnemy(la) || distanceToSqr(la) > 24 * 24) return;
        // Passive 1: Shadow Step - warp behind the attacker
        if (stepCd <= 0) { shadowStep(la); stepCd = 15; }
        // Passive 2: Counter - 50% chance to slash back for 50
        if (random.nextFloat() < 0.5F && distanceToSqr(la) < 20 * 20) {
            faceEntity(la);
            playAnim(A_COUNTER);
            KenseiUtil.sound(this, ModSounds.COUNTER.get(), 1F, 1F);
            KenseiUtil.fx(level(), "counter_slash", la.getX(), la.getY() + la.getBbHeight() * 0.5, la.getZ(), getYRot(), 0F, 1F, hasAurorakan());
            KenseiUtil.hit(this, la, 50F * mul());
        }
        setTarget(la);
    }

    public void shadowStep(LivingEntity a) {
        Vec3 look = a.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
        for (double off : new double[]{1.7, 2.4, 1.2}) {
            Vec3 p = a.position().subtract(flat.scale(off));
            AABB bb = getBoundingBox().move(p.x - getX(), a.getY() - getY(), p.z - getZ());
            if (level().noCollision(this, bb)) {
                getNavigation().stop();
                teleportTo(p.x, a.getY(), p.z);
                faceEntity(a);
                playAnim(A_STEP);
                KenseiUtil.fx(level(), "shadow_step", p.x, a.getY() + 0.3, p.z, getYRot(), 0F, 1F, hasAurorakan());
                return;
            }
        }
    }

    // ---------------- tick ----------------
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        for (int i = 0; i < cd.length; i++) if (cd[i] > 0) cd[i]--;
        if (gcd > 0) gcd--;
        if (stepCd > 0) stepCd--;
        if (comboReset > 0) comboReset--;
        if (airStepCd > 0) airStepCd--;
        if (hasAurorakan()) setUnsealed(getTarget() != null || dying || dueling);
        if (hasAurorakan() && isUnsealed() && tickCount % 12 == 0) {   // blood drips -> black-red mist on the ground
            KenseiUtil.fx(level(), "blood_mist", getX(), getY() + 0.05, getZ(), 0F, 0F, 1F, true);
        }
        if (dying) { getNavigation().stop(); return; }

        // Charm heals 8 HP / second. No charm = no healing.
        if (isCharmed() && tickCount % 20 == 0 && getHealth() < getMaxHealth()) heal(8F);

        airStep();
        followOwnerTeleport();
        if (dueling) KenseiQuests.tickDuel(this);
    }

    public void setGcd(int t) { gcd = t; }

    /** Passive 3: Air Step. Chain mid-air jumps toward a target above. No fall damage (vanilla chicken). */
    private void airStep() {
        if (onGround()) airJumps = 0;
        LivingEntity t = getTarget();
        if (t == null || busy > 0 || airStepCd > 0 || airJumps >= 4 || isInWater()) return;
        if (t.getY() - getY() > 2.2 && distanceToSqr(t) < 24 * 24) {
            Vec3 d = t.position().subtract(position());
            Vec3 h = new Vec3(d.x, 0, d.z);
            h = h.lengthSqr() < 1.0E-4 ? Vec3.ZERO : h.normalize().scale(0.22);
            setDeltaMovement(h.x, 0.62, h.z);
            this.hasImpulse = true;
            airJumps++;
            airStepCd = 7;
            if (airJumps > 1 || !onGround()) {
                KenseiUtil.fx(level(), "air_step", getX(), getY() - 0.1, getZ(), getYRot(), 0F, 1F, hasAurorakan());
                KenseiUtil.sound(this, ModSounds.AIR_STEP.get(), 0.7F, 1.0F + airJumps * 0.1F);
            }
        }
    }

    /** Follow permanently: > 20 blocks away (or other dimension) => warp to the owner. */
    private void followOwnerTeleport() {
        if (!isRecruited() || isWaiting() || dueling || tickCount % 10 != 0) return;
        if (!(level() instanceof ServerLevel sl)) return;
        ServerPlayer p = sl.getServer().getPlayerList().getPlayer(owner);
        if (p == null) return;
        if (p.level() != level()) {
            final ServerLevel dest = p.serverLevel();
            final Vec3 to = p.position();
            changeDimension(dest, new ITeleporter() {
                @Override
                public PortalInfo getPortalInfo(Entity entity, ServerLevel destWorld, Function<ServerLevel, PortalInfo> def) {
                    return new PortalInfo(to, Vec3.ZERO, entity.getYRot(), entity.getXRot());
                }
            });
            return;
        }
        if (distanceToSqr(p) > 20 * 20) teleportNear(p);
    }

    public void teleportNear(Entity p) {
        for (int i = 0; i < 12; i++) {
            double x = p.getX() + (random.nextDouble() - 0.5) * 5;
            double z = p.getZ() + (random.nextDouble() - 0.5) * 5;
            AABB bb = getBoundingBox().move(x - getX(), p.getY() - getY(), z - getZ());
            if (level().noCollision(this, bb)) {
                KenseiUtil.fx(level(), "shadow_step", getX(), getY() + 0.3, getZ(), getYRot(), 0F, 1F, hasAurorakan());
                getNavigation().stop();
                teleportTo(x, p.getY(), z);
                KenseiUtil.fx(level(), "shadow_step", x, p.getY() + 0.3, z, getYRot(), 0F, 1F, hasAurorakan());
                return;
            }
        }
        teleportTo(p.getX(), p.getY(), p.getZ());
    }

    // ---------------- interaction ----------------
    @Override
    public InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.sidedSuccess(true);
        return KenseiQuests.interact(this, (ServerPlayer) p, p.getItemInHand(hand));
    }

    // ---------------- duel ----------------
    public void endDuel(boolean won) {
        if (!dueling || !(level() instanceof ServerLevel sl)) return;
        dueling = false;
        Entity s = duelShadow == null ? null : sl.getEntity(duelShadow);
        if (s != null && s.isAlive()) { KenseiUtil.fx(sl, "shadow_step", s.getX(), s.getY() + 0.4, s.getZ(), 0F, 0F, 2F, true); s.discard(); }
        duelShadow = null;
        setTarget(null);
        KenseiQuests.duelResult(this, won);
    }

    // ---------------- death (permanent) ----------------
    /** Returns charm (and Aurorakan if owned) to the owner. Drop is invulnerable and never despawns. */
    public void giveBack() {
        if (returned || owner == null || !(level() instanceof ServerLevel sl)) return;
        returned = true;
        List<ItemStack> items = new ArrayList<>();
        if (isCharmed()) items.add(new ItemStack(ModItems.CHARM.get()));
        if (hasAurorakan()) items.add(new ItemStack(ModItems.AURORAKAN.get()));
        ServerPlayer p = sl.getServer().getPlayerList().getPlayer(owner);
        for (ItemStack s : items) {
            if (p != null) KenseiUtil.giveOrDrop(p, s, true);
            else KenseiWorldData.get(sl.getServer()).addPending(owner, s);
        }
    }

    @Override
    public void die(DamageSource src) {
        if (!level().isClientSide && level() instanceof ServerLevel sl) {
            giveBack();
            KenseiWorldData d = KenseiWorldData.get(sl.getServer());
            d.dead = true;
            d.setDirty();
        }
        super.die(src);
    }

    @Override protected void dropAllDeathLoot(DamageSource s) { }
    @Override public int getExperienceReward() { return 0; }
    @Override public boolean isPushable() { return !dying && super.isPushable(); }

    // ---------------- save ----------------
    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        if (owner != null) t.putUUID("Owner", owner);
        t.putBoolean("Aurora", hasAurorakan());
        t.putBoolean("Charmed", isCharmed());
        t.putBoolean("Waiting", isWaiting());
        t.putInt("Story", storyStage);
        t.putBoolean("Returned", returned);
        ListTag l = new ListTag();
        for (Long d : petDays) l.add(LongTag.valueOf(d));
        t.put("PetDays", l);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        if (t.hasUUID("Owner")) owner = t.getUUID("Owner");
        setAurorakan(t.getBoolean("Aurora"));
        setCharmed(t.getBoolean("Charmed"));
        setWaiting(t.getBoolean("Waiting"));
        storyStage = t.getInt("Story");
        returned = t.getBoolean("Returned");
        petDays.clear();
        for (Tag e : t.getList("PetDays", Tag.TAG_LONG)) petDays.add(((LongTag) e).getAsLong());
        this.eggTime = 1_000_000_000;
    }
}
