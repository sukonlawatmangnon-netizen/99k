package com.kensei.quest;

import com.kensei.data.KenseiWorldData;
import com.kensei.entity.AncestorShadowEntity;
import com.kensei.entity.KenseiEntity;
import com.kensei.net.ModNet;
import com.kensei.net.QuestPacket;
import com.kensei.registry.ModEntities;
import com.kensei.registry.ModItems;
import com.kensei.registry.ModSounds;
import com.kensei.util.KenseiUtil;
import com.kensei.util.Scheduler;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Optional;

/** Recruit quest, petting, charm, Aurorakan story, altar duel, journal hints. */
public final class KenseiQuests {
    private KenseiQuests() {}

    public static final int GOAL = 100;

    // ===================== right-click router =====================
    public static InteractionResult interact(KenseiEntity k, ServerPlayer p, ItemStack held) {
        if (k.dying) return InteractionResult.CONSUME;
        if (!k.isRecruited()) return talkRecruit(k, p);
        if (!p.getUUID().equals(k.getOwnerId())) {
            KenseiUtil.say(p, "ข้าเป็นศิษย์ของผู้อื่นแล้ว");
            return InteractionResult.CONSUME;
        }
        boolean sneak = p.isShiftKeyDown();
        if (sneak && held.is(Items.FEATHER)) return takeBackCharm(k, p);
        if (held.is(ModItems.CHARM.get())) return equipCharm(k, p, held);
        if (sneak && held.isEmpty()) return pet(k, p);
        if (!sneak && held.isEmpty()) {
            k.setWaiting(!k.isWaiting());
            KenseiUtil.say(p, k.isWaiting() ? "ข้าจะรอตรงนี้" : "ข้าจะตามท่านไป");
            return InteractionResult.CONSUME;
        }
        return InteractionResult.CONSUME;
    }

    // ===================== recruit quest =====================
    private static InteractionResult talkRecruit(KenseiEntity k, ServerPlayer p) {
        CompoundTag d = KenseiUtil.pdata(p);
        if (d.getBoolean("questDone")) {                       // already proved themselves (e.g. spawn-egg test Kensei)
            recruit(k, p, false);
            return InteractionResult.CONSUME;
        }
        if (!d.getBoolean("questActive")) {
            d.putBoolean("questActive", true);
            d.putInt("kills", 0);
            KenseiUtil.say(p, "ผู้มาเยือน... ข้าเป็นไก่ที่ถือดาบ ไม่ใช่ไก่ธรรมดา");
            KenseiUtil.say(p, "ฆ่ามอนสเตอร์ให้ครบ " + GOAL + " ตัว แล้วกลับมาคุยกับข้า ข้าจะยอมเป็นศิษย์ท่าน");
            ModNet.toPlayer(p, new QuestPacket(true, 0, GOAL));
        } else {
            int kills = d.getInt("kills");
            if (kills >= GOAL) {
                recruit(k, p, true);
                d.putBoolean("questActive", false);
                d.putBoolean("questDone", true);
                ModNet.toPlayer(p, new QuestPacket(false, kills, GOAL));
            } else {
                KenseiUtil.say(p, "ยังไม่ครบ... ฆ่าไปแล้ว " + kills + "/" + GOAL + " ตัว");
                ModNet.toPlayer(p, new QuestPacket(true, kills, GOAL));
            }
        }
        return InteractionResult.CONSUME;
    }

    private static void recruit(KenseiEntity k, ServerPlayer p, boolean giveCharm) {
        k.setOwnerId(p.getUUID());
        k.setPersistenceRequired();
        KenseiUtil.say(p, "ท่านสมควรแล้ว ข้า Kensei ขอติดตามท่านตลอดไป");
        KenseiUtil.fx(k.level(), "pet_glow", k.getX(), k.getY() + 0.3, k.getZ(), 0F, 0F, 1.5F, false);
        KenseiUtil.sound(k, ModSounds.CHARM.get(), 1F, 1F);
        if (giveCharm) {
            KenseiUtil.giveOrDrop(p, new ItemStack(ModItems.CHARM.get()), false);
            KenseiUtil.say(p, "รับ 'เครื่องรางเซียนดาบ' นี้ไป ดาเมจ +25% ตีเร็ว +20% เลือด +3 หัวใจ");
        }
        KenseiUtil.info(p, "คลิกขวามือเปล่า = สลับ ตาม/รอ | ย่อตัว+คลิกขวามือเปล่า = ลูบหัว");
    }

