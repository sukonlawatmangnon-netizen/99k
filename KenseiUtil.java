package com.kensei.util;

import com.kensei.KenseiMod;
import com.kensei.entity.AncestorShadowEntity;
import com.kensei.entity.HeroGolemEntity;
import com.kensei.entity.KenseiBase;
import com.kensei.entity.KenseiEntity;
import com.kensei.net.FxPacket;
import com.kensei.net.ModNet;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.List;

/** Team rules, damage, effects, messages. Shared by every Kensei entity & skill. */
public final class KenseiUtil {
    private KenseiUtil() {}

    public static ResourceLocation rl(String p) { return new ResourceLocation(KenseiMod.MODID, p); }

    // ---- tags (data/kensei/tags/entity_types) : boss mod ids are optional entries ----
    public static final TagKey<EntityType<?>> BOSSES = TagKey.create(Registries.ENTITY_TYPE, rl("bosses"));
    public static final TagKey<EntityType<?>> NEVER_ATTACK = TagKey.create(Registries.ENTITY_TYPE, rl("never_attack"));
    public static final TagKey<EntityType<?>> EXTRA_HOSTILE = TagKey.create(Registries.ENTITY_TYPE, rl("extra_hostile"));
    public static final TagKey<EntityType<?>> TRUE_GUARDIAN = TagKey.create(Registries.ENTITY_TYPE, rl("true_guardian"));

    // ---- damage types (data/kensei/damage_type) ----
    public static final ResourceKey<DamageType> STRIKE = ResourceKey.create(Registries.DAMAGE_TYPE, rl("kensei_strike"));
    public static final ResourceKey<DamageType> PIERCE = ResourceKey.create(Registries.DAMAGE_TYPE, rl("kensei_pierce"));

    public static DamageSource src(Level level, ResourceKey<DamageType> key, Entity attacker) {
        Holder<DamageType> h = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(key);
        return new DamageSource(h, attacker, attacker);
    }

    public static boolean isBoss(Entity e) { return e.getType().is(BOSSES); }
    public static boolean isTrueGuardian(Entity e) { return e.getType().is(TRUE_GUARDIAN); }

    /** Everything on the player's side: never hurt by our skills / explosions. */
    public static boolean isTeam(Entity o) {
        if (o instanceof Player) return true;
        if (o instanceof AncestorShadowEntity) return false;
        if (o instanceof KenseiBase || o instanceof HeroGolemEntity) return true;
        if (o instanceof AbstractVillager) return true;
        if (o instanceof IronGolem g && g.isPlayerCreated()) return true;
        return o instanceof OwnableEntity oe && oe.getOwnerUUID() != null;
    }

    /** Valid target for the team (hostile, boss, or currently attacking our side). */
    public static boolean isEnemy(LivingEntity e) {
        if (!e.isAlive() || isTeam(e) || e.getType().is(NEVER_ATTACK)) return false;
        if (e instanceof AncestorShadowEntity) return false;
        if (e instanceof Enemy || e.getType().is(EXTRA_HOSTILE) || isBoss(e)) return true;
        return e instanceof Mob m && m.getTarget() != null && isTeam(m.getTarget());
    }

    public static List<LivingEntity> enemiesNear(Level l, Vec3 c, double r) {
        return l.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r),
                e -> isEnemy(e) && e.distanceToSqr(c) <= r * r);
    }

    private static boolean reducedVsTrueGuardian(LivingEntity attacker) {
        return attacker instanceof KenseiEntity
                || (attacker instanceof com.kensei.entity.AllyChickenEntity a && !a.isSpirit())
                || attacker instanceof HeroGolemEntity;
    }

    /**
     * Central damage routine.
     * @param pierce fraction (0..1) of the damage dealt as armor-piercing damage
     * @param fullVsTG true = do not apply the 25% true_guardian rule (death wave, golem blast)
     */
    public static boolean hit(LivingEntity attacker, LivingEntity target, float amount, float pierce, boolean fullVsTG) {
        Level level = attacker.level();
        if (level.isClientSide || !target.isAlive() || target.getType().is(NEVER_ATTACK)) return false;
        boolean duel = attacker instanceof AncestorShadowEntity && target instanceof KenseiEntity;
        if (!duel && isTeam(target)) return false;
        if (target instanceof AncestorShadowEntity && !(attacker instanceof KenseiEntity)) return false;
        if (!fullVsTG && isTrueGuardian(target) && reducedVsTrueGuardian(attacker)) amount *= 0.25F;
        float normal = amount * (1F - pierce);
        float piercing = amount * pierce;
        boolean ok = false;
        if (normal > 0.01F) ok = target.hurt(src(level, STRIKE, attacker), normal);
        if (piercing > 0.01F && target.isAlive()) ok |= target.hurt(src(level, PIERCE, attacker), piercing);
        return ok;
    }

    public static boolean hit(LivingEntity attacker, LivingEntity target, float amount) {
        return hit(attacker, target, amount, 0F, false);
    }

    // ---- effects & sound ----
    public static void fx(Level level, String id, double x, double y, double z, float yaw, float pitch, float scale, boolean aurora) {
        if (level.isClientSide) return;
        ModNet.CH.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(x, y, z, 96, level.dimension())),
                new FxPacket(id, x, y, z, yaw, pitch, scale, aurora));
    }

    public static void fx(Level level, String id, Vec3 p, float yaw, float scale, boolean aurora) {
        fx(level, id, p.x, p.y, p.z, yaw, 0F, scale, aurora);
    }

    public static void sound(Level level, SoundEvent ev, double x, double y, double z, float vol, float pitch) {
        level.playSound(null, x, y, z, ev, SoundSource.NEUTRAL, vol, pitch);
    }

    public static void sound(Entity e, SoundEvent ev, float vol, float pitch) {
        sound(e.level(), ev, e.getX(), e.getY(), e.getZ(), vol, pitch);
    }

    // ---- messages / items / player data ----
    public static void say(Player p, String text) {
        p.sendSystemMessage(Component.literal("\u00A76[Kensei] \u00A7f" + text));
    }

    public static void info(Player p, String text) {
        p.sendSystemMessage(Component.literal("\u00A78" + text));
    }

    public static void giveOrDrop(ServerPlayer p, ItemStack s, boolean permanent) {
        if (!permanent && p.getInventory().add(s)) return;
        if (permanent && p.getInventory().add(s)) return;
        ItemEntity ie = new ItemEntity(p.level(), p.getX(), p.getY() + 0.6, p.getZ(), s);
        ie.setPickUpDelay(10);
        if (permanent) {
            ie.setInvulnerable(true);       // not burned / not destroyed
            ie.setUnlimitedLifetime();      // never despawns
        }
        p.level().addFreshEntity(ie);
    }

    /** Persistent per-player data (survives death). */
    public static CompoundTag pdata(Player p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        CompoundTag t = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!t.contains("kensei")) t.put("kensei", new CompoundTag());
        return t.getCompound("kensei");
    }

    public static float horizontalYaw(Vec3 from, Vec3 to) {
        return (float) (Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z)));
    }
}
