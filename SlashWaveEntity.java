package com.kensei.entity;

import com.kensei.client.ClientHooks;
import com.kensei.registry.ModEntities;
import com.kensei.util.KenseiUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Invisible projectile that sweeps forward; visuals come from Effekseer / code fx trail. Never breaks blocks. */
public class SlashWaveEntity extends Entity {
    private static final EntityDataAccessor<Boolean> AURORA = SynchedEntityData.defineId(SlashWaveEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> SCALE = SynchedEntityData.defineId(SlashWaveEntity.class, EntityDataSerializers.FLOAT);

    private UUID ownerId;
    private float damage;
    private float pierce;
    private boolean fullVsTG;
    private Vec3 dir = new Vec3(0, 0, 1);
    private double speed = 1.0;
    private int life = 24;
    private final Set<Integer> hit = new HashSet<>();

    public SlashWaveEntity(EntityType<? extends SlashWaveEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static SlashWaveEntity create(Level level, LivingEntity owner, float damage, Vec3 dir, boolean aurora,
                                         float scale, float pierce, boolean fullVsTG, int life, double speed) {
        SlashWaveEntity w = new SlashWaveEntity(ModEntities.SLASH_WAVE.get(), level);
        w.ownerId = owner.getUUID();
        w.damage = damage;
        w.pierce = pierce;
        w.fullVsTG = fullVsTG;
        w.dir = dir.normalize();
        w.life = life;
        w.speed = speed;
        w.entityData.set(AURORA, aurora);
        w.entityData.set(SCALE, scale);
        w.setYRot((float) Math.toDegrees(Math.atan2(-w.dir.x, w.dir.z)));
        w.setXRot((float) -Math.toDegrees(Math.asin(w.dir.y)));
        return w;
    }

    public boolean isAurora() { return this.entityData.get(AURORA); }
    public float getWaveScale() { return this.entityData.get(SCALE); }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(AURORA, false);
        this.entityData.define(SCALE, 1F);
    }

    @Override
    public void tick() {
        super.tick();
        setPos(position().add(dir.scale(speed)));
        if (level().isClientSide) {
            if (tickCount % 2 == 0) ClientHooks.waveTrail(this);
            if (--life <= 0) discard();
            return;
        }
        if (!(level() instanceof ServerLevel sl)) return;
        Entity o = ownerId == null ? null : sl.getEntity(ownerId);
        if (!(o instanceof LivingEntity owner)) { discard(); return; }
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.4))) {
            if (e == owner || hit.contains(e.getId()) || !KenseiUtil.isEnemy(e)) continue;
            hit.add(e.getId());
            KenseiUtil.hit(owner, e, damage, pierce, fullVsTG);
        }
        if (--life <= 0 || !level().getBlockState(blockPosition()).getCollisionShape(level(), blockPosition()).isEmpty()) discard();
    }

    @Override protected void readAdditionalSaveData(CompoundTag t) { }
    @Override protected void addAdditionalSaveData(CompoundTag t) { }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
