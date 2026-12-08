package com.kensei.event;

import com.kensei.data.KenseiWorldData;
import com.kensei.entity.KenseiEntity;
import com.kensei.item.AurorakanItem;
import com.kensei.net.ModNet;
import com.kensei.net.QuestPacket;
import com.kensei.quest.KenseiCutscene;
import com.kensei.quest.KenseiQuests;
import com.kensei.registry.ModEntities;
import com.kensei.registry.ModItems;
import com.kensei.util.KenseiUtil;
import com.kensei.util.Scheduler;
import com.kensei.util.StunManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.List;
import java.util.UUID;

/** Server/common event handlers (Forge bus). */
public class CommonEvents {
    private static final UUID CHARM_DMG = UUID.fromString("5b1d2c10-77f1-4e8a-9a51-0c0de0000001");
    private static final UUID CHARM_SPD = UUID.fromString("5b1d2c10-77f1-4e8a-9a51-0c0de0000002");
    private static final UUID CHARM_HP = UUID.fromString("5b1d2c10-77f1-4e8a-9a51-0c0de0000003");

    // ------------------------------------------------------------------ ticking
    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Scheduler.tick();
        StunManager.tick();
        if (e.getServer().getTickCount() % 60 == 0) villageSpawnCheck(e.getServer());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent e) {
        Scheduler.clear();
        StunManager.clear();
        KenseiCutscene.clear();
    }

    /** One Kensei per world, in a desert village. */
    private void villageSpawnCheck(net.minecraft.server.MinecraftServer server) {
        KenseiWorldData d = KenseiWorldData.get(server);
        if (d.spawned) return;
        ServerLevel ow = server.overworld();
        Registry<Structure> reg = ow.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Structure village = reg.get(BuiltinStructures.VILLAGE_DESERT);
        if (village == null) return;
        for (ServerPlayer p : ow.players()) {
            BlockPos pos = p.blockPosition();
            StructureStart s = ow.structureManager().getStructureAt(pos, village);
            if (!s.isValid()) continue;
            int x = pos.getX() + 4, z = pos.getZ() + 2;
            int y = ow.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            KenseiEntity k = ModEntities.KENSEI.get().create(ow);
            if (k == null) return;
            k.moveTo(x + 0.5, y, z + 0.5, ow.random.nextFloat() * 360F, 0F);
            k.setPersistenceRequired();
            ow.addFreshEntity(k);
            d.spawned = true;
            d.kenseiId = k.getUUID();
            d.setDirty();
            KenseiUtil.info(p, "ไก่ตัวหนึ่งคาบคาตานะไม้สีเข้มอยู่ในหมู่บ้านนี้... (คลิกขวาเพื่อคุย)");
            return;
        }
    }

    // ------------------------------------------------------------------ player buffs / login
    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.player.level().isClientSide || e.player.tickCount % 20 != 0) return;
        Player p = e.player;
        boolean has = KenseiQuests.hasItem(p, ModItems.CHARM.get());
        mod(p, Attributes.ATTACK_DAMAGE, CHARM_DMG, 0.25, AttributeModifier.Operation.MULTIPLY_TOTAL, has);   // +25% damage
        mod(p, Attributes.ATTACK_SPEED, CHARM_SPD, 0.20, AttributeModifier.Operation.MULTIPLY_TOTAL, has);    // +20% attack speed
        mod(p, Attributes.MAX_HEALTH, CHARM_HP, 6.0, AttributeModifier.Operation.ADDITION, has);              // +3 hearts
    }

    private static void mod(Player p, net.minecraft.world.entity.ai.attributes.Attribute a, UUID id, double v,
                            AttributeModifier.Operation op, boolean on) {
        AttributeInstance inst = p.getAttribute(a);
        if (inst == null) return;
        AttributeModifier cur = inst.getModifier(id);
        if (on && cur == null) inst.addTransientModifier(new AttributeModifier(id, "kensei_charm", v, op));
        else if (!on && cur != null) inst.removeModifier(id);
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        KenseiWorldData d = KenseiWorldData.get(p.server);
        List<ItemStack> items = d.pending.remove(p.getUUID());
        if (items != null) {
            d.setDirty();
            for (ItemStack s : items) KenseiUtil.giveOrDrop(p, s, true);
        }
        CompoundTag q = KenseiUtil.pdata(p);
        ModNet.toPlayer(p, new QuestPacket(q.getBoolean("questActive"), q.getInt("kills"), KenseiQuests.GOAL));
    }

    // ------------------------------------------------------------------ combat rules
    private static boolean holdsAurorakan(Player p) {
        return p.getMainHandItem().getItem() instanceof AurorakanItem || p.getOffhandItem().getItem() instanceof AurorakanItem;
    }

    @SubscribeEvent
    public void onAttack(LivingAttackEvent e) {
        if (e.getEntity().level().isClientSide) return;
        if (e.getEntity() instanceof Player p) {
            // death cutscene: players take no damage
            if (KenseiCutscene.protectedPlayer(p.getUUID())) { e.setCanceled(true); return; }
            // Aurorakan in hand: 25% dodge
            if (holdsAurorakan(p) && !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                    && p.getRandom().nextFloat() < 0.25F) {
                e.setCanceled(true);
                KenseiUtil.fx(p.level(), "dodge_afterimage", p.getX(), p.getY() + 0.3, p.getZ(), p.getYRot(), 0F, 1F, true);
            }
        }
    }

    @SubscribeEvent
    public void onFall(LivingFallEvent e) {
        if (e.getEntity() instanceof Player p && holdsAurorakan(p)) e.setCanceled(true);   // no fall damage
    }

    @SubscribeEvent
    public void onHurt(LivingHurtEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && p.getMainHandItem().getItem() instanceof AurorakanItem) {
            AurorakanItem.unseal(p, p.getMainHandItem());      // "เปิดผนึก" when fighting
        }
    }

    // ------------------------------------------------------------------ quest hooks
    @SubscribeEvent
    public void onDeath(LivingDeathEvent e) {
        if (e.getEntity().level().isClientSide) return;
        if (e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity() instanceof Enemy) {
            KenseiQuests.onMonsterKilled(p);
        }
    }

    /** Hilt: dropped by the Pillager captain (the one wearing the banner). */
    @SubscribeEvent
    public void onDrops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof Pillager pil) || pil.level().isClientSide) return;
        if (!(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        boolean captain = pil.isPatrolLeader() || pil.getItemBySlot(EquipmentSlot.HEAD).is(Items.WHITE_BANNER);
        if (!captain || !KenseiUtil.pdata(p).getBoolean("auroraStory")) return;
        ItemEntity ie = new ItemEntity(pil.level(), pil.getX(), pil.getY() + 0.5, pil.getZ(), new ItemStack(ModItems.HILT.get()));
        ie.setInvulnerable(true);
        ie.setUnlimitedLifetime();
        e.getDrops().add(ie);
        KenseiUtil.say(p, "หัวหน้าทำ 'ด้ามดาบ' ตกไว้...");
    }

    /** Scabbard: guaranteed in every desert pyramid chest (so a lost one can be re-found). */
    @SubscribeEvent
    public void onLoot(LootTableLoadEvent e) {
        if (e.getName().toString().equals("minecraft:chests/desert_pyramid")) {
            e.getTable().addPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
                    .add(LootItem.lootTableItem(ModItems.SCABBARD.get())).build());
        }
    }
}
