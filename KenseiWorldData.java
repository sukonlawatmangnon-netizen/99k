package com.kensei.data;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** One per world: village Kensei spawned?, dead?, shrine position, pending item returns. */
public class KenseiWorldData extends SavedData {
    public boolean spawned = false;
    public boolean dead = false;
    public UUID kenseiId = null;
    public BlockPos shrinePos = null;
    public long nextDuelDay = 0;
    public final Map<UUID, List<ItemStack>> pending = new HashMap<>();

    public static KenseiWorldData get(MinecraftServer server) {
        ServerLevel overworld = server.getLevel(Level.OVERWORLD);
        return overworld.getDataStorage().computeIfAbsent(KenseiWorldData::load, KenseiWorldData::new, "kensei_world");
    }

    public static KenseiWorldData load(CompoundTag t) {
        KenseiWorldData d = new KenseiWorldData();
        d.spawned = t.getBoolean("spawned");
        d.dead = t.getBoolean("dead");
        if (t.hasUUID("kenseiId")) d.kenseiId = t.getUUID("kenseiId");
        if (t.contains("shrine")) d.shrinePos = NbtUtils.readBlockPos(t.getCompound("shrine"));
        d.nextDuelDay = t.getLong("nextDuelDay");
        CompoundTag p = t.getCompound("pending");
        for (String k : p.getAllKeys()) {
            List<ItemStack> list = new ArrayList<>();
            for (Tag e : p.getList(k, Tag.TAG_COMPOUND)) list.add(ItemStack.of((CompoundTag) e));
            d.pending.put(UUID.fromString(k), list);
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putBoolean("spawned", spawned);
        t.putBoolean("dead", dead);
        if (kenseiId != null) t.putUUID("kenseiId", kenseiId);
        if (shrinePos != null) t.put("shrine", NbtUtils.writeBlockPos(shrinePos));
        t.putLong("nextDuelDay", nextDuelDay);
        CompoundTag p = new CompoundTag();
        pending.forEach((id, list) -> {
            ListTag lt = new ListTag();
            for (ItemStack s : list) lt.add(s.save(new CompoundTag()));
            p.put(id.toString(), lt);
        });
        t.put("pending", p);
        return t;
    }

    public void addPending(UUID player, ItemStack s) {
        pending.computeIfAbsent(player, k -> new ArrayList<>()).add(s);
        setDirty();
    }
}
