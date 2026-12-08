package com.kensei.entity;

import com.kensei.entity.ai.ChickenMeleeGoal;
import com.kensei.item.AurorakanItem;
import com.kensei.registry.ModSounds;
import com.kensei.util.KenseiUtil;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** "เงาบรรพบุรุษ": 800 HP, 20 dmg. Fights ONLY Kensei; only Kensei can hurt it (player can't help). */
public class AncestorShadowEntity extends KenseiBase {
    private UUID kensei;
    private int blinkCd = 60;
    private int hitIdx;

    public AncestorShadowEntity(EntityType<? extends Chicken> type, Level level) {
        super(type, level);
        setUnsealed(true);
        setPersistenceRequired();
    }

    public void setKensei(UUID id) { kensei = id; }

    private KenseiEntity kensei() {
        return kensei != null && level() instanceof ServerLevel sl && sl.getEntity(kensei) instanceof KenseiEntity k ? k : null;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new ChickenMeleeGoal(this));
    }

    @Override public ItemStack getBeakItem() { return AurorakanItem.display(true); }

    @Override
    public LivingEntity pickTarget() {
        KenseiEntity k = kensei();
        return k != null && k.isAlive() ? k : null;
    }

    @Override
    public void meleeHit(LivingEntity t) {
        attackCd = 14;
        hitIdx = (hitIdx + 1) % 3;
        lookAt(EntityAnchorArgument.Anchor.EYES, t.getEyePosition());
        playAnim(A_SLASH1 + hitIdx);
        Vec3 f = Vec3.directionFromRotation(0, getYRot()).scale(0.9);
        KenseiUtil.fx(level(), "slash_" + (hitIdx + 1), getX() + f.x, getY() + 0.5, getZ() + f.z, getYRot(), 0F, 1.4F, true);
        KenseiUtil.sound(this, ModSounds.SLASH2.get(), 1F, 0.7F);
        KenseiUtil.hit(this, t, 20F);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity t = getTarget();
        if (t != null && --blinkCd <= 0 && distanceToSqr(t) > 25) {
            blinkCd = 80;
            Vec3 from = position();
            Vec3 d = t.position().subtract(from).normalize();
            Vec3 to = t.position().subtract(d.scale(1.6));
            KenseiUtil.fx(level(), "shadow_step", from.x, from.y + 0.3, from.z, 0F, 0F, 1.5F, true);
            teleportTo(to.x, t.getY(), to.z);
            KenseiUtil.fx(level(), "shadow_step", to.x, t.getY() + 0.3, to.z, 0F, 0F, 1.5F, true);
        }
        KenseiEntity k = kensei();
        if (k == null && tickCount > 60) discard();
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        return src.getEntity() instanceof KenseiEntity && super.hurt(src, amount);
    }

    @Override
    public void die(DamageSource src) {
        KenseiEntity k = kensei();
        super.die(src);
        if (k != null) {
            KenseiUtil.fx(level(), "ultimate_sky", getX(), getY(), getZ(), 0F, 0F, 1F, true);
            k.endDuel(true);
        }
    }

    @Override protected void dropAllDeathLoot(DamageSource s) { }
    @Override public int getExperienceReward() { return 0; }
    @Override protected boolean shouldDropLoot() { return false; }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        if (kensei != null) t.putUUID("Kensei", kensei);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        if (t.hasUUID("Kensei")) kensei = t.getUUID("Kensei");
    }
}