    /** Called when a player kills a monster. */
    public static void onMonsterKilled(ServerPlayer p) {
        CompoundTag d = KenseiUtil.pdata(p);
        if (!d.getBoolean("questActive")) return;
        int kills = d.getInt("kills");
        if (kills >= GOAL) return;
        kills++;
        d.putInt("kills", kills);
        ModNet.toPlayer(p, new QuestPacket(true, kills, GOAL));
        if (kills == GOAL) KenseiUtil.say(p, "ครบ " + GOAL + " ตัวแล้ว! กลับไปคุยกับ Kensei");
    }

    // ===================== charm =====================
    private static InteractionResult equipCharm(KenseiEntity k, ServerPlayer p, ItemStack held) {
        if (k.isCharmed()) { KenseiUtil.info(p, "Kensei สวมเครื่องรางอยู่แล้ว"); return InteractionResult.CONSUME; }
        held.shrink(1);
        k.setCharmed(true);
        KenseiUtil.sound(k, ModSounds.CHARM.get(), 1F, 1.2F);
        KenseiUtil.say(p, "ขอบใจ ข้ารู้สึกมีพลังไหลเวียน (ฟื้นเลือด 8/วินาที)");
        KenseiUtil.info(p, "ท่านเสียบัฟของเครื่องรางระหว่างที่ Kensei สวมอยู่ (ย่อตัว+ถือขนนกคลิกขวาเพื่อขอคืน)");
        return InteractionResult.CONSUME;
    }

    private static InteractionResult takeBackCharm(KenseiEntity k, ServerPlayer p) {
        if (!k.isCharmed()) { KenseiUtil.info(p, "Kensei ไม่ได้สวมเครื่องราง"); return InteractionResult.CONSUME; }
        k.setCharmed(false);
        KenseiUtil.giveOrDrop(p, new ItemStack(ModItems.CHARM.get()), false);
        KenseiUtil.say(p, "เอาคืนไปเถอะ");
        return InteractionResult.CONSUME;
    }

    // ===================== petting + story =====================
    private static InteractionResult pet(KenseiEntity k, ServerPlayer p) {
        k.startPetting(70);   // client: closes eyes, tilts head
        KenseiUtil.sound(k, ModSounds.PET.get(), 0.6F, 0.7F);
        KenseiUtil.fx(k.level(), "pet_glow", k.getX(), k.getY() + 0.9, k.getZ(), 0F, 0F, 1F, false);
        long day = k.level().getDayTime() / 24000L;
        if (!k.petDays.contains(day)) {
            k.petDays.add(day);
            KenseiUtil.info(p, "ลูบหัว Kensei ... (" + Math.min(k.petDays.size(), 3) + "/3 วัน)");
        }
        if (k.storyStage == 0 && k.petDays.size() >= 3) startStory(k, p);
        else if (k.storyStage == 1 && !hasItem(p, ModItems.JOURNAL.get())) {
            KenseiUtil.giveOrDrop(p, new ItemStack(ModItems.JOURNAL.get()), false);
            KenseiUtil.say(p, "บันทึกหาย? ข้าเขียนให้ใหม่แล้ว");
        }
        return InteractionResult.CONSUME;
    }

    private static final String[] STORY = {
            "ข้าเก็บเรื่องหนึ่งไว้นาน... เรื่องของดาบตระกูล 'อรุณขาน'",
            "ดาบไม้โบราณสีดำสนิท ผนึกไว้ จนกว่าจะมีผู้สมควรปลดมัน",
            "ฝักดาบหลับอยู่ในพีระมิดทะเลทราย ด้ามดาบอยู่กับหัวหน้าที่ด่าน Pillager",
            "ส่วนใบดาบรออยู่ที่ศาลเจ้าบนยอดเขา วางฝักกับด้ามตอนพระอาทิตย์ขึ้น แล้วข้าจะดวลกับเงาบรรพบุรุษเอง",
            "ท่านช่วยข้าไม่ได้ในการดวลนั้น... นี่คือบันทึกของข้า ใช้มันหาทางนะ"
    };

    private static void startStory(KenseiEntity k, ServerPlayer p) {
        k.storyStage = 1;
        KenseiUtil.pdata(p).putBoolean("auroraStory", true);
        for (int i = 0; i < STORY.length; i++) {
            final int n = i;
            Scheduler.later(i * 70, () -> {
                if (p.isRemoved()) return;
                KenseiUtil.say(p, STORY[n]);
                if (n == STORY.length - 1) KenseiUtil.giveOrDrop(p, new ItemStack(ModItems.JOURNAL.get()), false);
            });
        }
    }

