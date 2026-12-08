package com.kensei.entity;

import com.kensei.entity.ai.ChickenMeleeGoal;
import com.kensei.entity.ai.FollowGoal;
import com.kensei.item.AurorakanItem;
import com.kensei.registry.ModEntities;
import com.kensei.registry.ModSounds;
import com.kensei.util.KenseiUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Two kinds, same class:
 *  - DISCIPLE: normal chicken with diamond sword, 60 HP, 12 dmg, 30 s, no drops (master = Kensei)
 *  - SPIRIT ("วิญญาณอาจารย์"): Kensei's shadow summoned by the player's Aurorakan, 15 s, 100/slash
 */
public class AllyChickenEntity extends KenseiBase {
    private UUID masterId;
    private int life;
    private int hitIdx;

    public AllyChickenEntity(EntityType<? extends Chicken> type, Level level) {
        super(type, level);
        this.life = type == ModEntities.SPIRIT.get() ? 300 : 600;
        if (type == ModEntities.SPIRIT.get()) setUnsealed(true);
    }

    public boolean isSpirit() { return getType() == ModEntities.SPIRIT.get(); }
    public void setMaster(Entity m) { masterId = m.getUUID(); }

    public Entity master() {
        return masterId != null && level() instanceof ServerLevel sl ? sl.getEntity(masterId) : null;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new ChickenMeleeGoal(this));
        this.goalSelector.addGoal(2, new FollowGoal(this, () -> master() instanceof LivingEntity l ? l : null,
                () -> getTarget() == null, 1.3D, 5.0D, 3.0D));
    }

    @Override
    public ItemStack getBeakItem() {
        return isSpirit() ? AurorakanItem.display(true) : new ItemStack(Items.DIAMOND_SWORD);
    }

    @Override public double chaseSpeed() { return isSpirit() ? 1.8D : 1.5D; }

    @Override
    public LivingEntity pickTarget() {
        if (!(level() instanceof ServerLevel)) return null;
        LivingEntity cur = getTarget();
        if (cur != null && cur.isAlive() && KenseiUtil.isEnemy(cur) && distanceToSqr(cur) < 28 * 28) return cur;
        Entity m = master();
        if (m instanceof KenseiEntity k && k.getTarget() != null && k.getTarget().isAlive()
                && !(k.getTarget() instanceof AncestorShadowEntity)) return k.getTarget();
        Vec3 c = m != null ? m.position() : position();
        double r = isSpirit() ? 16 : 14;
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (LivingEntity e : KenseiUtil.enemiesNear(level(), c, r)) {
            double d = distanceToSqr(e);
            if (d < bd) { bd = d; best = e; }
        }
        return best;
    }

    public float damage() {
        if (isSpirit()) return 100F;
        float base = 12F;
        return master() instanceof KenseiEntity k ? base * k.mul() : base;
    }

    @Override
    public void meleeHit(LivingEntity t) {
        attackCd = isSpirit() ? 12 : 16;
        hitIdx = (hitIdx + 1) % 3;
        lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, t.getEyePosition());
        playAnim(A_SLASH1 + hitIdx);
        Vec3 f = Vec3.directionFromRotation(0, getYRot()).scale(0.8);
        boolean aurora = isSpirit() || (master() instanceof KenseiEntity k && k.hasAurorakan());
        KenseiUtil.fx(level(), isSpirit() ? "spirit_slash" : "slash_" + (hitIdx + 1),
                getX() + f.x, getY() + 0.5, getZ() + f.z, getYRot(), 0F, 1F, aurora);
        KenseiUtil.sound(this, hitIdx == 0 ? ModSounds.SLASH1.get() : hitIdx == 1 ? ModSounds.SLASH2.get() : ModSounds.SLASH3.get(), 0.8F, 1.1F);
        KenseiUtil.hit(this, t, damage());
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        Entity m = master();
        if (--life <= 0 || (m == null && tickCount > 40) || (m != null && !m.isAlive())) {
            KenseiUtil.fx(level(), "summon_poof", getX(), getY() + 0.3, getZ(), 0F, 0F, 1F, isSpirit());
            discard();
        }
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        if (isSpirit()) return false;
        Entity att = src.getEntity();
        if (att != null && KenseiUtil.isTeam(att)) return false;
        return super.hurt(src, amount);
    }

    // disciples & spirits never drop anything
    @Override protected void dropAllDeathLoot(DamageSource s) { }
    @Override public int getExperienceReward() { return 0; }
    @Override protected boolean shouldDropLoot() { return false; }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        if (masterId != null) t.putUUID("Master", masterId);
        t.putInt("Life", life);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        if (t.hasUUID("Master")) masterId = t.getUUID("Master");
        life = t.getInt("Life");
    }
}
