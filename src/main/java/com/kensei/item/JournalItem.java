package com.kensei.item;

import com.kensei.quest.KenseiQuests;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** บันทึกอรุณขาน: tells direction + distance of scabbard, hilt and shrine. */
public class JournalItem extends Item {
    public JournalItem(Properties p) { super(p); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.consume(s);
            player.getCooldowns().addCooldown(this, 60);
            KenseiQuests.journalUse(sp, sl);
        }
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }
}