    public static boolean hasItem(Player p, Item item) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(item)) return true;
        return false;
    }

    private static boolean removeOne(Player p, Item item) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(item)) { inv.getItem(i).shrink(1); return true; }
        }
        return false;
    }

    // ===================== journal =====================
    public static void journalUse(ServerPlayer p, ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD) { KenseiUtil.info(p, "บันทึกอ่านได้เฉพาะในโลกปกติ (Overworld)"); return; }
        BlockPos pos = p.blockPosition();
        KenseiUtil.say(p, "--- บันทึกอรุณขาน ---");
        if (hasItem(p, ModItems.SCABBARD.get())) KenseiUtil.info(p, "ฝักดาบ: มีแล้ว");
        else KenseiUtil.info(p, "ฝักดาบ: พีระมิดทะเลทราย (ในหีบ) " + locate(level, BuiltinStructures.DESERT_PYRAMID, pos));
        if (hasItem(p, ModItems.HILT.get())) KenseiUtil.info(p, "ด้ามดาบ: มีแล้ว");
        else KenseiUtil.info(p, "ด้ามดาบ: ล้มหัวหน้า Pillager (ผู้สวมธงอัปมงคล) ที่ด่าน Pillager " + locate(level, BuiltinStructures.PILLAGER_OUTPOST, pos));
        BlockPos shrine = ShrineBuilder.ensure(level, pos);
        KenseiUtil.info(p, "ใบดาบ: ศาลเจ้าบนยอดเขา ทิศ" + dir(pos, shrine) + " ห่างราว " + round(Math.sqrt(pos.distSqr(shrine))) + " บล็อก (x=" + shrine.getX() + " z=" + shrine.getZ() + ")");
        KenseiUtil.info(p, "วางฝักกับด้าม (คลิกขวาแท่น) ตอนพระอาทิตย์ขึ้น โดยมี Kensei อยู่ใกล้ ๆ");
    }

    private static String locate(ServerLevel level, ResourceKey<Structure> key, BlockPos from) {
        try {
            Registry<Structure> reg = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
            Optional<Holder.Reference<Structure>> h = reg.getHolder(key);
            if (h.isEmpty()) return "(ไม่พบข้อมูลโครงสร้าง)";
            Pair<BlockPos, Holder<Structure>> r = level.getChunkSource().getGenerator()
                    .findNearestMapStructure(level, HolderSet.direct(h.get()), from, 100, false);
            if (r == null) return "(ไม่พบในรัศมี 1600 บล็อก ลองเดินทางไปที่อื่น)";
            BlockPos t = r.getFirst();
            return "ทิศ" + dir(from, t) + " ห่างราว " + round(Math.sqrt(from.distSqr(t))) + " บล็อก";
        } catch (Throwable ex) {
            return "(ค้นหาไม่สำเร็จ)";
        }
    }

    private static int round(double d) { return (int) (Math.round(d / 10.0) * 10); }

    public static String dir(BlockPos from, BlockPos to) {
        double a = Math.toDegrees(Math.atan2(to.getX() - from.getX(), -(to.getZ() - from.getZ())));
        a = (a + 360) % 360;
        String[] n = {"เหนือ", "ตะวันออกเฉียงเหนือ", "ตะวันออก", "ตะวันออกเฉียงใต้", "ใต้",
                "ตะวันตกเฉียงใต้", "ตะวันตก", "ตะวันตกเฉียงเหนือ"};
        return n[(int) Math.round(a / 45.0) % 8];
    }

    // ===================== altar duel =====================
    public static void altarUse(ServerPlayer p, ServerLevel level, BlockPos altar) {
        KenseiWorldData data = KenseiWorldData.get(level.getServer());
        if (!hasItem(p, ModItems.SCABBARD.get()) || !hasItem(p, ModItems.HILT.get())) {
            KenseiUtil.info(p, "แท่นเรียกหา 'ฝักดาบ' และ 'ด้ามดาบ' ... (เก็บไว้ในช่องเก็บของ)");
            return;
        }
        long t = level.getDayTime() % 24000L;
        if (!(t >= 23000L || t <= 1500L)) {
            KenseiUtil.info(p, "แสงยังไม่มา... กลับมาตอนพระอาทิตย์ขึ้น (เวลาในเกม 23000-1500 tick)");
            return;
        }
        long dayIdx = (level.getDayTime() + 1000L) / 24000L;
        if (dayIdx < data.nextDuelDay) {
            KenseiUtil.info(p, "เงาบรรพบุรุษยังฟื้นตัว... ท้าใหม่ได้ในวันรุ่งขึ้น");
            return;
        }
        List<KenseiEntity> list = level.getEntitiesOfClass(KenseiEntity.class, new AABB(altar).inflate(40),
                k -> p.getUUID().equals(k.getOwnerId()) && !k.dying);
        if (list.isEmpty()) { KenseiUtil.info(p, "Kensei ต้องอยู่ใกล้แท่น (ภายใน 40 บล็อก)"); return; }
        KenseiEntity k = list.get(0);
        if (k.hasAurorakan()) { KenseiUtil.info(p, "Kensei ถืออรุณขานอยู่แล้ว"); return; }
        if (k.dueling) return;

        removeOne(p, ModItems.SCABBARD.get());
        removeOne(p, ModItems.HILT.get());

        AncestorShadowEntity s = new AncestorShadowEntity(ModEntities.ANCESTOR_SHADOW.get(), level);
        s.moveTo(altar.getX() + 0.5 + 4, altar.getY() + 1, altar.getZ() + 0.5, 90F, 0F);
        s.setKensei(k.getUUID());
        level.addFreshEntity(s);

        k.dueling = true;
        k.duelShadow = s.getUUID();
        k.duelPlayer = p.getUUID();
        k.duelStart = level.getGameTime();
        k.heal(k.getMaxHealth());
        k.getNavigation().stop();
        k.teleportTo(altar.getX() + 0.5 - 4, altar.getY() + 1, altar.getZ() + 0.5);
        k.setTarget(s);
        s.setTarget(k);
        KenseiUtil.fx(level, "unseal_mist", altar.getX() + 0.5, altar.getY() + 1, altar.getZ() + 0.5, 0F, 0F, 2F, true);
        KenseiUtil.sound(level, ModSounds.UNSEAL.get(), altar.getX(), altar.getY(), altar.getZ(), 2F, 0.6F);
        KenseiUtil.say(p, "เงาบรรพบุรุษตื่นแล้ว... ท่านช่วยข้าไม่ได้ ถอยไปดูเถอะ");
    }

    public static void tickDuel(KenseiEntity k) {
        if (!(k.level() instanceof ServerLevel sl)) return;
        Entity s = k.duelShadow == null ? null : sl.getEntity(k.duelShadow);
        if (s == null || !s.isAlive() || sl.getGameTime() - k.duelStart > 6000) k.endDuel(false);
    }

    public static void duelResult(KenseiEntity k, boolean won) {
        if (!(k.level() instanceof ServerLevel sl)) return;
        ServerPlayer p = k.duelPlayer == null ? null : sl.getServer().getPlayerList().getPlayer(k.duelPlayer);
        KenseiWorldData data = KenseiWorldData.get(sl.getServer());
        if (won) {
            k.setAurorakan(true);
            k.heal(k.getMaxHealth());
            k.playAnim(com.kensei.entity.KenseiBase.A_UNSEAL);
            KenseiUtil.sound(k, ModSounds.UNSEAL.get(), 2F, 1F);
            KenseiUtil.fx(sl, "unseal_mist", k.getX(), k.getY(), k.getZ(), 0F, 0F, 2F, true);
            if (p != null) KenseiUtil.say(p, "อรุณขาน... ตอบรับข้าแล้ว ข้าจะใช้มันปกป้องท่าน");
        } else {
            k.setHealth(Math.max(k.getMaxHealth() * 0.5F, 1F));
            data.nextDuelDay = (sl.getDayTime() + 1000L) / 24000L + 1;
            data.setDirty();
            if (p != null) {
                KenseiUtil.giveOrDrop(p, new ItemStack(ModItems.SCABBARD.get()), true);
                KenseiUtil.giveOrDrop(p, new ItemStack(ModItems.HILT.get()), true);
                KenseiUtil.say(p, "ข้าพ่ายแพ้... แต่ยังไม่ตาย ท้าใหม่วันรุ่งขึ้นนะ (ส่งฝักกับด้ามคืนแล้ว)");
            }
        }
    }
}
